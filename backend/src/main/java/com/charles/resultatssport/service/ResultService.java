package com.charles.resultatssport.service;

import com.charles.resultatssport.domain.Sport;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Enregistrement et recherche des resultats. */
@Service
public class ResultService {

    public enum Format {
        MATCH,
        RANKING
    }

    /** Une ligne d'un classement. */
    public record RankingLine(
            @Min(1) @Max(10000) Integer position,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 60) String country,
            @Size(max = 100) String performance) {}

    /** Ce que la veille envoie (et ce que l'API renvoie, avec id et dates en plus). */
    public record ResultIn(
            @NotNull Sport sport,
            @NotBlank @Size(max = 200) String competition,
            @NotNull LocalDate date,
            @Size(max = 120) String stage,
            @NotNull Format format,
            @Size(max = 200) String side1,
            @Size(max = 200) String side2,
            @Min(0) @Max(100000) Integer score1,
            @Min(0) @Max(100000) Integer score2,
            @Min(0) @Max(2) Integer winner,
            @Size(max = 300) String scoreDetail,
            @Size(max = 500) List<@Valid RankingLine> ranking,
            @Size(max = 20000) String summary,
            @Size(max = 500) String sourceUrl,
            @Size(max = 200) String externalRef) {}

    public record Result(
            long id,
            Sport sport,
            String sportLabel,
            String competition,
            LocalDate date,
            String stage,
            Format format,
            String side1,
            String side2,
            Integer score1,
            Integer score2,
            Integer winner,
            String scoreDetail,
            List<RankingLine> ranking,
            String summary,
            String sourceUrl,
            String externalRef,
            Instant createdAt,
            Instant updatedAt) {}

    public record Page(List<Result> items, long total) {}

    public record SportCount(Sport sport, String label, long count) {}

    /** Filtres de recherche ; tous facultatifs. */
    public record Query(List<Sport> sports, LocalDate from, LocalDate to, String text, String competition) {}

    private static final TypeReference<List<RankingLine>> RANKING = new TypeReference<>() {};

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final Clock clock;

    public ResultService(JdbcTemplate jdbc, ObjectMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    private Result row(ResultSet rs) throws SQLException {
        String ranking = rs.getString("ranking");
        Sport sport = Sport.valueOf(rs.getString("sport"));
        try {
            return new Result(
                    rs.getLong("id"),
                    sport,
                    sport.label(),
                    rs.getString("competition"),
                    rs.getObject("event_date", LocalDate.class),
                    rs.getString("stage"),
                    Format.valueOf(rs.getString("format")),
                    rs.getString("side1"),
                    rs.getString("side2"),
                    (Integer) rs.getObject("score1"),
                    (Integer) rs.getObject("score2"),
                    rs.getObject("winner") == null ? null : rs.getInt("winner"),
                    rs.getString("score_detail"),
                    ranking == null ? null : json.readValue(ranking, RANKING),
                    rs.getString("summary"),
                    rs.getString("source_url"),
                    rs.getString("external_ref"),
                    rs.getTimestamp("created_at").toInstant(),
                    rs.getTimestamp("updated_at").toInstant());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Classement illisible en base, resultat " + rs.getLong("id"), e);
        }
    }

    /** Coherence au-dela des annotations : un match a deux camps, un classement a des lignes. */
    static void check(ResultIn in) {
        if (in.format() == Format.MATCH) {
            if (blank(in.side1()) || blank(in.side2())) {
                throw new IllegalArgumentException("Un match a deux camps : side1 et side2.");
            }
            if ((in.score1() == null) != (in.score2() == null)) {
                throw new IllegalArgumentException("Score incomplet : score1 et score2 ensemble, ou aucun.");
            }
            if (in.ranking() != null && !in.ranking().isEmpty()) {
                throw new IllegalArgumentException("Un match n'a pas de classement (format RANKING pour cela).");
            }
        } else if (in.ranking() == null || in.ranking().isEmpty()) {
            throw new IllegalArgumentException("Un classement a au moins une ligne : ranking.");
        }
        if (in.sourceUrl() != null
                && !in.sourceUrl().isBlank()
                && !in.sourceUrl().matches("(?i)https?://\\S+")) {
            throw new IllegalArgumentException("sourceUrl doit etre une adresse http(s).");
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String trim(String s) {
        return blank(s) ? null : s.trim();
    }

    /** Le gagnant : celui fourni, sinon d'apres le score d'un match. */
    static Integer winner(ResultIn in) {
        if (in.winner() != null || in.format() != Format.MATCH || in.score1() == null) {
            return in.winner();
        }
        return in.score1() > in.score2() ? 1 : in.score1().equals(in.score2()) ? 0 : 2;
    }

    /** Ajoute le resultat ; avec une reference deja connue, met a jour celui-ci. Renvoie [id, cree?]. */
    @Transactional
    public Map.Entry<Result, Boolean> save(ResultIn in) {
        check(in);
        Timestamp now = Timestamp.from(clock.instant());
        String ranking = rankingJson(in);
        record Saved(long id, boolean created) {}
        Saved saved = jdbc.queryForObject(
                """
                INSERT INTO result (sport, competition, event_date, stage, format, side1, side2, score1, score2, winner,
                    score_detail, ranking, summary, source_url, external_ref, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?)
                ON CONFLICT (external_ref) DO UPDATE SET sport = EXCLUDED.sport, competition = EXCLUDED.competition,
                    event_date = EXCLUDED.event_date, stage = EXCLUDED.stage, format = EXCLUDED.format,
                    side1 = EXCLUDED.side1, side2 = EXCLUDED.side2, score1 = EXCLUDED.score1, score2 = EXCLUDED.score2,
                    winner = EXCLUDED.winner, score_detail = EXCLUDED.score_detail, ranking = EXCLUDED.ranking,
                    summary = EXCLUDED.summary, source_url = EXCLUDED.source_url, updated_at = EXCLUDED.updated_at
                RETURNING id, (xmax = 0) AS created
                """,
                (rs, i) -> new Saved(rs.getLong(1), rs.getBoolean(2)),
                in.sport().name(),
                in.competition().trim(),
                in.date(),
                trim(in.stage()),
                in.format().name(),
                trim(in.side1()),
                trim(in.side2()),
                in.score1(),
                in.score2(),
                winner(in),
                trim(in.scoreDetail()),
                ranking,
                trim(in.summary()),
                trim(in.sourceUrl()),
                trim(in.externalRef()),
                now,
                now);
        return Map.entry(get(saved.id()), saved.created());
    }

    public record BatchReport(int created, int updated, List<Long> ids) {}

    /** Plusieurs resultats d'un coup (la veille de la semaine) : tout ou rien. */
    @Transactional
    public BatchReport saveAll(List<ResultIn> results) {
        int created = 0;
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < results.size(); i++) {
            Map.Entry<Result, Boolean> saved;
            try {
                saved = save(results.get(i));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Resultat n° " + (i + 1) + " : " + e.getMessage(), e);
            }
            ids.add(saved.getKey().id());
            created += saved.getValue() ? 1 : 0;
        }
        return new BatchReport(created, results.size() - created, ids);
    }

    @Transactional
    public Result update(long id, ResultIn in) {
        check(in);
        get(id);
        jdbc.update(
                """
                UPDATE result SET sport = ?, competition = ?, event_date = ?, stage = ?, format = ?, side1 = ?, side2 = ?,
                    score1 = ?, score2 = ?, winner = ?, score_detail = ?, ranking = ?::jsonb, summary = ?, source_url = ?,
                    external_ref = ?, updated_at = ?
                WHERE id = ?
                """,
                in.sport().name(),
                in.competition().trim(),
                in.date(),
                trim(in.stage()),
                in.format().name(),
                trim(in.side1()),
                trim(in.side2()),
                in.score1(),
                in.score2(),
                winner(in),
                trim(in.scoreDetail()),
                rankingJson(in),
                trim(in.summary()),
                trim(in.sourceUrl()),
                trim(in.externalRef()),
                Timestamp.from(clock.instant()),
                id);
        return get(id);
    }

    private String rankingJson(ResultIn in) {
        if (in.format() != Format.RANKING) {
            return null;
        }
        try {
            return json.writeValueAsString(in.ranking());
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Classement illisible", e);
        }
    }

    public Result get(long id) {
        return jdbc.query("SELECT * FROM result WHERE id = ?", (rs, i) -> row(rs), id).stream()
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Resultat introuvable : " + id));
    }

    @Transactional
    public void delete(long id) {
        if (jdbc.update("DELETE FROM result WHERE id = ?", id) == 0) {
            throw new EntityNotFoundException("Resultat introuvable : " + id);
        }
    }

    /** Les resultats filtres, les plus recents d'abord. */
    public Page search(Query q, int page, int size) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE TRUE");
        if (q.sports() != null && !q.sports().isEmpty()) {
            where.append(" AND sport = ANY (?)");
            args.add(q.sports().stream().map(Sport::name).toArray(String[]::new));
        }
        if (q.from() != null) {
            where.append(" AND event_date >= ?");
            args.add(q.from());
        }
        if (q.to() != null) {
            where.append(" AND event_date <= ?");
            args.add(q.to());
        }
        if (!blank(q.competition())) {
            where.append(" AND competition = ?");
            args.add(q.competition().trim());
        }
        if (!blank(q.text())) {
            where.append(" AND (competition || ' ' || coalesce(side1, '') || ' ' || coalesce(side2, '') || ' '"
                    + " || coalesce(stage, '') || ' ' || coalesce(summary, '') || ' ' || coalesce(ranking::text, ''))"
                    + " ILIKE ?");
            args.add("%"
                    + q.text().trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM result" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) page * size);
        List<Result> items = jdbc.query(
                "SELECT * FROM result" + where + " ORDER BY event_date DESC, competition, id DESC LIMIT ? OFFSET ?",
                (rs, i) -> row(rs),
                pageArgs.toArray());
        return new Page(items, total == null ? 0 : total);
    }

    /** Chaque sport avec son nombre de resultats (dans la periode si donnee). */
    public List<SportCount> sports(LocalDate from, LocalDate to) {
        Map<String, Long> counts = new java.util.HashMap<>();
        jdbc.query(
                "SELECT sport, count(*) FROM result WHERE (?::date IS NULL OR event_date >= ?)"
                        + " AND (?::date IS NULL OR event_date <= ?) GROUP BY sport",
                rs -> {
                    counts.put(rs.getString(1), rs.getLong(2));
                },
                from,
                from,
                to,
                to);
        return java.util.Arrays.stream(Sport.values())
                .map(s -> new SportCount(s, s.label(), counts.getOrDefault(s.name(), 0L)))
                .toList();
    }

    /** Competitions d'un sport (pour le filtre), par nombre de resultats. */
    public List<String> competitions(Sport sport) {
        return jdbc.queryForList(
                "SELECT competition FROM result WHERE (?::text IS NULL OR sport = ?) GROUP BY competition"
                        + " ORDER BY count(*) DESC, competition LIMIT 300",
                String.class,
                sport == null ? null : sport.name(),
                sport == null ? null : sport.name());
    }
}

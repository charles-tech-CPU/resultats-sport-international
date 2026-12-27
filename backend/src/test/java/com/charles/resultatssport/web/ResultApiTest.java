package com.charles.resultatssport.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** L'API entiere sur un vrai PostgreSQL, avec un jeton d'ecriture. */
@SpringBootTest(properties = "app.write-token=secret-de-test")
@AutoConfigureMockMvc
class ResultApiTest {

    private static final EmbeddedPostgres POSTGRES = startPostgres();

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Autowired
    JdbcTemplate jdbc;

    private static EmbeddedPostgres startPostgres() {
        try {
            return EmbeddedPostgres.start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> POSTGRES.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
    }

    @BeforeEach
    void empty() {
        jdbc.execute("TRUNCATE result RESTART IDENTITY");
    }

    JsonNode call(int status, MockHttpServletRequestBuilder request, Object body, boolean token) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        if (token) {
            request.header("X-Api-Token", "secret-de-test");
        }
        MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
        String content = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(response.getStatus()).as(content).isEqualTo(status);
        return content.isEmpty() ? null : json.readTree(content);
    }

    static Map<String, Object> rugby() {
        Map<String, Object> r = new HashMap<>();
        r.put("sport", "RUGBY");
        r.put("competition", "Tournoi des Six Nations");
        r.put("date", "2026-02-07");
        r.put("stage", "J1");
        r.put("format", "MATCH");
        r.put("side1", "France");
        r.put("side2", "Irlande");
        r.put("score1", 27);
        r.put("score2", 20);
        r.put("summary", "La France s'impose au Stade de France.");
        r.put("externalRef", "veille-2026-06:rugby:fra-irl");
        return r;
    }

    static Map<String, Object> natation() {
        return Map.of(
                "sport", "NATATION",
                "competition", "Championnats du monde",
                "date", "2026-07-20",
                "stage", "100 m nage libre messieurs, finale",
                "format", "RANKING",
                "ranking",
                        List.of(
                                Map.of(
                                        "position",
                                        1,
                                        "name",
                                        "David Popovici",
                                        "country",
                                        "ROU",
                                        "performance",
                                        "46.71"),
                                Map.of(
                                        "position",
                                        2,
                                        "name",
                                        "Maxime Grousset",
                                        "country",
                                        "FRA",
                                        "performance",
                                        "46.92")));
    }

    @Test
    void enregistrerPuisFiltrer() throws Exception {
        JsonNode created = call(201, post("/api/results"), rugby(), true);
        assertThat(created.path("winner").asInt()).isEqualTo(1); // deduit du score
        assertThat(created.path("sportLabel").asText()).isEqualTo("Rugby");

        // Meme reference : mise a jour, pas de doublon
        Map<String, Object> corrected = rugby();
        corrected.put("score2", 24);
        JsonNode updated = call(200, post("/api/results"), corrected, true);
        assertThat(updated.path("id").asLong()).isEqualTo(created.path("id").asLong());
        assertThat(updated.path("score2").asInt()).isEqualTo(24);

        Map<String, Object> mma = new HashMap<>(Map.of(
                "sport", "MMA",
                "competition", "UFC 320",
                "date", "2026-12-12",
                "format", "MATCH",
                "side1", "Benoit Saint-Denis",
                "side2", "X",
                "winner", 1,
                "scoreDetail", "KO, 2e round"));
        JsonNode report = call(200, post("/api/results/batch"), List.of(natation(), mma), true);
        assertThat(report.path("created").asInt()).isEqualTo(2);

        JsonNode all = call(200, get("/api/results"), null, false);
        assertThat(all.path("total").asInt()).isEqualTo(3);
        assertThat(all.path("items").get(0).path("sport").asText()).isEqualTo("MMA"); // le plus recent d'abord

        JsonNode ranking = call(200, get("/api/results?sport=NATATION&sport=RUGBY"), null, false);
        assertThat(ranking.path("total").asInt()).isEqualTo(2);
        JsonNode period = call(200, get("/api/results?from=2026-07-01&to=2026-07-31"), null, false);
        assertThat(period.path("items")
                        .get(0)
                        .path("ranking")
                        .get(1)
                        .path("country")
                        .asText())
                .isEqualTo("FRA");
        assertThat(call(200, get("/api/results?q=grousset"), null, false)
                        .path("total")
                        .asInt())
                .isEqualTo(1);
        assertThat(call(200, get("/api/results?q=100%25"), null, false)
                        .path("total")
                        .asInt())
                .isZero(); // le % est un caractere, pas un joker

        JsonNode sports = call(200, get("/api/sports?from=2026-01-01"), null, false);
        assertThat(sports).hasSize(10);
        assertThat(sports.findValuesAsText("count")).contains("1");
        assertThat(call(200, get("/api/competitions?sport=MMA"), null, false)
                        .get(0)
                        .asText())
                .isEqualTo("UFC 320");

        long id = created.path("id").asLong();
        Map<String, Object> edited = rugby();
        edited.put("summary", "Corrige");
        assertThat(call(200, put("/api/results/" + id), edited, true)
                        .path("summary")
                        .asText())
                .isEqualTo("Corrige");
        call(204, delete("/api/results/" + id), null, true);
        call(404, get("/api/results/" + id), null, false);
    }

    @Test
    void volleyballCommeLesAutresSports() throws Exception {
        Map<String, Object> volley = rugby();
        volley.put("sport", "VOLLEYBALL");
        volley.put("competition", "Ligue des nations");
        volley.put("score1", 3);
        volley.put("score2", 1);
        volley.put("scoreDetail", "25-20 23-25 25-18 25-22");
        volley.remove("externalRef");
        JsonNode saved = call(201, post("/api/results"), volley, true);
        assertThat(saved.path("sportLabel").asText()).isEqualTo("Volleyball");
        assertThat(saved.path("winner").asInt()).isEqualTo(1);
        assertThat(call(200, get("/api/results?sport=VOLLEYBALL"), null, false)
                        .path("total")
                        .asInt())
                .isEqualTo(1);
    }

    @Test
    void ecritureSansJetonRefusee() throws Exception {
        call(401, post("/api/results"), rugby(), false);
        call(401, delete("/api/results/1"), null, false);
        call(200, get("/api/results"), null, false); // la lecture reste libre
    }

    @Test
    void resultatsIncoherentsRefuses() throws Exception {
        Map<String, Object> noSide = rugby();
        noSide.remove("side2");
        call(400, post("/api/results"), noSide, true);
        Map<String, Object> halfScore = rugby();
        halfScore.remove("score2");
        call(400, post("/api/results"), halfScore, true);
        Map<String, Object> emptyRanking = new HashMap<>(natation());
        emptyRanking.put("ranking", List.of());
        call(400, post("/api/results"), emptyRanking, true);
        Map<String, Object> badUrl = rugby();
        badUrl.put("sourceUrl", "javascript:alert(1)");
        call(400, post("/api/results"), badUrl, true);
        Map<String, Object> badSport = rugby();
        badSport.put("sport", "CURLING");
        call(400, post("/api/results"), badSport, true);
        // Lot : tout ou rien, et le message dit lequel
        JsonNode error = call(400, post("/api/results/batch"), List.of(natation(), noSide), true);
        assertThat(error.path("error").asText()).contains("n° 2");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM result", Integer.class))
                .isZero();
        call(400, get("/api/results?size=1000"), null, false);
    }
}

-- Resultats sportifs internationaux : un receptacle. La veille sportive hebdomadaire ecrit par l'API, le
-- frontend sert a consulter et filtrer par sport et par periode.

CREATE TABLE result (
    id            BIGSERIAL PRIMARY KEY,
    sport         VARCHAR(20)  NOT NULL CHECK (sport IN ('RUGBY', 'HANDBALL', 'BASKETBALL', 'HOCKEY', 'NATATION',
                                                         'MMA', 'BADMINTON', 'TENNIS_DE_TABLE', 'ATHLETISME')),
    competition   VARCHAR(200) NOT NULL,
    event_date    DATE         NOT NULL,
    stage         VARCHAR(120),                -- tour, journee, epreuve ("Finale", "J5", "100 m nage libre")
    -- MATCH : deux camps et un score ; RANKING : un classement (natation, athletisme...)
    format        VARCHAR(10)  NOT NULL CHECK (format IN ('MATCH', 'RANKING')),
    side1         VARCHAR(200),
    side2         VARCHAR(200),
    score1        INTEGER,
    score2        INTEGER,
    winner        SMALLINT CHECK (winner IN (0, 1, 2)),  -- 0 : nul ; utile sans score (MMA)
    score_detail  VARCHAR(300),                -- "21-18 19-21 21-15", "KO, 2e round", "a.p. 3-2"
    ranking       JSONB,                       -- [{"position": 1, "name": "...", "country": "FRA", "performance": "46.40"}]
    summary       TEXT,
    source_url    VARCHAR(500),
    -- Reference fournie par la veille : la meme reference renvoyee met a jour au lieu de doublonner
    external_ref  VARCHAR(200) UNIQUE,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CHECK (format <> 'MATCH' OR (side1 IS NOT NULL AND side2 IS NOT NULL)),
    CHECK (format <> 'RANKING' OR ranking IS NOT NULL)
);
CREATE INDEX result_sport_date ON result (sport, event_date DESC);
CREATE INDEX result_date ON result (event_date DESC);

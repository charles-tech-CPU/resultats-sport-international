-- Volleyball ajoute a la liste des sports (meme traitement que les autres, format MATCH).
ALTER TABLE result DROP CONSTRAINT result_sport_check;
ALTER TABLE result ADD CONSTRAINT result_sport_check CHECK (sport IN ('RUGBY', 'HANDBALL', 'BASKETBALL', 'HOCKEY',
    'NATATION', 'MMA', 'BADMINTON', 'TENNIS_DE_TABLE', 'ATHLETISME', 'VOLLEYBALL'));

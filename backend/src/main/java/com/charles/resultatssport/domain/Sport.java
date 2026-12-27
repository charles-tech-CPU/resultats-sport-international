package com.charles.resultatssport.domain;

/** Les sports suivis (hors foot, tennis et LoL, qui ont leurs propres applis). */
public enum Sport {
    RUGBY("Rugby"),
    HANDBALL("Handball"),
    BASKETBALL("Basketball"),
    HOCKEY("Hockey sur glace"),
    NATATION("Natation"),
    MMA("MMA"),
    BADMINTON("Badminton"),
    TENNIS_DE_TABLE("Tennis de table"),
    ATHLETISME("Athlétisme"),
    VOLLEYBALL("Volleyball");

    private final String label;

    Sport(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

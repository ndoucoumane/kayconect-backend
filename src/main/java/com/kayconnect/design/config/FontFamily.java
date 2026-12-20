package com.kayconnect.design.config;

/**
 * Polices autorisées (liste fermée, disponibles sur Google Fonts).
 */
public enum FontFamily {
    INTER("Inter"),
    POPPINS("Poppins"),
    MONTSERRAT("Montserrat"),
    LATO("Lato"),
    ROBOTO("Roboto"),
    OPEN_SANS("Open Sans"),
    PLAYFAIR_DISPLAY("Playfair Display"),
    MERRIWEATHER("Merriweather");

    private final String cssName;

    FontFamily(String cssName) {
        this.cssName = cssName;
    }

    public String cssName() {
        return cssName;
    }
}

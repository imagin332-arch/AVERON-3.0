package com.averon.core;

public enum Category {
    COMBAT("Combat"),
    RENDER("Render"),
    HUD("HUD"),
    MOVEMENT("Movement"),
    PLAYER("Player"),
    WORLD("World");

    public final String title;

    Category(String title) {
        this.title = title;
    }
}

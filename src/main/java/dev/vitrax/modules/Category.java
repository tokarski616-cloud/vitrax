package dev.vitrax.modules;

/** Sidebar grouping in the menu. */
public enum Category {
    COMBAT("Combat"),
    MOVEMENT("Movement"),
    VISUALS("Visuals"),
    MEDIA("Media"),
    CLIENT("Client");

    public final String label;

    Category(String label) { this.label = label; }
}

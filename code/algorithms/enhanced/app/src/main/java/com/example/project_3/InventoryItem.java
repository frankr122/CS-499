package com.example.project_3;

import java.util.Locale;

/**
 * Stores an inventory item and its name for display and searching.
 * The name is cleaned up for display, while the key is lowercase to
 * help prevent duplicate names and make searches easier.
 *
 * Quantity changes are handled through InventoryIndex so the items
 * stay in the correct order.
 */
public final class InventoryItem {

    private final long id;
    private final String name;
    private final String key;
    private int quantity;

    public InventoryItem(long id, String name, int quantity) {
        this.id = id;
        this.name = collapseSpaces(name);
        this.key = this.name.toLowerCase(Locale.ROOT);
        this.quantity = quantity;
    }

    public long getId()       { return id; }
    public String getName()   { return name; }
    public String getKey()    { return key; }
    public int getQuantity()  { return quantity; }

    // Package-private on purpose so only InventoryIndex can call it.
    void setQuantity(int quantity) { this.quantity = quantity; }

    /** Trims the ends and turns any run of spaces into a single space. */
    static String collapseSpaces(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s+", " ");
    }

    @Override
    public String toString() {
        return name + " x" + quantity;
    }
}

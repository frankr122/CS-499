package com.example.project_3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Keeps the inventory in memory so the screen doesn't have to reload
 * everything from the database each time.
 *
 * Uses three structures to organize the items:
 * - HashMap: Checks for duplicate names.
 * - Trie: Searches item names by prefix.
 * - TreeSet: Keeps items sorted by quantity for the low-stock view.
 *
 * Changes are saved to the database first and then updated in memory.
 * This helps keep both in sync if a database operation fails.
 *
 * This class does not depend on Android, so it can be tested separately.
 */
public final class InventoryIndex {

    /** An item at or below this quantity counts as low stock. */
    public static final int LOW_STOCK_THRESHOLD = 5;
    public static final int MAX_QUANTITY = 999_999;
    public static final int MAX_NAME_LENGTH = 60;

    /** The database side. InventoryDbHelper implements this, and the tests use a fake. */
    public interface Store {
        List<InventoryItem> loadAll();

        /** Returns the new row id, or -1 if the insert failed. */
        long insertItem(String name, int quantity);

        void updateQuantity(long id, int quantity);

        void deleteItem(long id);
    }

    public enum AddStatus { ADDED, DUPLICATE, INVALID_NAME, INVALID_QUANTITY, STORAGE_ERROR }

    // Lowest quantity first. Ties go by name and then id so two items never compare as equal.
    private static final Comparator<InventoryItem> STOCK_ORDER = (a, b) -> {
        int byQuantity = Integer.compare(a.getQuantity(), b.getQuantity());
        if (byQuantity != 0) return byQuantity;
        int byName = a.getKey().compareTo(b.getKey());
        if (byName != 0) return byName;
        return Long.compare(a.getId(), b.getId());
    };

    private final Store store;
    private final Map<String, InventoryItem> itemsByName = new HashMap<>();
    private final Trie nameTrie = new Trie();
    private final TreeSet<InventoryItem> itemsByStock = new TreeSet<>(STOCK_ORDER);

    public InventoryIndex(Store store) {
        this.store = store;
    }

    // ---- load ----

    /**
     * Reads every row from the store once and fills all three structures.
     *
     * Blank names and names that repeat an earlier row (old data from before the
     * duplicate check existed) are skipped. They are left out of the index but NOT
     * deleted from the database.
     *
     * Returns how many rows were skipped.
     */
    public int load() {
        itemsByName.clear();
        itemsByStock.clear();
        nameTrie.clear();

        int skipped = 0;
        for (InventoryItem item : store.loadAll()) {
            if (item.getKey().isEmpty() || itemsByName.containsKey(item.getKey())) {
                skipped++;
                continue;
            }
            addToIndex(item);
        }
        return skipped;
    }

    // ---- add ----

    /** Checks the input, rejects duplicates with a HashMap lookup, saves to SQLite, then adds to memory. */
    public AddStatus add(String name, int quantity) {
        String cleanName = InventoryItem.collapseSpaces(name);
        if (cleanName.isEmpty() || cleanName.length() > MAX_NAME_LENGTH) return AddStatus.INVALID_NAME;
        if (quantity <= 0 || quantity > MAX_QUANTITY) return AddStatus.INVALID_QUANTITY;

        InventoryItem temp = new InventoryItem(0, cleanName, quantity);
        if (itemsByName.containsKey(temp.getKey())) return AddStatus.DUPLICATE;

        long id = store.insertItem(cleanName, quantity);
        if (id < 0) return AddStatus.STORAGE_ERROR;

        addToIndex(new InventoryItem(id, cleanName, quantity));
        return AddStatus.ADDED;
    }

    // ---- change quantity ----

    /**
     * Sets a new quantity and puts the item back in the right spot in the TreeSet.
     *
     * The item has to come OUT of the TreeSet before its quantity changes and go back
     * IN afterward. If the quantity changed while it was still in the tree, the tree
     * could no longer find it later.
     *
     * Returns true if this change moved the item into low stock (it was above the
     * threshold and is now at or below it). That is when the alert should fire.
     */
    public boolean changeQuantity(InventoryItem item, int newQuantity) {
        checkItemIsInIndex(item);
        if (newQuantity < 0 || newQuantity > MAX_QUANTITY) {
            throw new IllegalArgumentException("Quantity out of range: " + newQuantity);
        }
        int oldQuantity = item.getQuantity();

        store.updateQuantity(item.getId(), newQuantity);   // if this throws, memory is untouched

        itemsByStock.remove(item);
        item.setQuantity(newQuantity);
        itemsByStock.add(item);

        return crossedIntoLowStock(oldQuantity, newQuantity);
    }

    /**
     * True when a change steps into low stock. The old code only alerted when the
     * quantity was exactly 5, so it missed things like 8 -> 3 and items that were
     * added already low.
     */
    public static boolean crossedIntoLowStock(int oldQuantity, int newQuantity) {
        return oldQuantity > LOW_STOCK_THRESHOLD && newQuantity <= LOW_STOCK_THRESHOLD;
    }

    public static boolean isLowStock(int quantity) {
        return quantity <= LOW_STOCK_THRESHOLD;
    }

    // ---- remove ----

    public void remove(InventoryItem item) {
        checkItemIsInIndex(item);
        store.deleteItem(item.getId());
        itemsByStock.remove(item);   // quantity has not changed, so the tree can still find it
        nameTrie.remove(item.getKey());
        itemsByName.remove(item.getKey());
    }

    // ---- read ----

    /** Looks up one item by name, ignoring case and extra spaces. Returns null if not found. */
    public InventoryItem find(String name) {
        return itemsByName.get(InventoryItem.collapseSpaces(name).toLowerCase(Locale.ROOT));
    }

    /** Every item in alphabetical order (same as the original ORDER BY item_name). */
    public List<InventoryItem> all() {
        return search("");
    }

    /** Items whose name starts with the typed text, alphabetical. Not case sensitive. */
    public List<InventoryItem> search(String typed) {
        return search(typed, 0);
    }

    /**
     * The first "limit" matches (0 or less means all of them), alphabetical.
     * The trie stops once the page is full, so a broad search like "a" does not
     * have to walk every match.
     */
    public List<InventoryItem> search(String typed, int limit) {
        List<InventoryItem> matches = new ArrayList<>();
        for (String key : nameTrie.withPrefix(cleanPrefix(typed), limit)) {
            matches.add(itemsByName.get(key));
        }
        return matches;
    }

    /** How many items match the typed text. Takes O(L) because nothing is visited. */
    public int countMatching(String typed) {
        return nameTrie.countWithPrefix(cleanPrefix(typed));
    }

    /**
     * Items at or below the threshold, lowest stock first.
     * headSet() gives back the sorted range directly, so the items above the
     * threshold are never looked at.
     */
    public List<InventoryItem> lowStock() {
        // This temporary item sorts after every item with quantity <= 5 and before
        // anything above 5, so it works as the cut-off point.
        InventoryItem cutoff = new InventoryItem(Long.MIN_VALUE, "", LOW_STOCK_THRESHOLD + 1);
        return new ArrayList<>(itemsByStock.headSet(cutoff, false));
    }

    /** Low-stock items whose name also starts with the typed text. */
    public List<InventoryItem> lowStock(String typed) {
        String prefix = cleanPrefix(typed);
        List<InventoryItem> matches = new ArrayList<>();
        for (InventoryItem item : lowStock()) {
            if (item.getKey().startsWith(prefix)) matches.add(item);
        }
        return matches;
    }

    public int size() {
        return itemsByName.size();
    }

    // ---- helpers ----

    private void addToIndex(InventoryItem item) {
        itemsByName.put(item.getKey(), item);
        nameTrie.insert(item.getKey());
        itemsByStock.add(item);
    }

    private void checkItemIsInIndex(InventoryItem item) {
        if (item == null || itemsByName.get(item.getKey()) != item) {
            throw new IllegalArgumentException("Item is not part of this index.");
        }
    }

    /** Lower-cases the text and squeezes spaces, but keeps a trailing space so "red " still matches "red apple". */
    private static String cleanPrefix(String typed) {
        if (typed == null) return "";
        String squeezed = typed.replaceAll("\\s+", " ");
        if (squeezed.startsWith(" ")) squeezed = squeezed.substring(1);
        return squeezed.toLowerCase(Locale.ROOT);
    }
}

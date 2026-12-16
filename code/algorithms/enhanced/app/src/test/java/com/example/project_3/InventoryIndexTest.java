package com.example.project_3;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/** Unit tests for InventoryIndex using an in-memory fake of the database. */
public class InventoryIndexTest {

    /** Stand-in for SQLite: records every call so tests can check persistence order. */
    private static final class FakeStore implements InventoryIndex.Store {
        final Map<Long, InventoryItem> rows = new LinkedHashMap<>();
        long nextId = 1;
        boolean failInsert;
        boolean failUpdate;

        void seed(String name, int qty) {
            rows.put(nextId, new InventoryItem(nextId, name, qty));
            nextId++;
        }

        @Override public List<InventoryItem> loadAll() {
            List<InventoryItem> copy = new ArrayList<>();
            for (InventoryItem i : rows.values()) copy.add(new InventoryItem(i.getId(), i.getName(), i.getQuantity()));
            return copy;
        }
        @Override public long insertItem(String name, int quantity) {
            if (failInsert) return -1;
            rows.put(nextId, new InventoryItem(nextId, name, quantity));
            return nextId++;
        }
        @Override public void updateQuantity(long id, int quantity) {
            if (failUpdate) throw new RuntimeException("disk full");
            rows.get(id).setQuantity(quantity);
        }
        @Override public void deleteItem(long id) { rows.remove(id); }
    }

    private FakeStore store;
    private InventoryIndex index;

    @Before
    public void setUp() {
        store = new FakeStore();
        store.seed("Widget", 10);
        store.seed("Gadget", 3);
        store.seed("Gizmo", 5);
        store.seed("Bolt", 6);
        index = new InventoryIndex(store);
        assertEquals(0, index.load());
    }

    private static List<String> names(List<InventoryItem> items) {
        List<String> out = new ArrayList<>();
        for (InventoryItem i : items) out.add(i.getName());
        return out;
    }

    // ---- load ---------------------------------------------------------------

    @Test
    public void loadSkipsLegacyDuplicatesAndBlanksWithoutDeletingThem() {
        FakeStore legacy = new FakeStore();
        legacy.seed("Nails", 4);
        legacy.seed("  nails ", 9);   // same item, different case/spacing
        legacy.seed("   ", 1);        // blank
        InventoryIndex idx = new InventoryIndex(legacy);
        assertEquals(2, idx.load());
        assertEquals(1, idx.size());
        assertEquals("rows stay in the database", 3, legacy.rows.size());
    }

    @Test
    public void loadTwiceDoesNotDoubleCount() {
        index.load();
        assertEquals(4, index.size());
        assertEquals(4, index.all().size());
        assertEquals(2, index.lowStock().size());
    }

    // ---- add / duplicates ---------------------------------------------------

    @Test
    public void addStoresAndIndexesNewItem() {
        assertEquals(InventoryIndex.AddStatus.ADDED, index.add("Sprocket", 20));
        assertNotNull(index.find("sprocket"));
        assertEquals(5, store.rows.size());
        assertEquals(java.util.Collections.singletonList("Sprocket"), names(index.search("spr")));
    }

    @Test
    public void duplicateDetectionIgnoresCaseAndSpacing() {
        assertEquals(InventoryIndex.AddStatus.DUPLICATE, index.add("widget", 1));
        assertEquals(InventoryIndex.AddStatus.DUPLICATE, index.add("  WIDGET  ", 1));
        assertEquals(InventoryIndex.AddStatus.ADDED, index.add("Red   Widget", 1));
        assertEquals(InventoryIndex.AddStatus.DUPLICATE, index.add("red widget", 1));
        assertEquals("rejected adds never reach the database", 5, store.rows.size());
    }

    @Test
    public void addValidatesInput() {
        assertEquals(InventoryIndex.AddStatus.INVALID_NAME, index.add("   ", 5));
        assertEquals(InventoryIndex.AddStatus.INVALID_NAME, index.add(null, 5));
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i <= InventoryIndex.MAX_NAME_LENGTH; i++) tooLong.append('x');
        assertEquals(InventoryIndex.AddStatus.INVALID_NAME, index.add(tooLong.toString(), 5));
        assertEquals(InventoryIndex.AddStatus.INVALID_QUANTITY, index.add("Thing", 0));
        assertEquals(InventoryIndex.AddStatus.INVALID_QUANTITY, index.add("Thing", -3));
        assertEquals(InventoryIndex.AddStatus.INVALID_QUANTITY, index.add("Thing", InventoryIndex.MAX_QUANTITY + 1));
        assertEquals(4, index.size());
    }

    @Test
    public void failedInsertLeavesIndexUntouched() {
        store.failInsert = true;
        assertEquals(InventoryIndex.AddStatus.STORAGE_ERROR, index.add("Sprocket", 20));
        assertNull(index.find("Sprocket"));
        assertEquals(4, index.size());
    }

    // ---- search -------------------------------------------------------------

    @Test
    public void searchIsPrefixCaseInsensitiveAndAlphabetical() {
        assertEquals(java.util.Arrays.asList("Gadget", "Gizmo"), names(index.search("g")));
        assertEquals(java.util.Arrays.asList("Gadget", "Gizmo"), names(index.search("G")));
        assertEquals(java.util.Collections.singletonList("Gizmo"), names(index.search("giz")));
        assertTrue(index.search("zzz").isEmpty());
        assertEquals(java.util.Arrays.asList("Bolt", "Gadget", "Gizmo", "Widget"), names(index.all()));
    }

    @Test
    public void searchKeepsTrailingSpaceForMultiWordNames() {
        index.add("Red Apple", 9);
        index.add("Redwood Plank", 9);
        assertEquals(java.util.Collections.singletonList("Red Apple"), names(index.search("red ")));
        assertEquals(2, index.search("red").size());
    }

    @Test
    public void searchPagesAndCountsWithoutBuildingEverything() {
        for (int i = 0; i < 50; i++) index.add("Bulk " + String.format("%02d", i), 20);
        assertEquals(50, index.countMatching("bulk"));
        assertEquals(51, index.countMatching("b"));                // Bolt + 50 Bulk
        List<InventoryItem> page = index.search("bulk", 10);
        assertEquals(10, page.size());
        assertEquals("Bulk 00", page.get(0).getName());
        assertEquals("Bulk 09", page.get(9).getName());
        assertEquals(0, index.countMatching("zzz"));
        index.remove(index.find("bulk 00"));
        assertEquals(49, index.countMatching("bulk"));
    }

    // ---- low stock ----------------------------------------------------------

    @Test
    public void lowStockIsSortedLowestFirstAndIncludesTheThreshold() {
        assertEquals(java.util.Arrays.asList("Gadget", "Gizmo"), names(index.lowStock()));   // 3, 5 ; Bolt (6) excluded
    }

    @Test
    public void lowStockTiesBreakByName() {
        index.add("Anvil", 3);
        assertEquals(java.util.Arrays.asList("Anvil", "Gadget", "Gizmo"), names(index.lowStock()));
    }

    @Test
    public void lowStockCanBeNarrowedByPrefix() {
        assertEquals(java.util.Collections.singletonList("Gadget"), names(index.lowStock("ga")));
        assertTrue(index.lowStock("w").isEmpty());   // Widget exists but is not low
    }

    // ---- quantity changes ---------------------------------------------------

    @Test
    public void changeQuantityReSortsTheStockView() {
        InventoryItem widget = index.find("widget");
        index.changeQuantity(widget, 1);
        assertEquals(java.util.Arrays.asList("Widget", "Gadget", "Gizmo"), names(index.lowStock()));
        index.changeQuantity(widget, 50);
        assertEquals(java.util.Arrays.asList("Gadget", "Gizmo"), names(index.lowStock()));
        assertEquals(50, store.rows.get(widget.getId()).getQuantity());
    }

    @Test
    public void alertFiresOnlyWhenCrossingIntoLowStock() {
        assertTrue (InventoryIndex.crossedIntoLowStock(6, 5));    // normal step down
        assertFalse(InventoryIndex.crossedIntoLowStock(5, 4));    // already low
        assertTrue (InventoryIndex.crossedIntoLowStock(8, 3));    // jump past 5: old code missed this
        assertFalse(InventoryIndex.crossedIntoLowStock(3, 8));    // restocking
        assertFalse(InventoryIndex.crossedIntoLowStock(10, 6));   // still above
        assertTrue (InventoryIndex.crossedIntoLowStock(6, 0));
    }

    @Test
    public void changeQuantityReportsTheCrossing() {
        InventoryItem bolt = index.find("bolt");                  // 6
        assertTrue (index.changeQuantity(bolt, 5));
        assertFalse(index.changeQuantity(bolt, 4));
        assertFalse(index.changeQuantity(bolt, 9));
        assertTrue ("re-crossing after restock alerts again", index.changeQuantity(bolt, 5));
    }

    @Test
    public void failedUpdateLeavesMemoryUnchanged() {
        InventoryItem widget = index.find("widget");
        store.failUpdate = true;
        try {
            index.changeQuantity(widget, 1);
            fail("expected the store failure to propagate");
        } catch (RuntimeException expected) { /* ok */ }
        assertEquals(10, widget.getQuantity());
        assertEquals(java.util.Arrays.asList("Gadget", "Gizmo"), names(index.lowStock()));
    }

    @Test
    public void changeQuantityRejectsBadValuesAndForeignItems() {
        InventoryItem widget = index.find("widget");
        try { index.changeQuantity(widget, -1); fail(); } catch (IllegalArgumentException expected) { }
        try { index.changeQuantity(widget, InventoryIndex.MAX_QUANTITY + 1); fail(); } catch (IllegalArgumentException expected) { }
        try { index.changeQuantity(new InventoryItem(99, "Widget", 10), 3); fail(); } catch (IllegalArgumentException expected) { }
    }

    // ---- remove -------------------------------------------------------------

    @Test
    public void removeClearsEveryStructureAndTheStore() {
        InventoryItem gadget = index.find("gadget");
        index.remove(gadget);
        assertNull(index.find("gadget"));
        assertEquals(java.util.Collections.singletonList("Gizmo"), names(index.search("g")));
        assertEquals(java.util.Collections.singletonList("Gizmo"), names(index.lowStock()));
        assertFalse(store.rows.containsKey(gadget.getId()));
        assertEquals(3, index.size());
    }

    @Test
    public void nameIsReusableAfterRemoval() {
        index.remove(index.find("gadget"));
        assertEquals(InventoryIndex.AddStatus.ADDED, index.add("Gadget", 40));
        assertEquals(40, index.find("gadget").getQuantity());
    }

    @Test
    public void removingAnItemTwiceIsRejected() {
        InventoryItem gadget = index.find("gadget");
        index.remove(gadget);
        try { index.remove(gadget); fail(); } catch (IllegalArgumentException expected) { }
    }
}

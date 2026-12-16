# CS 360 Inventory Manager (Enhancement Two)

Android inventory app using Java and SQLite.

## What it does

The app lets users manage inventory, search items by name, and view items with low stock.

## What changed

- Added a search bar to find items by name.
- Added a low-stock view that sorts items by quantity.
- Prevents duplicate item names.
- Improved how the app loads and displays inventory by keeping data in memory instead of reloading the entire table each time.
- Added alerts when an item's quantity drops into low stock.

## Files

- `InventoryItem.java` - Stores item information.
- `Trie.java` - Handles name searches.
- `InventoryIndex.java` - Keeps inventory organized in memory.
- `InventoryDbHelper.java` - Handles database operations.
- `DataGridActivity.java` - Handles the inventory screen.
- Added unit tests for the index and search functionality.

Login security has not been changed in this enhancement.
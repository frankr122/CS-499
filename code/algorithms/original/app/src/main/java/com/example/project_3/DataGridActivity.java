package com.example.project_3;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

/**
 * DataGridActivity — Main inventory management screen.
 *
 * Displays all inventory items from SQLite in a scrollable grid.
 * Supports full CRUD:
 *  - Create : FAB (+) -> dialog -> INSERT into inventory table
 *  - Read   : loadInventoryFromDatabase() on every onResume()
 *  - Update : minus/plus buttons -> UPDATE quantity by item_id
 *  - Delete : "Del" button -> DELETE row by item_id
 *
 * SMS alerts fire (if permission granted) when stock hits or drops
 * below LOW_STOCK_THRESHOLD, and when an item is removed at zero stock.
 */
public class DataGridActivity extends AppCompatActivity {

    // Items at or below this count are flagged as low stock
    private static final int LOW_STOCK_THRESHOLD = 5;

    // Row background colors -- mirrors colors.xml values
    private static final int COLOR_LOW_STOCK_BG  = 0xFFFFF3E0; // soft amber
    private static final int COLOR_LOW_STOCK_QTY = 0xFFE65100; // deep orange
    private static final int COLOR_NORMAL_QTY    = 0xFF333333; // dark gray
    private static final int COLOR_ROW_EVEN      = 0xFFF5F5F5; // light gray
    private static final int COLOR_ROW_ODD       = 0xFFFFFFFF; // white

    private LinearLayout      dataContainer;
    private InventoryDbHelper dbHelper;

    // -------------------------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_data_grid);

        dbHelper      = new InventoryDbHelper(this);
        dataContainer = findViewById(R.id.data_container);

        // FAB opens the Add Item dialog
        View fab = findViewById(R.id.fab_add_item);
        fab.setOnClickListener(v -> showAddItemDialog());

        // SMS Settings button navigates back to the permission screen
        Button smsButton = findViewById(R.id.sms_settings_button);
        smsButton.setOnClickListener(v ->
                startActivity(new Intent(this, SMSNotificationActivity.class)));
    }

    /**
     * Reload inventory from the database every time the screen becomes
     * visible, so the grid always reflects the current database state.
     */
    @Override
    protected void onResume() {
        super.onResume();
        loadInventoryFromDatabase();
    }

    // -------------------------------------------------------------------------
    // READ -- load all rows from SQLite
    // -------------------------------------------------------------------------

    /**
     * Queries the entire inventory table and renders one row per item.
     * Clears and rebuilds the grid on each call to stay in sync with the DB.
     */
    private void loadInventoryFromDatabase() {
        dataContainer.removeAllViews();

        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                InventoryDbHelper.TABLE_INVENTORY,
                new String[]{
                        InventoryDbHelper.COL_ITEM_ID,
                        InventoryDbHelper.COL_ITEM_NAME,
                        InventoryDbHelper.COL_ITEM_QTY
                },
                null, null, null, null,
                InventoryDbHelper.COL_ITEM_NAME + " ASC"
        );

        while (cursor.moveToNext()) {
            long   itemId   = cursor.getLong(cursor.getColumnIndexOrThrow(
                    InventoryDbHelper.COL_ITEM_ID));
            String itemName = cursor.getString(cursor.getColumnIndexOrThrow(
                    InventoryDbHelper.COL_ITEM_NAME));
            int    qty      = cursor.getInt(cursor.getColumnIndexOrThrow(
                    InventoryDbHelper.COL_ITEM_QTY));
            addRow(itemId, itemName, qty);
        }

        cursor.close();
        db.close();
    }

    // -------------------------------------------------------------------------
    // CREATE -- dialog -> INSERT
    // -------------------------------------------------------------------------

    /**
     * Shows a dialog for the user to enter an item name and quantity.
     * On confirmation, inserts the new item into SQLite and refreshes the grid.
     */
    private void showAddItemDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Inventory Item");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = dpToPx(16);
        layout.setPadding(p, p, p, 0);

        final EditText nameInput = new EditText(this);
        nameInput.setHint("Item Name");
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT);
        layout.addView(nameInput);

        final EditText qtyInput = new EditText(this);
        qtyInput.setHint("Quantity");
        qtyInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        layout.addView(qtyInput);

        builder.setView(layout);
        builder.setPositiveButton("Add", (dialog, which) -> {
            String name   = nameInput.getText().toString().trim();
            String qtyStr = qtyInput.getText().toString().trim();

            if (name.isEmpty() || qtyStr.isEmpty()) {
                Toast.makeText(this,
                        "Please fill in both fields.", Toast.LENGTH_SHORT).show();
                return;
            }
            int qty = Integer.parseInt(qtyStr);
            if (qty <= 0) {
                Toast.makeText(this,
                        "Quantity must be greater than 0.", Toast.LENGTH_SHORT).show();
                return;
            }

            // INSERT into the database, then refresh the grid
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            ContentValues values = new ContentValues();
            values.put(InventoryDbHelper.COL_ITEM_NAME, name);
            values.put(InventoryDbHelper.COL_ITEM_QTY, qty);
            db.insert(InventoryDbHelper.TABLE_INVENTORY, null, values);
            db.close();

            loadInventoryFromDatabase();
        });
        builder.setNegativeButton("Cancel", (d, w) -> d.cancel());
        builder.show();
    }

    // -------------------------------------------------------------------------
    // Row rendering
    // -------------------------------------------------------------------------

    /**
     * Builds and appends one inventory row to the grid.
     * Layout per row:  [Item Name]  [-]  [Qty]  [+]  [Del]
     *
     * @param itemId     SQLite primary key -- used for UPDATE and DELETE.
     * @param itemName   Display name shown in the first column.
     * @param initialQty Starting quantity value read from the database.
     */
    private void addRow(long itemId, String itemName, int initialQty) {
        final int[] qty = {initialQty};

        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10));

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.setMargins(0, 0, 0, dpToPx(2));
        row.setLayoutParams(rowParams);

        // Item name label
        TextView nameView = new TextView(this);
        nameView.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        nameView.setText(itemName);
        nameView.setTextSize(14);

        // Quantity display
        final TextView qtyView = new TextView(this);
        qtyView.setLayoutParams(new LinearLayout.LayoutParams(
                dpToPx(40), LinearLayout.LayoutParams.WRAP_CONTENT));
        qtyView.setText(String.valueOf(qty[0]));
        qtyView.setTextSize(14);
        qtyView.setGravity(Gravity.CENTER);

        // Decrease (-) button
        Button minusBtn = makeSmallButton("-", 0xFF757575);
        minusBtn.setOnClickListener(v -> {
            if (qty[0] <= 1) {
                // Confirm removal when the last unit would be taken away
                new AlertDialog.Builder(this)
                        .setTitle("Out of Stock")
                        .setMessage("Remove last unit of " + itemName + "? This will delete it from inventory.")
                        .setPositiveButton("Remove", (d, w) -> {
                            deleteItem(itemId);
                            dataContainer.removeView(row);
                            Toast.makeText(this,
                                    itemName + " removed (out of stock).",
                                    Toast.LENGTH_LONG).show();
                            sendOutOfStockSms(itemName);
                        })
                        .setNegativeButton("Keep", null)
                        .show();
            } else {
                qty[0]--;
                updateItemQty(itemId, qty[0]);
                qtyView.setText(String.valueOf(qty[0]));
                applyStockStyling(row, nameView, qtyView, qty[0]);

                // Alert when stock first crosses the low-stock threshold
                if (qty[0] == LOW_STOCK_THRESHOLD) {
                    Toast.makeText(this,
                            "Low stock: " + itemName +
                                    " (" + qty[0] + " remaining)",
                            Toast.LENGTH_SHORT).show();
                    sendLowStockSms(itemName, qty[0]);
                }
            }
        });

        // Increase (+) button
        Button plusBtn = makeSmallButton("+", 0xFF388E3C);
        plusBtn.setOnClickListener(v -> {
            qty[0]++;
            updateItemQty(itemId, qty[0]);
            qtyView.setText(String.valueOf(qty[0]));
            applyStockStyling(row, nameView, qtyView, qty[0]);
        });

        // Delete button -- confirms before removing
        Button deleteBtn = makeSmallButton("Del", 0xFFB71C1C);
        deleteBtn.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Remove Item")
                        .setMessage("Remove " + itemName + " from inventory?")
                        .setPositiveButton("Remove", (d, w) -> {
                            deleteItem(itemId);
                            dataContainer.removeView(row);
                            Toast.makeText(this,
                                    itemName + " removed.",
                                    Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show());

        row.addView(nameView);
        row.addView(minusBtn);
        row.addView(qtyView);
        row.addView(plusBtn);
        row.addView(deleteBtn);

        applyStockStyling(row, nameView, qtyView, qty[0]);
        dataContainer.addView(row);
    }

    // -------------------------------------------------------------------------
    // UPDATE -- persist quantity change
    // -------------------------------------------------------------------------

    /**
     * Updates the stored quantity for a single inventory item.
     *
     * @param itemId Row primary key to identify the record.
     * @param newQty New quantity value to persist.
     */
    private void updateItemQty(long itemId, int newQty) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(InventoryDbHelper.COL_ITEM_QTY, newQty);
        db.update(
                InventoryDbHelper.TABLE_INVENTORY,
                values,
                InventoryDbHelper.COL_ITEM_ID + " = ?",
                new String[]{String.valueOf(itemId)}
        );
        db.close();
    }

    // -------------------------------------------------------------------------
    // DELETE -- remove item from database
    // -------------------------------------------------------------------------

    /**
     * Permanently deletes an inventory item from the database.
     *
     * @param itemId Primary key of the row to delete.
     */
    private void deleteItem(long itemId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(
                InventoryDbHelper.TABLE_INVENTORY,
                InventoryDbHelper.COL_ITEM_ID + " = ?",
                new String[]{String.valueOf(itemId)}
        );
        db.close();
    }

    // -------------------------------------------------------------------------
    // Visual stock-level styling
    // -------------------------------------------------------------------------

    /**
     * Applies row background and text colors based on current quantity.
     * Low stock  -> amber background, orange text.
     * Normal     -> alternating white / light-gray rows, dark text.
     */
    private void applyStockStyling(LinearLayout row, TextView nameView,
                                   TextView qtyView, int qty) {
        if (qty <= LOW_STOCK_THRESHOLD) {
            row.setBackgroundColor(COLOR_LOW_STOCK_BG);
            qtyView.setTextColor(COLOR_LOW_STOCK_QTY);
            nameView.setTextColor(COLOR_LOW_STOCK_QTY);
        } else {
            int index = dataContainer.indexOfChild(row);
            row.setBackgroundColor(index % 2 == 0 ? COLOR_ROW_ODD : COLOR_ROW_EVEN);
            qtyView.setTextColor(COLOR_NORMAL_QTY);
            nameView.setTextColor(COLOR_NORMAL_QTY);
        }
    }

    // -------------------------------------------------------------------------
    // SMS helpers
    // -------------------------------------------------------------------------

    private void sendLowStockSms(String itemName, int qty) {
        sendSms("Low stock alert: " + itemName +
                " only has " + qty + " units remaining.");
    }

    private void sendOutOfStockSms(String itemName) {
        sendSms("Out of stock: " + itemName +
                " has reached 0 units and was removed.");
    }

    /**
     * Sends an SMS if the user granted SEND_SMS permission.
     * Silently skips if denied -- app continues to function normally.
     *
     * @param message Body text of the SMS to send.
     */
    private void sendSms(String message) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED) {
            try {
                // "5554" is the default emulator phone number for testing
                SmsManager.getDefault().sendTextMessage(
                        "5554", null, message, null, null);
            } catch (Exception e) {
                // No SIM / emulator -- fail silently
            }
        }
    }

    // -------------------------------------------------------------------------
    // UI helpers
    // -------------------------------------------------------------------------

    /**
     * Creates a small, colored action button for use inside grid rows.
     *
     * @param label   Button text (e.g., "-", "+", "Del").
     * @param bgColor Background color as an ARGB integer.
     */
    private Button makeSmallButton(String label, int bgColor) {
        Button btn = new Button(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                dpToPx(44), dpToPx(36));
        params.setMargins(dpToPx(2), 0, dpToPx(2), 0);
        btn.setLayoutParams(params);
        btn.setText(label);
        btn.setTextSize(12);
        btn.setTextColor(Color.WHITE);
        btn.setBackgroundColor(bgColor);
        btn.setPadding(0, 0, 0, 0);
        return btn;
    }

    /**
     * Converts density-independent pixels to physical pixels for the
     * current screen density.
     *
     * @param dp Value in dp units.
     */
    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
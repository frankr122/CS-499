package com.example.project_3;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.List;
/**
 * Main inventory screen.
 * Loads the inventory into InventoryIndex when the screen opens.
 * The grid, search, duplicate checks, and low-stock view use the index
 * instead of repeatedly querying the database.
 *
 * Users can add, search, delete, and change item quantities,
 * or view items that are low in stock.
 *
 * SMS alerts are sent when an item enters low stock, is added with
 * a low quantity, or is removed when its quantity reaches zero,
 * if SMS permission has been granted.
 */
public class DataGridActivity extends AppCompatActivity {

    // Row colors (same values as colors.xml)
    private static final int COLOR_LOW_STOCK_BG  = 0xFFFFF3E0; // soft amber
    private static final int COLOR_LOW_STOCK_QTY = 0xFFE65100; // deep orange
    private static final int COLOR_NORMAL_QTY    = 0xFF333333; // dark gray
    private static final int COLOR_ROW_EVEN      = 0xFFF5F5F5; // light gray
    private static final int COLOR_ROW_ODD       = 0xFFFFFFFF; // white

    // Most rows drawn at once. Every row is a real View, so a broad search like "a"
    // on thousands of items is shown one page at a time. The status line says how many more there are.
    private static final int MAX_ROWS_SHOWN = 200;

    private LinearLayout      dataContainer;
    private EditText          searchInput;
    private TextView          statusView;
    private Button            lowStockButton;
    private InventoryDbHelper dbHelper;
    private InventoryIndex    index;

    // false = all items (alphabetical), true = low-stock items only (lowest first)
    private boolean lowStockMode = false;

    // ---- Lifecycle ----

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_data_grid);

        dbHelper       = new InventoryDbHelper(this);
        index          = new InventoryIndex(dbHelper);
        dataContainer  = findViewById(R.id.data_container);
        searchInput    = findViewById(R.id.search_input);
        statusView     = findViewById(R.id.status_text);
        lowStockButton = findViewById(R.id.low_stock_toggle_button);

        // Load the inventory from the database once.
        int skipped = index.load();
        if (skipped > 0) {
            Toast.makeText(this,
                    skipped + " duplicate or blank row(s) in the database were not shown.",
                    Toast.LENGTH_LONG).show();
        }

        // + button opens the Add Item dialog
        View fab = findViewById(R.id.fab_add_item);
        fab.setOnClickListener(v -> showAddItemDialog());

        // SMS Settings button goes back to the permission screen
        Button smsButton = findViewById(R.id.sms_settings_button);
        smsButton.setOnClickListener(v ->
                startActivity(new Intent(this, SMSNotificationActivity.class)));

        // Each keystroke runs the search again using the trie.
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { renderCurrentView(); }
        });

        lowStockButton.setOnClickListener(v -> {
            lowStockMode = !lowStockMode;
            lowStockButton.setText(lowStockMode ? "Show all" : "Low stock");
            renderCurrentView();
        });

        renderCurrentView();
    }

    // There is no onResume() reload anymore. Inventory only changes on this screen and
    // every change goes through the index, so memory already matches the database.
    // (The original app re-queried the whole table every time the screen resumed.)

    @Override
    protected void onDestroy() {
        super.onDestroy();
        dbHelper.close();
    }

    // ---- READ -- draw the current view from memory ----

    /** Asks the index what to show (search text plus all/low-stock mode) and draws it. No SQL runs here. */
    private void renderCurrentView() {
        String typed = searchInput.getText().toString();
        List<InventoryItem> toShow;
        int totalMatches;

        if (lowStockMode) {
            toShow = index.lowStock(typed);
            totalMatches = toShow.size();
            if (toShow.size() > MAX_ROWS_SHOWN) toShow = toShow.subList(0, MAX_ROWS_SHOWN);
        } else {
            totalMatches = index.countMatching(typed);
            toShow = index.search(typed, MAX_ROWS_SHOWN);
        }

        dataContainer.removeAllViews();
        for (int position = 0; position < toShow.size(); position++) {
            addRow(toShow.get(position), position);
        }
        updateStatus(toShow.size(), totalMatches, typed);
    }

    private void updateStatus(int shown, int total, String typed) {
        String what = lowStockMode ? "low-stock items" : "items";
        if (total == 0) {
            statusView.setText(typed.trim().isEmpty()
                    ? (lowStockMode ? "Nothing is low on stock." : "No items yet. Tap + to add one.")
                    : "No " + what + " start with \"" + typed.trim() + "\".");
        } else if (shown < total) {
            statusView.setText("Showing first " + shown + " of " + total + " " + what
                    + ". Keep typing to narrow the list.");
        } else {
            statusView.setText("Showing " + total + " of " + index.size() + " items"
                    + (lowStockMode ? " (low stock)" : "") + ".");
        }
    }

    // ---- CREATE -- dialog -> index.add() ----

    /**
     * Shows a dialog for the item name and quantity. The index rejects duplicates
     * and bad values before anything is saved to SQLite.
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

            // parseInt throws if the number is too big (the old code crashed here)
            int qty;
            try {
                qty = Integer.parseInt(qtyStr);
            } catch (NumberFormatException e) {
                qty = -1;
            }

            InventoryIndex.AddStatus status = index.add(name, qty);
            switch (status) {
                case ADDED:
                    if (InventoryIndex.isLowStock(qty)) {
                        alertLowStock(name, qty);   // added already low
                    }
                    renderCurrentView();
                    break;
                case DUPLICATE:
                    Toast.makeText(this, "\"" + name + "\" is already in the inventory.",
                            Toast.LENGTH_LONG).show();
                    break;
                case INVALID_NAME:
                    Toast.makeText(this, "Item name must be 1-" + InventoryIndex.MAX_NAME_LENGTH
                            + " characters.", Toast.LENGTH_SHORT).show();
                    break;
                case INVALID_QUANTITY:
                    Toast.makeText(this, "Quantity must be a whole number from 1 to "
                            + InventoryIndex.MAX_QUANTITY + ".", Toast.LENGTH_SHORT).show();
                    break;
                default:
                    Toast.makeText(this, "Could not save the item. Please try again.",
                            Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", (d, w) -> d.cancel());
        builder.show();
    }

    // ---- Row rendering ----

    /**
     * Builds one row and adds it to the grid.
     * Each row looks like: [Item Name] [-] [Qty] [+] [Del]
     * "position" is the row number, used for the alternating colors.
     */
    private void addRow(InventoryItem item, int position) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10));

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.setMargins(0, 0, 0, dpToPx(2));
        row.setLayoutParams(rowParams);

        // item name
        final TextView nameView = new TextView(this);
        nameView.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        nameView.setText(item.getName());
        nameView.setTextSize(14);

        // quantity
        final TextView qtyView = new TextView(this);
        qtyView.setLayoutParams(new LinearLayout.LayoutParams(
                dpToPx(40), LinearLayout.LayoutParams.WRAP_CONTENT));
        qtyView.setText(String.valueOf(item.getQuantity()));
        qtyView.setTextSize(14);
        qtyView.setGravity(Gravity.CENTER);

        // minus button
        Button minusBtn = makeSmallButton("-", 0xFF757575);
        minusBtn.setOnClickListener(v -> {
            int current = item.getQuantity();
            if (current <= 1) {
                // ask first, since taking the last unit deletes the item
                new AlertDialog.Builder(this)
                        .setTitle("Out of Stock")
                        .setMessage("Remove last unit of " + item.getName()
                                + "? This will delete it from inventory.")
                        .setPositiveButton("Remove", (d, w) -> {
                            if (removeItem(item)) {
                                Toast.makeText(this,
                                        item.getName() + " removed (out of stock).",
                                        Toast.LENGTH_LONG).show();
                                sendOutOfStockSms(item.getName());
                            }
                        })
                        .setNegativeButton("Keep", null)
                        .show();
            } else {
                changeQuantity(item, current - 1, row, nameView, qtyView);
            }
        });

        // plus button
        Button plusBtn = makeSmallButton("+", 0xFF388E3C);
        plusBtn.setOnClickListener(v -> {
            if (item.getQuantity() >= InventoryIndex.MAX_QUANTITY) {
                Toast.makeText(this, "Maximum quantity reached ("
                        + InventoryIndex.MAX_QUANTITY + ").", Toast.LENGTH_SHORT).show();
                return;
            }
            changeQuantity(item, item.getQuantity() + 1, row, nameView, qtyView);
        });

        // delete button (asks first)
        Button deleteBtn = makeSmallButton("Del", 0xFFB71C1C);
        deleteBtn.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Remove Item")
                        .setMessage("Remove " + item.getName() + " from inventory?")
                        .setPositiveButton("Remove", (d, w) -> {
                            if (removeItem(item)) {
                                Toast.makeText(this,
                                        item.getName() + " removed.",
                                        Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show());

        row.addView(nameView);
        row.addView(minusBtn);
        row.addView(qtyView);
        row.addView(plusBtn);
        row.addView(deleteBtn);

        applyStockStyling(row, nameView, qtyView, item.getQuantity(), position);
        dataContainer.addView(row);
    }

    // ---- update and delete (these go through the index so memory and SQLite match) ----

    /**
     * Applies a new quantity. In the normal view just this row is updated. In the
     * low-stock view the order depends on quantity, so the list is redrawn instead.
     */
    private void changeQuantity(InventoryItem item, int newQty, LinearLayout row,
                                TextView nameView, TextView qtyView) {
        boolean crossedIntoLowStock;
        try {
            crossedIntoLowStock = index.changeQuantity(item, newQty);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Could not save the change. Please try again.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (lowStockMode) {
            renderCurrentView();
        } else {
            qtyView.setText(String.valueOf(newQty));
            applyStockStyling(row, nameView, qtyView, newQty, dataContainer.indexOfChild(row));
        }

        if (crossedIntoLowStock) {
            alertLowStock(item.getName(), newQty);
        }
    }

    /** @return true if the item was removed. */
    private boolean removeItem(InventoryItem item) {
        try {
            index.remove(item);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Could not remove the item. Please try again.",
                    Toast.LENGTH_SHORT).show();
            return false;
        }
        renderCurrentView();
        return true;
    }

    // ---- row styling ----

    /**
     * Sets the row colors based on quantity.
     * Low stock gets an amber background with orange text. Everything else
     * alternates white and light gray.
     *
     * "position" is passed in because the original code used indexOfChild() before the
     * row was added to the screen, which returned -1, so the striping never showed on load.
     */
    private void applyStockStyling(LinearLayout row, TextView nameView,
                                   TextView qtyView, int qty, int position) {
        if (InventoryIndex.isLowStock(qty)) {
            row.setBackgroundColor(COLOR_LOW_STOCK_BG);
            qtyView.setTextColor(COLOR_LOW_STOCK_QTY);
            nameView.setTextColor(COLOR_LOW_STOCK_QTY);
        } else {
            row.setBackgroundColor(position % 2 == 0 ? COLOR_ROW_ODD : COLOR_ROW_EVEN);
            qtyView.setTextColor(COLOR_NORMAL_QTY);
            nameView.setTextColor(COLOR_NORMAL_QTY);
        }
    }

    // ---- SMS helpers ----

    private void alertLowStock(String itemName, int qty) {
        Toast.makeText(this,
                "Low stock: " + itemName + " (" + qty + " remaining)",
                Toast.LENGTH_SHORT).show();
        sendLowStockSms(itemName, qty);
    }

    private void sendLowStockSms(String itemName, int qty) {
        sendSms("Low stock alert: " + itemName +
                " only has " + qty + " units remaining.");
    }

    private void sendOutOfStockSms(String itemName) {
        sendSms("Out of stock: " + itemName +
                " has reached 0 units and was removed.");
    }

    /** Sends a text if the user allowed SMS. If not, it does nothing and the app keeps working. */
    private void sendSms(String message) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED) {
            try {
                // 5554 is the default emulator phone number
                SmsManager.getDefault().sendTextMessage(
                        "5554", null, message, null, null);
            } catch (Exception e) {
                // no SIM or emulator, so just skip it
            }
        }
    }

    // ---- UI helpers ----

    /** Makes one of the small colored buttons used in each row. */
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

    /** Converts dp to pixels for this screen. */
    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}

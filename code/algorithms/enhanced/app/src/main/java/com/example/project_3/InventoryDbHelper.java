package com.example.project_3;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles the SQLite database for the Inventory Manager app.
 * Stores login information and inventory items.
 *
 * Also handles database operations for InventoryIndex so the SQL
 * stays separate from the rest of the app.
 *
 * If the database version changes, the tables are recreated.
 */
public class InventoryDbHelper extends SQLiteOpenHelper implements InventoryIndex.Store {

    // Database metadata
    private static final String DATABASE_NAME    = "inventory_manager.db";
    private static final int    DATABASE_VERSION = 1;

    // Table: users
    public static final String TABLE_USERS          = "users";
    public static final String COL_USER_ID          = "user_id";
    public static final String COL_USERNAME         = "username";
    public static final String COL_USER_PASSWORD    = "password";

    private static final String SQL_CREATE_USERS =
            "CREATE TABLE " + TABLE_USERS + " (" +
                    COL_USER_ID       + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    COL_USERNAME      + " TEXT    NOT NULL UNIQUE, " +
                    COL_USER_PASSWORD + " TEXT    NOT NULL" +
                    ");";

    // Table: inventory
    public static final String TABLE_INVENTORY = "inventory";
    public static final String COL_ITEM_ID     = "item_id";
    public static final String COL_ITEM_NAME   = "item_name";
    public static final String COL_ITEM_QTY    = "quantity";

    private static final String SQL_CREATE_INVENTORY =
            "CREATE TABLE " + TABLE_INVENTORY + " (" +
                    COL_ITEM_ID   + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    COL_ITEM_NAME + " TEXT    NOT NULL, " +
                    COL_ITEM_QTY  + " INTEGER NOT NULL DEFAULT 0" +
                    ");";

    public InventoryDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_USERS);
        db.execSQL(SQL_CREATE_INVENTORY);
    }

    /** Runs when DATABASE_VERSION goes up. This erases all data, so it is only OK for development. */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_INVENTORY);
        onCreate(db);
    }

    // ---- InventoryIndex.Store methods (inventory table) ----

    /** One query for the whole table. InventoryIndex calls this once when the screen opens. */
    @Override
    public List<InventoryItem> loadAll() {
        List<InventoryItem> items = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_INVENTORY,
                new String[]{COL_ITEM_ID, COL_ITEM_NAME, COL_ITEM_QTY},
                null, null, null, null, null)) {
            int idCol   = cursor.getColumnIndexOrThrow(COL_ITEM_ID);
            int nameCol = cursor.getColumnIndexOrThrow(COL_ITEM_NAME);
            int qtyCol  = cursor.getColumnIndexOrThrow(COL_ITEM_QTY);
            while (cursor.moveToNext()) {
                items.add(new InventoryItem(
                        cursor.getLong(idCol),
                        cursor.getString(nameCol),
                        cursor.getInt(qtyCol)));
            }
        }
        return items;
    }

    /** Returns the new row id, or -1 if SQLite rejected the insert. */
    @Override
    public long insertItem(String name, int quantity) {
        ContentValues values = new ContentValues();
        values.put(COL_ITEM_NAME, name);
        values.put(COL_ITEM_QTY, quantity);
        return getWritableDatabase().insert(TABLE_INVENTORY, null, values);
    }

    @Override
    public void updateQuantity(long id, int quantity) {
        ContentValues values = new ContentValues();
        values.put(COL_ITEM_QTY, quantity);
        getWritableDatabase().update(
                TABLE_INVENTORY, values,
                COL_ITEM_ID + " = ?", new String[]{String.valueOf(id)});
    }

    @Override
    public void deleteItem(long id) {
        getWritableDatabase().delete(
                TABLE_INVENTORY,
                COL_ITEM_ID + " = ?", new String[]{String.valueOf(id)});
    }
}

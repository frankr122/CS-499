package com.example.project_3;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * InventoryDbHelper — SQLiteOpenHelper for the Inventory Manager app.
 *
 * Manages two tables:
 *  1. "users"     — stores login credentials (username, password).
 *  2. "inventory" — stores inventory items (name, quantity).
 *
 * Both tables are created once on first launch and persist across
 * app sessions. Upgrading the database version drops and recreates
 * all tables (dev policy; a production app would use ALTER TABLE
 * migrations instead).
 */
public class InventoryDbHelper extends SQLiteOpenHelper {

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

    /**
     * Called when DATABASE_VERSION is bumped. Drops and recreates tables.
     * Note: this erases all data — suitable for development only.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_INVENTORY);
        onCreate(db);
    }
}
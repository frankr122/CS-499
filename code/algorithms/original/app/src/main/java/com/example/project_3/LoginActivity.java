package com.example.project_3;

import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * LoginActivity — Entry point for the Inventory Manager app.
 *
 * Allows existing users to log in by checking credentials against SQLite.
 * Allows new users to create an account that persists in the database.
 * On successful login, navigates to SMSNotificationActivity.
 */
public class LoginActivity extends AppCompatActivity {

    private EditText usernameInput;
    private EditText passwordInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        usernameInput = findViewById(R.id.username_input);
        passwordInput = findViewById(R.id.password_input);

        Button loginButton         = findViewById(R.id.login_button);
        Button createAccountButton = findViewById(R.id.create_account_button);

        loginButton.setOnClickListener(v -> attemptLogin());
        createAccountButton.setOnClickListener(v -> createAccount());
    }

    /**
     * Validates the entered credentials against the "users" table in SQLite.
     * Navigates to SMSNotificationActivity on success.
     */
    private void attemptLogin() {
        String username = usernameInput.getText().toString().trim();
        String password = passwordInput.getText().toString().trim();

        if (TextUtils.isEmpty(username) || TextUtils.isEmpty(password)) {
            Toast.makeText(this,
                    "Please enter a username and password.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        InventoryDbHelper dbHelper = new InventoryDbHelper(this);
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        Cursor cursor = db.query(
                InventoryDbHelper.TABLE_USERS,
                new String[]{InventoryDbHelper.COL_USER_PASSWORD},
                InventoryDbHelper.COL_USERNAME + " = ?",
                new String[]{username},
                null, null, null
        );

        if (cursor.moveToFirst()) {
            String storedPassword = cursor.getString(
                    cursor.getColumnIndexOrThrow(
                            InventoryDbHelper.COL_USER_PASSWORD));

            if (storedPassword.equals(password)) {
                Toast.makeText(this,
                        "Login successful!", Toast.LENGTH_SHORT).show();
                cursor.close();
                db.close();
                startActivity(new Intent(this, SMSNotificationActivity.class));
                finish(); // Prevent returning to login with the Back button
            } else {
                Toast.makeText(this,
                        "Incorrect password. Please try again.",
                        Toast.LENGTH_SHORT).show();
                cursor.close();
                db.close();
            }
        } else {
            Toast.makeText(this,
                    "Account not found. Please create an account.",
                    Toast.LENGTH_SHORT).show();
            cursor.close();
            db.close();
        }
    }

    /**
     * Inserts a new username/password row into the "users" table.
     * Rejects duplicate usernames before inserting.
     */
    private void createAccount() {
        String username = usernameInput.getText().toString().trim();
        String password = passwordInput.getText().toString().trim();

        if (TextUtils.isEmpty(username) || TextUtils.isEmpty(password)) {
            Toast.makeText(this,
                    "Please enter a username and password to create an account.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        InventoryDbHelper dbHelper = new InventoryDbHelper(this);
        SQLiteDatabase db = dbHelper.getWritableDatabase();

        // Check for an existing account with the same username
        Cursor cursor = db.query(
                InventoryDbHelper.TABLE_USERS,
                new String[]{InventoryDbHelper.COL_USERNAME},
                InventoryDbHelper.COL_USERNAME + " = ?",
                new String[]{username},
                null, null, null
        );

        if (cursor.moveToFirst()) {
            Toast.makeText(this,
                    "An account with that username already exists.",
                    Toast.LENGTH_SHORT).show();
            cursor.close();
            db.close();
            return;
        }
        cursor.close();

        // Insert the new user record
        ContentValues values = new ContentValues();
        values.put(InventoryDbHelper.COL_USERNAME, username);
        values.put(InventoryDbHelper.COL_USER_PASSWORD, password);

        long rowId = db.insert(InventoryDbHelper.TABLE_USERS, null, values);
        db.close();

        if (rowId != -1) {
            Toast.makeText(this,
                    "Account created! You can now log in.",
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this,
                    "Error creating account. Please try again.",
                    Toast.LENGTH_SHORT).show();
        }
    }
}
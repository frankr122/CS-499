package com.example.project_3;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/**
 * SMSNotificationActivity — Permission gate between login and the inventory grid.
 *
 * Shown once after a successful login. Explains what SMS notifications are
 * used for and lets the user allow or skip them.
 *
 * Behavior:
 *  - "Allow" → triggers the OS permission dialog.
 *      Granted → navigate to DataGridActivity; SMS alerts will fire.
 *      Denied  → navigate to DataGridActivity; SMS calls silently no-op.
 *  - "Continue Without" → navigate to DataGridActivity; SMS disabled.
 *
 * The app is fully functional regardless of the user's choice.
 */
public class SMSNotificationActivity extends AppCompatActivity {

    // Request code used to identify the result in onRequestPermissionsResult
    private static final int SMS_PERMISSION_REQUEST_CODE = 101;

    // Displays the current SMS permission state to the user
    private TextView permissionStatusView;

    // -------------------------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sms_notification);

        permissionStatusView = findViewById(R.id.permission_status);
        Button requestPermissionButton = findViewById(R.id.request_permission_button);
        Button denyPermissionButton    = findViewById(R.id.deny_permission_button);

        // Reflect the real permission state as soon as the screen opens
        updatePermissionStatusLabel();

        requestPermissionButton.setOnClickListener(v -> requestSmsPermission());
        denyPermissionButton.setOnClickListener(v -> proceedWithoutNotifications());
    }

    // -------------------------------------------------------------------------
    // Permission request
    // -------------------------------------------------------------------------

    /**
     * Checks the current SEND_SMS permission state.
     * Already granted  → update label and navigate forward immediately.
     * Not yet granted  → trigger the OS permission dialog.
     */
    private void requestSmsPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED) {
            permissionStatusView.setText("Permission Status: Granted");
            Toast.makeText(this,
                    "SMS notifications are already enabled.",
                    Toast.LENGTH_SHORT).show();
            navigateToDataGrid();
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.SEND_SMS},
                    SMS_PERMISSION_REQUEST_CODE
            );
        }
    }

    // -------------------------------------------------------------------------
    // Permission result callback
    // -------------------------------------------------------------------------

    /**
     * Called by Android after the user responds to the permission dialog.
     * The app navigates to the inventory grid in both cases.
     * SMS features are skipped gracefully if permission was denied.
     *
     * @param requestCode  Matches SMS_PERMISSION_REQUEST_CODE for our request.
     * @param permissions  The permissions that were requested.
     * @param grantResults PERMISSION_GRANTED or PERMISSION_DENIED per permission.
     */
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == SMS_PERMISSION_REQUEST_CODE) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;

            if (granted) {
                permissionStatusView.setText("Permission Status: Granted");
                Toast.makeText(this,
                        "SMS notifications enabled! You will receive " +
                                "low-inventory alerts.",
                        Toast.LENGTH_LONG).show();
            } else {
                // App continues to work normally without SMS
                permissionStatusView.setText("Permission Status: Denied");
                Toast.makeText(this,
                        "SMS notifications disabled. The app will " +
                                "continue to work normally.",
                        Toast.LENGTH_LONG).show();
            }
            navigateToDataGrid();
        }
    }

    // -------------------------------------------------------------------------
    // Skip path
    // -------------------------------------------------------------------------

    /**
     * Handles the "Continue Without Notifications" button.
     * Updates the on-screen label and goes directly to the inventory grid.
     */
    private void proceedWithoutNotifications() {
        permissionStatusView.setText("Permission Status: Skipped");
        Toast.makeText(this,
                "You can enable SMS notifications later in your device settings.",
                Toast.LENGTH_SHORT).show();
        navigateToDataGrid();
    }

    // -------------------------------------------------------------------------
    // Navigation
    // -------------------------------------------------------------------------

    /**
     * Starts DataGridActivity after the SMS permission decision is made.
     * Does not call finish() — allows the user to press Back and return here.
     */
    private void navigateToDataGrid() {
        startActivity(new Intent(this, DataGridActivity.class));
    }

    // -------------------------------------------------------------------------
    // UI helpers
    // -------------------------------------------------------------------------

    /**
     * Sets the permission status label to reflect the actual current state.
     * Called in onCreate() so the label is accurate even when returning here.
     */
    private void updatePermissionStatusLabel() {
        boolean granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED;
        permissionStatusView.setText(granted
                ? "Permission Status: Granted"
                : "Permission Status: Not Requested");
    }
}
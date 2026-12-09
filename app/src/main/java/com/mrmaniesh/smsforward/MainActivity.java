package com.mrmaniesh.smsforward;

import android.app.Activity;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Main configuration screen for setting the target phone number,
 * granting runtime permissions, switching Light/Dark themes, and controlling the foreground service.
 */
public class MainActivity extends Activity {

    private static final int REQ_CODE_PERMISSIONS = 101;

    private Button btnAbout;
    private Button btnThemeToggle;
    private TextView tvStatusBadge;
    private TextView tvServiceStatus;
    private TextView tvServiceSubtitle;
    private Button btnToggleService;

    private EditText etTargetNumber;
    private TextView tvCurrentTarget;
    private Button btnSaveNumber;

    private TextView tvPermReceiveBadge;
    private TextView tvPermSendBadge;
    private LinearLayout layoutPermNotifRow;
    private TextView tvPermNotifBadge;
    private Button btnGrantPermissions;
    private Button btnOpenSettings;
    private Button btnPermissionGuide;

    private TextView tvLogs;
    private Button btnClearLog;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshUi();
        }
    };

    private boolean receiverRegistered = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bindViews();
        loadSavedNumber();
        wireListeners();
        refreshUi();

        if (!PermissionHelper.hasAllRequiredPermissions(this)) {
            requestMissingPermissions();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(PrefsHelper.ACTION_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stateReceiver, filter);
        }
        receiverRegistered = true;
        refreshUi();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (receiverRegistered) {
            unregisterReceiver(stateReceiver);
            receiverRegistered = false;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CODE_PERMISSIONS) {
            refreshUi();
            if (PermissionHelper.hasSmsPermissions(this)) {
                Toast.makeText(this, "SMS permissions granted.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this,
                        "RECEIVE_SMS and SEND_SMS permissions are required.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void cycleThemeMode() {
        int current = PrefsHelper.getThemeMode(this);
        int next;
        if (current == PrefsHelper.THEME_SYSTEM) {
            next = PrefsHelper.THEME_LIGHT;
        } else if (current == PrefsHelper.THEME_LIGHT) {
            next = PrefsHelper.THEME_DARK;
        } else {
            next = PrefsHelper.THEME_SYSTEM;
        }
        PrefsHelper.setThemeMode(this, next);
        recreate();
    }

    private void bindViews() {
        btnAbout = findViewById(R.id.btnAbout);
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        tvStatusBadge = findViewById(R.id.tvStatusBadge);
        tvServiceStatus = findViewById(R.id.tvServiceStatus);
        tvServiceSubtitle = findViewById(R.id.tvServiceSubtitle);
        btnToggleService = findViewById(R.id.btnToggleService);

        etTargetNumber = findViewById(R.id.etTargetNumber);
        tvCurrentTarget = findViewById(R.id.tvCurrentTarget);
        btnSaveNumber = findViewById(R.id.btnSaveNumber);

        tvPermReceiveBadge = findViewById(R.id.tvPermReceiveBadge);
        tvPermSendBadge = findViewById(R.id.tvPermSendBadge);
        layoutPermNotifRow = findViewById(R.id.layoutPermNotifRow);
        tvPermNotifBadge = findViewById(R.id.tvPermNotifBadge);
        btnGrantPermissions = findViewById(R.id.btnGrantPermissions);
        btnOpenSettings = findViewById(R.id.btnOpenSettings);
        btnPermissionGuide = findViewById(R.id.btnPermissionGuide);

        tvLogs = findViewById(R.id.tvLogs);
        btnClearLog = findViewById(R.id.btnClearLog);
    }

    private void loadSavedNumber() {
        String saved = PrefsHelper.getTargetNumber(this);
        if (!TextUtils.isEmpty(saved)) {
            etTargetNumber.setText(saved);
        }
    }

    private void wireListeners() {
        btnAbout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AboutActivity.class));
            }
        });

        btnThemeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleThemeMode();
            }
        });

        btnGrantPermissions.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestMissingPermissions();
            }
        });

        btnOpenSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAppSettings();
            }
        });

        btnPermissionGuide.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPermissionGuideDialog();
            }
        });

        btnSaveNumber.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveTargetNumberFromInput(true);
            }
        });

        btnToggleService.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleForwardingService();
            }
        });

        btnClearLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PrefsHelper.clearLogs(MainActivity.this);
            }
        });
    }

    private boolean saveTargetNumberFromInput(boolean showToast) {
        String input = etTargetNumber.getText().toString().trim();
        if (!PrefsHelper.isValidPhoneNumber(input)) {
            if (showToast) {
                Toast.makeText(this, "Enter a valid target phone number.", Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        PrefsHelper.setTargetNumber(this, input);
        SmsForwarderService.refreshNotificationIfRunning(this);
        if (showToast) {
            Toast.makeText(this, "Target number saved: " + input, Toast.LENGTH_SHORT).show();
        }
        refreshUi();
        return true;
    }

    private void toggleForwardingService() {
        boolean currentlyActive = SmsForwarderService.isRunning()
                || PrefsHelper.isForwardingEnabled(this);

        if (currentlyActive) {
            PrefsHelper.setForwardingEnabled(this, false);
            SmsForwarderService.stop(this);
            PrefsHelper.appendLog(this, "Foreground service stopped by user.");
            refreshUi();
            return;
        }

        if (!PermissionHelper.hasSmsPermissions(this)) {
            Toast.makeText(this, "Please grant SMS permissions first.", Toast.LENGTH_LONG).show();
            requestMissingPermissions();
            return;
        }

        if (!PermissionHelper.hasNotificationPermission(this)) {
            Toast.makeText(this,
                    "Notification permission recommended so the foreground alert is visible.",
                    Toast.LENGTH_SHORT).show();
            requestMissingPermissions();
            return;
        }

        String input = etTargetNumber.getText().toString().trim();
        if (!TextUtils.isEmpty(input)) {
            if (!saveTargetNumberFromInput(false)) {
                Toast.makeText(this, "Enter a valid target phone number.", Toast.LENGTH_SHORT).show();
                return;
            }
        } else if (!PrefsHelper.isValidPhoneNumber(PrefsHelper.getTargetNumber(this))) {
            Toast.makeText(this, "Set a target phone number before starting.", Toast.LENGTH_SHORT).show();
            return;
        }

        PrefsHelper.setForwardingEnabled(this, true);
        SmsForwarderService.start(this);
        refreshUi();
    }

    private void requestMissingPermissions() {
        String[] missing = PermissionHelper.getMissingPermissions(this);
        if (missing.length == 0) {
            Toast.makeText(this, "All required permissions are already granted.", Toast.LENGTH_SHORT).show();
            refreshUi();
            return;
        }
        requestPermissions(missing, REQ_CODE_PERMISSIONS);
    }

    private void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.fromParts("package", getPackageName(), null));
        startActivity(intent);
    }

    private void showPermissionGuideDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_permission_guide);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.92f);
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            View decor = window.getDecorView();
            if (decor != null) {
                decor.setPadding(0, 0, 0, 0);
            }
        }

        ImageView ivGuide = dialog.findViewById(R.id.ivPermissionGuide);
        if (ivGuide != null) {
            int maxImgHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.58f);
            ivGuide.setMaxHeight(maxImgHeight);
        }

        Button btnOpen = dialog.findViewById(R.id.btnGuideOpenSettings);
        Button btnClose = dialog.findViewById(R.id.btnGuideClose);

        btnOpen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                openAppSettings();
            }
        });

        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        dialog.show();
    }

    private void refreshUi() {
        int themeMode = PrefsHelper.getThemeMode(this);
        if (themeMode == PrefsHelper.THEME_LIGHT) {
            btnThemeToggle.setText("Theme: Light");
        } else if (themeMode == PrefsHelper.THEME_DARK) {
            btnThemeToggle.setText("Theme: Dark");
        } else {
            btnThemeToggle.setText("Theme: Auto");
        }

        boolean serviceRunning = SmsForwarderService.isRunning();
        boolean forwardingEnabled = PrefsHelper.isForwardingEnabled(this);
        String target = PrefsHelper.getTargetNumber(this);

        if (serviceRunning) {
            tvStatusBadge.setText("ACTIVE");
            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_success);
            tvStatusBadge.setTextColor(resolveAttrColor(R.attr.zvBadgeSuccessText));
            tvServiceStatus.setText("Active");
            tvServiceSubtitle.setText(TextUtils.isEmpty(target)
                    ? "Listening for incoming SMS (no target number set)."
                    : "Forwarding all incoming SMS to " + target);
        } else if (forwardingEnabled) {
            tvStatusBadge.setText("ENABLED");
            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_warn);
            tvStatusBadge.setTextColor(resolveAttrColor(R.attr.zvBadgeWarnText));
            tvServiceStatus.setText("Restarting");
            tvServiceSubtitle.setText("Tap Start Forwarding to ensure the foreground service is running.");
        } else {
            tvStatusBadge.setText("STOPPED");
            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_muted);
            tvStatusBadge.setTextColor(resolveAttrColor(R.attr.zvBadgeMutedText));
            tvServiceStatus.setText("Inactive");
            tvServiceSubtitle.setText("Save a target phone number and tap Start Forwarding.");
        }

        updatePermissionBadge(tvPermReceiveBadge, PermissionHelper.hasReceiveSmsPermission(this));
        updatePermissionBadge(tvPermSendBadge, PermissionHelper.hasSendSmsPermission(this));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            layoutPermNotifRow.setVisibility(View.VISIBLE);
            updatePermissionBadge(tvPermNotifBadge, PermissionHelper.hasNotificationPermission(this));
        } else {
            layoutPermNotifRow.setVisibility(View.GONE);
        }

        boolean allGranted = PermissionHelper.hasAllRequiredPermissions(this);
        btnGrantPermissions.setEnabled(!allGranted);
        btnGrantPermissions.setAlpha(allGranted ? 0.45f : 1.0f);

        tvCurrentTarget.setText(TextUtils.isEmpty(target)
                ? "Current target: Not configured"
                : "Current target: " + target);

        boolean active = serviceRunning || forwardingEnabled;
        btnToggleService.setText(active ? R.string.stop_service : R.string.start_service);

        String logs = PrefsHelper.getLogs(this);
        tvLogs.setText(TextUtils.isEmpty(logs) ? getString(R.string.no_logs) : logs);
    }

    private void updatePermissionBadge(TextView badge, boolean granted) {
        if (granted) {
            badge.setText("Granted");
            badge.setBackgroundResource(R.drawable.bg_badge_success);
            badge.setTextColor(resolveAttrColor(R.attr.zvBadgeSuccessText));
        } else {
            badge.setText("Missing");
            badge.setBackgroundResource(R.drawable.bg_badge_warn);
            badge.setTextColor(resolveAttrColor(R.attr.zvBadgeWarnText));
        }
    }

    private int resolveAttrColor(int attrResId) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attrResId, tv, true)) {
            return tv.data;
        }
        return 0xFF111318;
    }
}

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
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Main screen with 3-tab floating pill navigation (Home, Setup, Activity)
 * and segmented setup views for SMS, Email (Gmail), and Permissions.
 */
public class MainActivity extends Activity {

    private static final int REQ_CODE_PERMISSIONS = 101;
    private static final String GOOGLE_APP_PASSWORDS_URL = "https://myaccount.google.com/apppasswords";

    private static final int TAB_HOME = 0;
    private static final int TAB_SETUP = 1;
    private static final int TAB_ACTIVITY = 2;

    private static final int SETUP_SMS = 0;
    private static final int SETUP_EMAIL = 1;
    private static final int SETUP_PERMISSIONS = 2;

    private static final String STATE_TAB = "state_tab";
    private static final String STATE_SETUP_SECTION = "state_setup_section";
    private static final int BRAND_RED = 0xFFEE3C26;

    // Header
    private Button btnAbout;
    private Button btnThemeToggle;

    // Tab containers
    private LinearLayout tabHome;
    private LinearLayout tabSetup;
    private LinearLayout tabActivity;

    // Bottom navigation
    private LinearLayout navHome;
    private LinearLayout navSetup;
    private LinearLayout navActivity;
    private ImageView ivNavHome;
    private ImageView ivNavSetup;
    private ImageView ivNavActivity;
    private TextView tvNavHome;
    private TextView tvNavSetup;
    private TextView tvNavActivity;

    // Home views
    private TextView tvStatusBadge;
    private TextView tvServiceStatus;
    private TextView tvServiceSubtitle;
    private Button btnToggleService;
    private LinearLayout rowHomeSms;
    private LinearLayout rowHomeEmail;
    private TextView tvHomeSmsSummary;
    private TextView tvHomeEmailSummary;
    private Switch swSmsEnabled;
    private Switch swEmailEnabled;
    private LinearLayout cardHomePermissionAlert;

    // Setup segments & sections
    private Button segSms;
    private Button segEmail;
    private Button segPermissions;
    private LinearLayout sectionSetupSms;
    private LinearLayout sectionSetupEmail;
    private LinearLayout sectionSetupPermissions;

    // Setup: SMS
    private EditText etTargetNumber;
    private TextView tvCurrentTarget;
    private Button btnSaveNumber;

    // Setup: Email
    private TextView tvCurrentEmail;
    private EditText etGmailAddress;
    private EditText etGmailAppPassword;
    private EditText etEmailRecipient;
    private Button btnSaveEmail;
    private Button btnTestEmail;
    private Button btnGmailGuide;

    // Setup: Permissions
    private TextView tvPermReceiveBadge;
    private TextView tvPermSendBadge;
    private LinearLayout layoutPermNotifRow;
    private TextView tvPermNotifBadge;
    private Button btnGrantPermissions;
    private Button btnOpenSettings;
    private Button btnPermissionGuide;

    // Activity tab
    private TextView tvLogs;
    private Button btnClearLog;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshUi();
        }
    };

    private boolean receiverRegistered = false;
    private boolean suppressSwitchCallbacks = false;
    private int activeTab = TAB_HOME;
    private int activeSetupSection = SETUP_SMS;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_TAB, TAB_HOME);
            activeSetupSection = savedInstanceState.getInt(STATE_SETUP_SECTION, SETUP_SMS);
        }

        bindViews();
        loadSavedInputs();
        wireListeners();
        selectTab(activeTab);
        selectSetupSection(activeSetupSection);
        refreshUi();

        if (!PermissionHelper.hasAllRequiredPermissions(this)) {
            requestMissingPermissions();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, activeTab);
        outState.putInt(STATE_SETUP_SECTION, activeSetupSection);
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
                        "SMS permissions are required to listen for and forward SMS.",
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

        tabHome = findViewById(R.id.tabHome);
        tabSetup = findViewById(R.id.tabSetup);
        tabActivity = findViewById(R.id.tabActivity);

        navHome = findViewById(R.id.navHome);
        navSetup = findViewById(R.id.navSetup);
        navActivity = findViewById(R.id.navActivity);
        ivNavHome = findViewById(R.id.ivNavHome);
        ivNavSetup = findViewById(R.id.ivNavSetup);
        ivNavActivity = findViewById(R.id.ivNavActivity);
        tvNavHome = findViewById(R.id.tvNavHome);
        tvNavSetup = findViewById(R.id.tvNavSetup);
        tvNavActivity = findViewById(R.id.tvNavActivity);

        tvStatusBadge = findViewById(R.id.tvStatusBadge);
        tvServiceStatus = findViewById(R.id.tvServiceStatus);
        tvServiceSubtitle = findViewById(R.id.tvServiceSubtitle);
        btnToggleService = findViewById(R.id.btnToggleService);
        rowHomeSms = findViewById(R.id.rowHomeSms);
        rowHomeEmail = findViewById(R.id.rowHomeEmail);
        tvHomeSmsSummary = findViewById(R.id.tvHomeSmsSummary);
        tvHomeEmailSummary = findViewById(R.id.tvHomeEmailSummary);
        swSmsEnabled = findViewById(R.id.swSmsEnabled);
        swEmailEnabled = findViewById(R.id.swEmailEnabled);
        cardHomePermissionAlert = findViewById(R.id.cardHomePermissionAlert);

        segSms = findViewById(R.id.segSms);
        segEmail = findViewById(R.id.segEmail);
        segPermissions = findViewById(R.id.segPermissions);
        sectionSetupSms = findViewById(R.id.sectionSetupSms);
        sectionSetupEmail = findViewById(R.id.sectionSetupEmail);
        sectionSetupPermissions = findViewById(R.id.sectionSetupPermissions);

        etTargetNumber = findViewById(R.id.etTargetNumber);
        tvCurrentTarget = findViewById(R.id.tvCurrentTarget);
        btnSaveNumber = findViewById(R.id.btnSaveNumber);

        tvCurrentEmail = findViewById(R.id.tvCurrentEmail);
        etGmailAddress = findViewById(R.id.etGmailAddress);
        etGmailAppPassword = findViewById(R.id.etGmailAppPassword);
        etEmailRecipient = findViewById(R.id.etEmailRecipient);
        btnSaveEmail = findViewById(R.id.btnSaveEmail);
        btnTestEmail = findViewById(R.id.btnTestEmail);
        btnGmailGuide = findViewById(R.id.btnGmailGuide);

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

    private void loadSavedInputs() {
        String savedNumber = PrefsHelper.getTargetNumber(this);
        if (!TextUtils.isEmpty(savedNumber)) {
            etTargetNumber.setText(savedNumber);
        }

        String savedGmail = PrefsHelper.getGmailAddress(this);
        if (!TextUtils.isEmpty(savedGmail)) {
            etGmailAddress.setText(savedGmail);
        }

        String savedPassword = PrefsHelper.getGmailAppPassword(this);
        if (!TextUtils.isEmpty(savedPassword)) {
            etGmailAppPassword.setText(savedPassword);
        }

        String savedRecipient = PrefsHelper.getEmailRecipient(this);
        if (!TextUtils.isEmpty(savedRecipient)) {
            etEmailRecipient.setText(savedRecipient);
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

        navHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(TAB_HOME);
            }
        });

        navSetup.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(TAB_SETUP);
            }
        });

        navActivity.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(TAB_ACTIVITY);
            }
        });

        rowHomeSms.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSetupSection(SETUP_SMS);
            }
        });

        rowHomeEmail.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSetupSection(SETUP_EMAIL);
            }
        });

        cardHomePermissionAlert.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSetupSection(SETUP_PERMISSIONS);
            }
        });

        segSms.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectSetupSection(SETUP_SMS);
            }
        });

        segEmail.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectSetupSection(SETUP_EMAIL);
            }
        });

        segPermissions.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectSetupSection(SETUP_PERMISSIONS);
            }
        });

        swSmsEnabled.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (suppressSwitchCallbacks) {
                    return;
                }
                PrefsHelper.setSmsChannelEnabled(MainActivity.this, isChecked);
                SmsForwarderService.refreshNotificationIfRunning(MainActivity.this);
            }
        });

        swEmailEnabled.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (suppressSwitchCallbacks) {
                    return;
                }
                PrefsHelper.setEmailChannelEnabled(MainActivity.this, isChecked);
                SmsForwarderService.refreshNotificationIfRunning(MainActivity.this);
            }
        });

        btnSaveNumber.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveTargetNumberFromInput(true);
            }
        });

        btnSaveEmail.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveEmailSettingsFromInput(true);
            }
        });

        btnTestEmail.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendTestEmail();
            }
        });

        btnGmailGuide.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGmailGuideDialog();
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

    private void openSetupSection(int section) {
        selectTab(TAB_SETUP);
        selectSetupSection(section);
    }

    private void selectTab(int tab) {
        activeTab = tab;
        tabHome.setVisibility(tab == TAB_HOME ? View.VISIBLE : View.GONE);
        tabSetup.setVisibility(tab == TAB_SETUP ? View.VISIBLE : View.GONE);
        tabActivity.setVisibility(tab == TAB_ACTIVITY ? View.VISIBLE : View.GONE);

        int mutedColor = resolveAttrColor(R.attr.zvTextSecondary);
        updateNavItem(navHome, ivNavHome, tvNavHome, tab == TAB_HOME, mutedColor);
        updateNavItem(navSetup, ivNavSetup, tvNavSetup, tab == TAB_SETUP, mutedColor);
        updateNavItem(navActivity, ivNavActivity, tvNavActivity, tab == TAB_ACTIVITY, mutedColor);
    }

    private void updateNavItem(
            LinearLayout item,
            ImageView icon,
            TextView label,
            boolean selected,
            int mutedColor) {
        if (selected) {
            item.setBackgroundResource(R.drawable.bg_nav_pill_active);
            icon.setColorFilter(BRAND_RED);
            label.setTextColor(BRAND_RED);
        } else {
            item.setBackgroundColor(Color.TRANSPARENT);
            icon.setColorFilter(mutedColor);
            label.setTextColor(mutedColor);
        }
    }

    private void selectSetupSection(int section) {
        activeSetupSection = section;
        sectionSetupSms.setVisibility(section == SETUP_SMS ? View.VISIBLE : View.GONE);
        sectionSetupEmail.setVisibility(section == SETUP_EMAIL ? View.VISIBLE : View.GONE);
        sectionSetupPermissions.setVisibility(section == SETUP_PERMISSIONS ? View.VISIBLE : View.GONE);

        int mutedColor = resolveAttrColor(R.attr.zvTextSecondary);
        updateSegmentButton(segSms, section == SETUP_SMS, mutedColor);
        updateSegmentButton(segEmail, section == SETUP_EMAIL, mutedColor);
        updateSegmentButton(segPermissions, section == SETUP_PERMISSIONS, mutedColor);
    }

    private void updateSegmentButton(Button button, boolean selected, int mutedColor) {
        if (selected) {
            button.setBackgroundResource(R.drawable.bg_segment_active);
            button.setTextColor(Color.WHITE);
        } else {
            button.setBackgroundColor(Color.TRANSPARENT);
            button.setTextColor(mutedColor);
        }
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

    private boolean saveEmailSettingsFromInput(boolean showToast) {
        String gmail = etGmailAddress.getText().toString().trim();
        String password = etGmailAppPassword.getText().toString();
        String recipient = etEmailRecipient.getText().toString().trim();

        if (!PrefsHelper.isValidEmail(gmail)) {
            if (showToast) {
                Toast.makeText(this, "Enter a valid Sender Gmail ID.", Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        if (!PrefsHelper.isValidAppPassword(password)) {
            if (showToast) {
                Toast.makeText(this,
                        "Enter your 16-character Gmail App Password.",
                        Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        if (!PrefsHelper.isValidEmail(recipient)) {
            if (showToast) {
                Toast.makeText(this, "Enter a valid Forward To email address.", Toast.LENGTH_SHORT).show();
            }
            return false;
        }

        PrefsHelper.setEmailSettings(this, gmail, password, recipient);
        SmsForwarderService.refreshNotificationIfRunning(this);
        if (showToast) {
            Toast.makeText(this,
                    "Gmail settings saved -> " + PrefsHelper.getEffectiveEmailRecipient(this),
                    Toast.LENGTH_SHORT).show();
        }
        refreshUi();
        return true;
    }

    private void sendTestEmail() {
        if (!saveEmailSettingsFromInput(false)) {
            saveEmailSettingsFromInput(true);
            return;
        }
        btnTestEmail.setEnabled(false);
        btnTestEmail.setText("Sending...");
        EmailForwarder.sendTestEmailAsync(this, new EmailForwarder.TestCallback() {
            @Override
            public void onResult(boolean success, String message) {
                btnTestEmail.setEnabled(true);
                btnTestEmail.setText(R.string.test_email);
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                refreshUi();
            }
        });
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

        boolean smsOn = PrefsHelper.isSmsChannelEnabled(this);
        boolean emailOn = PrefsHelper.isEmailChannelEnabled(this);
        if (!smsOn && !emailOn) {
            Toast.makeText(this,
                    "Enable Forward via SMS and/or Forward via Email first.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (!PermissionHelper.hasReceiveSmsPermission(this)
                || (smsOn && !PermissionHelper.hasSendSmsPermission(this))) {
            Toast.makeText(this, "Please grant required SMS permissions first.", Toast.LENGTH_LONG).show();
            openSetupSection(SETUP_PERMISSIONS);
            requestMissingPermissions();
            return;
        }

        if (!PermissionHelper.hasNotificationPermission(this)) {
            Toast.makeText(this,
                    "Notification permission recommended so the foreground alert is visible.",
                    Toast.LENGTH_SHORT).show();
            openSetupSection(SETUP_PERMISSIONS);
            requestMissingPermissions();
            return;
        }

        if (smsOn) {
            String phoneInput = etTargetNumber.getText().toString().trim();
            if (!TextUtils.isEmpty(phoneInput)) {
                if (!saveTargetNumberFromInput(false)) {
                    openSetupSection(SETUP_SMS);
                    Toast.makeText(this, "Enter a valid target phone number.", Toast.LENGTH_SHORT).show();
                    return;
                }
            } else if (!PrefsHelper.isValidPhoneNumber(PrefsHelper.getTargetNumber(this))) {
                openSetupSection(SETUP_SMS);
                Toast.makeText(this, "Set a target phone number before starting SMS forwarding.", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        if (emailOn) {
            String gmailInput = etGmailAddress.getText().toString().trim();
            String passInput = etGmailAppPassword.getText().toString();
            String recipientInput = etEmailRecipient.getText().toString().trim();
            if (!TextUtils.isEmpty(gmailInput)
                    || !TextUtils.isEmpty(passInput)
                    || !TextUtils.isEmpty(recipientInput)) {
                if (!saveEmailSettingsFromInput(false)) {
                    openSetupSection(SETUP_EMAIL);
                    saveEmailSettingsFromInput(true);
                    return;
                }
            } else if (!PrefsHelper.isEmailConfigured(this)) {
                openSetupSection(SETUP_EMAIL);
                Toast.makeText(this,
                        "Enter Gmail ID, App Password, and Forward To email before starting.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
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

    private void openGoogleAppPasswords() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_APP_PASSWORDS_URL));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this,
                    "Open myaccount.google.com/apppasswords in your browser.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showPermissionGuideDialog() {
        showImageGuideDialog(
                R.layout.dialog_permission_guide,
                R.id.ivPermissionGuide,
                R.id.btnGuideOpenSettings,
                R.id.btnGuideClose,
                new Runnable() {
                    @Override
                    public void run() {
                        openAppSettings();
                    }
                }
        );
    }

    private void showGmailGuideDialog() {
        showImageGuideDialog(
                R.layout.dialog_gmail_guide,
                R.id.ivGmailGuide,
                R.id.btnGuideOpenGoogle,
                R.id.btnGmailGuideClose,
                new Runnable() {
                    @Override
                    public void run() {
                        openGoogleAppPasswords();
                    }
                }
        );
    }

    private void showImageGuideDialog(
            int layoutResId,
            int imageViewId,
            int primaryBtnId,
            int closeBtnId,
            final Runnable onPrimaryAction) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(layoutResId);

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

        ImageView ivGuide = dialog.findViewById(imageViewId);
        if (ivGuide != null) {
            int maxImgHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.58f);
            ivGuide.setMaxHeight(maxImgHeight);
        }

        Button btnPrimary = dialog.findViewById(primaryBtnId);
        Button btnClose = dialog.findViewById(closeBtnId);

        btnPrimary.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                if (onPrimaryAction != null) {
                    onPrimaryAction.run();
                }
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
            btnThemeToggle.setText("Light");
        } else if (themeMode == PrefsHelper.THEME_DARK) {
            btnThemeToggle.setText("Dark");
        } else {
            btnThemeToggle.setText("Auto");
        }

        boolean smsOn = PrefsHelper.isSmsChannelEnabled(this);
        boolean emailOn = PrefsHelper.isEmailChannelEnabled(this);

        suppressSwitchCallbacks = true;
        swSmsEnabled.setChecked(smsOn);
        swEmailEnabled.setChecked(emailOn);
        suppressSwitchCallbacks = false;

        boolean serviceRunning = SmsForwarderService.isRunning();
        boolean forwardingEnabled = PrefsHelper.isForwardingEnabled(this);
        String targetNumber = PrefsHelper.getTargetNumber(this);
        String targetEmail = PrefsHelper.getEffectiveEmailRecipient(this);

        if (serviceRunning) {
            tvStatusBadge.setText("ACTIVE");
            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_success);
            tvStatusBadge.setTextColor(resolveAttrColor(R.attr.zvBadgeSuccessText));
            tvServiceStatus.setText("Active");
            tvServiceSubtitle.setText(buildActiveSubtitle(smsOn, emailOn, targetNumber, targetEmail));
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
            tvServiceSubtitle.setText("Choose your channels below and tap Start Forwarding.");
        }

        // Home channel row summaries
        if (TextUtils.isEmpty(targetNumber)) {
            tvHomeSmsSummary.setText("Tap to set target number (works offline)");
        } else {
            tvHomeSmsSummary.setText((smsOn ? "Sending to " : "Paused • ") + targetNumber);
        }

        if (PrefsHelper.isEmailConfigured(this)) {
            tvHomeEmailSummary.setText((emailOn ? "Sending to " : "Paused • ") + targetEmail);
        } else {
            tvHomeEmailSummary.setText("Tap to set Gmail ID, App Password & recipient");
        }

        boolean needsPermissions = !PermissionHelper.hasRequiredPermissionsForActiveChannels(this)
                || !PermissionHelper.hasNotificationPermission(this);
        cardHomePermissionAlert.setVisibility(needsPermissions ? View.VISIBLE : View.GONE);

        // Setup Permissions badges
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

        tvCurrentTarget.setText(TextUtils.isEmpty(targetNumber)
                ? "Current target: Not configured"
                : "Current target: " + targetNumber);

        if (PrefsHelper.isEmailConfigured(this)) {
            tvCurrentEmail.setText("From " + PrefsHelper.getGmailAddress(this)
                    + " -> " + targetEmail);
        } else {
            tvCurrentEmail.setText("Current email: Not configured");
        }

        boolean active = serviceRunning || forwardingEnabled;
        btnToggleService.setText(active ? R.string.stop_service : R.string.start_service);

        String logs = PrefsHelper.getLogs(this);
        tvLogs.setText(TextUtils.isEmpty(logs) ? getString(R.string.no_logs) : logs);
    }

    private static String buildActiveSubtitle(
            boolean smsOn,
            boolean emailOn,
            String targetNumber,
            String targetEmail) {
        if (smsOn && emailOn && !TextUtils.isEmpty(targetNumber) && !TextUtils.isEmpty(targetEmail)) {
            return "SMS (" + targetNumber + ") + Email (" + targetEmail + ")";
        }
        if (smsOn && !TextUtils.isEmpty(targetNumber)) {
            return "Forwarding incoming SMS to " + targetNumber;
        }
        if (emailOn && !TextUtils.isEmpty(targetEmail)) {
            return "Forwarding incoming SMS to " + targetEmail;
        }
        return "Listening for incoming SMS (configure a target in Setup).";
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

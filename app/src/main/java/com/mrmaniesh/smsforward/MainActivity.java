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
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Main screen with 3-tab floating pill navigation (Home, Setup, Activity)
 * and segmented setup views for SMS, Email, Rules (Filters/Dual-SIM/Routing/Format), and Perms.
 */
public class MainActivity extends Activity {

    private static final int REQ_CODE_PERMISSIONS = 101;
    private static final String GOOGLE_APP_PASSWORDS_URL = "https://myaccount.google.com/apppasswords";

    private static final int TAB_HOME = 0;
    private static final int TAB_SETUP = 1;
    private static final int TAB_ACTIVITY = 2;

    private static final int SETUP_SMS = 0;
    private static final int SETUP_EMAIL = 1;
    private static final int SETUP_RULES = 2;
    private static final int SETUP_PERMISSIONS = 3;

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
    private TextView tvStatForwarded;
    private TextView tvStatFiltered;
    private LinearLayout cardHomePendingEmails;
    private TextView tvHomePendingTitle;
    private Button btnHomeRetryEmails;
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
    private Button segRules;
    private Button segPermissions;
    private LinearLayout sectionSetupSms;
    private LinearLayout sectionSetupEmail;
    private LinearLayout sectionSetupRules;
    private LinearLayout sectionSetupPermissions;

    // Setup: SMS
    private TextView tvEmptyPhonesHint;
    private LinearLayout layoutTargetPhonesList;
    private EditText etTargetNumber;
    private TextView tvCurrentTarget;
    private Button btnSaveNumber;
    private Button btnTestSms;

    // Setup: Email
    private TextView tvCurrentEmail;
    private EditText etGmailAddress;
    private EditText etGmailAppPassword;
    private Button btnTogglePassword;
    private TextView tvEmptyEmailsHint;
    private LinearLayout layoutTargetEmailsList;
    private EditText etEmailRecipient;
    private Button btnAddEmailRecipient;
    private Button btnSaveEmail;
    private Button btnTestEmail;
    private Button btnGmailGuide;
    private Button btnRetryPendingEmail;

    // Setup: Rules - Filters
    private Button btnFilterAll;
    private Button btnFilterOtpBank;
    private Button btnFilterKeywords;
    private EditText etIncludeKeywords;
    private EditText etExcludeKeywords;
    private Button btnSenderAll;
    private Button btnSenderWhitelist;
    private Button btnSenderBlacklist;
    private EditText etSenderList;
    private Switch swHighlightOtp;
    private Button btnSaveFilters;

    // Setup: Rules - Dual-SIM & Routing
    private TextView tvActiveSimsInfo;
    private Button btnInSimAll;
    private Button btnInSim1;
    private Button btnInSim2;
    private Button btnOutgoingSimMode;
    private Button btnChannelRouting;
    private TextView tvChannelRoutingDesc;
    private Button btnSaveRouting;

    // Setup: Rules - Custom Message Format
    private EditText etDeviceName;
    private LinearLayout layoutFormatBlocks;
    private Button btnPresetDefault;
    private Button btnPresetSimTime;
    private Button btnPresetDeviceTime;
    private EditText etMessageTemplate;
    private TextView tvTemplatePreview;
    private Button btnSaveTemplate;

    // Setup: Permissions
    private TextView tvPermReceiveBadge;
    private TextView tvPermSendBadge;
    private LinearLayout layoutPermNotifRow;
    private TextView tvPermNotifBadge;
    private TextView tvPermPhoneStateBadge;
    private TextView tvBatteryOptBadge;
    private Button btnGrantPermissions;
    private Button btnOpenSettings;
    private Button btnBatterySettings;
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
    private boolean passwordVisible = false;
    private int activeTab = TAB_HOME;
    private int activeSetupSection = SETUP_SMS;

    private int pendingFilterMode = MessageRules.FILTER_ALL;
    private int pendingSenderMode = MessageRules.SENDER_ALL;
    private int pendingIncomingSimFilter = SimHelper.INCOMING_SIM_ALL;
    private int pendingOutgoingSimMode = SimHelper.OUTGOING_SIM_DEFAULT;
    private int pendingChannelRouting = MessageRules.ROUTING_USE_SWITCHES;
    private List<MessageRules.FormatBlock> formatBlocks;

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
        tvStatForwarded = findViewById(R.id.tvStatForwarded);
        tvStatFiltered = findViewById(R.id.tvStatFiltered);
        cardHomePendingEmails = findViewById(R.id.cardHomePendingEmails);
        tvHomePendingTitle = findViewById(R.id.tvHomePendingTitle);
        btnHomeRetryEmails = findViewById(R.id.btnHomeRetryEmails);
        rowHomeSms = findViewById(R.id.rowHomeSms);
        rowHomeEmail = findViewById(R.id.rowHomeEmail);
        tvHomeSmsSummary = findViewById(R.id.tvHomeSmsSummary);
        tvHomeEmailSummary = findViewById(R.id.tvHomeEmailSummary);
        swSmsEnabled = findViewById(R.id.swSmsEnabled);
        swEmailEnabled = findViewById(R.id.swEmailEnabled);
        cardHomePermissionAlert = findViewById(R.id.cardHomePermissionAlert);

        segSms = findViewById(R.id.segSms);
        segEmail = findViewById(R.id.segEmail);
        segRules = findViewById(R.id.segRules);
        segPermissions = findViewById(R.id.segPermissions);
        sectionSetupSms = findViewById(R.id.sectionSetupSms);
        sectionSetupEmail = findViewById(R.id.sectionSetupEmail);
        sectionSetupRules = findViewById(R.id.sectionSetupRules);
        sectionSetupPermissions = findViewById(R.id.sectionSetupPermissions);

        tvEmptyPhonesHint = findViewById(R.id.tvEmptyPhonesHint);
        layoutTargetPhonesList = findViewById(R.id.layoutTargetPhonesList);
        etTargetNumber = findViewById(R.id.etTargetNumber);
        tvCurrentTarget = findViewById(R.id.tvCurrentTarget);
        btnSaveNumber = findViewById(R.id.btnSaveNumber);
        btnTestSms = findViewById(R.id.btnTestSms);

        tvCurrentEmail = findViewById(R.id.tvCurrentEmail);
        etGmailAddress = findViewById(R.id.etGmailAddress);
        etGmailAppPassword = findViewById(R.id.etGmailAppPassword);
        btnTogglePassword = findViewById(R.id.btnTogglePassword);
        tvEmptyEmailsHint = findViewById(R.id.tvEmptyEmailsHint);
        layoutTargetEmailsList = findViewById(R.id.layoutTargetEmailsList);
        etEmailRecipient = findViewById(R.id.etEmailRecipient);
        btnAddEmailRecipient = findViewById(R.id.btnAddEmailRecipient);
        btnSaveEmail = findViewById(R.id.btnSaveEmail);
        btnTestEmail = findViewById(R.id.btnTestEmail);
        btnGmailGuide = findViewById(R.id.btnGmailGuide);
        btnRetryPendingEmail = findViewById(R.id.btnRetryPendingEmail);

        btnFilterAll = findViewById(R.id.btnFilterAll);
        btnFilterOtpBank = findViewById(R.id.btnFilterOtpBank);
        btnFilterKeywords = findViewById(R.id.btnFilterKeywords);
        etIncludeKeywords = findViewById(R.id.etIncludeKeywords);
        etExcludeKeywords = findViewById(R.id.etExcludeKeywords);
        btnSenderAll = findViewById(R.id.btnSenderAll);
        btnSenderWhitelist = findViewById(R.id.btnSenderWhitelist);
        btnSenderBlacklist = findViewById(R.id.btnSenderBlacklist);
        etSenderList = findViewById(R.id.etSenderList);
        swHighlightOtp = findViewById(R.id.swHighlightOtp);
        btnSaveFilters = findViewById(R.id.btnSaveFilters);

        tvActiveSimsInfo = findViewById(R.id.tvActiveSimsInfo);
        btnInSimAll = findViewById(R.id.btnInSimAll);
        btnInSim1 = findViewById(R.id.btnInSim1);
        btnInSim2 = findViewById(R.id.btnInSim2);
        btnOutgoingSimMode = findViewById(R.id.btnOutgoingSimMode);
        btnChannelRouting = findViewById(R.id.btnChannelRouting);
        tvChannelRoutingDesc = findViewById(R.id.tvChannelRoutingDesc);
        btnSaveRouting = findViewById(R.id.btnSaveRouting);

        etDeviceName = findViewById(R.id.etDeviceName);
        layoutFormatBlocks = findViewById(R.id.layoutFormatBlocks);
        btnPresetDefault = findViewById(R.id.btnPresetDefault);
        btnPresetSimTime = findViewById(R.id.btnPresetSimTime);
        btnPresetDeviceTime = findViewById(R.id.btnPresetDeviceTime);
        etMessageTemplate = findViewById(R.id.etMessageTemplate);
        tvTemplatePreview = findViewById(R.id.tvTemplatePreview);
        btnSaveTemplate = findViewById(R.id.btnSaveTemplate);

        tvPermReceiveBadge = findViewById(R.id.tvPermReceiveBadge);
        tvPermSendBadge = findViewById(R.id.tvPermSendBadge);
        layoutPermNotifRow = findViewById(R.id.layoutPermNotifRow);
        tvPermNotifBadge = findViewById(R.id.tvPermNotifBadge);
        tvPermPhoneStateBadge = findViewById(R.id.tvPermPhoneStateBadge);
        tvBatteryOptBadge = findViewById(R.id.tvBatteryOptBadge);
        btnGrantPermissions = findViewById(R.id.btnGrantPermissions);
        btnOpenSettings = findViewById(R.id.btnOpenSettings);
        btnBatterySettings = findViewById(R.id.btnBatterySettings);
        btnPermissionGuide = findViewById(R.id.btnPermissionGuide);

        tvLogs = findViewById(R.id.tvLogs);
        btnClearLog = findViewById(R.id.btnClearLog);
    }

    private void loadSavedInputs() {
        etTargetNumber.setText("");
        etGmailAddress.setText(PrefsHelper.getGmailAddress(this));
        etGmailAppPassword.setText(PrefsHelper.getGmailAppPassword(this));
        etEmailRecipient.setText("");

        pendingFilterMode = PrefsHelper.getMessageFilterMode(this);
        etIncludeKeywords.setText(PrefsHelper.getIncludeKeywords(this));
        etExcludeKeywords.setText(PrefsHelper.getExcludeKeywords(this));
        pendingSenderMode = PrefsHelper.getSenderFilterMode(this);
        etSenderList.setText(PrefsHelper.getSenderFilterList(this));
        swHighlightOtp.setChecked(PrefsHelper.isHighlightOtpEnabled(this));

        pendingIncomingSimFilter = PrefsHelper.getIncomingSimFilter(this);
        pendingOutgoingSimMode = PrefsHelper.getOutgoingSimMode(this);
        pendingChannelRouting = PrefsHelper.getChannelRoutingMode(this);

        etDeviceName.setText(PrefsHelper.getDeviceName(this));
        etDeviceName.setHint("Device name (default: " + PrefsHelper.getEffectiveDeviceName(this) + ")");
        formatBlocks = MessageRules.parseBlocksSpec(PrefsHelper.getFormatBlocksSpec(this));
        renderFormatBlocks();
        etMessageTemplate.setText(PrefsHelper.getMessageTemplate(this));
        updateRulesButtonsUi();
        updateTemplatePreview();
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

        segRules.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectSetupSection(SETUP_RULES);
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
                addTargetNumbersFromInput(true);
            }
        });

        etTargetNumber.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    addTargetNumbersFromInput(true);
                    return true;
                }
                return false;
            }
        });

        btnTestSms.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendTestSms();
            }
        });

        btnSaveEmail.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveEmailSettingsFromInput(true);
            }
        });

        btnAddEmailRecipient.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addEmailRecipientsFromInput(true);
            }
        });

        etEmailRecipient.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    addEmailRecipientsFromInput(true);
                    return true;
                }
                return false;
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

        btnTogglePassword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePasswordVisibility();
            }
        });

        btnHomeRetryEmails.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                retryPendingEmailsNow();
            }
        });

        btnRetryPendingEmail.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                retryPendingEmailsNow();
            }
        });

        // Rules: Filter Mode
        btnFilterAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingFilterMode = MessageRules.FILTER_ALL;
                updateRulesButtonsUi();
            }
        });
        btnFilterOtpBank.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingFilterMode = MessageRules.FILTER_OTP_BANKING;
                updateRulesButtonsUi();
            }
        });
        btnFilterKeywords.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingFilterMode = MessageRules.FILTER_CUSTOM_KEYWORDS;
                updateRulesButtonsUi();
            }
        });

        // Rules: Sender Mode
        btnSenderAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingSenderMode = MessageRules.SENDER_ALL;
                updateRulesButtonsUi();
            }
        });
        btnSenderWhitelist.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingSenderMode = MessageRules.SENDER_WHITELIST;
                updateRulesButtonsUi();
            }
        });
        btnSenderBlacklist.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingSenderMode = MessageRules.SENDER_BLACKLIST;
                updateRulesButtonsUi();
            }
        });

        btnSaveFilters.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveFilterRules(true);
            }
        });

        // Rules: Dual-SIM & Routing
        btnInSimAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingIncomingSimFilter = SimHelper.INCOMING_SIM_ALL;
                updateRulesButtonsUi();
            }
        });
        btnInSim1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingIncomingSimFilter = SimHelper.INCOMING_SIM_1;
                updateRulesButtonsUi();
            }
        });
        btnInSim2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pendingIncomingSimFilter = SimHelper.INCOMING_SIM_2;
                updateRulesButtonsUi();
            }
        });

        btnOutgoingSimMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleOutgoingSimMode();
            }
        });

        btnChannelRouting.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleChannelRouting();
            }
        });

        btnSaveRouting.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PrefsHelper.setSimAndRoutingSettings(
                        MainActivity.this,
                        pendingIncomingSimFilter,
                        pendingOutgoingSimMode,
                        pendingChannelRouting);
                Toast.makeText(MainActivity.this, "Dual-SIM & routing saved.", Toast.LENGTH_SHORT).show();
                refreshUi();
            }
        });

        // Rules: Message Template
        btnPresetDefault.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setFormatPreset(MessageRules.DEFAULT_TEMPLATE, "SENDER:1,BODY:1,SIM:0,DATETIME:0,DEVICE:0,OTP:0");
            }
        });
        btnPresetSimTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setFormatPreset(MessageRules.TEMPLATE_SIM_TIME, "SIM:1,SENDER:1,BODY:1,DATETIME:1,DEVICE:0,OTP:0");
            }
        });
        btnPresetDeviceTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setFormatPreset(MessageRules.TEMPLATE_DEVICE_DATETIME, "SENDER:1,BODY:1,SIM:1,DATETIME:1,DEVICE:1,OTP:0");
            }
        });

        TextWatcher previewWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateTemplatePreview();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };
        etMessageTemplate.addTextChangedListener(previewWatcher);
        etDeviceName.addTextChangedListener(previewWatcher);

        btnSaveTemplate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String deviceName = etDeviceName.getText().toString().trim();
                String tpl = etMessageTemplate.getText().toString().trim();
                PrefsHelper.setDeviceName(MainActivity.this, deviceName);
                PrefsHelper.setFormatBlocksSpec(MainActivity.this, MessageRules.serializeBlocks(formatBlocks));
                PrefsHelper.setMessageTemplate(MainActivity.this, tpl);
                if (TextUtils.isEmpty(tpl)) {
                    etMessageTemplate.setText(MessageRules.DEFAULT_TEMPLATE);
                }
                Toast.makeText(MainActivity.this, "Device name & format saved.", Toast.LENGTH_SHORT).show();
            }
        });

        // Permissions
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

        btnBatterySettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openBatteryOptimizationSettings();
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

    private void saveFilterRules(boolean showToast) {
        String include = etIncludeKeywords.getText().toString().trim();
        String exclude = etExcludeKeywords.getText().toString().trim();
        String senders = etSenderList.getText().toString().trim();

        if (pendingFilterMode == MessageRules.FILTER_CUSTOM_KEYWORDS && TextUtils.isEmpty(include)) {
            if (showToast) {
                Toast.makeText(this, "Enter at least one include keyword for Keyword mode.", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (pendingSenderMode == MessageRules.SENDER_WHITELIST && TextUtils.isEmpty(senders)) {
            if (showToast) {
                Toast.makeText(this, "Enter at least one sender in Sender List for Whitelist mode.", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        PrefsHelper.setFilterSettings(
                this,
                pendingFilterMode,
                include,
                exclude,
                pendingSenderMode,
                senders,
                swHighlightOtp.isChecked());
        if (showToast) {
            Toast.makeText(this, "Filter rules saved.", Toast.LENGTH_SHORT).show();
        }
    }

    private void cycleOutgoingSimMode() {
        if (pendingOutgoingSimMode == SimHelper.OUTGOING_SIM_DEFAULT) {
            pendingOutgoingSimMode = SimHelper.OUTGOING_SIM_SAME_AS_INCOMING;
        } else if (pendingOutgoingSimMode == SimHelper.OUTGOING_SIM_SAME_AS_INCOMING) {
            pendingOutgoingSimMode = SimHelper.OUTGOING_SIM_1;
        } else if (pendingOutgoingSimMode == SimHelper.OUTGOING_SIM_1) {
            pendingOutgoingSimMode = SimHelper.OUTGOING_SIM_2;
        } else {
            pendingOutgoingSimMode = SimHelper.OUTGOING_SIM_DEFAULT;
        }
        updateRulesButtonsUi();
    }

    private void cycleChannelRouting() {
        if (pendingChannelRouting == MessageRules.ROUTING_USE_SWITCHES) {
            pendingChannelRouting = MessageRules.ROUTING_OTP_BOTH_OTHERS_EMAIL;
        } else if (pendingChannelRouting == MessageRules.ROUTING_OTP_BOTH_OTHERS_EMAIL) {
            pendingChannelRouting = MessageRules.ROUTING_OTP_SMS_OTHERS_EMAIL;
        } else {
            pendingChannelRouting = MessageRules.ROUTING_USE_SWITCHES;
        }
        updateRulesButtonsUi();
    }

    private void updateRulesButtonsUi() {
        int muted = resolveAttrColor(R.attr.zvTextSecondary);
        updateSegmentButton(btnFilterAll, pendingFilterMode == MessageRules.FILTER_ALL, muted);
        updateSegmentButton(btnFilterOtpBank, pendingFilterMode == MessageRules.FILTER_OTP_BANKING, muted);
        updateSegmentButton(btnFilterKeywords, pendingFilterMode == MessageRules.FILTER_CUSTOM_KEYWORDS, muted);

        updateSegmentButton(btnSenderAll, pendingSenderMode == MessageRules.SENDER_ALL, muted);
        updateSegmentButton(btnSenderWhitelist, pendingSenderMode == MessageRules.SENDER_WHITELIST, muted);
        updateSegmentButton(btnSenderBlacklist, pendingSenderMode == MessageRules.SENDER_BLACKLIST, muted);

        updateSegmentButton(btnInSimAll, pendingIncomingSimFilter == SimHelper.INCOMING_SIM_ALL, muted);
        updateSegmentButton(btnInSim1, pendingIncomingSimFilter == SimHelper.INCOMING_SIM_1, muted);
        updateSegmentButton(btnInSim2, pendingIncomingSimFilter == SimHelper.INCOMING_SIM_2, muted);

        if (pendingOutgoingSimMode == SimHelper.OUTGOING_SIM_SAME_AS_INCOMING) {
            btnOutgoingSimMode.setText("Outgoing SIM: Same as Incoming SIM");
        } else if (pendingOutgoingSimMode == SimHelper.OUTGOING_SIM_1) {
            btnOutgoingSimMode.setText("Outgoing SIM: Always SIM 1");
        } else if (pendingOutgoingSimMode == SimHelper.OUTGOING_SIM_2) {
            btnOutgoingSimMode.setText("Outgoing SIM: Always SIM 2");
        } else {
            btnOutgoingSimMode.setText("Outgoing SIM: System Default");
        }

        if (pendingChannelRouting == MessageRules.ROUTING_OTP_BOTH_OTHERS_EMAIL) {
            btnChannelRouting.setText("Route: OTP/Bank → SMS + Email, Others → Email");
            tvChannelRoutingDesc.setText("Saves SMS credits: non-OTP texts only go to Email (if enabled).");
        } else if (pendingChannelRouting == MessageRules.ROUTING_OTP_SMS_OTHERS_EMAIL) {
            btnChannelRouting.setText("Route: OTP/Bank → SMS, Others → Email");
            tvChannelRoutingDesc.setText("Splits traffic: OTP/banking to SMS, everything else to Email.");
        } else {
            btnChannelRouting.setText("Route: Use Home Switches");
            tvChannelRoutingDesc.setText("Forwards all matching SMS using the switches on Home.");
        }
    }

    private void setFormatPreset(String template, String blocksSpec) {
        formatBlocks = MessageRules.parseBlocksSpec(blocksSpec);
        renderFormatBlocks();
        etMessageTemplate.setText(template);
    }

    private void renderFormatBlocks() {
        if (layoutFormatBlocks == null || formatBlocks == null) {
            return;
        }
        layoutFormatBlocks.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int rowPad = (int) (4 * density);
        int btnW = (int) (34 * density);
        int btnH = (int) (30 * density);
        int gap = (int) (6 * density);

        int textPrimary = resolveAttrColor(R.attr.zvTextPrimary);
        int textBtn = resolveAttrColor(R.attr.zvSecondaryBtnText);

        for (int i = 0; i < formatBlocks.size(); i++) {
            final int index = i;
            final MessageRules.FormatBlock block = formatBlocks.get(i);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, rowPad, 0, rowPad);

            CheckBox cb = new CheckBox(this);
            cb.setText(block.label);
            cb.setTextColor(textPrimary);
            cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            cb.setChecked(block.enabled);
            LinearLayout.LayoutParams cbParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cb.setLayoutParams(cbParams);
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    block.enabled = isChecked;
                    etMessageTemplate.setText(MessageRules.buildTemplateFromBlocks(formatBlocks));
                }
            });

            Button btnUp = createReorderButton("↑", btnW, btnH, textBtn, i > 0);
            btnUp.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (index > 0) {
                        Collections.swap(formatBlocks, index, index - 1);
                        renderFormatBlocks();
                        etMessageTemplate.setText(MessageRules.buildTemplateFromBlocks(formatBlocks));
                    }
                }
            });

            Button btnDown = createReorderButton("↓", btnW, btnH, textBtn, i < formatBlocks.size() - 1);
            LinearLayout.LayoutParams downParams = (LinearLayout.LayoutParams) btnDown.getLayoutParams();
            downParams.leftMargin = gap;
            btnDown.setLayoutParams(downParams);
            btnDown.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (index < formatBlocks.size() - 1) {
                        Collections.swap(formatBlocks, index, index + 1);
                        renderFormatBlocks();
                        etMessageTemplate.setText(MessageRules.buildTemplateFromBlocks(formatBlocks));
                    }
                }
            });

            row.addView(cb);
            row.addView(btnUp);
            row.addView(btnDown);
            layoutFormatBlocks.addView(row);
        }
    }

    private Button createReorderButton(String label, int widthPx, int heightPx, int textColor, boolean enabled) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        btn.setTextColor(textColor);
        btn.setPadding(0, 0, 0, 0);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setStateListAnimator(null);
        btn.setBackgroundResource(R.drawable.bg_pill_secondary);
        btn.setEnabled(enabled);
        btn.setAlpha(enabled ? 1.0f : 0.35f);
        btn.setLayoutParams(new LinearLayout.LayoutParams(widthPx, heightPx));
        return btn;
    }

    private void updateTemplatePreview() {
        String tpl = etMessageTemplate.getText().toString();
        String typedDevice = etDeviceName != null ? etDeviceName.getText().toString().trim() : "";
        String deviceName = TextUtils.isEmpty(typedDevice)
                ? PrefsHelper.getEffectiveDeviceName(this)
                : typedDevice;
        String preview = MessageRules.applyTemplate(
                tpl,
                "HDFCBK",
                "Your OTP is 482910 for Rs. 500",
                "SIM 1",
                8,
                deviceName,
                "482910");
        tvTemplatePreview.setText("Preview:\n" + preview);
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
        sectionSetupRules.setVisibility(section == SETUP_RULES ? View.VISIBLE : View.GONE);
        sectionSetupPermissions.setVisibility(section == SETUP_PERMISSIONS ? View.VISIBLE : View.GONE);

        int mutedColor = resolveAttrColor(R.attr.zvTextSecondary);
        updateSegmentButton(segSms, section == SETUP_SMS, mutedColor);
        updateSegmentButton(segEmail, section == SETUP_EMAIL, mutedColor);
        updateSegmentButton(segRules, section == SETUP_RULES, mutedColor);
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

    private interface TargetRowListener {
        void onEdit(int index, String currentValue);
        void onRemove(int index, String currentValue);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void renderTargetList(
            LinearLayout container,
            TextView emptyHint,
            List<String> items,
            final TargetRowListener listener) {
        if (container == null) {
            return;
        }
        container.removeAllViews();
        if (items == null || items.isEmpty()) {
            container.setVisibility(View.GONE);
            if (emptyHint != null) {
                emptyHint.setVisibility(View.VISIBLE);
            }
            return;
        }
        container.setVisibility(View.VISIBLE);
        if (emptyHint != null) {
            emptyHint.setVisibility(View.GONE);
        }

        int textPrimary = resolveAttrColor(R.attr.zvTextPrimary);
        int textMuted = resolveAttrColor(R.attr.zvBadgeMutedText);
        int textSecondaryBtn = resolveAttrColor(R.attr.zvSecondaryBtnText);
        int textWarn = resolveAttrColor(R.attr.zvBadgeWarnText);

        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            final String value = items.get(i);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_input);
            row.setPadding(dp(12), dp(8), dp(8), dp(8));
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = dp(8);
            row.setLayoutParams(rowParams);

            TextView badge = new TextView(this);
            badge.setText(String.valueOf(i + 1));
            badge.setGravity(Gravity.CENTER);
            badge.setBackgroundResource(R.drawable.bg_badge_muted);
            badge.setTextColor(textMuted);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(24), dp(24));
            badgeParams.rightMargin = dp(10);
            badge.setLayoutParams(badgeParams);

            TextView tvValue = new TextView(this);
            tvValue.setText(value);
            tvValue.setTextColor(textPrimary);
            tvValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            tvValue.setTypeface(null, android.graphics.Typeface.BOLD);
            tvValue.setSingleLine(true);
            tvValue.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tvValue.setLayoutParams(textParams);

            Button btnEdit = createRowActionButton("Edit", dp(52), dp(32), textSecondaryBtn);
            LinearLayout.LayoutParams editParams = (LinearLayout.LayoutParams) btnEdit.getLayoutParams();
            editParams.leftMargin = dp(8);
            btnEdit.setLayoutParams(editParams);
            btnEdit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onEdit(index, value);
                }
            });

            Button btnRemove = createRowActionButton("✕", dp(34), dp(32), textWarn);
            btnRemove.setContentDescription("Remove");
            LinearLayout.LayoutParams removeParams = (LinearLayout.LayoutParams) btnRemove.getLayoutParams();
            removeParams.leftMargin = dp(6);
            btnRemove.setLayoutParams(removeParams);
            btnRemove.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onRemove(index, value);
                }
            });

            row.addView(badge);
            row.addView(tvValue);
            row.addView(btnEdit);
            row.addView(btnRemove);
            container.addView(row);
        }
    }

    private Button createRowActionButton(String label, int widthPx, int heightPx, int textColor) {
        Button btn = createReorderButton(label, widthPx, heightPx, textColor, true);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        btn.setTypeface(null, android.graphics.Typeface.BOLD);
        return btn;
    }

    private interface EditValueCallback {
        boolean onSave(String newValue);
    }

    private void showEditTargetDialog(
            String title,
            String hint,
            String currentValue,
            int inputType,
            final EditValueCallback callback) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_card);
        root.setPadding(dp(20), dp(20), dp(20), dp(20));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(resolveAttrColor(R.attr.zvTextPrimary));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(tvTitle);

        final EditText etEdit = new EditText(this);
        etEdit.setBackgroundResource(R.drawable.bg_input);
        etEdit.setHint(hint);
        etEdit.setInputType(inputType);
        etEdit.setMaxLines(1);
        etEdit.setSingleLine(true);
        etEdit.setPadding(dp(14), dp(12), dp(14), dp(12));
        etEdit.setTextColor(resolveAttrColor(R.attr.zvTextPrimary));
        etEdit.setHintTextColor(resolveAttrColor(R.attr.zvTextSecondary));
        etEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        etEdit.setText(currentValue);
        etEdit.setSelection(etEdit.getText().length());
        LinearLayout.LayoutParams etParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        etParams.topMargin = dp(14);
        etEdit.setLayoutParams(etParams);
        root.addView(etEdit);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(16);
        btnRow.setLayoutParams(rowParams);

        Button btnCancel = new Button(this);
        btnCancel.setText("Cancel");
        btnCancel.setAllCaps(false);
        btnCancel.setStateListAnimator(null);
        btnCancel.setBackgroundResource(R.drawable.bg_pill_secondary);
        btnCancel.setTextColor(resolveAttrColor(R.attr.zvSecondaryBtnText));
        btnCancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        btnCancel.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
        btnCancel.setLayoutParams(cancelParams);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        Button btnSave = new Button(this);
        btnSave.setText("Save");
        btnSave.setAllCaps(false);
        btnSave.setStateListAnimator(null);
        btnSave.setBackgroundResource(R.drawable.bg_pill_primary);
        btnSave.setTextColor(resolveAttrColor(R.attr.zvPrimaryBtnText));
        btnSave.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        btnSave.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
        saveParams.leftMargin = dp(10);
        btnSave.setLayoutParams(saveParams);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback.onSave(etEdit.getText().toString().trim())) {
                    dialog.dismiss();
                }
            }
        });

        btnRow.addView(btnCancel);
        btnRow.addView(btnSave);
        root.addView(btnRow);

        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.90f);
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            View decor = window.getDecorView();
            if (decor != null) {
                decor.setPadding(0, 0, 0, 0);
            }
        }
        dialog.show();
    }

    private void editPhoneTargetAt(final int index, String currentValue) {
        showEditTargetDialog(
                "Edit Target Number",
                getString(R.string.target_number_hint),
                currentValue,
                InputType.TYPE_CLASS_PHONE,
                new EditValueCallback() {
                    @Override
                    public boolean onSave(String newValue) {
                        if (!PrefsHelper.isValidPhoneNumber(newValue)) {
                            Toast.makeText(MainActivity.this, "Enter a valid phone number.", Toast.LENGTH_SHORT).show();
                            return false;
                        }
                        List<String> list = new ArrayList<>(PrefsHelper.getTargetNumbers(MainActivity.this));
                        if (index < 0 || index >= list.size()) {
                            return true;
                        }
                        String newKey = PrefsHelper.normalizePhoneKey(newValue);
                        for (int i = 0; i < list.size(); i++) {
                            if (i != index && newKey.equals(PrefsHelper.normalizePhoneKey(list.get(i)))) {
                                Toast.makeText(MainActivity.this, "Number already exists in the list.", Toast.LENGTH_SHORT).show();
                                return false;
                            }
                        }
                        list.set(index, newValue);
                        PrefsHelper.setTargetNumbers(MainActivity.this, list);
                        SmsForwarderService.refreshNotificationIfRunning(MainActivity.this);
                        Toast.makeText(MainActivity.this, "Updated number.", Toast.LENGTH_SHORT).show();
                        refreshUi();
                        return true;
                    }
                });
    }

    private void removePhoneTargetAt(int index) {
        List<String> list = new ArrayList<>(PrefsHelper.getTargetNumbers(this));
        if (index < 0 || index >= list.size()) {
            return;
        }
        String removed = list.remove(index);
        PrefsHelper.setTargetNumbers(this, list);
        SmsForwarderService.refreshNotificationIfRunning(this);
        Toast.makeText(this, "Removed " + removed, Toast.LENGTH_SHORT).show();
        refreshUi();
    }

    private void editEmailTargetAt(final int index, String currentValue) {
        showEditTargetDialog(
                "Edit Recipient Email",
                getString(R.string.email_recipient_hint),
                currentValue,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                new EditValueCallback() {
                    @Override
                    public boolean onSave(String newValue) {
                        if (!PrefsHelper.isValidEmail(newValue)) {
                            Toast.makeText(MainActivity.this, "Enter a valid email address.", Toast.LENGTH_SHORT).show();
                            return false;
                        }
                        List<String> list = new ArrayList<>(PrefsHelper.getEmailRecipients(MainActivity.this));
                        if (index < 0 || index >= list.size()) {
                            return true;
                        }
                        for (int i = 0; i < list.size(); i++) {
                            if (i != index && newValue.equalsIgnoreCase(list.get(i))) {
                                Toast.makeText(MainActivity.this, "Email already exists in the list.", Toast.LENGTH_SHORT).show();
                                return false;
                            }
                        }
                        list.set(index, newValue);
                        PrefsHelper.setEmailRecipients(MainActivity.this, list);
                        SmsForwarderService.refreshNotificationIfRunning(MainActivity.this);
                        Toast.makeText(MainActivity.this, "Updated recipient email.", Toast.LENGTH_SHORT).show();
                        refreshUi();
                        return true;
                    }
                });
    }

    private void removeEmailTargetAt(int index) {
        List<String> list = new ArrayList<>(PrefsHelper.getEmailRecipients(this));
        if (index < 0 || index >= list.size()) {
            return;
        }
        String removed = list.remove(index);
        PrefsHelper.setEmailRecipients(this, list);
        SmsForwarderService.refreshNotificationIfRunning(this);
        Toast.makeText(this, "Removed " + removed, Toast.LENGTH_SHORT).show();
        refreshUi();
    }

    private boolean addTargetNumbersFromInput(boolean showToast) {
        String input = etTargetNumber.getText().toString().trim();
        if (TextUtils.isEmpty(input)) {
            if (showToast) {
                Toast.makeText(this, "Enter a phone number to add.", Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        if (!PrefsHelper.areAllPhoneNumbersValid(input)) {
            if (showToast) {
                Toast.makeText(this, "Enter a valid phone number.", Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        List<String> current = new ArrayList<>(PrefsHelper.getTargetNumbers(this));
        List<String> toAdd = PrefsHelper.parseValidPhoneNumbers(input);
        int addedCount = 0;
        for (String item : toAdd) {
            if (!PrefsHelper.containsPhone(current, item)) {
                current.add(item);
                addedCount++;
            }
        }
        PrefsHelper.setTargetNumbers(this, current);
        etTargetNumber.setText("");
        SmsForwarderService.refreshNotificationIfRunning(this);
        if (showToast) {
            Toast.makeText(this,
                    addedCount > 0 ? "Added " + addedCount + " phone target(s)." : "Phone number already in list.",
                    Toast.LENGTH_SHORT).show();
        }
        refreshUi();
        return true;
    }

    private boolean addEmailRecipientsFromInput(boolean showToast) {
        String input = etEmailRecipient.getText().toString().trim();
        if (TextUtils.isEmpty(input)) {
            if (showToast) {
                Toast.makeText(this, "Enter a recipient email to add.", Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        if (!PrefsHelper.areAllEmailsValid(input)) {
            if (showToast) {
                Toast.makeText(this, "Enter a valid email address.", Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        List<String> current = new ArrayList<>(PrefsHelper.getEmailRecipients(this));
        List<String> toAdd = PrefsHelper.parseValidEmails(input);
        int addedCount = 0;
        for (String item : toAdd) {
            if (!PrefsHelper.containsEmail(current, item)) {
                current.add(item);
                addedCount++;
            }
        }
        PrefsHelper.setEmailRecipients(this, current);
        etEmailRecipient.setText("");
        SmsForwarderService.refreshNotificationIfRunning(this);
        if (showToast) {
            Toast.makeText(this,
                    addedCount > 0 ? "Added " + addedCount + " recipient email(s)." : "Email already in list.",
                    Toast.LENGTH_SHORT).show();
        }
        refreshUi();
        return true;
    }

    private void sendTestSms() {
        String typed = etTargetNumber.getText().toString().trim();
        if (!TextUtils.isEmpty(typed) && !addTargetNumbersFromInput(false)) {
            addTargetNumbersFromInput(true);
            return;
        }
        if (PrefsHelper.getTargetNumbers(this).isEmpty()) {
            Toast.makeText(this, "Add at least one target phone number first.", Toast.LENGTH_SHORT).show();
            return;
        }
        String result = SmsForwarder.sendTestSms(this);
        Toast.makeText(this, result, Toast.LENGTH_LONG).show();
        refreshUi();
    }

    private boolean saveEmailSettingsFromInput(boolean showToast) {
        return saveEmailSettingsFromInput(showToast, false);
    }

    private boolean saveEmailSettingsFromInput(boolean showToast, boolean requireRecipient) {
        String gmail = etGmailAddress.getText().toString().trim();
        String password = etGmailAppPassword.getText().toString();
        String typedRecipient = etEmailRecipient.getText().toString().trim();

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
        if (!TextUtils.isEmpty(typedRecipient) && !addEmailRecipientsFromInput(false)) {
            if (showToast) {
                Toast.makeText(this, "Enter a valid recipient email.", Toast.LENGTH_SHORT).show();
            }
            return false;
        }

        PrefsHelper.setEmailCredentials(this, gmail, password);
        SmsForwarderService.refreshNotificationIfRunning(this);
        List<String> emails = PrefsHelper.getEmailRecipients(this);
        if (requireRecipient && emails.isEmpty()) {
            if (showToast) {
                Toast.makeText(this, "Add at least one Forward To email below.", Toast.LENGTH_SHORT).show();
            }
            refreshUi();
            return false;
        }
        if (showToast) {
            Toast.makeText(this,
                    emails.isEmpty()
                            ? "Gmail account saved. Now add a recipient email below."
                            : "Gmail settings saved (" + emails.size() + " recipient(s)).",
                    Toast.LENGTH_SHORT).show();
        }
        refreshUi();
        return true;
    }

    private void sendTestEmail() {
        if (!saveEmailSettingsFromInput(false, true)) {
            saveEmailSettingsFromInput(true, true);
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
                if (!addTargetNumbersFromInput(false)) {
                    openSetupSection(SETUP_SMS);
                    Toast.makeText(this, "Enter a valid phone number.", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            if (PrefsHelper.getTargetNumbers(this).isEmpty()) {
                openSetupSection(SETUP_SMS);
                Toast.makeText(this, "Add at least one target phone number first.", Toast.LENGTH_SHORT).show();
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
                if (!saveEmailSettingsFromInput(false, true)) {
                    openSetupSection(SETUP_EMAIL);
                    saveEmailSettingsFromInput(true, true);
                    return;
                }
            } else if (!PrefsHelper.isEmailConfigured(this)) {
                openSetupSection(SETUP_EMAIL);
                Toast.makeText(this,
                        "Enter Gmail ID, App Password, and add at least one recipient email.",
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

    private void openBatteryOptimizationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this,
                    "Opening App Info—set Battery to Unrestricted.",
                    Toast.LENGTH_SHORT).show();
            openAppSettings();
        }
    }

    private void togglePasswordVisibility() {
        int selStart = etGmailAppPassword.getSelectionStart();
        int selEnd = etGmailAppPassword.getSelectionEnd();
        passwordVisible = !passwordVisible;
        if (passwordVisible) {
            etGmailAppPassword.setInputType(
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            btnTogglePassword.setText("Hide");
        } else {
            etGmailAppPassword.setInputType(
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            btnTogglePassword.setText("Show");
        }
        int len = etGmailAppPassword.getText() != null ? etGmailAppPassword.getText().length() : 0;
        int safeStart = Math.max(0, Math.min(selStart, len));
        int safeEnd = Math.max(0, Math.min(selEnd, len));
        etGmailAppPassword.setSelection(safeStart, safeEnd);
    }

    private void retryPendingEmailsNow() {
        btnHomeRetryEmails.setEnabled(false);
        btnRetryPendingEmail.setEnabled(false);
        btnHomeRetryEmails.setText("Retrying...");
        btnRetryPendingEmail.setText("Retrying pending emails...");
        EmailForwarder.retryPendingAsync(this, new EmailForwarder.TestCallback() {
            @Override
            public void onResult(boolean success, String message) {
                btnHomeRetryEmails.setEnabled(true);
                btnRetryPendingEmail.setEnabled(true);
                btnHomeRetryEmails.setText("Retry");
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                refreshUi();
            }
        });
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
        List<String> phones = PrefsHelper.getTargetNumbers(this);
        List<String> emails = PrefsHelper.getEmailRecipients(this);
        String phoneSummary = summarizeList(phones);
        String emailSummary = summarizeList(emails);

        if (serviceRunning) {
            tvStatusBadge.setText("ACTIVE");
            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_success);
            tvStatusBadge.setTextColor(resolveAttrColor(R.attr.zvBadgeSuccessText));
            tvServiceStatus.setText("Active");
            tvServiceSubtitle.setText(buildActiveSubtitle(smsOn, emailOn, phoneSummary, emailSummary));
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

        if (phones.isEmpty()) {
            tvHomeSmsSummary.setText("Tap to set target number(s) (works offline)");
        } else {
            tvHomeSmsSummary.setText((smsOn ? "Sending to " : "Paused • ") + phoneSummary);
        }

        if (PrefsHelper.isEmailConfigured(this)) {
            tvHomeEmailSummary.setText((emailOn ? "Sending to " : "Paused • ") + emailSummary);
        } else {
            tvHomeEmailSummary.setText("Tap to set Gmail ID, App Password & recipient(s)");
        }

        tvStatForwarded.setText(String.valueOf(PrefsHelper.getForwardedCount(this)));
        tvStatFiltered.setText(String.valueOf(PrefsHelper.getFilteredCount(this)));

        int pendingCount = PrefsHelper.getPendingEmailCount(this);
        if (pendingCount > 0) {
            cardHomePendingEmails.setVisibility(View.VISIBLE);
            tvHomePendingTitle.setText(pendingCount == 1
                    ? "1 Pending Email"
                    : pendingCount + " Pending Emails");
            btnRetryPendingEmail.setVisibility(View.VISIBLE);
            btnRetryPendingEmail.setText("Retry Pending Emails (" + pendingCount + ")");
        } else {
            cardHomePendingEmails.setVisibility(View.GONE);
            btnRetryPendingEmail.setVisibility(View.GONE);
        }

        boolean needsPermissions = !PermissionHelper.hasRequiredPermissionsForActiveChannels(this)
                || !PermissionHelper.hasNotificationPermission(this);
        cardHomePermissionAlert.setVisibility(needsPermissions ? View.VISIBLE : View.GONE);

        tvActiveSimsInfo.setText(SimHelper.describeActiveSims(this));

        updatePermissionBadge(tvPermReceiveBadge, PermissionHelper.hasReceiveSmsPermission(this), false);
        updatePermissionBadge(tvPermSendBadge, PermissionHelper.hasSendSmsPermission(this), false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            layoutPermNotifRow.setVisibility(View.VISIBLE);
            updatePermissionBadge(tvPermNotifBadge, PermissionHelper.hasNotificationPermission(this), false);
        } else {
            layoutPermNotifRow.setVisibility(View.GONE);
        }
        updatePermissionBadge(tvPermPhoneStateBadge, PermissionHelper.hasReadPhoneStatePermission(this), true);

        boolean batteryUnrestricted = PermissionHelper.isIgnoringBatteryOptimizations(this);
        if (batteryUnrestricted) {
            tvBatteryOptBadge.setText("Unrestricted");
            tvBatteryOptBadge.setBackgroundResource(R.drawable.bg_badge_success);
            tvBatteryOptBadge.setTextColor(resolveAttrColor(R.attr.zvBadgeSuccessText));
        } else {
            tvBatteryOptBadge.setText("Optimized");
            tvBatteryOptBadge.setBackgroundResource(R.drawable.bg_badge_warn);
            tvBatteryOptBadge.setTextColor(resolveAttrColor(R.attr.zvBadgeWarnText));
        }

        boolean allGranted = PermissionHelper.hasAllRequiredPermissions(this);
        btnGrantPermissions.setEnabled(!allGranted);
        btnGrantPermissions.setAlpha(allGranted ? 0.45f : 1.0f);

        renderTargetList(layoutTargetPhonesList, tvEmptyPhonesHint, phones, new TargetRowListener() {
            @Override
            public void onEdit(int index, String currentValue) {
                editPhoneTargetAt(index, currentValue);
            }

            @Override
            public void onRemove(int index, String currentValue) {
                removePhoneTargetAt(index);
            }
        });

        renderTargetList(layoutTargetEmailsList, tvEmptyEmailsHint, emails, new TargetRowListener() {
            @Override
            public void onEdit(int index, String currentValue) {
                editEmailTargetAt(index, currentValue);
            }

            @Override
            public void onRemove(int index, String currentValue) {
                removeEmailTargetAt(index);
            }
        });

        tvCurrentTarget.setText(phones.isEmpty()
                ? "Add one or more numbers below (SMS works offline)."
                : phones.size() + (phones.size() == 1 ? " phone target configured" : " phone targets configured"));

        String savedGmail = PrefsHelper.getGmailAddress(this);
        if (PrefsHelper.isEmailConfigured(this)) {
            tvCurrentEmail.setText("From " + savedGmail + " -> " + emails.size()
                    + (emails.size() == 1 ? " recipient" : " recipients"));
        } else if (PrefsHelper.isValidEmail(savedGmail) && PrefsHelper.isValidAppPassword(PrefsHelper.getGmailAppPassword(this))) {
            tvCurrentEmail.setText("Sender " + savedGmail + " saved • Add recipient(s) below");
        } else {
            tvCurrentEmail.setText("Current email: Not configured");
        }

        boolean active = serviceRunning || forwardingEnabled;
        btnToggleService.setText(active ? R.string.stop_service : R.string.start_service);

        String logs = PrefsHelper.getLogs(this);
        tvLogs.setText(TextUtils.isEmpty(logs) ? getString(R.string.no_logs) : logs);
    }

    private static String summarizeList(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        if (items.size() == 1) {
            return items.get(0);
        }
        return items.get(0) + " (+" + (items.size() - 1) + ")";
    }

    private static String buildActiveSubtitle(
            boolean smsOn,
            boolean emailOn,
            String phoneSummary,
            String emailSummary) {
        if (smsOn && emailOn && !TextUtils.isEmpty(phoneSummary) && !TextUtils.isEmpty(emailSummary)) {
            return "SMS (" + phoneSummary + ") + Email (" + emailSummary + ")";
        }
        if (smsOn && !TextUtils.isEmpty(phoneSummary)) {
            return "Forwarding incoming SMS to " + phoneSummary;
        }
        if (emailOn && !TextUtils.isEmpty(emailSummary)) {
            return "Forwarding incoming SMS to " + emailSummary;
        }
        return "Listening for incoming SMS (configure a target in Setup).";
    }

    private void updatePermissionBadge(TextView badge, boolean granted, boolean optional) {
        if (granted) {
            badge.setText("Granted");
            badge.setBackgroundResource(R.drawable.bg_badge_success);
            badge.setTextColor(resolveAttrColor(R.attr.zvBadgeSuccessText));
        } else if (optional) {
            badge.setText("Optional");
            badge.setBackgroundResource(R.drawable.bg_badge_muted);
            badge.setTextColor(resolveAttrColor(R.attr.zvBadgeMutedText));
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

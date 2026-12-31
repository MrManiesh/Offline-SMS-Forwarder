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
    private EditText etTargetNumber;
    private TextView tvCurrentTarget;
    private Button btnSaveNumber;
    private Button btnTestSms;

    // Setup: Email
    private TextView tvCurrentEmail;
    private EditText etGmailAddress;
    private EditText etGmailAppPassword;
    private Button btnTogglePassword;
    private EditText etEmailRecipient;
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
    private Button btnPresetDefault;
    private Button btnPresetSimTime;
    private Button btnPresetOtpFirst;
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

        etTargetNumber = findViewById(R.id.etTargetNumber);
        tvCurrentTarget = findViewById(R.id.tvCurrentTarget);
        btnSaveNumber = findViewById(R.id.btnSaveNumber);
        btnTestSms = findViewById(R.id.btnTestSms);

        tvCurrentEmail = findViewById(R.id.tvCurrentEmail);
        etGmailAddress = findViewById(R.id.etGmailAddress);
        etGmailAppPassword = findViewById(R.id.etGmailAppPassword);
        btnTogglePassword = findViewById(R.id.btnTogglePassword);
        etEmailRecipient = findViewById(R.id.etEmailRecipient);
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

        btnPresetDefault = findViewById(R.id.btnPresetDefault);
        btnPresetSimTime = findViewById(R.id.btnPresetSimTime);
        btnPresetOtpFirst = findViewById(R.id.btnPresetOtpFirst);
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
        etTargetNumber.setText(PrefsHelper.getTargetNumber(this));
        etGmailAddress.setText(PrefsHelper.getGmailAddress(this));
        etGmailAppPassword.setText(PrefsHelper.getGmailAppPassword(this));
        etEmailRecipient.setText(PrefsHelper.getEmailRecipient(this));

        pendingFilterMode = PrefsHelper.getMessageFilterMode(this);
        etIncludeKeywords.setText(PrefsHelper.getIncludeKeywords(this));
        etExcludeKeywords.setText(PrefsHelper.getExcludeKeywords(this));
        pendingSenderMode = PrefsHelper.getSenderFilterMode(this);
        etSenderList.setText(PrefsHelper.getSenderFilterList(this));
        swHighlightOtp.setChecked(PrefsHelper.isHighlightOtpEnabled(this));

        pendingIncomingSimFilter = PrefsHelper.getIncomingSimFilter(this);
        pendingOutgoingSimMode = PrefsHelper.getOutgoingSimMode(this);
        pendingChannelRouting = PrefsHelper.getChannelRoutingMode(this);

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
                saveTargetNumberFromInput(true);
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
                etMessageTemplate.setText(MessageRules.DEFAULT_TEMPLATE);
            }
        });
        btnPresetSimTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                etMessageTemplate.setText(MessageRules.TEMPLATE_SIM_TIME);
            }
        });
        btnPresetOtpFirst.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                etMessageTemplate.setText(MessageRules.TEMPLATE_OTP_FIRST);
            }
        });

        etMessageTemplate.addTextChangedListener(new TextWatcher() {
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
        });

        btnSaveTemplate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String tpl = etMessageTemplate.getText().toString().trim();
                PrefsHelper.setMessageTemplate(MainActivity.this, tpl);
                if (TextUtils.isEmpty(tpl)) {
                    etMessageTemplate.setText(MessageRules.DEFAULT_TEMPLATE);
                }
                Toast.makeText(MainActivity.this, "Message format saved.", Toast.LENGTH_SHORT).show();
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

    private void updateTemplatePreview() {
        String tpl = etMessageTemplate.getText().toString();
        String preview = MessageRules.applyTemplate(
                tpl,
                "HDFCBK",
                "Your OTP is 482910 for Rs. 500",
                "SIM 1",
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

    private boolean saveTargetNumberFromInput(boolean showToast) {
        String input = etTargetNumber.getText().toString().trim();
        if (!PrefsHelper.areAllPhoneNumbersValid(input)) {
            if (showToast) {
                Toast.makeText(this, "Enter valid comma-separated phone number(s).", Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        PrefsHelper.setTargetNumber(this, input);
        SmsForwarderService.refreshNotificationIfRunning(this);
        if (showToast) {
            List<String> list = PrefsHelper.getTargetNumbers(this);
            Toast.makeText(this, "Saved " + list.size() + " phone target(s).", Toast.LENGTH_SHORT).show();
        }
        refreshUi();
        return true;
    }

    private void sendTestSms() {
        if (!saveTargetNumberFromInput(false)) {
            saveTargetNumberFromInput(true);
            return;
        }
        String result = SmsForwarder.sendTestSms(this);
        Toast.makeText(this, result, Toast.LENGTH_LONG).show();
        refreshUi();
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
        if (!PrefsHelper.areAllEmailsValid(recipient)) {
            if (showToast) {
                Toast.makeText(this, "Enter valid comma-separated Forward To email(s).", Toast.LENGTH_SHORT).show();
            }
            return false;
        }

        PrefsHelper.setEmailSettings(this, gmail, password, recipient);
        SmsForwarderService.refreshNotificationIfRunning(this);
        if (showToast) {
            List<String> emails = PrefsHelper.getEmailRecipients(this);
            Toast.makeText(this,
                    "Gmail settings saved (" + emails.size() + " recipient(s)).",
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
                    Toast.makeText(this, "Enter valid target phone number(s).", Toast.LENGTH_SHORT).show();
                    return;
                }
            } else if (PrefsHelper.getTargetNumbers(this).isEmpty()) {
                openSetupSection(SETUP_SMS);
                Toast.makeText(this, "Set target phone number(s) before starting SMS forwarding.", Toast.LENGTH_SHORT).show();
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

        tvCurrentTarget.setText(phones.isEmpty()
                ? "Current target: Not configured"
                : "Current target(s): " + TextUtils.join(", ", phones));

        if (PrefsHelper.isEmailConfigured(this)) {
            tvCurrentEmail.setText("From " + PrefsHelper.getGmailAddress(this)
                    + " -> " + TextUtils.join(", ", emails));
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

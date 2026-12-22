package com.mrmaniesh.smsforward;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.Patterns;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Local SharedPreferences helper for SMS/Email targets, filter rules,
 * Dual-SIM options, channel routing, custom templates, and activity logs.
 */
public final class PrefsHelper {

    public static final String ACTION_STATE_CHANGED = "com.mrmaniesh.smsforward.ACTION_STATE_CHANGED";

    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;

    private static final String PREFS_NAME = "sms_forwarder_prefs";
    private static final String KEY_TARGET_NUMBER = "target_number";
    private static final String KEY_FORWARDING_ENABLED = "forwarding_enabled";
    private static final String KEY_SMS_CHANNEL_ENABLED = "sms_channel_enabled";
    private static final String KEY_EMAIL_CHANNEL_ENABLED = "email_channel_enabled";
    private static final String KEY_GMAIL_ADDRESS = "gmail_address";
    private static final String KEY_GMAIL_APP_PASSWORD = "gmail_app_password";
    private static final String KEY_EMAIL_RECIPIENT = "email_recipient";
    private static final String KEY_LOGS = "forwarding_logs";
    private static final String KEY_THEME_MODE = "theme_mode";

    private static final String KEY_MESSAGE_FILTER_MODE = "message_filter_mode";
    private static final String KEY_INCLUDE_KEYWORDS = "include_keywords";
    private static final String KEY_EXCLUDE_KEYWORDS = "exclude_keywords";
    private static final String KEY_SENDER_FILTER_MODE = "sender_filter_mode";
    private static final String KEY_SENDER_FILTER_LIST = "sender_filter_list";
    private static final String KEY_HIGHLIGHT_OTP = "highlight_otp";

    private static final String KEY_INCOMING_SIM_FILTER = "incoming_sim_filter";
    private static final String KEY_OUTGOING_SIM_MODE = "outgoing_sim_mode";
    private static final String KEY_CHANNEL_ROUTING_MODE = "channel_routing_mode";
    private static final String KEY_MESSAGE_TEMPLATE = "message_template";

    private static final int MAX_LOG_LINES = 40;

    private PrefsHelper() {
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getTargetNumber(Context context) {
        return getPrefs(context).getString(KEY_TARGET_NUMBER, "").trim();
    }

    public static List<String> getTargetNumbers(Context context) {
        return parseValidPhoneNumbers(getTargetNumber(context));
    }

    public static List<String> parseValidPhoneNumbers(String raw) {
        List<String> valid = new ArrayList<>();
        if (TextUtils.isEmpty(raw)) {
            return valid;
        }
        String[] parts = raw.split("[,;\\n]+");
        for (String part : parts) {
            String trimmed = part.trim();
            if (isValidPhoneNumber(trimmed)) {
                valid.add(trimmed);
            }
        }
        return valid;
    }

    public static boolean areAllPhoneNumbersValid(String raw) {
        if (TextUtils.isEmpty(raw)) {
            return false;
        }
        String[] parts = raw.split("[,;\\n]+");
        int count = 0;
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!isValidPhoneNumber(trimmed)) {
                return false;
            }
            count++;
        }
        return count > 0;
    }

    public static void setTargetNumber(Context context, String phoneNumbers) {
        String sanitized = phoneNumbers == null ? "" : phoneNumbers.trim();
        getPrefs(context).edit().putString(KEY_TARGET_NUMBER, sanitized).apply();
        notifyStateChanged(context);
    }

    public static boolean isValidPhoneNumber(String phoneNumber) {
        if (TextUtils.isEmpty(phoneNumber)) {
            return false;
        }
        String trimmed = phoneNumber.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isDigit(trimmed.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isSmsChannelEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_SMS_CHANNEL_ENABLED, true);
    }

    public static void setSmsChannelEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_SMS_CHANNEL_ENABLED, enabled).apply();
        notifyStateChanged(context);
    }

    public static boolean isEmailChannelEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_EMAIL_CHANNEL_ENABLED, false);
    }

    public static void setEmailChannelEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_EMAIL_CHANNEL_ENABLED, enabled).apply();
        notifyStateChanged(context);
    }

    public static String getGmailAddress(Context context) {
        return getPrefs(context).getString(KEY_GMAIL_ADDRESS, "").trim();
    }

    public static String getGmailAppPassword(Context context) {
        return getPrefs(context).getString(KEY_GMAIL_APP_PASSWORD, "");
    }

    public static String getEmailRecipient(Context context) {
        return getPrefs(context).getString(KEY_EMAIL_RECIPIENT, "").trim();
    }

    public static String getEffectiveEmailRecipient(Context context) {
        return getEmailRecipient(context);
    }

    public static List<String> getEmailRecipients(Context context) {
        return parseValidEmails(getEmailRecipient(context));
    }

    public static List<String> parseValidEmails(String raw) {
        List<String> valid = new ArrayList<>();
        if (TextUtils.isEmpty(raw)) {
            return valid;
        }
        String[] parts = raw.split("[,;\\n]+");
        for (String part : parts) {
            String trimmed = part.trim();
            if (isValidEmail(trimmed)) {
                valid.add(trimmed);
            }
        }
        return valid;
    }

    public static boolean areAllEmailsValid(String raw) {
        if (TextUtils.isEmpty(raw)) {
            return false;
        }
        String[] parts = raw.split("[,;\\n]+");
        int count = 0;
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!isValidEmail(trimmed)) {
                return false;
            }
            count++;
        }
        return count > 0;
    }

    public static void setEmailSettings(
            Context context,
            String gmailAddress,
            String appPassword,
            String recipientEmails) {
        String cleanGmail = gmailAddress == null ? "" : gmailAddress.trim();
        String cleanPass = sanitizeAppPassword(appPassword);
        String cleanRecipient = recipientEmails == null ? "" : recipientEmails.trim();
        getPrefs(context).edit()
                .putString(KEY_GMAIL_ADDRESS, cleanGmail)
                .putString(KEY_GMAIL_APP_PASSWORD, cleanPass)
                .putString(KEY_EMAIL_RECIPIENT, cleanRecipient)
                .apply();
        notifyStateChanged(context);
    }

    public static String sanitizeAppPassword(String appPassword) {
        if (appPassword == null) {
            return "";
        }
        return appPassword.replace(" ", "").trim();
    }

    public static boolean isValidEmail(String email) {
        if (TextUtils.isEmpty(email)) {
            return false;
        }
        return Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches();
    }

    public static boolean isValidAppPassword(String appPassword) {
        String clean = sanitizeAppPassword(appPassword);
        return clean.length() >= 8;
    }

    public static boolean isEmailConfigured(Context context) {
        return isValidEmail(getGmailAddress(context))
                && isValidAppPassword(getGmailAppPassword(context))
                && !getEmailRecipients(context).isEmpty();
    }

    public static int getMessageFilterMode(Context context) {
        return getPrefs(context).getInt(KEY_MESSAGE_FILTER_MODE, MessageRules.FILTER_ALL);
    }

    public static String getIncludeKeywords(Context context) {
        return getPrefs(context).getString(KEY_INCLUDE_KEYWORDS, "").trim();
    }

    public static String getExcludeKeywords(Context context) {
        return getPrefs(context).getString(KEY_EXCLUDE_KEYWORDS, "").trim();
    }

    public static int getSenderFilterMode(Context context) {
        return getPrefs(context).getInt(KEY_SENDER_FILTER_MODE, MessageRules.SENDER_ALL);
    }

    public static String getSenderFilterList(Context context) {
        return getPrefs(context).getString(KEY_SENDER_FILTER_LIST, "").trim();
    }

    public static boolean isHighlightOtpEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_HIGHLIGHT_OTP, true);
    }

    public static void setFilterSettings(
            Context context,
            int messageFilterMode,
            String includeKeywords,
            String excludeKeywords,
            int senderFilterMode,
            String senderFilterList,
            boolean highlightOtp) {
        getPrefs(context).edit()
                .putInt(KEY_MESSAGE_FILTER_MODE, messageFilterMode)
                .putString(KEY_INCLUDE_KEYWORDS, includeKeywords == null ? "" : includeKeywords.trim())
                .putString(KEY_EXCLUDE_KEYWORDS, excludeKeywords == null ? "" : excludeKeywords.trim())
                .putInt(KEY_SENDER_FILTER_MODE, senderFilterMode)
                .putString(KEY_SENDER_FILTER_LIST, senderFilterList == null ? "" : senderFilterList.trim())
                .putBoolean(KEY_HIGHLIGHT_OTP, highlightOtp)
                .apply();
        notifyStateChanged(context);
    }

    public static int getIncomingSimFilter(Context context) {
        return getPrefs(context).getInt(KEY_INCOMING_SIM_FILTER, SimHelper.INCOMING_SIM_ALL);
    }

    public static int getOutgoingSimMode(Context context) {
        return getPrefs(context).getInt(KEY_OUTGOING_SIM_MODE, SimHelper.OUTGOING_SIM_DEFAULT);
    }

    public static int getChannelRoutingMode(Context context) {
        return getPrefs(context).getInt(KEY_CHANNEL_ROUTING_MODE, MessageRules.ROUTING_USE_SWITCHES);
    }

    public static void setSimAndRoutingSettings(
            Context context,
            int incomingSimFilter,
            int outgoingSimMode,
            int channelRoutingMode) {
        getPrefs(context).edit()
                .putInt(KEY_INCOMING_SIM_FILTER, incomingSimFilter)
                .putInt(KEY_OUTGOING_SIM_MODE, outgoingSimMode)
                .putInt(KEY_CHANNEL_ROUTING_MODE, channelRoutingMode)
                .apply();
        notifyStateChanged(context);
    }

    public static String getMessageTemplate(Context context) {
        String tpl = getPrefs(context).getString(KEY_MESSAGE_TEMPLATE, MessageRules.DEFAULT_TEMPLATE);
        return TextUtils.isEmpty(tpl) ? MessageRules.DEFAULT_TEMPLATE : tpl;
    }

    public static void setMessageTemplate(Context context, String template) {
        String value = TextUtils.isEmpty(template) ? MessageRules.DEFAULT_TEMPLATE : template;
        getPrefs(context).edit().putString(KEY_MESSAGE_TEMPLATE, value).apply();
        notifyStateChanged(context);
    }

    public static boolean isForwardingEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_FORWARDING_ENABLED, false);
    }

    public static void setForwardingEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_FORWARDING_ENABLED, enabled).apply();
        notifyStateChanged(context);
    }

    public static int getThemeMode(Context context) {
        return getPrefs(context).getInt(KEY_THEME_MODE, THEME_SYSTEM);
    }

    public static void setThemeMode(Context context, int mode) {
        getPrefs(context).edit().putInt(KEY_THEME_MODE, mode).apply();
    }

    public static synchronized void appendLog(Context context, String entry) {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        String newLine = "[" + timestamp + "] " + entry;

        String existing = getPrefs(context).getString(KEY_LOGS, "");
        StringBuilder updated = new StringBuilder(newLine);
        if (!TextUtils.isEmpty(existing)) {
            String[] lines = existing.split("\n");
            int limit = Math.min(lines.length, MAX_LOG_LINES - 1);
            for (int i = 0; i < limit; i++) {
                updated.append('\n').append(lines[i]);
            }
        }

        getPrefs(context).edit().putString(KEY_LOGS, updated.toString()).apply();
        notifyStateChanged(context);
    }

    public static synchronized String getLogs(Context context) {
        return getPrefs(context).getString(KEY_LOGS, "");
    }

    public static synchronized void clearLogs(Context context) {
        getPrefs(context).edit().remove(KEY_LOGS).apply();
        notifyStateChanged(context);
    }

    public static void notifyStateChanged(Context context) {
        Intent intent = new Intent(ACTION_STATE_CHANGED);
        intent.setPackage(context.getPackageName());
        context.sendBroadcast(intent);
    }
}

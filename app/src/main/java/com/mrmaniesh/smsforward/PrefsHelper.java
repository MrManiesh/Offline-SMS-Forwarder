package com.mrmaniesh.smsforward;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.Patterns;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Local SharedPreferences helper for SMS/Email forwarding configuration and local event logs.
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
    private static final int MAX_LOG_LINES = 30;

    private PrefsHelper() {
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getTargetNumber(Context context) {
        return getPrefs(context).getString(KEY_TARGET_NUMBER, "").trim();
    }

    public static void setTargetNumber(Context context, String phoneNumber) {
        String sanitized = phoneNumber == null ? "" : phoneNumber.trim();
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

    public static void setEmailSettings(
            Context context,
            String gmailAddress,
            String appPassword,
            String recipientEmail) {
        String cleanGmail = gmailAddress == null ? "" : gmailAddress.trim();
        String cleanPass = sanitizeAppPassword(appPassword);
        String cleanRecipient = recipientEmail == null ? "" : recipientEmail.trim();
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
                && isValidEmail(getEmailRecipient(context));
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

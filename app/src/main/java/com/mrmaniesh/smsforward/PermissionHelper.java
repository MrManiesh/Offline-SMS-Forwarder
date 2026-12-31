package com.mrmaniesh.smsforward;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PowerManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Helper for checking required and optional runtime permissions across Android API levels.
 */
public final class PermissionHelper {

    private PermissionHelper() {
    }

    public static boolean hasReceiveSmsPermission(Context context) {
        return hasPermission(context, Manifest.permission.RECEIVE_SMS);
    }

    public static boolean hasSendSmsPermission(Context context) {
        return hasPermission(context, Manifest.permission.SEND_SMS);
    }

    public static boolean hasReadPhoneStatePermission(Context context) {
        return hasPermission(context, Manifest.permission.READ_PHONE_STATE);
    }

    public static boolean isIgnoringBatteryOptimizations(Context context) {
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(context.getPackageName());
    }

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return hasPermission(context, Manifest.permission.POST_NOTIFICATIONS);
    }

    public static boolean hasSmsPermissions(Context context) {
        return hasReceiveSmsPermission(context) && hasSendSmsPermission(context);
    }

    public static boolean hasRequiredPermissionsForActiveChannels(Context context) {
        if (!hasReceiveSmsPermission(context)) {
            return false;
        }
        if (PrefsHelper.isSmsChannelEnabled(context) && !hasSendSmsPermission(context)) {
            return false;
        }
        return true;
    }

    public static boolean hasAllRequiredPermissions(Context context) {
        return hasSmsPermissions(context)
                && hasNotificationPermission(context)
                && hasReadPhoneStatePermission(context);
    }

    public static String[] getMissingPermissions(Context context) {
        List<String> missing = new ArrayList<>();
        if (!hasReceiveSmsPermission(context)) {
            missing.add(Manifest.permission.RECEIVE_SMS);
        }
        if (!hasSendSmsPermission(context)) {
            missing.add(Manifest.permission.SEND_SMS);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !hasNotificationPermission(context)) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!hasReadPhoneStatePermission(context)) {
            missing.add(Manifest.permission.READ_PHONE_STATE);
        }
        return missing.toArray(new String[0]);
    }

    private static boolean hasPermission(Context context, String permission) {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }
}

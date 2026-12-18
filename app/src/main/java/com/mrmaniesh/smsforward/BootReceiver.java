package com.mrmaniesh.smsforward;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * BroadcastReceiver that automatically restarts SmsForwarderService after device boot
 * or app update when forwarding is enabled.
 */
public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";
    private static final String ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }

        String action = intent.getAction();
        boolean isBootOrUpgrade = Intent.ACTION_BOOT_COMPLETED.equals(action)
                || ACTION_QUICKBOOT_POWERON.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);

        if (!isBootOrUpgrade) {
            return;
        }

        if (!PrefsHelper.isForwardingEnabled(context)) {
            Log.d(TAG, "Forwarding disabled; skipping auto-start on " + action);
            return;
        }

        if (!PermissionHelper.hasRequiredPermissionsForActiveChannels(context)) {
            Log.w(TAG, "SMS permissions missing; cannot auto-start service on " + action);
            PrefsHelper.appendLog(context, "Boot auto-start skipped: missing SMS permissions.");
            return;
        }

        try {
            Log.i(TAG, "Restarting SmsForwarderService on " + action);
            PrefsHelper.appendLog(context, "Device boot detected (" + action + "); restarting service.");
            SmsForwarderService.start(context);
        } catch (Exception e) {
            Log.e(TAG, "Failed to start foreground service on boot", e);
            PrefsHelper.appendLog(context, "Boot auto-start failed: " + e.getMessage());
        }
    }
}

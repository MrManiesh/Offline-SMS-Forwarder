package com.mrmaniesh.smsforward;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.SmsManager;
import android.util.Log;

/**
 * Receives sent-status callbacks from SmsManager and logs delivery results locally.
 */
public class SmsSendStatusReceiver extends BroadcastReceiver {

    public static final String EXTRA_SENDER = "extra_sender";
    public static final String EXTRA_TARGET = "extra_target";
    public static final String EXTRA_PART_INDEX = "extra_part_index";
    public static final String EXTRA_PART_TOTAL = "extra_part_total";

    private static final String TAG = "SmsSendStatusReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String sender = intent.getStringExtra(EXTRA_SENDER);
        String target = intent.getStringExtra(EXTRA_TARGET);
        int partIndex = intent.getIntExtra(EXTRA_PART_INDEX, 1);
        int partTotal = intent.getIntExtra(EXTRA_PART_TOTAL, 1);

        String partInfo = partTotal > 1 ? (" (part " + partIndex + "/" + partTotal + ")") : "";
        int resultCode = getResultCode();

        if (resultCode == Activity.RESULT_OK) {
            Log.d(TAG, "Forwarded SMS sent to " + target + partInfo);
            if (partIndex == 1) {
                PrefsHelper.incrementForwardedCount(context);
            }
            PrefsHelper.appendLog(context,
                    "Sent SMS from " + safe(sender) + " -> " + safe(target) + partInfo);
        } else {
            String reason = describeError(resultCode);
            Log.e(TAG, "Failed to forward SMS to " + target + partInfo + ": " + reason);
            PrefsHelper.appendLog(context,
                    "Failed SMS from " + safe(sender) + " -> " + safe(target)
                            + partInfo + " (" + reason + ")");
        }
    }

    private static String safe(String value) {
        return value == null ? "Unknown" : value;
    }

    private static String describeError(int resultCode) {
        switch (resultCode) {
            case SmsManager.RESULT_ERROR_GENERIC_FAILURE:
                return "Generic failure";
            case SmsManager.RESULT_ERROR_NO_SERVICE:
                return "No cellular service";
            case SmsManager.RESULT_ERROR_NULL_PDU:
                return "Null PDU";
            case SmsManager.RESULT_ERROR_RADIO_OFF:
                return "Radio off / Airplane mode";
            default:
                return "Error code " + resultCode;
        }
    }
}

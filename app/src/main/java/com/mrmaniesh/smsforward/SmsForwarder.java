package com.mrmaniesh.smsforward;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.telephony.SmsManager;
import android.telephony.SubscriptionManager;
import android.text.TextUtils;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Forwards formatted SMS messages to one or more target phone numbers via SmsManager.
 */
public final class SmsForwarder {

    private static final String TAG = "SmsForwarder";
    private static final AtomicInteger REQUEST_CODE_SEQ = new AtomicInteger(1000);

    private SmsForwarder() {
    }

    public static void forwardFormattedSms(
            Context context,
            String sender,
            String formattedText,
            int incomingSubId) {
        if (!PermissionHelper.hasSendSmsPermission(context)) {
            Log.w(TAG, "SEND_SMS permission not granted; cannot forward SMS.");
            PrefsHelper.appendLog(context, "Skipped SMS from " + safeSender(sender) + ": missing SEND_SMS permission");
            return;
        }

        List<String> targets = PrefsHelper.getTargetNumbers(context);
        if (targets.isEmpty()) {
            Log.w(TAG, "Target phone number(s) not configured; cannot forward SMS.");
            PrefsHelper.appendLog(context, "Skipped SMS from " + safeSender(sender) + ": no target number set");
            return;
        }

        SmsManager smsManager = SimHelper.getSmsManagerForOutgoing(context, incomingSubId);
        if (smsManager == null) {
            Log.e(TAG, "SmsManager unavailable on this device.");
            PrefsHelper.appendLog(context, "Failed to forward SMS from " + safeSender(sender) + ": SmsManager unavailable");
            return;
        }

        String safeSender = safeSender(sender);
        String payload = TextUtils.isEmpty(formattedText) ? ("From: " + safeSender) : formattedText;

        for (String targetNumber : targets) {
            sendPayloadToSingleTarget(context, smsManager, safeSender, targetNumber, payload);
        }
    }

    public static String sendTestSms(Context context) {
        if (!PermissionHelper.hasSendSmsPermission(context)) {
            return "Grant SEND_SMS permission first.";
        }
        List<String> targets = PrefsHelper.getTargetNumbers(context);
        if (targets.isEmpty()) {
            return "Save at least one target phone number first.";
        }
        SmsManager smsManager = SimHelper.getSmsManagerForOutgoing(
                context, SubscriptionManager.INVALID_SUBSCRIPTION_ID);
        if (smsManager == null) {
            return "SmsManager unavailable on this device.";
        }

        String testBody = MessageRules.formatMessage(
                context,
                "Test Sender",
                "Offline SMS Forwarder v3.2 test message.",
                "SIM 1",
                1,
                "123456"
        );
        for (String targetNumber : targets) {
            sendPayloadToSingleTarget(context, smsManager, "Test", targetNumber, testBody);
        }
        return "Test SMS queued to " + targets.size() + " target(s). Check Activity log for carrier status.";
    }

    private static void sendPayloadToSingleTarget(
            Context context,
            SmsManager smsManager,
            String safeSender,
            String targetNumber,
            String payload) {
        try {
            ArrayList<String> parts = smsManager.divideMessage(payload);
            if (parts == null || parts.isEmpty()) {
                return;
            }

            if (parts.size() == 1) {
                PendingIntent sentIntent = createSentPendingIntent(context, safeSender, targetNumber, 1, 1);
                smsManager.sendTextMessage(targetNumber, null, parts.get(0), sentIntent, null);
            } else {
                ArrayList<PendingIntent> sentIntents = new ArrayList<>(parts.size());
                for (int i = 0; i < parts.size(); i++) {
                    sentIntents.add(createSentPendingIntent(
                            context, safeSender, targetNumber, i + 1, parts.size()));
                }
                smsManager.sendMultipartTextMessage(targetNumber, null, parts, sentIntents, null);
            }

            Log.i(TAG, "Queued SMS forward from " + safeSender + " to " + targetNumber);
        } catch (Exception e) {
            Log.e(TAG, "Exception while forwarding SMS to " + targetNumber, e);
            PrefsHelper.appendLog(context,
                    "Error forwarding SMS to " + targetNumber + ": " + e.getMessage());
        }
    }

    private static PendingIntent createSentPendingIntent(
            Context context,
            String sender,
            String targetNumber,
            int partIndex,
            int partTotal) {
        Intent intent = new Intent(context, SmsSendStatusReceiver.class);
        intent.putExtra(SmsSendStatusReceiver.EXTRA_SENDER, sender);
        intent.putExtra(SmsSendStatusReceiver.EXTRA_TARGET, targetNumber);
        intent.putExtra(SmsSendStatusReceiver.EXTRA_PART_INDEX, partIndex);
        intent.putExtra(SmsSendStatusReceiver.EXTRA_PART_TOTAL, partTotal);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        int requestCode = REQUEST_CODE_SEQ.getAndIncrement();
        return PendingIntent.getBroadcast(context, requestCode, intent, flags);
    }

    private static String safeSender(String sender) {
        return TextUtils.isEmpty(sender) ? "Unknown" : sender.trim();
    }
}

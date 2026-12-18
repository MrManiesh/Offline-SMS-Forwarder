package com.mrmaniesh.smsforward;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.text.TextUtils;
import android.util.Log;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * BroadcastReceiver that listens for incoming SMS_RECEIVED broadcasts,
 * extracts the sender and full message body, and triggers SMS and/or Email forwarding.
 */
public class SmsReceiver extends BroadcastReceiver {

    private static final String TAG = "SmsReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }

        if (!PrefsHelper.isForwardingEnabled(context)) {
            Log.d(TAG, "Forwarding is disabled; ignoring incoming SMS.");
            return;
        }

        if (!PermissionHelper.hasReceiveSmsPermission(context)) {
            Log.w(TAG, "RECEIVE_SMS permission not granted; cannot read incoming SMS.");
            return;
        }

        SmsMessage[] messages = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (messages == null || messages.length == 0) {
            return;
        }

        // Combine multi-part SMS PDUs per originating sender in arrival order.
        Map<String, StringBuilder> groupedBodies = new LinkedHashMap<>();
        for (SmsMessage sms : messages) {
            if (sms == null) {
                continue;
            }
            String sender = sms.getDisplayOriginatingAddress();
            if (TextUtils.isEmpty(sender)) {
                sender = sms.getOriginatingAddress();
            }
            if (TextUtils.isEmpty(sender)) {
                sender = "Unknown";
            }

            String bodyPart = sms.getMessageBody();
            if (bodyPart == null) {
                bodyPart = "";
            }

            StringBuilder bodyBuilder = groupedBodies.get(sender);
            if (bodyBuilder == null) {
                bodyBuilder = new StringBuilder();
                groupedBodies.put(sender, bodyBuilder);
            }
            bodyBuilder.append(bodyPart);
        }

        if (groupedBodies.isEmpty()) {
            return;
        }

        boolean forwardViaSms = PrefsHelper.isSmsChannelEnabled(context);
        boolean forwardViaEmail = PrefsHelper.isEmailChannelEnabled(context);

        if (forwardViaSms) {
            for (Map.Entry<String, StringBuilder> entry : groupedBodies.entrySet()) {
                String sender = entry.getKey();
                String fullBody = entry.getValue().toString();
                Log.i(TAG, "Forwarding SMS from " + sender + " (length=" + fullBody.length() + ")");
                SmsForwarder.forwardSms(context, sender, fullBody);
            }
        }

        if (forwardViaEmail) {
            PendingResult pendingResult = goAsync();
            EmailForwarder.forwardBatchAsync(context, groupedBodies, pendingResult);
        }
    }
}

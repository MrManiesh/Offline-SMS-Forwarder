package com.mrmaniesh.smsforward;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.text.TextUtils;
import android.util.Log;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BroadcastReceiver that listens for incoming SMS_RECEIVED broadcasts,
 * reconstructs multipart SMS per sender, applies filtering/Dual-SIM/routing rules,
 * and dispatches formatted messages to SmsForwarder and/or EmailForwarder.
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

        SimHelper.IncomingSimInfo simInfo = SimHelper.extractIncomingSim(context, intent);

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

        boolean highlightOtp = PrefsHelper.isHighlightOtpEnabled(context);
        List<EmailForwarder.EmailPayload> emailPayloads = new ArrayList<>();

        for (Map.Entry<String, StringBuilder> entry : groupedBodies.entrySet()) {
            String sender = entry.getKey();
            String fullBody = entry.getValue().toString();

            MessageRules.EvaluationResult eval =
                    MessageRules.evaluate(context, sender, fullBody, simInfo);
            if (!eval.shouldForward) {
                Log.i(TAG, "Skipped SMS from " + sender + ": " + eval.skipReason);
                PrefsHelper.incrementFilteredCount(context);
                PrefsHelper.appendLog(context, "Skipped SMS from " + sender + ": " + eval.skipReason);
                continue;
            }

            String formatted = MessageRules.formatMessage(
                    context, sender, fullBody, simInfo.label, simInfo.subscriptionId, eval.extractedOtp);

            if (eval.forwardViaSms) {
                String smsText = formatted;
                if (highlightOtp && !TextUtils.isEmpty(eval.extractedOtp)
                        && !smsText.contains("OTP:")) {
                    smsText = "[OTP: " + eval.extractedOtp + "]\n" + smsText;
                }
                SmsForwarder.forwardFormattedSms(
                        context, sender, smsText, simInfo.subscriptionId);
            }

            if (eval.forwardViaEmail) {
                String subject = "Forwarded SMS from " + sender;
                if (highlightOtp && !TextUtils.isEmpty(eval.extractedOtp)) {
                    subject = "[OTP: " + eval.extractedOtp + "] " + subject;
                }
                emailPayloads.add(new EmailForwarder.EmailPayload(sender, subject, formatted));
            }
        }

        if (!emailPayloads.isEmpty()) {
            PendingResult pendingResult = goAsync();
            EmailForwarder.forwardBatchAsync(context, emailPayloads, pendingResult);
        }
    }
}

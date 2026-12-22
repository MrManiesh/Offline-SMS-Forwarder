package com.mrmaniesh.smsforward;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;
import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Pure-Java Gmail SMTP-over-SSL (port 465) forwarder supporting multiple recipients,
 * custom formatted message bodies, and optional OTP subject highlighting.
 */
public final class EmailForwarder {

    public interface TestCallback {
        void onResult(boolean success, String message);
    }

    public static final class EmailPayload {
        public final String sender;
        public final String subject;
        public final String bodyText;

        public EmailPayload(String sender, String subject, String bodyText) {
            this.sender = sender;
            this.subject = subject;
            this.bodyText = bodyText;
        }
    }

    private static final String TAG = "EmailForwarder";
    private static final String GMAIL_SMTP_HOST = "smtp.gmail.com";
    private static final int GMAIL_SMTP_SSL_PORT = 465;
    private static final int SOCKET_TIMEOUT_MS = 15000;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private EmailForwarder() {
    }

    public static void forwardBatchAsync(
            final Context context,
            final List<EmailPayload> payloads,
            final BroadcastReceiver.PendingResult pendingResult) {
        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    for (EmailPayload item : payloads) {
                        sendPayloadSync(appContext, item);
                    }
                } finally {
                    if (pendingResult != null) {
                        pendingResult.finish();
                    }
                }
            }
        });
    }

    public static void sendTestEmailAsync(final Context context, final TestCallback callback) {
        final Context appContext = context.getApplicationContext();
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                String testBody = MessageRules.formatMessage(
                        appContext,
                        "Test Sender",
                        "Your Gmail App Password forwarding setup is working.",
                        "SIM",
                        "123456"
                );
                final String error = sendRawMessage(
                        appContext,
                        "Offline SMS Forwarder v3.0 Test",
                        testBody
                );
                final boolean ok = (error == null);
                List<String> recipients = PrefsHelper.getEmailRecipients(appContext);
                final String targetDesc = TextUtils.join(", ", recipients);

                if (ok) {
                    PrefsHelper.appendLog(appContext, "Test email sent -> " + targetDesc);
                } else {
                    PrefsHelper.appendLog(appContext, "Test email failed (" + error + ")");
                }
                if (callback != null) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onResult(ok, ok
                                    ? "Test email sent to " + targetDesc
                                    : error);
                        }
                    });
                }
            }
        });
    }

    private static void sendPayloadSync(Context context, EmailPayload item) {
        String safeSender = TextUtils.isEmpty(item.sender) ? "Unknown" : item.sender.trim();
        List<String> recipients = PrefsHelper.getEmailRecipients(context);
        String targetDesc = TextUtils.join(", ", recipients);

        String error = sendRawMessage(context, item.subject, item.bodyText);
        if (error == null) {
            Log.i(TAG, "Email forwarded from " + safeSender + " to " + targetDesc);
            PrefsHelper.appendLog(context, "Emailed SMS from " + safeSender + " -> " + targetDesc);
        } else {
            Log.e(TAG, "Email forward failed from " + safeSender + ": " + error);
            PrefsHelper.appendLog(context, "Email failed from " + safeSender + " (" + error + ")");
        }
    }

    private static String sendRawMessage(Context context, String subject, String bodyText) {
        String gmail = PrefsHelper.getGmailAddress(context);
        String appPassword = PrefsHelper.sanitizeAppPassword(PrefsHelper.getGmailAppPassword(context));
        List<String> recipients = PrefsHelper.getEmailRecipients(context);

        if (!PrefsHelper.isValidEmail(gmail)) {
            return "Invalid or missing Gmail address";
        }
        if (!PrefsHelper.isValidAppPassword(appPassword)) {
            return "Invalid or missing Gmail App Password";
        }
        if (recipients.isEmpty()) {
            return "Invalid or missing Forward To email address";
        }
        if (!isNetworkAvailable(context)) {
            return "No active internet connection";
        }

        SSLSocket socket = null;
        try {
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            socket = (SSLSocket) factory.createSocket();
            socket.connect(new InetSocketAddress(GMAIL_SMTP_HOST, GMAIL_SMTP_SSL_PORT), SOCKET_TIMEOUT_MS);
            socket.setSoTimeout(SOCKET_TIMEOUT_MS);
            socket.startHandshake();

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            expectCode(reader, 220, "SMTP greeting");

            sendLine(writer, "EHLO localhost");
            expectCode(reader, 250, "EHLO");

            sendLine(writer, "AUTH LOGIN");
            expectCode(reader, 334, "AUTH LOGIN");

            sendLine(writer, Base64.encodeToString(
                    gmail.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
            expectCode(reader, 334, "SMTP username");

            sendLine(writer, Base64.encodeToString(
                    appPassword.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
            SmtpResponse authResp = readResponse(reader);
            if (authResp.code != 235) {
                if (authResp.code == 535 || authResp.code == 534) {
                    return "Gmail rejected login (check Gmail ID & App Password)";
                }
                return "SMTP auth failed (" + authResp.code + ")";
            }

            sendLine(writer, "MAIL FROM:<" + sanitizeHeaderAddr(gmail) + ">");
            expectCode(reader, 250, "MAIL FROM");

            for (String rcpt : recipients) {
                sendLine(writer, "RCPT TO:<" + sanitizeHeaderAddr(rcpt) + ">");
                expectCode(reader, 250, "RCPT TO");
            }

            sendLine(writer, "DATA");
            expectCode(reader, 354, "DATA");

            String mimePayload = buildMimeMessage(gmail, recipients, subject, bodyText);
            writer.write(mimePayload);
            writer.write("\r\n.\r\n");
            writer.flush();
            expectCode(reader, 250, "DATA commit");

            sendLine(writer, "QUIT");
            return null;
        } catch (IOException e) {
            return e.getMessage() != null ? e.getMessage() : "SMTP I/O error";
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static String buildMimeMessage(
            String fromEmail,
            List<String> toEmails,
            String subject,
            String bodyText) {
        String encodedSubject = "=?UTF-8?B?"
                + Base64.encodeToString(subject.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP)
                + "?=";
        String dateHeader = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
                .format(new Date());
        String encodedBody = Base64.encodeToString(
                bodyText.getBytes(StandardCharsets.UTF_8), Base64.DEFAULT)
                .replace("\r\n", "\n")
                .replace("\n", "\r\n");

        StringBuilder toHeader = new StringBuilder();
        for (int i = 0; i < toEmails.size(); i++) {
            if (i > 0) {
                toHeader.append(", ");
            }
            toHeader.append('<').append(sanitizeHeaderAddr(toEmails.get(i))).append('>');
        }

        return "From: \"Offline SMS Forwarder\" <" + sanitizeHeaderAddr(fromEmail) + ">\r\n"
                + "To: " + toHeader + "\r\n"
                + "Subject: " + encodedSubject + "\r\n"
                + "Date: " + dateHeader + "\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n"
                + "\r\n"
                + encodedBody;
    }

    private static String sanitizeHeaderAddr(String value) {
        return value.replace("\r", "").replace("\n", "").replace("<", "").replace(">", "").trim();
    }

    private static void sendLine(BufferedWriter writer, String line) throws IOException {
        writer.write(line);
        writer.write("\r\n");
        writer.flush();
    }

    private static void expectCode(BufferedReader reader, int expectedCode, String stage)
            throws IOException {
        SmtpResponse resp = readResponse(reader);
        if (resp.code != expectedCode) {
            throw new IOException(stage + " failed (" + resp.code + "): " + resp.message);
        }
    }

    private static SmtpResponse readResponse(BufferedReader reader) throws IOException {
        StringBuilder fullMsg = new StringBuilder();
        int code = -1;
        String line;
        while ((line = reader.readLine()) != null) {
            if (fullMsg.length() > 0) {
                fullMsg.append(' ');
            }
            fullMsg.append(line);
            if (line.length() >= 3) {
                try {
                    code = Integer.parseInt(line.substring(0, 3));
                } catch (NumberFormatException ignored) {
                }
            }
            if (line.length() < 4 || line.charAt(3) != '-') {
                break;
            }
        }
        if (code == -1) {
            throw new IOException("Connection closed by Gmail SMTP server");
        }
        return new SmtpResponse(code, fullMsg.toString());
    }

    private static boolean isNetworkAvailable(Context context) {
        ConnectivityManager cm =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) {
            return true;
        }
        Network network = cm.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private static final class SmtpResponse {
        final int code;
        final String message;

        SmtpResponse(int code, String message) {
            this.code = code;
            this.message = message;
        }
    }
}

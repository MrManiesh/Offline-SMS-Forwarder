package com.mrmaniesh.smsforward;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Build;
import android.os.IBinder;
import android.text.TextUtils;
import android.util.Log;

/**
 * Foreground Service with a persistent, non-dismissible notification
 * that keeps the offline SMS forwarder active in the background.
 */
public class SmsForwarderService extends Service {

    private static final String TAG = "SmsForwarderService";
    private static final String CHANNEL_ID = "sms_forwarder_channel";
    private static final int NOTIFICATION_ID = 1001;

    public static final String ACTION_START = "com.mrmaniesh.smsforward.ACTION_START_SERVICE";
    public static final String ACTION_REFRESH = "com.mrmaniesh.smsforward.ACTION_REFRESH_NOTIFICATION";

    private static volatile boolean running = false;
    private ConnectivityManager.NetworkCallback networkCallback;

    public static boolean isRunning() {
        return running;
    }

    public static void start(Context context) {
        Intent serviceIntent = new Intent(context, SmsForwarderService.class);
        serviceIntent.setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }
    }

    public static void stop(Context context) {
        Intent serviceIntent = new Intent(context, SmsForwarderService.class);
        context.stopService(serviceIntent);
    }

    public static void refreshNotificationIfRunning(Context context) {
        if (!running) {
            return;
        }
        Intent serviceIntent = new Intent(context, SmsForwarderService.class);
        serviceIntent.setAction(ACTION_REFRESH);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        registerNetworkCallback();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!PrefsHelper.isForwardingEnabled(this)) {
            Log.i(TAG, "Forwarding disabled in preferences; stopping service.");
            stopSelf();
            return START_NOT_STICKY;
        }

        Notification notification = buildPersistentNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }

        boolean wasRunning = running;
        running = true;
        if (!wasRunning) {
            PrefsHelper.appendLog(this, "Foreground service started.");
        } else {
            PrefsHelper.notifyStateChanged(this);
        }

        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterNetworkCallback();
        running = false;
        stopForeground(STOP_FOREGROUND_REMOVE);
        PrefsHelper.notifyStateChanged(this);
        super.onDestroy();
    }

    private void registerNetworkCallback() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) {
                return;
            }
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    if (PrefsHelper.isForwardingEnabled(SmsForwarderService.this)
                            && PrefsHelper.isEmailChannelEnabled(SmsForwarderService.this)
                            && PrefsHelper.getPendingEmailCount(SmsForwarderService.this) > 0) {
                        EmailForwarder.retryPendingAsync(SmsForwarderService.this, null);
                    }
                }
            };
            cm.registerDefaultNetworkCallback(networkCallback);
        } catch (Exception e) {
            Log.w(TAG, "Could not register network callback", e);
        }
    }

    private void unregisterNetworkCallback() {
        if (networkCallback == null) {
            return;
        }
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm != null) {
                cm.unregisterNetworkCallback(networkCallback);
            }
        } catch (Exception ignored) {
        }
        networkCallback = null;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager == null) {
                return;
            }
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getString(R.string.notification_channel_description));
            channel.setShowBadge(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            manager.createNotificationChannel(channel);
        }
    }

    private Notification buildPersistentNotification() {
        boolean smsOn = PrefsHelper.isSmsChannelEnabled(this);
        boolean emailOn = PrefsHelper.isEmailChannelEnabled(this);
        java.util.List<String> phones = PrefsHelper.getTargetNumbers(this);
        java.util.List<String> emails = PrefsHelper.getEmailRecipients(this);

        String targetNumber = formatTargetSummary(phones);
        String targetEmail = formatTargetSummary(emails);

        String contentText;
        if (smsOn && emailOn && !phones.isEmpty() && !emails.isEmpty()) {
            contentText = getString(R.string.notification_text_both, targetNumber, targetEmail);
        } else if (smsOn && !phones.isEmpty()) {
            contentText = getString(R.string.notification_text_forwarding, targetNumber);
        } else if (emailOn && !emails.isEmpty()) {
            contentText = getString(R.string.notification_text_email, targetEmail);
        } else {
            contentText = getString(R.string.notification_text_waiting);
        }

        Intent openAppIntent = new Intent(this, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPendingIntent = PendingIntent.getActivity(
                this,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        builder.setContentTitle(getString(R.string.notification_title))
                .setContentText(contentText)
                .setSmallIcon(R.drawable.ic_sms_forward)
                .setContentIntent(contentPendingIntent)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }

        return builder.build();
    }

    private static String formatTargetSummary(java.util.List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        if (items.size() == 1) {
            return items.get(0);
        }
        return items.get(0) + " (+" + (items.size() - 1) + " more)";
    }
}

package com.Break.accessibility;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.Break.R;

/**
 * AccessibilityGuardNotifier
 * --------------------------
 * The "Break's accessibility access is off" reminder. Tapping it opens Android's
 * accessibility settings. Wording stays neutral: Android also switches the service off
 * after a crash or force-stop, so this is not always something the user did.
 *
 * Logging tag: ACC_GUARD, prefix [NOTIFY]
 */
final class AccessibilityGuardNotifier {

    private static final String TAG = "ACC_GUARD";
    private static final String CHANNEL_ID = "BreakAccessibilityAlerts";
    private static final String CHANNEL_NAME = "Protection alerts";
    private static final int NOTIFICATION_ID = 2101;

    private AccessibilityGuardNotifier() {}

    /** @return false when Android would not show it (notifications are off for Break) */
    static boolean show(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Log.d(TAG, "[NOTIFY] skipped — notifications are off for Break");
            return false;
        }
        createChannel(manager);

        Intent open = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap = PendingIntent.getActivity(context, NOTIFICATION_ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String text = "Reels, Shorts and website blocking have stopped. Tap to turn it back on.";
        manager.notify(NOTIFICATION_ID, new NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle("Break’s accessibility access is off")
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setSmallIcon(R.drawable.ic_vpn)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build());
        Log.i(TAG, "[NOTIFY] posted");
        return true;
    }

    static void clear(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.cancel(NOTIFICATION_ID);
    }

    private static void createChannel(NotificationManager manager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Tells you when Break’s accessibility access is switched off");
        manager.createNotificationChannel(channel);
    }
}

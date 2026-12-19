package com.ahsan.voicereminder;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;

/**
 * Runs when a reminder is due. Opens the full-screen AlarmActivity and also
 * posts an alarm notification (full-screen intent) as a backup.
 */
public class AlarmReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "reminder_alarm_v1";

    @Override
    public void onReceive(Context context, Intent intent) {
        int id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1);
        ReminderStore.Reminder r = ReminderStore.get(context, id);
        if (r == null) return;

        Intent show = AlarmActivity.intentFor(context, id);

        // 1) notification with full-screen intent (turns screen on when phone is locked)
        ensureChannel(context);
        PendingIntent fullPi = PendingIntent.getActivity(context, id, show,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("Reminder")
                .setContentText(r.task)
                .setStyle(new Notification.BigTextStyle().bigText(r.task))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(fullPi)
                .setFullScreenIntent(fullPi, true)
                .setAutoCancel(true)
                .setOngoing(true);
        Notification n = b.build();
        n.flags |= Notification.FLAG_INSISTENT; // keep ringing until opened
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        try {
            nm.notify(id, n);
        } catch (SecurityException ignored) {
            // notifications not allowed
        }

        // 2) open the reminder screen directly (works when "Appear on top" is allowed)
        try {
            context.startActivity(show);
        } catch (Exception ignored) {
        }
    }

    public static void ensureChannel(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Reminder alarms",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Rings and shows your reminder on screen");
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        ch.setSound(sound, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 800, 400, 800, 400, 800});
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }
}

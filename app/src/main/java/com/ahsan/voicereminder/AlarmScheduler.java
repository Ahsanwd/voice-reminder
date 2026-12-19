package com.ahsan.voicereminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Sets / cancels the system alarm for a reminder. */
public final class AlarmScheduler {

    public static final String EXTRA_ID = "reminder_id";

    private AlarmScheduler() {}

    private static PendingIntent firePi(Context c, int id) {
        Intent i = new Intent(c, AlarmReceiver.class);
        i.setAction("com.ahsan.voicereminder.FIRE." + id);
        i.putExtra(EXTRA_ID, id);
        return PendingIntent.getBroadcast(c, id, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static boolean canSchedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (Build.VERSION.SDK_INT >= 31) return am.canScheduleExactAlarms();
        return true;
    }

    public static void schedule(Context c, ReminderStore.Reminder r) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long when = Math.max(r.time, System.currentTimeMillis() + 3000);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent showPi = PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            // setAlarmClock = real alarm: exact, wakes the phone, works in battery saver / Doze
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, showPi), firePi(c, r.id));
        } catch (SecurityException e) {
            // exact alarms not allowed: fall back to a normal wake-up alarm
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, firePi(c, r.id));
        }
    }

    public static void cancel(Context c, int id) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(firePi(c, id));
    }

    public static void rescheduleAll(Context c) {
        for (ReminderStore.Reminder r : ReminderStore.all(c)) schedule(c, r);
    }
}

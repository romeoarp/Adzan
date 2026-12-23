package com.romeoarp.adzan;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/** Memasang satu alarm untuk salat berikutnya; setiap alarm memasang alarm sesudahnya. */
final class Scheduler {
    static final String ACTION_PRAYER = "com.romeoarp.adzan.PRAYER";
    static final String ACTION_TEST = "com.romeoarp.adzan.TEST";

    private Scheduler() {}

    static void schedule(Context c, long after) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long[] next = new Prefs(c).next(Math.max(after, System.currentTimeMillis()), true);
        if (next == null) {
            am.cancel(pending(c, ACTION_PRAYER, 0, 0, 0));
            return;
        }
        int prayer = (int) next[0];
        set(c, am, next[1], pending(c, ACTION_PRAYER, prayer, next[1], 0));
    }

    static void test(Context c, int mode, long at) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        set(c, am, at, pending(c, ACTION_TEST, PrayTimes.ZUHUR, at, mode));
    }

    private static void set(Context c, AlarmManager am, long at, PendingIntent pi) {
        PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            // Diperlakukan sebagai alarm jam: tetap tepat waktu saat HP tidur.
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
        } catch (SecurityException e) {
            // Android 12: izin alarm dicabut pengguna. Bisa terlambat beberapa menit.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static PendingIntent pending(Context c, String action, int prayer, long time, int mode) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(action)
                .putExtra("prayer", prayer).putExtra("time", time).putExtra("mode", mode);
        return PendingIntent.getBroadcast(c, 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}

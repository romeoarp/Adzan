package com.romeoarp.adzan;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Menerima alarm salat, juga HP menyala ulang dan perubahan jam. */
public class AlarmReceiver extends BroadcastReceiver {
    private static final long TOO_LATE = 20 * 60000L;

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        boolean test = Scheduler.ACTION_TEST.equals(action);
        if (!test && !Scheduler.ACTION_PRAYER.equals(action)) {
            Scheduler.schedule(c, 0);
            return;
        }
        int prayer = intent.getIntExtra("prayer", PrayTimes.ZUHUR);
        long time = intent.getLongExtra("time", 0);
        int mode = test ? intent.getIntExtra("mode", 0) : new Prefs(c).mode(prayer);
        // Pasang alarm berikutnya dulu, supaya rantai tidak putus bila langkah lain gagal.
        if (!test) Scheduler.schedule(c, time);

        if (mode == Prefs.MODE_MATI) return;
        if (System.currentTimeMillis() - time > TOO_LATE) mode = Prefs.MODE_DIAM;
        if (mode == Prefs.MODE_ADZAN) {
            Intent play = new Intent(c, AdzanService.class)
                    .putExtra("prayer", prayer).putExtra("time", time).putExtra("test", test);
            try {
                c.startForegroundService(play);
                return;
            } catch (RuntimeException e) {
                mode = Prefs.MODE_GETAR; // sistem menolak pemutar suara
            }
        }
        Notifier.show(c, prayer, time, test);
        if (mode == Prefs.MODE_GETAR) Notifier.vibrate(c);
    }
}

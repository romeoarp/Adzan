package com.romeoarp.adzan;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;

final class Notifier {
    static final int ID = 1;
    // Saluran ini sengaja tanpa suara dan getar; keduanya diatur aplikasi per waktu salat.
    private static final String CHANNEL = "waktu_salat";

    private Notifier() {}

    static NotificationManager manager(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    static Notification build(Context c, int prayer, long time, boolean test, boolean playing) {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Waktu salat",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null);
        ch.enableVibration(false);
        manager(c).createNotificationChannel(ch);

        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setColor(c.getColor(R.color.header))
                .setContentTitle(test ? "Tes adzan berhasil"
                        : "Waktunya salat " + PrayTimes.NAMES[prayer])
                .setContentText(Prefs.clock(time) + " · " + new Prefs(c).city())
                .setWhen(time).setShowWhen(true)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 1,
                        new Intent(c, MainActivity.class), flags));
        if (playing) {
            PendingIntent stop = PendingIntent.getService(c, 2,
                    new Intent(c, AdzanService.class).setAction(AdzanService.ACTION_STOP), flags);
            b.addAction(new Notification.Action.Builder(null, "Hentikan adzan", stop).build());
            b.setDeleteIntent(stop);
        }
        return b.build();
    }

    static void show(Context c, int prayer, long time, boolean test) {
        manager(c).notify(ID, build(c, prayer, time, test, false));
    }

    static void vibrate(Context c) {
        Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        if (v == null || !v.hasVibrator()) return;
        long[] pattern = {0, 700, 400, 700, 400, 700, 400, 1200};
        // Atribut alarm: tetap bergetar walau aplikasi tidak sedang dibuka.
        v.vibrate(VibrationEffect.createWaveform(pattern, -1), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM).build());
    }
}

package com.romeoarp.adzan;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.io.File;

/** Memutar adzan sampai selesai, dihentikan pengguna, atau ada telepon. */
public class AdzanService extends Service implements AudioManager.OnAudioFocusChangeListener,
        MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {
    static final String ACTION_STOP = "com.romeoarp.adzan.STOP";
    private static final long FALLBACK_TONE_MS = 30000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable finish = new Runnable() {
        @Override public void run() { finishPlaying(true); }
    };
    private MediaPlayer player;
    private int prayer;
    private long time;
    private boolean test;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            finishPlaying(false);
            return START_NOT_STICKY;
        }
        prayer = intent.getIntExtra("prayer", PrayTimes.ZUHUR);
        time = intent.getLongExtra("time", System.currentTimeMillis());
        test = intent.getBooleanExtra("test", false);
        startForeground(Notifier.ID, Notifier.build(this, prayer, time, test, true));

        release();
        AudioManager am = audio();
        if (am.getMode() != AudioManager.MODE_NORMAL) { // sedang menelepon
            Notifier.vibrate(this);
            finishPlaying(true);
            return START_NOT_STICKY;
        }
        am.requestAudioFocus(this, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);

        File file = new Prefs(this).soundFor(prayer);
        if (file != null && play(Uri.fromFile(file), false)) return START_NOT_STICKY;
        Uri tone = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
        if (tone != null && play(tone, true)) {
            handler.postDelayed(finish, FALLBACK_TONE_MS);
            return START_NOT_STICKY;
        }
        Notifier.vibrate(this);
        finishPlaying(true);
        return START_NOT_STICKY;
    }

    private boolean play(Uri uri, boolean loop) {
        MediaPlayer p = new MediaPlayer();
        try {
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            p.setDataSource(this, uri);
            p.setLooping(loop);
            p.setOnCompletionListener(this);
            p.setOnErrorListener(this);
            p.prepare();
            p.start();
            player = p;
            return true;
        } catch (Exception e) {
            p.release();
            return false;
        }
    }

    @Override public void onCompletion(MediaPlayer mp) { finishPlaying(true); }

    @Override
    public boolean onError(MediaPlayer mp, int what, int extra) {
        Notifier.vibrate(this);
        finishPlaying(true);
        return true;
    }

    @Override
    public void onAudioFocusChange(int change) {
        if (change == AudioManager.AUDIOFOCUS_LOSS
                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) finishPlaying(true);
    }

    private void finishPlaying(boolean keepNotification) {
        release();
        stopForeground(true);
        if (keepNotification) Notifier.show(this, prayer, time, test);
        stopSelf();
    }

    private void release() {
        handler.removeCallbacks(finish);
        if (player != null) {
            player.release();
            player = null;
        }
        audio().abandonAudioFocus(this);
    }

    private AudioManager audio() { return (AudioManager) getSystemService(Context.AUDIO_SERVICE); }

    @Override public void onDestroy() { release(); super.onDestroy(); }
}

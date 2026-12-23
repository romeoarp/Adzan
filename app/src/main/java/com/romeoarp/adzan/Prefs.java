package com.romeoarp.adzan;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Pengaturan pengguna dan jadwal yang dihasilkan darinya. */
final class Prefs {
    static final int MODE_ADZAN = 0, MODE_GETAR = 1, MODE_DIAM = 2, MODE_MATI = 3;
    static final String[] MODE_NAMES = {"Bunyi adzan", "Getar", "Diam (notifikasi saja)", "Mati"};
    static final String DEFAULT_CITY = "Kaohsiung";
    static final double DEFAULT_LAT = 22.6273, DEFAULT_LNG = 120.3014;

    final SharedPreferences sp;
    private final Context context;

    Prefs(Context c) {
        context = c.getApplicationContext();
        sp = context.getSharedPreferences("adzan", Context.MODE_PRIVATE);
    }

    int mode(int prayer) { return sp.getInt("mode" + prayer, MODE_ADZAN); }
    int offset(int prayer) { return sp.getInt("offset" + prayer, 0); }
    int method() { return sp.getInt("method", 0); }
    boolean hanafi() { return sp.getBoolean("hanafi", false); }
    boolean followPhone() { return sp.getBoolean("followPhone", false); }
    String city() { return sp.getString("city", DEFAULT_CITY); }
    double lat() { return Double.parseDouble(sp.getString("lat", String.valueOf(DEFAULT_LAT))); }
    double lng() { return Double.parseDouble(sp.getString("lng", String.valueOf(DEFAULT_LNG))); }

    void setLocation(String city, double lat, double lng, boolean followPhone) {
        sp.edit().putString("city", city).putString("lat", String.valueOf(lat))
                .putString("lng", String.valueOf(lng)).putBoolean("followPhone", followPhone).apply();
    }

    File soundFile(boolean subuh) {
        return new File(context.getFilesDir(), subuh ? "adzan_subuh" : "adzan");
    }

    /** File adzan yang dipilih, atau null bila belum ada. Subuh memakai adzan umum bila kosong. */
    File soundFor(int prayer) {
        if (prayer == PrayTimes.SUBUH && soundFile(true).exists()) return soundFile(true);
        return soundFile(false).exists() ? soundFile(false) : null;
    }

    /** Jadwal untuk hari ini + dayShift, termasuk koreksi menit. */
    long[] times(int dayShift) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 12);
        c.add(Calendar.DAY_OF_MONTH, dayShift);
        long[] t = PrayTimes.compute(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), lat(), lng(), method(), hanafi());
        for (int i = 0; i < t.length; i++) if (t[i] >= 0) t[i] += offset(i) * 60000L;
        return t;
    }

    /** {salat, waktu} berikutnya setelah "after", atau null. */
    long[] next(long after, boolean onlyActive) {
        for (int day = 0; day < 3; day++) {
            long[] t = times(day);
            for (int i = 0; i < t.length; i++) {
                if (i == PrayTimes.TERBIT || t[i] <= after) continue;
                if (onlyActive && mode(i) == MODE_MATI) continue;
                return new long[]{i, t[i]};
            }
        }
        return null;
    }

    static String clock(long time) {
        return time < 0 ? "–" : new SimpleDateFormat("HH.mm", Locale.US).format(new Date(time));
    }
}

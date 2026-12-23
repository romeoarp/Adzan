package com.romeoarp.adzan;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;

/** Perhitungan waktu salat dari posisi matahari. Tidak butuh internet. */
public final class PrayTimes {
    public static final int SUBUH = 0, TERBIT = 1, ZUHUR = 2, ASAR = 3, MAGRIB = 4, ISYA = 5;
    public static final String[] NAMES = {"Subuh", "Terbit", "Zuhur", "Asar", "Magrib", "Isya"};

    public static final String[] METHOD_NAMES = {
            "Muslim World League (18° / 17°)",
            "Kemenag Indonesia (20° / 18°)",
            "Mesir (19,5° / 17,5°)",
            "Karachi (18° / 18°)",
            "ISNA (15° / 15°)"};
    private static final double[][] ANGLES = {{18, 17}, {20, 18}, {19.5, 17.5}, {18, 18}, {15, 15}};

    private PrayTimes() {}

    /** Enam waktu (epoch milidetik) untuk satu tanggal kalender; -1 bila tidak terjadi. */
    public static long[] compute(int year, int month1, int day, double lat, double lng,
                                 int method, boolean hanafi) {
        Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(year, month1 - 1, day, 0, 0, 0);
        long utc0 = c.getTimeInMillis();
        double jd0 = utc0 / 86400000.0 + 2440587.5;
        double[] a = ANGLES[method];
        double[] guess = {5, 6, 12, 15, 18, 19};
        double[] h = new double[6];
        for (int i = 0; i < 6; i++) {
            double t = guess[i];
            // Diulang agar deklinasi matahari dihitung tepat pada waktu salatnya.
            for (int k = 0; k < 4 && !Double.isNaN(t); k++) {
                double[] s = sun(jd0 + (t - lng / 15) / 24);
                double noon = 12 - s[1];
                switch (i) {
                    case SUBUH: t = noon - hourAngle(-a[0], lat, s[0]); break;
                    case TERBIT: t = noon - hourAngle(-0.833, lat, s[0]); break;
                    case ZUHUR: t = noon; break;
                    case ASAR: {
                        double shadow = (hanafi ? 2 : 1) + Math.tan(Math.toRadians(Math.abs(lat - s[0])));
                        t = noon + hourAngle(Math.toDegrees(Math.atan(1 / shadow)), lat, s[0]);
                        break;
                    }
                    case MAGRIB: t = noon + hourAngle(-0.833, lat, s[0]); break;
                    default: t = noon + hourAngle(-a[1], lat, s[0]);
                }
            }
            h[i] = t;
        }
        long[] out = new long[6];
        for (int i = 0; i < 6; i++) {
            if (Double.isNaN(h[i])) { out[i] = -1; continue; }
            double minutes = (h[i] - lng / 15) * 60;
            // Terbit dibulatkan ke bawah, waktu salat ke atas, supaya selalu aman.
            long m = (long) (i == TERBIT ? Math.floor(minutes) : Math.ceil(minutes));
            if (i == ZUHUR) m += 1; // matahari harus sudah tergelincir
            out[i] = utc0 + m * 60000L;
        }
        return out;
    }

    private static double hourAngle(double altitude, double lat, double decl) {
        double p = Math.toRadians(lat), d = Math.toRadians(decl);
        double x = (Math.sin(Math.toRadians(altitude)) - Math.sin(p) * Math.sin(d))
                / (Math.cos(p) * Math.cos(d));
        return Math.toDegrees(Math.acos(x)) / 15; // NaN bila matahari tak mencapai sudut itu
    }

    /** Deklinasi (derajat) dan persamaan waktu (jam). */
    private static double[] sun(double jd) {
        double d = jd - 2451545.0;
        double g = Math.toRadians(357.529 + 0.98560028 * d);
        double q = 280.459 + 0.98564736 * d;
        double l = Math.toRadians(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g));
        double e = Math.toRadians(23.439 - 0.00000036 * d);
        double ra = Math.toDegrees(Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l))) / 15;
        double eqt = q / 15 - ra;
        eqt -= 24 * Math.round(eqt / 24);
        return new double[]{Math.toDegrees(Math.asin(Math.sin(e) * Math.sin(l))), eqt};
    }
}

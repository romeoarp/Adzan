package com.romeoarp.adzan;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_NOTIF = 1, REQ_LOCATION = 2, REQ_SOUND = 3, REQ_SOUND_SUBUH = 4;
    private static final int MAX_OFFSET = 30;
    private static final Locale ID = new Locale("id", "ID");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long[] n = prefs.next(System.currentTimeMillis(), false);
            if (n == null || n[1] != shownNext) render(); else countdown.setText(remaining(n[1]));
            handler.postDelayed(this, 10000);
        }
    };
    private Prefs prefs;
    private LinearLayout page;
    private TextView countdown;
    private long shownNext;
    private int insetTop, insetBottom;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        page = column();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getColor(R.color.background));
        scroll.addView(page);
        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                insetTop = in.getSystemWindowInsetTop();
                insetBottom = in.getSystemWindowInsetBottom();
                render();
                return in;
            }
        });
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(
                "android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIF);
        }
        if (prefs.followPhone()) locate(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Scheduler.schedule(this, 0);
        render();
        handler.postDelayed(tick, 10000);
    }

    @Override protected void onPause() { handler.removeCallbacks(tick); super.onPause(); }

    /** Dipanggil setelah pengaturan yang memengaruhi jadwal berubah. */
    private void changed() {
        Scheduler.schedule(this, 0);
        render();
    }

    // ---------- Tampilan ----------

    private void render() {
        page.removeAllViews();
        long[] next = prefs.next(System.currentTimeMillis(), false);
        shownNext = next == null ? 0 : next[1];

        LinearLayout head = column();
        head.setBackgroundColor(getColor(R.color.header));
        head.setPadding(dp(24), dp(28) + insetTop, dp(24), dp(28));
        head.addView(text(prefs.city() + " · "
                + new SimpleDateFormat("EEEE, d MMMM yyyy", ID).format(new Date()),
                14, R.color.on_header_soft));
        TextView big = text(next == null ? "–"
                : PrayTimes.NAMES[(int) next[0]] + " " + Prefs.clock(next[1]), 40, R.color.on_header);
        big.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        big.setPadding(0, dp(14), 0, 0);
        head.addView(big);
        countdown = text(next == null ? "" : remaining(next[1]), 16, R.color.on_header);
        head.addView(countdown);
        page.addView(head);

        if (!Notifier.manager(this).areNotificationsEnabled()) {
            page.addView(row("Notifikasi masih dimatikan",
                    "Ketuk untuk mengizinkan. Tanpa ini pengingat tidak terlihat.", null, true,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", getPackageName(), null)));
                        }
                    }));
        }

        long[] today = prefs.times(0);
        for (int i = 0; i < today.length; i++) {
            final int prayer = i;
            boolean sunrise = i == PrayTimes.TERBIT;
            int off = prefs.offset(i);
            String sub = sunrise ? "Batas akhir Subuh" : Prefs.MODE_NAMES[prefs.mode(i)]
                    + (off == 0 ? "" : " · koreksi " + signed(off));
            page.addView(row(PrayTimes.NAMES[i], sub, Prefs.clock(today[i]),
                    next != null && next[0] == i && next[1] == today[i],
                    sunrise ? null : new View.OnClickListener() {
                        @Override public void onClick(View v) { editPrayer(prayer); }
                    }));
        }

        TextView title = text("Pengaturan", 14, R.color.accent);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(24), dp(28), dp(24), dp(8));
        page.addView(title);

        page.addView(row("Suara adzan", prefs.soundFile(false).exists()
                ? "File pilihanmu" : "Nada alarm HP. Ketuk untuk memilih file adzan", null, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { chooseSound(false); }
                }));
        page.addView(row("Suara adzan Subuh", prefs.soundFile(true).exists()
                ? "File pilihanmu" : "Sama dengan suara adzan", null, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { chooseSound(true); }
                }));
        page.addView(row("Lokasi", prefs.city()
                + (prefs.followPhone() ? " (mengikuti HP)" : ""), null, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { chooseLocation(); }
                }));
        page.addView(row("Metode perhitungan", PrayTimes.METHOD_NAMES[prefs.method()], null, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { chooseMethod(); }
                }));
        page.addView(row("Waktu Asar", prefs.hanafi() ? "Hanafi" : "Syafi'i, Maliki, Hanbali",
                null, false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        prefs.sp.edit().putBoolean("hanafi", !prefs.hanafi()).apply();
                        changed();
                    }
                }));
        page.addView(row("Izinkan berjalan di latar belakang",
                "Pilih \"Tidak dioptimalkan\" untuk Jadwal Adzan", null, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        open(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    }
                }));
        page.addView(row("Tes pengingat", "Berbunyi 10 detik setelah dipilih", null, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { chooseTest(); }
                }));
        View space = new View(this);
        page.addView(space, new LinearLayout.LayoutParams(1, dp(24) + insetBottom));
    }

    private View row(String title, String sub, String right, boolean highlight,
                     View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(68));
        r.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout left = column();
        left.addView(text(title, 17, R.color.text));
        left.addView(text(sub, 14, R.color.text_soft));
        r.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        if (right != null) {
            TextView t = text(right, 22, R.color.text);
            t.setFontFeatureSettings("tnum");
            t.setPadding(dp(12), 0, 0, 0);
            r.addView(t);
        }
        if (highlight) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(getColor(R.color.highlight));
            bg.setCornerRadius(dp(14));
            r.setBackground(bg);
        }
        if (click != null) {
            TypedValue v = new TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, v, true);
            r.setForeground(getDrawable(v.resourceId));
            r.setOnClickListener(click);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(8), dp(4), dp(8), 0);
        r.setLayoutParams(lp);
        return r;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(getColor(color));
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private static String signed(int m) { return (m > 0 ? "+" : "") + m + " menit"; }

    private static String remaining(long at) {
        long m = Math.max(0, (at - System.currentTimeMillis() + 59999) / 60000);
        return (m >= 60 ? m / 60 + " jam " : "") + m % 60 + " menit lagi";
    }

    // ---------- Dialog ----------

    private AlertDialog.Builder dialog(String title) {
        return new AlertDialog.Builder(this).setTitle(title).setNegativeButton("Batal", null);
    }

    private void editPrayer(final int prayer) {
        dialog(PrayTimes.NAMES[prayer])
                .setSingleChoiceItems(Prefs.MODE_NAMES, prefs.mode(prayer),
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                prefs.sp.edit().putInt("mode" + prayer, which).apply();
                                d.dismiss();
                                changed();
                            }
                        })
                .setNeutralButton("Koreksi menit", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { editOffset(prayer); }
                }).show();
    }

    private void editOffset(final int prayer) {
        final NumberPicker np = new NumberPicker(this);
        String[] labels = new String[2 * MAX_OFFSET + 1];
        for (int i = 0; i < labels.length; i++) labels[i] = signed(i - MAX_OFFSET);
        np.setMinValue(0);
        np.setMaxValue(labels.length - 1);
        np.setDisplayedValues(labels);
        np.setWrapSelectorWheel(false);
        np.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
        np.setValue(prefs.offset(prayer) + MAX_OFFSET);
        dialog("Koreksi " + PrayTimes.NAMES[prayer]).setView(np)
                .setPositiveButton("Simpan", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        prefs.sp.edit().putInt("offset" + prayer, np.getValue() - MAX_OFFSET).apply();
                        changed();
                    }
                }).show();
    }

    private void chooseMethod() {
        dialog("Metode (sudut Subuh / Isya)").setSingleChoiceItems(PrayTimes.METHOD_NAMES,
                prefs.method(), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        prefs.sp.edit().putInt("method", which).apply();
                        d.dismiss();
                        changed();
                    }
                }).show();
    }

    private void chooseTest() {
        final String[] modes = {Prefs.MODE_NAMES[0], Prefs.MODE_NAMES[1], Prefs.MODE_NAMES[2]};
        dialog("Tes pengingat").setItems(modes, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                Scheduler.test(MainActivity.this, which, System.currentTimeMillis() + 10000);
                toast("Kunci layar HP dan tunggu 10 detik");
            }
        }).show();
    }

    private void chooseSound(final boolean subuh) {
        final File file = prefs.soundFile(subuh);
        if (!file.exists()) { pickSound(subuh); return; }
        String[] items = {"Pilih file lain", "Hapus pilihan"};
        dialog("Suara adzan").setItems(items, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) {
                if (which == 0) pickSound(subuh);
                else if (file.delete()) render();
            }
        }).show();
    }

    private void pickSound(boolean subuh) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
        try {
            startActivityForResult(i, subuh ? REQ_SOUND_SUBUH : REQ_SOUND);
        } catch (ActivityNotFoundException e) {
            toast("Aplikasi pemilih file tidak ditemukan");
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (req != REQ_SOUND && req != REQ_SOUND_SUBUH) return;
        final Uri uri = data.getData();
        final File target = prefs.soundFile(req == REQ_SOUND_SUBUH);
        // Disalin ke aplikasi supaya tetap ada walau file aslinya dihapus.
        new Thread(new Runnable() {
            @Override public void run() {
                final File temp = new File(target.getPath() + ".tmp");
                boolean ok = false;
                try (InputStream in = getContentResolver().openInputStream(uri);
                     OutputStream out = new FileOutputStream(temp)) {
                    byte[] buf = new byte[65536];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                    ok = true;
                } catch (Exception e) {
                    // dilaporkan di bawah
                }
                final boolean saved = ok && temp.renameTo(target);
                if (!saved) temp.delete();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        toast(saved ? "Suara adzan disimpan" : "File tidak bisa dibaca");
                        render();
                    }
                });
            }
        }).start();
    }

    // ---------- Lokasi ----------

    private void chooseLocation() {
        String[] items = {"Kaohsiung", "Ikuti lokasi HP"};
        dialog("Lokasi").setSingleChoiceItems(items, prefs.followPhone() ? 1 : 0,
                new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        d.dismiss();
                        if (which == 1) { locate(true); return; }
                        prefs.setLocation(Prefs.DEFAULT_CITY, Prefs.DEFAULT_LAT,
                                Prefs.DEFAULT_LNG, false);
                        changed();
                    }
                }).show();
    }

    private void locate(final boolean ask) {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            if (ask) requestPermissions(
                    new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        String provider = LocationManager.NETWORK_PROVIDER;
        try {
            Location last = lm.getLastKnownLocation(provider);
            if (last != null) useLocation(last);
            if (!lm.isProviderEnabled(provider)) {
                if (ask) toast("Nyalakan lokasi di HP, lalu coba lagi");
                return;
            }
            if (ask && last == null) toast("Mencari lokasi…");
            lm.requestSingleUpdate(provider, new LocationListener() {
                @Override public void onLocationChanged(Location l) { useLocation(l); }
                @Override public void onStatusChanged(String p, int s, Bundle b) {}
                @Override public void onProviderEnabled(String p) {}
                @Override public void onProviderDisabled(String p) {}
            }, Looper.getMainLooper());
        } catch (SecurityException | IllegalArgumentException e) {
            if (ask) toast("Lokasi HP tidak tersedia");
        }
    }

    private void useLocation(final Location l) {
        final double lat = l.getLatitude(), lng = l.getLongitude();
        new Thread(new Runnable() {
            @Override public void run() {
                String name = String.format(Locale.US, "%.2f, %.2f", lat, lng);
                try {
                    List<Address> a = new Geocoder(MainActivity.this, ID).getFromLocation(lat, lng, 1);
                    if (a != null && !a.isEmpty()) {
                        String city = a.get(0).getLocality();
                        if (city == null) city = a.get(0).getAdminArea();
                        if (city != null) name = city;
                    }
                } catch (Exception e) {
                    // tanpa internet: tampilkan koordinat saja
                }
                final String shown = name;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        prefs.setLocation(shown, lat, lng, true);
                        changed();
                    }
                });
            }
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        boolean ok = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (req == REQ_LOCATION && ok) locate(true);
        else if (req == REQ_LOCATION) toast("Izin lokasi ditolak, tetap memakai " + prefs.city());
        else render();
    }

    private void open(Intent i) {
        try { startActivity(i); } catch (ActivityNotFoundException e) { toast("Buka lewat Setelan HP"); }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}

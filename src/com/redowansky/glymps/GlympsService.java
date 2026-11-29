package com.redowansky.glymps;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class GlympsService extends Service {
    public static final String ACTION_CHANGE_NOW = "com.redowansky.glymps.CHANGE_NOW";
    private static final String TAG = "Glymps";
    private static final int NOTIF_ID = 1;
    private static final String CHANNEL_ID = "glymps";

    private BroadcastReceiver screenReceiver;
    private volatile long lastChangeMs = 0;
    private volatile boolean changing = false;
    private android.os.Handler timerHandler;
    private Runnable timerRunnable;

    private long getIntervalMs() {
        SharedPreferences p = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        return p.getLong(MainActivity.KEY_INTERVAL, 30000);
    }

    private void scheduleTimer() {
        if (timerHandler == null) timerHandler = new android.os.Handler();
        if (timerRunnable == null) {
            timerRunnable = new Runnable() {
                @Override public void run() {
                    // Timer tick: change even if the screen never turned off.
                    // Quiet skip if a screen change just happened within the interval.
                    changeWallpaper(false, true);
                    scheduleTimer();
                }
            };
        }
        timerHandler.removeCallbacks(timerRunnable);
        long interval = getIntervalMs();
        timerHandler.postDelayed(timerRunnable, interval);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startForeground(NOTIF_ID, buildNotification("Glymps is watching for screen on/off"));
        screenReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    Log.i(TAG, "screen on");
                    setStatus("Status: screen on heard at " + now() + " — changing…");
                    changeWallpaper(false);
                } else if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    // Original Glymps default: change on screen OFF (recommended).
                    // Downloading while the screen just went off is far more
                    // reliable than on wake, when Wi-Fi / the service may not
                    // be ready yet — so the next wake already shows a new photo.
                    Log.i(TAG, "screen off");
                    setStatus("Status: screen off heard at " + now() + " — changing…");
                    changeWallpaper(false);
                } else if (Intent.ACTION_USER_PRESENT.equals(action)) {
                    Log.i(TAG, "user present (unlocked)");
                    changeWallpaper(false);
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, f);
        scheduleTimer();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_CHANGE_NOW.equals(intent.getAction())) {
            changeWallpaper(true);
        }
        return START_STICKY;
    }

    /** Request a photo at this phone's exact screen size — Moto 1080x2400,
     *  Redmi 1080x2340 — so Picsum returns the right aspect, no crop/stretch. */
    private String getPicsumUrl() {
        int w = 1080, h = 2400;
        try {
            android.util.DisplayMetrics m = new android.util.DisplayMetrics();
            android.view.WindowManager wm = (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
            if (wm != null) {
                wm.getDefaultDisplay().getMetrics(m);
                if (m.widthPixels > 0 && m.heightPixels > 0) {
                    w = m.widthPixels;
                    h = m.heightPixels;
                }
            }
        } catch (Exception ignored) {}
        return "https://picsum.photos/" + w + "/" + h;
    }

    private Notification buildNotification(String text) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Glymps",
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(this, CHANNEL_ID);
        } else {
            b = new Notification.Builder(this);
        }
        return b.setContentTitle("Glymps")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_gallery)
                .build();
    }

    private boolean isWifiConnected() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo ni = cm.getActiveNetworkInfo();
        return ni != null && ni.isConnected() && ni.getType() == ConnectivityManager.TYPE_WIFI;
    }

    private void setStatus(String s) {
        SharedPreferences p = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        p.edit().putString(MainActivity.KEY_STATUS, s).apply();
    }

    private String intervalLabel(long ms) {
        if (ms <= 30000) return "30s";
        if (ms < 60000) return (ms / 1000) + "s";
        return (ms / 60000) + " min";
    }

    private String now() {
        return new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
    }

    public void changeWallpaper(final boolean forced) {
        changeWallpaper(forced, false);
    }

    public void changeWallpaper(final boolean forced, final boolean quietSkip) {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(MainActivity.KEY_ENABLED, true)) {
            Log.i(TAG, "disabled, skipping");
            return;
        }
        if (prefs.getBoolean(MainActivity.KEY_WIFI_ONLY, true) && !isWifiConnected()) {
            setStatus("Status: skipped at " + now() + " — Wi-Fi only is on and Wi-Fi is not connected");
            Log.i(TAG, "wifi-only, not on wifi, skipping");
            return;
        }
        long nowMs = System.currentTimeMillis();
        long interval = getIntervalMs();
        if (!forced && nowMs - lastChangeMs < interval) {
            Log.i(TAG, "too soon since last change, skipping");
            if (!quietSkip) {
                setStatus("Status: heard screen event at " + now() + " — skipped, changed less than " + intervalLabel(interval) + " ago (already fresh for this wake)");
            }
            return;
        }
        if (changing) return;
        changing = true;
        lastChangeMs = nowMs;

        new Thread(new Runnable() {
            @Override public void run() {
                PowerManager.WakeLock wl = null;
                try {
                    PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                    if (pm != null) {
                        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Glymps:download");
                        wl.acquire(60000);
                    }
                    final String picsumUrl = getPicsumUrl();
                    Log.i(TAG, "downloading " + picsumUrl);
                    URL url = new URL(picsumUrl);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(30000);
                    conn.setReadTimeout(30000);
                    conn.setRequestProperty("User-Agent", "Glymps/1.0");
                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 400) {
                        throw new java.io.IOException("HTTP " + code);
                    }
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    InputStream in = conn.getInputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                    in.close();
                    conn.disconnect();
                    byte[] data = out.toByteArray();
                    Log.i(TAG, "downloaded " + data.length + " bytes, final url " + conn.getURL());
                    Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                    if (bmp == null) throw new java.io.IOException("could not decode image");
                    WallpaperManager wm = WallpaperManager.getInstance(GlympsService.this);
                    // Both lock screen and home screen, as requested
                    int flags = WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK;
                    wm.setBitmap(bmp, null, true, flags);
                    String msg = "Status: changed at " + now() + " — lock + home, " + picsumUrl.replace("https://picsum.photos/", "") + ", " + (data.length / 1024) + " KB from Picsum";
                    setStatus(msg);
                    Log.i(TAG, msg);
                } catch (Exception e) {
                    String msg = "Status: failed at " + now() + " — " + e.getMessage();
                    setStatus(msg);
                    Log.e(TAG, "change failed", e);
                } finally {
                    changing = false;
                    if (wl != null && wl.isHeld()) {
                        try { wl.release(); } catch (Exception ignored) {}
                    }
                }
            }
        }).start();
    }

    @Override
    public void onDestroy() {
        if (timerHandler != null && timerRunnable != null) {
            timerHandler.removeCallbacks(timerRunnable);
        }
        if (screenReceiver != null) {
            try { unregisterReceiver(screenReceiver); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}

package com.redowansky.glymps;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.TextView;

public class MainActivity extends Activity {
    public static final String PREFS = "glymps";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_WIFI_ONLY = "wifi_only";
    public static final String KEY_STATUS = "status";

    private TextView tvStatus;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        Switch swEnabled = findViewById(R.id.swEnabled);
        CheckBox cbWifiOnly = findViewById(R.id.cbWifiOnly);
        Button btnNow = findViewById(R.id.btnNow);
        tvStatus = findViewById(R.id.tvStatus);

        swEnabled.setChecked(prefs.getBoolean(KEY_ENABLED, true));
        cbWifiOnly.setChecked(prefs.getBoolean(KEY_WIFI_ONLY, true));

        swEnabled.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.edit().putBoolean(KEY_ENABLED, checked).apply();
                restartService();
                refreshStatus();
            }
        });
        cbWifiOnly.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.edit().putBoolean(KEY_WIFI_ONLY, checked).apply();
            }
        });
        btnNow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, GlympsService.class);
                i.setAction(GlympsService.ACTION_CHANGE_NOW);
                startService(i);
                tvStatus.setText("Status: changing now…");
            }
        });
        Button btnRoot = findViewById(R.id.btnRoot);
        btnRoot.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tvStatus.setText("Status: asking for root… (allow it in KernelSU if it pops up)");
                if (!RootHelper.hasSu()) {
                    tvStatus.setText("Status: no su binary found — is KernelSU root enabled for this app?");
                    return;
                }
                RootHelper.whitelist(new RootHelper.Callback() {
                    @Override public void onResult(final boolean ok, final String message) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (ok) {
                                    tvStatus.setText("Status: root whitelist done at " + new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date()) + " — Glymps is now exempt from Doze/background kills. " + message.trim());
                                } else {
                                    tvStatus.setText("Status: root command failed — did you allow root for Glymps in KernelSU? " + message.trim());
                                }
                                restartService();
                            }
                        });
                    }
                });
            }
        });
        Button btnBattery = findViewById(R.id.btnBattery);
        btnBattery.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent i = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    i.setData(android.net.Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception e) {
                    Intent i = new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                    startActivity(i);
                }
            }
        });

        restartService();
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void restartService() {
        startService(new Intent(this, GlympsService.class));
    }

    private void refreshStatus() {
        String s = prefs.getString(KEY_STATUS, "Status: not run yet");
        tvStatus.setText(s);
    }
}

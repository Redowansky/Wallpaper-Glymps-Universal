package com.redowansky.glymps;

import android.util.Log;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;

public class RootHelper {
    private static final String TAG = "GlympsRoot";

    public interface Callback {
        void onResult(boolean ok, String message);
    }

    public static boolean hasSu() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"which", "su"});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = r.readLine();
            p.waitFor();
            return line != null && !line.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    /** Use root only to whitelist Glymps from Doze / background kills. No system files touched. */
    public static void whitelist(final Callback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                StringBuilder out = new StringBuilder();
                boolean ok = false;
                try {
                    Process p = Runtime.getRuntime().exec("su");
                    DataOutputStream os = new DataOutputStream(p.getOutputStream());
                    String[] cmds = {
                        "dumpsys deviceidle whitelist +com.redowansky.glymps",
                        "cmd appops set com.redowansky.glymps RUN_IN_BACKGROUND allow",
                        "dumpsys deviceidle whitelist",
                    };
                    for (String c : cmds) {
                        os.writeBytes(c + "\n");
                    }
                    os.writeBytes("exit\n");
                    os.flush();
                    BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
                    String line;
                    while ((line = r.readLine()) != null) {
                        if (line.contains("com.redowansky.glymps")) out.append(line.trim()).append("\n");
                    }
                    int code = p.waitFor();
                    ok = code == 0;
                    Log.i(TAG, "whitelist exit=" + code + " out=" + out);
                } catch (Exception e) {
                    Log.e(TAG, "root whitelist failed", e);
                    out.append(e.getMessage());
                }
                final boolean fok = ok;
                final String msg = out.toString();
                cb.onResult(fok, msg);
            }
        }).start();
    }
}

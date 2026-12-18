package com.maisha.wifiscanner.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * If the app crashes, the cause is written to a file and shown on the
 * next launch, so a screenshot of it can pinpoint the real problem.
 */
public class CrashLog {
    private static final String FILE = "crash-log.txt";
    private static boolean installed = false;

    public static void install(Context ctx) {
        if (installed) return;
        installed = true;
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try { write(ctx.getApplicationContext(), e); } catch (Exception ignored) {}
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    private static void write(Context ctx, Throwable e) {
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println("Time: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
            String version = "?";
            try {
                android.content.pm.PackageInfo pi = ctx.getPackageManager()
                        .getPackageInfo(ctx.getPackageName(), 0);
                version = pi.versionName + " (" + pi.versionCode + ")";
            } catch (Exception ignored) {}
            pw.println("App: WiFi Scanner " + version);
            pw.println("Phone: " + Build.MANUFACTURER + " " + Build.MODEL + " — Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
            pw.println();
            e.printStackTrace(pw);
            pw.close();
            FileWriter fw = new FileWriter(new File(ctx.getFilesDir(), FILE), false);
            fw.write(sw.toString());
            fw.close();
        } catch (Exception ignored) {}
    }

    private static String read(Context ctx) {
        File f = new File(ctx.getFilesDir(), FILE);
        if (!f.exists()) return null;
        try {
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(new FileReader(f));
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public static void clear(Context ctx) {
        try { new File(ctx.getFilesDir(), FILE).delete(); } catch (Exception ignored) {}
    }

    public static void showIfExists(Activity act) {
        if (act.isFinishing() || act.isDestroyed()) return;
        String log = read(act);
        if (log == null || log.isEmpty()) return;
        int pad = (int) (20 * act.getResources().getDisplayMetrics().density);
        TextView info = new TextView(act);
        info.setText(R.string.crash_info);
        info.setPadding(pad, pad, pad, pad / 3);
        info.setTextSize(14);
        info.setTextColor(ContextCompat.getColor(act, R.color.heading));
        TextView tv = new TextView(act);
        tv.setText(log);
        tv.setTextSize(11);
        tv.setPadding(pad, pad / 3, pad, pad);
        tv.setTextColor(ContextCompat.getColor(act, R.color.secondary));
        tv.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(act);
        sv.addView(tv);
        LinearLayout layout = new LinearLayout(act);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.addView(info);
        layout.addView(sv);
        new AlertDialog.Builder(act)
                .setTitle(R.string.crash_title)
                .setView(layout)
                .setPositiveButton(R.string.crash_copy, (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("crash log", log));
                })
                .setNegativeButton(R.string.crash_later, null)
                .setNeutralButton(R.string.crash_delete, (d, w) -> clear(act))
                .show();
    }
}

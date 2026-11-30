package com.unitymobile.app;

import android.app.Activity;
import android.app.Application;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import android.util.Log;

import com.unitymobile.app.R;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Global uncaught-exception handler for the Unity Mobile process.
 *
 * <p>Installed by {@link UnityMobileApplication} via {@link #registerGlobal(Context)}.
 * When the process dies on an uncaught exception, the handler writes a bounded plain-text
 * report (device + build context, then the stack trace) into a {@code crash} directory
 * under the app's external cache dir (falling back to the internal cache dir), and then
 * launches {@link CrashActivity} so the user can read and copy the report.
 *
 * <p>The settings screen deletes the same {@code crash} directories when the user asks to
 * clear crash logs, so both locations are pruned here to keep them consistent.
 */
public final class CrashHandler {

    public static final String EXTRA_CRASH_FILE = "unitymobile.extra.CRASH_FILE";

    private static final String CRASH_DIR_NAME = "crash";
    private static final String TAG = "UnityMobile";
    private static final long MAX_REPORT_BYTES = 256 * 1024;
    private static final int MAX_REPORTS_KEPT = 10;

    private static final CrashHandler INSTANCE = new CrashHandler();

    private Context appContext;
    private Thread.UncaughtExceptionHandler previousHandler;
    private boolean installed;

    private CrashHandler() {
    }

    public static CrashHandler getInstance() {
        return INSTANCE;
    }

    /**
     * Installs the default uncaught-exception handler. Idempotent — safe to call more
     * than once (e.g. from both the Application and a test harness).
     */
    public synchronized void registerGlobal(Context context) {
        Context base = context != null ? context.getApplicationContext() : null;
        if (base != null) {
            appContext = base;
        }
        if (!installed) {
            previousHandler = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(this::handleUncaughtException);
            installed = true;
            Log.i(TAG, "CrashHandler installed (had previous handler: " + (previousHandler != null) + ")");
        }
    }

    /**
     * Registers an additional context part (kept for API symmetry — currently only caches the
     * application context so reports can be written even if the crashing thread had a detached
     * context).
     */
    public synchronized void registerPart(Context context) {
        if (appContext == null && context != null) {
            appContext = context.getApplicationContext();
        }
    }

    private void handleUncaughtException(Thread thread, Throwable throwable) {
        String reportPath = null;
        try {
            File report = writeReport(thread, throwable);
            if (report != null) {
                reportPath = report.getAbsolutePath();
            }
        } catch (Throwable reporterFailure) {
            Log.e(TAG, "Failed to write crash report", reporterFailure);
        }

        Throwable fatal = throwable != null ? throwable : new RuntimeException("Unknown crash");
        try {
            Context base = appContext;
            if (base != null) {
                Intent intent = new Intent(base, CrashActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                if (reportPath != null) {
                    intent.putExtra(EXTRA_CRASH_FILE, reportPath);
                }
                base.startActivity(intent);
            }
        } catch (Throwable launchFailure) {
            Log.e(TAG, "Unable to launch crash screen", launchFailure);
        }

        if (previousHandler != null) {
            try {
                previousHandler.uncaughtException(thread, fatal);
                return;
            } catch (Throwable ignored) {
                // Fall through to the guaranteed process exit below.
            }
        }
        android.os.Process.killProcess(android.os.Process.myPid());
        System.exit(10);
    }

    private File crashDir() {
        Context base = appContext;
        if (base != null) {
            File externalCache = base.getExternalCacheDir();
            File dir = externalCache != null ? new File(externalCache, CRASH_DIR_NAME) : null;
            if (dir != null && (dir.exists() || dir.mkdirs())) {
                return dir;
            }
            File internal = new File(base.getCacheDir(), CRASH_DIR_NAME);
            if (internal.exists() || internal.mkdirs()) {
                return internal;
            }
        }
        return null;
    }

    private File writeReport(Thread thread, Throwable throwable) {
        File dir = crashDir();
        if (dir == null) {
            return null;
        }

        String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        String version = readVersionName();
        File report = new File(dir, "crash_" + timestamp + "_" + sanitize(version) + ".txt");

        StringBuilder out = new StringBuilder(4096)
                .append("==== Unity Mobile — Crash Report ====\n")
                .append(buildDeviceHeader(thread));

        StringWriter trace = new StringWriter();
        PrintWriter printer = new PrintWriter(trace, true);
        if (throwable != null) {
            throwable.printStackTrace(printer);
        } else {
            printer.println("<null throwable>");
        }
        printer.flush();
        out.append('\n').append(trace);

        String bounded = boundToLimit(out.toString());
        try (FileOutputStream stream = new FileOutputStream(report)) {
            stream.write(bounded.getBytes(StandardCharsets.UTF_8));
        } catch (Exception writeFailure) {
            Log.e(TAG, "Unable to write crash report " + report, writeFailure);
            return null;
        }
        pruneOldReports(dir);
        Log.w(TAG, "Crash report written to " + report.getAbsolutePath());
        return report;
    }

    private String buildDeviceHeader(Thread thread) {
        StringBuilder header = new StringBuilder(512)
                .append("Time (UTC):      ").append(utcNow()).append('\n')
                .append("Package:         ").append(appContext != null ? appContext.getPackageName() : "unknown").append('\n')
                .append("Version:         ").append(readVersionName()).append('\n')
                .append("Device:          ").append(android.os.Build.MANUFACTURER).append(' ')
                .append(android.os.Build.MODEL).append('\n')
                .append("Android:         ").append(android.os.Build.VERSION.RELEASE)
                .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n")
                .append("Thread:          ").append(thread != null ? thread.getName() : "unknown").append('\n');
        return header.toString();
    }

    private String readVersionName() {
        if (appContext == null) {
            return "unknown";
        }
        try {
            return String.valueOf(appContext.getPackageManager()
                    .getPackageInfo(appContext.getPackageName(), 0).versionName);
        } catch (Exception e) {
            return "unknown";
        }
    }

    private static String sanitize(String value) {
        return value == null ? "unknown" : value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static String utcNow() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date());
    }

    private static String boundToLimit(String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= MAX_REPORT_BYTES) {
            return content;
        }
        // Keep the tail of the report — the most recent frames are what matters.
        String[] lines = content.split("\\r?\\n");
        StringBuilder out = new StringBuilder();
        int used = 0;
        for (int i = lines.length - 1; i >= 0; i--) {
            int lineBytes = lines[i].getBytes(StandardCharsets.UTF_8).length + 1;
            if (used + lineBytes > MAX_REPORT_BYTES - 256) {
                out.insert(0, "[truncated " + (i + 1) + " earlier lines]\n");
                break;
            }
            out.insert(0, lines[i]).insert(0, '\n');
            used += lineBytes;
        }
        return out.toString();
    }

    private void pruneOldReports(File dir) {
        File[] reports = dir.listFiles((d, name) -> name.startsWith("crash_") && name.endsWith(".txt"));
        if (reports == null || reports.length <= MAX_REPORTS_KEPT) {
            return;
        }
        Arrays.sort(reports, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (int i = MAX_REPORTS_KEPT; i < reports.length; i++) {
            if (!reports[i].delete()) {
                Log.w(TAG, "Failed to delete old crash report: " + reports[i]);
            }
        }
    }

    /** Locates the crash directory used by {@link CrashHandler}, or {@code null} if unavailable. */
    public static File crashDir(Context context) {
        if (context == null) {
            return null;
        }
        Context base = context.getApplicationContext();
        File externalCache = base.getExternalCacheDir();
        File externalCrash = externalCache != null ? new File(externalCache, CRASH_DIR_NAME) : null;
        if (externalCrash != null && externalCrash.exists()) {
            return externalCrash;
        }
        File internalCrash = new File(base.getCacheDir(), CRASH_DIR_NAME);
        return internalCrash.exists() ? internalCrash : externalCrash;
    }

    /** Returns the absolute path of the newest crash report, or {@code null} if none exists. */
    public static String latestCrashPath(Context context) {
        File dir = crashDir(context);
        if (dir == null) {
            return null;
        }
        File[] reports = dir.listFiles((d, name) -> name.startsWith("crash_") && name.endsWith(".txt"));
        if (reports == null || reports.length == 0) {
            return null;
        }
        File newest = reports[0];
        for (File report : reports) {
            if (report.lastModified() > newest.lastModified()) {
                newest = report;
            }
        }
        return newest.getAbsolutePath();
    }

    /**
     * Full-screen recovery surface shown after a crash. Displays the saved report in a
     * monospace view with Copy / Open / Close actions. Registered in the manifest as
     * {@code .CrashHandler$CrashActivity} and launched explicitly by the handler.
     */
    public static final class CrashActivity extends Activity {

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            setTitle(R.string.crash_title);

            Window window = getWindow();
            if (window != null) {
                window.setStatusBarColor(0xFF1B1B1B);
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            }

            setContentView(buildContentView());
        }

        private View buildContentView() {
            float density = getResources().getDisplayMetrics().density;
            int pad = (int) (20 * density);

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(pad, pad, pad, pad);
            root.setBackgroundColor(0xFF121212);

            TextView title = new TextView(this);
            title.setText(R.string.crash_title);
            title.setTextSize(22);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            title.setTextColor(0xFFFFFFFF);
            root.addView(title);

            TextView subtitle = new TextView(this);
            subtitle.setText(R.string.crash_subtitle);
            subtitle.setTextSize(13);
            subtitle.setTextColor(0xFFAAAAAA);
            subtitle.setPadding(0, (int) (4 * density), 0, (int) (12 * density));
            root.addView(subtitle);

            String reportPath = getIntent() != null ? getIntent().getStringExtra(EXTRA_CRASH_FILE) : null;
            if (reportPath == null) {
                reportPath = latestCrashPath(this);
            }
            String reportText = readReport(reportPath);

            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            TextView body = new TextView(this);
            body.setText(reportText.isEmpty() ? getString(R.string.crash_empty) : reportText);
            body.setTextSize(11);
            body.setTypeface(Typeface.MONOSPACE);
            body.setTextColor(0xFFDADADA);
            body.setBackgroundColor(0xFF1E1E1E);
            int bodyPad = (int) (12 * density);
            body.setPadding(bodyPad, bodyPad, bodyPad, bodyPad);
            scroll.addView(body);
            root.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            LinearLayout buttons = new LinearLayout(this);
            buttons.setOrientation(LinearLayout.HORIZONTAL);
            buttons.setGravity(Gravity.END);
            buttons.setPadding(0, (int) (12 * density), 0, 0);
            buttons.addView(newButton(R.string.crash_copy, v -> copyReport(reportText)));
            buttons.addView(newButton(R.string.crash_done, v -> finishAffinity()));
            root.addView(buttons);
            return root;
        }

        private Button newButton(int labelRes, View.OnClickListener listener) {
            Button button = new Button(this);
            button.setText(labelRes);
            button.setAllCaps(false);
            button.setTextSize(13);
            button.setTextColor(0xFF00B4FF);
            button.setBackgroundColor(0xFF1B1B1B);
            button.setOnClickListener(listener);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginStart((int) (8 * getResources().getDisplayMetrics().density));
            button.setLayoutParams(params);
            return button;
        }

        private void copyReport(String text) {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("Unity Mobile crash report", text));
            }
        }

        private static String readReport(String path) {
            if (path == null) {
                return "";
            }
            StringBuilder out = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(path), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    out.append(line).append('\n');
                }
            } catch (Exception e) {
                Log.w(TAG, "Unable to read crash report " + path + ": " + e);
                return "";
            }
            return out.toString();
        }
    }
}

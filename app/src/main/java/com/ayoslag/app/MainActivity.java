package com.ayoslag.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.storage.StorageManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private TextView status;
    private Switch autoCheck;
    private LinearLayout appList;
    private ShizukuShell shell;

    private final Shizuku.OnBinderReceivedListener shizukuStarted = this::refresh;
    private final Shizuku.OnBinderDeadListener shizukuStopped = this::refresh;
    private final Shizuku.OnRequestPermissionResultListener shizukuAnswer = (code, result) -> {
        toast(result == PackageManager.PERMISSION_GRANTED
                ? "Pinayagan na. Pindutin ulit ang button." : "Hindi pinayagan ang Shizuku.");
        refresh();
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        shell = new ShizukuShell(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = column();
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        text(root, "AyosLag", 28);
        status = text(root, "", 16);
        button(root, "I-check ulit", v -> refresh());
        addAutoCheck(root);

        text(root, "Boost (kailangan ang Shizuku)", 20);
        button(root, "⚡ BOOST NGAYON", v -> runScript("boost.sh", "Boost"));
        button(root, "Ibalik ang animation sa normal", v -> runScript("restore.sh", "Animation"));
        button(root, "I-optimize ang apps (matagal, i-charge muna)",
                v -> runScript("optimize.sh", "Optimize"));
        button(root, "Tingnan ang boost script",
                v -> showOutput("boost.sh", readAsset("boost.sh")));
        button(root, "Buksan o i-download ang Shizuku", v -> openShizuku());

        text(root, "Kahit walang Shizuku", 20);
        button(root, "Linisin ang storage", v -> openStorage());
        button(root, "Battery Saver (patayin kung naka-on)",
                v -> open(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        button(root, "Alisin ang animation (Accessibility)", v -> showAnimationHelp());
        button(root, "I-update ang Android System WebView",
                v -> openStore("com.google.android.webview"));

        text(root, "May app na nagka-crash o nagla-lag? Piliin dito", 20);
        EditText search = new EditText(this);
        search.setHint("Hanapin ang app");
        search.setSingleLine(true);
        root.addView(search);
        appList = column();
        root.addView(appList);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        setContentView(scroll);
        loadApps();

        Shizuku.addBinderReceivedListenerSticky(shizukuStarted);
        Shizuku.addBinderDeadListener(shizukuStopped);
        Shizuku.addRequestPermissionResultListener(shizukuAnswer);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    /** Shows real values from the phone and likely causes of lag. */
    private void refresh() {
        Health h = Health.read(this);
        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.US,
                "RAM na libre: %.1f / %.1f GB\nStorage na libre: %.1f / %.1f GB\n"
                        + "Init ng battery: %.1f °C\nHuling restart: %d oras na\n\n",
                gb(h.ramFree), gb(h.ramTotal), gb(h.diskFree), gb(h.diskTotal),
                h.temp, h.hours));

        List<String> problems = h.problems();
        for (String problem : problems) {
            out.append("⚠ ").append(problem).append('\n');
        }
        if (problems.isEmpty()) {
            out.append("✓ Walang nakitang problema sa storage, RAM at init.");
        }
        float animation = Settings.Global.getFloat(getContentResolver(),
                Settings.Global.TRANSITION_ANIMATION_SCALE, 1f);
        out.append(animation == 0 ? "\n✓ Naka-off na ang animation."
                : "\nAnimation: " + animation + "x");
        out.append('\n').append(shizukuStatus());
        status.setText(out.toString());
    }

    private void addAutoCheck(LinearLayout root) {
        autoCheck = new Switch(this);
        autoCheck.setText("Auto Check: magbabala kapag may problema");
        autoCheck.setTextColor(Color.WHITE);
        autoCheck.setPadding(0, dp(12), 0, dp(12));
        autoCheck.setChecked(AutoCheckJob.isEnabled(this));
        autoCheck.setOnCheckedChangeListener((view, on) -> {
            if (!on) {
                AutoCheckJob.disable(this);
                return;
            }
            AutoCheckJob.enable(this);
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        });
        root.addView(autoCheck);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 1 && results.length > 0 && results[0] != PackageManager.PERMISSION_GRANTED) {
            autoCheck.setChecked(false);
            Toast.makeText(this, "I-allow muna ang notifications para gumana ang Auto Check.",
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Normal apps cannot change this setting, so guide the user to the Accessibility switch. */
    private void showAnimationHelp() {
        new AlertDialog.Builder(this)
                .setTitle("Alisin ang animation")
                .setMessage("Sa Accessibility, hanapin at i-on ang \"Remove animations\".\n\n"
                        + "Sa ilang Samsung: Accessibility > Visibility enhancements.\n\n"
                        + "Kung wala ito, i-search ang \"animation\" sa Settings. "
                        + "I-off ulit kung gusto mong ibalik.")
                .setPositiveButton("Buksan ang Accessibility", (d, w) -> open(
                        new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNegativeButton("Isara", null)
                .show();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(main, 0);
        Collections.sort(found, new ResolveInfo.DisplayNameComparator(pm));

        Set<String> seen = new HashSet<>();
        for (ResolveInfo info : found) {
            String pkg = info.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || !seen.add(pkg)) {
                continue;
            }
            String label = info.loadLabel(pm).toString();
            button(appList, label, v -> showFix(pkg, label));
        }
    }

    private void filter(String query) {
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (int i = 0; i < appList.getChildCount(); i++) {
            Button b = (Button) appList.getChildAt(i);
            boolean match = b.getText().toString().toLowerCase(Locale.ROOT).contains(q);
            b.setVisibility(match ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(shizukuStarted);
        Shizuku.removeBinderDeadListener(shizukuStopped);
        Shizuku.removeRequestPermissionResultListener(shizukuAnswer);
        shell.close();
        super.onDestroy();
    }

    private String shizukuStatus() {
        if (!Shizuku.pingBinder()) {
            return "Shizuku: hindi umaandar";
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            return "Shizuku: umaandar, hindi pa pinapayagan";
        }
        return Shizuku.getUid() == 0 ? "Shizuku: ROOT level" : "Shizuku: ADB level (hindi root)";
    }

    private boolean shizukuReady() {
        if (!Shizuku.pingBinder() || Shizuku.isPreV11()) {
            toast("Buksan muna ang Shizuku at pindutin ang Start (pinakabagong version).");
            return false;
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(2);
            return false;
        }
        return true;
    }

    private void runScript(String asset, String title) {
        if (!shizukuReady()) {
            return;
        }
        long before = Health.read(this).diskFree;
        toast("Tumatakbo... maghintay.");
        shell.run(readAsset(asset), output -> {
            long freed = (Health.read(this).diskFree - before) / 1_000_000;
            refresh();
            showOutput(title, freed > 0
                    ? output + "\nNadagdag na libreng storage: " + freed + " MB" : output);
        });
    }

    private void showFix(String pkg, String label) {
        LinearLayout box = column();
        int pad = dp(16);
        box.setPadding(pad, 0, pad, 0);

        TextView help = new TextView(this);
        help.setText("Gawin nang sunod-sunod: Force stop, Clear cache, Update, restart ng phone.\n\n"
                + "Huling paraan ang Clear data o reinstall. BABALA: puwedeng mabura "
                + "ang login at save.");
        box.addView(help);
        button(box, "App Info (Force stop, Clear cache)", v -> open(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", pkg, null))));
        button(box, "Play Store (Update)", v -> openStore(pkg));
        button(box, "Force stop (Shizuku)", v -> {
            if (shizukuReady()) {
                shell.run("am force-stop " + pkg + " && echo OK", out ->
                        toast(out.contains("OK") ? "Na-force stop ang " + label : out));
            }
        });
        button(box, "Bakit nag-crash? (Shizuku)", v -> {
            if (shizukuReady()) {
                shell.run("logcat -d -b crash -t 2000", out ->
                        showOutput("Crash: " + label, lastCrash(out, pkg)));
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this)
                .setTitle(label)
                .setView(scroll)
                .setNegativeButton("Isara", null)
                .show();
    }

    private static String lastCrash(String log, String pkg) {
        String[] lines = log.split("\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            if (lines[i].contains("Process: " + pkg + ",")
                    || lines[i].contains("Process: " + pkg + ":")
                    || lines[i].contains(">>> " + pkg + " <<<")) {
                StringBuilder found = new StringBuilder();
                for (int j = Math.max(0, i - 1); j < Math.min(lines.length, i + 30); j++) {
                    found.append(lines[j]).append('\n');
                }
                return found.toString();
            }
        }
        return "Walang nakitang crash ng app na ito sa log. Buksan ang app hanggang "
                + "mag-crash, tapos pindutin ulit.";
    }

    private void showOutput(String title, String output) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        TextView view = new TextView(this);
        view.setText(output.trim());
        view.setTypeface(Typeface.MONOSPACE);
        view.setTextIsSelectable(true);
        int pad = dp(16);
        view.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(view);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton("Isara", null)
                .setNeutralButton("Kopyahin", (d, w) ->
                        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                                .setPrimaryClip(ClipData.newPlainText(title, output)))
                .show();
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            return out.toString("UTF-8");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void openShizuku() {
        Intent launch = getPackageManager()
                .getLaunchIntentForPackage("moe.shizuku.privileged.api");
        open(launch != null ? launch : new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://shizuku.rikka.app/download/")));
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void openStorage() {
        if (Build.VERSION.SDK_INT >= 25) {
            open(new Intent(StorageManager.ACTION_MANAGE_STORAGE));
        } else {
            open(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
        }
    }

    private void openStore(String pkg) {
        open(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=" + pkg)));
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Hindi ito mabuksan sa phone mo. Hanapin sa Settings.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private static double gb(long bytes) {
        return bytes / 1_000_000_000.0;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView text(LinearLayout parent, String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(Color.WHITE);
        view.setPadding(0, dp(12), 0, dp(8));
        parent.addView(view);
        return view;
    }

    private void button(LinearLayout parent, String label, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(action);
        parent.addView(b);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}

package com.ayoslag.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.os.storage.StorageManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private TextView status;
    private LinearLayout appList;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = column();
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        text(root, "AyosLag", 28);
        status = text(root, "", 16);
        button(root, "I-check ulit", v -> refresh());

        text(root, "Ayos sa lag", 20);
        button(root, "Linisin ang storage", v -> openStorage());
        button(root, "Battery Saver (patayin kung naka-on)",
                v -> open(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        button(root, "Bilis ng animation (Developer options)",
                v -> open(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));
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
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    /** Reads real values from the phone and lists likely causes of lag. */
    private void refresh() {
        ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mem);

        StatFs disk = new StatFs(Environment.getDataDirectory().getPath());
        long free = disk.getAvailableBytes();
        long total = disk.getTotalBytes();

        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        float temp = battery == null ? 0
                : battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;

        long hours = SystemClock.elapsedRealtime() / 3_600_000L;

        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.US,
                "RAM na libre: %.1f / %.1f GB\nStorage na libre: %.1f / %.1f GB\n"
                        + "Init ng battery: %.1f °C\nHuling restart: %d oras na\n\n",
                gb(mem.availMem), gb(mem.totalMem), gb(free), gb(total), temp, hours));

        int problems = 0;
        if (free * 100 / total < 10) {
            out.append("⚠ Halos puno ang storage. Mag-delete ng hindi kailangan.\n");
            problems++;
        }
        if (mem.lowMemory || mem.availMem * 100 / mem.totalMem < 15) {
            out.append("⚠ Kaunti ang libreng RAM. Isara ang hindi ginagamit na apps.\n");
            problems++;
        }
        if (temp >= 40) {
            out.append("⚠ Mainit ang phone. Tanggalin sa charger at ipahinga muna.\n");
            problems++;
        }
        if (hours >= 72) {
            out.append("⚠ Matagal nang walang restart. I-restart ang phone.\n");
            problems++;
        }
        if (problems == 0) {
            out.append("✓ Walang nakitang problema sa storage, RAM at init.");
        }
        status.setText(out.toString());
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

    private void showFix(String pkg, String label) {
        new AlertDialog.Builder(this)
                .setTitle(label)
                .setMessage("Gawin nang sunod-sunod at subukan ang app pagkatapos ng bawat isa:\n\n"
                        + "1. App Info > Force stop\n"
                        + "2. App Info > Storage > Clear cache\n"
                        + "3. Play Store > Update\n"
                        + "4. I-restart ang phone\n"
                        + "5. Huling paraan: Clear data, o i-uninstall at i-install ulit.\n\n"
                        + "BABALA: sa #5 puwedeng mabura ang login at save. I-backup muna.")
                .setPositiveButton("App Info", (d, w) -> open(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", pkg, null))))
                .setNeutralButton("Play Store", (d, w) -> openStore(pkg))
                .setNegativeButton("Isara", null)
                .show();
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

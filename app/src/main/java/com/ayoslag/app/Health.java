package com.ayoslag.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/** Real readings from the phone, shared by the screen and the background check. */
final class Health {
    final long ramFree;
    final long ramTotal;
    final long diskFree;
    final long diskTotal;
    final long hours;
    final float temp;
    private final boolean lowMemory;

    private Health(Context context) {
        ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
        ((ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);
        ramFree = mem.availMem;
        ramTotal = mem.totalMem;
        lowMemory = mem.lowMemory;

        StatFs disk = new StatFs(Environment.getDataDirectory().getPath());
        diskFree = disk.getAvailableBytes();
        diskTotal = disk.getTotalBytes();

        Intent battery = context.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        temp = battery == null ? 0
                : battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;

        hours = SystemClock.elapsedRealtime() / 3_600_000L;
    }

    static Health read(Context context) {
        return new Health(context);
    }

    List<String> problems() {
        List<String> found = new ArrayList<>();
        if (diskFree * 100 / diskTotal < 10) {
            found.add("Halos puno ang storage. Mag-delete ng hindi kailangan.");
        }
        if (lowMemory || ramFree * 100 / ramTotal < 15) {
            found.add("Kaunti ang libreng RAM. Isara ang hindi ginagamit na apps.");
        }
        if (temp >= 40) {
            found.add("Mainit ang phone. Tanggalin sa charger at ipahinga muna.");
        }
        if (hours >= 72) {
            found.add("Matagal nang walang restart. I-restart ang phone.");
        }
        return found;
    }
}

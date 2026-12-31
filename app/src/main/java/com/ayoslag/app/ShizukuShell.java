package com.ayoslag.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

/** Sends one script at a time to ShellService. All methods are called on the main thread. */
final class ShizukuShell implements ServiceConnection {

    interface Callback {
        void onOutput(String output);
    }

    private final Activity activity;
    private final Shizuku.UserServiceArgs args;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable timeout = () -> finish("Hindi makakonekta sa Shizuku. Subukan ulit.");

    private IShellService service;
    private String script;
    private Callback callback;
    private boolean busy;

    ShizukuShell(Activity activity) {
        this.activity = activity;
        args = new Shizuku.UserServiceArgs(
                new ComponentName(activity.getPackageName(), ShellService.class.getName()))
                .daemon(false)
                .processNameSuffix("shell")
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE);
    }

    void run(String newScript, Callback newCallback) {
        if (busy) {
            Toast.makeText(activity, "May tumatakbo pa. Maghintay.", Toast.LENGTH_SHORT).show();
            return;
        }
        busy = true;
        script = newScript;
        callback = newCallback;
        if (service != null && service.asBinder().pingBinder()) {
            execute();
            return;
        }
        main.postDelayed(timeout, 15_000);
        try {
            Shizuku.bindUserService(args, this);
        } catch (RuntimeException e) {
            main.removeCallbacks(timeout);
            finish("Error: " + e.getMessage());
        }
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder binder) {
        main.removeCallbacks(timeout);
        if (binder == null || !binder.pingBinder()) {
            finish("Hindi makakonekta sa Shizuku. Subukan ulit.");
            return;
        }
        service = IShellService.Stub.asInterface(binder);
        execute();
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        service = null;
    }

    private void execute() {
        if (script == null) {
            return;
        }
        String current = script;
        script = null;
        IShellService target = service;
        worker.execute(() -> {
            String output;
            try {
                output = target.run(current);
            } catch (Exception e) {
                output = "Error: " + e.getMessage();
            }
            String result = output;
            main.post(() -> finish(result));
        });
    }

    private void finish(String output) {
        busy = false;
        script = null;
        Callback done = callback;
        callback = null;
        if (done != null) {
            done.onOutput(output);
        }
    }

    void close() {
        main.removeCallbacks(timeout);
        callback = null;
        worker.shutdown();
        try {
            if (Shizuku.pingBinder()) {
                Shizuku.unbindUserService(args, this, true);
            }
        } catch (RuntimeException ignored) {
            // Patay na ang Shizuku; wala nang dapat isara.
        }
    }
}

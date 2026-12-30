package com.ayoslag.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.TextUtils;

import java.util.List;

/** Runs about once an hour and notifies only when there is a real problem. */
public class AutoCheckJob extends JobService {

    private static final int JOB_ID = 1;
    private static final String CHANNEL = "auto_check";

    static void enable(Context context) {
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(context, AutoCheckJob.class))
                .setPeriodic(60 * 60 * 1000L)
                .setPersisted(true)
                .build();
        context.getSystemService(JobScheduler.class).schedule(job);
    }

    static void disable(Context context) {
        context.getSystemService(JobScheduler.class).cancel(JOB_ID);
    }

    static boolean isEnabled(Context context) {
        for (JobInfo job : context.getSystemService(JobScheduler.class).getAllPendingJobs()) {
            if (job.getId() == JOB_ID) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        List<String> problems = Health.read(this).problems();
        if (!problems.isEmpty()) {
            warn(TextUtils.join("\n", problems));
        }
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }

    private void warn(String message) {
        // Huwag ulitin ang parehong babala sa loob ng isang araw.
        SharedPreferences prefs = getSharedPreferences("auto_check", MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (message.equals(prefs.getString("message", ""))
                && now - prefs.getLong("time", 0) < 24 * 60 * 60 * 1000L) {
            return;
        }
        prefs.edit().putString("message", message).putLong("time", now).apply();

        NotificationManager manager = getSystemService(NotificationManager.class);
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(
                    CHANNEL, "Auto Check", NotificationManager.IMPORTANCE_DEFAULT));
            builder = new Notification.Builder(this, CHANNEL);
        } else {
            builder = new Notification.Builder(this);
        }

        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        manager.notify(1, builder
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("AyosLag: may dapat ayusin")
                .setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}

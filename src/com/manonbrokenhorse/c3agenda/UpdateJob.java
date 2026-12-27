package com.manonbrokenhorse.c3agenda;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

/** Checks for a newer schedule every two hours, also with the app closed. Stops after the Congress. */
public class UpdateJob extends JobService {
    static final int ID = 1;
    static final long END = Store.millis("2026-12-30T18:00:00+01:00");

    static void ensure(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (System.currentTimeMillis() > END) {
            try {
                js.cancel(ID);
            } catch (RuntimeException ignored) {
            }
            return;
        }
        // The background check is an extra: a refusal here must never stop the app.
        try {
            if (js.getPendingJob(ID) != null) return;
            js.schedule(new JobInfo.Builder(ID, new ComponentName(c, UpdateJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(2 * 3600000L)
                .setPersisted(true)
                .build());
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public boolean onStartJob(JobParameters p) {
        final Context c = getApplicationContext();
        if (System.currentTimeMillis() > END) {
            c.getSystemService(JobScheduler.class).cancel(ID);
            return false;
        }
        new Thread(() -> {
            Updater.Result r = null;
            try {
                r = Updater.run(c);
            } catch (Exception ignored) {
            }
            final Updater.Result res = r;
            // Stars and alarms are only touched on the main thread.
            new Handler(Looper.getMainLooper()).post(() -> {
                if (res != null) {
                    Store.get(c).sp.edit().putLong("checked", System.currentTimeMillis()).apply();
                    if (!res.older) {
                        Alarms.sync(c);
                        if (!res.moved.isEmpty())
                            Alarms.post(c, 2, "Starred sessions moved", TextUtils.join("; ", res.moved), 0);
                    }
                }
                jobFinished(p, res == null);
            });
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return true;
    }
}

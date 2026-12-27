package com.zyro.phototools;

import android.app.job.JobParameters;
import android.app.job.JobService;

import java.io.File;

/**
 * Periodic background update check (JobScheduler, every 15 minutes, the
 * JobScheduler minimum, network required, survives reboot). Downloads a
 * new update once and
 * posts a notification; an already-downloaded update is never fetched
 * again (see Updater / UpdateLogic.decide).
 */
public class UpdateJobService extends JobService {
    public static final int JOB_ID = 7001;

    @Override public boolean onStartJob(JobParameters params) {
        if (!Updater.autoCheck(this)) return false;
        final java.util.concurrent.atomic.AtomicBoolean finished =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        boolean started = Updater.checkAndPrepare(this, false,
                new Updater.Callback() {
            @Override public void onStatus(String status) { }
            @Override public void onProgress(int percent) { }
            @Override public void onReadyToInstall(File apk, String v) {
                Updater.notifyUpdateReady(UpdateJobService.this, v);
                finishOnce(params, finished);
            }
            @Override public void onUpToDate(String v) {
                finishOnce(params, finished);
            }
            @Override public void onError(String message) {
                finishOnce(params, finished);
            }
        });
        // Already running (manual or app-start check): that run owns the
        // work and its notification, so this job ends right away instead
        // of hanging unfinished until the system times it out.
        return started; // true: work continues on the updater thread
    }

    private void finishOnce(JobParameters params,
                            java.util.concurrent.atomic.AtomicBoolean done) {
        if (done.compareAndSet(false, true)) jobFinished(params, false);
    }

    @Override public boolean onStopJob(JobParameters params) {
        return false;
    }
}

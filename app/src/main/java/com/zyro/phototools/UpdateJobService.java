package com.zyro.phototools;

import android.app.job.JobParameters;
import android.app.job.JobService;

import java.io.File;

/**
 * Periodic background update check (JobScheduler, about every 12 hours,
 * network required, survives reboot). Downloads a new update once and
 * posts a notification; an already-downloaded update is never fetched
 * again (see Updater / UpdateLogic.decide).
 */
public class UpdateJobService extends JobService {
    public static final int JOB_ID = 7001;

    @Override public boolean onStartJob(JobParameters params) {
        if (!Updater.autoCheck(this)) return false;
        Updater.checkAndPrepare(this, false, new Updater.Callback() {
            @Override public void onStatus(String status) { }
            @Override public void onProgress(int percent) { }
            @Override public void onReadyToInstall(File apk, String v) {
                Updater.notifyUpdateReady(UpdateJobService.this, v);
                jobFinished(params, false);
            }
            @Override public void onUpToDate(String v) {
                jobFinished(params, false);
            }
            @Override public void onError(String message) {
                jobFinished(params, false);
            }
        });
        return true; // work continues on the updater thread
    }

    @Override public boolean onStopJob(JobParameters params) {
        return false;
    }
}

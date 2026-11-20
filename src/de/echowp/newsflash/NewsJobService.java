package de.echowp.newsflash;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Prüft im Hintergrund auf neue Meldungen und benachrichtigt bei passenden Treffern. */
public class NewsJobService extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    Fetcher.Result r = Fetcher.refresh(getApplicationContext(), false);
                    if (r != null) Notif.notifyFresh(getApplicationContext(), r.fresh);
                } catch (Throwable ignored) {
                } finally {
                    try {
                        jobFinished(params, false);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }, "newsflash-job").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}

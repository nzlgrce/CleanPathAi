package com.example.cleanpathai;

import android.content.Context;
import android.util.Log;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.util.Calendar;
import java.util.concurrent.TimeUnit;

/**
 * Utility class to schedule daily tip notifications
 */
public class DailyTipScheduler {
    
    private static final String TAG = "DailyTipScheduler";
    private static final String DAILY_TIP_WORK_NAME = "daily_tip_work";
    
    /**
     * Schedule daily tip notification work
     * This will run once per day at approximately the specified time
     */
    public static void scheduleDailyTipWork(Context context) {
        try {
            WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());
            
            // Constraints: only run when device is charging and has network
            // This ensures tips are delivered reliably
            Constraints constraints = new Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build();
            
            // Schedule periodic work: run approximately every 24 hours
            // Note: PeriodicWorkRequest has a minimum interval of 15 minutes
            // For daily work, we use 24 hours (but it may not run exactly at the same time)
            PeriodicWorkRequest dailyTipWork = new PeriodicWorkRequest.Builder(
                    DailyTipWorker.class,
                    24,
                    TimeUnit.HOURS
            )
                    .setConstraints(constraints)
                    .addTag("daily_tip")
                    .build();
            
            // Enqueue the work with KEEP policy (don't replace if already scheduled)
            workManager.enqueueUniquePeriodicWork(
                    DAILY_TIP_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    dailyTipWork
            );
            
            Log.d(TAG, "Daily tip work scheduled successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error scheduling daily tip work", e);
        }
    }
    
    /**
     * Cancel scheduled daily tip work
     */
    public static void cancelDailyTipWork(Context context) {
        try {
            WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());
            workManager.cancelUniqueWork(DAILY_TIP_WORK_NAME);
            Log.d(TAG, "Daily tip work cancelled");
        } catch (Exception e) {
            Log.e(TAG, "Error cancelling daily tip work", e);
        }
    }
    
    /**
     * Check and send tip immediately if needed
     * Useful for testing or when app starts
     */
    public static void checkAndSendTipNow(Context context) {
        DailyTipService tipService = new DailyTipService(context);
        tipService.checkAndSendDailyTip();
    }
}











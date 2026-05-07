package com.example.cleanpathai;

import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

/**
 * Worker that runs daily to create tip notifications
 * This is scheduled using WorkManager
 */
public class DailyTipWorker extends Worker {
    
    private static final String TAG = "DailyTipWorker";
    
    public DailyTipWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }
    
    @NonNull
    @Override
    public Result doWork() {
        Log.d(TAG, "DailyTipWorker started");
        
        try {
            DailyTipService tipService = new DailyTipService(getApplicationContext());
            tipService.checkAndSendDailyTip();
            
            Log.d(TAG, "DailyTipWorker completed successfully");
            return Result.success();
        } catch (Exception e) {
            Log.e(TAG, "Error in DailyTipWorker", e);
            return Result.retry(); // Retry on failure
        }
    }
}











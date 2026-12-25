package com.seemoova.tayf;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent){
        try {
            if (new Config(context).persistent()) TayfService.start(context);
        } catch (Exception ignored){
            // Android 14+ refuses a microphone foreground service started from boot;
            // the app asks for a manual start on next open.
        }
    }
}

package com.seemoova.tayf;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Brings طيف back after the system kills it, or asks him to tap if Android refuses. */
public class RestartReceiver extends BroadcastReceiver {
    public static final String ACTION_RESTART = "com.seemoova.tayf.RESTART";

    @Override public void onReceive(Context c, Intent intent){
        if (!new Config(c).persistent()) return;
        try {
            TayfService.start(c);
        } catch (Exception e){
            try {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (Build.VERSION.SDK_INT >= 26)
                    nm.createNotificationChannel(new NotificationChannel("tayf", "طيف", NotificationManager.IMPORTANCE_LOW));
                Intent open = new Intent(c, MainActivity.class);
                open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                PendingIntent pi = PendingIntent.getActivity(c, 5, open,
                        Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT);
                Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "tayf") : new Notification.Builder(c);
                b.setContentTitle("طيف").setContentText("اضغط عشان أشغل السماع تاني")
                 .setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentIntent(pi).setAutoCancel(true);
                nm.notify(43, b.build());
            } catch (Exception ignored){ }
        }
    }
}

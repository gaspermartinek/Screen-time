
package si.martinek.screentime;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.os.*;
import java.util.*;

public class TrackingService extends Service {

    private final Handler handler =
        new Handler(Looper.getMainLooper());

    private final Set<String> socialApps =
        new HashSet<>(Arrays.asList(
            "com.instagram.android",
            "com.facebook.katana",
            "com.facebook.orca",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.snapchat.android",
            "com.twitter.android",
            "com.whatsapp",
            "com.reddit.frontpage",
            "com.instagram.barcelona"
        ));

    private final Runnable monitor = new Runnable() {
        @Override
        public void run() {
            checkUsage();
            handler.postDelayed(this, 30000);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();

        NotificationManager nm =
            getSystemService(NotificationManager.class);

        nm.createNotificationChannel(
            new NotificationChannel(
                "tracking",
                "Screen Time spremljanje",
                NotificationManager.IMPORTANCE_LOW
            )
        );

        nm.createNotificationChannel(
            new NotificationChannel(
                "limits",
                "Dnevne omejitve",
                NotificationManager.IMPORTANCE_HIGH
            )
        );

        Notification notification =
            new Notification.Builder(this, "tracking")
                .setContentTitle("MARTINEK Screen Time")
                .setContentText("Spremljanje uporabe je aktivno")
                .setSmallIcon(android.R.drawable.ic_menu_recent_history)
                .setOngoing(true)
                .build();

        startForeground(1, notification);
        handler.post(monitor);
    }

    private void checkUsage() {

        Calendar day = Calendar.getInstance();

        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);

        UsageStatsManager manager =
            (UsageStatsManager) getSystemService(
                USAGE_STATS_SERVICE
            );

        Map<String, UsageStats> stats =
            manager.queryAndAggregateUsageStats(
                day.getTimeInMillis(),
                System.currentTimeMillis()
            );

        if (stats == null) return;

        long total = 0;

        for (UsageStats app : stats.values()) {
            if (socialApps.contains(app.getPackageName())) {
                total += app.getTotalTimeInForeground();
            }
        }

        android.content.SharedPreferences prefs =
            getSharedPreferences("screen_time", MODE_PRIVATE);

        float limit = prefs.getFloat("limit", 10.5f);

        String date = new java.text.SimpleDateFormat(
            "yyyy-MM-dd", Locale.US
        ).format(new Date());

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        for (int level : new int[]{50,75,90,100}) {
            String key = "alert_" + level;
            if (total < limit * 3600000L * level / 100 || date.equals(prefs.getString(key, ""))) continue;
            long remaining = Math.max(0, (long)(limit * 3600000L) - total) / 60000;
            long over = Math.max(0, total - (long)(limit * 3600000L)) / 60000;
            Notification notification = new Notification.Builder(this, "limits")
                .setContentTitle("Screen Time: " + level + " %")
                .setContentText(level == 100 ? "Omejitev dosezena. Prekoracitev: " + over + " min" : "Preostalo: " + remaining + " min")
                .setSmallIcon(android.R.drawable.ic_dialog_alert).setAutoCancel(true).build();
            getSystemService(NotificationManager.class).notify(100 + level, notification);
            prefs.edit().putString(key, date).apply();
        }
    }

    @Override
    public int onStartCommand(
        Intent intent, int flags, int startId
    ) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(monitor);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

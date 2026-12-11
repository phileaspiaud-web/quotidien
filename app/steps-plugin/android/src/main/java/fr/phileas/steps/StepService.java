package fr.phileas.steps;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

/**
 * Compte les pas avec la puce podomètre (TYPE_STEP_DETECTOR), en lot :
 * le téléphone ne réveille l'appli qu'environ une fois par minute.
 * Filtres : anti-secousses (au moins MIN_STREAK pas d'affilée) et anti-transport.
 */
public class StepService extends Service implements SensorEventListener {
    static final int MIN_STREAK = 10;                // pas d'affilée avant de compter
    static final long GAP_NS = 2_500_000_000L;       // plus de 2,5 s sans pas = nouvelle série
    static final int BATCH_US = 60_000_000;          // regroupement des pas : 60 s
    static volatile boolean isRunning = false;

    private SensorManager sm;
    private int streak = 0;
    private long lastTs = 0;

    @Override public void onCreate() {
        super.onCreate();
        startInForeground();
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        Sensor s = null;
        if (sm != null) {
            if (android.os.Build.VERSION.SDK_INT >= 21) s = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR, true); // version "réveil" : aucun pas perdu écran éteint
            if (s == null) s = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);
        }
        if (s != null) sm.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL, BATCH_US);
        isRunning = s != null;
    }

    private void startInForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("steps", "Comptage des pas", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
        PendingIntent pi = open == null ? null : PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(this, "steps")
                .setSmallIcon(getApplicationInfo().icon)
                .setContentTitle("Comptage des pas actif")
                .setContentIntent(pi)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build();
        int type = Build.VERSION.SDK_INT >= 34 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH : 0;
        ServiceCompat.startForeground(this, 1, n, type);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) { return START_STICKY; }

    @Override public void onSensorChanged(SensorEvent e) {
        long ts = e.timestamp;
        if (StepStore.inVehicle(this)) { streak = 0; lastTs = ts; return; }
        if (lastTs != 0 && ts - lastTs > GAP_NS) streak = 0;
        lastTs = ts;
        streak++;
        long wall = System.currentTimeMillis() - (SystemClock.elapsedRealtimeNanos() - ts) / 1_000_000L;
        if (streak == MIN_STREAK) StepStore.add(this, wall, MIN_STREAK);
        else if (streak > MIN_STREAK) StepStore.add(this, wall, 1);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    @Override public void onDestroy() {
        if (sm != null) sm.unregisterListener(this);
        isRunning = false;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}

package fr.phileas.steps;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import androidx.core.content.ContextCompat;

/**
 * Vérification toutes les ~15 min : si Android a coupé le compteur, on le relance.
 * Alarme "non réveil" : elle attend que le tel soit déjà allumé, donc 0 batterie en plus.
 */
public class WatchdogReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { ensureRunning(c); }

    static void ensureRunning(Context c) {
        if (!StepStore.isEnabled(c) || StepService.isRunning) return;
        try { ContextCompat.startForegroundService(c, new Intent(c, StepService.class)); } catch (Exception ignored) { }
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 9, new Intent(c, WatchdogReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_FIFTEEN_MINUTES,
                AlarmManager.INTERVAL_FIFTEEN_MINUTES, pi);
    }
}

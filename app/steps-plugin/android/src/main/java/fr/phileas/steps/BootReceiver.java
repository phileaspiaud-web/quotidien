package fr.phileas.steps;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.content.ContextCompat;

/** Relance le comptage après un redémarrage du téléphone ou une mise à jour de l'appli. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!StepStore.isEnabled(c)) return;
        try {
            ContextCompat.startForegroundService(c, new Intent(c, StepService.class));
            ActivityReceiver.register(c);
            WatchdogReceiver.schedule(c);
        } catch (Exception ignored) { }
    }
}

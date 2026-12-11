package fr.phileas.steps;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.PowerManager;
import android.net.Uri;
import android.provider.Settings;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.util.Map;

@CapacitorPlugin(
    name = "Steps",
    permissions = {
        @Permission(alias = "activity", strings = { Manifest.permission.ACTIVITY_RECOGNITION }),
        @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS })
    }
)
public class StepsPlugin extends Plugin {

    private boolean hasSensor() {
        SensorManager sm = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
        return sm != null && sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null;
    }

    private boolean activityGranted() {
        return Build.VERSION.SDK_INT < 29 || getPermissionState("activity") == PermissionState.GRANTED;
    }

    private JSObject statusObj() {
        Context c = getContext();
        JSObject o = new JSObject();
        o.put("available", hasSensor());
        o.put("enabled", StepStore.isEnabled(c));
        o.put("running", StepService.isRunning);
        o.put("permission", activityGranted());
        o.put("inVehicle", StepStore.inVehicle(c));
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        o.put("batteryFree", Build.VERSION.SDK_INT < 23 || (pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName())));
        return o;
    }

    /** Si le comptage est activé mais qu'Android l'a coupé, on le relance. */
    private void reviveIfNeeded() {
        Context c = getContext();
        if (StepStore.isEnabled(c) && !StepService.isRunning && activityGranted() && hasSensor()) {
            try { startService(); } catch (Exception ignored) { }
        }
    }

    @PluginMethod public void status(PluginCall call) {
        reviveIfNeeded();
        call.resolve(statusObj());
    }

    /** Ouvre la demande Android "ne pas optimiser la batterie" pour que le compteur ne soit plus coupé. */
    @PluginMethod public void batteryExempt(PluginCall call) {
        Context c = getContext();
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            } catch (Exception ignored) { }
        }
        call.resolve(statusObj());
    }

    @PluginMethod public void start(PluginCall call) {
        if (!hasSensor()) { call.reject("no_sensor"); return; }
        if (!activityGranted()) { requestPermissionForAliases(new String[] { "activity", "notifications" }, call, "permCallback"); return; }
        doStart(call);
    }

    @PermissionCallback private void permCallback(PluginCall call) {
        if (!activityGranted()) { call.reject("permission"); return; }
        doStart(call);
    }

    private void startService() {
        Context c = getContext();
        ContextCompat.startForegroundService(c, new Intent(c, StepService.class));
        ActivityReceiver.register(c);
        WatchdogReceiver.schedule(c);
    }

    private void doStart(PluginCall call) {
        StepStore.setEnabled(getContext(), true);
        startService();
        call.resolve(statusObj());
    }

    @PluginMethod public void stop(PluginCall call) {
        Context c = getContext();
        StepStore.setEnabled(c, false);
        c.stopService(new Intent(c, StepService.class));
        call.resolve(statusObj());
    }

    @PluginMethod public void getSteps(PluginCall call) {
        reviveIfNeeded();
        JSObject days = new JSObject();
        for (Map.Entry<String, Integer> e : StepStore.all(getContext()).entrySet()) days.put(e.getKey(), e.getValue());
        JSObject o = statusObj();
        o.put("days", days);
        call.resolve(o);
    }
}

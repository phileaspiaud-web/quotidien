package fr.phileas.steps;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Build;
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
        return o;
    }

    @PluginMethod public void status(PluginCall call) {
        Context c = getContext();
        // Si le comptage est activé mais le service a été tué, on le relance.
        if (StepStore.isEnabled(c) && !StepService.isRunning && activityGranted() && hasSensor()) startService();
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
        JSObject days = new JSObject();
        for (Map.Entry<String, Integer> e : StepStore.all(getContext()).entrySet()) days.put(e.getKey(), e.getValue());
        JSObject o = statusObj();
        o.put("days", days);
        call.resolve(o);
    }
}

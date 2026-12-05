package fr.phileas.steps;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Pas enregistrés par jour, sur le téléphone (léger : SharedPreferences). */
final class StepStore {
    private static final String P = "phileas_steps";
    private static final long VEHICLE_MAX_MS = 4L * 60 * 60 * 1000; // sécurité : 4 h max en "transport"

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(P, Context.MODE_PRIVATE); }

    static String day(long wallMs) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(wallMs)); }

    static void add(Context c, long wallMs, int n) {
        String k = "d_" + day(wallMs);
        SharedPreferences p = prefs(c);
        p.edit().putInt(k, p.getInt(k, 0) + n).apply();
    }

    static Map<String, Integer> all(Context c) {
        Map<String, Integer> out = new TreeMap<>();
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) {
            if (e.getKey().startsWith("d_") && e.getValue() instanceof Integer) out.put(e.getKey().substring(2), (Integer) e.getValue());
        }
        return out;
    }

    static void setVehicle(Context c, boolean v) { prefs(c).edit().putLong("vehicle_since", v ? System.currentTimeMillis() : 0).apply(); }

    static boolean inVehicle(Context c) {
        long since = prefs(c).getLong("vehicle_since", 0);
        return since > 0 && System.currentTimeMillis() - since < VEHICLE_MAX_MS;
    }

    static void setEnabled(Context c, boolean v) { prefs(c).edit().putBoolean("enabled", v).apply(); }
    static boolean isEnabled(Context c) { return prefs(c).getBoolean("enabled", false); }
}

package space.mudakara.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Everything the blocker needs to know, kept in one place. */
public final class BlockConfig {

    private static final String P = "mudakara_block";

    private BlockConfig() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(P, Context.MODE_PRIVATE);
    }

    public static Set<String> blocked(Context c) {
        Set<String> out = sp(c).getStringSet("blocked", null);
        return out == null ? new HashSet<String>() : new HashSet<String>(out);
    }

    public static void setBlocked(Context c, Set<String> pkgs) {
        sp(c).edit().putStringSet("blocked", new HashSet<String>(pkgs)).apply();
    }

    /** Block while a study session runs on the site. */
    public static boolean autoMode(Context c) {
        return sp(c).getBoolean("auto", true);
    }

    public static void setAutoMode(Context c, boolean v) {
        sp(c).edit().putBoolean("auto", v).apply();
    }

    /** The site told us a session is running, and when it ends. */
    public static void setSession(Context c, boolean running, long endAt) {
        sp(c).edit().putBoolean("sessRunning", running).putLong("sessEnd", endAt).apply();
    }

    public static boolean sessionRunning(Context c) {
        long end = sp(c).getLong("sessEnd", 0L);
        return sp(c).getBoolean("sessRunning", false) && end > System.currentTimeMillis();
    }

    /** Block right now, no session needed. 0 = no manual block. */
    public static void startManual(Context c, long endAt) {
        sp(c).edit().putLong("manualEnd", endAt).apply();
    }

    public static long manualEnd(Context c) {
        return sp(c).getLong("manualEnd", 0L);
    }

    public static void stopManual(Context c) {
        sp(c).edit().putLong("manualEnd", 0L).apply();
    }

    /** Emergency stop parks blocking for a while so nobody gets stuck. */
    public static void snooze(Context c, long ms) {
        sp(c).edit().putLong("snoozeUntil", System.currentTimeMillis() + ms)
                .putLong("manualEnd", 0L).putBoolean("sessRunning", false).apply();
    }

    public static long snoozeLeft(Context c) {
        return Math.max(0L, sp(c).getLong("snoozeUntil", 0L) - System.currentTimeMillis());
    }

    /** True when the user has not blocked anything yet. */
    public static boolean needsSetup(Context c) {
        return blocked(c).isEmpty();
    }

    public static boolean blockingActive(Context c) {
        if (snoozeLeft(c) > 0) return false;
        if (blocked(c).isEmpty()) return false;
        long now = System.currentTimeMillis();
        if (manualEnd(c) > now) return true;
        return autoMode(c) && sessionRunning(c);
    }

    /** Milliseconds left in whatever is holding blocking on, 0 if unknown. */
    public static long activeUntil(Context c) {
        long now = System.currentTimeMillis();
        long manual = manualEnd(c);
        long sess = sp(c).getLong("sessEnd", 0L);
        long end = Math.max(manual, autoMode(c) ? sess : 0L);
        return end > now ? end : 0L;
    }
}

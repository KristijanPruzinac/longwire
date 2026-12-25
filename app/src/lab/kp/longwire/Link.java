package lab.kp.longwire;

import android.app.job.*;
import android.content.*;
import android.net.*;
import android.provider.Settings;
import android.util.Log;
import java.util.TreeSet;

/**
 * After the headset starts, switches Android's wireless debugging on again. Starter.java needs it for the buttons, so nobody needs a cable again.
 * Only at home: the router must be the one that was there when the buttons last ran. And only computers the user has allowed before get in.
 */
public class Link extends JobService {
    /** The headset was switched on. */
    public static class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) plan(c); }
    }

    static void plan(Context c) {
        c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(1, new ComponentName(c, Link.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setBackoffCriteria(60_000, JobInfo.BACKOFF_POLICY_LINEAR).build());
    }

    /** The router's addresses. The one that starts with fe80 is different for every router. */
    private static TreeSet<String> router(Context c) {
        TreeSet<String> all = new TreeSet<>();
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        LinkProperties p = m.getLinkProperties(m.getActiveNetwork());
        if (p != null) for (RouteInfo r : p.getRoutes()) if (r.isDefaultRoute() && r.getGateway() != null) all.add(r.getGateway().getHostAddress().split("%")[0]);
        return all;
    }

    /** Called when the buttons run: this is home. */
    static void remember(Context c) {
        TreeSet<String> r = router(c);
        if (!r.isEmpty()) c.getSharedPreferences("home", 0).edit().putStringSet("router", r).apply();
        Log.i("Longwire", "home known by " + r.size() + " router addresses");
    }

    private static boolean home(Context c) {
        java.util.Set<String> known = c.getSharedPreferences("home", 0).getStringSet("router", java.util.Set.of());
        TreeSet<String> now = router(c);
        boolean special = known.stream().anyMatch(a -> a.startsWith("fe80"));
        return known.stream().anyMatch(a -> now.contains(a) && (a.startsWith("fe80") || !special));
    }

    @Override public boolean onStartJob(JobParameters job) {
        new Thread(() -> {
            boolean on = false;
            try {
                for (int i = 0; i < 20 && !on; i++) {                       // Wi-Fi needs a moment after the start
                    if (home(this)) {
                        Settings.Global.putInt(getContentResolver(), "adb_wifi_enabled", 1);
                        Thread.sleep(2000);
                        on = Settings.Global.getInt(getContentResolver(), "adb_wifi_enabled", 0) == 1;
                    } else Thread.sleep(2000);
                }
            } catch (InterruptedException | SecurityException e) { Log.e("Longwire", "link: " + e.getMessage()); }
            Log.i("Longwire", "link " + (on ? "on" : "not on, trying again later"));
            if (on) {
                Starter.start(this);
                try { for (int i = 0; i < 60 && !Floating.on; i++) Thread.sleep(1000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }      // the buttons start our service; until then this job keeps us alive
            }
            jobFinished(job, !on);
        }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters job) { return true; }
}

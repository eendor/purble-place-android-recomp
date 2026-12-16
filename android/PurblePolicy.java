package org.popcap.bridge;

import android.content.ComponentName;
import android.content.Context;
import android.content.RestrictionsManager;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.os.Process;
import android.os.UserManager;
import java.util.List;

/** Android policy for this package and the current user. Not a Windows license
 * service and not a substitute for a Windows rating database. A managed profile
 * with a pending/unknown app configuration or a separate approval provider is
 * never treated as an unrestricted profile. Called on a worker thread only. */
final class PurblePolicy {
    private static volatile Context app;
    private PurblePolicy() {}
    static void attach(Context c) { app = c.getApplicationContext(); }

    static int check() {
        final Context c = app;
        if (c == null || Looper.myLooper() == Looper.getMainLooper()) return PolicyState.UNKNOWN;
        try {
            final String id = c.getPackageName();
            final PackageManager pm = c.getPackageManager();
            final UserManager users = c.getSystemService(UserManager.class);
            final RestrictionsManager restrictions = c.getSystemService(RestrictionsManager.class);
            if (pm == null || users == null || restrictions == null) return PolicyState.UNKNOWN;
            final ApplicationInfo a = pm.getApplicationInfo(id, PackageManager.MATCH_DISABLED_COMPONENTS);
            final ActivityInfo game = pm.getActivityInfo(new ComponentName(c, GameActivity.class),
                    PackageManager.MATCH_DISABLED_COMPONENTS);
            final boolean own = "org.eendor.purbleplace.recomp".equals(id) &&
                    id.equals(a.packageName) && id.equals(game.packageName) && a.uid == Process.myUid();
            final boolean suspended = (a.flags & ApplicationInfo.FLAG_SUSPENDED) != 0 ||
                    (Build.VERSION.SDK_INT >= 28 && pm.isPackageSuspended(id));
            boolean known = true, restricted = false;
            if (Build.VERSION.SDK_INT >= 34) {
                // Android 14+: DPC and supervision permissions can be independent.
                List<Bundle> all = restrictions.getApplicationRestrictionsPerAdmin();
                if (all == null) known = false;
                else for (Bundle b : all) {
                    if (b == null) known = false;
                    else if (!b.isEmpty()) restricted = true;
                }
            } else {
                // This API explicitly documents null as 'no restrictions'.
                Bundle policy = restrictions.getApplicationRestrictions();
                restricted = policy != null && !policy.isEmpty();
            }
            return PolicyState.evaluate(own, (a.flags & ApplicationInfo.FLAG_INSTALLED) != 0,
                    users.isUserUnlocked(), a.enabled && game.enabled, suspended,
                    known, restricted, restrictions.hasRestrictionsProvider());
        } catch (PackageManager.NameNotFoundException | RuntimeException | LinkageError unavailable) {
            return PolicyState.UNKNOWN;
        }
    }
}

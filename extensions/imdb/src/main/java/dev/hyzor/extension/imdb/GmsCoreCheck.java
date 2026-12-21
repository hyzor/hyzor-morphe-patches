/*
 * Ported from JoFSlash/morphe-patches (https://github.com/JoFSlash/morphe-patches),
 * GPLv3. The package moved from app.jofslash.extension.imdb to
 * dev.hyzor.extension.imdb.
 */

package dev.hyzor.extension.imdb;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

/**
 * Used by the GmsCore support patch. Signing in with Google goes through MicroG-RE,
 * so tell the user when it is missing.
 */
@SuppressWarnings("unused")
public final class GmsCoreCheck {
    private static final String TAG = "GmsCoreCheck";
    private static final String GMS_CORE_PACKAGE = "app.revanced.android.gms";
    private static final String PREFERENCES = "hyzor_imdb_gmscore";
    private static final String TOLD = "told_missing";
    private static final String MESSAGE =
            "Install MicroG-RE to sign in to IMDb with Google and get notifications.";

    private GmsCoreCheck() {
    }

    public static void check(Context context) {
        try {
            final Context app = context.getApplicationContext() != null
                    ? context.getApplicationContext() : context;
            final SharedPreferences preferences =
                    app.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
            if (isInstalled(app)) {
                // Installed: say it again if it goes missing later.
                if (preferences.getBoolean(TOLD, false)) preferences.edit().remove(TOLD).apply();
                return;
            }
            // Already warned while MicroG-RE was missing: stay quiet.
            if (preferences.getBoolean(TOLD, false)) return;

            if (!(app instanceof Application)) {
                showWarning(app, preferences);
                return;
            }

            // Background starts may not be allowed to show a toast (and must not consume the
            // one-time warning). Wait for the first activity to come to the foreground.
            final Application application = (Application) app;
            application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityResumed(Activity activity) {
                    application.unregisterActivityLifecycleCallbacks(this);
                    if (isInstalled(application)) {
                        preferences.edit().remove(TOLD).apply();
                    } else {
                        showWarning(application, preferences);
                    }
                }

                @Override
                public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                }

                @Override
                public void onActivityStarted(Activity activity) {
                }

                @Override
                public void onActivityPaused(Activity activity) {
                }

                @Override
                public void onActivityStopped(Activity activity) {
                }

                @Override
                public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
                }

                @Override
                public void onActivityDestroyed(Activity activity) {
                }
            });
        } catch (Throwable error) {
            // Never break the app start; log instead of swallowing silently.
            Log.w(TAG, "MicroG-RE check failed", error);
        }
    }

    private static boolean isInstalled(Context app) {
        try {
            app.getPackageManager().getPackageInfo(GMS_CORE_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException missing) {
            return false;
        }
    }

    private static void showWarning(Context app, SharedPreferences preferences) {
        preferences.edit().putBoolean(TOLD, true).apply();
        Toast.makeText(app, MESSAGE, Toast.LENGTH_LONG).show();
    }
}

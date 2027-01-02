/*
 * Copyright 2026 Showshin
 * https://github.com/Showshin/Showshin-Patches
 *
 * Ported into hyzor's chess.com patches (GPL-3.0).
 */

package dev.hyzor.extension.chesscom.misc;

import android.app.Activity;
import android.view.SurfaceView;
import android.view.Window;
import android.view.WindowManager;

import dev.hyzor.extension.chesscom.Features;
import dev.hyzor.extension.chesscom.Utils;

/**
 * Toggleable FLAG_SECURE bypass: strips WindowManager.LayoutParams.FLAG_SECURE and
 * SurfaceView.setSecure(true) when enabled so screenshots and screen recording work.
 */
public final class FlagSecure {
    private static final int SECURE = WindowManager.LayoutParams.FLAG_SECURE;

    private FlagSecure() {}

    public static boolean enabled() {
        return Features.flagSecurePatched() && Features.isEnabled(Features.DISABLE_FLAG_SECURE);
    }

    public static void apply(Activity activity) {
        if (activity == null || !enabled()) return;
        Window window = activity.getWindow();
        if (window != null) window.clearFlags(SECURE);
    }

    public static void applyAll() {
        if (!enabled()) return;
        for (Activity activity : Utils.liveActivities()) {
            apply(activity);
        }
    }

    public static void setFlags(Window window, int flags, int mask) {
        if (window == null) return;
        if (enabled()) flags &= ~SECURE;
        window.setFlags(flags, mask);
    }

    public static void addFlags(Window window, int flags) {
        if (window == null) return;
        if (enabled()) {
            flags &= ~SECURE;
            if (flags == 0) return;
        }
        window.addFlags(flags);
    }

    public static void setSecure(SurfaceView view, boolean isSecure) {
        if (view == null) return;
        view.setSecure(!enabled() && isSecure);
    }
}

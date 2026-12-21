package com.Break.accessibility;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import com.Break.R;

/**
 * AccessibilityOffNotice
 * ----------------------
 * The "accessibility is off" line and "Turn back on" button on the app-open pause. They
 * explain why the pause shows more often than usual. The normal Continue button is
 * unaffected.
 *
 * Logging tag: ACC_GUARD, prefix [NOTICE]
 */
public final class AccessibilityOffNotice {

    private static final String TAG = "ACC_GUARD";

    private AccessibilityOffNotice() {}

    /**
     * Adds the notice to an inflated delay_overlay when the fallback is active.
     *
     * @param closePause removes the pause so Android's settings can be seen
     */
    public static void bind(View pause, Context context, Runnable closePause) {
        if (!AccessibilityGuard.isFallbackActive(context)) return;
        TextView line = pause.findViewById(R.id.subtitle);
        View button = pause.findViewById(R.id.turnBackOnButton);
        line.setText("Accessibility is off, so Break can’t block Reels, Shorts or websites.");
        line.setVisibility(View.VISIBLE);
        button.setVisibility(View.VISIBLE);
        button.setOnClickListener(v -> {
            if (AccessibilityRestorer.isSetUp(context) && AccessibilityRestorer.restore(context)) {
                Log.i(TAG, "[NOTICE] turned back on from the pause");
                line.setText("Turning accessibility back on…");
                button.setVisibility(View.GONE);
                return;
            }
            // Keep the pause if Settings did not open, or it would restart from the top.
            if (openSettings(context)) closePause.run();
        });
    }

    private static boolean openSettings(Context context) {
        try {
            context.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Log.i(TAG, "[NOTICE] opened accessibility settings");
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "[NOTICE] could not open accessibility settings", e);
            return false;
        }
    }
}

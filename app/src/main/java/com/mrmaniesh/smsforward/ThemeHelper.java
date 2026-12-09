package com.mrmaniesh.smsforward;

import android.app.Activity;
import android.content.res.Configuration;

/**
 * Applies the selected Light, Dark, or System-following theme before Activity view inflation.
 */
public final class ThemeHelper {

    private ThemeHelper() {
    }

    public static void applyTheme(Activity activity) {
        int mode = PrefsHelper.getThemeMode(activity);
        boolean useDark;
        if (mode == PrefsHelper.THEME_DARK) {
            useDark = true;
        } else if (mode == PrefsHelper.THEME_LIGHT) {
            useDark = false;
        } else {
            int nightFlags = activity.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK;
            useDark = (nightFlags == Configuration.UI_MODE_NIGHT_YES);
        }
        activity.setTheme(useDark ? R.style.AppTheme_Dark : R.style.AppTheme_Light);
    }
}

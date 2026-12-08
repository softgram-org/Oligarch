package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.ui.ActionBar.Theme;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public final class OligarchDefaults {

    private OligarchDefaults() {
    }

    public static void applyOnFirstRun(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("oligarch_defaults", Context.MODE_PRIVATE);
        if (prefs.getBoolean("theme_applied_v1", false)) {
            return;
        }
        prefs.edit().putBoolean("theme_applied_v1", true).apply();
        try {
            File out = new File(ApplicationLoader.getFilesDirFixed(), "oligarch_default.attheme");
            InputStream in = context.getAssets().open("oligarch.attheme");
            FileOutputStream os = new FileOutputStream(out);
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) > 0) {
                os.write(buffer, 0, read);
            }
            os.close();
            in.close();
            Theme.ThemeInfo info = Theme.applyThemeFile(out, "Oligarch", null, false);
            if (info != null) {
                Theme.applyTheme(info, false);
                Theme.applyTheme(info, true);
                Theme.selectedAutoNightType = Theme.AUTO_NIGHT_TYPE_NONE;
                Theme.saveAutoNightThemeConfig();
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }
}

package com.maisha.wifiscanner.app;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/**
 * Applies the saved language and theme before any screen opens.
 * First launch defaults: English, light mode.
 */
public class WifiScannerApp extends Application {

    public static final String PREFS = "wifi_scanner";
    public static final String KEY_NIGHT_MODE = "night_mode";
    private static final String KEY_LANG_INITIALIZED = "lang_initialized";

    @Override
    public void onCreate() {
        super.onCreate();
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        boolean night = prefs.getBoolean(KEY_NIGHT_MODE, false);
        AppCompatDelegate.setDefaultNightMode(night
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);

        if (!prefs.getBoolean(KEY_LANG_INITIALIZED, false)) {
            // English by default; the header switch changes it any time.
            AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags("en"));
            prefs.edit().putBoolean(KEY_LANG_INITIALIZED, true).apply();
        }
    }

    /** True when the app language is Bangla. */
    public static boolean isBangla() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        return !locales.isEmpty()
                && "bn".equals(locales.get(0).getLanguage());
    }

    public static void setLanguage(String languageTag) {
        AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(languageTag));
    }
}

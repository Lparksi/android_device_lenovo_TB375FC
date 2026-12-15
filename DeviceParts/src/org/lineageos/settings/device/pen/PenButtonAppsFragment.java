/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.device.pen;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;

import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.device.R;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A switch for each launchable app: on, the app gets the pen button's gestures instead of the
 * system actions (PenButtonPolicy). Apps the user never touched show their stock default.
 */
public class PenButtonAppsFragment extends SettingsBasePreferenceFragment
        implements Preference.OnPreferenceChangeListener {
    private ContentResolver mResolver;

    private static final class App {
        final String packageName;
        final String label;
        final Drawable icon;

        App(String packageName, String label, Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
        }
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        final Context context = requireContext();
        mResolver = context.getContentResolver();

        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        final Preference intro = new Preference(context);
        intro.setSummary(R.string.pen_button_apps_intro);
        intro.setSelectable(false);
        screen.addPreference(intro);
        final Preference defaults = new Preference(context);
        defaults.setSummary(R.string.pen_button_apps_defaults);
        defaults.setSelectable(false);
        screen.addPreference(defaults);
        setPreferenceScreen(screen);

        // Labels and icons of all apps take a while; load them off the main thread.
        final Activity activity = requireActivity();
        final Context appContext = context.getApplicationContext();
        new Thread(() -> {
            final List<App> apps = loadApps(appContext);
            activity.runOnUiThread(() -> {
                if (isAdded()) {
                    showApps(apps);
                }
            });
        }, "PenButtonApps").start();
    }

    private static List<App> loadApps(Context context) {
        final PackageManager pm = context.getPackageManager();
        final Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        final Set<String> seen = new HashSet<>();
        final List<App> apps = new ArrayList<>();
        for (ResolveInfo info : pm.queryIntentActivities(launcher, 0)) {
            final String pkg = info.activityInfo.packageName;
            if (pkg.equals(context.getPackageName()) || !seen.add(pkg)) {
                continue;
            }
            apps.add(new App(pkg, info.activityInfo.applicationInfo.loadLabel(pm).toString(),
                    info.activityInfo.applicationInfo.loadIcon(pm)));
        }
        final Collator collator = Collator.getInstance();
        apps.sort((a, b) -> collator.compare(a.label, b.label));
        return apps;
    }

    private void showApps(List<App> apps) {
        final Context context = requireContext();
        final PreferenceScreen screen = getPreferenceScreen();
        final Set<String> enabled = PenButtonPolicy.parseApps(
                Settings.Secure.getString(mResolver, PenButtonPolicy.KEY_APPS));
        final Set<String> disabled = PenButtonPolicy.parseApps(
                Settings.Secure.getString(mResolver, PenButtonPolicy.KEY_APPS_DISABLED));
        for (App app : apps) {
            final SwitchPreferenceCompat pref = new SwitchPreferenceCompat(context);
            pref.setKey(app.packageName);
            pref.setPersistent(false);
            pref.setTitle(app.label);
            pref.setIcon(app.icon);
            pref.setChecked(PenButtonPolicy.isChosen(app.packageName, enabled, disabled));
            pref.setOnPreferenceChangeListener(this);
            screen.addPreference(pref);
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        PenButtonPolicy.setExplicit(mResolver, preference.getKey(), (Boolean) newValue);
        return true;
    }
}

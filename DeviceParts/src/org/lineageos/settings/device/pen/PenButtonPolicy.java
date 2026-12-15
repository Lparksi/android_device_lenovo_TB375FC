/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.device.pen;

import android.app.ActivityTaskManager;
import android.app.KeyguardManager;
import android.app.TaskStackListener;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.RemoteException;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.ArraySet;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import java.util.Arrays;
import java.util.Set;

/**
 * Gives the pen button to the apps chosen for it in Accessories.
 *
 * The pen firmware reports its button gestures as HID Consumer usages, which the pen key layouts
 * map to screenshot, back and recent apps (configs/keylayout/Vendor_17ef_Product_*.kl). While a
 * chosen app is focused, the gestures go to it instead, with the key codes stock ZUI gives apps:
 * ZUI's KeyEvent.KEYCODE_PEN_ONE_CLICK, KEYCODE_PEN_TWO_CLICK and KEYCODE_PEN_LONG_CLICK (600 plus
 * the low byte of the usage), which apps made for Lenovo pens handle. Android has no such key
 * codes, so they are injected as plain numbers in place of the layout's keys.
 *
 * Apps in DEFAULT_APPS are chosen until the user switches them off: each is known to act on
 * these key codes. Stock's own lists are no defaults here: stock sends the key codes to every app
 * alongside its system actions, and its lists only adjust that.
 *
 * Stock's partner apps (config_stylus_pen_partner_packages) take the double click as the
 * broadcast lenovo.partner.intent.action.BT_PEN_KEY_EVENT instead of the system action, which
 * this keeps for them while they are not chosen. Unlike stock, the broadcast goes to the focused
 * partner alone rather than to every app.
 *
 * Runs in system_server, called by keyboard/KeyHandler. The focused app is followed with a task
 * stack listener, since key events arrive on the input reader thread, which must not wait for the
 * activity task manager.
 */
public final class PenButtonPolicy {
    private static final String TAG = "PenButtonPolicy";

    /** Settings.Secure, the comma-separated packages of the apps that get the pen button. */
    public static final String KEY_APPS = "tb375fc_pen_button_apps";

    // Settings.Secure, the packages the user switched off, so a default for them stays off.
    // An app appears in at most one of the two keys.
    public static final String KEY_APPS_DISABLED = "tb375fc_pen_button_apps_disabled";

    // Reported to handle 600-604: xnotes since 0.9.4, Krita and Drawpile through their Qt
    // patch that maps them to F26-F30.
    private static final Set<String> DEFAULT_APPS =
            Set.of("com.xnotes", "org.krita", "net.drawpile");

    // Stock's config_stylus_pen_partner_packages: WPS Office and Huashijie Pro.
    private static final Set<String> PARTNER_APPS =
            Set.of("cn.wps.moffice_eng", "net.huanci.hsjpro");
    private static final String ACTION_PARTNER_KEY =
            "lenovo.partner.intent.action.BT_PEN_KEY_EVENT";

    private static final int VENDOR_ID = 0x17ef;
    // The kernel reports every gesture as KEY_UNKNOWN; the layouts map them by HID usage.
    private static final int SCAN_CODE_GESTURE = 240;

    private final Context mContext;
    private final Handler mHandler;

    // Handler thread only.
    private TaskStackListener mTaskStackListener;

    // Read on the input reader thread.
    private volatile boolean mFocusedAppGetsButton;
    // The focused app when it is a partner that is not chosen, else null.
    private volatile String mFocusedPartner;

    public PenButtonPolicy(Context context, Handler handler) {
        mContext = context;
        mHandler = handler;
    }

    /** Starts following the focused app. On the handler thread, once the system is up. */
    public void start() {
        if (mTaskStackListener != null) {
            return;
        }
        // Called on the activity task manager's notification thread.
        mTaskStackListener = new TaskStackListener() {
            @Override
            public void onTaskStackChanged() {
                mHandler.post(PenButtonPolicy.this::updateFocusedApp);
            }

            @Override
            public void onTaskFocusChanged(int taskId, boolean focused) {
                mHandler.post(PenButtonPolicy.this::updateFocusedApp);
            }
        };
        try {
            ActivityTaskManager.getService().registerTaskStackListener(mTaskStackListener);
        } catch (RemoteException e) {
            Log.e(TAG, "Cannot follow the task stack", e);
        }
        updateFocusedApp();
    }

    /**
     * Runs on the input reader thread. Returns true if the event is a pen button gesture that was
     * sent to the focused app instead.
     */
    public boolean redirect(KeyEvent event) {
        if (event.getScanCode() != SCAN_CODE_GESTURE) {
            return false;
        }
        final int appKeyCode = toAppKeyCode(event.getKeyCode());
        if (appKeyCode == KeyEvent.KEYCODE_UNKNOWN) {
            return false;
        }
        final String partner = mFocusedPartner;
        if (!mFocusedAppGetsButton && (partner == null || appKeyCode != 601)) {
            return false;
        }
        final InputDevice device = event.getDevice();
        if (device == null || device.getVendorId() != VENDOR_ID) {
            return false;
        }
        // The chosen app may still be the focused task under the lock screen.
        if (mContext.getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            return false;
        }
        if (!mFocusedAppGetsButton) {
            // Both halves are consumed so back never sees a lone up.
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                final Intent intent = new Intent(ACTION_PARTNER_KEY)
                        .setPackage(partner)
                        .addFlags(Intent.FLAG_RECEIVER_FOREGROUND
                                | Intent.FLAG_RECEIVER_INCLUDE_BACKGROUND)
                        .putExtra("action", "01");
                mHandler.post(() -> mContext.sendBroadcastAsUser(intent, UserHandle.CURRENT));
            }
            return true;
        }
        final KeyEvent appEvent = new KeyEvent(event.getDownTime(), event.getEventTime(),
                event.getAction(), appKeyCode, event.getRepeatCount(), event.getMetaState(),
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, event.getFlags() | KeyEvent.FLAG_FROM_SYSTEM,
                InputDevice.SOURCE_KEYBOARD);
        mHandler.post(() -> mContext.getSystemService(InputManager.class).injectInputEvent(
                appEvent, InputManager.INJECT_INPUT_EVENT_MODE_ASYNC));
        return true;
    }

    private static int toAppKeyCode(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_SYSRQ: // single click, usage 0x0c0600
                return 600;
            case KeyEvent.KEYCODE_BACK: // double click, usage 0x0c0601
                return 601;
            case KeyEvent.KEYCODE_APP_SWITCH: // long press, usage 0x0c0603
                return 603;
            default:
                return KeyEvent.KEYCODE_UNKNOWN;
        }
    }

    private void updateFocusedApp() {
        final ActivityTaskManager.RootTaskInfo task;
        try {
            task = ActivityTaskManager.getService().getFocusedRootTaskInfo();
        } catch (RemoteException e) {
            return;
        }
        final String pkg = task != null && task.topActivity != null
                ? task.topActivity.getPackageName() : null;
        // Read here rather than observed: a change is made in Settings, so the app is focused
        // again afterwards.
        final ContentResolver resolver = mContext.getContentResolver();
        final boolean chosen = pkg != null && isChosen(pkg,
                parseApps(Settings.Secure.getStringForUser(
                        resolver, KEY_APPS, UserHandle.USER_CURRENT)),
                parseApps(Settings.Secure.getStringForUser(
                        resolver, KEY_APPS_DISABLED, UserHandle.USER_CURRENT)));
        mFocusedAppGetsButton = chosen;
        // Set.of() throws on contains(null).
        mFocusedPartner = pkg != null && !chosen && PARTNER_APPS.contains(pkg) ? pkg : null;
    }

    /** Whether an app gets the pen button: the user's choice if any, else DEFAULT_APPS. */
    public static boolean isChosen(String pkg, Set<String> enabled, Set<String> disabled) {
        return enabled.contains(pkg) || (!disabled.contains(pkg) && DEFAULT_APPS.contains(pkg));
    }

    public static Set<String> parseApps(String value) {
        return TextUtils.isEmpty(value)
                ? new ArraySet<>() : new ArraySet<>(Arrays.asList(value.split(",")));
    }

    /** Stores the user's choice for an app in both keys at once. */
    public static void setExplicit(ContentResolver resolver, String pkg, boolean enabled) {
        final Set<String> on = parseApps(Settings.Secure.getString(resolver, KEY_APPS));
        final Set<String> off = parseApps(Settings.Secure.getString(resolver, KEY_APPS_DISABLED));
        if (enabled) {
            on.add(pkg);
            off.remove(pkg);
        } else {
            off.add(pkg);
            on.remove(pkg);
        }
        Settings.Secure.putString(resolver, KEY_APPS, formatApps(on));
        Settings.Secure.putString(resolver, KEY_APPS_DISABLED, formatApps(off));
    }

    public static String formatApps(Set<String> apps) {
        return String.join(",", apps);
    }
}

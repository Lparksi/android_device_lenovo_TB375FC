/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.device.display;

/**
 * Whether an official Lenovo pen is paired, i.e. the touch controller's pen mode is on, handed
 * from PenService to DisplayPolicyService.
 *
 * The NVT controller does not report the active pen at all at 144 Hz, so a cap that waits for
 * stylus MotionEvents never engages there. The pen draws through the controller whether or not
 * its Bluetooth link is up (it drops when the pen sleeps or Bluetooth is off), so pairing is the
 * only pen signal that neither depends on the touch scan nor misses a pen that is drawing. Both
 * services run in this process; the last value is kept so the order they start in does not
 * matter.
 */
public final class PenPairingState {
    /** Receives the new pairing state. */
    interface Listener {
        void onPenPairingChanged(boolean paired);
    }

    private static boolean sPaired;
    private static Listener sListener;

    private PenPairingState() {
    }

    /** Sets whether at least one Lenovo pen is paired. */
    public static void set(boolean paired) {
        final Listener listener;
        synchronized (PenPairingState.class) {
            if (paired == sPaired) {
                return;
            }
            sPaired = paired;
            listener = sListener;
        }
        if (listener != null) {
            listener.onPenPairingChanged(paired);
        }
    }

    /** Registers the single listener (or clears it with null) and returns the current state. */
    static synchronized boolean setListener(Listener listener) {
        sListener = listener;
        return sPaired;
    }
}

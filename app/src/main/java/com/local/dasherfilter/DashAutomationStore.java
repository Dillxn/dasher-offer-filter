package com.local.dasherfilter;

import android.content.Context;

/**
 * The user's own choice for dash flow automation (0.6.84; the owner, 16 December 2026: "i want ultimately us to
 * iterate toward a streamlined automated dash process where messaging a customer is just a step in the flow ... the
 * dash process automation part should be toggle able in settings"). Off unless turned on in Settings, kept locally
 * (prefs "dash_automation", key "enabled"), and never sent anywhere.
 *
 * <p>Its one step so far: after the picked-up message (the customer message card's "On the way" stage) is sent or
 * skipped, Offer Filter taps Dasher's Directions on the delivery screen and keeps GPS directions open, tapping
 * Directions again (a few times at most) when Dasher drops back to the delivery screen. It needs customer delivery
 * messages on, since that card's tap starts it; the user's touch, an offer or its deadline ends it, and it never
 * presses Back.
 */
final class DashAutomationStore {
    private static final String PREFS = "dash_automation";
    private static final String ENABLED = "enabled";

    private DashAutomationStore() {}

    static boolean enabled(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, false);
    }

    static void setEnabled(Context context, boolean on) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, on).apply();
    }
}

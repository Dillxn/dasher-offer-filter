package com.local.dasherfilter;

import android.content.Context;

/**
 * The user's own choice for dash flow automation (0.6.84; the owner, 16 December 2026: "i want ultimately us to
 * iterate toward a streamlined automated dash process where messaging a customer is just a step in the flow ... the
 * dash process automation part should be toggle able in settings"). Off unless turned on in Settings, kept locally
 * (prefs "dash_automation", key "enabled"), and never sent anywhere.
 *
 * <p>From 0.6.87 (the owner, 17 December 2026: "let's just go ahead and assume some default messages will be sent if
 * auto steps is toggled on. so it should be gps aware") it runs a single delivery's steps end to end, sending the
 * default messages without a tap: after an accept, the hello (no name) and Dasher's GPS directions to the store; once
 * GPS places the driver at the store, out of the directions, Dasher's Arrived at store, then the arrived message (the
 * only one with the customer's first name); after the pickup, on-my-way and directions to the customer. The drop-off
 * stays the user's, and a stacked delivery's messages stay cards. It needs customer delivery messages on; the user's
 * touch, an offer, another app in front or a step's deadline ends a step, a message it cannot send waits on its card,
 * and it presses Back only to leave Dasher's own turn-by-turn directions at the store.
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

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
    /**
     * Whether the steps also send the default messages by themselves (0.6.92; the owner, 18 December 2026: "we also
     * need to separate automate dash steps from the messages feature. the same dash steps should be able to be
     * automated without automatically sending the messages. that should be a toggle within the automated dash steps
     * menu not vice versa"). On by default, as 0.6.87 to 0.6.91 behaved.
     */
    private static final String SEND_MESSAGES = "send_messages";

    /**
     * "Seal bag by social contract" (0.7.62): Dasher's Verify items answered with "Bag is sealed" by the app
     * ({@link SealBag}). Off unless turned on through its own confirmation; kept locally, and only acts while the
     * steps are on.
     */
    private static final String SEAL_BAG = "seal_bag";

    private DashAutomationStore() {}

    static boolean sealChosen(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SEAL_BAG, false);
    }

    static void setSealChosen(Context context, boolean on) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(SEAL_BAG, on).apply();
    }

    static boolean sealsBag(Context context) {
        return enabled(context) && sealChosen(context);
    }

    static boolean enabled(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, false);
    }

    static boolean sendsMessages(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SEND_MESSAGES, true);
    }

    static void setSendsMessages(Context context, boolean on) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(SEND_MESSAGES, on).apply();
    }

    /** Whether the steps send messages now: automation on with its Send messages switch on. */
    static boolean autoSends(Context context) {
        return enabled(context) && sendsMessages(context);
    }

    static void setEnabled(Context context, boolean on) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, on).apply();
    }
}

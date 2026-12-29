package com.local.dasherfilter;

import android.content.Context;
import android.os.PowerManager;

/**
 * Whether a verified automatic update still waits for the dash. It waits while a dash has not been seen to end
 * ({@link Dashing#awaitingEnd}): installing closes Offer Filter, and its half of a split screen beside Dasher with it.
 * But a dash whose end was never seen (Dasher killed, a reboot, an end screen read while screen reading was down)
 * would hold every update for good, and a beta lives on its fixes. So the hold has a ceiling: after
 * {@link #CEILING_MS} with no sign of a dash at all (no offer, no waiting or delivery screen since, nothing of a dash
 * on, no route stored, no offer tracked), while Dasher is not in front and the screen is off, the held update may
 * install. The screen off is what says Dasher is not in front (nothing is, with the screen off), the screen reader's
 * own view included when it is connected; the quiet is measured on the boot's own clock while the last sighting was in
 * this boot ({@link Dashing#quietFor}), so a wall clock set forward cannot reach the ceiling early. Only the wait ends:
 * the fresh feed and every check of the APK still run, and the reason is logged. A pause, thirty quiet minutes or a
 * stopped service alone still never end it. Since 0.7.53 it also lets go between orders ({@link #betweenOrders}).
 * Pure decision; nothing is stored here.
 */
final class UpdateHold {
    /** How long nothing of a dash may be seen before an unended dash stops holding an automatic update back. */
    static final long CEILING_MS = 8 * 60 * 60_000L;

    /**
     * The same for an update that shows the notice you accepted (0.7.95): the half hour after which a quiet dash counts as
     * over everywhere else ({@link Dashing#on}). It filters again within seconds, so a dash still on loses little.
     */
    static final long QUIET_MS = Dashing.WINDOW_MS;

    /** Whether an automatic installation waits for the dash now. */
    static boolean holds(Context context) {
        return Dashing.awaitingEnd(context) && !betweenOrders(context) && ceilingReached(context) == null;
    }

    /**
     * Mid-dash, whether an update may install now (0.7.53; the owner, Christmas Eve 2026: "make sure that offer filter is
     * updating as these fixes are being pushed, even mid-dash"): Dasher shows its wait for offers, with no offer, no
     * order and nothing of the app's own under way. Screen reading was back 2 to 12 seconds after an update in the
     * owner's reports. Never an update whose first-run notice is new: until you accept it nothing would be filtered.
     */
    static boolean betweenOrders(Context context) {
        return Updater.sameNotice() && OfferFilterService.betweenOrders()
                && !OfferNotificationService.hasActiveOffer() && ActiveRouteStore.load(context) == null;
    }

    /**
     * Why an unended dash no longer holds an automatic update back ("nothing of a dash seen for 45 min, …"), or null
     * while it still does. Every condition must hold; anything unknown keeps the hold.
     */
    static String ceilingReached(Context context) {
        if (ActiveRouteStore.load(context) != null || OfferNotificationService.hasActiveOffer()) return null;
        // Dasher's home with its Dash button, read since the dash was last seen: that dash is over (0.7.95).
        if (Dashing.homeShown()) return "Dasher shows its home before a dash";
        boolean same = Updater.sameNotice();
        long quiet = Dashing.quietFor(context);
        // Never seen while a dash is open, or a clock moved back: no basis for a ceiling.
        if (quiet < (same ? QUIET_MS : CEILING_MS)) return null;
        if (Dashing.on(context) || OfferFilterService.isDasherForeground()) return null;
        // With the screen on, only the connected screen reader can say that Dasher is not in front.
        if (screenMayBeOn(context) && !(same && OfferFilterService.isConnected())) return null;
        return "nothing of a dash seen for " + quiet / 60_000L + " min (no offer, waiting or delivery screen), "
                + "Dasher not in front";
    }

    /** The screen is on, or Android cannot say: either keeps the hold. */
    private static boolean screenMayBeOn(Context context) {
        try {
            PowerManager power = context.getSystemService(PowerManager.class);
            return power == null || power.isInteractive();
        } catch (RuntimeException unknown) {
            return true;
        }
    }

    private UpdateHold() {}
}

package com.local.dasherfilter;

import java.util.List;

/**
 * What one read of Dasher's screen shows: the app's one reading of it (0.7.0, phase 1 of the owner's "one holistic,
 * deterministic, pure, functional, data driven, well architected simple app", 18 December 2026). Pure: the labels
 * alone decide, the same way every time, and nothing is kept.
 *
 * <p>Before, two readings disagreed: the offer history judged "a delivery" by its own words ({@link
 * AcceptedOfferTracker#isDeliveryScreen} and {@link DasherScene}'s route markers) while Automate dash steps and
 * customer messages read the pickup, at-store and drop-off screens with theirs ({@link CustomerMessages}). A pickup
 * screen worded "Pick up from …", "Arrived at store" or "Pickup instructions" was a delivery to one and an unknown
 * screen to the other: the owner's accepts went uncounted ("Dasher's next screen was neither a delivery nor the wait
 * for offers") while the steps followed the same delivery to the store. Now {@link #onDelivery} is the one answer, and
 * {@link DasherScene#showsRoute} is it.
 *
 * <p>{@link #kind} names the screen for the log and the reports, in a fixed order; {@link #onDelivery} is decided on
 * its own, from every sign of a delivery on the screen, so a chat drawn over the delivery screen still shows the
 * delivery under it.
 */
final class DasherScreen {
    /** What the screen is, first match in this order. */
    enum Kind {
        /** Dasher's headline for a new offer ("New Delivery!", "New Order: …"). */
        OFFER,
        /** "End your current dash?". */
        END_DASH_QUESTION,
        /** A chat with a customer, or Dasher's inbox. */
        CHAT,
        /** At the store: Dasher's post-arrival pickup steps. */
        AT_STORE,
        /** The pickup leg: on the way to the store, or its Arrived at store still to tap. */
        PICKUP,
        /** The drop-off leg: on the way to the customer, or at their door. */
        DROPOFF,
        /** A delivery's own steps or route markers, of no one leg. */
        DELIVERY,
        /** Turn-by-turn directions alone (to a store, a customer or a zone alike). */
        DIRECTIONS,
        /** The dash is over, or Dasher's home before a dash. */
        DASH_OVER,
        /** The wait for offers. */
        WAITING,
        /** Nothing recognised, or nothing read. */
        UNKNOWN
    }

    final Kind kind;
    /** Whether the screen shows a delivery under way, whatever else is drawn over it. */
    final boolean onDelivery;

    private DasherScreen(Kind kind, boolean onDelivery) {
        this.kind = kind;
        this.onDelivery = onDelivery;
    }

    /** The one reading of a screen's labels. */
    static DasherScreen read(List<String> labels) {
        if (labels == null || labels.isEmpty()) return new DasherScreen(Kind.UNKNOWN, false);
        boolean delivery = onDelivery(labels);
        return new DasherScreen(kindOf(labels, delivery), delivery);
    }

    /**
     * Whether the screen shows a delivery under way: Dasher's progress steps and route markers, its pickup leg (on
     * the way to the store, or at it), or its drop-off leg. Every part of the app asks this one question.
     */
    static boolean onDelivery(List<String> labels) {
        if (labels == null || labels.isEmpty()) return false;
        return DasherScene.showsRouteMarkers(labels) || CustomerMessages.isPickupScreen(labels)
                || CustomerMessages.isDropoffScreenContext(labels);
    }

    private static Kind kindOf(List<String> labels, boolean delivery) {
        if (DasherScene.showsNewOffer(labels)) return Kind.OFFER;
        if (DasherScene.showsEndDashQuestion(labels)) return Kind.END_DASH_QUESTION;
        if (CustomerMessageSender.isChatOrInboxScreen(labels)) return Kind.CHAT;
        if (CustomerMessages.isAtStoreScreen(labels)) return Kind.AT_STORE;
        if (CustomerMessages.isPickupScreen(labels)) return Kind.PICKUP;
        if (CustomerMessages.isDropoffScreenContext(labels)) return Kind.DROPOFF;
        if (delivery) return Kind.DELIVERY;
        if (DasherScene.showsNavigation(labels) || CustomerMessageSender.isInAppNavScreen(labels)) {
            return Kind.DIRECTIONS;
        }
        if (OfferEvidence.isDashOver(labels) || OfferEvidence.isPreDashHome(labels)) return Kind.DASH_OVER;
        if (DasherScene.showsWaiting(labels)) return Kind.WAITING;
        return Kind.UNKNOWN;
    }
}

package com.local.dasherfilter;

/**
 * Whether Automate dash steps may act now, and how a step's message is routed, or why not (0.7.5, phase 3 of the
 * owner's "one holistic, deterministic, pure, functional, data driven, well architected simple app", 18 December 2026;
 * "yes go ahead with phase 3", 19 December 2026). Pure: a {@link Situation} in, a {@link Gate} or {@link Route} out, the
 * same every time, with nothing kept and nothing done.
 *
 * <p>Before, these guards were spread over {@code OfferFilterService.maybeAutoStep}, {@code dashFlowCheck} and the
 * arrival watch, each with its own subset, and a step that did not run left no word of why. Now every reason is one
 * fixed phrase here, the service logs it when it changes, and the safety rules are checks in one place: your touch
 * and your own use of Dasher win (the owner's dash of 19 December 2026: the arrived message began a second after he
 * came back from the customer's chat he had opened himself), no step acts over an offer, a question, a decline,
 * another of Dasher's screens or its directions while you drive, and a message goes by itself only into a chat that
 * can be checked to be its customer's.
 */
final class DashDecision {
    /** How long after your own tap on Dasher no step starts (you are using it). */
    static final long USER_QUIET_MS = 3_000L;
    /** How long after you opened a customer's chat yourself an automatic message is left to its card. */
    static final long USER_CHAT_MS = 120_000L;

    /** How long the arrived message waits for a name before its card shows too; it still goes once named (0.7.11). */
    static final long ARRIVED_NAME_CARD_MS = 5_000L;
    /** How long "On my way" waits for a name before its card and the directions come instead (0.7.11). */
    static final long ON_THE_WAY_NAME_MS = 10_000L;

    private DashDecision() {
    }

    /**
     * Whether {@code stage}'s message, due with no customer name on screen for {@code waitedMs}, still waits for one:
     * the arrived message as long as it is due, "On my way" {@link #ON_THE_WAY_NAME_MS} (its directions wait with it).
     */
    static boolean awaitsName(CustomerMessages.Stage stage, long waitedMs) {
        return stage == CustomerMessages.Stage.ARRIVED
                || (stage == CustomerMessages.Stage.ON_THE_WAY && waitedMs < ON_THE_WAY_NAME_MS);
    }

    /** What the gate lets happen now. */
    enum Verdict {
        /** Nothing: the automation is not running for this delivery (not logged). */
        OFF,
        /** A step held while the screen was off is past its time: drop it, then decide again. */
        DROP_HELD,
        /** A step held while the screen was off waits for you to leave the phone alone; it goes first. */
        HELD,
        /** Wait, for {@link Gate#why}, and look again on the next check. */
        WAIT,
        /** The next step may run. */
        GO,
        /** The next step may run over Dasher's directions: you are parked, right after the accept or the pickup. */
        GO_OVER_DIRECTIONS
    }

    /** Everything the gate looks at, read once by the service; immutable. */
    static final class Situation {
        final long now;
        /** Automate dash steps on, consent given, a delivery tracked. */
        final boolean ready;
        /** A send, an arrival step or a directions step is under way. */
        final boolean busy;
        final boolean offerOnScreen;
        final boolean question;
        final boolean declining;
        final boolean phoneReadable;
        /** Another of Dasher's activities opened since its delivery screen was last read. */
        final boolean otherActivity;
        /** A step the screen going off held, and whether it is past its time. */
        final boolean held;
        final boolean heldExpired;
        /** Dasher's delivery screen (or its directions over one) is in front. */
        final boolean onRoute;
        /** Dasher's turn-by-turn directions are up. */
        final boolean onDirections;
        /** A message step is due that may go over the directions (hello just after the accept, on my way). */
        final boolean dueOverDirections;
        /** GPS shows you parked. */
        final boolean parked;
        /** A chat, an inbox, a new offer or a decline's confirmation is in front. */
        final boolean chatOrOfferShown;
        /** When you last tapped Dasher yourself (uptime), or -1. */
        final long userTapAt;

        Situation(long now, boolean ready, boolean busy, boolean offerOnScreen, boolean question, boolean declining,
                  boolean phoneReadable, boolean otherActivity, boolean held, boolean heldExpired, boolean onRoute,
                  boolean onDirections, boolean dueOverDirections, boolean parked, boolean chatOrOfferShown,
                  long userTapAt) {
            this.now = now;
            this.ready = ready;
            this.busy = busy;
            this.offerOnScreen = offerOnScreen;
            this.question = question;
            this.declining = declining;
            this.phoneReadable = phoneReadable;
            this.otherActivity = otherActivity;
            this.held = held;
            this.heldExpired = heldExpired;
            this.onRoute = onRoute;
            this.onDirections = onDirections;
            this.dueOverDirections = dueOverDirections;
            this.parked = parked;
            this.chatOrOfferShown = chatOrOfferShown;
            this.userTapAt = userTapAt;
        }

        /** You tapped Dasher yourself less than {@link #USER_QUIET_MS} ago. */
        boolean userActive() {
            return userTapAt >= 0 && now >= userTapAt && now - userTapAt < USER_QUIET_MS;
        }
    }

    /** The gate's answer: a verdict, why in fixed words, and whether the hello waits only for the directions. */
    static final class Gate {
        final Verdict verdict;
        final String why;
        /** The directions alone keep a due hello waiting (the tracker notes it once). */
        final boolean helloBlockedByDirections;

        private Gate(Verdict verdict, String why, boolean helloBlockedByDirections) {
            this.verdict = verdict;
            this.why = why;
            this.helloBlockedByDirections = helloBlockedByDirections;
        }

        static Gate of(Verdict verdict, String why) {
            return new Gate(verdict, why, false);
        }

        boolean goes() {
            return verdict == Verdict.GO || verdict == Verdict.GO_OVER_DIRECTIONS;
        }
    }

    /**
     * Whether the next message or directions step may run, in this order: the automation running at all; another of
     * Dasher's screens over the delivery; a step held while the screen was off; one under way; an offer, a question
     * or a decline; the phone not readable; a chat, an offer or a confirmation in front; your own use of Dasher; the
     * delivery screen not in front; Dasher's directions up (unless parked right after the accept or the pickup).
     */
    static Gate gate(Situation s) {
        if (!s.ready) return Gate.of(Verdict.OFF, "");
        if (!s.busy && s.otherActivity) {
            return Gate.of(Verdict.WAIT, "another of Dasher's screens is over the delivery");
        }
        if (s.held) {
            if (s.heldExpired) return Gate.of(Verdict.DROP_HELD, "a step held while the screen was off ran out of time");
            return Gate.of(Verdict.HELD, "a step held while the screen was off waits for you to leave the phone alone");
        }
        if (s.busy) return Gate.of(Verdict.WAIT, "a step is under way");
        if (s.offerOnScreen) return Gate.of(Verdict.WAIT, "an offer is on screen");
        if (s.question) return Gate.of(Verdict.WAIT, "Dasher is asking a question");
        if (s.declining) return Gate.of(Verdict.WAIT, "an offer is being declined");
        if (!s.phoneReadable) return Gate.of(Verdict.WAIT, "the phone is locked or its screen is off");
        if (s.chatOrOfferShown) return Gate.of(Verdict.WAIT, "a chat, an offer or a confirmation is in front");
        if (s.userActive()) return Gate.of(Verdict.WAIT, "you are using Dasher (your tap under 3 s ago)");
        if (s.onDirections) {
            if (s.dueOverDirections && s.parked) {
                return Gate.of(Verdict.GO_OVER_DIRECTIONS, "parked by GPS with Dasher's directions up");
            }
            return new Gate(Verdict.WAIT, s.dueOverDirections ? "Dasher's directions are up and GPS does not show you "
                    + "parked" : "Dasher's directions are up (you are driving)", s.onRoute);
        }
        if (!s.onRoute) return Gate.of(Verdict.WAIT, "Dasher's delivery screen is not in front");
        return Gate.of(Verdict.GO, "");
    }

    /**
     * Whether the arrival step may start now, GPS or Dasher's directions placing you at the store: the gate's rules
     * that are not about messages (it leaves the directions itself, so they never hold it).
     */
    static Gate arrivalGate(Situation s) {
        if (!s.ready) return Gate.of(Verdict.OFF, "");
        if (s.busy) return Gate.of(Verdict.WAIT, "a step is under way");
        if (s.otherActivity) return Gate.of(Verdict.WAIT, "another of Dasher's screens is over the delivery");
        if (s.offerOnScreen) return Gate.of(Verdict.WAIT, "an offer is on screen");
        if (s.question) return Gate.of(Verdict.WAIT, "Dasher is asking a question");
        if (s.declining) return Gate.of(Verdict.WAIT, "an offer is being declined");
        if (!s.phoneReadable) return Gate.of(Verdict.WAIT, "the phone is locked or its screen is off");
        if (s.userActive()) return Gate.of(Verdict.WAIT, "you are using Dasher (your tap under 3 s ago)");
        return Gate.of(Verdict.GO, "");
    }

    /** How a step's message goes. */
    enum RouteKind {
        /** Into the chat whose title names {@link Route#recipient}. */
        NAMED,
        /** With no name to check: through the delivery's own Customer row(s), {@link Route#rows} of them. */
        NAMELESS,
        /** Not by itself: its card shows, for {@link Route#why}. */
        CARD,
        /** Not yet (0.7.11): Dasher's screen has not drawn the customer's name; looked at again. */
        WAIT_NAME
    }

    /** A step's message routing. */
    static final class Route {
        final RouteKind kind;
        final String recipient;
        final int rows;
        final boolean addOn;
        final String why;

        private Route(RouteKind kind, String recipient, int rows, boolean addOn, String why) {
            this.kind = kind;
            this.recipient = recipient;
            this.rows = rows;
            this.addOn = addOn;
            this.why = why;
        }
    }

    /**
     * How the step's message goes, from the recipient its prompt names (or the delivery screen's one customer), what
     * the screen in front shows, and your own use of the chat.
     *
     * @param recipient the customer the message is for, "" for none
     * @param onScreen the one customer the delivery screen names, "" for none
     * @param stacked a stacked delivery
     * @param addOn an add-on at the store, named on the at-store screen beside others
     * @param hiddenRows how many customer rows show Dasher's word "Customer" in place of a name
     * @param namelessHello the hello may go with no name (a single delivery naming no one, or hiding its name)
     * @param stackHello the hello may go into each of a stacked delivery's hidden Customer rows
     * @param maxStackRows at most this many rows
     * @param userChatAt when you last opened a customer's chat yourself (uptime), or -1
     */
    static Route route(long now, String recipient, String onScreen, boolean stacked, boolean addOn, int hiddenRows,
                       boolean namelessHello, boolean stackHello, int maxStackRows, long userChatAt,
                       boolean awaitName) {
        if (userChatAt >= 0 && now >= userChatAt && now - userChatAt < USER_CHAT_MS) {
            return new Route(RouteKind.CARD, recipient, 0, false, "you opened the customer's chat yourself under 2 "
                    + "minutes ago");
        }
        boolean stale = !recipient.isEmpty() && !addOn && (stacked ? !onScreen.equalsIgnoreCase(recipient)
                : !onScreen.isEmpty() && !onScreen.equalsIgnoreCase(recipient));
        if (recipient.isEmpty() && !stale && (namelessHello || stackHello)) {
            int rows = stackHello ? Math.min(hiddenRows, maxStackRows) : 1;
            return new Route(RouteKind.NAMELESS, "", Math.max(1, rows), false, "");
        }
        if (stale) {
            return new Route(RouteKind.CARD, recipient, 0, false, stacked && onScreen.isEmpty()
                    ? "a stacked delivery's screen naming no one customer" : "the customer changed");
        }
        if (recipient.isEmpty() && awaitName) {
            return new Route(RouteKind.WAIT_NAME, "", 0, false, "Dasher's screen shows no customer name yet");
        }
        if (recipient.isEmpty()) {
            return new Route(RouteKind.CARD, "", 0, false, "no customer name shown to check the chat against");
        }
        return new Route(RouteKind.NAMED, recipient, 0, addOn, "");
    }
}

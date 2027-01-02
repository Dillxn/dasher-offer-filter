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
    /** A chat you opened this long before a step was due may still have been about it. */
    static final long CHAT_BEFORE_STEP_MS = 5_000L;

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

        /** The same, were nothing held: the seal bag does not wait for a held message (0.8.14). */
        Situation withoutHeld() {
            return new Situation(now, ready, busy, offerOnScreen, question, declining, phoneReadable, otherActivity, false, false,
                    onRoute, onDirections, dueOverDirections, parked, chatOrOfferShown, userTapAt);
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
        /** Your last tap alone holds a step on the delivery screen (0.7.56). */
        boolean userOnly;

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
    /**
     * Whether the reply to a thank-you may open the customer's chat (0.7.45): as any step from the delivery screen, or
     * from Dasher's wait for offers after the drop-off. It never leaves directions, parked or not: it can wait.
     */
    static Gate thanksGate(Situation s, boolean waitingForOffers) {
        Gate gate = gate(s);
        if (gate.verdict == Verdict.GO_OVER_DIRECTIONS) return Gate.of(Verdict.WAIT, "Dasher's directions are up");
        boolean onlyNoRoute = gate.verdict == Verdict.WAIT && !s.busy && !s.otherActivity && !s.held && !s.offerOnScreen
                && !s.question && !s.declining && s.phoneReadable && !s.chatOrOfferShown && !s.userActive()
                && !s.onDirections && !s.onRoute;
        return onlyNoRoute && waitingForOffers ? Gate.of(Verdict.GO, "") : gate;
    }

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
        if (s.userActive()) {
            Gate yours = Gate.of(Verdict.WAIT, "you are using Dasher (your tap under 3 s ago)");
            yours.userOnly = s.onRoute && !s.onDirections;
            return yours;
        }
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

    /** Whose name the delivery screen in front shows alone. */
    enum OnScreen { NONE, SAME, OTHER }

    /** What {@link #route} looks at (0.7.13: flags alone, no name, so a report can carry it and replay it). */
    static final class RouteFacts {
        /** How long ago you opened a customer's chat yourself, or -1. */
        final long userChatAge;
        /** Whether the message has a recipient, and whom the delivery screen names alone. */
        final boolean named;
        final OnScreen onScreen;
        final boolean stacked;
        /** An add-on at the store, named on its at-store screen beside the others. */
        final boolean addOn;
        final int hiddenRows;
        final boolean namelessHello;
        final boolean stackHello;
        final int maxStackRows;
        final boolean awaitName;

        /** A stack picked up at one store, shown on its pickup screen, which names no one (0.7.37). */
        boolean oneStore;

        RouteFacts(long userChatAge, boolean named, OnScreen onScreen, boolean stacked, boolean addOn, int hiddenRows,
                   boolean namelessHello, boolean stackHello, int maxStackRows, boolean awaitName) {
            this.userChatAge = userChatAge;
            this.named = named;
            this.onScreen = onScreen;
            this.stacked = stacked;
            this.addOn = addOn;
            this.hiddenRows = hiddenRows;
            this.namelessHello = namelessHello;
            this.stackHello = stackHello;
            this.maxStackRows = maxStackRows;
            this.awaitName = awaitName;
        }
    }

    /** A step's message routing. */
    static final class Route {
        final RouteKind kind;
        final int rows;
        final String why;

        private Route(RouteKind kind, int rows, String why) {
            this.kind = kind;
            this.rows = rows;
            this.why = why;
        }
    }

    /**
     * How the step's message goes, from whether its prompt has a recipient, whom the screen in front names, and your
     * own use of the chat.
     */
    static Route route(RouteFacts f) {
        if (f.userChatAge >= 0 && f.userChatAge < USER_CHAT_MS) {
            return new Route(RouteKind.CARD, 0, "you opened the customer's chat yourself under 2 minutes ago");
        }
        boolean stale = f.named && !f.addOn && (f.stacked
                ? f.onScreen != OnScreen.SAME && !(f.oneStore && f.onScreen == OnScreen.NONE)
                : f.onScreen == OnScreen.OTHER);
        if (!f.named && (f.namelessHello || f.stackHello)) {
            int rows = f.stackHello ? Math.min(f.hiddenRows, f.maxStackRows) : 1;
            return new Route(RouteKind.NAMELESS, Math.max(1, rows), "");
        }
        if (stale) {
            return new Route(RouteKind.CARD, 0, f.stacked && f.onScreen == OnScreen.NONE
                    ? "a stacked delivery's screen naming no one customer" : "the customer changed");
        }
        if (!f.named && f.awaitName) {
            return new Route(RouteKind.WAIT_NAME, 0, "Dasher's screen shows no customer name yet");
        }
        if (!f.named) return new Route(RouteKind.CARD, 0, "no customer name shown to check the chat against");
        return new Route(RouteKind.NAMED, 0, "");
    }

    // ---- Nothing due, and still not where the delivery should be (0.7.18) ----

    /** How long Dasher's delivery screen stands with nothing under way, and no tap of yours, before it is a stall. */
    static final long STALL_QUIET_MS = 4_000L;
    /** Between two tries at the same leg, and how many. */
    static final long STALL_AGAIN_MS = 10_000L;
    static final int STALL_TRIES = 3;
    static final long STUCK_AGAIN_MS = 60_000L;
    /** Driving, not rolling up to a door or creeping in a queue (0.8.1): about 13 mph, by GPS. */
    static final int DRIVING_MPS = 6;

    // ---- A message that failed is still owed (0.7.41) ----

    /** How long after each failure on an unchanged screen the message is tried again; its length is the most tries. */
    private static final long[] AGAIN_AFTER_MS = {2_500L, 3_500L, 10_000L, 20_000L, 40_000L, 60_000L};
    /** On a screen that changed since: soon, but never while it is still settling. */
    static final long AGAIN_CHANGED_MS = 2_500L;
    /** The hello and "on my way" are followed by directions, which end their moment: held back for this many tries. */
    static final int AGAIN_BEFORE_DIRECTIONS = 2;

    enum Again { OVER, WAIT, WAIT_HOLDING_DIRECTIONS, NOW }

    /**
     * What becomes of a message that failed (the owner: "the auto dash flow should recover robustly"): tried again while
     * the delivery is where it is true and it is neither sent nor skipped. {@code tries}: so far; {@code age}: since it
     * failed or your last tap; {@code onlyChanged}: this screen can never send it, another may.
     */
    static Again again(Delivery d, CustomerMessages.Stage stage, int tries, long age, boolean changed,
                       boolean onlyChanged) {
        if (stage == null || !d.active || !d.automating || d.manual || tries >= AGAIN_AFTER_MS.length) return Again.OVER;
        boolean here;
        switch (stage) {
            case GREETING:
                here = !d.leftPickup && !d.atStore && !d.gpsAtStore && !d.hello.settled();
                break;
            case ARRIVED:
                here = !d.leftPickup && d.atStore && !d.confirmed && !d.arrived.settled();
                break;
            case WAITING_UPDATE:
                here = !d.leftPickup && d.atStore && !d.handover && !d.waiting.settled();
                break;
            case ON_THE_WAY:
                here = d.leftPickup && !d.onTheWay.settled() && !d.onTheWayPassed();
                break;
            default:
                here = false;
        }
        if (!here) return Again.OVER;
        if (changed ? age >= AGAIN_CHANGED_MS : !onlyChanged && age >= AGAIN_AFTER_MS[tries]) return Again.NOW;
        return stage != CustomerMessages.Stage.ARRIVED && stage != CustomerMessages.Stage.WAITING_UPDATE
                && !onlyChanged && tries < AGAIN_BEFORE_DIRECTIONS
                ? Again.WAIT_HOLDING_DIRECTIONS : Again.WAIT;
    }
    static final int NEAR_STORE_METERS = 150;
    static final int BY_STORE_METERS = 100;
    static final long ARRIVED_BY_GPS_WITHIN_MS = 10 * 60_000L;

    /** What moves a delivery on when no step is due. */
    enum Move {
        /** Nothing: it is where it should be, or it is too soon to tell. */
        NONE,
        /** The hello that failed is tried once more. */
        HELLO_AGAIN,
        /** Directions, which this leg never had up. */
        DIRECTIONS,
        /** Every try was used: you are told, and the report says so. */
        STUCK,
        /** The next step in Dasher is yours: confirming the pickup, or the drop-off. */
        YOURS
    }

    /**
     * The delivery's next move when no step is due (0.7.18; the owner: "I keep sitting at screens waiting for it to
     * move forward in the app process and it does not"): each step ran once and was then done, also when it failed.
     * This asks instead whether the leg under way is where it should be. {@code quietFor}: since the last step ended
     * and your last tap; {@code triedAgo}: since the last try at this leg, or -1; {@code offersDirections}: Dasher's
     * delivery screen is what shows, with its Directions.
     */
    static Move move(Delivery d, long quietFor, boolean directionsSeen, boolean helloAgain, int tries, long triedAgo,
                     boolean offersDirections) {
        if (!d.active || !d.automating || d.manual || d.newOrder || d.stage == null) return Move.NONE;
        if (quietFor < STALL_QUIET_MS || (d.stageAge >= 0 && d.stageAge < STALL_QUIET_MS)) return Move.NONE;
        // Directions were up in this leg, then closed (a look at Current dash closes them), and you drive on without
        // them (0.8.1). A try you closed again within a minute was not wanted; three a leg at most.
        if (directionsSeen && offersDirections && drivingOn(d)) {
            return tries >= STALL_TRIES || (triedAgo >= 0 && triedAgo < STUCK_AGAIN_MS) ? Move.NONE : Move.DIRECTIONS;
        }
        if (d.atDoor() || d.stage == CustomerMessages.Stage.DROP_OFF) return Move.YOURS;
        if (d.atStore && !d.leftPickup) {
            return d.arrived.started || d.arrived.settled() ? Move.YOURS : Move.NONE;
        }
        // At the store already: the arrival step's. With the same store's next order: nothing to open.
        if (!d.leftPickup && (d.gpsAtStore || d.sameStoreNext)) return Move.NONE;
        if (d.leftPickup && d.gpsNearCustomer) return Move.YOURS;
        if (d.leftPickup && d.stage != CustomerMessages.Stage.ON_THE_WAY) return Move.NONE;
        if (directionsSeen) return Move.NONE;
        if (!d.leftPickup && helloAgain && d.hello.started && !d.hello.settled()
                && d.helloAge <= CustomerMessages.AUTO_STEP_WITHIN_MS) {
            return Move.HELLO_AGAIN;
        }
        // Told once, then tried again a minute later (0.7.41): never given up for the rest of the drive.
        if (tries >= STALL_TRIES) return triedAgo >= STUCK_AGAIN_MS ? Move.DIRECTIONS : Move.STUCK;
        return triedAgo >= 0 && triedAgo < STALL_AGAIN_MS ? Move.NONE : Move.DIRECTIONS;
    }

    /** How long the delivery screen stands at the store, untouched, before directions closed there open again. */
    static final long REOPEN_AT_STORE_MS = 6_000L;

    /**
     * Picked up and still at the store, the directions to the customer closed with nothing touched since (0.8.14; 31
     * December 2026, 07:47 UTC, and 1 January 2027, 06:46 UTC: the owner opened them by hand; and at 07:18 UTC
     * 9 s after they closed, 130 m away, so since 0.8.15 after 6 s, not 20, and within 150 m, not 100). {@code quietFor}: since they
     * closed, the last step and your last touch. Anywhere else standing still, closed directions stay closed.
     */
    static boolean reopensAtStore(Delivery d, long quietFor) {
        return d.active && d.automating && !d.manual && !d.newOrder && d.leftPickup && !d.gpsNearCustomer
                && d.stage == CustomerMessages.Stage.ON_THE_WAY && !d.atDoor()
                && d.nearStore() && quietFor >= REOPEN_AT_STORE_MS;
    }

    /** On the way to the store or to the customer at driving speed, and not there yet (0.8.1). */
    private static boolean drivingOn(Delivery d) {
        if (d.metersPerSecond < DRIVING_MPS) return false;
        return d.leftPickup ? d.stage == CustomerMessages.Stage.ON_THE_WAY && !d.gpsNearCustomer
                : !d.atStore && !d.gpsAtStore && !d.sameStoreNext;
    }

    // ---- Which step is due (0.7.13; it was CustomerMessages.Tracker.autoStep's) ----

    /** What became of one message for the customer followed. */
    static final class Sent {
        final boolean started;
        final boolean sent;
        final boolean dismissed;

        Sent(boolean started, boolean sent, boolean dismissed) {
            this.started = started;
            this.sent = sent;
            this.dismissed = dismissed;
        }

        boolean settled() {
            return sent || dismissed;
        }
    }

    /** Where the delivery stands, as {@link #step} looks at it: flags and ages (ms; -1: never), never a name. */
    static final class Delivery {
        boolean active;
        boolean automating;
        /** You picked a message by hand. */
        boolean manual;
        /** An order accepted during this delivery has its customer named and not yet acknowledged. */
        boolean newOrder;
        CustomerMessages.Stage stage;
        long stageAge = -1;
        boolean leftPickup;
        boolean atStore;
        long atStoreAge = -1;
        boolean stacked;
        boolean named;
        boolean namesHidden;
        /** The arrived message went at this store visit already; orders accepted during this delivery. */
        boolean arrivedThisVisit;
        int acceptedDuring;
        boolean sameStoreNext;
        /** The last delivery screen read: Dasher's at-store one, its drop-off; its directions seen on the drive. */
        boolean screenAtStore;
        boolean screenAtDropoff;
        boolean driveSeen;
        /** The customer before this one has just been dropped off: this one's own drive starts here (0.7.37). */
        boolean nextDrop;
        /** Every order of this delivery comes from the one store of the offer accepted (0.7.39). */
        boolean oneStore;
        Sent hello = new Sent(false, false, false);
        Sent arrived = new Sent(false, false, false);
        Sent onTheWay = new Sent(false, false, false);
        /** The store-wait update (0.7.62): its marks, its switch, whether one went at this store visit. */
        Sent waiting = new Sent(false, false, false);
        boolean waitOn;
        boolean waitedThisVisit;
        /** Since the last message of this delivery; -1: none known. */
        long sinceSent = -1;
        /** Dasher's pickup steps are open or you started them: the order is being handed over, the wait is over. */
        boolean handover;
        /** Confirm pickup was tapped for this pickup (0.7.74): you have the food, and leave the store. */
        boolean confirmed;
        long helloAge = -1;
        long onTheWayAge = -1;
        /** The switches: the acknowledgement, the arrived message, On my way, and sending by itself. */
        boolean acknowledge;
        boolean greeting;
        boolean onTheWayOn;
        boolean autoSend;
        /** GPS: parked at the store, near the customer, well along the drive. */
        boolean gpsAtStore;
        boolean gpsNearCustomer;
        boolean gpsDriven;
        /** To the nearest 10 m and in whole m/s (-1: not known); the speed also decides {@link #drivingOn} (0.8.1). */
        int metersFromStore = -1;
        int metersPerSecond = -1;

        /**
         * Dasher's drop-off screen, and GPS does not still have you by the store (0.8.2): right after the pickup it showed
         * drop-off words 40 m from the store, and "on my way" and the directions were both left out for it.
         */
        boolean atDoor() {
            return screenAtDropoff && !(leftPickup && !gpsNearCustomer && metersFromStore >= 0
                    && metersFromStore <= BY_STORE_METERS);
        }

        /**
         * Within {@link #NEAR_STORE_METERS} of the store, whether standing or walking (0.7.22): a step at the counter
         * faster than parked left the arrived message out for good.
         */
        boolean nearStore() {
            return metersFromStore >= 0 && metersFromStore <= NEAR_STORE_METERS;
        }

        /** Whether "On my way" is past its moment (0.6.97). */
        boolean onTheWayPassed() {
            if (nextDrop) {
                return gpsNearCustomer || stageAge > CustomerMessages.ON_THE_WAY_WITHIN_MS || driveSeen
                        || atDoor();
            }
            return gpsNearCustomer || gpsDriven || onTheWayAge > CustomerMessages.ON_THE_WAY_WITHIN_MS || driveSeen
                    || atDoor();
        }

        /** Whether a message is due that may go over Dasher's directions while you are parked (0.7.1). */
        boolean dueOverDirections() {
            if (!active || !automating || manual) return false;
            if (stage == CustomerMessages.Stage.GREETING && !leftPickup && !atStore && !hello.started
                    && !hello.settled()) {
                return helloAge >= 0 && helloAge <= CustomerMessages.HELLO_OVER_DIRECTIONS_MS;
            }
            return stage == CustomerMessages.Stage.ON_THE_WAY && !onTheWay.started && !onTheWay.settled()
                    && !onTheWayPassed();
        }
    }

    /**
     * Whether the accept message is due or being sent, so one tap on Dasher's Directions waits for it (0.7.32): on the
     * way to the store, not settled, tried or given up, and not past {@link HelloCover#LONGEST_MS}.
     */
    static boolean helloHoldsDirections(Delivery d, boolean sending) {
        if (!d.active || !d.automating || d.manual || d.stage != CustomerMessages.Stage.GREETING) return false;
        if (!d.acknowledge || !d.autoSend || d.leftPickup || d.atStore || d.gpsAtStore || d.sameStoreNext) return false;
        if (d.hello.settled() || d.arrived.sent || (d.hello.started && !sending)) return false;
        return d.helloAge >= 0 && d.helloAge <= HelloCover.LONGEST_MS;
    }

    /** How long an order of several customers is given to show whose it is, before its directions open (0.7.39). */
    static final long STACK_NAMES_WITHIN_MS = 1_000L;

    private static boolean unnamedStack(Delivery d) {
        return d.stacked && !d.named && !d.namesHidden;
    }

    enum StepKind {
        /** Nothing is due now. */
        NONE,
        /** The message's moment has passed: it is marked started, so it never comes later. */
        LEFT_OUT,
        /** The stage's message, then directions when {@link Step#directions}. */
        MESSAGE,
        /** Directions alone. */
        DIRECTIONS,
        /** The acknowledgement of an order accepted during this delivery. */
        NEW_ORDER
    }

    /** The next step, with its note's key and fixed words when it is one worth telling ("" for none). */
    static final class Step {
        final StepKind kind;
        final CustomerMessages.Stage stage;
        final boolean directions;
        final String noteKey;
        final String note;

        private Step(StepKind kind, CustomerMessages.Stage stage, boolean directions, String noteKey, String note) {
            this.kind = kind;
            this.stage = stage;
            this.directions = directions;
            this.noteKey = noteKey;
            this.note = note;
        }

        private static final Step NOTHING = new Step(StepKind.NONE, null, false, "", "");

        private static Step skip(StepKind kind, CustomerMessages.Stage stage, String key, String note) {
            return new Step(kind, stage, false, key, note);
        }
    }

    /**
     * The delivery's next step. To the store: the hello, then directions. At it: the arrived message, a moment after
     * Dasher shows you there and within 3 minutes. Picked up: on-my-way, then directions, unless the drive is under
     * way. The drop-off is left to you.
     */
    static Step step(Delivery d) {
        if (!d.active || !d.automating || d.manual) return Step.NOTHING;
        if (d.newOrder && d.acknowledge && d.autoSend) {
            return new Step(StepKind.NEW_ORDER, CustomerMessages.Stage.GREETING, false, "", "");
        }
        if (d.stage == null || (d.stageAge >= 0
                && d.stageAge < CustomerMessages.autoSettleMs(d.stage, d.atStore))) return Step.NOTHING;
        if (d.stage == CustomerMessages.Stage.GREETING || d.stage == CustomerMessages.Stage.WAITING_UPDATE) {
            if (d.leftPickup) return Step.NOTHING;
            if (!d.atStore) return helloStep(d);
            Step arrived = arrivedStep(d);
            return arrived == Step.NOTHING && waitDue(d)
                    ? new Step(StepKind.MESSAGE, CustomerMessages.Stage.WAITING_UPDATE, false, "", "") : arrived;
        }
        return d.stage == CustomerMessages.Stage.ON_THE_WAY ? onTheWayStep(d) : Step.NOTHING;
    }

    /** GPS this far from the store, its accuracy aside: no screen's words place you at it (0.7.33). */
    static final double FAR_FROM_STORE_METERS = 500.0;
    /** So soon after an offer with no delivery under way, an at-store screen alone is not believed (0.7.33). */
    static final long FRESH_OFFER_MS = 3 * 60_000L;

    /**
     * Why Dasher's at-store screen is not believed, or "" (0.7.33; the owner, 22 December 2026: "it just sent an "at
     * restaurant" message right after I accepted, I'm at home"). A tap on Arrived at store settles it. Else the store's
     * own address must not be far from you, and with no address found, not right after the offer, nor later on a
     * delivery whose at-store screen was doubted before.
     *
     * @param metersAway from the store's address, the fix's accuracy aside; NaN when GPS or the address is not known
     */
    static String atStoreDoubt(boolean tappedArrived, double metersAway, long sinceFreshOffer, boolean doubtedBefore) {
        if (tappedArrived) return "";
        boolean fresh = sinceFreshOffer >= 0 && sinceFreshOffer < FRESH_OFFER_MS;
        if (!Double.isNaN(metersAway)) {
            // Nearer than that an address can be off, once you have had time to drive there.
            return metersAway > (fresh ? NEAR_STORE_METERS : FAR_FROM_STORE_METERS)
                    ? "GPS places you away from the store" : "";
        }
        if (fresh) {
            return "the offer was just accepted and nothing else places you there";
        }
        return doubtedBefore ? "nothing else places you there" : "";
    }

    /** Past this at one store, nothing says any more that you still wait there. */
    static final long WAITING_WITHIN_MS = 60 * 60_000L;
    /** Never right on the heels of another message, such as an arrived one that went late. */
    static final long WAITING_AFTER_MS = 3 * 60_000L;

    /**
     * Whether "still waiting" goes by itself (0.7.62; the owner, 25 December 2026: "it should behave like all the
     * others"): once a customer, after {@link CustomerMessages#WAIT_PROMPT_MS} at the store, while you are there and
     * before its pickup steps. Not while the arrived message is still being tried.
     */
    static boolean waitDue(Delivery d) {
        if (!d.waitOn || !d.autoSend || d.leftPickup || !d.atStore || d.handover) return false;
        if (d.waiting.started || d.waiting.settled()) return false;
        if (d.waitedThisVisit && !d.stacked && d.acceptedDuring == 0) return false;
        if (d.atStoreAge < CustomerMessages.WAIT_PROMPT_MS || d.atStoreAge > WAITING_WITHIN_MS) return false;
        if (d.sinceSent >= 0 && d.sinceSent < WAITING_AFTER_MS) return false;
        if (d.arrived.started && !d.arrived.settled() && d.atStoreAge < ARRIVED_BY_GPS_WITHIN_MS) return false;
        return d.gpsAtStore || (d.metersFromStore < 0 ? d.screenAtStore : d.nearStore());
    }

    private static Step arrivedStep(Delivery d) {
        CustomerMessages.Stage stage = CustomerMessages.Stage.ARRIVED;
        // The food is picked up (0.7.74; "I'm at the store" went 6 s after it, and "on my way" 7 s later).
        if (d.confirmed) return Step.NOTHING;
        // Whatever the screens said, never "I'm at the store" with GPS far from it (0.7.33).
        if (!d.gpsAtStore && d.metersFromStore > FAR_FROM_STORE_METERS && !d.arrived.started) return Step.NOTHING;
        if (d.arrived.started || d.arrived.settled() || !d.greeting || !d.autoSend) return Step.NOTHING;
        // One arrived message a store visit on a single order (0.7.1): a name a later screen seems to show is not a
        // second customer unless Dasher shows a stacked delivery or an order was accepted during this one.
        if (d.arrivedThisVisit && !d.stacked && d.acceptedDuring == 0) {
            return Step.skip(StepKind.LEFT_OUT, stage, "arrived-once", "arrived message: not sent, one already went at "
                    + "this store");
        }
        // While GPS still shows you at the store, "I'm at the store" stays true (0.7.18).
        if (d.atStoreAge > (d.gpsAtStore || d.nearStore() ? ARRIVED_BY_GPS_WITHIN_MS : CustomerMessages.ARRIVED_WITHIN_MS)) {
            return Step.skip(StepKind.LEFT_OUT, stage, "arrived-late", "arrived message: not sent, 3 minutes at the "
                    + "store passed first");
        }
        // Only on Dasher's at-store screen (0.6.88), once it has stood a moment.
        // Dasher's pickup steps show many screens (0.7.18): with GPS at the store, any of its delivery screens will do.
        // So does one Dasher already showed at the store and GPS near it, walking about (0.7.87): a shop order's message
        // waited 53 s for its shopper to stand still. Never on a screen to the customer.
        boolean about = d.atStore && d.nearStore() && !d.screenAtDropoff;
        if ((!d.screenAtStore && !d.gpsAtStore && !about) || (d.atStoreAge >= 0 && d.atStoreAge < CustomerMessages.ARRIVED_SETTLE_MS)) {
            return Step.NOTHING;
        }
        return new Step(StepKind.MESSAGE, stage, false, "", "");
    }

    private static Step helloStep(Delivery d) {
        CustomerMessages.Stage stage = CustomerMessages.Stage.GREETING;
        if (d.hello.started) return Step.NOTHING;
        if (d.helloAge > CustomerMessages.AUTO_STEP_WITHIN_MS) {
            return Step.skip(StepKind.NONE, stage, "hello-late", "hello: not sent, 3 minutes after the accept passed "
                    + "before a delivery screen with no directions up");
        }
        if (d.gpsAtStore) {
            return Step.skip(StepKind.NONE, stage, "hello-at-store", "hello: not sent, GPS placed you at the store "
                    + "first");
        }
        if (d.sameStoreNext) {
            return Step.skip(StepKind.NONE, stage, "hello-same-store", "hello: not sent, the same store's next order");
        }
        // A stacked delivery whose names Dasher hides gets the hello in each Customer row's chat (0.6.95).
        boolean message = d.acknowledge && d.autoSend && !d.hello.settled() && !d.arrived.sent;
        // One store's order for several customers (0.7.39): "on my way" is true for each, and its chat says whose it is.
        // Until then the first screen after the accept, naming no one yet, opened directions at once.
        if (message && unnamedStack(d) && !d.oneStore) {
            // From several stores too (0.7.43; the owner: "it missed every single message, that dash"): by this pickup's
            // own chat button, or to each customer Current dash lists.
            if (d.helloAge >= 0 && d.helloAge < STACK_NAMES_WITHIN_MS) return Step.NOTHING;
        }
        return new Step(message ? StepKind.MESSAGE : StepKind.DIRECTIONS, stage, true, "", "");
    }

    private static Step onTheWayStep(Delivery d) {
        CustomerMessages.Stage stage = CustomerMessages.Stage.ON_THE_WAY;
        if (d.onTheWay.started) return Step.NOTHING;
        if (d.onTheWayPassed()) {
            // Already driving to the customer, or at their door: nothing (0.6.94). Only late by the clock, still near
            // the store: the directions alone.
            if (d.driveSeen || d.atDoor() || d.gpsNearCustomer || d.gpsDriven) {
                return Step.skip(StepKind.LEFT_OUT, stage, "otw-passed", "on my way: not sent, past its moment ("
                        + (d.atDoor() ? "Dasher shows the drop-off" : d.driveSeen ? "Dasher's directions to the "
                        + "customer were up" : d.gpsNearCustomer ? "GPS near the customer" : "GPS 400 m past the store")
                        + ")");
            }
            return new Step(StepKind.DIRECTIONS, stage, true, "otw-late", "on my way: not sent, 90 s after the pickup "
                    + "passed; directions alone");
        }
        boolean message = !(d.stacked && !d.named) && d.onTheWayOn && d.autoSend && !d.onTheWay.settled();
        return new Step(message ? StepKind.MESSAGE : StepKind.DIRECTIONS, stage, true, "", "");
    }
}

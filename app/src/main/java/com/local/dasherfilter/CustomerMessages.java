package com.local.dasherfilter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic, zero-LLM customer delivery lifecycle messaging engine. Reads raw Dasher delivery labels strictly in
 * memory (customer first name, store name, food items, drop-off style, live ETA, pickup/arrival state, stacked,
 * shopping, and explicit store-delay cues) to craft natural, conversation-aware greeting, store-wait, on-the-way, and
 * drop-off messages.
 *
 * <p>Key invariants:
 * <ul>
 *   <li><b>Factual grounding:</b> every detail in a generated message (location phase, store wait duration, busy/prep
 *       status, live ETA, drop-off style, stacked status, food emojis) must be positively justified by Dasher's current
 *       delivery context or local clock — never guessed or fabricated.</li>
 *   <li><b>Accurate topics:</b> pickup/receipt screens never trigger drop-off or on-the-way prompts; pre-arrival
 *       buttons ("Arrived at store", "Arrived at customer") are distinguished from completed arrival/drop-off; delivery
 *       stages progress monotonically forward per customer.</li>
 *   <li><b>No reused emojis:</b> emojis already sent in a customer's conversation are tracked in memory and never
 *       repeated in later messages to that customer.</li>
 *   <li><b>Immediate stage prompts:</b> each enabled lifecycle stage prompts as soon as Dasher reaches it (no
 *       inter-message cooldown blocking quick pickups or short drop-offs), and manual opens remain available anytime.</li>
 *   <li><b>Privacy:</b> no customer name, item, or message text is ever written to storage, logs, history, or reports.</li>
 * </ul>
 */
final class CustomerMessages {
    /** How long actually at the store (post-arrival) before prompting a proactive store-wait status update. */
    static final long WAIT_PROMPT_MS = 5 * 60_000L;
    /**
     * A stage Dasher's screens just moved to shows its card only once it has stood this long (0.6.85; the owner: "message
     * situational timing needs work"), so a card never flashes up over a screen passing by on the way to the next.
     */
    static final long CARD_SETTLE_MS = 2_000L;
    /** How long Dasher's at-store screen stands before the arrived message goes (0.6.87). */
    static final long ARRIVED_SETTLE_MS = 800L;
    /** How long after Dasher shows you at the store the arrived message may still go by itself (0.7.9). */
    static final long ARRIVED_WITHIN_MS = 3 * 60_000L;
    /**
     * How long a stage stands before Automate dash steps acts on it (0.6.93; the owner: "auto steps was too slow after
     * I accepted an order and I accidentally aborted it by interacting manually"): shorter than a card's settle.
     */
    static final long AUTO_SETTLE_MS = 600L;
    /**
     * The same for the acknowledgement (0.7.21; the owner: "it's not fast enough"): your Directions tap comes fast. None
     * from 0.7.32: 200 ms meant a second look, which came 1.6 s later, and he had tapped Directions by then.
     */
    static final long HELLO_SETTLE_MS = 0L;

    static long autoSettleMs(Stage stage, boolean atStore) {
        return stage == Stage.GREETING && !atStore ? HELLO_SETTLE_MS : AUTO_SETTLE_MS;
    }
    /**
     * Automate dash steps' hello and on-my-way go only this soon after their leg began (0.6.87): one held back
     * longer (Dasher's directions up all the way) would come late, and its directions would open where you already
     * are. They are then left out, and the next step goes as usual.
     */
    static final long AUTO_STEP_WITHIN_MS = 3 * 60_000L;
    /**
     * "On my way" goes by itself only this soon after the pickup (0.6.97): a step held while the screen was off, or
     * by anything else, is not sent at the end of a short drive.
     */
    static final long ON_THE_WAY_WITHIN_MS = 90_000L;
    /** How long after you reach the store Dasher's directions window opening counts as the pickup (0.7.11). */
    static final long DIRECTIONS_PICKUP_MS = 20_000L;
    /** Faster than this (about 4.5 mph) by GPS: moving, not parked (0.7.1). */
    static final float MOVING_MPS = 2.0f;
    /** The hello may go over Dasher's directions, parked, only this soon after the accept (0.7.1). */
    static final long HELLO_OVER_DIRECTIONS_MS = 75_000L;
    /** How long after an accept during a delivery a first-seen customer name is that order's (0.6.98). */
    static final long NEW_ORDER_WINDOW_MS = 5 * 60_000L;
    /**
     * Arrival steps per pickup at most, and the wait after one Dasher did not take before the next may run (0.6.88:
     * 0.6.87 ran one, and one that came early left you without directions for the rest of the drive).
     */
    static final int MAX_ARRIVAL_ATTEMPTS = 6;
    static final long ARRIVAL_RETRY_MS = 12_000L;
    /** After your touch stopped the step, or stopped it again: the phone left alone this long, it goes on (0.7.27). */
    static final long ARRIVAL_TOUCH_RETRY_MS = 2_500L;
    /** How long a live ETA stays fresh before expiring so stale arrival times are never quoted. */
    static final long ETA_FRESH_MS = 60_000L;
    /** Maximum food item labels kept in memory for emoji matching during one delivery. */
    static final int MAX_ITEMS = 12;
    /** Number of deterministic phrasing variations per stage (picked from the delivery's seed; Swap retired 0.6.84). */
    static final int VARIANT_COUNT = 3;

    enum Stage {
        GREETING("Greeting", "Pickup"),
        WAITING_UPDATE("Wait update", "Waiting at store"),
        ON_THE_WAY("On the way", "Heading to customer"),
        DROP_OFF("Drop-off", "Order delivered"),
        /**
         * Automate dash steps (0.6.87; the owner: "when i arrive at the restaurant it should ... send the arrived
         * message with the customer's name. this is the only time we should use their name"): sent once Dasher shows
         * you at the store. Never a stage Dasher's screens are read as ({@link #detectStage}); a card shows it only when
         * the automation could not send it. It follows the Greeting stage's switch.
         */
        ARRIVED("Arrived", "At the store");

        final String title;
        final String subtitle;

        Stage(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }

        /** The next of the four card stages (a hand-picked stage cycles among them; never {@link #ARRIVED}). */
        Stage next() {
            switch (this) {
                case GREETING: return WAITING_UPDATE;
                case WAITING_UPDATE: return ON_THE_WAY;
                case ON_THE_WAY: return DROP_OFF;
                default: return GREETING;
            }
        }
    }

    enum DropoffStyle {
        UNKNOWN, LEAVE_AT_DOOR, HAND_TO_ME
    }

    enum DayPart {
        MORNING, AFTERNOON, EVENING, LATE_NIGHT;

        static DayPart ofHour(int hour) {
            int h = ((hour % 24) + 24) % 24;
            if (h >= 5 && h < 11) return MORNING;
            if (h >= 11 && h < 17) return AFTERNOON;
            if (h >= 17 && h < 21) return EVENING;
            return LATE_NIGHT;
        }
    }

    /** Immutable snapshot of positively observed delivery facts in memory. Never persisted or logged. */
    static final class DeliveryContext {
        final String customerFirstName;
        final String storeName;
        final List<String> foodItems;
        final DropoffStyle dropoffStyle;
        final String etaText;
        final boolean stacked;
        final boolean shopping;
        final boolean arrivedAtStore;
        final boolean activelyShopping;
        final boolean storeSaysNotReady;
        final boolean storeSaysBusy;
        final int waitMinutes;
        final long seed;
        final boolean hasPriorMessage;
        final boolean sentWaitUpdate;
        final Set<String> usedEmojis;
        final DeliveryLocation.Proximity proximity;
        /** Dasher's own delivery screen has this customer as the stop you drive to now (0.7.24). */
        final boolean nextStop;
        /** An earlier message in this chat already named the store (0.7.31): this one does not again. */
        final boolean storeNamed;
        /** The shop is under way or done (0.7.65): too late for "I'll text if anything's out". */
        final boolean shopLate;

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean arrivedAtStore, boolean activelyShopping, boolean storeSaysNotReady,
                        boolean storeSaysBusy, int waitMinutes, long seed) {
            this(customerFirstName, storeName, foodItems, dropoffStyle, etaText, stacked, shopping,
                    arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy, waitMinutes, seed,
                    false, false, Collections.emptySet(), null);
        }

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean arrivedAtStore, boolean activelyShopping, boolean storeSaysNotReady,
                        boolean storeSaysBusy, int waitMinutes, long seed,
                        boolean hasPriorMessage, boolean sentWaitUpdate, Set<String> usedEmojis) {
            this(customerFirstName, storeName, foodItems, dropoffStyle, etaText, stacked, shopping,
                    arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy, waitMinutes, seed,
                    hasPriorMessage, sentWaitUpdate, usedEmojis, null);
        }

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean arrivedAtStore, boolean activelyShopping, boolean storeSaysNotReady,
                        boolean storeSaysBusy, int waitMinutes, long seed,
                        boolean hasPriorMessage, boolean sentWaitUpdate, Set<String> usedEmojis,
                        DeliveryLocation.Proximity proximity) {
            this(customerFirstName, storeName, foodItems, dropoffStyle, etaText, stacked, shopping,
                    arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy, waitMinutes, seed,
                    hasPriorMessage, sentWaitUpdate, usedEmojis, proximity, false);
        }

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean arrivedAtStore, boolean activelyShopping, boolean storeSaysNotReady,
                        boolean storeSaysBusy, int waitMinutes, long seed,
                        boolean hasPriorMessage, boolean sentWaitUpdate, Set<String> usedEmojis,
                        DeliveryLocation.Proximity proximity, boolean nextStop) {
            this(customerFirstName, storeName, foodItems, dropoffStyle, etaText, stacked, shopping,
                    arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy, waitMinutes, seed,
                    hasPriorMessage, sentWaitUpdate, usedEmojis, proximity, nextStop, false);
        }

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean arrivedAtStore, boolean activelyShopping, boolean storeSaysNotReady,
                        boolean storeSaysBusy, int waitMinutes, long seed,
                        boolean hasPriorMessage, boolean sentWaitUpdate, Set<String> usedEmojis,
                        DeliveryLocation.Proximity proximity, boolean nextStop, boolean storeNamed) {
            this(customerFirstName, storeName, foodItems, dropoffStyle, etaText, stacked, shopping,
                    arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy, waitMinutes, seed,
                    hasPriorMessage, sentWaitUpdate, usedEmojis, proximity, nextStop, storeNamed, false);
        }

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean arrivedAtStore, boolean activelyShopping, boolean storeSaysNotReady,
                        boolean storeSaysBusy, int waitMinutes, long seed,
                        boolean hasPriorMessage, boolean sentWaitUpdate, Set<String> usedEmojis,
                        DeliveryLocation.Proximity proximity, boolean nextStop, boolean storeNamed,
                        boolean shopLate) {
            this.shopLate = shopLate;
            this.storeNamed = storeNamed;
            this.nextStop = nextStop;
            this.customerFirstName = customerFirstName == null ? "" : customerFirstName;
            this.storeName = storeName == null || !plausibleStore(storeName) ? "" : storeName;
            this.foodItems = foodItems == null ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(foodItems));
            this.dropoffStyle = dropoffStyle == null ? DropoffStyle.UNKNOWN : dropoffStyle;
            this.etaText = etaText == null ? "" : etaText;
            this.stacked = stacked;
            this.shopping = shopping;
            this.arrivedAtStore = arrivedAtStore;
            this.activelyShopping = activelyShopping;
            this.storeSaysNotReady = storeSaysNotReady;
            this.storeSaysBusy = storeSaysBusy;
            this.waitMinutes = Math.max(0, waitMinutes);
            this.seed = seed;
            this.hasPriorMessage = hasPriorMessage;
            this.sentWaitUpdate = sentWaitUpdate;
            this.usedEmojis = usedEmojis == null ? Collections.emptySet()
                    : Collections.unmodifiableSet(new LinkedHashSet<>(usedEmojis));
            this.proximity = proximity;
        }

        /** The same facts with no customer name in the message's words (0.6.87): the send stays bound to the name. */
        /** No name and no store: an order whose store this delivery has not read (0.6.98). */
        DeliveryContext plain() {
            return new DeliveryContext("", "", new ArrayList<>(), DropoffStyle.UNKNOWN, "", true, false,
                    false, false, false, false, waitMinutes, seed, false, false, usedEmojis, null);
        }

        DeliveryContext withoutName() {
            return new DeliveryContext("", storeName, foodItems, dropoffStyle, etaText, stacked, shopping,
                    arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy, waitMinutes, seed,
                    hasPriorMessage, sentWaitUpdate, usedEmojis, proximity, nextStop, storeNamed, shopLate);
        }

        /** As after an earlier message, which named the store unless the trip has several orders (the previews). */
        DeliveryContext withPrior(boolean priorMessage, boolean waitUpdate, Set<String> used) {
            return new DeliveryContext(customerFirstName, storeName, foodItems, dropoffStyle, etaText,
                    stacked, shopping, arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy,
                    waitMinutes, seed, priorMessage, waitUpdate, used, proximity, nextStop,
                    priorMessage && !stacked && !storeName.isEmpty(), shopLate);
        }

        static DeliveryContext sample() {
            return new DeliveryContext("Sam", "Taco Bell",
                    Arrays.asList("2x Crunchy Taco Supreme", "1x Baja Blast Freeze"),
                    DropoffStyle.LEAVE_AT_DOOR, "7:45 PM", false, false, false, false, false, false, 7, 42L);
        }
    }

    /**
     * One ready-to-approve prompt for the overlay card. {@link #recipient} is the customer first name the message was
     * written for ("" when Dasher showed none): a send is bound to it, so the message only ever goes into that
     * customer's chat (0.6.84; the owner, 16 December 2026: "it just sent the message to the wrong person").
     */
    static final class Prompt {
        final Stage stage;
        final String badge;
        final String contextHint;
        final String message;
        final int variantIndex;
        final int variantCount;
        final boolean alreadySent;
        final String recipient;

        Prompt(Stage stage, String badge, String contextHint, String message,
               int variantIndex, int variantCount, boolean alreadySent, String recipient) {
            this.stage = stage;
            this.badge = badge;
            this.contextHint = contextHint;
            this.message = message;
            this.variantIndex = variantIndex;
            this.variantCount = variantCount;
            this.alreadySent = alreadySent;
            this.recipient = recipient == null ? "" : recipient;
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Prompt)) return false;
            Prompt that = (Prompt) other;
            return stage == that.stage && variantIndex == that.variantIndex
                    && variantCount == that.variantCount && alreadySent == that.alreadySent
                    && Objects.equals(badge, that.badge)
                    && Objects.equals(contextHint, that.contextHint)
                    && Objects.equals(message, that.message)
                    && Objects.equals(recipient, that.recipient);
        }

        @Override public int hashCode() {
            return Objects.hash(stage, badge, contextHint, message, variantIndex, variantCount, alreadySent, recipient);
        }
    }

    // ---- Extraction patterns (mirroring PersonalText's proven Dasher wording) ----

    private static final String CUSTOMER_HEADING =
            "(?i:deliver(?:ing)? to|delivery for|drop[- ]?off for|order for|verify items for):?|(?i:customer(?: name)?):";
    private static final String NAME_WORD =
            "(?!(?i:by|at|in|on|for|from|to|and|or|with|before|after|the|your|my|our)\\b)\\p{L}[\\p{L}'’-]{1,20}";
    private static final Pattern CUSTOMER_INLINE = Pattern.compile(
            "\\b(?:" + CUSTOMER_HEADING + ")(?: +|, +)(" + NAME_WORD + ")(?:\\s+\\p{L}[\\p{L}'’-]*\\.?)?(?![\\p{L}'’-])");
    private static final Pattern CUSTOMER_HEADING_ONLY = Pattern.compile(
            "(?i:deliver(?:ing)? to|delivery for|drop[- ]?off for|order for|verify items for|customer|customer name) *:?");
    private static final Pattern POSSESSIVE_NAME = Pattern.compile(
            "\\b(\\p{Lu}[\\p{L}'’-]{1,20})['’]s\\s+(?i:order|orders|delivery|food|items?|groceries|package|drop[- ]?off)\\b");
    /**
     * "Sam P", "Mary Ann S."; and as some customers type themselves, "sam p." (0.7.66), only with its period: without
     * one, "exit b" would be somebody.
     */
    private static final Pattern INITIAL_NAME = Pattern.compile(
            "^(?=\\p{Lu}[\\p{L}'’-]{1,20}(?:\\s+\\p{Lu}[\\p{L}'’-]{1,20})?\\s+\\p{Lu}\\.?$|\\p{L}[\\p{L}'’-]{1,20}"
                    + "(?:\\s+(?!(?i:is|at|to|in|on|of|for|by|and|or|the|your|my|not|it|plan)\\s)\\p{L}[\\p{L}'’-]{1,20})?"
                    + "\\s+\\p{L}\\.$)(\\p{L}[\\p{L}'’-]{1,20})(?:\\s+\\p{L}[\\p{L}'’-]{1,20})?\\s+\\p{L}\\.?$");
    private static final Pattern FIRST_NAME_ONLY = Pattern.compile("^(" + NAME_WORD + ")(?:\\s+\\p{L}[\\p{L}'’-]*\\.?)?$");

    private static final Set<String> NOT_CUSTOMER_NAMES = new HashSet<>(Arrays.asList(
            "customer", "customers", "dasher", "doordash", "pickup", "pick", "dropoff", "drop", "store",
            "restaurant", "door", "front", "back", "lobby", "desk", "curb", "car", "me", "you", "your",
            "the", "today", "tomorrow", "tonight", "now", "here", "there", "home", "accept", "decline",
            "call", "message", "text", "directions", "navigate", "order", "orders", "delivery", "deliveries",
            "details", "help", "support", "guest", "unknown", "everyone", "someone", "dash", "circle", "big",
            "leave", "hand", "meet", "verify", "complete", "confirm", "arrived", "arriving", "merchant",
            "receipt", "photo", "bag", "drinks", "items"));
    private static final Set<String> STORES_SHAPED_LIKE_NAMES = new HashSet<>(Arrays.asList("circle k", "big y"));

    private static final Pattern STORE_PREFIX = Pattern.compile(
            "(?i)^(?:pick ?up (?:from|at)|go to|arrived at)\\s+(.{2,48})$");
    private static final Set<String> NON_STORE_DESTINATIONS = new HashSet<>(Arrays.asList(
            "store", "pickup", "pick up", "customer", "drop-off", "dropoff", "drop off",
            "restaurant", "merchant", "location", "destination", "address", "door"));

    /** Quantity-prefixed item lines: "2x Crunchy Taco", "1 × Iced Latte", "3 Chicken Tenders". */
    private static final Pattern QTY_ITEM = Pattern.compile(
            "^(?:(\\d{1,2})\\s*[x×]\\s*|(\\d{1,2})\\s+)(.{2,64})$");
    private static final Pattern ITEM_HEADING = Pattern.compile(
            "(?i)^(?:verify items|items|order details|order items|check items|items in order)(?:\\s*\\(\\d+\\))?:?$");
    private static final Pattern NOT_FOOD_ITEM = Pattern.compile(
            "(?i)^(?:\\d+\\s*(?:items?|stops?|orders?|mins?|minutes?|mi|miles?|ft|hrs?|hours?|bags?|drinks?)"
                    + "|\\$.*|deliver.*|pick ?up.*|complete.*|confirm.*|arrived.*|arriving.*|directions|navigate"
                    + "|call|message|chat|help|support|leave it.*|hand it.*|take photo.*|verify.*|subtotal.*|total.*"
                    + "|this dash.*|make this.*|remember to.*|receipt.*|order #.*)$");

    /**
     * Genuine live ETA markers ONLY — never matches "Deliver by <time>" (DoorDash's deadline, not live GPS ETA)
     * and never matches bare "12 min" (which could be prep time or wait time).
     */
    private static final Pattern ETA_TIME = Pattern.compile(
            "(?i)(?:arriving at|eta|estimated arrival)\\s+(\\d{1,2}:\\d{2}\\s*(?:[ap]m)?)");
    private static final Pattern ETA_MINUTES = Pattern.compile(
            "(?i)(?:\\b(?:about\\s+)?(\\d{1,2})\\s*(?:min|mins|minutes)\\s+away\\b|\\beta\\s+(\\d{1,2})\\s*(?:min|mins|minutes)\\b)");

    // ---- Strict stage markers (pickup wins over ambiguous drop-off phrasing; pre-arrival != arrived) ----

    /** Pre-arrival pickup labels shown while still heading to the store (e.g. the "Arrived at store" button). */
    private static final List<String> HEADING_TO_PICKUP_PREFIXES = Arrays.asList(
            "pick up by ", "pickup by ", "pick up from ", "pickup from ", "pick up at ", "pickup at ");
    private static final List<String> HEADING_TO_PICKUP_LABELS = Arrays.asList(
            "arrived at store", "arrived at pickup", "head to store", "navigate to store",
            "heading to store", "drive to store",
            // Shown on the way to the store too (0.6.87: Dasher's own directions there list them, as the owner's
            // report of 13 October 2026 showed), so the pickup leg's, never proof of being at the store.
            "pickup instructions", "pick-up instructions", "merchant instructions");
    /**
     * Dasher's drive to the store (0.6.87): its turn-by-turn directions ("Arriving at", "mph", "Exit", "Heading to
     * Bubbakoo's Burritos", as the owner's report of 13 October 2026 captured them) or its pickup screen still offering
     * Arrived at store. Whatever pickup words show beside them, the dasher is not at the store yet.
     */
    private static final Set<String> HEADING_TO_STORE_EXACT = new HashSet<>(Arrays.asList(
            "arrived at store", "arrived at pickup", "arriving at", "arriving soon", "mph", "exit",
            "head to store", "navigate to store", "heading to store", "drive to store"));
    private static final List<String> HEADING_TO_STORE_PREFIXES = Arrays.asList(
            "heading to ", "arriving at ", "navigate to ");

    /** Post-arrival pickup/shopping labels proving the dasher is actually at the store. */
    private static final List<String> AT_STORE_PREFIXES = Arrays.asList(
            "verify items for ", "take photo of receipt", "photo of receipt");
    private static final List<String> AT_STORE_LABELS = Arrays.asList(
            // The red button once Arrived at store is taken (0.7.19, the owner's screenshot of 22 December 2026).
            "start pickup", "start pick up", "start pick-up",
            "complete pickup steps", "confirm pickup", "confirm pick up", "complete pickup",
            "slide to confirm pickup", "verify correct order", "verify items", "verify order",
            "check you have the correct order from pick-up", "start shopping",
            "proceed to checkout", "pay with red card", "items to shop", "scanning barcode",
            "take a photo of the receipt", "take photo of the receipt", "take photo of receipt",
            "take receipt photo", "receipt photo", "verify pickup", "confirm order", "confirm items",
            "picked up order", "mark as picked up", "got order", "pick up order", "pickup order",
            "pick up the order", "grab order", "pickup steps", "pick-up steps", "confirm pickup steps",
            "show order to staff",
            "check in", "check items", "bag sealed", "order ready",
            "waiting for your order", "waiting for order", "while you wait",
            "order still being prepared", "still being prepared",
            "order not ready", "tell us what's happening");

    /** Labels proving the dasher is actively shopping in-store (not merely heading to the store). */
    private static final List<String> ACTIVE_SHOPPING_LABELS = Arrays.asList(
            "items to shop", "scanning barcode", "proceed to checkout", "pay with red card");

    /**
     * Unambiguous drop-off completion markers.
     * Excludes pre-arrival buttons ("Arrived at customer" / "Arrived at drop-off"), bare "take photo",
     * bare "drop-off photo" (which matches "Drop-off photo required" previews at pickup), "arriving soon",
     * and "complete delivery steps".
     */
    private static final List<String> DROP_OFF_COMPLETE_STRONG = Arrays.asList(
            "take photo of drop-off location", "take photo of drop off location",
            "take a photo of drop-off", "take a photo of the drop-off",
            "take photo of where you left", "take a photo of where you left", "photo of where you left",
            "confirm to complete delivery", "handed order to customer",
            "confirm you handed order directly to customer");
    /** Exact-match-only completion labels (never substring-matching "complete delivery steps"). */
    private static final Set<String> DROP_OFF_COMPLETE_EXACT = new HashSet<>(Arrays.asList(
            "complete delivery", "confirm drop-off", "confirm dropoff", "complete drop-off", "complete dropoff"));
    /** Words indicating a future requirement/instruction preview rather than an active completion screen. */
    private static final List<String> DROP_OFF_PREVIEW_GUARDS = Arrays.asList(
            "required", "will need", "you'll need", "instructions", "before delivering",
            "when you arrive", "upon arrival");

    /** Active drop-off controls proving Dasher has actually transitioned past pickup to the customer delivery leg. */
    private static final List<String> DROP_OFF_ACTIVE_ROUTE_LABELS = Arrays.asList(
            "complete delivery steps", "drop-off steps", "dropoff steps",
            "arrived at customer", "arrived at drop-off", "arrived at dropoff",
            "proceed to drop-off", "proceed to dropoff",
            "continue to drop-off", "continue to dropoff",
            "head to customer", "navigate to customer", "drive to customer");
    /** Exact-match-only active drop-off action buttons (never substring-matching future requirement text). */
    private static final Set<String> DROP_OFF_ACTIVE_ROUTE_EXACT = new HashSet<>(Arrays.asList(
            "complete delivery", "complete drop-off", "complete dropoff",
            "confirm drop-off", "confirm dropoff"));
    /**
     * Navigation / pre-arrival controls on Dasher's main en-route delivery sheet. When these are present alongside
     * a bare "Complete delivery" button and GPS does not confirm arrival at the destination, the driver is still en
     * route (not on the drop-off completion modal).
     */
    private static final List<String> EN_ROUTE_DROPOFF_CONTROLS = Arrays.asList(
            "directions", "navigate", "arrived at customer", "arrived at drop-off", "arrived at dropoff");
    /**
     * Customer-facing delivery preview/route markers (excludes "arriving at " because Dasher also shows
     * "Arriving at <time>" on turn-by-turn navigation while heading to the pickup store).
     */
    private static final List<String> DROP_OFF_ROUTE_PREFIXES = Arrays.asList(
            "deliver by ", "delivery for ", "deliver to ", "drop-off for ", "dropoff for ");
    private static final List<String> DROP_OFF_ROUTE_LABELS = Arrays.asList(
            "arrived at customer", "arrived at drop-off", "arrived at dropoff",
            "complete delivery steps", "proceed to drop-off", "proceed to dropoff",
            "continue to drop-off", "continue to dropoff",
            "leave it at the door", "hand it to me");
    /** Remaining navigation distance on Dasher's turn-by-turn screen ("2.4 mi") as an offline backup guard. */
    private static final Pattern NAV_MILES = Pattern.compile("(?i)(?<![\\d.,])(\\d{1,3}(?:\\.\\d{1,2})?)\\s*mi\\b");

    /** Explicit order-not-ready labels (never standard buttons like "Tell us what's happening" or "Drive-thru"). */
    private static final List<String> STORE_NOT_READY_MARKERS = Arrays.asList(
            "order still being prepared", "still being prepared", "order not ready");
    /** Explicit store-busy labels. */
    private static final List<String> STORE_BUSY_MARKERS = Arrays.asList(
            "store busy", "store is busy", "long line");

    private static final List<String> STACKED_MARKERS = Arrays.asList(
            "multiple dropoffs", "multiple drop-offs", "pick up 2 orders", "pick up 3 orders",
            "2 orders", "3 orders", "stacked", "2nd order", "second order", "next stop");
    private static final List<String> SHOPPING_MARKERS = Arrays.asList(
            "shop & deliver", "shop and deliver", "start shopping", "red card",
            "proceed to checkout", "items to shop", "scanning barcode");

    /** How long after getting to the store a message may still speak of the shop as ahead of you (0.7.65). */
    static final long SHOP_FRESH_MS = 60_000L;
    private static final java.util.regex.Pattern DONE_ITEMS =
            java.util.regex.Pattern.compile("done[\\s(,:]*[1-9]\\d*\\)?(?: items?)?");
    private static final List<String> SHOP_DONE_LABELS = Arrays.asList(
            "proceed to checkout", "pay with red card", "take photo of receipt", "take a photo of the receipt",
            "take photo of the receipt", "take receipt photo", "photo of receipt", "receipt photo",
            "confirm pickup", "confirm pick up", "complete pickup");

    /** Whether Dasher shows a shop with items already picked, or at its checkout or receipt. */
    static boolean shopUnderWay(List<String> labels) {
        if (labels == null) return false;
        for (String label : labels) {
            if (label != null && DONE_ITEMS.matcher(label.trim().toLowerCase(Locale.US)).matches()) return true;
        }
        return showsAny(labels, SHOP_DONE_LABELS, null);
    }

    private CustomerMessages() {}

    // ---- Pure extraction helpers ----

    static String extractCustomerFirstName(List<String> labels) {
        List<String> names = customerNames(labels, true);
        return names.isEmpty() ? "" : names.get(0);
    }

    /**
     * Every distinct customer first name a screen shows, lower case, by the same wording
     * {@link #extractCustomerFirstName} reads ("Deliver to Sam", "Order for Sam", "Customer" over "Sam", "Sam's order",
     * a "Sam P" row): a stacked pickup or a Tasks list names more than one. In memory only, never kept or logged.
     */
    static Set<String> customerNamesOn(List<String> labels) {
        Set<String> out = new LinkedHashSet<>();
        for (String name : customerNames(labels, false)) out.add(name.toLowerCase(Locale.US));
        return out;
    }

    private static final Pattern BY_TIME = Pattern.compile("(?i)^by\\s+\\d{1,2}(?::\\d{2})?\\b.*");

    /**
     * Whom Dasher's drop-off screen is for (0.8.7; 31 December 2026, 01:51 UTC): the row right above its "by 6:45 PM",
     * Call and Message. A building or a note further down can be written like a name ("Baker S"), and is no customer.
     * "" on any other screen.
     */
    private static String dropoffHeading(List<String> labels) {
        for (int i = 1; i + 2 < labels.size(); i++) {
            if (BY_TIME.matcher(cleanLabel(labels.get(i))).matches()
                    && cleanLabel(labels.get(i + 1)).equalsIgnoreCase("call")
                    && cleanLabel(labels.get(i + 2)).equalsIgnoreCase("message")) {
                return personRowName(labels.get(i - 1));
            }
        }
        return "";
    }

    /** The drop-off's "Verify correct order" page: it opens with how to leave the order, and names no customer. */
    private static boolean isDropoffCheck(List<String> labels) {
        String first = cleanLabel(labels.get(0)).toLowerCase(Locale.US);
        return (first.startsWith("leave at ") || first.startsWith("leave it at ") || first.startsWith("hand it to "))
                && showsExact(labels, Collections.singleton("verify correct order"));
    }

    /** The names in reading order (wording before the bare "Sam P" rows); only the first when {@code firstOnly}. */
    private static List<String> customerNames(List<String> labels, boolean firstOnly) {
        List<String> out = new ArrayList<>();
        if (labels == null || labels.isEmpty()) return out;
        String heading = dropoffHeading(labels);
        if (!heading.isEmpty()) {
            out.add(heading);
            return out;
        }
        // Its rows are a customer, then the store: under a hidden "Customer" the store's name is no person's.
        boolean pickupList = isPickupList(labels);
        for (int i = 0; i < labels.size(); i++) {
            String raw = cleanLabel(labels.get(i));
            if (raw.isEmpty()) continue;
            Matcher inline = CUSTOMER_INLINE.matcher(raw);
            while (inline.find()) {
                if (addName(out, inline.group(1)) && firstOnly) return out;
            }
            if (!pickupList && CUSTOMER_HEADING_ONLY.matcher(raw).matches() && i + 1 < labels.size()) {
                String next = cleanLabel(labels.get(i + 1));
                Matcher first = FIRST_NAME_ONLY.matcher(next);
                if (first.matches() && addName(out, first.group(1)) && firstOnly) return out;
            }
            Matcher possessive = POSSESSIVE_NAME.matcher(raw);
            while (possessive.find()) {
                if (addName(out, possessive.group(1)) && firstOnly) return out;
            }
        }
        // What the drop-off's "Verify correct order" page writes like a name is the customer's note or address (0.8.7).
        if (isDropoffCheck(labels)) return out;
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            if (raw.isEmpty() || STORES_SHAPED_LIKE_NAMES.contains(raw.toLowerCase(Locale.US))) continue;
            Matcher initial = INITIAL_NAME.matcher(raw);
            if (initial.matches() && addName(out, initial.group(1)) && firstOnly) return out;
        }
        return out;
    }

    /**
     * The one customer a delivery screen names, as written, else "": none, or several (a stacked pickup, a list of
     * tasks), when no single name can be trusted to be the current customer. {@code self} (the Dasher's own sign-off
     * name, if set) is never a customer.
     */
    static String soleCustomerFirstName(List<String> labels, String self) {
        String own = firstWordOf(self);
        if (isDropoffTask(labels)) {
            String heading = dropoffTaskName(labels);
            if (!heading.isEmpty() && !heading.equalsIgnoreCase(own)) return heading;
        }
        String only = "";
        for (String name : customerNames(labels, false)) {
            if (!own.isEmpty() && name.equalsIgnoreCase(own)) continue;
            if (!only.isEmpty()) return "";
            only = name;
        }
        return only;
    }

    /** The first word of a name ("Dillon R" → "Dillon"), else "". */
    static String firstWordOf(String name) {
        if (name == null) return "";
        String trimmed = name.trim();
        if (trimmed.isEmpty()) return "";
        int space = trimmed.indexOf(' ');
        return (space > 0 ? trimmed.substring(0, space) : trimmed).replaceAll("[.,!?…:]+$", "");
    }

    /** Adds a cleaned first name once (case-insensitively); whether one was added. */
    private static boolean addName(List<String> out, String raw) {
        String candidate = cleanFirstName(raw);
        if (candidate.isEmpty()) return false;
        for (String have : out) {
            if (have.equalsIgnoreCase(candidate)) return false;
        }
        out.add(candidate);
        return true;
    }

    /** Whether {@code name} is a customer first name this class would read (2–20 letters, not a Dasher word). */
    static boolean isPersonName(String name) {
        return !cleanFirstName(name).isEmpty();
    }

    /**
     * The first name of a label that is wholly a person's short name, as Dasher shows a customer in a row or a chat's
     * header ("Sam P.", "Mary Ann S."), else "". Stores shaped like names (Circle K) are not people.
     */
    static String personRowName(String label) {
        String raw = cleanLabel(label);
        if (raw.isEmpty() || STORES_SHAPED_LIKE_NAMES.contains(raw.toLowerCase(Locale.US))) return "";
        Matcher initial = INITIAL_NAME.matcher(raw);
        return initial.matches() ? cleanFirstName(initial.group(1)) : "";
    }

    /** The last initial of a label that is wholly a person's short name ("Sam P." → "p"), lower case, else "". */
    static String personRowInitial(String label) {
        if (personRowName(label).isEmpty()) return "";
        String raw = cleanLabel(label).replaceAll("\\.+$", "").trim();
        if (raw.isEmpty()) return "";
        char last = raw.charAt(raw.length() - 1);
        return Character.isLetter(last) ? String.valueOf(Character.toLowerCase(last)) : "";
    }

    /** A first name and a last initial ("Sam P", "Deliver to Sam P."), anywhere in a label. */
    private static final Pattern NAME_WITH_INITIAL = Pattern.compile(
            "(?<![\\p{L}'’-])(\\p{L}[\\p{L}'’-]{1,20})\\s+(\\p{Lu}(?=\\.?(?![\\p{L}'’-]))|\\p{Ll}(?=\\.(?![\\p{L}'’-])))");

    /**
     * The last initial a delivery screen shows beside {@code firstName} ("Sam P.", "Deliver to Sam P." → "p"), lower
     * case, else "": none shown, or two different ones (0.6.85). In memory only, never kept or logged.
     */
    static String initialFor(List<String> labels, String firstName) {
        if (labels == null || firstName == null || firstName.trim().isEmpty()) return "";
        String want = firstName.trim().toLowerCase(Locale.US);
        String found = "";
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            if (raw.isEmpty()) continue;
            Matcher matcher = NAME_WITH_INITIAL.matcher(raw);
            while (matcher.find()) {
                if (!matcher.group(1).toLowerCase(Locale.US).equals(want)) continue;
                String initial = matcher.group(2).toLowerCase(Locale.US);
                if (!found.isEmpty() && !found.equals(initial)) return "";
                found = initial;
            }
        }
        return found;
    }

    private static String cleanFirstName(String raw) {
        if (raw == null) return "";
        String trimmed = raw.replaceAll("[.!?…,:]+$", "").trim();
        if (trimmed.length() < 2 || trimmed.length() > 20) return "";
        String lower = trimmed.toLowerCase(Locale.US);
        if (NOT_CUSTOMER_NAMES.contains(lower)) return "";
        if (trimmed.equals(lower)) {
            return Character.toUpperCase(trimmed.charAt(0)) + trimmed.substring(1);
        }
        return trimmed;
    }

    /** Dasher's heading over a pickup's store, in a label of its own ("Pickup from" over "Bubbakoo's Burritos"). */
    private static final Set<String> STORE_HEADINGS = new HashSet<>(Arrays.asList(
            "pickup from", "pick up from", "pickup at", "pick up at"));

    /**
     * Words of an app's own screens, never a store's name (0.6.93; the owner: "one message told a customer I'm at the
     * home screen", a control such as "Go to home screen" read through {@link #STORE_PREFIX}).
     */
    private static final Pattern NOT_A_STORE = Pattern.compile("(?i)\\b(?:home screen|screen|settings|menu|inbox|"
            + "directions|navigation|navigate|earnings|my account|my profile|dasher|doordash|order details|"
            + "delivery details|your location|current location|go back|messages)\\b");

    /**
     * Dasher's badges on an order, in a label of their own above the store (0.7.52; the owner: "just saw red card as store
     * name"): a Walgreens order reads "Shop & deliver", "Red Card", "Walgreens". The whole label only: a store may have
     * such a word in its name.
     */
    private static final Pattern ORDER_BADGE = Pattern.compile("(?i)\\s*(?:(?:pay with |use )?(?:your )?red ?card"
            + "(?: (?:required|order|payment))?|shop (?:&|and) (?:deliver|pay)|shopping order|high pay(?: for .*)?|"
            + "high[- ]paying(?: offer| order)?|priority(?: access)?|large order|catering(?: order)?|certified alcohol|"
            + "alcohol(?: order)?)[\\s.!]*");

    static boolean orderBadge(String label) {
        return label != null && ORDER_BADGE.matcher(label).matches();
    }

    /**
     * Where in a store an order waits, or Dasher's own words of a pickup, in a label read as the store (0.7.97; the owner
     * of a Panera Bread order: "it got panera bread store name wrong as like Pickup or something"): "Go to the Rapid
     * Pick-Up shelf", "Pickup counter", "Pick up by 7:45 PM". Only a name of nothing but such words: Pick Up Stix and
     * The Counter are stores.
     */
    private static final Set<String> PLACE_WORDS = new HashSet<>(Arrays.asList(("pickup pickups shelf shelves rack racks "
            + "cubby cubbies counter counters area station window spot zone point entrance door front back side inside "
            + "desk register lobby table section curbside parking lot drive thru through rapid quick express mobile online "
            + "digital app order orders food delivery takeout carryout self serve third party driver drivers dasher "
            + "dashers customer store restaurant location instructions steps details notes designated marked near by at in "
            + "on of for from to and or").split(" ")));
    private static final Set<String> PLACE_SURE = new HashSet<>(Arrays.asList(
            "pickup", "pickups", "shelf", "shelves", "cubby", "cubbies"));
    private static final Set<String> PICKUP_GOES_ON = new HashSet<>(Arrays.asList(
            "by", "from", "at", "in", "on", "for", "order", "orders", "steps", "instructions", "details", "notes", "time"));

    static boolean pickupPlace(String name) {
        if (name == null) return false;
        String words = name.toLowerCase(Locale.US).replaceAll("\\bpick[\\s\u2010-\u2015-]*up\\b", "pickup")
                .replaceAll("[^\\p{L}'\u2019]+", " ").trim().replaceFirst("^(?:the|your|their|a|an) ", "");
        if (words.isEmpty()) return false;
        String[] each = words.split(" ");
        if (each[0].equals("pickup") && each.length > 1 && PICKUP_GOES_ON.contains(each[1])) return true;
        boolean sure = false;
        for (String word : each) {
            if (word.equals("the") || word.equals("your")) continue;
            if (!PLACE_WORDS.contains(word)) return false;
            sure |= PLACE_SURE.contains(word);
        }
        return sure || each.length > 1;
    }

    /** Whether {@code name} may be a store's name: not an app's own words, a badge on the order, nor a place in a store. */
    static boolean plausibleStore(String name) {
        return name != null && !name.trim().isEmpty() && !NOT_A_STORE.matcher(name).find() && !orderBadge(name)
                && !pickupPlace(name);
    }

    static String extractStoreName(List<String> labels, String fallbackStore, String customerFirstName) {
        if (labels != null) {
            String fromOffer = StoreName.read(labels);
            if (!fromOffer.isEmpty() && !looksLikeCustomer(fromOffer, customerFirstName)
                    && plausibleStore(fromOffer)) {
                return fromOffer;
            }
            // The pickup screen's heading and its store in the next label (0.6.88: as the owner's report of 13 October
            // 2026 showed it; a stacked delivery's second store is read so).
            String before = "";
            for (String rawLabel : labels) {
                String raw = cleanLabel(rawLabel);
                String lower = raw.toLowerCase(Locale.US).replaceAll("[.!?…:]+$", "").trim();
                if (STORE_HEADINGS.contains(before)) {
                    String candidate = raw.replaceAll("[.!?…]+$", "").trim();
                    String candidateLower = candidate.toLowerCase(Locale.US);
                    if (candidate.length() >= 2 && candidate.length() <= StoreName.MOST_CHARS
                            && !Character.isDigit(candidate.charAt(0))
                            && !NON_STORE_DESTINATIONS.contains(candidateLower)
                            && !candidateLower.startsWith("store ")
                            && plausibleStore(candidate)
                            && !looksLikeCustomer(candidate, customerFirstName)
                            && !PersonalText.mask(candidate).contains(PersonalText.ADDRESS)
                            && !PersonalText.mask(candidate).contains(PersonalText.NAME)) {
                        return candidate;
                    }
                    // A badge between the heading and the store: the store is the label after it.
                    if (orderBadge(candidate) || pickupPlace(candidate)) continue;
                }
                before = lower;
            }
            for (String rawLabel : labels) {
                String raw = cleanLabel(rawLabel);
                Matcher prefixed = STORE_PREFIX.matcher(raw);
                if (prefixed.matches()) {
                    String candidate = prefixed.group(1).replaceAll("[.!?…]+$", "").trim();
                    String lower = candidate.toLowerCase(Locale.US);
                    if (candidate.length() >= 2 && candidate.length() <= StoreName.MOST_CHARS
                            && !NON_STORE_DESTINATIONS.contains(lower)
                            && !lower.startsWith("store ")
                            && plausibleStore(candidate)
                            && !looksLikeCustomer(candidate, customerFirstName)
                            && !PersonalText.mask(candidate).contains(PersonalText.ADDRESS)) {
                        return candidate;
                    }
                }
            }
        }
        // Never one kept from before 0.7.52 that is a badge, or from before 0.7.97 that is a place in the store.
        return fallbackStore == null || orderBadge(fallbackStore) || pickupPlace(fallbackStore) ? "" : fallbackStore.trim();
    }

    private static boolean looksLikeCustomer(String candidate, String customerFirstName) {
        if (candidate == null || customerFirstName == null || customerFirstName.isEmpty()) return false;
        String lower = candidate.toLowerCase(Locale.US).trim();
        String first = customerFirstName.toLowerCase(Locale.US).trim();
        return lower.equals(first) || lower.startsWith(first + " ");
    }

    /** Standalone quantity badge in its own Dasher node ("1 ×", "2x", "3 ×") immediately before the item name. */
    private static final Pattern STANDALONE_QTY = Pattern.compile("^\\d{1,2}\\s*[x×]$");
    /** Trailing quantity on an item line ("Crunchy Taco × 2", "Iced Latte (2)"). */
    private static final Pattern TRAILING_QTY = Pattern.compile("^(.{3,64})\\s*(?:[x×]\\s*\\d{1,2}|\\(\\d{1,2}\\))$");
    /** Dasher UI reminders / banners that mention "drinks" or "items" generically and are never actual ordered items. */
    private static final Pattern DASHER_REMINDER = Pattern.compile(
            "(?i).*(?:remember to|don't forget|do not forget|make sure|check for|grab the|before delivering"
                    + "|order is ready|being prepared|waiting for|tell us what|delivery instructions"
                    + "|leave it at|hand it to|take photo|take a photo|drop[- ]?off|pick ?up|verify ).*");

    static List<String> extractFoodItems(List<String> labels) {
        return extractFoodItems(labels, "", "", false);
    }

    static List<String> extractFoodItems(List<String> labels, String storeName,
                                         String customerFirstName, boolean allowUnheaded) {
        List<String> items = new ArrayList<>();
        if (labels == null || labels.isEmpty()) return items;
        String storeLower = storeName == null ? "" : storeName.trim().toLowerCase(Locale.US);
        boolean underItemsHeading = false;
        int afterHeadingCount = 0;
        boolean expectSplitItem = false;
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            if (raw.isEmpty()) continue;
            if (ITEM_HEADING.matcher(raw).matches()) {
                underItemsHeading = true;
                afterHeadingCount = 0;
                expectSplitItem = false;
                continue;
            }
            if (STANDALONE_QTY.matcher(raw).matches()) {
                expectSplitItem = true;
                continue;
            }
            if (expectSplitItem) {
                expectSplitItem = false;
                if (plausibleFoodItem(raw, storeLower, customerFirstName) && !items.contains(raw)) {
                    items.add(raw);
                    if (items.size() >= MAX_ITEMS) break;
                }
                continue;
            }
            if (NOT_FOOD_ITEM.matcher(raw).matches() || DASHER_REMINDER.matcher(raw).matches()) {
                if (underItemsHeading && afterHeadingCount > 0) underItemsHeading = false;
                continue;
            }
            Matcher qty = QTY_ITEM.matcher(raw);
            if (qty.matches()) {
                String name = qty.group(3).trim();
                if (plausibleFoodItem(name, storeLower, customerFirstName) && !items.contains(name)) {
                    items.add(name);
                    if (items.size() >= MAX_ITEMS) break;
                }
                continue;
            }
            Matcher trailing = TRAILING_QTY.matcher(raw);
            if (trailing.matches()) {
                String name = trailing.group(1).trim();
                if (plausibleFoodItem(name, storeLower, customerFirstName) && !items.contains(name)) {
                    items.add(name);
                    if (items.size() >= MAX_ITEMS) break;
                }
                continue;
            }
            if (underItemsHeading && afterHeadingCount < 10) {
                afterHeadingCount++;
                if (plausibleFoodItem(raw, storeLower, customerFirstName)
                        && !FoodEmoji.matchFoods(raw).isEmpty() && !items.contains(raw)) {
                    items.add(raw);
                    if (items.size() >= MAX_ITEMS) break;
                }
            } else if (allowUnheaded && plausibleFoodItem(raw, storeLower, customerFirstName)
                    && !FoodEmoji.matchFoods(raw).isEmpty() && !items.contains(raw)) {
                items.add(raw);
                if (items.size() >= MAX_ITEMS) break;
            }
        }
        return items;
    }

    private static boolean plausibleFoodItem(String name, String storeLower, String customerFirstName) {
        if (name == null) return false;
        String trimmed = name.trim();
        if (trimmed.length() < 3 || trimmed.length() > 80) return false;
        if (trimmed.contains("$") || NOT_FOOD_ITEM.matcher(trimmed).matches()
                || DASHER_REMINDER.matcher(trimmed).matches()) {
            return false;
        }
        String lower = trimmed.toLowerCase(Locale.US);
        if (!storeLower.isEmpty() && (lower.equals(storeLower) || lower.startsWith(storeLower + " (")
                || lower.startsWith(storeLower + " #"))) {
            return false;
        }
        if (looksLikeCustomer(trimmed, customerFirstName)) return false;
        String masked = PersonalText.mask(trimmed);
        return !masked.contains(PersonalText.ADDRESS) && !masked.contains(PersonalText.PHONE)
                && !masked.contains(PersonalText.EMAIL) && !masked.contains(PersonalText.CARD);
    }

    static DropoffStyle extractDropoffStyle(List<String> labels) {
        if (labels == null) return DropoffStyle.UNKNOWN;
        for (String rawLabel : labels) {
            String lower = cleanLower(rawLabel);
            if (lower.contains("leave it at the door") || lower.contains("leave at door")
                    || lower.contains("leave at my door") || lower.contains("leave at the door")
                    || lower.contains("leave by the door") || lower.contains("take photo of drop-off")) {
                return DropoffStyle.LEAVE_AT_DOOR;
            }
            if (lower.contains("hand it to me") || lower.contains("hand it to customer")
                    || lower.contains("hand it to the customer") || lower.contains("handed order to customer")
                    || lower.contains("meet at door") || lower.contains("meet outside")) {
                return DropoffStyle.HAND_TO_ME;
            }
        }
        return DropoffStyle.UNKNOWN;
    }

    /** Extracts ONLY a genuine live ETA (never DoorDash's "Deliver by" deadline or bare prep/wait minutes). */
    static String extractEta(List<String> labels) {
        if (labels == null) return "";
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            Matcher at = ETA_TIME.matcher(raw);
            if (at.find()) return at.group(1).trim().toUpperCase(Locale.US);
        }
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            Matcher mins = ETA_MINUTES.matcher(raw);
            if (mins.find()) {
                String g = mins.group(1) != null ? mins.group(1) : mins.group(2);
                if (g != null) {
                    int m = Integer.parseInt(g);
                    if (m >= 1 && m <= 60) return m + " min";
                }
            }
        }
        return "";
    }

    static boolean showsAny(List<String> labels, List<String> exactOrContains, List<String> prefixes) {
        if (labels == null) return false;
        for (String rawLabel : labels) {
            String lower = cleanLower(rawLabel);
            if (lower.isEmpty()) continue;
            if (exactOrContains != null) {
                for (String marker : exactOrContains) {
                    if (lower.equals(marker) || lower.contains(marker)) return true;
                }
            }
            if (prefixes != null) {
                for (String prefix : prefixes) {
                    if (lower.startsWith(prefix)) return true;
                }
            }
        }
        return false;
    }

    private static boolean showsExact(List<String> labels, Set<String> exact) {
        if (labels == null || exact == null) return false;
        for (String rawLabel : labels) {
            String lower = cleanLower(rawLabel).replaceAll("[.!?…:]+$", "").trim();
            if (exact.contains(lower)) return true;
        }
        return false;
    }

    /**
     * Whether Dasher's screen proves the dasher has arrived at the pickup store (post-arrival controls), never while
     * it still shows the drive there ({@link #stillHeadingToStore}).
     */
    /** Which of the app's own at-store words {@code labels} matched, for the log; never the label itself. */
    static String atStoreMarker(List<String> labels) {
        for (String marker : AT_STORE_LABELS) {
            if (showsAny(labels, Collections.singletonList(marker), null)) return marker;
        }
        for (String marker : AT_STORE_PREFIXES) {
            if (showsAny(labels, null, Collections.singletonList(marker))) return marker.trim();
        }
        return "none";
    }

    static boolean isAtStoreScreen(List<String> labels) {
        // The drop-off's photo step says "Verify correct order" as well (0.7.37): never a store.
        if (showsDropOffComplete(labels, false)) return false;
        if (isPickupList(labels)) return true;
        return showsAny(labels, AT_STORE_LABELS, AT_STORE_PREFIXES) && !stillHeadingToStore(labels);
    }

    private static final Pattern PICKUP_LIST = Pattern.compile("^you (?:have|'ve got) \\d+ orders to pick up at .*");

    /** Dasher's list of several orders to pick up at the store you are at (0.7.40), shown in place of Arrived at store. */
    static boolean isPickupList(List<String> labels) {
        if (labels == null) return false;
        for (String label : labels) {
            if (label != null && PICKUP_LIST.matcher(label.trim().toLowerCase(Locale.US)).find()) return true;
        }
        return false;
    }

    /** Whether Dasher still shows the drive to the store: its directions, or Arrived at store still to tap (0.6.87). */
    static boolean stillHeadingToStore(List<String> labels) {
        return showsExact(labels, HEADING_TO_STORE_EXACT) || showsAny(labels, null, HEADING_TO_STORE_PREFIXES)
                || isHeadingCard(labels);
    }

    /**
     * The order's own page (0.8.16): "Order for" and Continue, no Directions and no Arrived at store. Dasher shows it
     * after Arrived at store, with none of {@link #AT_STORE_LABELS}, but after Confirm pickup as well: it says you are at
     * the store only behind a tap on Arrived at store.
     */
    static boolean showsOrderPage(List<String> labels) {
        return labels != null && showsExact(labels, Collections.singleton("order for"))
                && showsExact(labels, CONTINUE_LABEL) && !showsExact(labels, Collections.singleton("directions"))
                && isPickupScreen(labels) && !stillHeadingToStore(labels) && !showsArriveControl(labels);
    }

    private static final Set<String> PICKUP_FROM = new HashSet<>(Arrays.asList("pickup from", "pick up from"));
    private static final Set<String> AT_STORE_BUTTONS = new HashSet<>(Arrays.asList("start pickup", "start pick up",
            "start pick-up", "start shopping", "verify items", "complete pickup steps"));

    /**
     * Dasher's card for the drive to a store (0.7.43): "Pickup from", its address and Directions, in all six reports
     * that showed one. It lists what comes later, "... then confirm pickup" too, which read as being at the store: the
     * drive there was then "picked up", and that order got no message at all.
     */
    private static boolean isHeadingCard(List<String> labels) {
        return showsExact(labels, PICKUP_FROM) && showsExact(labels, Collections.singleton("directions"))
                && !showsExact(labels, AT_STORE_BUTTONS);
    }

    private static final Set<String> CONTINUE_LABEL = Collections.singleton("continue");
    private static final Set<String> CALL_LABEL = Collections.singleton("call");

    /** Dasher's screen for the drop-off under way, its map with Call, Directions and Continue (0.7.43); no preview. */
    /** Call, Message and Directions with no pickup page's words (0.7.86). */
    static boolean looksLikeDropoff(List<String> labels) {
        return showsExact(labels, CALL_LABEL) && showsExact(labels, Collections.singleton("directions"))
                && !isPickupScreen(labels) && !isCurrentDashScreen(labels);
    }

    static boolean isDropoffTask(List<String> labels) {
        return labels != null && showsExact(labels, CONTINUE_LABEL) && showsExact(labels, CALL_LABEL)
                && showsExact(labels, Collections.singleton("directions")) && !isPickupScreen(labels);
    }

    /** Whom that screen is for: its own heading, not a name its instructions mention; "" when it is not plain. */
    private static String dropoffTaskName(List<String> labels) {
        String only = "";
        for (String raw : labels) {
            String label = cleanLabel(raw);
            String name = label.toLowerCase(Locale.US).startsWith("deliver to ")
                    ? cleanFirstName(firstWordOf(label.substring("deliver to ".length()))) : personRowName(label);
            if (name.isEmpty() || name.equalsIgnoreCase(only)) continue;
            if (!only.isEmpty()) return "";
            only = name;
        }
        return only;
    }

    /** The customers Dasher's Current dash lists, in its order (0.7.43); empty on any other screen. */
    static List<String> currentDashCustomers(List<String> labels, String self) {
        List<String> tasks = new ArrayList<>();
        if (isCurrentDashScreen(labels)) {
            for (String raw : labels) {
                Matcher task = DASH_TASK.matcher(cleanLabel(raw));
                if (task.matches() && !cleanLabel(raw).toLowerCase(Locale.US).startsWith("pickup for")) {
                    tasks.add("Deliver to " + task.group(1));
                }
            }
        }
        List<String> names = customerNames(tasks, false);
        String own = firstWordOf(self);
        names.removeIf(name -> !own.isEmpty() && name.equalsIgnoreCase(own));
        return names;
    }

    /** Dasher's control for arriving at a store, lower case (a pickup still to mark arrived). */
    private static final Set<String> ARRIVE_CONTROL_LABELS = new HashSet<>(Arrays.asList(
            "arrived at store", "arrived at pickup"));

    /** Whether Dasher's screen offers its Arrived at store (or pickup) control. */
    static boolean showsArriveControl(List<String> labels) {
        return showsExact(labels, ARRIVE_CONTROL_LABELS);
    }

    /**
     * Whether two reads of a store's name are the same store (0.6.88): case, punctuation and a place in parentheses
     * ("Bubbakoo's Burritos (Oakley)", as Dasher's directions name it) aside, or one the start of the other.
     */
    static boolean sameStore(String a, String b) {
        String x = storeKey(a);
        String y = storeKey(b);
        if (x.isEmpty() || y.isEmpty()) return x.equals(y);
        return x.equals(y) || x.startsWith(y + " ") || y.startsWith(x + " ");
    }

    private static String storeKey(String name) {
        if (name == null) return "";
        return name.toLowerCase(Locale.US).replaceAll("\\([^)]*\\)", " ").replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim().replaceAll(" +", " ");
    }

    /** Headings Dasher puts over its customer ("Delivery for" over "Customer"), lower case, ending marks off. */
    private static final Set<String> HIDDEN_NAME_HEADINGS = new HashSet<>(Arrays.asList(
            "delivery for", "deliver to", "order for"));

    /** Whether {@code lower} is a heading Dasher puts over its customer's name or its word for them. */
    static boolean isHiddenNameHeading(String lower) {
        return lower != null && HIDDEN_NAME_HEADINGS.contains(lower);
    }

    /** The cog on Dasher's delivery screen, by its own words, and the title of the list of tasks it opens. */
    static final String CURRENT_DASH = "Current dash";
    private static final Pattern DASH_TASK = Pattern.compile("(?i)^(?:pickup for|deliver to)\\s+(\\S.*)$");

    /**
     * Whether Dasher's own Current dash screen shows (0.7.27, the owner's screenshot of 22 December 2026): its title,
     * "Deliver to Sam P" rows, and "Current task" or "Pause orders after delivery".
     */
    static boolean isCurrentDashScreen(List<String> labels) {
        if (labels == null) return false;
        boolean title = false;
        boolean task = false;
        boolean own = false;
        for (String raw : labels) {
            String label = cleanLabel(raw);
            String lower = label.toLowerCase(Locale.US);
            if (lower.equals("current dash")) title = true;
            else if (lower.equals("current task") || lower.startsWith("pause orders")) own = true;
            else if (DASH_TASK.matcher(label).matches()) task = true;
        }
        return title && task && own;
    }

    /**
     * That screen by its heading and its own Close or Chat (0.7.76), whether it lists a task or not: between orders it has
     * none. The delivery screen, whose cog is called Current dash too, has neither by itself.
     */
    static boolean isDashPage(List<String> labels) {
        if (labels == null) return false;
        boolean title = false;
        boolean own = false;
        for (String raw : labels) {
            String lower = cleanLower(raw);
            title |= lower.equals("current dash");
            own |= lower.equals("close") || lower.equals("chat") || lower.startsWith("pause orders");
        }
        return title && own;
    }

    /** Whether Current dash lists tasks, each with a customer's name, and none of them is {@code name} (0.8.9). */
    static boolean dashNamesOnlyOthers(List<String> labels, String name) {
        if (name == null || name.isEmpty() || !isCurrentDashScreen(labels)) return false;
        int tasks = 0;
        for (String raw : labels) {
            Matcher task = DASH_TASK.matcher(cleanLabel(raw));
            if (!task.matches()) continue;
            List<String> named = customerNames(Collections.singletonList("Deliver to " + task.group(1)), false);
            if (named.isEmpty()) return false;
            for (String one : named) if (one.equalsIgnoreCase(name)) return false;
            tasks++;
        }
        return tasks > 0;
    }

    /** The one customer the Current dash screen's tasks are for, as written, else "" (none named, or several). */
    static String currentDashCustomer(List<String> labels, String self) {
        if (!isCurrentDashScreen(labels)) return "";
        List<String> tasks = new ArrayList<>();
        for (String raw : labels) {
            Matcher task = DASH_TASK.matcher(cleanLabel(raw));
            if (task.matches()) tasks.add("Deliver to " + task.group(1));
        }
        return soleCustomerFirstName(tasks, self);
    }

    /** Whether {@code lower} is the heading and Dasher's word "Customer" in one label ("delivery for customer"). */
    static boolean isHiddenNameRow(String lower) {
        if (lower == null || !lower.endsWith(" customer")) return false;
        return HIDDEN_NAME_HEADINGS.contains(lower.substring(0, lower.length() - " customer".length()).trim());
    }

    /**
     * Whether Dasher shows its word "Customer" where the customer's name goes (0.6.88): "Delivery for" over "Customer",
     * as the owner's report of 13 October 2026 showed on the way to the store; the name shows once you are at it.
     */
    static boolean namesHidden(List<String> labels) {
        return hiddenNameRows(labels) > 0;
    }

    /** How many customer rows show Dasher's word "Customer" in place of a name: two or more are a stacked pickup. */
    static int hiddenNameRows(List<String> labels) {
        if (labels == null) return 0;
        int rows = 0;
        String before = "";
        for (String rawLabel : labels) {
            String lower = cleanLower(rawLabel).replaceAll("[.!?…:]+$", "").trim();
            if (isHiddenNameRow(lower) || (lower.equals("customer") && isHiddenNameHeading(before))) rows++;
            before = lower;
        }
        return rows;
    }

    /**
     * The store Dasher's own directions to a pickup head to (0.6.88; the owner: "floating tab should say restaurant
     * name when in gps view going to restaurant"), or "": the screen must be Dasher's turn-by-turn directions on the
     * pickup leg ("Pick up by", "Pickup instructions"). {@code known}, the store read on the pickup screen, is shown
     * when the directions name no store, or name the same one; else "Heading to X", or the label after "Arriving at".
     * Never an address, a time or a person's name.
     */
    static String pickupNavStore(List<String> labels, String known) {
        if (labels == null || labels.isEmpty()) return "";
        if (!CustomerMessageSender.isInAppNavScreen(labels) && !DasherScene.showsNavigation(labels)) return "";
        if (!showsAny(labels, HEADING_TO_PICKUP_LABELS, HEADING_TO_PICKUP_PREFIXES)) return "";
        if (isActiveDropoffLeg(labels)) return "";
        String fromNav = "";
        String before = "";
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            String lower = raw.toLowerCase(Locale.US);
            String candidate = "";
            if (lower.startsWith("heading to ")) candidate = raw.substring("heading to ".length());
            else if (before.equals("arriving at")) candidate = raw;
            before = lower.replaceAll("[.!?…:]+$", "").trim();
            candidate = candidate.replaceAll("[.!?…]+$", "").trim();
            if (navStoreName(candidate)) {
                fromNav = candidate;
                if (lower.startsWith("heading to ")) break;
            }
        }
        String store = known == null || orderBadge(known) || pickupPlace(known) ? "" : known.trim();
        if (!store.isEmpty() && (fromNav.isEmpty() || sameStore(store, fromNav))) return store;
        return fromNav;
    }

    private static boolean navStoreName(String candidate) {
        if (candidate == null || candidate.length() < 2 || candidate.length() > StoreName.MOST_CHARS) return false;
        if (Character.isDigit(candidate.charAt(0)) || candidate.startsWith("--")) return false;
        String lower = candidate.toLowerCase(Locale.US);
        if (lower.equals("store") || lower.startsWith("store ") || NON_STORE_DESTINATIONS.contains(lower)) return false;
        if (!plausibleStore(candidate)) return false;
        String masked = PersonalText.mask(candidate);
        return !masked.contains(PersonalText.ADDRESS) && !masked.contains(PersonalText.NAME);
    }

    /** Whether Dasher's screen is on the pickup leg (heading to store OR already at store). */
    static boolean isPickupScreen(List<String> labels) {
        return isAtStoreScreen(labels) || showsAny(labels, HEADING_TO_PICKUP_LABELS, HEADING_TO_PICKUP_PREFIXES);
    }

    /** Whether Dasher's screen shows an active post-pickup drop-off leg control (ignoring future preview lines). */
    static boolean isActiveDropoffLeg(List<String> labels) {
        if (labels == null || labels.isEmpty() || isPickupScreen(labels)) return false;
        for (String rawLabel : labels) {
            String lower = cleanLower(rawLabel);
            if (lower.isEmpty() || hasPreviewGuard(lower)) continue;
            for (String active : DROP_OFF_ACTIVE_ROUTE_LABELS) {
                if (lower.equals(active) || lower.contains(active)) return true;
            }
            String trimmed = lower.replaceAll("[.!?…:]+$", "").trim();
            if (DROP_OFF_ACTIVE_ROUTE_EXACT.contains(trimmed)) return true;
        }
        return false;
    }

    /** Whether Dasher's screen positively carries drop-off/customer context (never a pickup screen). */
    static boolean isDropoffScreenContext(List<String> labels) {
        return labels != null && !isPickupScreen(labels)
                && (isActiveDropoffLeg(labels)
                        || showsAny(labels, DROP_OFF_ROUTE_LABELS, DROP_OFF_ROUTE_PREFIXES)
                        || showsDropOffComplete(labels, true));
    }

    private static boolean hasPreviewGuard(String lower) {
        for (String guard : DROP_OFF_PREVIEW_GUARDS) {
            if (lower.contains(guard)) return true;
        }
        return false;
    }

    /** Extracts remaining navigation miles when Dasher is showing turn-by-turn guidance (offline backup guard). */
    private static final Pattern STANDALONE_NAV_MILES = Pattern.compile(
            "(?i)^(?:\\d{1,3}\\s*(?:min|mins|hr|hrs)\\s*[•·(|-]?\\s*)?"
                    + "(\\d{1,3}(?:\\.\\d{1,2})?)\\s*mi(?:les?)?"
                    + "(?:\\s+away|\\s*[•·|)-]?\\s*\\d{1,3}\\s*(?:min|mins))?\\)?$");

    private static final Pattern NAV_FEET = Pattern.compile("(?i)(?<![\\d.,])(\\d{1,4})\\s*(?:ft|feet)\\b");
    private static final Pattern NAV_ARRIVING = Pattern.compile(
            "(?i)arriv|destination|on (?:the|your) (?:right|left)");

    /**
     * Whether Dasher's own turn-by-turn directions say you are at their end (0.6.98): at most {@code maxMiles} to go
     * (in miles or feet) and words of arriving ("Arriving", "Destination", "on the right"). A short distance alone
     * can be the next turn's.
     */
    static boolean navSaysArrived(List<String> labels, double maxMiles) {
        if (labels == null || labels.isEmpty() || !DasherScene.showsNavigation(labels)) return false;
        boolean arriving = false;
        Double near = null;
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            if (raw.isEmpty() || raw.length() > 60) continue;
            if (NAV_ARRIVING.matcher(raw).find()) arriving = true;
            Matcher mi = NAV_MILES.matcher(raw);
            Matcher ft = NAV_FEET.matcher(raw);
            try {
                if (mi.find()) {
                    double miles = Double.parseDouble(mi.group(1));
                    near = near == null ? miles : Math.min(near, miles);
                } else if (ft.find()) {
                    double miles = Integer.parseInt(ft.group(1)) / 5280.0;
                    near = near == null ? miles : Math.min(near, miles);
                }
            } catch (NumberFormatException ignored) {
                // Not a distance.
            }
        }
        return arriving && near != null && near <= maxMiles;
    }

    private static final Pattern NAV_ENDED = Pattern.compile(
            "(?i)you(?:['’]ve| have) arrived|arrived at (?:your |the )?destination");

    /**
     * Whether Dasher's directions, known to be up, are at their end (0.7.20): they say you have arrived, or every
     * distance they show is at most {@code maxMiles} (the next turn's alone, beside a longer way to go, is not).
     */
    static boolean navAtEnd(List<String> labels, double maxMiles) {
        if (labels == null) return false;
        double far = -1;
        boolean at = false;
        boolean soon = false;
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            if (raw.isEmpty() || raw.length() > 60) continue;
            if (NAV_ENDED.matcher(raw).find()) return true;
            // "Arriving at" over the store, "Arriving soon" in place of the time and distance (0.7.22, the owner's
            // screenshot from the drive-through): its end, with no distance anywhere.
            String lower = raw.toLowerCase(Locale.US);
            if (lower.startsWith("arriving at")) at = true;
            if (lower.startsWith("arriving soon")) soon = true;
            Matcher mi = NAV_MILES.matcher(raw);
            while (mi.find()) far = Math.max(far, Double.parseDouble(mi.group(1)));
            Matcher ft = NAV_FEET.matcher(raw);
            while (ft.find()) far = Math.max(far, Integer.parseInt(ft.group(1)) / 5280.0);
        }
        return far < 0 ? at && soon : far <= maxMiles;
    }

    static Double extractRemainingMiles(List<String> labels) {
        if (labels == null || labels.isEmpty()) return null;
        boolean nav = DasherScene.showsNavigation(labels);
        boolean dropoff = !nav && !isPickupScreen(labels) && isDropoffScreenContext(labels);
        if (!nav && !dropoff) return null;
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            if (raw.isEmpty() || raw.length() > 40) continue;
            Matcher m = nav ? NAV_MILES.matcher(raw) : STANDALONE_NAV_MILES.matcher(raw);
            if (m.find()) {
                try {
                    double miles = Double.parseDouble(m.group(1));
                    if (miles >= 0.0 && miles <= 100.0) return miles;
                } catch (NumberFormatException ignored) {
                    // Ignore malformed numbers.
                }
            }
        }
        return null;
    }

    /** Matches genuine drop-off completion screens while ignoring future requirement/instruction previews. */
    private static boolean showsDropOffComplete(List<String> labels, boolean allowExact) {
        if (labels == null || labels.isEmpty()) return false;
        for (String rawLabel : labels) {
            String lower = cleanLower(rawLabel);
            if (lower.isEmpty() || hasPreviewGuard(lower)) continue;
            for (String strong : DROP_OFF_COMPLETE_STRONG) {
                if (lower.equals(strong) || lower.contains(strong)) return true;
            }
            if (allowExact) {
                String trimmed = lower.replaceAll("[.!?…:]+$", "").trim();
                if (DROP_OFF_COMPLETE_EXACT.contains(trimmed)) return true;
            }
        }
        return false;
    }

    static Stage detectStage(List<String> labels, boolean atStoreSeen, boolean leftPickup,
                             long atStoreWaitMs, boolean storeDelayCue) {
        return detectStage(labels, atStoreSeen, leftPickup, atStoreWaitMs, storeDelayCue,
                null, extractRemainingMiles(labels));
    }

    /**
     * Classifies which lifecycle stage Dasher's current delivery screen corresponds to, factoring in actual GPS
     * location relative to the pickup store and customer drop-off destination.
     *
     * <p>Never suggests {@link Stage#ON_THE_WAY} ("picked up") before Dasher has actually moved past pickup
     * (requiring prior {@code leftPickup}, active post-pickup drop-off controls, GPS departure after visiting the
     * store, or GPS arrival at the destination), and hard-blocks {@link Stage#DROP_OFF} while GPS puts the driver at
     * the pickup store or far (> ~0.22 mi) from the customer's drop-off destination.
     */
    static Stage detectStage(List<String> labels, boolean atStoreSeen, boolean leftPickup,
                             long atStoreWaitMs, boolean storeDelayCue,
                             DeliveryLocation.Proximity proximity, Double remainingMiles) {
        if (labels == null || labels.isEmpty()) return null;
        boolean atPickupGps = proximity != null && proximity.isAtPickup();
        boolean leftPickupGps = proximity != null && proximity.hasLeftPickup();
        boolean nearDestGps = proximity != null && proximity.isNearDestination();
        boolean dropOffBlocked = (proximity != null && proximity.blocksDropOff())
                || (remainingMiles != null && remainingMiles >= 0.25);
        boolean waitDue = storeDelayCue || (atStoreSeen && atStoreWaitMs >= WAIT_PROMPT_MS);

        if (isPickupScreen(labels)) {
            if (leftPickup && !atPickupGps) return null;
            return waitDue ? Stage.WAITING_UPDATE : Stage.GREETING;
        }
        boolean dropoffRoute = showsAny(labels, DROP_OFF_ROUTE_LABELS, DROP_OFF_ROUTE_PREFIXES);
        boolean activeDropoffLeg = isActiveDropoffLeg(labels);
        boolean enRouteControls = showsAny(labels, EN_ROUTE_DROPOFF_CONTROLS, null);
        // Never claim "I've picked up" or "dropped off" before Dasher has gone through pickup.
        boolean pickupCompleted = leftPickup || activeDropoffLeg || (atStoreSeen && leftPickupGps) || nearDestGps;
        if (!dropOffBlocked && pickupCompleted) {
            boolean allowExact = (leftPickup || dropoffRoute || nearDestGps) && (!enRouteControls || nearDestGps);
            if (showsDropOffComplete(labels, allowExact)) {
                return Stage.DROP_OFF;
            }
        }
        if (activeDropoffLeg || (dropoffRoute && pickupCompleted)) {
            return Stage.ON_THE_WAY;
        }
        if (dropoffRoute) {
            // Customer preview lines ("Deliver to Sam", "Leave at door", "Deliver by") shown before pickup completes.
            return waitDue ? Stage.WAITING_UPDATE : Stage.GREETING;
        }
        if (atStoreSeen && !leftPickup && waitDue) {
            return Stage.WAITING_UPDATE;
        }
        if (atPickupGps && !leftPickup) {
            return Stage.GREETING;
        }
        return null;
    }

    // ---- Deterministic, factually grounded, concise message composer (zero LLM) ----

    static String compose(Stage stage, DeliveryContext ctx, CustomerMessageStore.Config config,
                          int hourOfDay, int variantOffset) {
        if (stage == null) stage = Stage.GREETING;
        DeliveryContext c = ctx == null ? new DeliveryContext("", "", null, DropoffStyle.UNKNOWN, "",
                false, false, false, false, false, false, 0, 0L) : ctx;
        CustomerMessageStore.Tone tone = config == null ? CustomerMessageStore.Tone.FRIENDLY : config.tone;
        boolean emojiOn = config == null || config.includeEmoji;
        boolean onWayEnabled = config == null || config.stageEnabled(Stage.ON_THE_WAY);
        String dasherName = config == null ? "" : config.dasherName;
        DayPart part = DayPart.ofHour(hourOfDay);

        // Track emojis chosen for this message alongside emojis already used earlier in this conversation so no emoji
        // is ever repeated twice in one conversation (or even twice within one message).
        Set<String> used = new LinkedHashSet<>(c.usedEmojis);
        String name = c.customerFirstName;
        String store = c.storeName;
        int variant = Math.floorMod((int) (c.seed + stage.ordinal() * 7L + variantOffset), VARIANT_COUNT);

        String body;
        switch (stage) {
            case GREETING:
                body = composeGreeting(c, tone, part, emojiOn, onWayEnabled, used, name, store, variant);
                break;
            case WAITING_UPDATE:
                body = composeWaitUpdate(c, tone, emojiOn, used, name, store, variant);
                break;
            case ON_THE_WAY:
                body = composeOnTheWay(c, tone, emojiOn, used, name, store, variant);
                break;
            case ARRIVED:
                body = composeArrived(c, tone, part, emojiOn, used, name, store, variant);
                break;
            case DROP_OFF:
            default:
                body = composeDropOff(c, tone, emojiOn, used, name, variant);
                break;
        }

        // The day's wish, once in a chat: in its first message (0.7.53).
        if (!c.hasPriorMessage && config != null) {
            body = config.holiday.after(body, tone == CustomerMessageStore.Tone.PROFESSIONAL, emojiOn);
        }
        if (!dasherName.isEmpty()) {
            body = body + " – " + dasherName;
        }
        // Your own line, under the drop-off message alone (0.7.70).
        if (stage == Stage.DROP_OFF && config != null && !config.signature.isEmpty()) {
            body = body + "\n" + config.signature;
        }
        return body;
    }

    private static String takeOrderEmoji(DeliveryContext c, boolean emojiOn, Set<String> used, boolean allowPair) {
        if (!emojiOn) return "";
        String picked = FoodEmoji.forOrderExcluding(c.foodItems, c.storeName, c.shopping, used, allowPair);
        if (!picked.isEmpty()) used.addAll(FoodEmoji.extractEmojis(picked));
        return picked;
    }

    private static String takeStageEmoji(boolean emojiOn, Set<String> used, String... candidates) {
        if (!emojiOn) return "";
        String picked = FoodEmoji.pickUnused(used, candidates);
        if (!picked.isEmpty()) used.addAll(FoodEmoji.extractEmojis(picked));
        return picked;
    }

    private static String composeGreeting(DeliveryContext c, CustomerMessageStore.Tone tone, DayPart part,
                                          boolean emojiOn, boolean onWayEnabled, Set<String> used,
                                          String name, String store, int variant) {
        // Only use weather-independent emojis: 👋 always fits; 🌙 only at late night (never assume sunny weather ☀️).
        String openerEmoji = part == DayPart.LATE_NIGHT
                ? takeStageEmoji(emojiOn, used, "🌙", "👋")
                : takeStageEmoji(emojiOn, used, "👋");
        // Pick one primary factually-justified order emoji here (reserving any secondary read item emoji for later).
        // Several orders (0.7.16): the items and the store read may be another customer's.
        String foodEmoji = c.stacked ? "" : takeOrderEmoji(c, emojiOn, used, false);

        String salutation = greetingOpener(tone, part, openerEmoji, name, variant);
        if (c.stacked) return salutation + " " + severalOrdersHello(tone, variant);
        String emojiTail = foodEmoji.isEmpty() ? "" : " " + foodEmoji;

        // At the store only by Dasher's screen or a precise fix (0.6.87: a coarse fix spans a mile and a half).
        boolean atStoreNow = c.arrivedAtStore
                || (c.proximity != null && c.proximity.isAtPickup() && c.proximity.preciseFix);
        // On the way there the first message has the customer's name and the one at the store has the store's (0.7.39,
        // the owner: "let's use customer name in first message and store name in arrived at store message").
        if (!atStoreNow && !c.activelyShopping) store = "";
        String orderPhrase = store.isEmpty() ? "your order" : "your " + store + " order";
        String atPlace = store.isEmpty() || !plausibleStore(store) ? "the store" : store;
        String action;
        if (c.shopping && c.shopLate && (c.activelyShopping || atStoreNow)) {
            action = "At " + atPlace + " for your order" + emojiTail
                    + (tone == CustomerMessageStore.Tone.PROFESSIONAL ? "." : "!");
        } else if (c.shopping) {
            if (c.activelyShopping) {
                action = tone == CustomerMessageStore.Tone.PROFESSIONAL
                        ? "Shopping " + orderPhrase + " now" + emojiTail + "; I'll message if anything needs a sub."
                        : "Shopping " + orderPhrase + " now" + emojiTail + " — I'll text if anything's out!";
            } else if (atStoreNow) {
                action = tone == CustomerMessageStore.Tone.PROFESSIONAL
                        ? "At " + atPlace + " starting your order" + emojiTail + "; I'll message if anything needs a sub."
                        : "At " + atPlace + " starting your shop" + emojiTail + " — I'll text if anything's out!";
            } else {
                action = tone == CustomerMessageStore.Tone.PROFESSIONAL
                        ? "Heading to " + atPlace + " to shop your order" + emojiTail + "."
                        : "Heading to " + atPlace + " to shop your order" + emojiTail + "!";
            }
        } else if (atStoreNow) {
            // Already at the pickup store: never claim we are still "heading over".
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                action = variant == 0
                        ? "At " + atPlace + " to pick up your order" + emojiTail + "."
                        : "Arrived at " + atPlace + " for your order" + emojiTail + ".";
            } else if (tone == CustomerMessageStore.Tone.CASUAL) {
                action = variant == 0
                        ? "At " + atPlace + " grabbing your order" + emojiTail + "!"
                        : variant == 1
                        ? "Here at " + atPlace + " for your order" + emojiTail + "!"
                        : "At " + atPlace + " for your order" + emojiTail + "!";
            } else {
                action = variant == 0
                        ? "At " + atPlace + " picking up your order" + emojiTail + "!"
                        : variant == 1
                        ? "Here at " + atPlace + " for your order" + emojiTail + "!"
                        : "At " + atPlace + " to pick up your order" + emojiTail + "!";
            }
        } else if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            action = variant == 0
                    ? "Heading to pick up " + orderPhrase + emojiTail + "."
                    : "On my way to pick up your order" + emojiTail + ".";
        } else if (tone == CustomerMessageStore.Tone.CASUAL) {
            action = variant == 0
                    ? "Heading over for your order" + emojiTail + "!"
                    : variant == 1
                    ? "On my way to pick up " + orderPhrase + emojiTail + "!"
                    : "Going to grab " + orderPhrase + emojiTail + "!";
        } else {
            action = variant == 0
                    ? "Heading to pick up " + orderPhrase + emojiTail + "!"
                    : variant == 1
                    ? "On my way to pick up your order" + emojiTail + "!"
                    : "Heading over for " + orderPhrase + emojiTail + "!";
        }

        return salutation + " " + action;
    }

    /**
     * The hello on a trip with several orders (0.7.16; the owner: "it says I was heading there when I wasn't because I
     * haven't picked up the first one yet"): which pickup comes first is not known, so it claims no store and no
     * heading there.
     */
    private static String severalOrdersHello(CustomerMessageStore.Tone tone, int variant) {
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            return "I've accepted your order. This trip has more than one order, so I'll pick yours up as soon as I can.";
        }
        return variant == 0
                ? "I've accepted your order! This trip has more than one order, so I'll pick yours up as soon as I can."
                : "I'm your Dasher! I have more than one order on this trip, and I'll pick yours up as soon as I can.";
    }

    /**
     * You are at the store (0.6.87). Only what Dasher showed: the store's name, a read item's emoji, shopping. The
     * chat's first message greets and says what it is about; a later one adds only what is new (0.7.26, the owner,
     * with a chat saying "your order" three times and hello twice: "wording is too redundant").
     */
    private static String composeArrived(DeliveryContext c, CustomerMessageStore.Tone tone, DayPart part,
                                         boolean emojiOn, Set<String> used, String name, String store,
                                         int variant) {
        if (c.hasPriorMessage) return arrivedAgain(c, tone, emojiOn, used, store, variant);
        String openerEmoji = takeStageEmoji(emojiOn, used, "👋", "📍");
        String foodEmoji = c.stacked ? "" : takeOrderEmoji(c, emojiOn, used, false);
        String salutation = greetingOpener(tone, part, openerEmoji, name, variant);
        String atPlace = store.isEmpty() || !plausibleStore(store) ? "the store" : store;
        String emojiTail = foodEmoji.isEmpty() ? "" : " " + foodEmoji;
        String action;
        if (c.shopping && c.shopLate) {
            action = "I'm at " + atPlace + " for your order" + emojiTail
                    + (tone == CustomerMessageStore.Tone.PROFESSIONAL ? "." : "!");
        } else if (c.shopping) {
            action = tone == CustomerMessageStore.Tone.PROFESSIONAL
                    ? "I'm at " + atPlace + " to shop your order" + emojiTail + "; I'll message if anything needs a sub."
                    : "I'm at " + atPlace + " to shop your order" + emojiTail + " — I'll text if anything's out!";
        } else if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            action = variant == 0
                    ? "I've arrived at " + atPlace + " for your order" + emojiTail + "."
                    : "I'm at " + atPlace + " picking up your order" + emojiTail + ".";
        } else if (tone == CustomerMessageStore.Tone.CASUAL) {
            action = variant == 0
                    ? "I'm at " + atPlace + " for your order" + emojiTail + "!"
                    : variant == 1
                    ? "I'm at " + atPlace + " grabbing your order" + emojiTail + "!"
                    : "Here at " + atPlace + " for your order" + emojiTail + "!";
        } else {
            action = variant == 0
                    ? "I'm at " + atPlace + " picking up your order" + emojiTail + "!"
                    : variant == 1
                    ? "I'm at " + atPlace + " for your order" + emojiTail + "!"
                    : "Here at " + atPlace + " for your order" + emojiTail + "!";
        }
        return salutation + " " + action;
    }

    /**
     * Where you are, in a chat that already has a message of yours: the store's name once in a chat (0.7.31, the
     * owner: "it's using the restaurant name redundantly in the message conversation"), then words that fit a
     * restaurant and a shop alike.
     */
    private static String placeAgain(DeliveryContext c, String store) {
        if (c.storeNamed) return c.shopping ? "the store" : "the pickup spot";
        return store.isEmpty() || !plausibleStore(store) ? "the store" : store;
    }

    /** The arrived message in a chat that already has one of yours. */
    private static String arrivedAgain(DeliveryContext c, CustomerMessageStore.Tone tone, boolean emojiOn,
                                       Set<String> used, String store, int variant) {
        boolean formal = tone == CustomerMessageStore.Tone.PROFESSIONAL;
        String atPlace = placeAgain(c, store);
        String pin = takeStageEmoji(emojiOn, used, "📍");
        String end = (formal ? "." : "!") + (pin.isEmpty() ? "" : " " + pin);
        if (c.shopping) {
            return "At " + atPlace + " now" + end + (c.shopLate ? "" : formal ? " I'll message if anything needs a sub."
                    : " I'll text if anything's out.");
        }
        // With several orders the hello named no store, so this says it is theirs.
        if (c.stacked) return "I'm at " + atPlace + " now for your order" + end;
        if (formal) return (variant == 0 ? "I've arrived at " + atPlace : "I'm at " + atPlace + " now") + end;
        return (variant == 0 ? "Made it to " + atPlace : variant == 1 ? "I'm at " + atPlace + " now"
                : "At " + atPlace + " now") + end;
    }

    private static String composeWaitUpdate(DeliveryContext c, CustomerMessageStore.Tone tone,
                                            boolean emojiOn, Set<String> used, String name, String store, int variant) {
        String place = placeAgain(c, store);
        String placeIs = c.storeNamed ? "they're" : place + " is";
        String placeIsCap = c.storeNamed ? "They're" : (store.isEmpty() ? "The store" : store) + " is";
        // Neutral wait icons only (never assume a kitchen chef 👨‍🍳 on retail/grocery/pharmacy pickups).
        String waitEmoji = takeStageEmoji(emojiOn, used, "⏳", "⏱️");
        // Only use a food emoji if Greeting was never sent (and it hasn't been used yet).
        String foodEmoji = !c.hasPriorMessage && !c.stacked ? takeOrderEmoji(c, emojiOn, used, false) : "";
        String emojiTail = joinEmoji(foodEmoji, waitEmoji);
        String waited = c.waitMinutes >= 5 ? " (" + c.waitMinutes + " min)" : "";
        String firstHi = !c.hasPriorMessage && !name.isEmpty()
                ? (tone == CustomerMessageStore.Tone.PROFESSIONAL ? "Hello " + name + ". " : "Hi " + name + "! ")
                : "";
        String headOut = c.stacked ? "heading out" : "on my way";
        String theirs = c.hasPriorMessage ? "it" : "your order";

        // Stick strictly to facts observed on screen: never claim "busy" or "slow line" unless Dasher literally showed it.
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (c.storeSaysBusy) {
                return firstHi + "Update: " + placeIs + " busy; waiting on " + theirs + waited + emojiTail + ".";
            }
            if (c.storeSaysNotReady) {
                return firstHi + "Update: " + placeIs + " still getting " + theirs + " ready" + waited + emojiTail + ".";
            }
            return firstHi + "Update: still waiting at " + place + waited + emojiTail + ".";
        }
        if (c.storeSaysBusy) {
            return firstHi + placeIsCap + " busy" + waited + emojiTail + " — " + headOut + " once ready!";
        }
        if (c.storeSaysNotReady) {
            return firstHi + placeIsCap + " still getting " + theirs + " ready" + waited + emojiTail + " — " + headOut + " once ready!";
        }
        if (variant == 1) {
            return firstHi + "Still at " + place + waited + emojiTail + " — " + headOut + " once ready!";
        }
        return firstHi + "Still waiting at " + place + waited + emojiTail + " — " + headOut + " once ready!";
    }

    private static String composeOnTheWay(DeliveryContext c, CustomerMessageStore.Tone tone,
                                          boolean emojiOn, Set<String> used, String name, String store, int variant) {
        String orderPhrase = store.isEmpty() ? "your order"
                : (c.hasPriorMessage ? "your order" : "your " + store + " order");
        // Only pair an unused emoji genuinely matched from THIS customer's order items/store, plus a fresh travel icon.
        String unusedOrderEmoji = c.stacked || c.hasPriorMessage ? "" : takeOrderEmoji(c, emojiOn, used, false);
        String travelEmoji = takeStageEmoji(emojiOn, used, "🚗", "🛣️", "📍");
        String emojiTail = joinEmoji(unusedOrderEmoji, travelEmoji);

        String etaClause = "";
        if (!c.etaText.isEmpty()) {
            etaClause = " ETA ~" + c.etaText + ".";
        }
        // Several orders: "on my way", and when, only once Dasher's delivery screen has this customer as the stop you
        // drive to (0.7.24; the owner: "it told a customer there "may be" another stop before theirs but the app has
        // the information"). Until then another may come first (0.7.16), so it says neither, and does not guess.
        if (c.hasPriorMessage) return onTheWayAgain(c, tone, travelEmoji, etaClause, variant);
        if (c.stacked) {
            boolean formal = tone == CustomerMessageStore.Tone.PROFESSIONAL;
            String hi = c.hasPriorMessage ? "" : formal ? (name.isEmpty() ? "Hello. " : "Hello " + name + ". ")
                    : (name.isEmpty() ? "Hi! " : "Hi " + name + "! ");
            String end = formal ? "." : "!" + (travelEmoji.isEmpty() ? "" : " " + travelEmoji);
            return hi + (c.nextStop
                    ? "On my way with your order" + end + " You're my next stop." + etaClause
                    : "Picked up your order" + end + " I have more than one order on this trip, so I'll be there as "
                            + "soon as I can.")
                    + (c.sentWaitUpdate ? formal ? " Thanks for waiting." : " Thanks for waiting!" : "");
        }

        // Acknowledge a prior store-wait update truthfully without assuming counter handoff vs shelf/checkout.
        if (c.sentWaitUpdate) {
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                return "Picked up your order and on the way" + emojiTail + "." + etaClause + " Thanks for waiting.";
            }
            return "Got your order, on my way!" + emojiTail + etaClause + " Thanks for waiting!";
        }

        // Open with name only if no Greeting was sent yet.
        String opener = !c.hasPriorMessage
                ? (tone == CustomerMessageStore.Tone.PROFESSIONAL
                        ? (name.isEmpty() ? "Hello. " : "Hello " + name + ". ")
                        : (name.isEmpty() ? "Hi! " : "Hi " + name + "! "))
                : "";

        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            String base = variant == 0
                    ? opener + "Picked up " + orderPhrase + " and on the way" + emojiTail + "."
                    : opener + "Left " + (store.isEmpty() ? "pickup" : store) + " with your order" + emojiTail + ".";
            return base + etaClause;
        }
        if (tone == CustomerMessageStore.Tone.CASUAL) {
            String base = variant == 0
                    ? opener + "On my way with " + orderPhrase + "!" + emojiTail
                    : variant == 1
                    ? opener + "Picked up " + orderPhrase + ", heading over!" + emojiTail
                    : opener + "Headed your way with " + orderPhrase + "!" + emojiTail;
            return base + etaClause;
        }
        String base = variant == 0
                ? opener + "On my way with " + orderPhrase + "!" + emojiTail
                : variant == 1
                ? opener + "Picked up " + orderPhrase + " — heading over!" + emojiTail
                : opener + "Got " + orderPhrase + ", headed your way!" + emojiTail;
        return base + etaClause;
    }

    /** "On my way" in a chat that already has one of yours (0.7.26): never "your order" again, nor a second hello. */
    private static String onTheWayAgain(DeliveryContext c, CustomerMessageStore.Tone tone, String travelEmoji,
                                        String etaClause, int variant) {
        boolean formal = tone == CustomerMessageStore.Tone.PROFESSIONAL;
        String end = (formal ? "." : "!") + (travelEmoji.isEmpty() ? "" : " " + travelEmoji);
        String thanks = c.sentWaitUpdate ? formal ? " Thanks for waiting." : " Thanks for waiting!" : "";
        if (c.stacked) {
            return (c.nextStop ? "You're my next stop, heading your way" + end + etaClause
                    : "Picked yours up" + end + " I have more than one order, so I'll be there as soon as I can.") + thanks;
        }
        String said = formal ? (variant == 0 ? "Picked up and on the way" : "Picked up, heading to you now")
                : variant == 0 ? "Got it, heading your way"
                : variant == 1 ? "Picked up, heading to you now" : "All picked up, see you soon";
        return said + end + etaClause + thanks;
    }

    /**
     * After the drop-off, whether handed over or left (0.7.69; the owner: "shouldn't inform the customer I just dropped
     * off their order if I handed it to them"): thanks alone, never where or how it was delivered.
     */
    private static String composeDropOff(DeliveryContext c, CustomerMessageStore.Tone tone, boolean emojiOn,
                                         Set<String> used, String name, int variant) {
        boolean formal = tone == CustomerMessageStore.Tone.PROFESSIONAL;
        String opener = c.hasPriorMessage || name.isEmpty() ? "" : formal ? "Hello " + name + ". " : "Hi " + name + "! ";
        if (formal) return opener + "Thank you. It was a pleasure delivering for you.";
        String emoji = takeStageEmoji(emojiOn, used, "\uD83D\uDE4C", "\u2728");
        return opener + (variant == 0 ? "Thank you! It was a pleasure delivering for you!"
                : variant == 1 ? "Thanks so much! It was a pleasure delivering for you!"
                : "Thank you! Happy to deliver for you!") + (emoji.isEmpty() ? "" : " " + emoji);
    }

    private static String joinEmoji(String first, String second) {
        String a = first == null ? "" : first;
        String b = second == null ? "" : second;
        if (a.isEmpty() && b.isEmpty()) return "";
        if (a.isEmpty()) return " " + b;
        if (b.isEmpty()) return " " + a;
        return " " + a + b;
    }

    private static String greetingOpener(CustomerMessageStore.Tone tone, DayPart part, String openerEmoji,
                                         String name, int variant) {
        String who = name.isEmpty() ? "" : " " + name;
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (part == DayPart.MORNING) return "Good morning" + who + ".";
            if (part == DayPart.AFTERNOON) return "Good afternoon" + who + ".";
            return "Hello" + who + ".";
        }
        String wave = openerEmoji.isEmpty() ? "" : " " + openerEmoji;
        if (part == DayPart.MORNING && variant != 2) return "Morning" + who + "!" + wave;
        if (tone == CustomerMessageStore.Tone.CASUAL) {
            return (variant == 1 ? "Hey" : "Hi") + who + "!" + wave;
        }
        return (variant == 0 ? "Hi" : variant == 1 ? "Hey" : "Hi") + who + "!" + wave;
    }

    private static final Pattern BARE_GREETING = Pattern.compile("^(Hi|Hey|Hello|Morning|Good \\p{L}+)(?=[!.])");

    /** {@code message} with its opening "Hi!" made "Hi Sam!"; as it is when it greets no one or {@code name} is not one. */
    static String greetByName(String message, String name) {
        String who = name == null ? "" : name.trim();
        if (message == null || !who.matches("\\p{L}[\\p{L}'’-]{1,19}")) return message;
        // A chat's title is matched in lower case.
        if (who.equals(who.toLowerCase(Locale.US))) {
            StringBuilder cased = new StringBuilder(who);
            for (int i = 0; i < cased.length(); i++) {
                if (i == 0 || cased.charAt(i - 1) == '-') cased.setCharAt(i, Character.toUpperCase(cased.charAt(i)));
            }
            who = cased.toString();
        }
        return BARE_GREETING.matcher(message).replaceFirst("$1 " + Matcher.quoteReplacement(who));
    }

    static String contextHint(Stage stage, DeliveryContext c, boolean emojiOn, int hourOfDay) {
        List<String> parts = new ArrayList<>();
        if (!c.storeName.isEmpty()) {
            String icon = emojiOn ? FoodEmoji.forOrder(c.foodItems, c.storeName, c.shopping) : "";
            parts.add(icon.isEmpty() ? c.storeName : c.storeName + " " + icon);
        } else if (emojiOn) {
            String icon = FoodEmoji.forOrder(c.foodItems, c.storeName, c.shopping);
            if (!icon.isEmpty()) parts.add(icon);
        }
        String gpsBadge = c.proximity == null ? "" : c.proximity.statusBadge(stage);
        if (c.shopping) parts.add(c.activelyShopping ? "Shopping" : "Shop & Deliver");
        else if (stage == Stage.GREETING && c.arrivedAtStore && !gpsBadge.startsWith("At pickup")) {
            parts.add("At store");
        }
        if (!gpsBadge.isEmpty()) parts.add(gpsBadge);
        if (c.stacked) parts.add("Stacked");
        if (stage == Stage.WAITING_UPDATE && c.waitMinutes >= 5) parts.add(c.waitMinutes + " min wait");
        else if (stage == Stage.WAITING_UPDATE && c.storeSaysBusy) parts.add("Store busy");
        else if (stage == Stage.WAITING_UPDATE && c.storeSaysNotReady) parts.add("Still preparing");
        if (stage == Stage.ON_THE_WAY && !c.etaText.isEmpty()) parts.add("ETA " + c.etaText);
        if (stage == Stage.DROP_OFF && c.dropoffStyle == DropoffStyle.LEAVE_AT_DOOR) {
            parts.add("Leave at door");
        } else if (stage == Stage.DROP_OFF && c.dropoffStyle == DropoffStyle.HAND_TO_ME) {
            parts.add("Hand to customer");
        }
        if (parts.isEmpty()) return stage.subtitle;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) out.append(" · ");
            out.append(parts.get(i));
        }
        return out.toString();
    }

    static Prompt buildPrompt(Stage stage, DeliveryContext c, CustomerMessageStore.Config config,
                              int hourOfDay, int variantOffset, boolean alreadySent) {
        String badge = c.customerFirstName.isEmpty() ? stage.title : stage.title + " · " + c.customerFirstName;
        String hint = contextHint(stage, c, config == null || config.includeEmoji, hourOfDay);
        String msg = compose(stage, c, config, hourOfDay, variantOffset);
        int shownIndex = Math.floorMod(variantOffset, VARIANT_COUNT);
        return new Prompt(stage, badge, hint, msg, shownIndex, VARIANT_COUNT, alreadySent, c.customerFirstName);
    }

    static int currentLocalHour() {
        return Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    }

    private static String cleanLabel(String raw) {
        return raw == null ? "" : OfferEvidence.normalize(raw).trim();
    }

    private static String cleanLower(String raw) {
        return raw == null ? cleanLowerNow(null) : LOWERED.of(raw);
    }

    private static final LabelMemo LOWERED = new LabelMemo(CustomerMessages::cleanLowerNow);

    private static String cleanLowerNow(String raw) {
        return cleanLabel(raw).replace('’', '\'').toLowerCase(Locale.US);
    }

    // ---- Stateful in-memory delivery lifecycle tracker (scanner thread) ----

    /** What Automate dash steps does next (0.6.87): a message (then directions, or not), or directions alone. */
    static final class AutoStep {
        final Stage stage;
        /** The message to send; null for directions alone. */
        final Prompt prompt;
        /** Whether GPS directions open after it (always for directions alone). */
        final boolean directions;
        /**
         * The acknowledgement of an order accepted during this delivery, to its newly named customer (0.6.98): sent
         * by itself, no directions, and nothing of the current customer's steps marked.
         */
        final boolean newOrder;

        private AutoStep(Stage stage, Prompt prompt, boolean directions) {
            this(stage, prompt, directions, false);
        }

        private AutoStep(Stage stage, Prompt prompt, boolean directions, boolean newOrder) {
            this.stage = stage;
            this.prompt = prompt;
            this.directions = directions;
            this.newOrder = newOrder;
        }

        static AutoStep newOrder(Prompt prompt) {
            return new AutoStep(prompt.stage, prompt, false, true);
        }

        static AutoStep message(Prompt prompt, boolean directions) {
            return new AutoStep(prompt.stage, prompt, directions);
        }

        static AutoStep directions(Stage stage) {
            return new AutoStep(stage, null, true);
        }
    }

    /**
     * Tracks one active delivery's messaging state strictly in memory. Enforces factual grounding (GPS proximity
     * relative to pickup and destination, post-arrival store timing, fresh live ETA, clean per-customer isolation),
     * monotonic stage progression per customer (with GPS/pickup self-healing against premature drop-off), and
     * conversation-wide emoji uniqueness, with no inter-message cooldown blocking quick transitions. Never persists
     * customer names, food items, addresses, coordinates, or messages.
     */
    static final class Tracker {
        private boolean active;
        private long seed;
        private long atStoreSinceMs = -1;
        private boolean arrivedAtStore;
        private boolean activelyShopping;
        /** Dasher showed this shop under way at this store: an item under Done, the checkout, the receipt (0.7.65). */
        private boolean shopMoved;
        private boolean leftPickup;
        private String customerFirstName = "";
        private String storeName = "";
        private final List<String> foodItems = new ArrayList<>();
        private DropoffStyle dropoffStyle = DropoffStyle.UNKNOWN;
        private String etaText = "";
        private long etaSeenAt = -1;
        private boolean stacked;
        private boolean shopping;
        private boolean storeSaysNotReady;
        private boolean storeSaysBusy;
        private Stage detectedStage;
        /** When Dasher's screens moved to {@link #detectedStage} (-1: none yet), for {@link #CARD_SETTLE_MS}. */
        private long stageSinceMs = -1;
        private Stage manualStage;
        private DeliveryLocation.Proximity lastProximity;
        /**
         * The delivery's orders, each customer's with its own message ledger (0.7.2, phase 2): what was sent, skipped,
         * started and given up for whom, who was acknowledged, and which store visit had its arrived message.
         */
        private DeliveryModel model = DeliveryModel.EMPTY;
        /** The orders as last logged ({@link #takeOrdersLine}). */
        private String ordersLogged = "";
        /** Whether Automate dash steps is on (0.6.87): its stages go without a card unless it gave up on one. */
        private boolean automating;
        /**
         * Arrival steps (leave directions, tap Arrived at store) run for this pickup: a second only after one Dasher did
         * not take, {@link #ARRIVAL_RETRY_MS} later (0.6.88), {@link #MAX_ARRIVAL_ATTEMPTS} at most.
         */
        private int arrivalAttempts;
        /** When the last arrival step ended without Dasher's at-store screen (-1: none). */
        private long arrivalMissedAt = -1;
        /** Whether Dasher showed "Customer" in place of this delivery's customer's name (0.6.88). */
        private boolean namesHidden;
        /** The customer now followed is an add-on named on the at-store screen beside others (0.6.96). */
        private boolean addOnAtStore;
        /** Until when a name first seen on Dasher's screens is a newly accepted order's customer (0.6.98). */
        private long newOrderUntilMs = -1;
        /** That customer, as written, while their acknowledgement is due ("" for none). */
        private String newOrderName = "";
        /**
         * What Automate dash steps decided not to do, and why, in fixed words (0.6.99: a report could not tell a step
         * skipped from one never considered). Each once per pickup, customer and step; taken by the service.
         */
        private final List<String> stepNotes = new ArrayList<>();
        private final Set<String> stepNoted = new HashSet<>();

        private void skipNote(String key, String text) {
            if (stepNoted.add(pickupLeg + ":" + customerFirstName.toLowerCase(Locale.US) + ":" + key)) {
                stepNotes.add(text);
            }
        }

        /**
         * The hello is due but Dasher's turn-by-turn directions are up (0.6.99): no step acts over them, so it waits;
         * noted once.
         */
        void noteHelloBlockedByDirections() {
            if (active && automating && !leftPickup && !arrivedAtStore && !led().started(Stage.GREETING)
                    && !led().sent(Stage.GREETING) && !led().dismissed(Stage.GREETING)) {
                skipNote("hello-nav", "hello: waiting, Dasher's directions are up (nothing acts over them)");
            }
        }

        /**
         * Whether a message step is due that may go over Dasher's turn-by-turn directions while you are parked
         * (0.7.1; the owner: "it missed the acknowledgement and omw messages so far this dash": he taps Directions
         * by habit as soon as he accepts or picks up). The hello within {@link #HELLO_OVER_DIRECTIONS_MS} of the
         * accept; "On my way" within {@link #ON_THE_WAY_WITHIN_MS} of the pickup, GPS not yet on the drive.
         */
        boolean dueOverDirections(long uptimeMs) {
            return delivery(uptimeMs, null).dueOverDirections();
        }

        /**
         * Dasher's directions window opened by your own tap (0.7.11). On a single order, {@link #DIRECTIONS_PICKUP_MS}
         * or more after you reached the store, that is the pickup confirmed: Dasher routes to the customer only then.
         * Never on a stacked delivery or with an order accepted during it, whose directions may be to another store.
         */
        boolean directionsOpenedAtStore(long uptimeMs) {
            if (!active || !arrivedAtStore || leftPickup || stacked || model.acceptedDuring > 0
                    || atStoreSinceMs < 0 || uptimeMs - atStoreSinceMs < DIRECTIONS_PICKUP_MS
                    || detectedStage == Stage.ON_THE_WAY || detectedStage == Stage.DROP_OFF) {
                return false;
            }
            leftPickup = true;
            detectedStage = Stage.ON_THE_WAY;
            stageSinceMs = uptimeMs;
            model = model.seen(Stage.ON_THE_WAY, uptimeMs).at(phaseNow());
            skipNote("pickup-by-directions", "picked up: Dasher's directions to the customer opened at the store");
            return true;
        }

        /** The step notes since the last call, oldest first. */
        List<String> takeStepNotes() {
            if (stepNotes.isEmpty()) return Collections.emptyList();
            List<String> out = new ArrayList<>(stepNotes);
            stepNotes.clear();
            return out;
        }

        /** Whether the latest delivery screen showed you at the store (the arrived message goes only on it, 0.6.88). */
        private boolean lastScreenAtStore;
        /**
         * Situational guards for automatic messages (0.6.94; the owner: "it sent a heading over message when I was at a
         * drop-off. just need to be situationally accurate and robust"). Dasher's turn-by-turn directions seen on the
         * drop-off leg since the pickup: you were already driving there, so "On my way" has passed its moment.
         */
        private boolean dropoffNavSeen;
        /** The latest screen is Dasher's drop-off completion (photo, hand-off, Complete delivery). */
        private boolean lastScreenAtDropoff;
        /** The customer followed was at their drop-off's last step; and the one followed now comes after such a one. */
        private boolean dropReached;
        private boolean nextDrop;
        /** The accepted offer was one pickup for two customers (three stops). */
        private boolean oneStoreOffer;
        /**
         * A stacked delivery's pickups (0.6.88; the owner: "it's also struggling with multi stop dashes"): the store of
         * the pickup under way, as first read on its own screen; how many pickups came before it; and whether it is
         * the same store's next order (you are there already: nothing to open).
         */
        private String legStore = "";
        /** The next pickup's store, looked at before this one was done (0.7.59); "" for none. */
        private String storeToCome = "";
        private int pickupLeg;
        private boolean legSameStore;
        /** The followed customer's ledger. */
        private DeliveryModel.Ledger led() {
            return model.ledger();
        }

        /**
         * Dasher's screens now follow {@code name}'s order (0.7.2): what was read of the customer followed until now
         * stays with their order, and this one's comes back with theirs (a stacked delivery's customer named again
         * picks up where they were: no message twice, the name only once). On a pickup screen, a customer with no
         * store of their own takes the pickup's.
         */
        private void follow(String name, boolean pickup) {
            boolean returns = pickup && model.returnsTo(name);
            model = model.details(storeName, foodItems, dropoffStyle).follow(name);
            loadDetails();
            if (returns && !legStore.isEmpty() && (storeName.isEmpty() || !sameStore(storeName, legStore))) {
                // Back at this customer's store after a look at the next pickup (0.7.59; the owner's dash of 24 December
                // 2026: Arrived at store was tapped at the second as "the same store's"): that store is still to come.
                storeToCome = legStore;
                legStore = storeName;
                legSameStore = false;
            } else if (pickup && storeName.isEmpty()) {
                storeName = legStore;
            }
        }

        private void loadDetails() {
            DeliveryModel.Order order = model.current;
            storeName = order.store;
            foodItems.clear();
            foodItems.addAll(order.items);
            dropoffStyle = order.style;
        }

        /**
         * The orders in fixed words when they changed since the last call (0.7.2: the log shows each order's phase, no
         * name), else null.
         */
        String takeOrdersLine() {
            if (!active) return null;
            String line = model.describe();
            if (line.equals(ordersLogged)) return null;
            ordersLogged = line;
            return line;
        }

        /** The one name the hello's chat showed when Dasher hid the customer's (0.6.88), lower case; "" for none. */
        private String namelessChatName = "";

        void onOfferAccepted(String offerStore, Integer stops, boolean isShopping, long uptimeMs) {
            if (!active || detectedStage == Stage.DROP_OFF) {
                startNew(uptimeMs);
                freshAcceptAt = uptimeMs;
            }
            if (stops != null && stops >= 3) stacked = true;
            oneStoreOffer = stops != null && stops == 3 && model.acceptedDuring == 0;
            // On stacked offers (multiple possible restaurants), wait for each pickup screen to confirm its own store.
            if (!stacked && offerStore != null && !offerStore.trim().isEmpty()) {
                storeName = offerStore.trim();
            }
            // An offer of several orders may shop for one and pick up the other (0.7.23, the owner: "it sent a shop for
            // your order message but it's taco bell"): each pickup's own screen says which it is.
            if (isShopping && !stacked) shopping = true;
        }

        Prompt onRouteScreen(List<String> labels, long uptimeMs, int hourOfDay,
                             CustomerMessageStore.Config config) {
            return onRouteScreen(labels, uptimeMs, hourOfDay, config, null);
        }

        Prompt onRouteScreen(List<String> labels, long uptimeMs, int hourOfDay,
                             CustomerMessageStore.Config config, DeliveryLocation.Proximity proximity) {
            if (config == null || !config.enabled || labels == null || labels.isEmpty()) return null;
            if (!active) startNew(uptimeMs);
            lastProximity = proximity;
            if (restored) {
                model = model.recognise(soleCustomerFirstName(labels, config.dasherName), salt);
                for (String name : customerNames(labels, false)) model = model.recognise(name, salt);
            }

            boolean atStore = (isAtStoreScreen(labels) || arrivedAtStore && !leftPickup && confirmedLeg != pickupLeg
                    && legKey().equals(pageArrivedLeg) && showsOrderPage(labels)) && !atStoreDoubted;
            boolean pickup = atStore || isPickupScreen(labels);
            lastScreenAtStore = atStore;
            lastScreenAtDropoff = !pickup && showsDropOffComplete(labels, true);
            boolean dropBefore = dropReached;
            if (lastScreenAtDropoff && leftPickup) dropReached = true;
            // A fresh pickup screen after the prior order already reached DROP_OFF is a new delivery even if Dasher
            // skipped the "Finding offers" screen in between. So is one hiding its customer's name after the drop-off
            // leg of a delivery whose customer was named (0.6.88): never that customer's.
            boolean hidden = pickup && !atStore && CustomerMessages.namesHidden(labels);
            if (hidden && sameOrderAgain(labels)) backToStore();
            if (pickup && (completedDropOff() || (hidden && !stacked && !customerFirstName.isEmpty()
                    && (leftPickup || detectedStage == Stage.ON_THE_WAY || detectedStage == Stage.DROP_OFF)))) {
                startNew(uptimeMs);
                lastProximity = proximity;
            }
            if (hidden) namesHidden = true;

            if (showsAny(labels, STACKED_MARKERS, null) || hiddenNameRows(labels) >= 2) stacked = true;
            // Restarted after one store's arrived message, and Dasher now heads to a store: another visit, whose own
            // arrived message is due (a customer who had theirs still gets no second, by their ledger).
            if (restored && pickup && !atStore && !arrivedAtStore && model.arrivedLeg == pickupLeg) {
                pickupLeg++;
                legSameStore = false;
            }

            // An order accepted during this delivery (0.6.98; the owner's dash of 18 December 2026, three orders, one
            // hello): within its window, a customer name Dasher shows for the first time on this delivery, while the
            // customer followed is named, is that order's customer. Their acknowledgement is due.
            if (newOrderUntilMs >= 0 && uptimeMs <= newOrderUntilMs && newOrderName.isEmpty()
                    && !customerFirstName.isEmpty()) {
                String own = firstWordOf(config.dasherName);
                String fresh = "";
                int count = 0;
                for (String name : customerNames(labels, false)) {
                    String key = name.toLowerCase(Locale.US);
                    if ((!own.isEmpty() && name.equalsIgnoreCase(own)) || name.equalsIgnoreCase(customerFirstName)
                            || model.knows(key)) {
                        continue;
                    }
                    fresh = name;
                    count++;
                }
                if (count == 1) {
                    newOrderName = fresh;
                    newOrderUntilMs = -1;
                }
            }

            // A stacked delivery's next pickup (0.6.88): after this delivery was at a store, Dasher heads to one again:
            // another store, or on several orders the same store's next one still to mark arrived. That pickup is
            // tracked afresh: its directions, its arrival and its wait. Its customer, once named, is their own.
            if (pickup && !atStore && arrivedAtStore) {
                String screenStore = extractStoreName(labels, "", customerFirstName);
                boolean otherStore = !screenStore.isEmpty() && (legStore.isEmpty()
                        ? !storeToCome.isEmpty() && sameStore(screenStore, storeToCome)
                                // Unknown after a restart: another store until shown otherwise, its arrival by GPS.
                                || restored && led().sent(Stage.ARRIVED) && showsArriveControl(labels)
                        : !sameStore(screenStore, legStore));
                // One order has one store (0.7.80): its own screen, redrawn without its button right after Confirm pickup, read
                // as another store's, and "on my way" and all after it were lost. A pickup really to come offers its arrival.
                if (otherStore && !stacked && model.acceptedDuring == 0 && !showsArriveControl(labels)) otherStore = false;
                boolean sameStoreNext = !otherStore && stacked && showsArriveControl(labels);
                if (otherStore || sameStoreNext) {
                    startPickupLeg(otherStore ? screenStore : legStore, sameStoreNext);
                }
            }

            // On several orders each pickup's screen decides for its own store (0.7.23); otherwise once seen, it stays.
            if (showsAny(labels, SHOPPING_MARKERS, null)) shopping = true;
            else if (stacked && pickup && !activelyShopping) shopping = false;

            // Only a screen naming one customer can say who the customer is (0.6.84: a list of tasks or a stacked
            // pickup naming several, or the Dasher's own name, no longer switches the conversation to someone else).
            String readCustomer = pickup || DasherScene.showsRoute(labels)
                    ? soleCustomerFirstName(labels, config.dasherName) : "";
            if (!readCustomer.isEmpty() && !customerFirstName.equalsIgnoreCase(readCustomer)) {
                // Switching to a different customer (stacked or back-to-back) clears all per-customer facts so the
                // prior customer's store name, food items, drop-off style, ETA, stages, and emojis never leak over.
                // On a stacked delivery they are kept for that customer's next stop (0.6.88).
                if (!customerFirstName.isEmpty()) {
                    etaText = "";
                    etaSeenAt = -1;
                    storeSaysNotReady = false;
                    storeSaysBusy = false;
                    if (pickup) {
                        leftPickup = false;
                        dropoffNavSeen = false;
                        arrivedAtStore = false;
                        activelyShopping = false;
                        shopMoved = false;
                        atStoreSinceMs = -1;
                    }
                    // The one before was dropped off, and Dasher moves on to this one (0.7.37): the drive that was
                    // seen was to the other door, so "on my way" is still due here.
                    nextDrop = !pickup && leftPickup && dropBefore;
                    if (nextDrop) dropoffNavSeen = false;
                    dropReached = false;
                    detectedStage = null;
                    manualStage = null;
                    if (pickup) {
                        arrivalAttempts = 0;
                        arrivalMissedAt = -1;
                    }
                }
                else if (leftPickup && dropBefore && !pickup) {
                    // The one dropped off never had a name (0.7.43): their record is not the next customer's.
                    model = model.followUnnamed(storeName);
                    nextDrop = true;
                    dropoffNavSeen = false;
                    dropReached = false;
                    detectedStage = null;
                }
                customerFirstName = readCustomer;
                addOnAtStore = false;
                // Acknowledged as a new order already: their order has the hello started, so none goes on their way
                // to the store.
                follow(readCustomer, pickup);
            }

            nextStop = nextStopAfter(labels, pickup);

            // An add-on at the store you are at (0.6.96; the owner: "I accepted an add on order while at the restaurant
            // and it did not attempt to send a message to the new customer"): an at-store screen naming several
            // customers, exactly one of them not yet greeted at this store, switches to that one, whose pickup
            // greeting is then due. Its chat must still be titled with that name before anything is entered.
            if (atStore && readCustomer.isEmpty() && !customerFirstName.isEmpty() && model.acceptedDuring > 0
                    && (led().sent(Stage.ARRIVED) || led().dismissed(Stage.ARRIVED)
                            || led().started(Stage.ARRIVED))) {
                String fresh = "";
                int count = 0;
                String own = firstWordOf(config.dasherName);
                for (String name : customerNames(labels, false)) {
                    if (!own.isEmpty() && name.equalsIgnoreCase(own)) continue;
                    if (name.equalsIgnoreCase(customerFirstName)) continue;
                    if (model.keeps(name)) continue;
                    fresh = name;
                    count++;
                }
                if (count == 1) {
                    String store = storeName;
                    manualStage = null;
                    follow(fresh, true);
                    if (storeName.isEmpty()) storeName = store;
                    model = model.mark(DeliveryModel.Mark.STARTED, Stage.GREETING);
                    customerFirstName = fresh;
                    addOnAtStore = true;
                    detectedStage = null;
                }
            }
            if (atStore) {
                arrivedAtStore = true;
                if (atStoreSinceMs < 0) atStoreSinceMs = uptimeMs;
            }
            if (showsAny(labels, ACTIVE_SHOPPING_LABELS, null) && !stillHeadingToStore(labels) && !atStoreDoubted) {
                shopping = true;
                arrivedAtStore = true;
                activelyShopping = true;
                if (atStoreSinceMs < 0) atStoreSinceMs = uptimeMs;
            }

            if (!stillHeadingToStore(labels) && shopUnderWay(labels)) shopMoved = true;

            // Self-heal accidental premature leftPickup/DROP_OFF if we return to a pickup screen while still at store.
            if (pickup && !led().sent(Stage.ON_THE_WAY) && !led().sent(Stage.DROP_OFF)
                    && (proximity == null || !proximity.hasLeftPickup())) {
                // With its time and its step (0.8.17): kept, the real pickup 2 minutes later was "too late" for "on my way".
                if (leftPickup || detectedStage == Stage.ON_THE_WAY || detectedStage == Stage.DROP_OFF) {
                    model = model.unseen(Stage.ON_THE_WAY).unmark(DeliveryModel.Mark.STARTED, Stage.ON_THE_WAY);
                    skipNote("early-pickup", "a pickup taken in too early, undone: still at the store");
                }
                leftPickup = false;
                dropoffNavSeen = false;
                if (detectedStage == Stage.ON_THE_WAY || detectedStage == Stage.DROP_OFF) {
                    detectedStage = null;
                }
            }
            // Self-heal premature unsent DROP_OFF if live GPS proves we are still at pickup or far from destination.
            if (proximity != null && proximity.blocksDropOff()
                    && detectedStage == Stage.DROP_OFF && !led().sent(Stage.DROP_OFF)) {
                detectedStage = (proximity.isAtPickup() && !leftPickup) ? Stage.GREETING : Stage.ON_THE_WAY;
            }

            // Only read store names on pickup screens (or before leaving pickup) so drop-off labels never overwrite it.
            if (pickup || !leftPickup) {
                String readStore = extractStoreName(labels, storeName, customerFirstName);
                if (!readStore.isEmpty()) storeName = readStore;
                if (pickup && legStore.isEmpty() && !readStore.isEmpty()) legStore = readStore;
            }

            for (String item : extractFoodItems(labels, storeName, customerFirstName, atStore || activelyShopping)) {
                if (foodItems.size() >= MAX_ITEMS) break;
                if (!foodItems.contains(item)) foodItems.add(item);
            }
            DropoffStyle readStyle = extractDropoffStyle(labels);
            if (readStyle != DropoffStyle.UNKNOWN) dropoffStyle = readStyle;

            boolean activeDropoff = !pickup && isActiveDropoffLeg(labels);
            if (!pickup && (leftPickup || activeDropoff)) {
                String readEta = extractEta(labels);
                if (!readEta.isEmpty()) {
                    etaText = readEta;
                    etaSeenAt = uptimeMs;
                } else if (etaSeenAt >= 0 && uptimeMs - etaSeenAt > ETA_FRESH_MS) {
                    etaText = "";
                    etaSeenAt = -1;
                }
            } else if (pickup || !leftPickup) {
                etaText = "";
                etaSeenAt = -1;
            }

            if (showsAny(labels, STORE_NOT_READY_MARKERS, null)) storeSaysNotReady = true;
            if (showsAny(labels, STORE_BUSY_MARKERS, null)) storeSaysBusy = true;

            // Time in the aisles is no wait (0.7.65).
            long atStoreWaitMs = !shopping && atStoreSinceMs >= 0 && uptimeMs >= atStoreSinceMs
                    ? uptimeMs - atStoreSinceMs : 0;
            boolean storeDelayCue = storeSaysNotReady || storeSaysBusy;
            Double remainingMiles = extractRemainingMiles(labels);

            Stage stage = detectStage(labels, atStoreSinceMs >= 0, leftPickup, atStoreWaitMs, storeDelayCue,
                    proximity, remainingMiles);
            // The offer you just took is the order's start (0.7.34): with its customer on Dasher's delivery screen,
            // the hello does not wait for a pickup word to be drawn.
            if (stage == null && detectedStage == null && acceptExpected && !leftPickup && !arrivedAtStore
                    && !nearDestination(proximity) && DasherScene.showsRoute(labels) && !isDropoffScreenContext(labels)
                    && !DasherScene.showsNavigation(labels) && !CustomerMessageSender.isInAppNavScreen(labels)
                    && (hiddenNameRows(labels) >= 1 || !customerFirstName.isEmpty())) {
                stage = Stage.GREETING;
            }
            // Dasher's own directions opened after you reached the store, not to a store (0.7.9; the owner: "it just
            // missed the ... pickedup/omw messages": he confirms the pickup and opens Directions at once, and his
            // drive showed no drop-off screen until 400 m past the store): Dasher routes to the customer only once
            // the pickup is confirmed, so this is the pickup, seen while you are still at the store.
            if (stage != Stage.ON_THE_WAY && stage != Stage.DROP_OFF && !pickup && arrivedAtStore && !leftPickup
                    && (DasherScene.showsNavigation(labels) || CustomerMessageSender.isInAppNavScreen(labels))
                    && !showsAny(labels, HEADING_TO_PICKUP_LABELS, HEADING_TO_PICKUP_PREFIXES)) {
                stage = Stage.ON_THE_WAY;
                skipNote("pickup-by-directions", "picked up: Dasher's directions to the customer opened at the store");
            }
            if (stage == Stage.ON_THE_WAY || stage == Stage.DROP_OFF) {
                leftPickup = true;
            }
            // Driving to the customer under Dasher's directions (0.7.1: directions opened by your habit's tap right
            // after the pickup, while still parked, are not the drive; "On my way" may still go then).
            if (leftPickup && !pickup && (DasherScene.showsNavigation(labels)
                    || CustomerMessageSender.isInAppNavScreen(labels))
                    && (proximity == null || !proximity.hasFix || proximity.hasLeftPickup()
                            || (!Float.isNaN(proximity.speedMps) && proximity.speedMps > MOVING_MPS))) {
                dropoffNavSeen = true;
            }
            if (stage != null) {
                // Monotonic progression per customer (once location guards approve the transition).
                if (detectedStage == null || stage.ordinal() >= detectedStage.ordinal()) {
                    if (stage != detectedStage) stageSinceMs = uptimeMs;
                    detectedStage = stage;
                    model = model.seen(stage, uptimeMs);
                }
            }
            model = model.at(phaseNow());
            return currentPrompt(uptimeMs, hourOfDay, config, proximity);
        }

        /**
         * A stacked delivery's next pickup begins (0.6.88): at {@code store}, or the same store's next order
         * ({@code sameStore}). Its arrival is due again (directions to it too, unless it is the store you are at); what
         * was read at the last store's counter (its wait, its items) is not this pickup's. Messages already sent stay
         * sent: a customer named at this store is switched to, with their own, when Dasher names them.
         */
        private void startPickupLeg(String store, boolean sameStore) {
            pickupLeg++;
            legSameStore = sameStore;
            legStore = store == null ? "" : store;
            storeToCome = "";
            stacked = true;
            nextStop = false;
            arrivedAtStore = false;
            atStoreSinceMs = -1;
            activelyShopping = false;
            shopMoved = false;
            leftPickup = false;
            dropoffNavSeen = false;
            dropReached = false;
            nextDrop = false;
            lastScreenAtDropoff = false;
            arrivalAttempts = 0;
            arrivalMissedAt = -1;
            storeSaysNotReady = false;
            storeSaysBusy = false;
            if (!sameStore) {
                // Another store's order is not the last store's customer's until Dasher names them: that customer's
                // conversation is kept for their own stop, and this pickup starts with none.
                model = model.details(storeName, foodItems, dropoffStyle).followUnnamed(legStore);
                customerFirstName = "";
                loadDetails();
                etaText = "";
                etaSeenAt = -1;
                namesHidden = false;
                namelessChatName = "";
            } else {
                model = model.nextLegSameStore();
            }
            detectedStage = null;
            manualStage = null;
        }

        /** How many pickups of this delivery came before the one under way (0 on a single pickup). */
        int pickupLeg() {
            return pickupLeg;
        }

        /** Whether the pickup under way is the same store's next order (a stacked pickup at the store you are at). */
        boolean pickupLegSameStore() {
            return pickupLeg > 0 && legSameStore;
        }

        /**
         * Milliseconds until a 5-minute actual at-store wait prompt should be re-checked, or -1 if none is pending.
         */
        long nextTimerDelayMs(long uptimeMs, CustomerMessageStore.Config config) {
            if (!active || config == null || !config.enabled || manualStage != null) return -1;
            long settleRem = settleRemainingMs(uptimeMs);
            if (settleRem > 0 && detectedStage != null && config.stageEnabled(detectedStage)
                    && !led().sent(detectedStage) && !led().dismissed(detectedStage)) {
                return settleRem;
            }
            if (!leftPickup && atStoreSinceMs >= 0 && config.stageEnabled(Stage.WAITING_UPDATE)
                    && !led().sent(Stage.WAITING_UPDATE) && !led().dismissed(Stage.WAITING_UPDATE)) {
                long waited = uptimeMs >= atStoreSinceMs ? uptimeMs - atStoreSinceMs : 0;
                long waitRem = Math.max(0, WAIT_PROMPT_MS - waited);
                if (waitRem > 0) return waitRem;
            }
            return -1;
        }

        Prompt currentPrompt(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            return currentPrompt(uptimeMs, hourOfDay, config, lastProximity);
        }

        Prompt currentPrompt(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config,
                             DeliveryLocation.Proximity proximity) {
            if (!active || config == null || !config.enabled) return null;
            if (proximity != null) lastProximity = proximity;
            if (lastProximity != null && lastProximity.blocksDropOff()
                    && detectedStage == Stage.DROP_OFF && !led().sent(Stage.DROP_OFF)) {
                detectedStage = (lastProximity.isAtPickup() && !leftPickup) ? Stage.GREETING : Stage.ON_THE_WAY;
            }
            Stage target = manualStage != null ? manualStage : detectedStage;
            if (target == null) return null;
            boolean ackCard = false;
            if (manualStage == null) {
                // Promote pickup -> WAITING_UPDATE once actual post-arrival store wait time reaches 5 min.
                if (!leftPickup && !shopping && target == Stage.GREETING && atStoreSinceMs >= 0
                        && uptimeMs >= atStoreSinceMs && uptimeMs - atStoreSinceMs >= WAIT_PROMPT_MS
                        && (led().sent(Stage.GREETING) || led().dismissed(Stage.GREETING)
                                || led().sent(Stage.ARRIVED) || led().dismissed(Stage.ARRIVED))) {
                    target = Stage.WAITING_UPDATE;
                    detectedStage = Stage.WAITING_UPDATE;
                }
                // A stacked delivery's card with no customer named could never be sent (0.6.88): none shows.
                if (stacked && customerFirstName.isEmpty()) return null;
                // Automate dash steps (0.6.87) sends the hello, the arrived message and on-my-way itself: their cards
                // show only once it gave up on one; on a stacked delivery too (0.6.88), where it sends them to the
                // customer the screen names alone.
                if (automating && config.autoSend) {
                    if (target == Stage.GREETING && !leftPickup) {
                        Stage auto = arrivedAtStore ? Stage.ARRIVED : Stage.GREETING;
                        if (!led().gaveUp(auto)) return null;
                        // The acknowledgement's card, waiting since the accept (held while you drove), is over once
                        // GPS places you at the store (0.6.96; the owner: "it erroneously wanted to send a greeting
                        // message before clicking arrived at store"): the pickup greeting follows Arrived at store.
                        if (auto == Stage.GREETING && lastProximity != null && lastProximity.isAtPickup()) {
                            return null;
                        }
                        ackCard = auto == Stage.GREETING;
                        // The arrived message's card only while Dasher still shows you at the store (0.6.92; the
                        // owner: "it just had a chat send bubble up for 'hey I'm here at the restaurant' on a screen
                        // after I confirmed pickup").
                        if (auto == Stage.ARRIVED && !lastScreenAtStore) return null;
                        target = auto;
                    } else if ((target == Stage.ON_THE_WAY || target == Stage.WAITING_UPDATE
                            || target == Stage.DROP_OFF)
                            && !led().gaveUp(target)) {
                        return null;
                    }
                }
                // With Automate dash steps the hello before the store is the order acknowledgement: its own switch.
                boolean on = automating && target == Stage.GREETING ? config.acknowledge : config.stageEnabled(target);
                // Cards only with Customer delivery messages on, or for a step's message Automate dash steps could
                // not send (0.6.92).
                boolean stepCard = automating && config.autoSend && (target == Stage.GREETING
                        || target == Stage.ARRIVED || target == Stage.WAITING_UPDATE || target == Stage.ON_THE_WAY);
                if (!config.cards && !stepCard) return null;
                if (!on || led().sent(target) || led().dismissed(target)) {
                    return null;
                }
                // A card for a screen only passing by is never shown (0.6.85): the stage must stand a moment first.
                if (target == detectedStage && settleRemainingMs(uptimeMs) > 0) return null;
                // At the customer's door already (GPS): "on my way" would come too late; the drop-off card follows.
                if (target == Stage.ON_THE_WAY && lastProximity != null && lastProximity.isNearDestination()) {
                    return null;
                }
                // Nor at the drop-off screen, nor once you have driven there under Dasher's directions (0.6.94).
                if (target == Stage.ON_THE_WAY && (lastScreenAtDropoff || dropoffNavSeen)) return null;
                // Nor once GPS places you well along the drive from the store (0.6.97).
                if (target == Stage.ON_THE_WAY && !nextDrop && lastProximity != null
                        && lastProximity.drivenFromPickup()) {
                    return null;
                }
            }
            // The acknowledgement's card names no one, and never says "here at the store".
            if (ackCard) {
                DeliveryContext plain = snapshot(uptimeMs).withoutName();
                return buildPrompt(target, plain, config, hourOfDay, 0, led().sent(target));
            }
            return buildPrompt(target, snapshot(uptimeMs), config, hourOfDay, 0, led().sent(target));
        }

        /** How long until the stage Dasher's screens moved to has stood {@link #CARD_SETTLE_MS} (0: it has). */
        /** How long until Automate dash steps may act on the current stage (0 now). */
        long autoSettleRemainingMs(long uptimeMs) {
            if (stageSinceMs < 0 || uptimeMs < stageSinceMs) return 0;
            return Math.max(0, stageSinceMs + autoSettleMs(detectedStage, arrivedAtStore) - uptimeMs);
        }

        /**
         * How long until the next step may be due by this delivery's own clock (0.7.8): its stage settling, or the
         * arrived message's moment after Dasher's at-store screen; 0 for none. The service looks again then, not at
         * its next timed look.
         */
        long nextStepInMs(long uptimeMs) {
            long auto = autoSettleRemainingMs(uptimeMs);
            long arrived = 0;
            if (active && arrivedAtStore && !leftPickup && atStoreSinceMs >= 0 && uptimeMs >= atStoreSinceMs
                    && !led().started(Stage.ARRIVED) && !led().settled(Stage.ARRIVED)) {
                arrived = Math.max(0, atStoreSinceMs + ARRIVED_SETTLE_MS - uptimeMs);
            }
            if (auto <= 0) return arrived;
            if (arrived <= 0) return auto;
            return Math.min(auto, arrived);
        }

        private long settleRemainingMs(long uptimeMs) {
            if (stageSinceMs < 0 || uptimeMs < stageSinceMs) return 0;
            return Math.max(0, stageSinceMs + CARD_SETTLE_MS - uptimeMs);
        }

        Prompt cycleStage(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            if (!active) startNew(uptimeMs);
            Stage base = manualStage != null ? manualStage : (detectedStage != null ? detectedStage : Stage.GREETING);
            manualStage = base.next();
            return currentPrompt(uptimeMs, hourOfDay, config);
        }

        Prompt openManual(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            if (config == null || !config.enabled) return null;
            if (!active) startNew(uptimeMs);
            manualStage = detectedStage != null ? detectedStage : Stage.GREETING;
            return currentPrompt(uptimeMs, hourOfDay, config);
        }

        void dismiss() {
            dismiss(null);
        }

        /** Skip on a card: its own stage (the arrived message's card is shown over the pickup stage). */
        void dismiss(Stage shown) {
            Stage target = shown != null ? shown : manualStage != null ? manualStage : detectedStage;
            if (target != null) model = model.mark(DeliveryModel.Mark.DISMISSED, target);
            manualStage = null;
        }

        /** Whether Automate dash steps is on; asked again at every delivery screen read. */
        void setAutomating(boolean on) {
            automating = on;
        }

        /**
         * What Automate dash steps does next on this delivery (0.6.87), or null: once Dasher's stage has stood
         * {@link #CARD_SETTLE_MS}, a message to send (with GPS directions after it, or none), or directions alone.
         * Each stage at most once per customer ({@link #markAutoHandled}).
         *
         * <ul>
         *   <li>On the way to the store: a hello without the customer's name, then directions to the store. Not
         *   when GPS already places you at the store: the arrival step and its message come first.</li>
         *   <li>Dasher shows you at the store (after the arrival step's tap, or yours): the arrived message, the one
         *   that names the customer, a moment after.</li>
         *   <li>Picked up (Dasher's drop-off leg): on-my-way, then directions to the customer; not once GPS places you
         *   at the customer.</li>
         * </ul>
         *
         * The drop-off is left to you. A stage whose message is off, already sent or skipped, or a stacked delivery
         * with no customer named (several customers: none can be told apart), gets its directions alone. On a stacked
         * delivery (0.6.88) each pickup is its own leg: directions to the next store, and its arrival; the same store's
         * next order opens nothing.
         */
        AutoStep autoStep(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config,
                          DeliveryLocation.Proximity proximity) {
            if (!active || !automating || config == null || !config.enabled || manualStage != null) return null;
            if (proximity != null) lastProximity = proximity;
            DashDecision.Delivery delivery = delivery(uptimeMs, config);
            DashDecision.Step next = DashDecision.step(delivery);
            lastDelivery = delivery;
            lastStep = next;
            String newOrder = newOrderName;
            if (!newOrder.isEmpty()) {
                newOrderName = "";
                model = model.acknowledge(newOrder);
            }
            if (!next.note.isEmpty()) skipNote(next.noteKey, next.note);
            switch (next.kind) {
                case LEFT_OUT:
                    model = model.mark(DeliveryModel.Mark.STARTED, next.stage);
                    return null;
                case DIRECTIONS:
                    return AutoStep.directions(next.stage);
                case NEW_ORDER: {
                    Prompt built = buildPrompt(Stage.GREETING, snapshot(uptimeMs).plain(), config, hourOfDay, 0,
                            false);
                    return AutoStep.newOrder(new Prompt(Stage.GREETING, built.badge, built.contextHint, built.message,
                            built.variantIndex, built.variantCount, false, newOrder));
                }
                case MESSAGE:
                    return AutoStep.message(stepPrompt(next.stage, uptimeMs, hourOfDay, config), next.directions);
                default:
                    return null;
            }
        }

        /**
         * The message of a step. A customer is greeted by name in their first message only (0.7.26); the hello's name is
         * put in once its chat is checked ({@link CustomerMessages#greetByName}).
         */
        private Prompt stepPrompt(Stage stage, long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            DeliveryContext context = snapshot(uptimeMs);
            if (stage == Stage.ARRIVED) return buildPrompt(stage, context, config, hourOfDay, 0, false);
            boolean unnamed = stage == Stage.GREETING || context.hasPriorMessage;
            Prompt built = buildPrompt(stage, unnamed ? context.withoutName() : context, config, hourOfDay, 0, false);
            return new Prompt(stage, built.badge, built.contextHint, built.message, built.variantIndex,
                    built.variantCount, false, customerFirstName);
        }

        /** What a finished drop-off's message says (0.7.63), made while Dasher still shows that drop-off; null if sent. */
        Prompt delivered(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            return led().sent(Stage.DROP_OFF) ? null : stepPrompt(Stage.DROP_OFF, uptimeMs, hourOfDay, config);
        }

        /** What the last {@link #autoStep} looked at and chose (0.7.13), for the reports; null before any. */
        private DashDecision.Delivery lastDelivery;
        private DashDecision.Step lastStep;

        DashDecision.Delivery lastDelivery() {
            return lastDelivery;
        }

        DashDecision.Step lastStep() {
            return lastStep;
        }

        /** Where this delivery stands, as {@link DashDecision#step} looks at it: flags and ages, never a name. */
        DashDecision.Delivery delivery(long uptimeMs, CustomerMessageStore.Config config) {
            DashDecision.Delivery d = new DashDecision.Delivery();
            d.active = active;
            d.automating = automating;
            d.manual = manualStage != null;
            d.newOrder = !newOrderName.isEmpty();
            d.stage = detectedStage;
            d.stageAge = age(stageSinceMs, uptimeMs);
            d.leftPickup = leftPickup;
            d.atStore = arrivedAtStore;
            d.atStoreAge = age(atStoreSinceMs, uptimeMs);
            d.stacked = stacked;
            d.named = !customerFirstName.isEmpty();
            d.namesHidden = namesHidden;
            d.arrivedThisVisit = model.arrivedLeg == pickupLeg;
            d.acceptedDuring = model.acceptedDuring;
            d.sameStoreNext = pickupLegSameStore();
            d.screenAtStore = lastScreenAtStore;
            d.screenAtDropoff = lastScreenAtDropoff;
            d.driveSeen = dropoffNavSeen;
            d.nextDrop = nextDrop;
            d.oneStore = oneStoreForAll();
            d.hello = ledgerOf(Stage.GREETING);
            d.arrived = ledgerOf(Stage.ARRIVED);
            d.onTheWay = ledgerOf(Stage.ON_THE_WAY);
            d.waiting = ledgerOf(Stage.WAITING_UPDATE);
            d.waitedThisVisit = waitedLeg == pickupLeg;
            d.sinceSent = age(lastSentAt, uptimeMs);
            d.handover = handoverLeg == pickupLeg;
            d.confirmed = confirmedLeg == pickupLeg;
            d.helloAge = seenAge(Stage.GREETING, uptimeMs);
            d.onTheWayAge = seenAge(Stage.ON_THE_WAY, uptimeMs);
            if (config != null) {
                d.acknowledge = config.acknowledge;
                d.greeting = config.greeting;
                d.onTheWayOn = config.onTheWay;
                d.waitOn = config.waitingUpdate && !shopping;
                d.autoSend = config.autoSend;
            }
            if (lastProximity != null) {
                d.gpsAtStore = lastProximity.arrivedAtPickup();
                d.gpsNearCustomer = lastProximity.isNearDestination();
                d.gpsDriven = lastProximity.drivenFromPickup();
                if (lastProximity.hasFix && lastProximity.pickupKnown
                        && Double.isFinite(lastProximity.metersFromPickup)) {
                    d.metersFromStore = (int) Math.min(99_990, Math.round(lastProximity.metersFromPickup / 10) * 10);
                }
                if (lastProximity.hasFix && !Float.isNaN(lastProximity.speedMps)) {
                    d.metersPerSecond = Math.round(lastProximity.speedMps);
                }
            }
            return d;
        }

        private DashDecision.Sent ledgerOf(Stage stage) {
            return new DashDecision.Sent(led().started(stage), led().sent(stage), led().dismissed(stage));
        }

        private long seenAge(Stage stage, long uptimeMs) {
            Long since = led().firstSeen(stage);
            return since == null ? -1 : age(since, uptimeMs);
        }

        private long age(long since, long uptimeMs) {
            return since < 0 || uptimeMs < since ? -1 : uptimeMs - since;
        }

        /** The automation started on {@code stage} (sent or not, it is not started again for this customer). */
        void markAutoHandled(Stage stage) {
            if (stage != null) model = model.mark(DeliveryModel.Mark.STARTED, stage);
            if (stage == Stage.WAITING_UPDATE) waitedLeg = pickupLeg;
        }

        /** The pickups whose store-wait update began, and whose pickup steps did (0.7.62); -1 for none. */
        private int waitedLeg = -1;
        /** When any message last went on this delivery, in memory only; -1 when not known. */
        private long lastSentAt = -1;
        private int handoverLeg = -1;
        /** The pickup whose Confirm pickup was tapped (0.7.74); -1 for none. */
        private int confirmedLeg = -1;

        void notePickupConfirmed() {
            if (active && !leftPickup) confirmedLeg = pickupLeg;
        }

        /** Dasher's pickup steps are open, or you started them: nobody waits for the food any more. */
        void noteHandover() {
            if (active && !leftPickup) handoverLeg = pickupLeg;
        }

        /** The automation could not send {@code stage}'s message: its card shows, to send by hand. */
        void markAutoGaveUp(Stage stage) {
            if (stage != null) model = model.mark(DeliveryModel.Mark.GAVE_UP, stage);
        }

        /**
         * The screen went off before {@code stage}'s message was sent (0.6.88): it is due again once the phone is back,
         * as if never started.
         */
        void unmarkAutoHandled(Stage stage) {
            if (stage != null) model = model.unmark(DeliveryModel.Mark.STARTED, stage);
            if (stage == Stage.WAITING_UPDATE) waitedLeg = -1;
        }

        /** Whether this delivery is on its way to the store: accepted, not at the store, not picked up. */
        /** The next screens' at-store words are not believed ({@link DashDecision#atStoreDoubt}): the way to the store. */
        private boolean atStoreDoubted;

        /** An offer with no delivery before it closed and was not declined (0.7.34): what follows is its order. */
        private boolean acceptExpected;

        void expectAccepted(boolean expected) {
            acceptExpected = expected;
        }

        private static boolean nearDestination(DeliveryLocation.Proximity here) {
            return here != null && here.isNearDestination();
        }

        /** Where this order stands: a change of it answers the tap that came before (0.7.34). */
        String progressKey() {
            return legKey() + "/" + detectedStage + "/" + arrivedAtStore + "/" + leftPickup;
        }

        void doubtAtStore(boolean doubted) {
            atStoreDoubted = doubted;
        }

        /** Whether this pickup's arrival is already settled. */
        boolean atStoreSettled() {
            return active && arrivedAtStore && !leftPickup;
        }

        boolean headingToStore() {
            return active && !arrivedAtStore && !leftPickup
                    && (detectedStage == Stage.GREETING || detectedStage == Stage.WAITING_UPDATE);
        }

        /** Whether no more arrival steps run for this pickup. */
        boolean arrivalAttempted() {
            return arrivalAttempts >= MAX_ARRIVAL_ATTEMPTS;
        }

        /** Whether the last arrival step, one Dasher did not take, ended less than {@link #ARRIVAL_RETRY_MS} ago. */
        boolean arrivalWaiting(long uptimeMs) {
            return arrivalMissedAt != -1 && uptimeMs >= arrivalMissedAt && uptimeMs - arrivalMissedAt < ARRIVAL_RETRY_MS;
        }

        /** Your touch at {@code uptimeMs} stopped the arrival step before Arrived at store was tapped (0.7.27). */
        void arrivalTouched(long uptimeMs) {
            arrivalMissedAt = uptimeMs - (ARRIVAL_RETRY_MS - ARRIVAL_TOUCH_RETRY_MS);
        }

        void markArrivalAttempted() {
            arrivalAttempts++;
        }

        /**
         * An arrival step ended without Dasher's at-store screen; {@code unused} when it never acted on Dasher (the
         * screen went off first), so it does not count.
         */
        void arrivalMissed(long uptimeMs, boolean unused) {
            arrivalMissedAt = unused ? -1 : uptimeMs;
            if (unused && arrivalAttempts > 0) arrivalAttempts--;
        }

        void markSent(Stage stage, String sentText, long uptimeMs) {
            Set<String> emojis = sentText == null || sentText.isEmpty() ? null : FoodEmoji.extractEmojis(sentText);
            model = model.sent(stage, emojis, pickupLeg);
            lastSentAt = uptimeMs;
            if (sentText != null && !storeName.isEmpty()
                    && sentText.toLowerCase(Locale.US).contains(storeName.toLowerCase(Locale.US))) {
                model = model.mark(DeliveryModel.Mark.NAMED_STORE, stage);
            }
            manualStage = null;
        }

        /** Customers, lower case, whose hello went by the chat's own name while Dasher's screens named no one (0.7.55). */
        private final Set<String> helloedNames = new HashSet<>();

        /** A new order's hello went to {@code name}: kept with their order. */
        void newOrderHelloSent(String name, String sentText) {
            if (active) model = model.helloSent(name, FoodEmoji.extractEmojis(sentText));
        }

        /** A hello went into the chat of each of {@code names}: their next message is not their first. */
        void helloWentTo(java.util.Collection<String> names) {
            if (!active) return;
            for (String name : names) if (!name.isEmpty()) helloedNames.add(name.toLowerCase(Locale.US));
        }

        String customerFirstName() {
            return customerFirstName;
        }

        /** Every customer of this delivery (0.7.60), lower case; in memory only. */
        java.util.Set<String> customers() {
            return model.customers();
        }

        /** Whether {@code name}'s order of this delivery was at its drop-off, and another customer's is followed now (0.8.4). */
        boolean droppedOffBefore(String name) {
            return !name.equalsIgnoreCase(newOrderName) && model.droppedOffBefore(name);
        }

        /** The leg under way (0.7.18): which delivery, which pickup, or whose drop-off. In memory only. */
        String legKey() {
            return seed + ":" + pickupLeg + (leftPickup ? ":" + customerFirstName.toLowerCase(Locale.US) : "");
        }

        /** Since when Dasher's pickup screen has offered no Arrived at store, that done, by GPS at the store; or -1. */
        private long arrivalDoneSince = -1;
        /** The pickup whose arrival the order's own page settled (0.8.16): until Confirm pickup that page is its at-store one. */
        private String pageArrivedLeg = "";

        /**
         * Arrived at store was tapped by the app, or Dasher names the customer (0.7.19), and Dasher's pickup screen no longer offers it, and GPS places you at the store
         * (0.7.18; a screen of Dasher's after the tap was not known as its at-store one for 4 minutes): once that has
         * stood {@link #ARRIVAL_DONE_MS}, you are at the store. Whether it was taken in now.
         */
        boolean arrivalDone(List<String> labels, boolean tapped, DeliveryLocation.Proximity here, long uptimeMs) {
            // By your own tap too (0.7.19): Dasher names the customer only once you are at the store.
            boolean named = labels != null && !customerFirstName.isEmpty() && !CustomerMessages.namesHidden(labels);
            // The store's place not known, so GPS can say nothing either way (0.8.16): the tap and the order's page do.
            boolean unplaced = tapped && (here == null || !here.pickupKnown) && CustomerMessages.showsOrderPage(labels);
            if (!(tapped || named) || !headingToStore() || labels == null
                    || !(unplaced || here != null && here.arrivedAtPickup())
                    || !isPickupScreen(labels) || stillHeadingToStore(labels) || showsArriveControl(labels)) {
                arrivalDoneSince = -1;
                return false;
            }
            if (arrivalDoneSince < 0) arrivalDoneSince = uptimeMs;
            if (uptimeMs - arrivalDoneSince < ARRIVAL_DONE_MS) return false;
            arrivalDoneSince = -1;
            arrivedAtStore = true;
            if (unplaced) {
                pageArrivedLeg = legKey();
                lastScreenAtStore = true;
            }
            if (atStoreSinceMs < 0) atStoreSinceMs = uptimeMs;
            model = model.at(phaseNow());
            return true;
        }

        /** Dasher's delivery screen, with its Directions, was to the customer followed (0.7.24). */
        private boolean nextStop;
        private String nextStopName = "";

        /** What a screen just read says of it: kept over directions, a chat or a screen naming no one. */
        private boolean nextStopAfter(List<String> labels, boolean pickup) {
            if (pickup || customerFirstName.isEmpty()) return false;
            if (showsExact(labels, DIRECTIONS_LABEL) && isDropoffScreenContext(labels)) {
                String want = DELIVER_TO_PREFIX.get(0) + customerFirstName.toLowerCase(Locale.US);
                boolean theirs = false;
                boolean others = false;
                for (String label : labels) {
                    String lower = cleanLower(label);
                    if (!lower.startsWith(DELIVER_TO_PREFIX.get(0))) continue;
                    if (lower.equals(want) || lower.startsWith(want + " ")) theirs = true;
                    else others = true;
                }
                if (theirs || others) {
                    nextStopName = theirs && !others ? customerFirstName : "";
                    return !nextStopName.isEmpty();
                }
            }
            return nextStop && customerFirstName.equalsIgnoreCase(nextStopName);
        }

        private static final long ARRIVAL_DONE_MS = 3_000L;
        private long pickupDoneSince = -1;

        /**
         * After the store, Dasher's delivery screen to the customer with its Directions control, standing {@link
         * #PICKUP_DONE_MS} (0.7.21; the owner's screenshot, "where it just sat"): the pickup is confirmed. It had read
         * as a look ahead at the drop-off for as long as GPS was at the store. With several orders, only for a customer
         * whose arrived message was due at this store. Whether it was taken in now.
         */
        boolean pickupDone(List<String> labels, long uptimeMs) {
            // With several orders that screen has no Continue (0.7.89: twice on 28 December 2026 "on my way" never went):
            // the pickup confirmed, it is the drop-off itself and no look ahead at it.
            boolean stop = labels != null && (isDropoffTask(labels) || (confirmedLeg == pickupLeg
                    && looksLikeDropoff(labels) && showsExact(labels, Collections.singleton("message"))
                    && !soleCustomerFirstName(labels, "").isEmpty()));
            boolean shown = active && arrivedAtStore && !leftPickup && labels != null
                    && (detectedStage == Stage.GREETING || detectedStage == Stage.WAITING_UPDATE)
                    && (stop || isDropoffScreenContext(labels)) && showsExact(labels, DIRECTIONS_LABEL)
                    && (showsAny(labels, null, DELIVER_TO_PREFIX) || stop)
                    && !CustomerMessageSender.isChatOrInboxScreen(labels)
                    && ((!stacked && model.acceptedDuring == 0) || stop || led().started(Stage.ARRIVED)
                            || led().sent(Stage.ARRIVED));
            if (!shown) {
                pickupDoneSince = -1;
                return false;
            }
            if (pickupDoneSince < 0) pickupDoneSince = uptimeMs;
            // After Confirm pickup that screen is no look ahead (0.7.98): only as long as a half-drawn one needs.
            boolean sure = stop && confirmedLeg == pickupLeg;
            if (uptimeMs - pickupDoneSince < (sure ? PICKUP_CONFIRMED_MS : PICKUP_DONE_MS)) return false;
            pickupDoneSince = -1;
            leftPickup = true;
            detectedStage = Stage.ON_THE_WAY;
            stageSinceMs = uptimeMs;
            model = model.seen(Stage.ON_THE_WAY, uptimeMs).at(phaseNow());
            return true;
        }

        private static final long PICKUP_DONE_MS = 2_000L;
        private static final long PICKUP_CONFIRMED_MS = 600L;

        /** Whether this pickup's Confirm pickup was tapped, and it is still to be counted as done (0.7.98). */
        boolean awaitsPickedUp() {
            return active && arrivedAtStore && !leftPickup && confirmedLeg == pickupLeg;
        }
        private static final Set<String> DIRECTIONS_LABEL = Collections.singleton("directions");
        private static final List<String> DELIVER_TO_PREFIX = Collections.singletonList("deliver to ");

        /** When the delivery under way was accepted, by the accept itself (0.7.21), or -1. */
        private long freshAcceptAt = -1;

        /**
         * Dasher's directions opened right after the accept, before its delivery screen was read (0.7.21): that is the
         * drive to the store, whose acknowledgement is due.
         */
        void acceptedIntoDirections(long uptimeMs) {
            if (!active || detectedStage != null || leftPickup || arrivedAtStore || freshAcceptAt < 0
                    || uptimeMs - freshAcceptAt > HELLO_OVER_DIRECTIONS_MS) {
                return;
            }
            detectedStage = Stage.GREETING;
            stageSinceMs = uptimeMs;
            model = model.seen(Stage.GREETING, uptimeMs).at(phaseNow());
        }

        /** Tells one delivery from the next, also while Dasher names no customer (0.7.17). */
        long deliverySeed() {
            return seed;
        }

        /** An offer left Dasher's screen as an accepted one leaves it (0.6.98): its customer may be named next. */
        /**
         * As {@link #noteOrderAccepted(long)}, the offer last on screen at {@code offerSeenAt} (0.7.44): one gone before
         * this delivery began is this delivery's own. Dasher confirmed it 30 s later, the customer's name known by
         * then, and it counted as a second order.
         */
        void noteOrderAccepted(long uptimeMs, long offerSeenAt) {
            if (active && offerSeenAt >= 0 && startedAt >= offerSeenAt) return;
            noteOrderAccepted(uptimeMs);
        }

        private long startedAt = -1;

        void noteOrderAccepted(long uptimeMs) {
            boolean addOn = addOnShownAt >= 0 && uptimeMs - addOnShownAt <= NEW_ORDER_WINDOW_MS;
            addOnShownAt = -1;
            if (active && (!customerFirstName.isEmpty() || addOn)) {
                newOrderUntilMs = uptimeMs + (customerFirstName.isEmpty() ? HIDDEN_ORDER_WINDOW_MS
                        : NEW_ORDER_WINDOW_MS);
                model = model.orderAccepted();
            }
        }

        /** When Dasher last showed an add-on offer during this delivery (0.7.16), or -1. */
        private long addOnShownAt = -1;
        /** The new customer's window when Dasher still hides the first one's name: it shows at the store. */
        private static final long HIDDEN_ORDER_WINDOW_MS = 20 * 60_000L;

        /**
         * Dasher shows an add-on (0.7.16): accepted while the first customer's name is still hidden, it counted for
         * nothing, since only a named delivery could take in another order.
         */
        void noteAddOnShown(long uptimeMs) {
            if (active) addOnShownAt = uptimeMs;
        }

        /** Whether the customer followed is an add-on named beside others on the at-store screen (0.6.96). */
        boolean addOnAtStore() {
            return addOnAtStore && arrivedAtStore && !leftPickup;
        }

        /** Whether Dasher hides this delivery's customer's name for now ("Delivery for Customer"), none read yet. */
        boolean namesHidden() {
            return namesHidden && customerFirstName.isEmpty();
        }

        /**
         * Whether this delivery, on its way to the store, names no customer at all (0.7.3; the owner: "so far it's
         * struggled with acknowledgement": Dasher's screen after his accept showed no name, worded other than "Delivery
         * for Customer", so the hello was left to its card). The hello then goes as with a hidden name: only through an
         * unnamed control in the delivery's own Customer row, into a chat titled Customer or one new person.
         */
        boolean noneNamedHeadingToStore() {
            return active && customerFirstName.isEmpty() && !stacked && headingToStore();
        }

        /** The hello's chat, opened with no name to check (0.6.88), showed this one person ("" for none). */
        void noteNamelessChat(String name) {
            namelessChatName = name == null ? "" : name.trim().toLowerCase(Locale.US);
        }

        /**
         * Whether the hello's chat, opened while Dasher hid the name, named someone other than the customer Dasher
         * names now (0.6.88): asked once, then forgotten.
         */
        boolean takeNamelessChatMismatch() {
            if (namelessChatName.isEmpty() || customerFirstName.isEmpty()) return false;
            // An add-on taken since makes it an order of several: Dasher may name the other customer first (0.7.90).
            boolean mismatch = !stacked && !namelessChatName.equalsIgnoreCase(customerFirstName);
            namelessChatName = "";
            return mismatch;
        }

        /** Whether {@code stage}'s message went for this customer. */
        boolean sentStage(Stage stage) {
            return stage != null && led().sent(stage);
        }

        /**
         * Whether the delivery is still where {@code stage}'s message belongs (0.6.88: a send held while the screen was
         * off goes only if it is): the hello on the way to the store, the arrived message and the wait update at it,
         * on-my-way after pickup and short of the door, the drop-off message at it.
         */
        boolean stillCurrent(Stage stage) {
            if (!active || stage == null) return false;
            switch (stage) {
                case GREETING:
                    return !leftPickup && !arrivedAtStore;
                case ARRIVED:
                    return !leftPickup && arrivedAtStore
                            && (atStoreSinceMs < 0 || android.os.SystemClock.uptimeMillis() - atStoreSinceMs <= ARRIVED_WITHIN_MS);
                case WAITING_UPDATE:
                    return !leftPickup && arrivedAtStore && handoverLeg != pickupLeg;
                case ON_THE_WAY:
                    return leftPickup && detectedStage != Stage.DROP_OFF
                            && (lastProximity == null || !lastProximity.isNearDestination());
                case DROP_OFF:
                    return detectedStage == Stage.DROP_OFF;
                default:
                    return false;
            }
        }

        /** The store this delivery picks up from, as read (pickup screens, or the accepted offer), else "". */
        String storeName() {
            return storeName;
        }

        boolean hasLeftPickup() {
            return leftPickup;
        }

        /** Whether Dasher showed this delivery as stacked (several orders, several customers possible). */
        void notOneStore() {
            oneStoreOffer = false;
        }

        /** Whether every order of this delivery comes from the one store of the offer accepted (0.7.37). */
        boolean oneStoreForAll() {
            return oneStoreOffer && pickupLeg == 0 && model.acceptedDuring == 0;
        }

        boolean isStacked() {
            return stacked;
        }

        /** This delivery is an offer of {@code stops} stops for several customers, its accept not counted yet (0.8.14). */
        void severalCustomers(int stops) {
            stacked = true;
            oneStoreOffer = stops == 3 && model.acceptedDuring == 0;
        }

        /** The stage the delivery has reached by Dasher's own screens (not a stage picked by hand), or null. */
        Stage detectedStage() {
            return detectedStage;
        }

        boolean isActive() {
            return active;
        }

        /** The followed order's phase as this delivery's screens show it, or null before any stage. */
        private DeliveryModel.Phase phaseNow() {
            if (completedDropOff()) return DeliveryModel.Phase.DONE;
            if (detectedStage == Stage.DROP_OFF) return DeliveryModel.Phase.DELIVERING;
            if (leftPickup) return DeliveryModel.Phase.PICKED_UP;
            if (arrivedAtStore) return DeliveryModel.Phase.AT_STORE;
            return detectedStage != null ? DeliveryModel.Phase.TO_STORE : null;
        }

        /**
         * Whether a pickup screen hiding its customer's name is still the order followed, its arrival or pickup having
         * been taken in wrongly (0.7.15; the owner, 21 December 2026: "it sent the greeting message twice": a false
         * arrival and pickup made his drive to the store look like a new delivery, whose empty ledger sent the arrived
         * message again): the same store, no order accepted since, and neither "On my way" sent nor a drop-off reached.
         */
        private boolean sameOrderAgain(List<String> labels) {
            if (!active || stacked || customerFirstName.isEmpty() || legStore.isEmpty() || !leftPickup
                    || model.acceptedDuring > 0 || detectedStage == Stage.DROP_OFF
                    || led().sent(Stage.ON_THE_WAY) || led().sent(Stage.DROP_OFF)) {
                return false;
            }
            String store = extractStoreName(labels, "", customerFirstName);
            return !store.isEmpty() && sameStore(store, legStore);
        }

        /** The order followed is on its way to the store after all: what was sent stays sent, its arrival is due. */
        private void backToStore() {
            leftPickup = false;
            dropoffNavSeen = false;
            arrivedAtStore = false;
            activelyShopping = false;
            shopMoved = false;
            atStoreSinceMs = -1;
            arrivalAttempts = 0;
            arrivalMissedAt = -1;
            detectedStage = null;
            manualStage = null;
            skipNote("same-order", "still on the way to the store: an arrival and pickup taken in wrongly, undone");
        }

        /** Dasher showed this drop-off's last page and then another order's way to a store (0.7.99). */
        private boolean dropOver;

        /**
         * A single order's drop-off is over and Dasher heads to a store: that is the next order, whether or not its accept
         * was counted or its screen names anyone. Whether it was taken in.
         */
        boolean noteDropOver() {
            if (!active || !leftPickup || stacked || model.acceptedDuring > 0 || !newOrderName.isEmpty()
                    || detectedStage != Stage.DROP_OFF) return false;
            dropOver = true;
            return true;
        }

        boolean completedDropOff() {
            return detectedStage == Stage.DROP_OFF
                    && (dropOver || led().sent(Stage.DROP_OFF) || led().dismissed(Stage.DROP_OFF));
        }

        void clear() {
            active = false;
            seed = 0;
            salt = 0;
            restored = false;
            dropOver = false;
            freshAcceptAt = -1;
            nextStop = false;
            stepNoted.clear();
            newOrderUntilMs = -1;
            newOrderName = "";
            addOnShownAt = -1;
            model = DeliveryModel.EMPTY;
            ordersLogged = "";
            addOnAtStore = false;
            atStoreSinceMs = -1;
            arrivedAtStore = false;
            activelyShopping = false;
            shopMoved = false;
            leftPickup = false;
            dropoffNavSeen = false;
            customerFirstName = "";
            storeName = "";
            foodItems.clear();
            dropoffStyle = DropoffStyle.UNKNOWN;
            etaText = "";
            etaSeenAt = -1;
            stacked = false;
            shopping = false;
            storeSaysNotReady = false;
            storeSaysBusy = false;
            detectedStage = null;
            stageSinceMs = -1;
            manualStage = null;
            lastProximity = null;
            arrivalAttempts = 0;
            arrivalMissedAt = -1;
            namesHidden = false;
            namelessChatName = "";
            legStore = "";
            storeToCome = "";
            pickupLeg = 0;
            waitedLeg = -1;
            handoverLeg = -1;
            confirmedLeg = -1;
            lastSentAt = -1;
            legSameStore = false;
            lastScreenAtStore = false;
            dropReached = false;
            nextDrop = false;
            oneStoreOffer = false;
        }

        private void startNew(long uptimeMs) {
            clear();
            active = true;
            seed = Math.abs(uptimeMs / 1_000L);
            startedAt = uptimeMs;
            helloedNames.clear();
            salt = new java.security.SecureRandom().nextLong();
        }

        /** What went to whom on this delivery, with no name in it, for a restart of the app (0.7.31); "" for none. */
        String save() {
            return !active ? "" : salt + ";" + pickupLeg + ";" + (!stacked ? 0 : oneStoreForAll() ? 2 : 1)
                    + (leftPickup ? "L" : "") + ";" + model.save(salt);
        }

        /**
         * Takes back what {@link #save} wrote before the app restarted: only what went and to which code. Where you
         * are, the store and the customer are read again from Dasher's screen.
         */
        boolean restore(String saved, long uptimeMs) {
            if (active || saved == null || saved.isEmpty()) return false;
            String[] parts = saved.split(";", 4);
            DeliveryModel back = parts.length < 4 ? null : DeliveryModel.restore(parts[3]);
            if (back == null) return false;
            try {
                long savedSalt = Long.parseLong(parts[0]);
                int leg = Integer.parseInt(parts[1]);
                startNew(uptimeMs);
                salt = savedSalt;
                pickupLeg = leg;
                stacked = parts[2].startsWith("1") || parts[2].startsWith("2");
                oneStoreOffer = parts[2].startsWith("2");
                // The food was picked up before the restart (0.7.41): an update on the way to a customer started over as
                // heading to the store, and ran the arrival at the store at the customer's door.
                if (parts[2].endsWith("L")) {
                    leftPickup = true;
                    dropoffNavSeen = true;
                    detectedStage = Stage.ON_THE_WAY;
                    stageSinceMs = uptimeMs;
                }
                model = back;
                restored = true;
                return true;
            } catch (NumberFormatException unreadable) {
                return false;
            }
        }

        /** This delivery's own random number, for the saved codes ({@link DeliveryModel#code}). */
        private long salt;
        /** The orders were taken back after a restart: a customer Dasher names may be one of their codes. */
        private boolean restored;

        private DeliveryContext snapshot(long uptimeMs) {
            int waitMins = atStoreSinceMs >= 0 && uptimeMs >= atStoreSinceMs
                    ? (int) ((uptimeMs - atStoreSinceMs) / 60_000L) : 0;
            String liveEta = (etaSeenAt >= 0 && uptimeMs >= etaSeenAt && uptimeMs - etaSeenAt <= ETA_FRESH_MS)
                    ? etaText : "";
            return new DeliveryContext(customerFirstName, storeName, foodItems, dropoffStyle, liveEta,
                    stacked || model.acceptedDuring > 0, shopping, arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy,
                    waitMins, seed, led().sentAny()
                            || helloedNames.contains(customerFirstName.toLowerCase(Locale.US)), led().sent(Stage.WAITING_UPDATE), led().emojis(),
                    lastProximity, nextStop, led().namedStore(), shopMoved
                            || (atStoreSinceMs >= 0 && uptimeMs - atStoreSinceMs >= SHOP_FRESH_MS));
        }
    }
}

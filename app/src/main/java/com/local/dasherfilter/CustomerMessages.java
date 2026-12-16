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
    /** How long a live ETA stays fresh before expiring so stale arrival times are never quoted. */
    static final long ETA_FRESH_MS = 60_000L;
    /** Maximum food item labels kept in memory for emoji matching during one delivery. */
    static final int MAX_ITEMS = 12;
    /** Number of deterministic phrasing variations available per stage via Swap. */
    static final int VARIANT_COUNT = 3;

    enum Stage {
        GREETING("Greeting", "Pickup"),
        WAITING_UPDATE("Wait update", "Waiting at store"),
        ON_THE_WAY("On the way", "Heading to customer"),
        DROP_OFF("Drop-off", "Order delivered");

        final String title;
        final String subtitle;

        Stage(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }

        Stage next() {
            Stage[] all = values();
            return all[(ordinal() + 1) % all.length];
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
            this.customerFirstName = customerFirstName == null ? "" : customerFirstName;
            this.storeName = storeName == null ? "" : storeName;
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

        DeliveryContext withPrior(boolean priorMessage, boolean waitUpdate, Set<String> used) {
            return new DeliveryContext(customerFirstName, storeName, foodItems, dropoffStyle, etaText,
                    stacked, shopping, arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy,
                    waitMinutes, seed, priorMessage, waitUpdate, used, proximity);
        }

        static DeliveryContext sample() {
            return new DeliveryContext("Sam", "Taco Bell",
                    Arrays.asList("2x Crunchy Taco Supreme", "1x Baja Blast Freeze"),
                    DropoffStyle.LEAVE_AT_DOOR, "7:45 PM", false, false, false, false, false, false, 7, 42L);
        }
    }

    /** One ready-to-approve prompt for the overlay card. */
    static final class Prompt {
        final Stage stage;
        final String badge;
        final String contextHint;
        final String message;
        final int variantIndex;
        final int variantCount;
        final boolean alreadySent;

        Prompt(Stage stage, String badge, String contextHint, String message,
               int variantIndex, int variantCount, boolean alreadySent) {
            this.stage = stage;
            this.badge = badge;
            this.contextHint = contextHint;
            this.message = message;
            this.variantIndex = variantIndex;
            this.variantCount = variantCount;
            this.alreadySent = alreadySent;
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Prompt)) return false;
            Prompt that = (Prompt) other;
            return stage == that.stage && variantIndex == that.variantIndex
                    && variantCount == that.variantCount && alreadySent == that.alreadySent
                    && Objects.equals(badge, that.badge)
                    && Objects.equals(contextHint, that.contextHint)
                    && Objects.equals(message, that.message);
        }

        @Override public int hashCode() {
            return Objects.hash(stage, badge, contextHint, message, variantIndex, variantCount, alreadySent);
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
    private static final Pattern INITIAL_NAME = Pattern.compile(
            "^(\\p{Lu}[\\p{L}'’-]{1,20})(?:\\s+\\p{Lu}[\\p{L}'’-]{1,20})?\\s+\\p{Lu}\\.?$");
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
            "heading to store", "drive to store");

    /** Post-arrival pickup/shopping labels proving the dasher is actually at the store. */
    private static final List<String> AT_STORE_PREFIXES = Arrays.asList(
            "verify items for ", "take photo of receipt", "photo of receipt");
    private static final List<String> AT_STORE_LABELS = Arrays.asList(
            "complete pickup steps", "confirm pickup", "confirm pick up", "complete pickup",
            "slide to confirm pickup", "verify correct order", "verify items", "verify order",
            "check you have the correct order from pick-up", "start shopping",
            "proceed to checkout", "pay with red card", "items to shop", "scanning barcode",
            "take a photo of the receipt", "take photo of the receipt", "take photo of receipt",
            "take receipt photo", "receipt photo", "verify pickup", "confirm order", "confirm items",
            "picked up order", "mark as picked up", "got order", "pick up order", "pickup order",
            "pick up the order", "grab order", "pickup steps", "pick-up steps", "confirm pickup steps",
            "pickup instructions", "pick-up instructions", "merchant instructions", "show order to staff",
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

    /** Active drop-off controls proving Dasher has actually transitioned to the customer delivery leg. */
    private static final List<String> DROP_OFF_ACTIVE_ROUTE_LABELS = Arrays.asList(
            "complete delivery steps", "arrived at customer", "arrived at drop-off", "arrived at dropoff",
            "proceed to drop-off", "proceed to dropoff");
    /**
     * Navigation / pre-arrival controls on Dasher's main en-route delivery sheet. When these are present alongside
     * a bare "Complete delivery" button and GPS does not confirm arrival at the destination, the driver is still en
     * route (not on the drop-off completion modal).
     */
    private static final List<String> EN_ROUTE_DROPOFF_CONTROLS = Arrays.asList(
            "directions", "navigate", "arrived at customer", "arrived at drop-off", "arrived at dropoff");
    /** Drop-off leg (en route to customer) markers — checked only when no pickup markers are on screen. */
    private static final List<String> DROP_OFF_ROUTE_PREFIXES = Arrays.asList(
            "deliver by ", "delivery for ", "deliver to ", "drop-off for ", "dropoff for ", "arriving at ");
    private static final List<String> DROP_OFF_ROUTE_LABELS = Arrays.asList(
            "arrived at customer", "arrived at drop-off", "arrived at dropoff",
            "complete delivery steps", "proceed to drop-off", "proceed to dropoff",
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

    private CustomerMessages() {}

    // ---- Pure extraction helpers ----

    static String extractCustomerFirstName(List<String> labels) {
        if (labels == null || labels.isEmpty()) return "";
        for (int i = 0; i < labels.size(); i++) {
            String raw = cleanLabel(labels.get(i));
            if (raw.isEmpty()) continue;
            Matcher inline = CUSTOMER_INLINE.matcher(raw);
            if (inline.find()) {
                String candidate = cleanFirstName(inline.group(1));
                if (!candidate.isEmpty()) return candidate;
            }
            if (CUSTOMER_HEADING_ONLY.matcher(raw).matches() && i + 1 < labels.size()) {
                String next = cleanLabel(labels.get(i + 1));
                Matcher first = FIRST_NAME_ONLY.matcher(next);
                if (first.matches()) {
                    String candidate = cleanFirstName(first.group(1));
                    if (!candidate.isEmpty()) return candidate;
                }
            }
            Matcher possessive = POSSESSIVE_NAME.matcher(raw);
            if (possessive.find()) {
                String candidate = cleanFirstName(possessive.group(1));
                if (!candidate.isEmpty()) return candidate;
            }
        }
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            if (raw.isEmpty() || STORES_SHAPED_LIKE_NAMES.contains(raw.toLowerCase(Locale.US))) continue;
            Matcher initial = INITIAL_NAME.matcher(raw);
            if (initial.matches()) {
                String candidate = cleanFirstName(initial.group(1));
                if (!candidate.isEmpty()) return candidate;
            }
        }
        return "";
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

    static String extractStoreName(List<String> labels, String fallbackStore, String customerFirstName) {
        if (labels != null) {
            String fromOffer = StoreName.read(labels);
            if (!fromOffer.isEmpty() && !looksLikeCustomer(fromOffer, customerFirstName)) return fromOffer;
            for (String rawLabel : labels) {
                String raw = cleanLabel(rawLabel);
                Matcher prefixed = STORE_PREFIX.matcher(raw);
                if (prefixed.matches()) {
                    String candidate = prefixed.group(1).replaceAll("[.!?…]+$", "").trim();
                    String lower = candidate.toLowerCase(Locale.US);
                    if (candidate.length() >= 2 && candidate.length() <= StoreName.MOST_CHARS
                            && !NON_STORE_DESTINATIONS.contains(lower)
                            && !lower.startsWith("store ")
                            && !looksLikeCustomer(candidate, customerFirstName)
                            && !PersonalText.mask(candidate).contains(PersonalText.ADDRESS)) {
                        return candidate;
                    }
                }
            }
        }
        return fallbackStore == null ? "" : fallbackStore.trim();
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

    /** Whether Dasher's screen proves the dasher has arrived at the pickup store (post-arrival controls). */
    static boolean isAtStoreScreen(List<String> labels) {
        return showsAny(labels, AT_STORE_LABELS, AT_STORE_PREFIXES);
    }

    /** Whether Dasher's screen is on the pickup leg (heading to store OR already at store). */
    static boolean isPickupScreen(List<String> labels) {
        return isAtStoreScreen(labels) || showsAny(labels, HEADING_TO_PICKUP_LABELS, HEADING_TO_PICKUP_PREFIXES);
    }

    /** Whether Dasher's screen positively carries drop-off/customer context (never a pickup screen). */
    static boolean isDropoffScreenContext(List<String> labels) {
        return labels != null && !isPickupScreen(labels)
                && (showsAny(labels, DROP_OFF_ROUTE_LABELS, DROP_OFF_ROUTE_PREFIXES)
                        || showsDropOffComplete(labels, true));
    }

    /** Extracts remaining navigation miles when Dasher is showing turn-by-turn guidance (offline backup guard). */
    private static final Pattern STANDALONE_NAV_MILES = Pattern.compile(
            "(?i)^(?:\\d{1,3}\\s*(?:min|mins|hr|hrs)\\s*[•·(|-]?\\s*)?"
                    + "(\\d{1,3}(?:\\.\\d{1,2})?)\\s*mi(?:les?)?"
                    + "(?:\\s+away|\\s*[•·|)-]?\\s*\\d{1,3}\\s*(?:min|mins))?\\)?$");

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
            if (lower.isEmpty()) continue;
            boolean previewLine = false;
            for (String guard : DROP_OFF_PREVIEW_GUARDS) {
                if (lower.contains(guard)) {
                    previewLine = true;
                    break;
                }
            }
            if (previewLine) continue;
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
     * <p>Drop-off is hard-blocked whenever GPS puts the driver still at the pickup store or far (> ~0.22 mi) from
     * the customer's drop-off destination (or Dasher's turn-by-turn navigation shows >= 0.25 mi remaining).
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
        boolean activeDropoffLeg = showsAny(labels, DROP_OFF_ACTIVE_ROUTE_LABELS, null);
        boolean enRouteControls = showsAny(labels, EN_ROUTE_DROPOFF_CONTROLS, null);
        // Never declare DROP_OFF while GPS proves we are still at the store or far from the customer's address.
        if (!dropOffBlocked) {
            boolean leftStoreEvidence = leftPickup || leftPickupGps || nearDestGps || activeDropoffLeg || !atStoreSeen;
            boolean allowExact = (leftPickup || dropoffRoute || nearDestGps) && (!enRouteControls || nearDestGps);
            if (leftStoreEvidence && showsDropOffComplete(labels, allowExact)) {
                return Stage.DROP_OFF;
            }
        }
        if (dropoffRoute) {
            // Scrolled pickup / customer-preview screen while still standing inside the store: stay in pickup until
            // Dasher shows active drop-off controls ("Complete delivery steps" / "Arrived at customer") or GPS leaves.
            if (atStoreSeen && !leftPickup && atPickupGps && !activeDropoffLeg) {
                return waitDue ? Stage.WAITING_UPDATE : Stage.GREETING;
            }
            return Stage.ON_THE_WAY;
        }
        if (atStoreSeen && !leftPickup && waitDue) {
            return Stage.WAITING_UPDATE;
        }
        if (atPickupGps && !leftPickup) {
            return Stage.GREETING;
        }
        return null;
    }

    // ---- Deterministic, factually grounded message composer (zero LLM) ----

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
            case DROP_OFF:
            default:
                body = composeDropOff(c, tone, part, emojiOn, used, name, store, variant);
                break;
        }

        if (!dasherName.isEmpty()) {
            body = body + " – " + dasherName;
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
        String foodEmoji = takeOrderEmoji(c, emojiOn, used, false);

        String salutation = greetingOpener(tone, part, openerEmoji, name, variant);
        String orderPhrase = store.isEmpty() ? "your order" : "your " + store + " order";
        String atPlace = store.isEmpty() ? "the store" : store;
        String emojiTail = foodEmoji.isEmpty() ? "" : " " + foodEmoji;

        boolean atStoreNow = c.arrivedAtStore || (c.proximity != null && c.proximity.isAtPickup());
        String action;
        if (c.shopping) {
            if (c.activelyShopping) {
                if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                    action = "I have started shopping for " + orderPhrase + emojiTail
                            + " and will reach out if anything needs a substitution.";
                } else if (variant == 1) {
                    action = "Started shopping " + orderPhrase + emojiTail
                            + " — I'll reach out if anything is out of stock!";
                } else {
                    action = "I'm shopping " + orderPhrase + " now" + emojiTail
                            + " and will let you know if anything needs a substitution!";
                }
            } else if (atStoreNow) {
                if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                    action = "I am at " + atPlace + " getting started on your order" + emojiTail
                            + " and will reach out if anything needs a substitution.";
                } else {
                    action = "I'm at " + atPlace + " getting started on your order" + emojiTail
                            + " — I'll message you if anything needs a substitution!";
                }
            } else {
                if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                    action = "I am heading to " + atPlace + " to shop your order" + emojiTail
                            + " and will reach out if anything needs a substitution.";
                } else {
                    action = "I'm heading to " + atPlace + " to shop your order" + emojiTail
                            + " — I'll message you if anything needs a substitution!";
                }
            }
        } else if (atStoreNow) {
            // Already at the pickup store: never claim we are still "heading over".
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                action = variant == 0
                        ? "I am at " + atPlace + " to pick up your order" + emojiTail + "."
                        : "I have arrived to pick up " + orderPhrase + emojiTail
                                + (onWayEnabled ? " and will update you once I am on the way." : ".");
            } else if (tone == CustomerMessageStore.Tone.CASUAL) {
                action = variant == 0
                        ? "I'm at " + atPlace + " grabbing your order now" + emojiTail + "!"
                        : variant == 1
                        ? "Here at " + atPlace + " picking up your order" + emojiTail
                                + (onWayEnabled ? " — I'll keep you posted!" : "!")
                        : "Just got to " + atPlace + " for your order" + emojiTail + "!";
            } else {
                action = variant == 0
                        ? "I'm at " + atPlace + " picking up your order now" + emojiTail
                                + (onWayEnabled ? " and will keep you posted!" : "!")
                        : variant == 1
                        ? "Here at " + atPlace + " for your order" + emojiTail + "!"
                                + (onWayEnabled ? " I'll update you once I'm on the way." : "")
                        : "I'm at " + atPlace + " to pick up your order" + emojiTail + "!";
            }
        } else if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            action = variant == 0
                    ? "I am on my way to pick up " + orderPhrase + emojiTail + "."
                    : variant == 1
                    ? "I have been assigned to " + orderPhrase + emojiTail + " and am heading to pickup now."
                    : "I am heading to pick up " + orderPhrase + emojiTail
                            + (onWayEnabled ? " and will update you once I am on the way." : ".");
        } else if (tone == CustomerMessageStore.Tone.CASUAL) {
            action = variant == 0
                    ? "Heading over to pick up " + orderPhrase + " now" + emojiTail + "!"
                    : variant == 1
                    ? "On my way to pick up " + orderPhrase + emojiTail
                            + (onWayEnabled ? " — I'll keep you posted!" : "!")
                    : "Just accepted " + orderPhrase + emojiTail + " and heading to pick it up now!";
        } else {
            action = variant == 0
                    ? "I'm heading to pick up " + orderPhrase + " now" + emojiTail
                            + (onWayEnabled ? " and will keep you posted!" : "!")
                    : variant == 1
                    ? "I'm on my way to pick up " + orderPhrase + emojiTail + "!"
                            + (onWayEnabled ? " I'll update you once I'm headed your way." : "")
                    : "Just accepted " + orderPhrase + emojiTail + " — heading to pick it up now!";
        }

        if (c.stacked) {
            action = action + (tone == CustomerMessageStore.Tone.PROFESSIONAL || !onWayEnabled
                    ? " DoorDash batched this route with another stop."
                    : " DoorDash batched this route with another stop, so I'll keep you updated!");
        }
        return salutation + " " + action;
    }

    private static String composeWaitUpdate(DeliveryContext c, CustomerMessageStore.Tone tone,
                                            boolean emojiOn, Set<String> used, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String place = store.isEmpty() ? "the store" : store;
        // Neutral wait icons only (never assume a kitchen chef 👨‍🍳 on retail/grocery/pharmacy pickups).
        String waitEmoji = takeStageEmoji(emojiOn, used, "⏳", "⏱️");
        // Only use a food emoji if Greeting was never sent (and it hasn't been used yet).
        String foodEmoji = !c.hasPriorMessage ? takeOrderEmoji(c, emojiOn, used, false) : "";
        String emojiTail = joinEmoji(foodEmoji, waitEmoji);
        String waited = c.waitMinutes >= 5 ? " (about " + c.waitMinutes + " min so far)" : "";
        String firstHi = !c.hasPriorMessage && !name.isEmpty() ? "Hi " + name + " — " : "";
        String headOut = c.stacked ? "head out" : "head your way";

        // Stick strictly to facts observed on screen: never claim "busy" or "slow line" unless Dasher literally showed it.
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (c.storeSaysBusy) {
                return "Quick update" + addr + ": " + place + " is busy and I am still waiting on your order"
                        + waited + emojiTail + ". I will " + headOut + " as soon as it is ready.";
            }
            if (c.storeSaysNotReady) {
                return "Quick update" + addr + ": " + place + " is still preparing your order" + waited + emojiTail
                        + ". I am waiting here and will " + headOut + " as soon as it is ready.";
            }
            return "Quick update" + addr + ": I am still at " + place + " waiting on your order" + waited + emojiTail
                    + " and will " + headOut + " as soon as it is ready.";
        }
        if (c.storeSaysBusy) {
            return firstHi + "Quick update" + (firstHi.isEmpty() ? addr : "") + " — " + place
                    + " is busy and I'm still waiting on your order" + waited + emojiTail
                    + " Thanks for your patience, I'll " + headOut + " as soon as it's ready!";
        }
        if (c.storeSaysNotReady) {
            return firstHi + "Quick update" + (firstHi.isEmpty() ? addr : "") + " — " + place
                    + " is still preparing your order" + waited + emojiTail
                    + " I'm waiting here and will " + headOut + " as soon as it's ready!";
        }
        if (variant == 0) {
            return firstHi + "Quick update" + (firstHi.isEmpty() ? addr : "") + " — I'm still at " + place
                    + " waiting on your order" + waited + emojiTail
                    + " I'll " + headOut + " as soon as it's ready!";
        }
        if (variant == 1) {
            return firstHi + "Just keeping you in the loop" + (firstHi.isEmpty() ? addr : "")
                    + "! Still waiting on your order at " + place + waited + emojiTail
                    + " I'll " + headOut + " the moment it's ready.";
        }
        return firstHi + "Still at " + place + " waiting on your order" + (firstHi.isEmpty() ? addr : "")
                + waited + emojiTail + " Heading " + (c.stacked ? "out" : "your way") + " as soon as it's ready!";
    }

    private static String composeOnTheWay(DeliveryContext c, CustomerMessageStore.Tone tone,
                                          boolean emojiOn, Set<String> used, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String orderPhrase = store.isEmpty() ? "your order"
                : (c.hasPriorMessage ? "your order" : "your " + store + " order");
        // Only pair an unused emoji genuinely matched from THIS customer's order items/store, plus a fresh travel icon.
        String unusedOrderEmoji = takeOrderEmoji(c, emojiOn, used, false);
        String travelEmoji = takeStageEmoji(emojiOn, used, "🚗", "🛣️", "📍");
        String emojiTail = joinEmoji(unusedOrderEmoji, travelEmoji);

        String etaClause = "";
        if (!c.etaText.isEmpty()) {
            boolean isClock = c.etaText.contains(":");
            etaClause = isClock
                    ? (tone == CustomerMessageStore.Tone.PROFESSIONAL
                            ? " Current estimated arrival is around " + c.etaText + "."
                            : " Current ETA is around " + c.etaText + "!")
                    : (tone == CustomerMessageStore.Tone.PROFESSIONAL
                            ? " Current estimated arrival is about " + c.etaText + " away."
                            : " Current ETA is about " + c.etaText + " away!");
        }
        // Only note stacked batching if not already mentioned in Greeting; never guess whether another stop is ahead.
        String extra = "";
        if (c.stacked && !c.hasPriorMessage) {
            extra = " DoorDash batched this route with another stop.";
        }

        // Acknowledge a prior store-wait update truthfully without assuming counter handoff vs shelf/checkout.
        if (c.sentWaitUpdate) {
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                return "Good news" + addr + " — I have your order and am on the way now" + emojiTail
                        + "." + etaClause + extra + " Thank you for waiting.";
            }
            return "Good news" + addr + " — I have your order and I'm on my way now!"
                    + emojiTail + etaClause + extra + " Thanks for waiting!";
        }

        // If no Greeting was sent yet, open warmly like a first message.
        String opener = !c.hasPriorMessage
                ? (name.isEmpty() ? "Hi! " : "Hi " + name + "! ")
                : "";
        String inlineAddr = opener.isEmpty() ? addr : "";

        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            String base = variant == 0
                    ? opener + "I have picked up " + orderPhrase + " and am on my way" + inlineAddr + emojiTail + "."
                    : opener + "Just left " + (store.isEmpty() ? "pickup" : store) + " with your order"
                            + inlineAddr + emojiTail + ".";
            return base + etaClause + extra;
        }
        if (tone == CustomerMessageStore.Tone.CASUAL) {
            String base = variant == 0
                    ? opener + "Picked up " + orderPhrase + inlineAddr + " and I'm on my way!" + emojiTail
                    : variant == 1
                    ? opener + "Picked up " + orderPhrase + inlineAddr + " — heading over now!" + emojiTail
                    : opener + "On the road with " + orderPhrase + inlineAddr + "!" + emojiTail;
            return base + etaClause + extra;
        }
        String base = variant == 0
                ? opener + "On my way with " + orderPhrase + inlineAddr + "!" + emojiTail
                : variant == 1
                ? opener + "Just picked up " + orderPhrase + inlineAddr + " — heading your way now!" + emojiTail
                : opener + "I have " + orderPhrase + " and I'm headed over" + inlineAddr + "!" + emojiTail;
        return base + etaClause + extra;
    }

    private static String composeDropOff(DeliveryContext c, CustomerMessageStore.Tone tone, DayPart part,
                                         boolean emojiOn, Set<String> used, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String orderPhrase = store.isEmpty() ? "Your order"
                : (c.hasPriorMessage ? "Your order" : "Your " + store + " order");
        String orderLower = store.isEmpty() ? "your order"
                : (c.hasPriorMessage ? "your order" : "your " + store + " order");

        // Use an unused order emoji only if no message has been sent yet; otherwise pick a neutral closing emoji
        // (🚪 only when LEAVE_AT_DOOR is confirmed; never 😋 in case the order is non-food retail/pharmacy/pet).
        String leadEmoji = !c.hasPriorMessage
                ? takeOrderEmoji(c, emojiOn, used, false)
                : (c.dropoffStyle == DropoffStyle.LEAVE_AT_DOOR
                        ? takeStageEmoji(emojiOn, used, "✨", "🙌", "🚪")
                        : takeStageEmoji(emojiOn, used, "🙌", "✨"));
        String emojiTail = leadEmoji.isEmpty() ? "" : " " + leadEmoji;
        String farewell = farewellPhrase(tone, part, emojiOn, used, variant);
        String opener = !c.hasPriorMessage && !name.isEmpty() ? "Hi " + name + "! " : "";
        String inlineAddr = opener.isEmpty() ? addr : "";

        if (c.dropoffStyle == DropoffStyle.LEAVE_AT_DOOR) {
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                return opener + orderPhrase + " has been left at your door" + inlineAddr + emojiTail + ". " + farewell;
            }
            String lead = variant == 0
                    ? opener + orderPhrase + " is right at your door" + inlineAddr + "!" + emojiTail
                    : variant == 1
                    ? opener + "Just left " + orderLower + " at your door" + inlineAddr + "!" + emojiTail
                    : opener + "All set" + inlineAddr + " — " + orderLower + " is at your door!" + emojiTail;
            return lead + " " + farewell;
        }
        if (c.dropoffStyle == DropoffStyle.HAND_TO_ME) {
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                return "Thank you for ordering" + addr + " — it was a pleasure delivering "
                        + orderLower + emojiTail + ". " + farewell;
            }
            String lead = variant == 0
                    ? "Great delivering " + orderLower + addr + "!" + emojiTail
                    : "Thanks so much" + addr + " — enjoy " + orderLower + "!" + emojiTail;
            return lead + " " + farewell;
        }
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            return opener + orderPhrase + " has been delivered" + inlineAddr + emojiTail + ". " + farewell;
        }
        String lead = variant == 0
                ? opener + orderPhrase + " has arrived" + inlineAddr + "!" + emojiTail
                : opener + "Just dropped off " + orderLower + inlineAddr + "!" + emojiTail;
        return lead + " " + farewell;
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
        String who = name.isEmpty() ? (tone == CustomerMessageStore.Tone.PROFESSIONAL ? "" : " there") : " " + name;
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (part == DayPart.MORNING) return "Good morning" + who + ".";
            if (part == DayPart.AFTERNOON) return "Good afternoon" + who + ".";
            return "Hello" + who + ".";
        }
        String wave = openerEmoji.isEmpty() ? "" : " " + openerEmoji;
        if (part == DayPart.MORNING && variant != 2) return "Good morning" + who + "!" + wave;
        if (tone == CustomerMessageStore.Tone.CASUAL) {
            return (variant == 1 ? "Hey" : "Hi") + who + "!" + wave;
        }
        return (variant == 0 ? "Hi" : variant == 1 ? "Hello" : "Hey") + who + "!" + wave;
    }

    private static String farewellPhrase(CustomerMessageStore.Tone tone, DayPart part, boolean emojiOn,
                                         Set<String> used, int variant) {
        String nightEmoji = part == DayPart.LATE_NIGHT ? takeStageEmoji(emojiOn, used, "🌙", "✨") : "";
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (part == DayPart.MORNING) return "Enjoy, and have a great morning.";
            if (part == DayPart.AFTERNOON) return "Enjoy, and have a great afternoon.";
            if (part == DayPart.EVENING) return "Enjoy, and have a pleasant evening.";
            return "Enjoy, and have a restful night.";
        }
        if (part == DayPart.MORNING) {
            return "Enjoy, and have a great morning!";
        }
        if (part == DayPart.AFTERNOON) {
            return variant == 1 ? "Enjoy, and have a great afternoon!" : "Enjoy, and have a great day!";
        }
        if (part == DayPart.EVENING) {
            return variant == 1 ? "Enjoy, and have a relaxing evening!" : "Enjoy your evening!";
        }
        return "Enjoy, and have a great night!" + (nightEmoji.isEmpty() ? "" : " " + nightEmoji);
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
        return new Prompt(stage, badge, hint, msg, shownIndex, VARIANT_COUNT, alreadySent);
    }

    static int currentLocalHour() {
        return Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    }

    private static String cleanLabel(String raw) {
        return raw == null ? "" : OfferEvidence.normalize(raw).trim();
    }

    private static String cleanLower(String raw) {
        return cleanLabel(raw).replace('’', '\'').toLowerCase(Locale.US);
    }

    // ---- Stateful in-memory delivery lifecycle tracker (scanner thread) ----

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
        private Stage manualStage;
        private int variantOffset;
        private DeliveryLocation.Proximity lastProximity;
        private final EnumSet<Stage> sent = EnumSet.noneOf(Stage.class);
        private final EnumSet<Stage> dismissed = EnumSet.noneOf(Stage.class);
        private final Set<String> usedEmojis = new LinkedHashSet<>();

        void onOfferAccepted(String offerStore, Integer stops, boolean isShopping, long uptimeMs) {
            if (!active || detectedStage == Stage.DROP_OFF) startNew(uptimeMs);
            if (stops != null && stops >= 3) stacked = true;
            // On stacked offers (multiple possible restaurants), wait for each pickup screen to confirm its own store.
            if (!stacked && offerStore != null && !offerStore.trim().isEmpty()) {
                storeName = offerStore.trim();
            }
            if (isShopping) shopping = true;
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

            boolean atStore = isAtStoreScreen(labels);
            boolean pickup = atStore || isPickupScreen(labels);
            // A fresh pickup screen after the prior order already reached DROP_OFF is a new delivery even if Dasher
            // skipped the "Finding offers" screen in between.
            if (pickup && completedDropOff()) {
                startNew(uptimeMs);
                lastProximity = proximity;
            }

            if (showsAny(labels, STACKED_MARKERS, null)) stacked = true;
            if (showsAny(labels, SHOPPING_MARKERS, null)) shopping = true;

            String readCustomer = extractCustomerFirstName(labels);
            if (!readCustomer.isEmpty()) {
                // Switching to a different customer (stacked or back-to-back) clears all per-customer facts so the
                // prior customer's store name, food items, drop-off style, ETA, stages, and emojis never leak over.
                if (!customerFirstName.isEmpty() && !customerFirstName.equalsIgnoreCase(readCustomer)) {
                    sent.clear();
                    dismissed.clear();
                    foodItems.clear();
                    storeName = "";
                    dropoffStyle = DropoffStyle.UNKNOWN;
                    etaText = "";
                    etaSeenAt = -1;
                    storeSaysNotReady = false;
                    storeSaysBusy = false;
                    if (pickup) {
                        leftPickup = false;
                        arrivedAtStore = false;
                        activelyShopping = false;
                        atStoreSinceMs = -1;
                    }
                    detectedStage = null;
                    usedEmojis.clear();
                    manualStage = null;
                }
                customerFirstName = readCustomer;
            }

            if (atStore) {
                arrivedAtStore = true;
                if (atStoreSinceMs < 0) atStoreSinceMs = uptimeMs;
            }
            if (showsAny(labels, ACTIVE_SHOPPING_LABELS, null)) {
                shopping = true;
                arrivedAtStore = true;
                activelyShopping = true;
                if (atStoreSinceMs < 0) atStoreSinceMs = uptimeMs;
            }

            // Self-heal accidental premature leftPickup/DROP_OFF if we return to a pickup screen while still at store.
            if (pickup && !sent.contains(Stage.ON_THE_WAY) && !sent.contains(Stage.DROP_OFF)
                    && (proximity == null || !proximity.hasLeftPickup())) {
                leftPickup = false;
                if (detectedStage == Stage.ON_THE_WAY || detectedStage == Stage.DROP_OFF) {
                    detectedStage = null;
                }
            }
            // Self-heal premature unsent DROP_OFF if live GPS proves we are still at pickup or far from destination.
            if (proximity != null && proximity.blocksDropOff()
                    && detectedStage == Stage.DROP_OFF && !sent.contains(Stage.DROP_OFF)) {
                detectedStage = (proximity.isAtPickup() && !leftPickup) ? Stage.GREETING : Stage.ON_THE_WAY;
            }

            // Only read store names on pickup screens (or before leaving pickup) so drop-off labels never overwrite it.
            if (pickup || !leftPickup) {
                String readStore = extractStoreName(labels, storeName, customerFirstName);
                if (!readStore.isEmpty()) storeName = readStore;
            }

            for (String item : extractFoodItems(labels, storeName, customerFirstName, atStore || activelyShopping)) {
                if (foodItems.size() >= MAX_ITEMS) break;
                if (!foodItems.contains(item)) foodItems.add(item);
            }
            DropoffStyle readStyle = extractDropoffStyle(labels);
            if (readStyle != DropoffStyle.UNKNOWN) dropoffStyle = readStyle;

            if (!pickup) {
                String readEta = extractEta(labels);
                if (!readEta.isEmpty()) {
                    etaText = readEta;
                    etaSeenAt = uptimeMs;
                } else if (etaSeenAt >= 0 && uptimeMs - etaSeenAt > ETA_FRESH_MS) {
                    etaText = "";
                    etaSeenAt = -1;
                }
            } else {
                etaText = "";
                etaSeenAt = -1;
            }

            if (showsAny(labels, STORE_NOT_READY_MARKERS, null)) storeSaysNotReady = true;
            if (showsAny(labels, STORE_BUSY_MARKERS, null)) storeSaysBusy = true;

            long atStoreWaitMs = atStoreSinceMs >= 0 && uptimeMs >= atStoreSinceMs ? uptimeMs - atStoreSinceMs : 0;
            boolean storeDelayCue = storeSaysNotReady || storeSaysBusy;
            Double remainingMiles = extractRemainingMiles(labels);

            Stage stage = detectStage(labels, atStoreSinceMs >= 0, leftPickup, atStoreWaitMs, storeDelayCue,
                    proximity, remainingMiles);
            if (stage == Stage.ON_THE_WAY || stage == Stage.DROP_OFF) {
                leftPickup = true;
            }
            if (stage != null) {
                // Monotonic progression per customer (once location guards approve the transition).
                if (detectedStage == null || stage.ordinal() >= detectedStage.ordinal()) {
                    detectedStage = stage;
                }
            }
            return currentPrompt(uptimeMs, hourOfDay, config, proximity);
        }

        /**
         * Milliseconds until a 5-minute actual at-store wait prompt should be re-checked, or -1 if none is pending.
         */
        long nextTimerDelayMs(long uptimeMs, CustomerMessageStore.Config config) {
            if (!active || config == null || !config.enabled || manualStage != null) return -1;
            if (!leftPickup && atStoreSinceMs >= 0 && config.stageEnabled(Stage.WAITING_UPDATE)
                    && !sent.contains(Stage.WAITING_UPDATE) && !dismissed.contains(Stage.WAITING_UPDATE)) {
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
                    && detectedStage == Stage.DROP_OFF && !sent.contains(Stage.DROP_OFF)) {
                detectedStage = (lastProximity.isAtPickup() && !leftPickup) ? Stage.GREETING : Stage.ON_THE_WAY;
            }
            Stage target = manualStage != null ? manualStage : detectedStage;
            if (target == null) return null;
            if (manualStage == null) {
                // Promote pickup -> WAITING_UPDATE once actual post-arrival store wait time reaches 5 min.
                if (!leftPickup && target == Stage.GREETING && atStoreSinceMs >= 0
                        && uptimeMs >= atStoreSinceMs && uptimeMs - atStoreSinceMs >= WAIT_PROMPT_MS
                        && (sent.contains(Stage.GREETING) || dismissed.contains(Stage.GREETING))) {
                    target = Stage.WAITING_UPDATE;
                    detectedStage = Stage.WAITING_UPDATE;
                }
                if (!config.stageEnabled(target) || sent.contains(target) || dismissed.contains(target)) {
                    return null;
                }
            }
            return buildPrompt(target, snapshot(uptimeMs), config, hourOfDay, variantOffset, sent.contains(target));
        }

        Prompt swapVariant(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            if (!active) return null;
            variantOffset = (variantOffset + 1) % VARIANT_COUNT;
            return currentPrompt(uptimeMs, hourOfDay, config);
        }

        Prompt cycleStage(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            if (!active) startNew(uptimeMs);
            Stage base = manualStage != null ? manualStage : (detectedStage != null ? detectedStage : Stage.GREETING);
            manualStage = base.next();
            variantOffset = 0;
            return currentPrompt(uptimeMs, hourOfDay, config);
        }

        Prompt openManual(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            if (config == null || !config.enabled) return null;
            if (!active) startNew(uptimeMs);
            manualStage = detectedStage != null ? detectedStage : Stage.GREETING;
            return currentPrompt(uptimeMs, hourOfDay, config);
        }

        void dismiss() {
            Stage target = manualStage != null ? manualStage : detectedStage;
            if (target != null) dismissed.add(target);
            manualStage = null;
        }

        void markSent(Stage stage, String sentText, long uptimeMs) {
            if (stage != null) {
                sent.add(stage);
                dismissed.remove(stage);
            }
            if (sentText != null && !sentText.isEmpty()) {
                usedEmojis.addAll(FoodEmoji.extractEmojis(sentText));
            }
            manualStage = null;
            variantOffset = 0;
        }

        String customerFirstName() {
            return customerFirstName;
        }

        boolean isActive() {
            return active;
        }

        boolean completedDropOff() {
            return detectedStage == Stage.DROP_OFF
                    && (sent.contains(Stage.DROP_OFF) || dismissed.contains(Stage.DROP_OFF));
        }

        void clear() {
            active = false;
            seed = 0;
            atStoreSinceMs = -1;
            arrivedAtStore = false;
            activelyShopping = false;
            leftPickup = false;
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
            manualStage = null;
            variantOffset = 0;
            lastProximity = null;
            sent.clear();
            dismissed.clear();
            usedEmojis.clear();
        }

        private void startNew(long uptimeMs) {
            clear();
            active = true;
            seed = Math.abs(uptimeMs / 1_000L);
        }

        private DeliveryContext snapshot(long uptimeMs) {
            int waitMins = atStoreSinceMs >= 0 && uptimeMs >= atStoreSinceMs
                    ? (int) ((uptimeMs - atStoreSinceMs) / 60_000L) : 0;
            String liveEta = (etaSeenAt >= 0 && uptimeMs >= etaSeenAt && uptimeMs - etaSeenAt <= ETA_FRESH_MS)
                    ? etaText : "";
            return new DeliveryContext(customerFirstName, storeName, foodItems, dropoffStyle, liveEta,
                    stacked, shopping, arrivedAtStore, activelyShopping, storeSaysNotReady, storeSaysBusy,
                    waitMins, seed, !sent.isEmpty(), sent.contains(Stage.WAITING_UPDATE), usedEmojis,
                    lastProximity);
        }
    }
}

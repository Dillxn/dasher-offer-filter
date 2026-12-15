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
 * memory (customer first name, store name, food items, drop-off style, ETA, stacked/shopping/busy/drink cues) to craft
 * natural, conversation-aware greeting, store-wait, on-the-way, and drop-off messages.
 *
 * <p>Key invariants:
 * <ul>
 *   <li><b>Accurate topics:</b> pickup/receipt screens never trigger drop-off or on-the-way prompts; delivery stages
 *       progress monotonically forward per customer.</li>
 *   <li><b>No reused emojis:</b> emojis already sent in a customer's conversation are tracked in memory and never
 *       repeated in later messages to that customer.</li>
 *   <li><b>Respectful cadence:</b> automatic prompts observe per-transition cooldowns so rapid pickups never double-text
 *       customers back-to-back (manual opens from the tab always remain available on demand).</li>
 *   <li><b>Privacy:</b> no customer name, item, or message text is ever written to storage, logs, history, or reports.</li>
 * </ul>
 */
final class CustomerMessages {
    /** How long on a pickup screen before prompting a proactive store-wait status update. */
    static final long WAIT_PROMPT_MS = 5 * 60_000L;
    /** Minimum spacing between Greeting and a store-wait update. */
    static final long COOLDOWN_GREETING_TO_WAIT_MS = 3 * 60_000L;
    /** Minimum spacing between Greeting and On the way so fast pickups don't double-text. */
    static final long COOLDOWN_GREETING_TO_ON_WAY_MS = 2 * 60_000L;
    /** Minimum spacing between a Wait update and On the way. */
    static final long COOLDOWN_WAIT_TO_ON_WAY_MS = 90_000L;
    /** Minimum spacing between any earlier message and Drop-off. */
    static final long COOLDOWN_TO_DROP_OFF_MS = 60_000L;
    /** Maximum food item labels kept in memory for emoji matching during one delivery. */
    static final int MAX_ITEMS = 12;
    /** Number of deterministic phrasing variations available per stage via Swap. */
    static final int VARIANT_COUNT = 3;

    enum Stage {
        GREETING("Greeting", "Heading to pickup"),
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

    /** Immutable snapshot of facts observed in memory during the current delivery. Never persisted or logged. */
    static final class DeliveryContext {
        final String customerFirstName;
        final String storeName;
        final List<String> foodItems;
        final DropoffStyle dropoffStyle;
        final String etaText;
        final boolean stacked;
        final boolean shopping;
        final boolean hasDrinks;
        final boolean storeBusy;
        final int waitMinutes;
        final long seed;
        final boolean hasPriorMessage;
        final boolean sentWaitUpdate;
        final Set<String> usedEmojis;

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean hasDrinks, boolean storeBusy, int waitMinutes, long seed) {
            this(customerFirstName, storeName, foodItems, dropoffStyle, etaText, stacked, shopping,
                    hasDrinks, storeBusy, waitMinutes, seed, false, false, Collections.emptySet());
        }

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean hasDrinks, boolean storeBusy, int waitMinutes, long seed,
                        boolean hasPriorMessage, boolean sentWaitUpdate, Set<String> usedEmojis) {
            this.customerFirstName = customerFirstName == null ? "" : customerFirstName;
            this.storeName = storeName == null ? "" : storeName;
            this.foodItems = foodItems == null ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(foodItems));
            this.dropoffStyle = dropoffStyle == null ? DropoffStyle.UNKNOWN : dropoffStyle;
            this.etaText = etaText == null ? "" : etaText;
            this.stacked = stacked;
            this.shopping = shopping;
            this.hasDrinks = hasDrinks;
            this.storeBusy = storeBusy;
            this.waitMinutes = Math.max(0, waitMinutes);
            this.seed = seed;
            this.hasPriorMessage = hasPriorMessage;
            this.sentWaitUpdate = sentWaitUpdate;
            this.usedEmojis = usedEmojis == null ? Collections.emptySet()
                    : Collections.unmodifiableSet(new LinkedHashSet<>(usedEmojis));
        }

        DeliveryContext withPrior(boolean priorMessage, boolean waitUpdate, Set<String> used) {
            return new DeliveryContext(customerFirstName, storeName, foodItems, dropoffStyle, etaText,
                    stacked, shopping, hasDrinks, storeBusy, waitMinutes, seed, priorMessage, waitUpdate, used);
        }

        static DeliveryContext sample() {
            return new DeliveryContext("Sam", "Taco Bell",
                    Arrays.asList("2x Crunchy Taco Supreme", "1x Baja Blast Freeze"),
                    DropoffStyle.LEAVE_AT_DOOR, "7:45 PM", false, false, true, false, 7, 42L);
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

    private static final Pattern ETA_TIME = Pattern.compile(
            "(?i)(?:deliver by|arriving at|eta|arrive by)\\s+(\\d{1,2}:\\d{2}\\s*(?:[ap]m)?)");
    private static final Pattern ETA_MINUTES = Pattern.compile(
            "(?i)^(?:about\\s+)?(\\d{1,2})\\s*(?:min|mins|minutes)(?:\\s+away)?$");

    // ---- Strict stage markers (pickup wins over ambiguous drop-off phrasing) ----

    /** Unambiguous pickup/store markers: whenever any of these shows, the dasher has NOT dropped off the order. */
    private static final List<String> PICKUP_PREFIXES = Arrays.asList(
            "pick up by ", "pickup by ", "pick up from ", "pickup from ", "verify items for ",
            "take photo of receipt", "photo of receipt");
    private static final List<String> PICKUP_LABELS = Arrays.asList(
            "arrived at store", "arrived at pickup", "complete pickup steps", "confirm pickup",
            "confirm pick up", "complete pickup", "slide to confirm pickup", "verify correct order",
            "verify items", "check you have the correct order from pick-up", "start shopping",
            "proceed to checkout", "take a photo of the receipt", "take photo of the receipt",
            "take photo of receipt", "receipt photo", "verify pickup", "confirm order",
            "picked up order", "waiting for your order", "order still being prepared",
            "still being prepared", "order not ready", "tell us what's happening");

    /** Unambiguous drop-off arrival/completion markers (never bare "take photo" or "complete delivery steps"). */
    private static final List<String> DROP_OFF_COMPLETE_STRONG = Arrays.asList(
            "take photo of drop-off location", "take photo of drop off location",
            "take a photo of drop-off", "take a photo of the drop-off",
            "take photo of where you left", "drop-off photo",
            "confirm to complete delivery", "handed order to customer",
            "confirm you handed order directly to customer",
            "arrived at customer", "arrived at drop-off", "arrived at dropoff");
    /** Exact-match-only completion labels (never substring-matching "complete delivery steps"). */
    private static final Set<String> DROP_OFF_COMPLETE_EXACT = new HashSet<>(Arrays.asList(
            "complete delivery", "confirm drop-off", "confirm dropoff"));

    /** Drop-off leg (en route to customer) markers — checked only when no pickup markers are on screen. */
    private static final List<String> DROP_OFF_ROUTE_PREFIXES = Arrays.asList(
            "deliver by ", "delivery for ", "deliver to ", "drop-off for ", "dropoff for ", "arriving at ");
    private static final List<String> DROP_OFF_ROUTE_LABELS = Arrays.asList(
            "complete delivery steps", "leave it at the door", "hand it to me");

    private static final List<String> BUSY_MARKERS = Arrays.asList(
            "still being prepared", "order not ready", "order still being prepared",
            "tell us what's happening", "waiting for your order", "long line",
            "drive-thru", "drive thru", "store busy", "store is busy", "could not get help");
    private static final List<String> STACKED_MARKERS = Arrays.asList(
            "multiple dropoffs", "multiple drop-offs", "pick up 2 orders", "pick up 3 orders",
            "2 orders", "3 orders", "stacked", "2nd order", "second order", "next stop");
    private static final List<String> SHOPPING_MARKERS = Arrays.asList(
            "shop & deliver", "shop and deliver", "start shopping", "red card",
            "proceed to checkout", "items to shop", "scanning barcode");
    private static final List<String> DRINK_REMINDER_MARKERS = Arrays.asList(
            "remember to grab the drinks", "don't forget the drinks", "includes drinks");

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

    static String extractStoreName(List<String> labels, String fallbackStore) {
        if (labels != null) {
            String fromOffer = StoreName.read(labels);
            if (!fromOffer.isEmpty()) return fromOffer;
            for (String rawLabel : labels) {
                String raw = cleanLabel(rawLabel);
                Matcher prefixed = STORE_PREFIX.matcher(raw);
                if (prefixed.matches()) {
                    String candidate = prefixed.group(1).replaceAll("[.!?…]+$", "").trim();
                    String lower = candidate.toLowerCase(Locale.US);
                    if (candidate.length() >= 2 && candidate.length() <= StoreName.MOST_CHARS
                            && !NON_STORE_DESTINATIONS.contains(lower)
                            && !lower.startsWith("store ")
                            && !PersonalText.mask(candidate).contains(PersonalText.ADDRESS)) {
                        return candidate;
                    }
                }
            }
        }
        return fallbackStore == null ? "" : fallbackStore.trim();
    }

    static List<String> extractFoodItems(List<String> labels) {
        List<String> items = new ArrayList<>();
        if (labels == null || labels.isEmpty()) return items;
        boolean underItemsHeading = false;
        int afterHeadingCount = 0;
        for (String rawLabel : labels) {
            String raw = cleanLabel(rawLabel);
            if (raw.isEmpty()) continue;
            if (ITEM_HEADING.matcher(raw).matches()) {
                underItemsHeading = true;
                afterHeadingCount = 0;
                continue;
            }
            if (NOT_FOOD_ITEM.matcher(raw).matches()) {
                if (underItemsHeading && afterHeadingCount > 0) underItemsHeading = false;
                continue;
            }
            Matcher qty = QTY_ITEM.matcher(raw);
            if (qty.matches()) {
                String name = qty.group(3).trim();
                if (plausibleFoodItem(name) && !items.contains(name)) {
                    items.add(name);
                    if (items.size() >= MAX_ITEMS) break;
                }
                continue;
            }
            if (underItemsHeading && afterHeadingCount < 8) {
                afterHeadingCount++;
                if (plausibleFoodItem(raw) && FoodEmoji.matchFood(raw) != null && !items.contains(raw)) {
                    items.add(raw);
                    if (items.size() >= MAX_ITEMS) break;
                }
            }
        }
        return items;
    }

    private static boolean plausibleFoodItem(String name) {
        if (name == null) return false;
        String trimmed = name.trim();
        if (trimmed.length() < 3 || trimmed.length() > 64) return false;
        if (trimmed.contains("$") || NOT_FOOD_ITEM.matcher(trimmed).matches()) return false;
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
            if (mins.matches()) {
                int m = Integer.parseInt(mins.group(1));
                if (m >= 1 && m <= 60) return m + " min";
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

    static boolean isPickupScreen(List<String> labels) {
        return showsAny(labels, PICKUP_LABELS, PICKUP_PREFIXES);
    }

    /**
     * Classifies which lifecycle stage Dasher's current delivery screen corresponds to, or null if not clearly one.
     * Pickup/receipt screens unconditionally stay in pickup stages ({@link Stage#GREETING} /
     * {@link Stage#WAITING_UPDATE}) so a receipt photo or pickup verification never triggers a drop-off prompt.
     */
    static Stage detectStage(List<String> labels, boolean pickupSeen, boolean leftPickup,
                             long waitMs, boolean storeBusy) {
        if (labels == null || labels.isEmpty()) return null;
        if (isPickupScreen(labels)) {
            if (leftPickup) return null; // Never regress backward once already on the drop-off leg.
            return (storeBusy || waitMs >= WAIT_PROMPT_MS) ? Stage.WAITING_UPDATE : Stage.GREETING;
        }
        if (showsAny(labels, DROP_OFF_COMPLETE_STRONG, null)) {
            return Stage.DROP_OFF;
        }
        boolean dropoffRoute = showsAny(labels, DROP_OFF_ROUTE_LABELS, DROP_OFF_ROUTE_PREFIXES);
        if (showsExact(labels, DROP_OFF_COMPLETE_EXACT) && (leftPickup || dropoffRoute)) {
            return Stage.DROP_OFF;
        }
        if (dropoffRoute) {
            return Stage.ON_THE_WAY;
        }
        if (pickupSeen && !leftPickup && (storeBusy || waitMs >= WAIT_PROMPT_MS)) {
            return Stage.WAITING_UPDATE;
        }
        return null;
    }

    // ---- Deterministic, conversation-aware message composer (zero LLM) ----

    static String compose(Stage stage, DeliveryContext ctx, CustomerMessageStore.Config config,
                          int hourOfDay, int variantOffset) {
        if (stage == null) stage = Stage.GREETING;
        DeliveryContext c = ctx == null ? new DeliveryContext("", "", null, DropoffStyle.UNKNOWN, "",
                false, false, false, false, 0, 0L) : ctx;
        CustomerMessageStore.Tone tone = config == null ? CustomerMessageStore.Tone.FRIENDLY : config.tone;
        boolean emojiOn = config == null || config.includeEmoji;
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
                body = composeGreeting(c, tone, part, emojiOn, used, name, store, variant);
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
                                          boolean emojiOn, Set<String> used, String name, String store, int variant) {
        // Reserve secondary food/drink emojis for later stages by picking a single primary order emoji here.
        String openerEmoji = part == DayPart.MORNING
                ? takeStageEmoji(emojiOn, used, "☀️", "👋")
                : part == DayPart.LATE_NIGHT
                ? takeStageEmoji(emojiOn, used, "🌙", "👋")
                : takeStageEmoji(emojiOn, used, "👋");
        String foodEmoji = takeOrderEmoji(c, emojiOn, used, false);

        String salutation = greetingOpener(tone, part, openerEmoji, name, variant);
        String orderPhrase = store.isEmpty() ? "your order" : "your " + store + " order";
        String emojiTail = foodEmoji.isEmpty() ? "" : " " + foodEmoji;

        String action;
        if (c.shopping) {
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                action = store.isEmpty()
                        ? "I have started shopping for your order" + emojiTail + " and will reach out if anything needs a swap."
                        : "I have started shopping for your order at " + store + emojiTail + " and will reach out if anything needs a swap.";
            } else if (variant == 1) {
                action = store.isEmpty()
                        ? "Starting to shop your order now" + emojiTail + " — I'll message you if anything is out of stock!"
                        : "Starting to shop your order at " + store + emojiTail + " — I'll message you if anything is out of stock!";
            } else {
                action = store.isEmpty()
                        ? "I'm shopping your order now" + emojiTail + " and will let you know if anything needs a substitution!"
                        : "I'm at " + store + " shopping your order now" + emojiTail + " and will let you know if anything needs a swap!";
            }
        } else if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            action = variant == 0
                    ? "I am on my way to pick up " + orderPhrase + emojiTail + "."
                    : variant == 1
                    ? "I have been assigned to " + orderPhrase + emojiTail + " and am heading to the pickup now."
                    : "I am heading to pick up " + orderPhrase + emojiTail + " and will update you once I am on the way.";
        } else if (tone == CustomerMessageStore.Tone.CASUAL) {
            action = variant == 0
                    ? "Heading over to grab " + orderPhrase + " now" + emojiTail + "!"
                    : variant == 1
                    ? "On my way to pick up " + orderPhrase + emojiTail + " — I'll keep you posted!"
                    : "Just got " + orderPhrase + emojiTail + " and heading to pick it up now!";
        } else {
            action = variant == 0
                    ? "I'm heading to pick up " + orderPhrase + " now" + emojiTail + " and will keep you posted!"
                    : variant == 1
                    ? "I'm on my way to grab " + orderPhrase + emojiTail + "! I'll update you once I'm headed your way."
                    : "Just got " + orderPhrase + emojiTail + " — heading over to pick it up now!";
        }

        if (c.stacked) {
            action = action + (tone == CustomerMessageStore.Tone.PROFESSIONAL
                    ? " DoorDash paired another nearby stop on this route, so I will keep you updated."
                    : " DoorDash paired another quick stop on my route, so I'll keep you posted!");
        }
        return salutation + " " + action;
    }

    private static String composeWaitUpdate(DeliveryContext c, CustomerMessageStore.Tone tone,
                                            boolean emojiOn, Set<String> used, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String place = store.isEmpty() ? "the store" : store;
        String waitEmoji = takeStageEmoji(emojiOn, used, "⏳", "👨‍🍳", "⏱️");
        // Only use a food emoji if Greeting was never sent (and it hasn't been used yet).
        String foodEmoji = !c.hasPriorMessage ? takeOrderEmoji(c, emojiOn, used, false) : "";
        String emojiTail = joinEmoji(foodEmoji, waitEmoji);
        String waited = c.waitMinutes >= 6 ? " (about " + c.waitMinutes + " min so far)" : "";
        String firstHi = !c.hasPriorMessage && !name.isEmpty() ? "Hi " + name + " — " : "";

        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (c.storeBusy) {
                return "Quick update" + addr + ": " + place + " is busy and still preparing your order"
                        + waited + emojiTail + ". I am waiting here and will head straight to you once it is ready.";
            }
            return "Quick update" + addr + ": " + place + " is still preparing your order" + waited + emojiTail
                    + ". I will let you know as soon as I am on my way.";
        }
        if (c.storeBusy) {
            if (variant == 1) {
                return firstHi + "Quick heads-up" + (firstHi.isEmpty() ? addr : "") + " — the line at " + place
                        + " is moving a bit slow" + waited + emojiTail + " Hanging tight and heading right over once it's up!";
            }
            return firstHi + "Quick update" + (firstHi.isEmpty() ? addr : "") + " — " + place
                    + " is pretty busy and still working on your order" + waited + emojiTail
                    + " Thanks for your patience, I'll head straight over as soon as it's ready!";
        }
        if (variant == 0) {
            return firstHi + "Quick update" + (firstHi.isEmpty() ? addr : "") + " — " + place
                    + " is still finishing up your order" + waited + emojiTail
                    + " I'm right here waiting and will head straight to you once it's ready!";
        }
        if (variant == 1) {
            return firstHi + "Just keeping you in the loop" + (firstHi.isEmpty() ? addr : "") + "! " + place
                    + " is still working on your order" + waited + emojiTail
                    + " I'll be on the road the moment they hand it over.";
        }
        return firstHi + "Still hanging tight at " + place + " for your order" + (firstHi.isEmpty() ? addr : "")
                + waited + emojiTail + " Heading your way as soon as it's ready!";
    }

    private static String composeOnTheWay(DeliveryContext c, CustomerMessageStore.Tone tone,
                                          boolean emojiOn, Set<String> used, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String orderPhrase = store.isEmpty() ? "your order"
                : (c.hasPriorMessage ? "your order" : "your " + store + " order");
        // If Greeting was not sent, lead with an unused food emoji; if Greeting was sent, only pair an UNUSED
        // secondary item/drink emoji (e.g. drink or fries), plus a fresh travel emoji.
        String unusedOrderEmoji = takeOrderEmoji(c, emojiOn, used, false);
        String travelEmoji = takeStageEmoji(emojiOn, used, "🚗", "🛣️", "📍");
        String emojiTail = joinEmoji(unusedOrderEmoji, travelEmoji);

        String etaClause = "";
        if (!c.etaText.isEmpty()) {
            boolean isClock = c.etaText.contains(":");
            etaClause = isClock
                    ? (tone == CustomerMessageStore.Tone.PROFESSIONAL
                            ? " Estimated arrival is around " + c.etaText + "."
                            : " Should be there around " + c.etaText + "!")
                    : (tone == CustomerMessageStore.Tone.PROFESSIONAL
                            ? " Estimated arrival is about " + c.etaText + " away."
                            : " About " + c.etaText + " out!");
        }
        String extra = "";
        if (c.stacked) {
            extra = tone == CustomerMessageStore.Tone.PROFESSIONAL
                    ? " I have one quick drop-off ahead on the route, then I am coming straight to you."
                    : " I have one quick stop ahead of yours, then I'm headed straight to you!";
        } else if (c.hasDrinks) {
            extra = tone == CustomerMessageStore.Tone.PROFESSIONAL
                    ? " I double-checked that your drinks are included."
                    : " Double-checked your drinks are in the bag too!";
        }

        // Acknowledge a prior store-wait update naturally!
        if (c.sentWaitUpdate) {
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                return "Good news" + addr + " — your order is ready and I am on my way now" + emojiTail
                        + "." + etaClause + extra + " Thank you for waiting.";
            }
            return "Good news" + addr + " — they just handed over your order and I'm heading straight to you now!"
                    + emojiTail + etaClause + extra + " Thanks for hanging tight!";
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
                    ? opener + "Got " + orderPhrase + " and I'm on my way" + inlineAddr + "!" + emojiTail
                    : variant == 1
                    ? opener + "Picked up " + orderPhrase + inlineAddr + " — heading over now!" + emojiTail
                    : opener + "On the road with " + orderPhrase + inlineAddr + "!" + emojiTail;
            return base + etaClause + extra;
        }
        String base = variant == 0
                ? opener + "On my way with " + orderPhrase + inlineAddr + "!" + emojiTail
                : variant == 1
                ? opener + "Just picked up " + orderPhrase + inlineAddr + " — heading your way now!" + emojiTail
                : opener + "Got " + orderPhrase + " packed up and I'm headed over" + inlineAddr + "!" + emojiTail;
        return base + etaClause + extra;
    }

    private static String composeDropOff(DeliveryContext c, CustomerMessageStore.Tone tone, DayPart part,
                                         boolean emojiOn, Set<String> used, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String orderPhrase = store.isEmpty() ? "Your order"
                : (c.hasPriorMessage ? "Your order" : "Your " + store + " order");
        String orderLower = store.isEmpty() ? "your order"
                : (c.hasPriorMessage ? "your order" : "your " + store + " order");

        // Use an unused food emoji only if no message has been sent yet; otherwise pick a fresh closing emoji.
        String leadEmoji = !c.hasPriorMessage
                ? takeOrderEmoji(c, emojiOn, used, false)
                : (c.dropoffStyle == DropoffStyle.LEAVE_AT_DOOR
                        ? takeStageEmoji(emojiOn, used, "✨", "🙌", "🚪", "😋")
                        : takeStageEmoji(emojiOn, used, "🙌", "✨", "😋", "🎉"));
        String emojiTail = leadEmoji.isEmpty() ? "" : " " + leadEmoji;
        String farewell = farewellPhrase(tone, part, emojiOn, used, variant);
        String opener = !c.hasPriorMessage && !name.isEmpty() ? "Hi " + name + "! " : "";
        String inlineAddr = opener.isEmpty() ? addr : "";

        if (c.dropoffStyle == DropoffStyle.LEAVE_AT_DOOR) {
            String quiet = part == DayPart.LATE_NIGHT
                    ? (tone == CustomerMessageStore.Tone.PROFESSIONAL
                            ? " I did not knock or ring to keep things quiet."
                            : " Kept it quiet for the night!")
                    : "";
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                return opener + orderPhrase + " has been left at your door" + inlineAddr + emojiTail + "."
                        + quiet + " " + farewell;
            }
            String lead = variant == 0
                    ? opener + orderPhrase + " is right at your door" + inlineAddr + "!" + emojiTail
                    : variant == 1
                    ? opener + "Just left " + orderLower + " at your door" + inlineAddr + "!" + emojiTail
                    : opener + "All set" + inlineAddr + " — " + orderLower + " is waiting at your door!" + emojiTail;
            return lead + quiet + " " + farewell;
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
        String sunEmoji = part == DayPart.MORNING ? takeStageEmoji(emojiOn, used, "☀️", "✨") : "";
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (part == DayPart.MORNING) return "Enjoy, and have a great morning.";
            if (part == DayPart.AFTERNOON) return "Enjoy, and have a great afternoon.";
            if (part == DayPart.EVENING) return "Enjoy, and have a pleasant evening.";
            return "Enjoy, and have a restful night.";
        }
        if (part == DayPart.MORNING) {
            return "Enjoy, and have a great morning!" + (sunEmoji.isEmpty() ? "" : " " + sunEmoji);
        }
        if (part == DayPart.AFTERNOON) {
            return variant == 1 ? "Enjoy, and have an awesome afternoon!" : "Enjoy your meal and have a great day!";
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
        if (c.shopping) parts.add("Shop & Deliver");
        if (c.stacked) parts.add("Stacked");
        if (stage == Stage.WAITING_UPDATE && c.waitMinutes >= 5) parts.add(c.waitMinutes + " min wait");
        else if (stage == Stage.WAITING_UPDATE && c.storeBusy) parts.add("Store busy");
        if (stage == Stage.ON_THE_WAY && !c.etaText.isEmpty()) parts.add("ETA " + c.etaText);
        if (stage == Stage.ON_THE_WAY && c.hasDrinks) parts.add("Drinks");
        if (stage == Stage.DROP_OFF && c.dropoffStyle == DropoffStyle.LEAVE_AT_DOOR) {
            parts.add(DayPart.ofHour(hourOfDay) == DayPart.LATE_NIGHT ? "Quiet drop-off" : "Leave at door");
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
     * Tracks one active delivery's messaging state strictly in memory. Enforces monotonic stage progression per
     * customer, conversation-wide emoji uniqueness, and respectful inter-message cadence. Never persists customer
     * names, food items, or messages.
     */
    static final class Tracker {
        private boolean active;
        private long seed;
        private long pickupSeenAt = -1;
        private boolean leftPickup;
        private String customerFirstName = "";
        private String storeName = "";
        private final List<String> foodItems = new ArrayList<>();
        private DropoffStyle dropoffStyle = DropoffStyle.UNKNOWN;
        private String etaText = "";
        private boolean stacked;
        private boolean shopping;
        private boolean hasDrinks;
        private boolean storeBusy;
        private Stage detectedStage;
        private Stage manualStage;
        private int variantOffset;
        private long lastSentAt = -1;
        private Stage lastSentStage;
        private final EnumSet<Stage> sent = EnumSet.noneOf(Stage.class);
        private final EnumSet<Stage> dismissed = EnumSet.noneOf(Stage.class);
        private final Set<String> usedEmojis = new LinkedHashSet<>();

        void onOfferAccepted(String offerStore, Integer stops, boolean isShopping, long uptimeMs) {
            if (!active) startNew(uptimeMs);
            if (offerStore != null && !offerStore.trim().isEmpty()) storeName = offerStore.trim();
            if (stops != null && stops >= 3) stacked = true;
            if (isShopping) shopping = true;
        }

        Prompt onRouteScreen(List<String> labels, long uptimeMs, int hourOfDay,
                             CustomerMessageStore.Config config) {
            if (config == null || !config.enabled || labels == null || labels.isEmpty()) return null;
            if (!active) startNew(uptimeMs);

            String readCustomer = extractCustomerFirstName(labels);
            if (!readCustomer.isEmpty()) {
                // New customer on a stacked drop-off starts a fresh conversation (fresh stages, cadence, emojis).
                if (!customerFirstName.isEmpty() && !customerFirstName.equalsIgnoreCase(readCustomer) && stacked) {
                    sent.clear();
                    dismissed.clear();
                    if (isPickupScreen(labels)) {
                        foodItems.clear();
                        leftPickup = false;
                        pickupSeenAt = -1;
                        storeBusy = false;
                    }
                    detectedStage = null;
                    etaText = "";
                    dropoffStyle = DropoffStyle.UNKNOWN;
                    usedEmojis.clear();
                    lastSentAt = -1;
                    lastSentStage = null;
                    manualStage = null;
                }
                customerFirstName = readCustomer;
            }
            String readStore = extractStoreName(labels, storeName);
            if (!readStore.isEmpty()) storeName = readStore;
            for (String item : extractFoodItems(labels)) {
                if (foodItems.size() >= MAX_ITEMS) break;
                if (!foodItems.contains(item)) foodItems.add(item);
            }
            DropoffStyle readStyle = extractDropoffStyle(labels);
            if (readStyle != DropoffStyle.UNKNOWN) dropoffStyle = readStyle;
            boolean pickup = isPickupScreen(labels);
            if (!pickup) {
                String readEta = extractEta(labels);
                if (!readEta.isEmpty()) etaText = readEta;
            }
            if (showsAny(labels, STACKED_MARKERS, null)) stacked = true;
            if (showsAny(labels, SHOPPING_MARKERS, null)) shopping = true;
            if (showsAny(labels, BUSY_MARKERS, null)) storeBusy = true;
            if (showsAny(labels, DRINK_REMINDER_MARKERS, null) || FoodEmoji.hasDrink(foodItems, storeName)) {
                hasDrinks = true;
            }

            if (pickup && pickupSeenAt < 0) pickupSeenAt = uptimeMs;
            long waitMs = pickupSeenAt >= 0 && uptimeMs >= pickupSeenAt ? uptimeMs - pickupSeenAt : 0;

            Stage stage = detectStage(labels, pickupSeenAt >= 0, leftPickup, waitMs, storeBusy);
            if (stage == Stage.ON_THE_WAY || stage == Stage.DROP_OFF) {
                leftPickup = true;
            }
            if (stage != null) {
                // Monotonic progression per customer: never regress from DROP_OFF back to ON_THE_WAY.
                if (detectedStage == null || stage.ordinal() >= detectedStage.ordinal()) {
                    detectedStage = stage;
                }
            }
            return currentPrompt(uptimeMs, hourOfDay, config);
        }

        /** Minimum milliseconds to wait after the last sent message before auto-prompting {@code target}. */
        long requiredCooldownMs(Stage target) {
            if (lastSentAt < 0 || lastSentStage == null || target == null) return 0;
            if (target == Stage.DROP_OFF) return COOLDOWN_TO_DROP_OFF_MS;
            if (target == Stage.WAITING_UPDATE) return COOLDOWN_GREETING_TO_WAIT_MS;
            if (target == Stage.ON_THE_WAY) {
                return lastSentStage == Stage.WAITING_UPDATE
                        ? COOLDOWN_WAIT_TO_ON_WAY_MS
                        : COOLDOWN_GREETING_TO_ON_WAY_MS;
            }
            return COOLDOWN_GREETING_TO_ON_WAY_MS;
        }

        /** Milliseconds remaining until an automatic prompt's cadence cooldown clears, or 0 if ready now. */
        long cadenceRemainingMs(Stage target, long uptimeMs) {
            long needed = requiredCooldownMs(target);
            if (needed <= 0 || lastSentAt < 0) return 0;
            long elapsed = uptimeMs >= lastSentAt ? uptimeMs - lastSentAt : 0;
            return Math.max(0, needed - elapsed);
        }

        /**
         * Milliseconds until an automatic prompt should be re-checked (either for a cadence cooldown or a 5-minute
         * pickup wait prompt), or -1 if no automatic prompt is waiting on a timer.
         */
        long nextTimerDelayMs(long uptimeMs, CustomerMessageStore.Config config) {
            if (!active || config == null || !config.enabled || manualStage != null) return -1;
            if (detectedStage != null && config.stageEnabled(detectedStage)
                    && !sent.contains(detectedStage) && !dismissed.contains(detectedStage)) {
                long rem = cadenceRemainingMs(detectedStage, uptimeMs);
                if (rem > 0) return rem;
            }
            if (!leftPickup && pickupSeenAt >= 0 && config.stageEnabled(Stage.WAITING_UPDATE)
                    && !sent.contains(Stage.WAITING_UPDATE) && !dismissed.contains(Stage.WAITING_UPDATE)) {
                long waited = uptimeMs >= pickupSeenAt ? uptimeMs - pickupSeenAt : 0;
                long waitRem = Math.max(0, WAIT_PROMPT_MS - waited);
                long cadRem = cadenceRemainingMs(Stage.WAITING_UPDATE, uptimeMs);
                long delay = Math.max(waitRem, cadRem);
                if (delay > 0) return delay;
            }
            return -1;
        }

        Prompt currentPrompt(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            if (!active || config == null || !config.enabled) return null;
            Stage target = manualStage != null ? manualStage : detectedStage;
            if (target == null) return null;
            if (manualStage == null) {
                // Promote pickup -> WAITING_UPDATE if timer elapsed on a static pickup screen.
                if (!leftPickup && target == Stage.GREETING && pickupSeenAt >= 0
                        && uptimeMs >= pickupSeenAt && uptimeMs - pickupSeenAt >= WAIT_PROMPT_MS
                        && (sent.contains(Stage.GREETING) || dismissed.contains(Stage.GREETING))) {
                    target = Stage.WAITING_UPDATE;
                    detectedStage = Stage.WAITING_UPDATE;
                }
                if (!config.stageEnabled(target) || sent.contains(target) || dismissed.contains(target)) {
                    return null;
                }
                if (cadenceRemainingMs(target, uptimeMs) > 0) {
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
                lastSentStage = stage;
                lastSentAt = uptimeMs;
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

        void clear() {
            active = false;
            seed = 0;
            pickupSeenAt = -1;
            leftPickup = false;
            customerFirstName = "";
            storeName = "";
            foodItems.clear();
            dropoffStyle = DropoffStyle.UNKNOWN;
            etaText = "";
            stacked = false;
            shopping = false;
            hasDrinks = false;
            storeBusy = false;
            detectedStage = null;
            manualStage = null;
            variantOffset = 0;
            lastSentAt = -1;
            lastSentStage = null;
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
            int waitMins = pickupSeenAt >= 0 && uptimeMs >= pickupSeenAt
                    ? (int) ((uptimeMs - pickupSeenAt) / 60_000L) : 0;
            return new DeliveryContext(customerFirstName, storeName, foodItems, dropoffStyle, etaText,
                    stacked, shopping, hasDrinks, storeBusy, waitMins, seed,
                    !sent.isEmpty(), sent.contains(Stage.WAITING_UPDATE), usedEmojis);
        }
    }
}

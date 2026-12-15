package com.local.dasherfilter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic, zero-LLM customer delivery lifecycle messaging engine. Reads raw Dasher delivery labels strictly in
 * memory (customer first name, store name, food items, drop-off style, ETA, stacked/shopping/busy/drink cues) to craft
 * tailored greeting, store-wait, on-the-way, and drop-off messages. Every send requires explicit per-message approval
 * from the user; no customer name, item, or message text is ever written to storage, logs, history, or reports.
 */
final class CustomerMessages {
    /** How long on a pickup screen before prompting a proactive store-wait status update. */
    static final long WAIT_PROMPT_MS = 5 * 60_000L;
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

        DeliveryContext(String customerFirstName, String storeName, List<String> foodItems,
                        DropoffStyle dropoffStyle, String etaText, boolean stacked, boolean shopping,
                        boolean hasDrinks, boolean storeBusy, int waitMinutes, long seed) {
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
            "leave", "hand", "meet", "verify", "complete", "confirm", "arrived", "arriving", "merchant"));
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
                    + "|this dash.*|make this.*|remember to.*)$");

    private static final Pattern ETA_TIME = Pattern.compile(
            "(?i)(?:deliver by|arriving at|eta|arrive by)\\s+(\\d{1,2}:\\d{2}\\s*(?:[ap]m)?)");
    private static final Pattern ETA_MINUTES = Pattern.compile(
            "(?i)^(?:about\\s+)?(\\d{1,2})\\s*(?:min|mins|minutes)(?:\\s+away)?$");

    private static final List<String> DROP_OFF_COMPLETE_MARKERS = Arrays.asList(
            "take photo of drop-off location", "take photo", "confirm to complete delivery",
            "complete delivery", "handed order to customer", "confirm you handed order directly to customer",
            "arrived at customer", "arrived at drop-off", "arrived at dropoff", "arriving soon");
    private static final List<String> DROP_OFF_ROUTE_PREFIXES = Arrays.asList(
            "deliver by ", "delivery for ", "deliver to ", "drop-off for ", "dropoff for ", "arriving at ");
    private static final List<String> DROP_OFF_ROUTE_LABELS = Arrays.asList(
            "complete delivery steps", "leave it at the door", "hand it to me",
            "remember to grab the drinks before delivering the order");
    private static final List<String> PICKUP_PREFIXES = Arrays.asList(
            "pick up by ", "pickup by ", "pick up from ", "pickup from ", "verify items for ");
    private static final List<String> PICKUP_LABELS = Arrays.asList(
            "arrived at store", "arrived at pickup", "complete pickup steps", "confirm pickup",
            "confirm pick up", "complete pickup", "slide to confirm pickup", "verify correct order",
            "check you have the correct order from pick-up", "start shopping", "proceed to checkout");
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
        // Fallback: standalone "Sam P" / "Noel G." as Dasher prints on pickup details.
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
        // Capitalize nicely if the customer entered all lowercase ("sam" -> "Sam").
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

    /** Classifies which lifecycle stage Dasher's current delivery screen corresponds to, or null if not a route screen. */
    static Stage detectStage(List<String> labels, boolean pickupSeen, long waitMs, boolean storeBusy) {
        if (labels == null || labels.isEmpty()) return null;
        if (showsAny(labels, DROP_OFF_COMPLETE_MARKERS, null)) return Stage.DROP_OFF;
        boolean pickup = showsAny(labels, PICKUP_LABELS, PICKUP_PREFIXES);
        boolean dropoffRoute = showsAny(labels, DROP_OFF_ROUTE_LABELS, DROP_OFF_ROUTE_PREFIXES);
        if (pickup && !dropoffRoute) {
            return (storeBusy || waitMs >= WAIT_PROMPT_MS) ? Stage.WAITING_UPDATE : Stage.GREETING;
        }
        if (dropoffRoute) {
            return Stage.ON_THE_WAY;
        }
        if (pickup) {
            return (storeBusy || waitMs >= WAIT_PROMPT_MS) ? Stage.WAITING_UPDATE : Stage.GREETING;
        }
        if (pickupSeen && (storeBusy || waitMs >= WAIT_PROMPT_MS)) {
            return Stage.WAITING_UPDATE;
        }
        return null;
    }

    // ---- Deterministic message composer (zero LLM) ----

    static String compose(Stage stage, DeliveryContext ctx, CustomerMessageStore.Config config,
                          int hourOfDay, int variantOffset) {
        if (stage == null) stage = Stage.GREETING;
        DeliveryContext c = ctx == null ? new DeliveryContext("", "", null, DropoffStyle.UNKNOWN, "",
                false, false, false, false, 0, 0L) : ctx;
        CustomerMessageStore.Tone tone = config == null ? CustomerMessageStore.Tone.FRIENDLY : config.tone;
        boolean emojiOn = config == null || config.includeEmoji;
        String dasherName = config == null ? "" : config.dasherName;
        DayPart part = DayPart.ofHour(hourOfDay);

        String foodEmoji = emojiOn ? FoodEmoji.forOrder(c.foodItems, c.storeName, c.shopping) : "";
        String name = c.customerFirstName;
        String store = c.storeName;
        int variant = Math.floorMod((int) (c.seed + stage.ordinal() * 7L + variantOffset), VARIANT_COUNT);

        String body;
        switch (stage) {
            case GREETING:
                body = composeGreeting(c, tone, part, emojiOn, foodEmoji, name, store, variant);
                break;
            case WAITING_UPDATE:
                body = composeWaitUpdate(c, tone, emojiOn, foodEmoji, name, store, variant);
                break;
            case ON_THE_WAY:
                body = composeOnTheWay(c, tone, emojiOn, foodEmoji, name, store, variant);
                break;
            case DROP_OFF:
            default:
                body = composeDropOff(c, tone, part, emojiOn, foodEmoji, name, store, variant);
                break;
        }

        if (!dasherName.isEmpty()) {
            body = body + " – " + dasherName;
        }
        return body;
    }

    private static String composeGreeting(DeliveryContext c, CustomerMessageStore.Tone tone, DayPart part,
                                          boolean emojiOn, String foodEmoji, String name, String store, int variant) {
        String salutation = greetingOpener(tone, part, emojiOn, name, variant);
        String orderPhrase = store.isEmpty() ? "your order" : "your " + store + " order";
        String emojiTail = foodEmoji.isEmpty() ? "" : " " + foodEmoji;

        String action;
        if (c.shopping) {
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                action = store.isEmpty()
                        ? "I have started shopping for your order" + emojiTail + " and will let you know if anything needs a substitution."
                        : "I have started shopping for your order at " + store + emojiTail + " and will let you know if anything needs a substitution.";
            } else if (variant == 1) {
                action = store.isEmpty()
                        ? "Just starting to shop your order now" + emojiTail + " — I'll message you if anything is out of stock!"
                        : "Just starting to shop your order at " + store + emojiTail + " — I'll message you if anything is out of stock!";
            } else {
                action = store.isEmpty()
                        ? "I'm shopping for your order now" + emojiTail + " and will keep you posted if anything needs a swap!"
                        : "I'm at " + store + " shopping for your order now" + emojiTail + " and will keep you posted if anything needs a swap!";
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
                    : "Just got " + orderPhrase + " and I'm heading to pick it up now" + emojiTail + "!";
        } else {
            action = variant == 0
                    ? "I'm heading to pick up " + orderPhrase + " now" + emojiTail + " and will keep you posted!"
                    : variant == 1
                    ? "I'm on my way to grab " + orderPhrase + emojiTail + "! I'll let you know as soon as I'm headed your way."
                    : "Just got " + orderPhrase + emojiTail + " — heading over to pick it up now!";
        }

        if (c.stacked) {
            action = action + (tone == CustomerMessageStore.Tone.PROFESSIONAL
                    ? " DoorDash paired another nearby stop on this route, so I will keep you updated."
                    : " DoorDash paired another quick stop on my route, so I'll keep you updated along the way!");
        }
        return salutation + " " + action;
    }

    private static String composeWaitUpdate(DeliveryContext c, CustomerMessageStore.Tone tone,
                                            boolean emojiOn, String foodEmoji, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String place = store.isEmpty() ? "the store" : store;
        String emojiTail = foodEmoji.isEmpty() ? "" : " " + foodEmoji;
        String clock = emojiOn ? " ⏳" : "";
        String waited = c.waitMinutes >= 6 ? " (about " + c.waitMinutes + " min so far)" : "";

        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (c.storeBusy) {
                return "Quick update" + addr + ": " + place + " is currently busy and still preparing your order"
                        + waited + emojiTail + ". I am waiting here and will head directly to you as soon as it is ready.";
            }
            return "Quick update" + addr + ": " + place + " is still preparing your order" + waited + emojiTail
                    + ". I will let you know as soon as I am on my way.";
        }
        if (c.storeBusy) {
            if (variant == 1) {
                return "Quick heads-up" + addr + " — the line at " + place + " is moving a bit slow" + waited + clock
                        + " Hanging tight for your order" + emojiTail + " and I'll head straight over once it's ready!";
            }
            return "Quick update" + addr + " — " + place + " is pretty busy right now and still working on your order"
                    + waited + emojiTail + clock + " Thanks for your patience, I'll head right over as soon as it's up!";
        }
        if (variant == 0) {
            return "Quick update" + addr + " — " + place + " is still finishing up your order" + waited + emojiTail
                    + clock + " I'm right here waiting and will head straight to you as soon as it's ready!";
        }
        if (variant == 1) {
            return "Just keeping you in the loop" + addr + "! " + place + " is still working on your order" + waited
                    + emojiTail + clock + " I'll be on the road to you the moment they hand it over.";
        }
        return "Still hanging tight at " + place + " for your order" + addr + waited + emojiTail + clock
                + " Thanks for bearing with the wait — heading your way as soon as it's ready!";
    }

    private static String composeOnTheWay(DeliveryContext c, CustomerMessageStore.Tone tone,
                                          boolean emojiOn, String foodEmoji, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String orderPhrase = store.isEmpty() ? "your order" : "your " + store + " order";
        String emojiPair = emojiOn ? (foodEmoji.isEmpty() ? "🚗" : foodEmoji + "🚗") : "";
        String emojiTail = emojiPair.isEmpty() ? "" : " " + emojiPair;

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
                    : " I have one quick drop-off ahead of yours, then I'm headed straight to you!";
        } else if (c.hasDrinks) {
            extra = tone == CustomerMessageStore.Tone.PROFESSIONAL
                    ? " I double-checked that your drinks are included."
                    : " Made sure I grabbed your drinks too!";
        }

        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            String base = variant == 0
                    ? "I have picked up " + orderPhrase + " and am on my way to you" + addr + emojiTail + "."
                    : "Just left " + (store.isEmpty() ? "pickup" : store) + " with your order" + addr + emojiTail + ".";
            return base + etaClause + extra;
        }
        if (tone == CustomerMessageStore.Tone.CASUAL) {
            String base = variant == 0
                    ? "Got " + orderPhrase + " and I'm on my way" + addr + "!" + emojiTail
                    : variant == 1
                    ? "Picked up " + orderPhrase + addr + " — heading over now!" + emojiTail
                    : "On the road with " + orderPhrase + addr + "!" + emojiTail;
            return base + etaClause + extra;
        }
        String base = variant == 0
                ? "On my way with " + orderPhrase + addr + "!" + emojiTail
                : variant == 1
                ? "Just picked up " + orderPhrase + addr + " and I'm heading your way now!" + emojiTail
                : "Got " + orderPhrase + " safely packed up and I'm headed over" + addr + "!" + emojiTail;
        return base + etaClause + extra;
    }

    private static String composeDropOff(DeliveryContext c, CustomerMessageStore.Tone tone, DayPart part,
                                         boolean emojiOn, String foodEmoji, String name, String store, int variant) {
        String addr = name.isEmpty() ? "" : ", " + name;
        String orderPhrase = store.isEmpty() ? "Your order" : "Your " + store + " order";
        String emojiTail = foodEmoji.isEmpty() ? "" : " " + foodEmoji;
        String farewell = farewellPhrase(tone, part, emojiOn, variant);

        if (c.dropoffStyle == DropoffStyle.LEAVE_AT_DOOR) {
            String quiet = part == DayPart.LATE_NIGHT
                    ? (tone == CustomerMessageStore.Tone.PROFESSIONAL
                            ? " I did not knock or ring to keep things quiet."
                            : " Kept it quiet for the night!")
                    : "";
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                return orderPhrase + " has been left at your door" + addr + emojiTail + "." + quiet + " " + farewell;
            }
            String lead = variant == 0
                    ? orderPhrase + " is right at your door" + addr + "!" + emojiTail
                    : variant == 1
                    ? "Just dropped off " + (store.isEmpty() ? "your order" : "your " + store + " order")
                            + " at your door" + addr + "!" + emojiTail
                    : "All set" + addr + " — " + (store.isEmpty() ? "your order" : "your " + store + " order")
                            + " is waiting at your door!" + emojiTail;
            return lead + quiet + " " + farewell;
        }
        if (c.dropoffStyle == DropoffStyle.HAND_TO_ME) {
            if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
                return "Thank you for ordering" + addr + " — it was a pleasure delivering "
                        + (store.isEmpty() ? "your order" : "your " + store + " order") + emojiTail + ". " + farewell;
            }
            String lead = variant == 0
                    ? "Great delivering " + (store.isEmpty() ? "your order" : "your " + store + " order")
                            + addr + "!" + emojiTail
                    : "Thanks so much" + addr + " — enjoy "
                            + (store.isEmpty() ? "your order" : "your " + store + " order") + "!" + emojiTail;
            return lead + " " + farewell;
        }
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            return orderPhrase + " has been delivered" + addr + emojiTail + ". " + farewell;
        }
        String lead = variant == 0
                ? orderPhrase + " has arrived" + addr + "!" + emojiTail
                : "Just dropped off " + (store.isEmpty() ? "your order" : "your " + store + " order")
                        + addr + "!" + emojiTail;
        return lead + " " + farewell;
    }

    private static String greetingOpener(CustomerMessageStore.Tone tone, DayPart part, boolean emojiOn,
                                         String name, int variant) {
        String who = name.isEmpty() ? (tone == CustomerMessageStore.Tone.PROFESSIONAL ? "" : " there") : " " + name;
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (part == DayPart.MORNING) return "Good morning" + who + ".";
            if (part == DayPart.AFTERNOON) return "Good afternoon" + who + ".";
            return "Hello" + who + ".";
        }
        String wave = emojiOn ? (part == DayPart.MORNING ? " ☀️" : part == DayPart.LATE_NIGHT ? " 🌙" : " 👋") : "";
        if (part == DayPart.MORNING && variant != 2) return "Good morning" + who + "!" + wave;
        if (tone == CustomerMessageStore.Tone.CASUAL) {
            return (variant == 1 ? "Hey" : "Hi") + who + "!" + wave;
        }
        return (variant == 0 ? "Hi" : variant == 1 ? "Hello" : "Hey") + who + "!" + wave;
    }

    private static String farewellPhrase(CustomerMessageStore.Tone tone, DayPart part, boolean emojiOn, int variant) {
        String nightEmoji = emojiOn ? " 🌙" : "";
        String sunEmoji = emojiOn ? " ☀️" : "";
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) {
            if (part == DayPart.MORNING) return "Enjoy, and have a great morning.";
            if (part == DayPart.AFTERNOON) return "Enjoy, and have a great afternoon.";
            if (part == DayPart.EVENING) return "Enjoy, and have a pleasant evening.";
            return "Enjoy, and have a restful night.";
        }
        if (part == DayPart.MORNING) return "Enjoy, and have a great morning!" + sunEmoji;
        if (part == DayPart.AFTERNOON) {
            return variant == 1 ? "Enjoy, and have an awesome afternoon!" : "Enjoy your meal and have a great day!";
        }
        if (part == DayPart.EVENING) {
            return variant == 1 ? "Enjoy, and have a relaxing evening!" : "Enjoy your evening!";
        }
        return "Enjoy, and have a great night!" + nightEmoji;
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
     * Tracks one active delivery's messaging state strictly in memory. Never persists customer names, food items, or
     * messages. Cleared whenever Dasher returns to waiting, a dash ends, the feature is turned off, or history clears.
     */
    static final class Tracker {
        private boolean active;
        private long seed;
        private long pickupSeenAt = -1;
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
        private final EnumSet<Stage> sent = EnumSet.noneOf(Stage.class);
        private final EnumSet<Stage> dismissed = EnumSet.noneOf(Stage.class);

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
                // New customer name on a stacked drop-off resets drop-off/en-route prompts for the next customer.
                if (!customerFirstName.isEmpty() && !customerFirstName.equalsIgnoreCase(readCustomer) && stacked) {
                    sent.remove(Stage.ON_THE_WAY);
                    sent.remove(Stage.DROP_OFF);
                    dismissed.remove(Stage.ON_THE_WAY);
                    dismissed.remove(Stage.DROP_OFF);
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
            String readEta = extractEta(labels);
            if (!readEta.isEmpty()) etaText = readEta;
            if (showsAny(labels, STACKED_MARKERS, null)) stacked = true;
            if (showsAny(labels, SHOPPING_MARKERS, null)) shopping = true;
            if (showsAny(labels, BUSY_MARKERS, null)) storeBusy = true;
            if (showsAny(labels, Collections.singletonList("remember to grab the drinks"), null)
                    || FoodEmoji.hasDrink(foodItems, storeName)) {
                hasDrinks = true;
            }

            boolean pickup = showsAny(labels, PICKUP_LABELS, PICKUP_PREFIXES);
            if (pickup && pickupSeenAt < 0) pickupSeenAt = uptimeMs;
            long waitMs = pickupSeenAt >= 0 && uptimeMs >= pickupSeenAt ? uptimeMs - pickupSeenAt : 0;

            Stage stage = detectStage(labels, pickupSeenAt >= 0, waitMs, storeBusy);
            if (stage != null) detectedStage = stage;
            return currentPrompt(uptimeMs, hourOfDay, config);
        }

        Prompt currentPrompt(long uptimeMs, int hourOfDay, CustomerMessageStore.Config config) {
            if (!active || config == null || !config.enabled) return null;
            Stage target = manualStage != null ? manualStage : detectedStage;
            if (target == null) return null;
            if (manualStage == null) {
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

        void markSent(Stage stage) {
            if (stage != null) {
                sent.add(stage);
                dismissed.remove(stage);
            }
            manualStage = null;
            variantOffset = 0;
        }

        boolean isActive() {
            return active;
        }

        void clear() {
            active = false;
            seed = 0;
            pickupSeenAt = -1;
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
            sent.clear();
            dismissed.clear();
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
                    stacked, shopping, hasDrinks, storeBusy, waitMins, seed);
        }
    }
}

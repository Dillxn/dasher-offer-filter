package com.local.dasherfilter;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Bounded, single-approval accessibility helper for sending one user-approved customer delivery message directly
 * inside Dasher (locate customer chat across visible, collapsed/scrolled, or multi-screen delivery UI -> enter exact
 * approved text -> tap Dasher's Send control -> un-navigate back to the delivery screen). Never starts without an
 * explicit tap on {@link MessagePromptCard}'s Send button, never copies to clipboard as a fallback on send failure,
 * never inspects password or input-type metadata, and stops immediately on any user touch, offer, account screen, or
 * deadline.
 */
final class CustomerMessageSender {
    /** Total wall-time budget for locating chat, entering text, and tapping Send. */
    static final long DEADLINE_MS = 18_000L;
    /** Poll interval while waiting for Dasher's chat screen, text box, Send button, or return transition. */
    static final long RECHECK_MS = 220L;
    /**
     * A chat's title must read as the recipient's on two reads this far apart before anything is pasted (0.6.85), so a
     * chat still loading, which may show the last chat's name for a moment, is never taken for the recipient's.
     */
    static final long TITLE_SETTLE_MS = 600L;
    /** A chat's title read sooner than this after the last tap (the one that opened it) does not count. */
    static final long CHAT_OPEN_SETTLE_MS = 800L;
    /**
     * The same two waits where the title must show the customer's own name (0.7.35): a chat still
     * loading then shows another name, which never passes, so two agreeing reads need less time apart.
     */
    static final long NAMED_TITLE_SETTLE_MS = 200L;
    static final long NAMED_CHAT_OPEN_SETTLE_MS = 300L;
    /** How often a step waiting for the screen to show it worked looks again; its old fixed wait stays the longest. */
    static final long SIGNAL_MS = 100L;
    static final long FOCUS_WAIT_MS = 320L;
    static final long PASTE_WAIT_MS = 400L;
    /** After Send, with Dasher's message box empty again: it took the message. */
    static final long SENT_SHOWN_MS = 250L;
    /** Names a chat's part of the screen may show; one with more is never taken for the recipient's. */
    static final int MAX_CHAT_NAMES = 64;
    /** How long a name missing from the chat's title right before Send may take to come back (0.7.61). */
    static final long NAME_BACK_MS = 2_500L;
    /** Wait time with zero navigation or scroll progress before stopping cleanly. */
    static final long NO_CHAT_TIMEOUT_MS = 6_000L;
    /** Brief touch grace after tapping Send on our own overlay card so slow finger-up cannot self-cancel. */
    static final long TOUCH_GRACE_MS = 450L;
    /** Settle delay after a navigation tap before allowing the next navigation tap. */
    static final long NAV_SETTLE_MS = 650L;
    /** Settle delay after expanding or scrolling a delivery sheet before scanning or scrolling again. */
    static final long SCROLL_SETTLE_MS = 420L;
    /** Brief settle delay after tapping Send in Dasher chat so the message dispatches before un-navigating. */
    static final long POST_SEND_SETTLE_MS = 650L;
    /** Settle delay between back steps while un-navigating out of chat back to the delivery screen. */
    static final long BACK_SETTLE_MS = 550L;
    /** Maximum wall-time budget for post-send un-navigation (and optional in-app nav resume). */
    static final long RETURN_DEADLINE_MS = 7_000L;
    /** Grace before stopping on transient null Dasher bounds during Delivery -> Chat or IME window transitions. */
    static final long LEFT_DASHER_GRACE_MS = 1_800L;
    /** Maximum distinct forward navigation taps allowed to reach chat (e.g. Exit nav -> Details -> Contact -> Message). */
    static final int MAX_NAV_TAPS = 6;
    /** Maximum scroll attempts per direction on a single screen (downward, then upward). */
    static final int MAX_SCROLLS_PER_DIR = 3;
    /** Maximum total expand/scroll attempts across the entire send session. */
    static final int MAX_TOTAL_SCROLLS = 8;
    /** Maximum attempts to populate the chat input via ACTION_PASTE. */
    static final int MAX_FILL_RETRIES = 4;
    /** Maximum dead-end bridge backtracks allowed while searching for chat. */
    static final int MAX_BACKTRACKS = 2;
    /** Times a chat whose partner is someone else, or cannot be told, is backed out of before the send gives up. */
    static final int MAX_VERIFY_BACKOUTS = 2;
    /** Dash flow automation: how often Dasher is looked at while GPS directions open (one read a second). */
    static final long NAV_RECHECK_MS = 1_000L;
    /**
     * Dash flow automation: the whole time given to opening GPS directions and keeping them open. Dasher has dropped
     * back from its directions about 13 s after a Directions tap (DirectionsWatch, 0.6.70 reports), so the watch
     * outlasts that.
     */
    static final long NAV_PHASE_MS = 45_000L;
    /** Dash flow automation: directions must stay up this long before the step counts as done (past that drop). */
    static final long NAV_HOLD_MS = 20_000L;
    /** Dash flow automation: after a tap on Directions, how long Dasher is given to open them before another. */
    static final long DIRECTIONS_SETTLE_MS = 2_500L;
    /** Dash flow automation: taps on Directions at most, the first included (Dasher dropping back gets two more). */
    static final int MAX_DIRECTIONS_TAPS = 3;
    /** Dash flow automation: a delivery screen showing no Directions this long, directions never up, ends the step. */
    static final long NAV_NO_DIRECTIONS_MS = 8_000L;
    /**
     * Automate dash steps' arrival (0.6.87; the owner: "when i arrive at the restaurant it should automatically exit
     * the gps and proceed through the 'arrived at restaurant' button"): the whole time given to leaving directions and
     * tapping Dasher's Arrived at store.
     */
    static final long ARRIVE_PHASE_MS = 40_000L;
    /** Taps on Arrived at store at most, and how long Dasher is given to show you at the store after one. */
    static final int MAX_ARRIVED_TAPS = 2;
    static final long ARRIVED_TAP_SETTLE_MS = 2_500L;
    /** Ways out of Dasher's own directions tried at most (its exit control, else Back). */
    static final int MAX_ARRIVE_EXITS = 2;
    /**
     * Dasher's pickup screen showing this long with no Arrived at store to tap (0.6.88): Dasher does not place you at
     * the store yet, so the arrival step ends and the directions it left come back.
     */
    static final long ARRIVED_LOOK_MS = 3_000L;
    /** Dasher's own words on the button you tap once at the store (reports since 0.6.73), exact. */
    private static final Set<String> ARRIVED_AT_STORE_EXACT = new HashSet<>(Arrays.asList(
            "arrived at store", "arrived at pickup"));

    /** Direct chat-opening button or collapsed composer trigger labels (rank 3 — highest priority). */
    private static final Set<String> CHAT_OPEN_DIRECT_EXACT = new HashSet<>(Arrays.asList(
            "message", "message customer", "chat", "chat with customer", "customer chat",
            "in app chat", "in-app chat", "in app messaging", "in-app messaging",
            "in app message", "in-app message", "chat message", "text message",
            "text", "text customer", "send message", "send a message", "send chat",
            "open chat", "open customer chat", "chat now", "message or chat",
            "chat icon", "message icon", "chat button", "message button",
            "chat bubble", "message bubble", "speech bubble", "new message",
            "messaging", "customer messaging", "start chat", "open conversation",
            "start conversation", "conversation", "conversations",
            "type a message", "write a message", "message here", "reply", "reply to customer"));

    /** Contact sheet / Messages inbox labels (rank 2). */
    private static final Set<String> CHAT_OPEN_INDIRECT_EXACT = new HashSet<>(Arrays.asList(
            "messages", "customer messages", "open messages", "view messages", "all messages",
            "chats", "customer chats", "inbox", "open inbox", "view inbox", "message center",
            "contact", "contact customer", "contact options", "customer contact", "message options",
            "unread message", "unread messages",
            "call or message", "call or text", "call/message", "call/text",
            "message or call", "text or call", "message/call", "text/call",
            "call & message", "message & call", "call & chat", "chat & call",
            "communicate", "reach customer"));

    /** High-priority delivery/order/task bridges (sub-priority 4) — always preferred over generic menus. */
    private static final Set<String> CHAT_BRIDGE_HIGH_EXACT = new HashSet<>(Arrays.asList(
            "customer details", "view customer details", "customer info", "view customer info", "customer",
            "order details", "view order", "view order details", "open order details", "see order details",
            "order summary", "order info",
            "delivery details", "view delivery details", "see delivery details", "delivery info", "delivery summary",
            "pickup details", "pick-up details", "stop details", "drop-off details", "dropoff details",
            "task details", "jump to this task", "jump to task", "go to this task", "go to task",
            "view task", "view tasks", "delivery tasks", "current tasks", "task list", "tasks",
            "current order", "active order", "current delivery", "active delivery", "itinerary",
            "see details", "view details", "more details", "open details", "show details", "details"));

    /** Mid-priority sheet expanders & dash-task bridges (sub-priority 3). */
    private static final Set<String> CHAT_BRIDGE_MID_EXACT = new HashSet<>(Arrays.asList(
            "expand", "expand sheet", "expand bottom sheet", "expand details", "show more",
            "drag handle", "sheet handle", "current dash", "dash tasks", "trip details",
            "delivery instructions", "drop-off instructions", "dropoff instructions"));

    /** Overflow / task menu controls (sub-priority 2). */
    private static final Set<String> CHAT_BRIDGE_LOW_EXACT = new HashSet<>(Arrays.asList(
            "task menu", "dash menu", "more options", "more", "options"));

    /** Generic top-bar hamburger menu controls (sub-priority 1 — absolute last resort). */
    private static final Set<String> CHAT_BRIDGE_MENU_EXACT = new HashSet<>(Arrays.asList(
            "menu", "open menu", "navigation menu", "open navigation drawer", "navigation drawer"));

    /** Navigation-exit controls used strictly while Dasher is showing in-app turn-by-turn navigation. */
    private static final Set<String> NAV_EXIT_EXACT = new HashSet<>(Arrays.asList(
            "exit", "exit navigation", "exit nav", "end navigation", "stop navigation",
            "close navigation", "leave navigation", "back to delivery", "back to order", "back to dash",
            "close", "navigate up", "back", "go back"));

    /** Exact labels for resuming in-app navigation after sending a message from a navigation screen. */
    private static final Set<String> DIRECTIONS_EXACT = new HashSet<>(Arrays.asList(
            "directions", "navigate", "resume navigation", "resume", "start navigation"));

    private static final Set<String> CHAT_SEND_EXACT = new HashSet<>(Arrays.asList(
            "send", "send message", "send text", "send chat", "send button",
            "send icon", "send reply", "post"));

    private static final Set<String> CHAT_BACK_EXACT = new HashSet<>(Arrays.asList(
            "back", "back button", "navigate up", "navigate back", "go back",
            "close", "close chat", "exit chat", "dismiss"));

    private static final String[] FORBIDDEN_CONTROL_WORDS = {
            "decline", "accept", "call", "dial", "unassign", "end dash", "end_dash",
            "cancel", "help", "support", "delete", "remove", "report", "safety",
            "directions", "navigate", "agent", "pause", "settings", "account", "earnings"
    };

    private static final String[] NON_CUSTOMER_CONTACT_WORDS = {
            "support", "help", "store", "merchant", "restaurant", "agent", "dasher", "safety", "doordash"
    };

    private static final String[] NON_SEND_ICON_WORDS = {
            "camera", "photo", "picture", "gallery", "attach", "attachment", "clip",
            "mic", "microphone", "voice", "audio", "record", "emoji", "sticker", "gif",
            "more", "menu", "back", "close", "clear", "dismiss", "add", "plus",
            "location", "map"
    };

    private static final String[] NON_CHAT_OPEN_ID_WORDS = {
            "camera", "photo", "picture", "gallery", "attach", "attachment", "clip",
            "mic", "microphone", "voice", "audio", "record", "emoji", "sticker", "gif",
            "back", "close", "clear", "dismiss", "plus", "location", "map"
    };

    private static final String[] NON_CHAT_ADJACENT_WORDS = {
            "directions", "navigate", "arrived", "complete", "confirm", "pickup", "pick up",
            "deliver", "delivery", "steps", "details", "instructions", "settings", "dash"
    };

    private static final String[] NON_BRIDGE_CONTEXT_WORDS = {
            "support", "help", "safety", "store", "merchant", "restaurant", "pay",
            "earnings", "dasher", "account", "settings", "arrived", "confirm", "complete",
            "verify", "take photo", "checkout", "shopping", "receipt", "decline", "accept",
            "unassign", "end dash", "cancel"
    };

    private static final String[] NON_CHAT_INPUT_HINTS = {
            "search", "find", "filter", "address", "promo", "coupon", "tip", "amount", "subtotal",
            "price", "quantity", "code", "zip", "unit", "apt", "gate", "instructions", "barcode",
            "weight", "reason"
    };

    private static final String[] CHAT_COMPOSER_HINTS = {
            "message", "chat", "reply", "composer", "type a", "write a", "send a", "text"
    };

    /** Pure content/structural resource ID tokens that are never standalone chat-open buttons. */
    private static final String[] NON_BUTTON_CONTENT_ID_TOKENS = {
            "list", "recycler", "root", "title", "subtitle", "preview", "body", "timestamp",
            "banner", "snackbar", "toast", "input", "edit", "composer", "status", "error",
            "divider", "spacer", "scroll", "textview", "label"
    };

    /** Positive button/action ID tokens that override generic container wrappers like chat_button_container. */
    private static final String[] BUTTON_ID_TOKENS = {
            "btn", "button", "icon", "ic", "iv", "action", "menu", "tab", "fab", "cta", "badge", "bubble"
    };

    private static final String[] NON_CUSTOMER_THREAD_WORDS = {
            "doordash", "dasher", "merchant", "store", "restaurant", "automated",
            "system", "messages", "inbox", "no messages", "chats",
            "arrived", "confirm", "complete", "verify", "pickup", "pick up",
            "take photo", "start shopping", "proceed", "checkout"
    };

    private static final String[] DELIVERY_ACTION_LABELS = {
            "arrived at store", "arrived at pickup", "confirm pickup", "confirm pick up",
            "complete pickup steps", "complete delivery steps", "proceed to drop-off",
            "proceed to dropoff", "take photo of drop-off location", "leave it at the door",
            "hand it to me", "directions", "start shopping", "confirm to complete delivery"
    };

    private static final Set<String> CHAT_OVERLAY_EXACT = new HashSet<>(Arrays.asList(
            "messages", "customer messages", "all messages", "no messages", "unread messages",
            "chats", "customer chats", "conversations", "message center",
            "contact customer", "contact options", "call or message", "call or text",
            "message or call", "text or call"));

    private static final Set<String> NOT_CALL_NAME_WORDS = new HashSet<>(Arrays.asList(
            "support", "store", "merchant", "restaurant", "help", "dasher", "safety",
            "doordash", "message", "text", "chat", "back", "now", "again", "us", "agent"));

    private CustomerMessageSender() {}

    /** One in-flight, explicitly user-approved send attempt (scanner thread only). */
    static final class Session {
        final CustomerMessages.Stage stage;
        /** Your touch stopped this message with its words in the box (0.8.2): only those very words are sent, none entered. */
        boolean inBox;
        /** What is entered: {@link #written}, or for an automatic hello the same with the checked chat's name (0.7.26). */
        String text;
        /** Whose chat this is, for the holiday wish said once in it (0.7.55): lower case, "" while no name is known. */
        String wishKey = "";
        final String written;
        /**
         * A hello whose customer Dasher's delivery screen hides (0.7.27): the name its Current dash screen gave, "" for
         * none; when that screen was asked for and left (-1: not); and whether that is over.
         */
        String dashName = "";
        long dashLookAt = -1;
        long dashBackAt = -1;
        boolean dashLookOver;
        /**
         * Dasher's pickup screen offered no way into the customer's chat, since when (-1: not seen so), and whether the
         * chat is reached by Current dash instead (0.7.28); whether a list row naming the recipient, the only one, was
         * tapped there, and whether what its chat button opened was noted.
         */
        long noWaySince = -1;
        /** What the delivery screen last offered this send as a way into the chat (0.8.12; fixed words); "" before any. */
        String waySeen = "";
        boolean wayGoneNoted;
        /** When Current dash was read, and when the send was back from it (0.7.29), or -1. */
        long dashReadAt = -1;
        long dashDoneAt = -1;
        boolean viaDash;
        boolean threadNamed;
        /** The chat was opened by the screen's one chat control, no name known (0.7.30): it must say "Your Customer". */
        boolean loneTap;
        boolean dashListNoted;
        /**
         * The customer the message was written for, as Dasher wrote the first name; "" when Dasher showed none. The
         * message goes only into this customer's chat (0.6.84). In memory only.
         */
        String recipient;
        /** The Dasher's own sign-off first name, lower case ("" if not set): never a chat partner or a customer. */
        final String self;
        /** When a read right before Send first showed no name, or -1 (0.7.61). */
        long nameGoneAt = -1;
        /** The delivery's and the dash's other customers (0.7.60), lower case: a chat naming one is not this one's. */
        java.util.Set<String> others = Collections.emptySet();
        final long beganAt;
        long deadlineAt;
        /**
         * The recipient's last initial as the delivery screen showed it ("p" for "Sam P."), lower case, else "": a chat
         * titled with the same first name and another initial is someone else's (0.6.85). In memory only.
         */
        String recipientInitial = "";
        /**
         * The hello before the store, where Dasher shows "Delivery for Customer" in place of the name (0.6.88; the
         * owner: "it skipped acknowledge message and went straight to gps"): no name to check the chat against. Its chat
         * is opened only by a chat control in that "Customer" row of the delivery screen, never an inbox row, a thread
         * or another screen, and its own title must be Dasher's word "Customer", or one person, none of the customers
         * named earlier in the dash ({@link #earlier}). In memory only.
         */
        boolean nameless;
        /**
         * A stacked delivery's hello (0.6.95; the owner: "it did not send the acknowledgement message before gps nav
         * after accept", on a 3-stop stacked offer): which of the delivery screen's "Customer" rows this send opens
         * the chat from, and how many there are. The same nameless hello goes to each, one after another; directions
         * open after the last.
         */
        int helloRow;
        /**
         * An add-on's pickup greeting, sent from an at-store screen naming several customers (0.6.96): a chat control
         * naming no one may be tried; the chat's own title must still name this customer.
         */
        boolean addOn;
        /**
         * The acknowledgement of an order accepted during this delivery, to its newly named customer (0.6.98): its
         * Send marks nothing of the customer followed, and a stop leaves no card.
         */
        boolean newOrder;
        int helloRows = 1;
        /** The people the round's earlier chats named (lower case, memory only): never greeted twice. */
        java.util.Set<String> greeted = new java.util.HashSet<>();
        /**
         * The one person this nameless hello's checked chat names (lower case, memory only), "" for none. They join
         * {@link #greeted} once the hello is sent, never before (0.7.14): added at the check, the next read took this
         * hello's own customer for one it already went to, and a chat titled with a name never got it.
         */
        String chatPerson = "";
        /** First names of this dash's earlier customers, lower case (a nameless chat naming one is theirs). */
        java.util.Set<String> earlier = java.util.Collections.emptySet();
        /** The hello with no name logged what the delivery screen offered it, once a send. */
        boolean namelessNoted;
        /** When this chat's title first read as the recipient's (-1: not on the last read). */
        long titleOkSince = -1;
        /** When this chat's title first read as naming someone else (-1: not on the last read). */
        long titleBadSince = -1;
        /**
         * Whether this chat's title read as the recipient's on two reads {@link #TITLE_SETTLE_MS} apart, the first at
         * least {@link #CHAT_OPEN_SETTLE_MS} after the last tap (0.6.85): only then is anything pasted, and Send is
         * tapped only while it still reads so.
         */
        boolean titleVerified;
        /** When the app's last tap in this send ended, and when the box was focused and pasted into (0.7.35). */
        long tapEndedAt = -1;
        long focusedAt = -1;
        long pastedAt = -1;

        /**
         * Whether only this customer's own name lets a chat through: a named customer, alone on the delivery. Hidden
         * names, stacked orders (two may share a first name) and chats reached by Current dash keep the longer check.
         */
        boolean nameDecides() {
            return !nameless && !stacked && !viaDash && !newOrder && !addOn && !recipient.isEmpty();
        }
        long titleVerifiedAt = -1;
        /** The window the checked chat's message box was in: a box in another window is another chat. */
        int titleWindowId = -1;
        /** Whether "waiting for the chat's title" was logged for this chat, and why it waits (fixed words, counts). */
        boolean titleWaitLogged;
        String titleWaitWhy = "";
        /** What the checked chat showed at the last look before Send (0.7.68), in fixed words, for the report. */
        String beforeSend = "";
        /** Chats backed out of because their title named someone else. */
        int verifyBackouts;

        /**
         * Whether a chat was in front with its title read (0.7.10): before that, a touch of yours was on Dasher's
         * delivery screen or its directions, not in a chat.
         */
        boolean chatReached() {
            return titleVerified || titleOkSince >= 0 || titleBadSince >= 0 || titleWaitLogged || titleWindowId >= 0;
        }
        /** Whether the delivery was stacked when the send began (several customers possible). */
        boolean stacked;
        /**
         * Automate dash steps (0.6.87): sent without a tap of yours. A stop before Send leaves its card to send by hand;
         * your touch stops it as it stops one you approved.
         */
        boolean automatic;
        /**
         * Automate dash steps' arrival: no message, but leaving directions (Dasher's own: its exit control or Back;
         * a navigation app in front: Dasher's launcher, once) and tapping Arrived at store, until Dasher shows you at
         * the store. The arrived message then goes as a send of its own.
         */
        boolean arriving;
        long arriveDeadlineAt = -1;
        int arrivedTaps;
        long arrivedTappedAt = -1;
        int arriveExits;
        long arriveExitAt = -1;
        boolean dasherOpened;
        /** Since when Dasher's pickup screen has shown with no Arrived at store to tap (-1: not on the last read). */
        long arrivePickupSince = -1;
        /** The arrival step brought Dasher's Arrived at store into view once, when it was below the fold (0.6.88). */
        boolean arriveRevealTried;
        /** Dash flow automation: after this message (the picked-up one), open GPS directions. */
        boolean wantsDirections;
        /** Dash flow automation: opening GPS directions (after the send's return, or a skipped message). */
        boolean navigating;
        long navStartedAt = -1;
        long navDeadlineAt = -1;
        int directionsTaps;
        long directionsTappedAt = -1;
        /** When directions were first seen up in this phase, and since when they have stayed up (-1: not up now). */
        long navFirstSeenAt = -1;
        long navUpSince = -1;
        /** Times Dasher dropped back from directions to the delivery screen in this phase, and when it last did. */
        int navDropBacks;
        long navLostAt = -1;
        /** Screen-scoped nav keys ("<screenSig>|<navKey>") so same-label controls on a new screen are never skipped. */
        final Set<String> tappedScreenNavKeys = new HashSet<>();
        int navTaps;
        /** Taps on a chat control Dasher refused in this send while nothing was entered (0.7.79). */
        int refusedLooks;
        int navDepth;
        boolean openedChatNav;
        /** The app's last tap on Dasher's chat control: the screen it was on, its key and shape, and taps made again. */
        String chatTapScreen = "";
        String chatTapKey = "";
        String chatTapControl = "";
        int chatRetaps;
        boolean chatNotReadyNoted;
        String chatTapMap = "";
        /** Nothing on the delivery screen opened the chat: Current dash is the way, whatever that screen seemed to offer. */
        boolean dashForced;
        /** An order of several stores, no customer named (0.7.43): by this pickup's own chat button or Current dash. */
        boolean legChat;
        /** The reply to a customer's thank-you (0.7.45): no step of the delivery, so nothing of it is marked. */
        boolean thanks;
        /** The message after a finished drop-off (0.7.63): to a customer the delivery is already past, so it marks nothing. */
        boolean delivered;
        /** "I'm at the store" from Dasher's list of orders to pick up there: true for these, or for all it is for. */
        java.util.Set<String> hereFor = java.util.Collections.emptySet();
        boolean hereForAll;
        /** A round to each customer Current dash lists, and how many its last read listed. */
        boolean dashRound;
        int dashListed = -1;
        /** Whom that read listed, each with the last initial it showed (0.8.10; memory only, never logged). */
        java.util.Map<String, String> dashNames = new java.util.LinkedHashMap<>();
        /**
         * A finished customer whose message is due and whom Current dash, read in this send, does not list among those
         * still to come (lower case, "" for none): their row may be opened from the list of chats at once (0.8.10).
         */
        String dashFinished = "";
        /** How this send left its screens (0.8.10): by Dasher's own back control, or by the Back key. */
        int arrowBacks;
        int keyBacks;
        /** Its Current dash control was tapped a second time, the page not having come (0.8.9). */
        boolean dashTapAgain;
        /** Delivered (0.8.9): Current dash, as last read in this send, lists other customers by name and not this one. */
        boolean dashOthersOnly;
        /** What a hello to one customer was written from, should Current dash list several (0.8.9). */
        CustomerMessages.Prompt soloPrompt;
        /** Since when the delivery screen is clear of directions, for that. */
        long dashClearSince = -1;
        /** One store's order for several customers, none named: its lone chat button may open the hello's chat. */
        boolean oneStore;
        /** The customer tapped in the pop-up Dasher's chat button opened, lower case (0.7.39). */
        boolean chooserTapped;
        CustomerMessages.Prompt storePrompt;
        String chooserPerson = "";
        /** The arrival step's notes, each once (0.7.37). */
        boolean arriveElsewhere;
        long arriveBlankSince = -1;
        boolean arriveBlankNoted;
        boolean arriveAwayNoted;
        boolean lastNavWasBridge;
        boolean exitedNavigation;
        int navExitAttempts;
        /** Whether Send was tapped on Dasher's delivery screen itself (an inline message box), not in a chat. */
        boolean sentOnDeliveryScreen;
        String lastTapScreenKey = "";
        boolean lastTapIncrementedDepth;
        int backtracks;
        long lastNavTapAt = -1;
        /** When Current dash's customer was read, by the clock at that read's end (0.7.85): a read can take seconds. */
        long dashNamedAt = -1;
        boolean expandedOnScreen;
        boolean offScreenRevealTried;
        int scrollsDownOnScreen;
        int scrollsUpOnScreen;
        boolean scrollDownExhausted;
        boolean scrollUpExhausted;
        int totalScrolls;
        long lastScrollAt = -1;
        String lastScrollScreenKey = "";
        boolean lastScrollForward = true;
        long dasherAbsentSince = -1;
        boolean focusedInput;
        boolean touchedClipboard;
        boolean filledText;
        int fillRetries;
        boolean tappedSend;
        boolean returning;
        long sentAt = -1;
        long returnDeadlineAt = -1;
        long lastBackAt = -1;
        int backSteps;
        int maxBackSteps;
        int screenExits;
        boolean sawInputBeforeLastBack;

        /** The arrival step logged taking an unknown map screen for directions (0.6.93). */
        boolean arriveMapNoted;

        Session(CustomerMessages.Stage stage, String text, String recipient, String self, long beganAt) {
            this.stage = stage;
            this.text = text;
            this.written = text;
            this.recipient = recipient == null ? "" : recipient.trim();
            this.self = CustomerMessages.firstWordOf(self).toLowerCase(Locale.US);
            this.beganAt = beganAt;
            this.deadlineAt = beganAt + DEADLINE_MS;
        }

        /** The recipient in lower case, for matching; "" when unknown. */
        String recipientKey() {
            return recipient.toLowerCase(Locale.US);
        }

        /** Forgets what was read of a chat's title: another chat, or the same one after a tap, is read afresh. */
        void forgetChatTitle() {
            titleOkSince = -1;
            titleBadSince = -1;
            titleVerified = false;
            titleVerifiedAt = -1;
            titleWindowId = -1;
            titleWaitLogged = false;
        }

        /** Automate dash steps' arrival: leave directions and tap Arrived at store, nothing to send. */
        void startArrive(long now) {
            arriveRevealTried = false;
            arriving = true;
            tappedSend = true;
            sentAt = now;
            arriveDeadlineAt = now + ARRIVE_PHASE_MS;
            arrivedTaps = 0;
            arrivedTappedAt = -1;
            arriveExits = 0;
            arriveExitAt = -1;
            dasherOpened = false;
            arrivePickupSince = -1;
        }

        /** Dash flow automation: open GPS directions now (nothing to send, or the send's return is done). */
        void startNav(long now) {
            returning = false;
            navigating = true;
            navStartedAt = now;
            navDeadlineAt = now + NAV_PHASE_MS;
            directionsTaps = 0;
            directionsTappedAt = -1;
            navFirstSeenAt = -1;
            navUpSince = -1;
            navDropBacks = 0;
            navLostAt = -1;
        }

        void resetScreenExploration() {
            expandedOnScreen = false;
            offScreenRevealTried = false;
            scrollsDownOnScreen = 0;
            scrollsUpOnScreen = 0;
            scrollDownExhausted = false;
            scrollUpExhausted = false;
            lastScrollScreenKey = "";
        }

        void startReturn(long now) {
            tappedSend = true;
            sentAt = now;
            // With directions to open next, the chat is left even when the user had opened it themselves.
            returning = navDepth > 0 || exitedNavigation || wantsDirections;
            returnDeadlineAt = now + RETURN_DEADLINE_MS;
            maxBackSteps = Math.min(Math.max(1, navDepth) + 2, 7);
            lastBackAt = -1;
            backSteps = 0;
            screenExits = 0;
            sawInputBeforeLastBack = false;
        }

        boolean expired(long now) {
            if (arriving) return arriveDeadlineAt > 0 && now >= arriveDeadlineAt;
            if (navigating) return navDeadlineAt > 0 && now >= navDeadlineAt;
            return returning ? (returnDeadlineAt > 0 && now >= returnDeadlineAt) : (now >= deadlineAt);
        }
    }

    /**
     * Ranks how strongly a label identifies Dasher's chat-opening or multi-screen bridge control:
     * {@code 3} direct chat/message button or collapsed composer trigger, {@code 2} Contact/Messages sheet or inbox,
     * {@code 1} safe multi-screen detail/task/expand bridge control, {@code 0} none.
     */
    static int chatOpenRank(String raw) {
        if (raw == null) return 0;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 72) return 0;
        String primary = primarySegment(norm);
        String compactSlash = primary.replaceAll("\\s*/\\s*", "/");

        // Combined Contact sheet labels ("Call or message [Sam]" / "Call / text") are valid rank-2 triggers.
        if (CHAT_OPEN_INDIRECT_EXACT.contains(norm) || CHAT_OPEN_INDIRECT_EXACT.contains(primary)
                || CHAT_OPEN_INDIRECT_EXACT.contains(compactSlash)
                || isCombinedCallMessageLabel(compactSlash)) {
            if (!containsAnyWord(norm, NON_CUSTOMER_CONTACT_WORDS)) {
                return 2;
            }
            return 0;
        }
        if (containsAnyWord(norm, FORBIDDEN_CONTROL_WORDS)) return 0;
        if (CHAT_OPEN_DIRECT_EXACT.contains(norm) || CHAT_OPEN_DIRECT_EXACT.contains(primary)) return 3;
        if (primary.startsWith("message ")) {
            String rest = primary.substring("message ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 3;
        }
        if (primary.startsWith("chat with ")) {
            String rest = primary.substring("chat with ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 3;
        }
        if (primary.startsWith("chat ")) {
            String rest = primary.substring("chat ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 3;
        }
        if (primary.startsWith("text ")) {
            String rest = primary.substring("text ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 3;
        }
        if (primary.startsWith("reply to ")) {
            String rest = primary.substring("reply to ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 3;
        }
        if (primary.startsWith("open chat")) {
            String rest = primary.substring("open chat".length()).trim();
            if (rest.isEmpty() || isSafeRecipientSuffix(rest)) return 3;
        }
        if (primary.startsWith("send message") || primary.startsWith("send a message")) {
            String rest = primary.startsWith("send a message")
                    ? primary.substring("send a message".length()).trim()
                    : primary.substring("send message".length()).trim();
            if (rest.startsWith("to ")) rest = rest.substring(3).trim();
            if (rest.isEmpty() || isSafeRecipientSuffix(rest)) return 3;
        }
        if (primary.startsWith("type a message") || primary.startsWith("write a message")) {
            return 3;
        }
        if (primary.startsWith("contact ")) {
            String rest = primary.substring("contact ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 2;
        }
        if (norm.contains("unread message") || norm.contains("unread chat")
                || norm.contains("new message") || norm.contains("new chat")
                || norm.contains("customer chat") || norm.contains("in-app chat")
                || norm.contains("in app chat") || norm.contains("in-app message")
                || norm.contains("in app message")) {
            return 3;
        }
        return chatBridgePriority(raw) > 0 ? 1 : 0;
    }

    /**
     * Sub-priority (4 = highest, 1 = lowest, 0 = none) for multi-screen bridge labels so Order/Delivery/Customer
     * details and Tasks always outrank generic top-bar hamburger menus.
     */
    static int chatBridgePriority(String raw) {
        if (raw == null) return 0;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 72) return 0;
        if (containsAnyWord(norm, FORBIDDEN_CONTROL_WORDS) || containsAnyWord(norm, NON_BRIDGE_CONTEXT_WORDS)) {
            return 0;
        }
        String primary = primarySegment(norm);
        if (CHAT_BRIDGE_HIGH_EXACT.contains(norm) || CHAT_BRIDGE_HIGH_EXACT.contains(primary)
                || isSafeBridgePrefix(primary)) {
            return 4;
        }
        if (CHAT_BRIDGE_MID_EXACT.contains(norm) || CHAT_BRIDGE_MID_EXACT.contains(primary)) {
            return 3;
        }
        if (CHAT_BRIDGE_LOW_EXACT.contains(norm) || CHAT_BRIDGE_LOW_EXACT.contains(primary)) {
            return 2;
        }
        if (CHAT_BRIDGE_MENU_EXACT.contains(norm) || CHAT_BRIDGE_MENU_EXACT.contains(primary)) {
            return 1;
        }
        return 0;
    }

    private static String primarySegment(String norm) {
        String primary = norm;
        int sep = primary.indexOf(',');
        if (sep > 0) primary = primary.substring(0, sep).trim();
        int bullet = primary.indexOf('•');
        if (bullet > 0) primary = primary.substring(0, bullet).trim();
        int midDot = primary.indexOf('·');
        if (midDot > 0) primary = primary.substring(0, midDot).trim();
        return primary;
    }

    static boolean isChatOpenLabel(String raw) {
        return chatOpenRank(raw) >= 2;
    }

    /** Words after "Message", "Chat with", "Call" and the like that are never a person. */
    private static final Set<String> NOT_PERSON_WORDS = new HashSet<>(Arrays.asList(
            "customer", "customers", "icon", "button", "bubble", "options", "option", "center", "now", "here",
            "us", "agent", "support", "help", "store", "merchant", "restaurant", "dasher", "doordash", "chat",
            "chats", "message", "messages", "text", "conversation", "conversations", "inbox", "a", "an", "the",
            "or", "and", "with", "to", "our", "my", "your", "back", "again", "me", "them", "him", "her", "unread",
            "new", "all", "more", "details", "info"));

    /** Prefixes of chat, call and contact controls that name the person they reach ("Message Sam", "Call Sam P."). */
    private static final String[] PERSON_CONTROL_PREFIXES = {
            "you're chatting with ", "you are chatting with ", "chatting with ",
            "send a message to ", "send message to ", "open chat with ", "conversation with ", "chat with ",
            "call or message ", "call or text ", "message or call ", "text or call ", "call/message ", "call/text ",
            "message/call ", "text/call ", "call & message ", "message & call ", "messaging ", "message ",
            "texting ", "text ", "reply to ", "contact ", "call ", "chat "
    };

    /**
     * The person a chat, call or contact control names, lower case ("Message Sam" → "sam", "Call Sam P." → "sam"),
     * else "" ("Message", "Chat with customer", "Contact options"). In memory only.
     */
    static String namedPerson(String raw) {
        if (raw == null) return "";
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 72) return "";
        String primary = primarySegment(norm).replaceAll("\\s*/\\s*", "/");
        for (String prefix : PERSON_CONTROL_PREFIXES) {
            if (!primary.startsWith(prefix)) continue;
            String rest = primary.substring(prefix.length()).trim();
            if (rest.isEmpty()) return "";
            int space = rest.indexOf(' ');
            String first = (space > 0 ? rest.substring(0, space) : rest).replaceAll("[.,!?…:]+$", "");
            if (first.length() < 2 || NOT_PERSON_WORDS.contains(first) || !isLettersWord(first)
                    || !CustomerMessages.isPersonName(first)) {
                return "";
            }
            return first;
        }
        return "";
    }

    /** Separators inside one label between a chat header's name and the rest ("Sam P. · Customer"). */
    private static final Pattern LABEL_SEGMENTS = Pattern.compile("\\s*[·•|,()—–]\\s*|\\s+-\\s+");

    /**
     * One person a label names, lower-case first name, with the last initial when the label shows one ("Sam P." →
     * sam, p), and whether it was only the recipient's bare first name ("Sam", "Sam · Customer"). {@link #top} and
     * {@link #bottom} say where the label is on screen. In memory only; never kept or logged.
     */
    static final class ChatName {
        final String name;
        final String initial;
        final boolean bare;
        final int top;
        final int bottom;
        /**
         * Dasher's word "Customer" where a name would be (0.6.88: before the store Dasher shows no name): no one's name,
         * only where a hello whose customer Dasher hides may find its chat's title.
         */
        final boolean placeholder;

        ChatName(String name, String initial, boolean bare, int top, int bottom) {
            this(name, initial, bare, top, bottom, false);
        }

        private ChatName(String name, String initial, boolean bare, int top, int bottom, boolean placeholder) {
            this.name = name;
            this.initial = initial;
            this.bare = bare;
            this.top = top;
            this.bottom = bottom;
            this.placeholder = placeholder;
        }

        ChatName at(int top, int bottom) {
            return new ChatName(name, initial, bare, top, bottom, placeholder);
        }

        static ChatName placeholderAt(int top, int bottom) {
            return new ChatName("", "", false, top, bottom, true);
        }
    }

    /**
     * Whether a label is Dasher's word for the customer in place of a name (0.6.88): "Customer" alone, or as one part of
     * a short header ("Customer · Order 2"), or "Chat with Customer". Never a control's words ("Call customer").
     */
    static boolean isCustomerPlaceholderLabel(String raw) {
        if (raw == null) return false;
        String label = raw.trim();
        if (label.isEmpty() || label.length() > 32) return false;
        String whole = label.toLowerCase(Locale.US).replaceAll("[.!?…:]+$", "").trim();
        if (whole.equals("customer") || whole.equals("chat with customer") || whole.equals("your customer")) {
            return true;
        }
        for (String segment : LABEL_SEGMENTS.split(label)) {
            if (segment.trim().replaceAll("[.!?…:]+$", "").equalsIgnoreCase("customer")) return true;
        }
        return false;
    }

    /**
     * The people one label names, as a chat heads itself or a row ("Sam P.", "Sam P. · Customer") or a short customer
     * heading ("Customer: Sam", "Sam's order"); a control's words naming someone ("Call Alex", "Message Alex") only
     * on a control ({@code control}: it can be tapped) and only with the name capitalized as written, since a banner's
     * words can read like one ("Chat expires in 8 hours"); and the recipient's first name alone as a whole short label
     * or a segment of one ("Sam", "Sam · Customer"), or after a chat's own words ("Chat with Sam"): those are only ever
     * a sign of the recipient, never taken for someone else. Labels over 72 characters (message bubbles) are not read.
     * In memory only (0.6.85).
     */
    static List<ChatName> namesInLabel(String raw, String recipient, boolean control) {
        List<ChatName> out = new ArrayList<>(1);
        if (raw == null) return out;
        String label = raw.trim();
        // A header merged into one label can run long ("Sam P., Customer, Order from …"); a message bubble is longer.
        if (label.isEmpty() || label.length() > 72) return out;
        String r = recipient == null ? "" : recipient.trim().toLowerCase(Locale.US);
        for (String segment : LABEL_SEGMENTS.split(label)) {
            String name = CustomerMessages.personRowName(segment);
            if (!name.isEmpty()) {
                out.add(new ChatName(name.toLowerCase(Locale.US), CustomerMessages.personRowInitial(segment),
                        false, 0, 0));
            } else if (r.length() >= 2 && label.length() <= 32
                    && segment.trim().replaceAll("[.,!?…:]+$", "").toLowerCase(Locale.US).equals(r)) {
                out.add(new ChatName(r, "", true, 0, 0));
            }
        }
        String controlled = namedPerson(label);
        if (!controlled.isEmpty()) {
            if (controlled.equals(r)) {
                out.add(new ChatName(r, "", true, 0, 0));
            } else if (control && writtenCapitalized(label, controlled)) {
                out.add(new ChatName(controlled, "", false, 0, 0));
            }
        }
        if (label.length() <= 32) {
            for (String name : CustomerMessages.customerNamesOn(Collections.singletonList(label))) {
                out.add(new ChatName(name, "", false, 0, 0));
            }
        }
        return out;
    }

    /**
     * The recipient named in a chat's heading, the label right under Dasher's "Your Customer", however they write their
     * name (0.7.81; the owner: "why do we care what style someone writes their name in?"): "sam", "SAM P", "sam p",
     * "Sam Peters", "Sam 😊". Its first word must be the recipient's first name, whole; the last word's first letter is
     * kept as the last initial, to hold against the one the delivery screen shows. Null when it is not them.
     */
    static ChatName headingName(String raw, String recipient) {
        String r = recipient == null ? "" : recipient.trim().toLowerCase(Locale.US);
        if (raw == null || r.length() < 2 || raw.trim().length() > 40) return null;
        String[] words = raw.trim().toLowerCase(Locale.US).split("[^\\p{L}\\p{M}'\u2019-]+");
        List<String> kept = new ArrayList<>();
        for (String word : words) if (!word.isEmpty()) kept.add(word);
        if (kept.isEmpty() || kept.size() > 4 || !kept.get(0).equals(r)) return null;
        String last = kept.size() == 1 ? "" : kept.get(kept.size() - 1);
        return new ChatName(r, last.isEmpty() || !Character.isLetter(last.charAt(0)) ? "" : last.substring(0, 1),
                false, 0, 0);
    }

    /**
     * Another customer the app knows of ({@code others}, lower case) whom a short label starts by naming, however the
     * rest is written ("Ann", "Ann Peters", "Ann & Bob P", "Chat with Ann"), else "" (0.7.60; the owner, of a message to
     * the customer just delivered to: "the name was visible, app could have checked before sending"). {@link
     * #namesInLabel} takes such a label for no one's name. In memory only.
     */
    static String otherCustomerIn(String raw, String recipient, Collection<String> others) {
        if (raw == null || others == null || others.isEmpty()) return "";
        String label = raw.trim();
        if (label.isEmpty() || label.length() > 40) return "";
        String words = label.toLowerCase(Locale.US).replaceFirst("^(?:chat with|message|deliver to)\\s+", "");
        String r = recipient == null ? "" : recipient.trim().toLowerCase(Locale.US);
        for (String other : others) {
            if (other == null || other.length() < 2 || other.equals(r) || !words.startsWith(other)) continue;
            if (words.length() > other.length() && (Character.isLetter(words.charAt(other.length()))
                    || "'\u2019-".indexOf(words.charAt(other.length())) >= 0
                            && !words.startsWith("s ", other.length() + 1))) continue;
            if (writtenCapitalized(label, other)) return other;
        }
        return "";
    }

    /** Whether {@code word} (lower case) is written in {@code label} as a whole word starting with a capital. */
    private static boolean writtenCapitalized(String label, String word) {
        if (label == null || word == null || word.isEmpty()) return false;
        String lower = label.toLowerCase(Locale.US);
        int from = 0;
        while (true) {
            int at = lower.indexOf(word, from);
            if (at < 0) return false;
            int end = at + word.length();
            boolean starts = at == 0 || !Character.isLetter(label.charAt(at - 1));
            boolean ends = end >= label.length() || !Character.isLetter(label.charAt(end));
            if (starts && ends && Character.isUpperCase(label.charAt(at))) return true;
            from = at + 1;
        }
    }

    /** Headings of Dasher's route and pickup screens: a chat never heads itself so. */
    private static final String[] ROUTE_HEADINGS = {
            "deliver to", "delivering to", "delivery for", "drop off for", "drop-off for", "dropoff for",
            "pick up from", "pickup from", "picking up from", "pick up by", "arriving at", "verify items for"
    };

    /**
     * Whether a label is one only Dasher's delivery, pickup and offer screens show, never a chat (0.6.85): a step's
     * button or Directions, a route's heading ("Deliver to Sam P.", "Pick up from"), or an offer's Accept or Decline.
     * A part of the window holding one is not the chat's own, so the delivery card behind a chat never speaks for it.
     */
    static boolean isNonChatContextLabel(String raw) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 120) return false;
        if (containsExact(norm, DELIVERY_ACTION_LABELS)) return true;
        if (OfferControls.isButton(norm, "accept") || OfferControls.isButton(norm, "decline")) return true;
        for (String heading : ROUTE_HEADINGS) {
            if (norm.equals(heading) || norm.startsWith(heading + " ") || norm.startsWith(heading + ":")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether labels are positively Dasher's chat or Messages inbox rather than a delivery screen: the chat's own
     * banners (its expiry, "Do not share personal information"), quick replies, photo sending, or an inbox's empty
     * state or title. Never a delivery screen: any of its own actions (Directions, Confirm pickup...) says it is one,
     * and chat-opening words ("Send a message", "Type a message", "Messages") can be buttons on it, so they are no
     * sign. The conversation tracker reads no customer from such a screen (0.6.84).
     */
    static boolean isChatOrInboxScreen(List<String> labels) {
        if (labels == null || labels.isEmpty()) return false;
        boolean cue = false;
        for (String raw : labels) {
            if (raw == null) continue;
            String norm = OfferControls.normalize(raw);
            if (norm.isEmpty() || norm.length() > 72) continue;
            if (containsExact(norm, DELIVERY_ACTION_LABELS)) return false;
            if (norm.startsWith("chat expires") || norm.contains("chat will expire")
                    || norm.startsWith("do not share personal information")
                    || norm.equals("quick replies") || norm.equals("send a photo")
                    || norm.equals("no messages") || norm.equals("message center")) {
                cue = true;
            }
        }
        return cue;
    }

    /** Ranks a node by its Android resource ID when its chat or bridge icon has no text or contentDescription. */
    static int chatOpenNodeRank(AccessibilityNodeInfo node) {
        if (node == null || !node.isEnabled() || isTextInputNode(node)) return 0;
        String id = resourceEntryName(node);
        if (id.isEmpty()) return 0;
        if (isPureSendActionId(id)) return 0;
        if (idHasAnyToken(id, FORBIDDEN_CONTROL_WORDS) || idHasAnyToken(id, NON_CHAT_OPEN_ID_WORDS)) {
            return 0;
        }
        if (idHasAnyToken(id, NON_BUTTON_CONTENT_ID_TOKENS) && !idHasAnyToken(id, BUTTON_ID_TOKENS)) {
            return 0;
        }
        String label = combinedLowerText(node);
        if (containsAnyWord(label, FORBIDDEN_CONTROL_WORDS) || containsAnyWord(label, NON_CHAT_OPEN_ID_WORDS)) {
            return 0;
        }
        if (id.contains("chat") || id.contains("message") || id.contains("messaging")
                || id.contains("conversation") || idHasToken(id, "msg") || id.contains("text_customer")) {
            if (!idHasAnyToken(id, NON_CUSTOMER_CONTACT_WORDS)) return 3;
        }
        if (id.contains("contact") || id.contains("inbox")) {
            if (!idHasAnyToken(id, NON_CUSTOMER_CONTACT_WORDS)) return 2;
        }
        return chatBridgeNodePriority(node) > 0 ? 1 : 0;
    }

    /** Sub-priority (4 = highest, 1 = lowest, 0 = none) for resource-ID-only bridge controls. */
    static int chatBridgeNodePriority(AccessibilityNodeInfo node) {
        if (node == null || !node.isEnabled() || isTextInputNode(node)) return 0;
        String id = resourceEntryName(node);
        if (id.isEmpty() || isPureSendActionId(id)) return 0;
        if (idHasAnyToken(id, FORBIDDEN_CONTROL_WORDS) || idHasAnyToken(id, NON_CHAT_OPEN_ID_WORDS)
                || idHasAnyToken(id, NON_BRIDGE_CONTEXT_WORDS)) {
            return 0;
        }
        if (idHasAnyToken(id, NON_BUTTON_CONTENT_ID_TOKENS) && !idHasAnyToken(id, BUTTON_ID_TOKENS)) {
            return 0;
        }
        String label = combinedLowerText(node);
        if (containsAnyWord(label, FORBIDDEN_CONTROL_WORDS) || containsAnyWord(label, NON_BRIDGE_CONTEXT_WORDS)) {
            return 0;
        }
        if (id.contains("order_detail") || id.contains("delivery_detail") || id.contains("customer_detail")
                || id.contains("task_list") || id.contains("jump_to_task")) {
            return 4;
        }
        if (id.contains("current_dash") || id.contains("expand_sheet")
                || id.contains("bottom_sheet_handle") || id.contains("drag_handle")
                || id.contains("sheet_handle")) {
            return 3;
        }
        if (id.contains("task_menu") || id.contains("dash_menu") || id.contains("more_options")) {
            return 2;
        }
        return 0;
    }

    /**
     * Recognizes Dasher's in-app turn-by-turn navigation screen (including stopped-in-traffic / straight-road views
     * where {@link DasherScene#showsNavigation} has no "mph" or "turn left/right" cue yet).
     */
    static boolean isInAppNavScreen(List<String> labels) {
        if (labels == null || labels.isEmpty()) return false;
        boolean hasDirections = false;
        boolean explicitNavOnly = false;
        boolean navCue = false;
        boolean distanceOrEta = false;
        for (String raw : labels) {
            if (raw == null) continue;
            String norm = OfferControls.normalize(raw);
            if (norm.isEmpty()) continue;
            if (norm.equals("directions")) {
                hasDirections = true;
            }
            if (norm.length() <= 32 && (norm.startsWith("exit navigation") || norm.startsWith("end navigation")
                    || norm.startsWith("stop navigation") || norm.startsWith("close navigation"))
                    || norm.equals("re-center") || norm.equals("recenter")
                    || norm.equals("route overview") || norm.equals("mute voice") || norm.equals("unmute voice")
                    || norm.equals("mute navigation") || norm.equals("unmute navigation")
                    || norm.equals("mph") || norm.endsWith(" mph")) {
                explicitNavOnly = true;
                navCue = true;
            }
            if (norm.startsWith("continue on ") || norm.startsWith("continue onto ")
                    || norm.startsWith("head north") || norm.startsWith("head south")
                    || norm.startsWith("head east") || norm.startsWith("head west")
                    || norm.startsWith("keep left") || norm.startsWith("keep right")
                    || norm.startsWith("slight left") || norm.startsWith("slight right")
                    || norm.startsWith("merge onto ") || norm.startsWith("take exit ")
                    || norm.startsWith("make a u-turn") || norm.startsWith("destination on the ")) {
                navCue = true;
            }
            if (norm.equals("exit") || norm.endsWith(" mi") || norm.endsWith(" ft")
                    || norm.endsWith(" min") || norm.endsWith(" mins") || norm.startsWith("arriving ")) {
                distanceOrEta = true;
            }
        }
        if (hasDirections && !explicitNavOnly) return false;
        if (DasherScene.showsNavigation(labels)) return true;
        return navCue && distanceOrEta;
    }

    /**
     * Matches Dasher's navigation Exit / Close button (including bottom-left Exit buttons inside Google Nav / Mapbox
     * navigation overlays). Used strictly while {@link #isInAppNavScreen} is true and no chat control is visible.
     */
    static boolean isNavExitButton(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        if (containsAnyWord(label, FORBIDDEN_CONTROL_WORDS) || idHasAnyToken(id, FORBIDDEN_CONTROL_WORDS)) {
            return false;
        }
        if (containsAnyWord(label, NON_BRIDGE_CONTEXT_WORDS) || idHasAnyToken(id, NON_BRIDGE_CONTEXT_WORDS)) {
            return false;
        }
        String primary = primarySegment(label);
        boolean labelMatch = !label.isEmpty() && (NAV_EXIT_EXACT.contains(label) || NAV_EXIT_EXACT.contains(primary));
        boolean idMatch = !id.isEmpty() && (id.contains("exit_nav") || id.contains("nav_exit")
                || id.contains("navigation_exit") || id.contains("close_nav") || id.contains("nav_close")
                || id.contains("end_nav") || id.contains("stop_nav") || id.contains("btn_exit")
                || id.contains("exit_btn") || id.contains("exit_button") || id.equals("exit")
                || id.contains("nav_back") || id.contains("navigation_back")
                || id.contains("btn_close") || id.contains("close_button")
                || id.contains("ic_close") || id.contains("iv_close"));
        if (!labelMatch && !idMatch) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        return !bounds.isEmpty() && bounds.width() > 0 && bounds.height() > 0
                && bounds.width() <= 480 && bounds.height() <= 260;
    }

    /**
     * Matches Dasher's "Directions" / "Navigate" button on the delivery screen, used strictly during post-send return
     * to resume in-app navigation when the user started Send from an in-app navigation screen.
     */
    /**
     * Dasher's Arrived at store (0.6.87): a control whose own words are exactly that (or "Arrived at pickup"),
     * visible and enabled, never a text box. Automate dash steps taps it once GPS places you at the store.
     */
    static boolean isArrivedAtStoreButton(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return false;
        String label = combinedLowerText(node).replaceAll("[.!…]+$", "").trim();
        return ARRIVED_AT_STORE_EXACT.contains(label) || ARRIVED_AT_STORE_EXACT.contains(primarySegment(label));
    }

    /** Dasher's pickup and drop-off steps, by the words on their controls (0.7.21): yours alone, never tapped. */
    private static final java.util.regex.Pattern YOUR_STEP = java.util.regex.Pattern.compile(
            "\\b(?:start pick ?-?up|pick ?-?up (?:steps|details|order)|(?:confirm|complete|verify|finish)\\b.*"
                    + "|continue|picked up|got order|grab order|start shopping|checkout|check ?-?in|slide to\\b.*"
                    + "|(?:take|add|retake)\\b.*\\b(?:photo|picture)|scan\\b.*|(?:\\d+ )?items?\\b.*|mark as\\b.*"
                    + "|arrived at (?:customer|drop ?-?off)|next|done|yes)\\b");

    /**
     * Whether {@code node}, as it is now, is one of Dasher's pickup or drop-off steps (0.7.21; the owner: "it tried to
     * go through pickup steps before I was ready. that's manual"). Asked just before every tap of a dash step or a
     * message: Dasher's one red button changes its words in place, so a tap meant for Arrived at store can meet
     * Start pickup.
     */
    static boolean isYourStep(AccessibilityNodeInfo node) {
        if (node == null) return false;
        try {
            node.refresh();
        } catch (RuntimeException gone) {
            return true;
        }
        return isYourStep(node, 0);
    }

    private static boolean isYourStep(AccessibilityNodeInfo node, int depth) {
        if (node == null || isTextInputNode(node)) return false;
        String label = combinedLowerText(node).trim();
        // The last message quoted in a row of Dasher's chat list (0.7.79): a short one ("Yes thank you") read as a step,
        // and the customer's own row was refused.
        if ("tvlastmessage".equals(resourceEntryName(node).toLowerCase(Locale.US))) return false;
        // A control's own few words; a chat row's preview of a message is longer.
        if (!label.isEmpty() && label.length() <= 48 && YOUR_STEP.matcher(label).lookingAt()) return true;
        if (depth >= 2) return false;
        int count = Math.min(node.getChildCount(), 6);
        for (int i = 0; i < count; i++) {
            if (isYourStep(node.getChild(i), depth + 1)) return true;
        }
        return false;
    }

    static boolean isDirectionsButton(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        if (containsAnyWord(label, NON_BRIDGE_CONTEXT_WORDS) || idHasAnyToken(id, NON_BRIDGE_CONTEXT_WORDS)) {
            return false;
        }
        if (containsAnyWord(label, new String[]{"decline", "accept", "call", "dial", "unassign", "end dash",
                "cancel", "help", "support", "delete", "remove", "report", "safety", "settings", "account",
                "earnings", "list", "steps"})) {
            return false;
        }
        String primary = primarySegment(label);
        if (DIRECTIONS_EXACT.contains(label) || DIRECTIONS_EXACT.contains(primary)) return true;
        return !id.isEmpty() && label.isEmpty()
                && (id.contains("directions") || id.contains("btn_navigate") || id.contains("navigate_btn")
                        || id.contains("navigate_button") || id.contains("start_nav"));
    }

    /**
     * Whether {@code raw} is Dasher's customer Call icon/button (NOT store/support call), used solely as a geometric
     * anchor to locate an unlabeled Jetpack Compose chat bubble icon sitting immediately beside it on the customer row.
     */
    static boolean isCustomerCallAnchorLabel(String raw, String customerFirstName) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 42) return false;
        if (containsAnyWord(norm, NON_CUSTOMER_CONTACT_WORDS)
                || containsWholeWord(norm, "message") || containsWholeWord(norm, "text")
                || containsWholeWord(norm, "chat")) {
            return false;
        }
        if (norm.equals("call") || norm.equals("call customer") || norm.equals("call icon")
                || norm.equals("call button") || norm.equals("telephone")) {
            return true;
        }
        if (customerFirstName != null && customerFirstName.trim().length() >= 2) {
            String first = OfferControls.normalize(customerFirstName);
            if (!first.isEmpty() && (norm.equals("call " + first) || norm.startsWith("call " + first + " "))) {
                return true;
            }
            // Known recipient: a Call control naming anyone else is never the anchor (0.6.84: a stacked screen's
            // other customer's row would otherwise lead to that customer's chat).
            return false;
        }
        // Fallback when customer first name wasn't read yet: "Call Sam" or "Call Sam P" (the screen must then name
        // no one else for its chat icon to be used).
        if (norm.startsWith("call ")) {
            String rest = norm.substring("call ".length()).trim();
            String[] parts = rest.split(" ");
            if (parts.length >= 1 && parts.length <= 2 && parts[0].length() >= 2 && parts[0].length() <= 20
                    && !NOT_CALL_NAME_WORDS.contains(parts[0]) && isLettersWord(parts[0])) {
                return parts.length == 1 || (parts[1].length() <= 2 && isLettersWord(parts[1].replace(".", "")));
            }
        }
        return false;
    }

    /** Identifies a customer Call icon button by resource ID when it carries no text or contentDescription. */
    static boolean isCustomerCallAnchorNode(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled()) return false;
        String id = resourceEntryName(node);
        if (id.isEmpty()) return false;
        if (idHasAnyToken(id, NON_CUSTOMER_CONTACT_WORDS)) return false;
        if (idHasAnyToken(id, NON_BUTTON_CONTENT_ID_TOKENS) && !idHasAnyToken(id, BUTTON_ID_TOKENS)) return false;
        String label = combinedLowerText(node);
        if (containsAnyWord(label, NON_CUSTOMER_CONTACT_WORDS)) return false;
        return idHasToken(id, "call");
    }

    /**
     * Safe fallback for an unlabeled Jetpack Compose chat icon or pill button sitting side-by-side with the customer
     * Call button on Dasher's delivery card (same horizontal row, zero forbidden/non-chat words).
     */
    static boolean isAdjacentToCallChatCandidate(AccessibilityNodeInfo node, Rect callBounds) {
        if (node == null || callBounds == null || callBounds.isEmpty()) return false;
        if (!node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return false;
        boolean clickable = node.isClickable()
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
        if (!clickable) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        if (containsAnyWord(label, FORBIDDEN_CONTROL_WORDS) || containsAnyWord(label, NON_SEND_ICON_WORDS)
                || containsAnyWord(label, NON_CHAT_ADJACENT_WORDS)) {
            return false;
        }
        if (idHasAnyToken(id, FORBIDDEN_CONTROL_WORDS) || idHasAnyToken(id, NON_CHAT_OPEN_ID_WORDS)
                || idHasAnyToken(id, NON_CHAT_ADJACENT_WORDS)) {
            return false;
        }
        boolean badgeDigits = !label.isEmpty() && label.length() <= 2
                && Character.isDigit(label.charAt(0))
                && (label.length() == 1 || Character.isDigit(label.charAt(1)));
        if (!label.isEmpty() && !badgeDigits && !isChatOpenLabel(label)) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.isEmpty() || bounds.equals(callBounds)) return false;
        int w = bounds.width();
        int h = bounds.height();
        if (w <= 0 || h <= 0 || w > 600 || h > 280) return false;
        boolean sameRow = bounds.bottom > callBounds.top && bounds.top < callBounds.bottom;
        int horizGap = bounds.right <= callBounds.left ? callBounds.left - bounds.right
                : bounds.left >= callBounds.right ? bounds.left - callBounds.right : 0;
        return sameRow && horizGap <= 420 && Math.abs(bounds.centerX() - callBounds.centerX()) >= 24;
    }

    /**
     * Matches a customer conversation or delivery-task row inside Dasher's Messages inbox, Current Dash tasks drawer,
     * or delivery card. Checks only the primary header segment before newlines/bullets so a prior message preview
     * mentioning "store" or "pickup" never blocks reopening the customer's thread.
     */
    static boolean isCustomerThreadLabel(String raw, String customerFirstName) {
        if (raw == null) return false;
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > 160) return false;
        // Take the header segment (customer name/role) before any merged message preview line or bullet.
        String headRaw = trimmed;
        int nl = headRaw.indexOf('\n');
        if (nl > 0) headRaw = headRaw.substring(0, nl);
        String head = OfferControls.normalize(headRaw);
        int bullet = head.indexOf('•');
        if (bullet > 0) head = head.substring(0, bullet).trim();
        int midDot = head.indexOf('·');
        if (midDot > 0) head = head.substring(0, midDot).trim();
        int dash = head.indexOf(" - ");
        if (dash > 0) head = head.substring(0, dash).trim();
        int emDash = head.indexOf('—');
        if (emDash > 0) head = head.substring(0, emDash).trim();
        if (head.isEmpty() || head.length() > 64) return false;
        if (containsAnyWord(head, FORBIDDEN_CONTROL_WORDS) || containsAnyWord(head, NON_CUSTOMER_THREAD_WORDS)) {
            return false;
        }
        // Only a row naming the recipient is theirs (0.6.84: "it just sent the message to the wrong person"). A row
        // for "Customer", or any "First L" row, may be an earlier customer's thread still in the inbox, so with no
        // recipient known no thread or task row is ever tapped.
        if (customerFirstName == null || customerFirstName.trim().length() < 2) return false;
        String first = OfferControls.normalize(customerFirstName);
        return !first.isEmpty() && containsWholeWord(head, first);
    }

    /** Whether a visible non-map Dasher bottom sheet exposes Android's native ACTION_EXPAND. */
    static boolean isExpandableSheetCandidate(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return false;
        if (!node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_EXPAND)) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        return !bounds.isEmpty() && bounds.width() >= 200 && bounds.height() >= 80;
    }

    /** Whether a visible non-map Dasher container can be scrolled to reveal off-screen contact controls. */
    static boolean isScrollableSheetCandidate(AccessibilityNodeInfo node) {
        return scrollCandidateScore(node) > 0;
    }

    /**
     * Scores scrollable containers so vertical delivery sheets ({@code ACTION_SCROLL_DOWN} / {@code ACTION_SCROLL_UP})
     * beat horizontal carousels or pagers of larger area, including collapsed bottom sheets (>= 140px tall).
     */
    static long scrollCandidateScore(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return 0L;
        boolean down = canScrollDown(node);
        boolean up = canScrollUp(node);
        if (!down && !up) return 0L;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.isEmpty() || bounds.height() < 140 || bounds.width() < 250) return 0L;
        long area = (long) bounds.width() * bounds.height();
        boolean verticalExplicit = node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN)
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP);
        // Strongly prefer containers that explicitly declare vertical scrolling (ACTION_SCROLL_DOWN/UP).
        return (verticalExplicit ? 10_000_000_000L : 0L) + area;
    }

    static boolean canScrollDown(AccessibilityNodeInfo node) {
        if (node == null) return false;
        List<AccessibilityNodeInfo.AccessibilityAction> actions = node.getActionList();
        return actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN)
                || actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
                || node.isScrollable();
    }

    static boolean canScrollUp(AccessibilityNodeInfo node) {
        if (node == null) return false;
        List<AccessibilityNodeInfo.AccessibilityAction> actions = node.getActionList();
        return actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP)
                || actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
                || node.isScrollable();
    }

    static boolean isChatSendLabel(String raw) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 36 || containsAnyWord(norm, FORBIDDEN_CONTROL_WORDS)
                || containsAnyWord(norm, NON_SEND_ICON_WORDS)) {
            return false;
        }
        if (CHAT_SEND_EXACT.contains(norm)) return true;
        return norm.startsWith("send message") || norm.startsWith("send chat") || norm.startsWith("send reply");
    }

    /** Matches a chat Send icon button by resource ID when it has no accessibility label. */
    static boolean isChatSendNode(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return false;
        String id = resourceEntryName(node);
        if (id.isEmpty()) return false;
        if (idHasAnyToken(id, FORBIDDEN_CONTROL_WORDS) || idHasAnyToken(id, NON_SEND_ICON_WORDS)) return false;
        if (id.contains("resend") || id.contains("sending") || id.contains("sent")) return false;
        String label = combinedLowerText(node);
        if (containsAnyWord(label, FORBIDDEN_CONTROL_WORDS) || containsAnyWord(label, NON_SEND_ICON_WORDS)) {
            return false;
        }
        return isPureSendActionId(id);
    }

    /**
     * Last-resort safe matcher for an unlabeled (or "send..."-labeled) Compose Send arrow icon sitting immediately to
     * the right of — or as a Material 3 trailingIcon inside the right edge of — a confirmed, populated chat input box.
     */
    static boolean isAdjacentSendCandidate(AccessibilityNodeInfo node, Rect inputBounds) {
        if (node == null || inputBounds == null || inputBounds.isEmpty()) return false;
        if (!node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return false;
        boolean clickable = node.isClickable()
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
        if (!clickable) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        if (containsAnyWord(label, FORBIDDEN_CONTROL_WORDS) || containsAnyWord(label, NON_SEND_ICON_WORDS)) {
            return false;
        }
        if (idHasAnyToken(id, FORBIDDEN_CONTROL_WORDS) || idHasAnyToken(id, NON_SEND_ICON_WORDS)) return false;
        if (!label.isEmpty() && !isChatSendLabel(label) && !label.startsWith("send")) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.isEmpty() || bounds.equals(inputBounds)) return false;
        int w = bounds.width();
        int h = bounds.height();
        if (w <= 0 || h <= 0 || w > 280 || h > 280) return false;
        boolean verticallyAligned = bounds.bottom > inputBounds.top && bounds.top < inputBounds.bottom;
        if (!verticallyAligned) return false;
        // Accepts either a sibling Send button to the right of the input box OR a trailingIcon inside its right edge.
        boolean rightHalf = bounds.left >= inputBounds.centerX() && bounds.centerX() > inputBounds.centerX();
        boolean nearRightEdge = bounds.left >= inputBounds.right - Math.max(w + 64, 240)
                && bounds.right <= inputBounds.right + 360;
        return rightHalf && nearRightEdge;
    }

    /**
     * Recognizes Dasher's chat message box without inspecting password or InputType metadata.
     * Screen-level account/offer exclusion plus positive chat-composer verification in {@link OfferFilterService}
     * ensure only Dasher's customer chat box is ever populated.
     */
    static boolean isChatInput(AccessibilityNodeInfo node) {
        return isChatInput(node, null);
    }

    static boolean isChatInput(AccessibilityNodeInfo node, String expectedText) {
        return chatInputScore(node, expectedText) > 0;
    }

    /**
     * Ranks candidate text boxes so our already-populated input or a positively identified chat composer sitting at
     * the bottom of the screen always beats an unrelated top-of-screen input.
     */
    static int chatInputScore(AccessibilityNodeInfo node, String expectedText) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled()) return 0;
        boolean paste = hasPasteAction(node);
        boolean editClass = isEditTextClass(node);
        if (!paste && !editClass) return 0;
        // If this box already holds the exact text we just entered, never reject it on wording inside our own message.
        if (expectedText != null && !expectedText.isEmpty() && hasExpectedText(node, expectedText)) {
            return 1_000_000;
        }
        String label = combinedLowerText(node);
        String viewId = resourceEntryName(node);
        if (containsAnyWord(label, NON_CHAT_INPUT_HINTS) || idHasAnyToken(viewId, NON_CHAT_INPUT_HINTS)) {
            return 0;
        }
        int score = 100;
        if (paste) score += 200;
        if (editClass) score += 100;
        if (node.isFocused()) score += 50;
        if (looksLikeChatComposer(node)) score += 400;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (!bounds.isEmpty()) {
            // Chat composers live at the bottom of the screen: higher bottom coordinate breaks ties cleanly.
            score += Math.min(bounds.bottom / 8, 500);
        }
        return score;
    }

    /**
     * Whether {@code node} — or an immediate child/sibling placeholder label (Compose {@code BasicTextField}) —
     * positively identifies a chat composer without reading InputType or hint metadata.
     */
    static boolean looksLikeChatComposer(AccessibilityNodeInfo node) {
        if (node == null) return false;
        if (hasComposerHint(node)) return true;
        int childCount = Math.min(node.getChildCount(), 4);
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo c = safeChild(node, i);
            if (c != null && hasComposerHint(c)) return true;
        }
        AccessibilityNodeInfo parent = node.getParent();
        if (parent != null) {
            int sibCount = Math.min(parent.getChildCount(), 4);
            for (int i = 0; i < sibCount; i++) {
                AccessibilityNodeInfo sib = safeChild(parent, i);
                if (sib != null && sib != node && !isTextInputNode(sib) && hasComposerHint(sib)) return true;
            }
        }
        return false;
    }

    /**
     * Positive screen-level cue that Dasher is already showing a customer chat screen (for when the driver is already
     * in chat with {@code navTaps == 0} and Dasher hides the Send icon while the composer is empty).
     */
    static boolean screenLooksLikeChat(List<String> labels, String customerFirstName) {
        if (labels == null || labels.isEmpty()) return false;
        boolean hasChatCue = false;
        for (String raw : labels) {
            if (raw == null) continue;
            String norm = OfferControls.normalize(raw);
            if (norm.isEmpty()) continue;
            if (containsExact(norm, DELIVERY_ACTION_LABELS)) return false;
            if (norm.equals("in-app chat") || norm.equals("in app chat")
                    || norm.equals("chat with customer") || norm.equals("message customer")
                    || norm.startsWith("type a message") || norm.startsWith("write a message")
                    || norm.startsWith("send a message") || norm.equals("send a photo")
                    || norm.equals("quick replies") || norm.startsWith("chat with ")) {
                hasChatCue = true;
            } else if (customerFirstName != null && customerFirstName.trim().length() >= 2) {
                String first = OfferControls.normalize(customerFirstName);
                if (!first.isEmpty() && (norm.equals("message " + first) || norm.startsWith("message " + first + " "))) {
                    hasChatCue = true;
                }
            }
        }
        return hasChatCue;
    }

    /**
     * Matches Dasher's own top-bar Back / Navigate up / Close button inside chat or an intermediate sheet so
     * post-send un-navigation closes chat in one tap even while the soft keyboard is up.
     */
    static boolean isChatBackButton(AccessibilityNodeInfo node, int screenHeight) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || isTextInputNode(node)) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        // "Navigate up" is the back arrow itself, not a way to directions (0.8.10): refused for its word "navigate", every
        // message was left by the Back key, which only closed the keyboard the first time.
        boolean labelMatch = CHAT_BACK_EXACT.contains(label);
        if ((!labelMatch && containsAnyWord(label, FORBIDDEN_CONTROL_WORDS))
                || (!id.equals("navigate_up") && idHasAnyToken(id, FORBIDDEN_CONTROL_WORDS))) {
            return false;
        }
        boolean idMatch = !id.isEmpty() && (id.equals("back") || id.equals("close") || id.equals("navigate_up")
                || id.contains("btn_back") || id.contains("back_button") || id.contains("back_btn")
                || id.contains("ic_back") || id.contains("iv_back") || id.contains("toolbar_back")
                || id.contains("chat_back") || id.contains("nav_back")
                || id.contains("btn_close") || id.contains("close_button") || id.contains("ic_close"));
        if (!labelMatch && !idMatch) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.isEmpty()) return false;
        int maxTop = screenHeight > 0 ? Math.max(360, screenHeight / 4) : 480;
        int maxBottom = screenHeight > 0 ? Math.max(540, screenHeight / 3) : 640;
        int w = bounds.width();
        int h = bounds.height();
        return bounds.top < maxTop && bounds.bottom <= maxBottom && w > 0 && h > 0 && w <= 320 && h <= 260;
    }

    /**
     * Whether the current screen is still an intermediate Messages inbox or Contact sheet (rather than Dasher's
     * primary delivery screen) during post-send un-navigation.
     */
    static boolean isChatOverlayOrInbox(List<String> labels) {
        if (labels == null || labels.isEmpty()) return false;
        boolean overlayCue = false;
        for (String raw : labels) {
            if (raw == null) continue;
            String norm = OfferControls.normalize(raw);
            if (norm.isEmpty()) continue;
            if (containsExact(norm, DELIVERY_ACTION_LABELS)) return false;
            if (CHAT_OVERLAY_EXACT.contains(norm) || norm.startsWith("chat with ")) {
                overlayCue = true;
            }
        }
        return overlayCue;
    }

    /** Whether a screen has a delivery's own main action ("Directions", "Arrived at store"), which no chat or list has. */
    static boolean hasDeliveryAction(List<String> labels) {
        return showsAny(labels, DELIVERY_ACTION_LABELS);
    }

    /** Dasher's list of chats, by its heading alone in a label ("Messages"); never a screen with a delivery's action. */
    static boolean isChatList(List<String> labels) {
        return showsAny(labels, CHAT_LIST_HEADING) && !hasDeliveryAction(labels);
    }

    private static final String[] CHAT_LIST_HEADING = {"messages"};

    private static boolean showsAny(List<String> labels, String[] exact) {
        if (labels != null) for (String raw : labels) {
            if (raw != null && containsExact(OfferControls.normalize(raw), exact)) return true;
        }
        return false;
    }

    /** Whether the chat input currently shows our populated message text (vs empty or hint-only). */
    static boolean hasExpectedText(AccessibilityNodeInfo input, String expected) {
        if (input == null || expected == null || expected.isEmpty()) return false;
        CharSequence raw = input.getText();
        if (raw == null) return false;
        String actual = OfferEvidence.normalize(raw.toString());
        if (actual.isEmpty()) return false;
        String wanted = OfferEvidence.normalize(expected);
        if (wanted.isEmpty()) return false;
        String prefix = wanted.length() > 16 ? wanted.substring(0, 16) : wanted;
        return actual.contains(prefix);
    }

    /** Whether the box holds the message and nothing else (0.8.2). */
    static boolean holdsExactly(AccessibilityNodeInfo input, String expected) {
        if (input == null || input.getText() == null || expected == null || expected.isEmpty()) return false;
        return OfferEvidence.normalize(input.getText().toString()).equals(OfferEvidence.normalize(expected));
    }

    /** Stable non-PII key for deduplicating navigation taps across multi-screen chat open. */
    static String navKey(AccessibilityNodeInfo node, String label) {
        String norm = label == null ? "" : OfferControls.normalize(label);
        if (!norm.isEmpty()) return "lbl:" + norm;
        String id = resourceEntryName(node);
        return id.isEmpty() ? "node" : "id:" + id;
    }

    /** Copies message text to Android's clipboard (for Copy button or transient ACTION_PASTE send). */
    static boolean copyToClipboard(Context context, String text) {
        if (context == null || text == null || text.isEmpty()) return false;
        try {
            ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
            if (clipboard == null) return false;
            clipboard.setPrimaryClip(ClipData.newPlainText("Customer message", text));
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    /** Clears the transient clipboard clip written during an ACTION_PASTE send so nothing stays as a fallback. */
    static void clearClipboard(Context context) {
        if (context == null) return;
        try {
            ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
            if (clipboard != null) clipboard.clearPrimaryClip();
        } catch (RuntimeException unavailable) {
            // Ignore if clipboard service is unavailable.
        }
    }

    private static boolean hasComposerHint(AccessibilityNodeInfo node) {
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        return containsAny(label, CHAT_COMPOSER_HINTS) || containsAny(id, CHAT_COMPOSER_HINTS);
    }

    private static AccessibilityNodeInfo safeChild(AccessibilityNodeInfo node, int index) {
        try {
            return node.getChild(index);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    private static boolean isCombinedCallMessageLabel(String compact) {
        return compact.startsWith("call or message ") || compact.startsWith("call or text ")
                || compact.startsWith("call/message ") || compact.startsWith("call/text ")
                || compact.startsWith("message or call ") || compact.startsWith("text or call ")
                || compact.startsWith("message/call ") || compact.startsWith("text/call ");
    }

    private static boolean isSafeBridgePrefix(String primary) {
        return primary.startsWith("order details ") || primary.startsWith("delivery details ")
                || primary.startsWith("customer details ") || primary.startsWith("pickup details ")
                || primary.startsWith("expand ");
    }

    private static boolean isPureSendActionId(String id) {
        return id.equals("send") || id.contains("send_button") || id.contains("btn_send")
                || id.contains("send_btn") || id.contains("sendbutton") || id.contains("iv_send")
                || id.contains("img_send") || id.contains("send_image") || id.contains("send_icon")
                || id.contains("chat_send") || id.contains("message_send") || id.contains("composer_send");
    }

    private static boolean hasPasteAction(AccessibilityNodeInfo node) {
        for (AccessibilityNodeInfo.AccessibilityAction action : node.getActionList()) {
            if (action.getId() == AccessibilityNodeInfo.ACTION_PASTE) return true;
        }
        return false;
    }

    private static boolean isTextInputNode(AccessibilityNodeInfo node) {
        return hasPasteAction(node) || isEditTextClass(node);
    }

    private static boolean isEditTextClass(AccessibilityNodeInfo node) {
        CharSequence cls = node.getClassName();
        return cls != null && cls.toString().toLowerCase(Locale.US).contains("edittext");
    }

    private static boolean isSafeRecipientSuffix(String rest) {
        return !rest.isEmpty() && !containsAnyWord(rest, new String[]{
                "sent", "failed", "error", "delivered", "typing", "received",
                "support", "doordash", "help", "dasher", "store", "merchant", "restaurant"
        });
    }

    private static boolean isLettersWord(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!Character.isLetter(c) && c != '\'' && c != '’' && c != '-') return false;
        }
        return true;
    }

    private static boolean containsExact(String norm, String[] candidates) {
        for (String c : candidates) {
            if (norm.equals(c)) return true;
        }
        return false;
    }

    private static boolean containsWholeWord(String haystack, String word) {
        if (haystack == null || haystack.isEmpty() || word == null || word.isEmpty()) return false;
        int idx = haystack.indexOf(word);
        while (idx >= 0) {
            boolean leftOk = idx == 0 || !Character.isLetterOrDigit(haystack.charAt(idx - 1));
            int end = idx + word.length();
            boolean rightOk = end == haystack.length() || !Character.isLetterOrDigit(haystack.charAt(end));
            if (leftOk && rightOk) return true;
            idx = haystack.indexOf(word, idx + 1);
        }
        return false;
    }

    private static boolean containsAnyWord(String text, String[] words) {
        if (text == null || text.isEmpty()) return false;
        for (String w : words) {
            if (containsWholeWord(text, w)) return true;
        }
        return false;
    }

    /** Matches an underscore/camel/hyphen separated token inside an Android view resource ID. */
    private static boolean idHasToken(String id, String token) {
        if (id == null || id.isEmpty() || token == null || token.isEmpty()) return false;
        String spaced = id.replace('_', ' ').replace('-', ' ');
        return containsWholeWord(spaced, token.replace('_', ' ').replace('-', ' '));
    }

    private static boolean idHasAnyToken(String id, String[] tokens) {
        if (id == null || id.isEmpty()) return false;
        String spaced = id.replace('_', ' ').replace('-', ' ');
        for (String t : tokens) {
            if (containsWholeWord(spaced, t.replace('_', ' ').replace('-', ' '))) return true;
        }
        return false;
    }

    private static String resourceEntryName(AccessibilityNodeInfo node) {
        if (node == null) return "";
        String full = node.getViewIdResourceName();
        if (full == null || full.isEmpty()) return "";
        int slash = full.lastIndexOf('/');
        String entry = slash >= 0 && slash + 1 < full.length() ? full.substring(slash + 1) : full;
        return entry.toLowerCase(Locale.US);
    }

    private static String combinedLowerText(AccessibilityNodeInfo node) {
        if (node == null) return "";
        String t = lowerText(node.getText());
        String d = lowerText(node.getContentDescription());
        if (t.isEmpty()) return d;
        if (d.isEmpty()) return t;
        return t + " " + d;
    }

    private static String lowerText(CharSequence raw) {
        return raw == null ? "" : OfferEvidence.normalize(raw.toString()).toLowerCase(Locale.US);
    }

    private static boolean containsAny(String text, String[] words) {
        if (text == null || text.isEmpty()) return false;
        for (String w : words) {
            if (text.contains(w)) return true;
        }
        return false;
    }
}

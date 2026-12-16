package com.local.dasherfilter;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Bounded, single-approval accessibility helper for sending one user-approved customer delivery message directly
 * inside Dasher (locate customer chat across visible, scrolled, or multi-screen delivery UI -> enter exact approved
 * text -> tap Dasher's Send control). Never starts without an explicit tap on {@link MessagePromptCard}'s Send button,
 * never copies to clipboard as a fallback on send failure, never inspects password or input-type metadata, and aborts
 * immediately on any user touch, offer, account screen, or deadline.
 */
final class CustomerMessageSender {
    /** Total wall-time budget for one approved send attempt across scroll + multi-screen navigation. */
    static final long DEADLINE_MS = 15_000L;
    /** Poll interval while waiting for Dasher's chat screen, text box, or Send button to become ready. */
    static final long RECHECK_MS = 350L;
    /** Wait time with zero navigation or scroll progress before stopping cleanly. */
    static final long NO_CHAT_TIMEOUT_MS = 6_000L;
    /** Brief touch grace after tapping Send on our own overlay card so slow finger-up cannot self-cancel. */
    static final long TOUCH_GRACE_MS = 300L;
    /** Settle delay after a navigation tap before allowing the next navigation tap. */
    static final long NAV_SETTLE_MS = 700L;
    /** Settle delay after scrolling a delivery sheet before scanning or scrolling again. */
    static final long SCROLL_SETTLE_MS = 500L;
    /** Grace before stopping on transient null Dasher bounds during an in-app activity transition (Delivery -> Chat). */
    static final long LEFT_DASHER_GRACE_MS = 1_500L;
    /** Maximum distinct navigation taps allowed to reach chat (e.g. Tasks/Details -> Contact -> Message -> thread). */
    static final int MAX_NAV_TAPS = 4;
    /** Maximum downward scroll attempts on a single screen before trying multi-screen nav. */
    static final int MAX_SCROLLS_PER_SCREEN = 3;
    /** Maximum total scroll attempts across the entire send session. */
    static final int MAX_TOTAL_SCROLLS = 5;
    /** Maximum attempts to populate the chat input via ACTION_SET_TEXT. */
    static final int MAX_FILL_RETRIES = 2;

    /** Direct chat-opening button labels (rank 3 — highest priority). */
    private static final Set<String> CHAT_OPEN_DIRECT_EXACT = new HashSet<>(Arrays.asList(
            "message", "message customer", "chat", "chat with customer", "customer chat",
            "in app chat", "in-app chat", "in app messaging", "in-app messaging",
            "text", "text customer", "send message", "send a message", "send chat",
            "open chat", "chat icon", "message icon", "chat button", "message button",
            "chat bubble", "message bubble", "speech bubble", "new message",
            "messaging", "customer messaging", "start chat", "open conversation",
            "start conversation", "conversation", "conversations"));

    /** Contact sheet / Messages inbox labels (rank 2). */
    private static final Set<String> CHAT_OPEN_INDIRECT_EXACT = new HashSet<>(Arrays.asList(
            "messages", "customer messages", "open messages", "view messages", "inbox",
            "contact", "contact customer", "unread message", "unread messages",
            "call or message", "call or text", "call/message", "call/text",
            "message or call", "text or call", "communicate", "reach customer"));

    /** Safe multi-screen nav / sheet-expand controls that lead to customer contact options (rank 1). */
    private static final Set<String> CHAT_NAV_BRIDGE_EXACT = new HashSet<>(Arrays.asList(
            "order details", "view order", "view order details", "delivery details",
            "drop-off details", "dropoff details", "customer details", "customer info",
            "delivery info", "task details", "see details", "view details", "more details",
            "details", "order summary", "show details", "show more", "expand",
            "current dash", "current tasks", "tasks", "task list", "jump to task", "view tasks"));

    private static final Set<String> CHAT_SEND_EXACT = new HashSet<>(Arrays.asList(
            "send", "send message", "send text", "send chat", "send button",
            "send icon", "send reply", "post"));

    private static final String[] FORBIDDEN_CONTROL_WORDS = {
            "decline", "accept", "call", "dial", "unassign", "end dash", "end_dash",
            "cancel", "help", "support", "delete", "remove", "report", "safety",
            "directions", "navigate", "agent", "pause", "settings", "account", "earnings"
    };

    private static final String[] NON_SEND_ICON_WORDS = {
            "camera", "photo", "picture", "image", "gallery", "attach", "attachment", "clip",
            "mic", "microphone", "voice", "audio", "record", "emoji", "sticker", "gif",
            "more", "menu", "back", "close", "clear", "dismiss", "add", "plus",
            "location", "map"
    };

    private static final String[] NON_CHAT_ADJACENT_WORDS = {
            "directions", "navigate", "arrived", "complete", "confirm", "pickup", "pick up",
            "deliver", "delivery", "steps", "details", "instructions", "settings", "dash"
    };

    private static final String[] NON_BRIDGE_CONTEXT_WORDS = {
            "support", "help", "safety", "store", "merchant", "restaurant", "pay",
            "earnings", "dasher", "account", "settings", "arrived", "confirm", "complete",
            "verify", "pickup", "pick up", "take photo", "checkout", "shopping", "receipt"
    };

    private static final String[] NON_CHAT_INPUT_HINTS = {
            "search", "address", "promo", "coupon", "tip", "amount", "subtotal", "price",
            "quantity", "code", "zip", "unit", "apt", "gate", "instructions"
    };

    private static final String[] CHAT_COMPOSER_HINTS = {
            "message", "chat", "reply", "composer", "type a", "write a", "send a", "text"
    };

    private static final String[] NON_BUTTON_ID_TOKENS = {
            "container", "list", "recycler", "root", "toolbar", "header", "badge", "count",
            "title", "subtitle", "preview", "body", "timestamp", "bubble", "banner",
            "snackbar", "toast", "input", "edit", "composer", "send", "status", "error",
            "layout", "wrapper", "divider", "spacer", "scroll", "textview", "label"
    };

    private static final String[] NON_CUSTOMER_THREAD_WORDS = {
            "doordash", "dasher", "merchant", "store", "restaurant", "automated",
            "system", "messages", "inbox", "no messages", "chats",
            "arrived", "confirm", "complete", "verify", "pickup", "pick up",
            "take photo", "start shopping", "proceed", "checkout"
    };

    private CustomerMessageSender() {}

    /** One in-flight, explicitly user-approved send attempt (scanner thread only). */
    static final class Session {
        final CustomerMessages.Stage stage;
        final String text;
        final String customerFirstName;
        final long beganAt;
        final long deadlineAt;
        final Set<String> tappedNavKeys = new HashSet<>();
        int navTaps;
        long lastNavTapAt = -1;
        int scrollsOnScreen;
        int totalScrolls;
        long lastScrollAt = -1;
        boolean scrollExhausted;
        long dasherAbsentSince = -1;
        boolean focusedInput;
        boolean filledText;
        int fillRetries;
        boolean tappedSend;

        Session(CustomerMessages.Stage stage, String text, String customerFirstName, long beganAt) {
            this.stage = stage;
            this.text = text;
            this.customerFirstName = customerFirstName == null ? "" : customerFirstName.trim();
            this.beganAt = beganAt;
            this.deadlineAt = beganAt + DEADLINE_MS;
        }

        boolean expired(long now) {
            return now >= deadlineAt;
        }
    }

    /**
     * Ranks how strongly a label identifies Dasher's chat-opening or multi-screen bridge control:
     * {@code 3} direct chat/message button, {@code 2} Contact/Messages sheet or inbox, {@code 1} safe multi-screen
     * detail/task/expand bridge control, {@code 0} none.
     */
    static int chatOpenRank(String raw) {
        if (raw == null) return 0;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 64) return 0;
        String primary = norm;
        int sep = primary.indexOf(',');
        if (sep > 0) primary = primary.substring(0, sep).trim();
        int bullet = primary.indexOf('•');
        if (bullet > 0) primary = primary.substring(0, bullet).trim();
        // Combined Contact sheet labels ("Call or message" / "Call or text") are valid rank-2 triggers.
        if (CHAT_OPEN_INDIRECT_EXACT.contains(norm) || CHAT_OPEN_INDIRECT_EXACT.contains(primary)) {
            if (!containsAny(norm, new String[]{"support", "help", "store", "merchant", "restaurant", "agent"})) {
                return 2;
            }
        }
        if (containsAny(norm, FORBIDDEN_CONTROL_WORDS)) return 0;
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
        if (primary.startsWith("contact ")) {
            String rest = primary.substring("contact ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 2;
        }
        if (norm.contains("unread message") || norm.contains("new message")
                || norm.contains("customer chat") || norm.contains("in-app chat")
                || norm.contains("in app chat")) {
            return 3;
        }
        if ((CHAT_NAV_BRIDGE_EXACT.contains(norm) || CHAT_NAV_BRIDGE_EXACT.contains(primary))
                && !containsAny(norm, NON_BRIDGE_CONTEXT_WORDS)) {
            return 1;
        }
        return 0;
    }

    static boolean isChatOpenLabel(String raw) {
        return chatOpenRank(raw) >= 2;
    }

    /** Ranks a node by its Android resource ID when its chat or bridge icon has no text or contentDescription. */
    static int chatOpenNodeRank(AccessibilityNodeInfo node) {
        if (node == null || !node.isEnabled()) return 0;
        String id = resourceEntryName(node);
        if (id.isEmpty()) return 0;
        if (containsAny(id, FORBIDDEN_CONTROL_WORDS) || containsAny(id, NON_SEND_ICON_WORDS)
                || containsAny(id, NON_BUTTON_ID_TOKENS)) {
            return 0;
        }
        String label = combinedLowerText(node);
        if (containsAny(label, FORBIDDEN_CONTROL_WORDS) || containsAny(label, NON_SEND_ICON_WORDS)) return 0;
        if (id.contains("chat") || id.contains("message") || id.contains("messaging")
                || id.contains("conversation")
                || id.startsWith("msg_") || id.endsWith("_msg") || id.contains("_msg_")
                || id.equals("msg") || id.contains("text_customer")) {
            return 3;
        }
        if (id.contains("contact") || id.contains("inbox")) return 2;
        if (!containsAny(id, NON_BRIDGE_CONTEXT_WORDS) && (id.contains("order_detail")
                || id.contains("delivery_detail") || id.contains("customer_detail")
                || id.contains("task_list") || id.contains("current_dash")
                || id.contains("jump_to_task") || id.contains("expand_sheet")
                || id.contains("bottom_sheet_handle") || id.contains("drag_handle"))) {
            return 1;
        }
        return 0;
    }

    /**
     * Whether {@code raw} is Dasher's customer Call icon/button (NOT store/support call), used solely as a geometric
     * anchor to locate an unlabeled Jetpack Compose chat bubble icon sitting immediately beside it on the customer row.
     */
    static boolean isCustomerCallAnchorLabel(String raw, String customerFirstName) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 42) return false;
        if (norm.contains("support") || norm.contains("store") || norm.contains("merchant")
                || norm.contains("restaurant") || norm.contains("help") || norm.contains("dasher")
                || norm.contains("safety") || norm.contains("message") || norm.contains("text")) {
            return false;
        }
        if (norm.equals("call") || norm.equals("call customer") || norm.equals("call icon")
                || norm.equals("call button") || norm.equals("phone") || norm.equals("phone customer")
                || norm.equals("phone icon") || norm.equals("phone button") || norm.equals("telephone")) {
            return true;
        }
        if (customerFirstName != null && customerFirstName.trim().length() >= 2) {
            String first = OfferControls.normalize(customerFirstName);
            if (!first.isEmpty() && (norm.equals("call " + first) || norm.startsWith("call " + first + " ")
                    || norm.equals("phone " + first) || norm.startsWith("phone " + first + " "))) {
                return true;
            }
        }
        return false;
    }

    /** Identifies a customer Call icon button by resource ID when it carries no text or contentDescription. */
    static boolean isCustomerCallAnchorNode(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled()) return false;
        String id = resourceEntryName(node);
        if (id.isEmpty()) return false;
        if (id.contains("support") || id.contains("store") || id.contains("merchant")
                || id.contains("restaurant") || id.contains("help") || id.contains("safety")
                || containsAny(id, NON_BUTTON_ID_TOKENS)) {
            return false;
        }
        String label = combinedLowerText(node);
        if (label.contains("support") || label.contains("store") || label.contains("merchant")
                || label.contains("help") || label.contains("safety")) {
            return false;
        }
        return id.equals("call") || id.contains("call_") || id.contains("_call")
                || id.equals("phone") || id.contains("phone_") || id.contains("_phone");
    }

    /**
     * Safe fallback for an unlabeled Jetpack Compose chat icon or pill button sitting side-by-side with the customer
     * Call button on Dasher's delivery card (same horizontal row, zero forbidden/non-chat words).
     */
    static boolean isAdjacentToCallChatCandidate(AccessibilityNodeInfo node, Rect callBounds) {
        if (node == null || callBounds == null || callBounds.isEmpty()) return false;
        if (!node.isVisibleToUser() || !node.isEnabled() || hasSetTextAction(node)) return false;
        boolean clickable = node.isClickable()
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
        if (!clickable) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        if (containsAny(label, FORBIDDEN_CONTROL_WORDS) || containsAny(label, NON_SEND_ICON_WORDS)
                || containsAny(label, NON_CHAT_ADJACENT_WORDS)) {
            return false;
        }
        if (containsAny(id, FORBIDDEN_CONTROL_WORDS) || containsAny(id, NON_SEND_ICON_WORDS)
                || containsAny(id, NON_CHAT_ADJACENT_WORDS)) {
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
     * or delivery card. Strictly excludes DoorDash Support, merchants, and every action/forbidden control.
     */
    static boolean isCustomerThreadLabel(String raw, String customerFirstName) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 64) return false;
        if (containsAny(norm, FORBIDDEN_CONTROL_WORDS) || containsAny(norm, NON_CUSTOMER_THREAD_WORDS)) return false;
        if (customerFirstName != null && customerFirstName.trim().length() >= 2) {
            String first = OfferControls.normalize(customerFirstName);
            if (!first.isEmpty() && containsWholeWord(norm, first)) return true;
        }
        return norm.equals("customer") || norm.startsWith("customer ") || norm.endsWith(" customer");
    }

    /** Whether a visible non-map Dasher container can be scrolled forward to reveal below-the-fold contact controls. */
    static boolean isScrollableSheetCandidate(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || hasSetTextAction(node)) return false;
        boolean canScrollForward = node.isScrollable()
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        if (!canScrollForward) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        return !bounds.isEmpty() && bounds.height() >= 250 && bounds.width() >= 250;
    }

    static boolean isChatSendLabel(String raw) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 36 || containsAny(norm, FORBIDDEN_CONTROL_WORDS)
                || containsAny(norm, NON_SEND_ICON_WORDS)) {
            return false;
        }
        if (CHAT_SEND_EXACT.contains(norm)) return true;
        return norm.startsWith("send message") || norm.startsWith("send chat") || norm.startsWith("send reply");
    }

    /** Matches a chat Send icon button by resource ID when it has no accessibility label. */
    static boolean isChatSendNode(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled()) return false;
        String id = resourceEntryName(node);
        if (id.isEmpty()) return false;
        if (containsAny(id, FORBIDDEN_CONTROL_WORDS) || containsAny(id, NON_SEND_ICON_WORDS)) return false;
        if (id.contains("resend") || id.contains("sending") || id.contains("sent")) return false;
        String label = combinedLowerText(node);
        if (containsAny(label, FORBIDDEN_CONTROL_WORDS) || containsAny(label, NON_SEND_ICON_WORDS)) return false;
        return id.equals("send") || id.contains("send_button") || id.contains("btn_send")
                || id.contains("send_btn") || id.contains("sendbutton") || id.contains("iv_send")
                || id.contains("send_icon") || id.contains("chat_send") || id.contains("message_send")
                || id.contains("composer_send");
    }

    /**
     * Last-resort safe matcher for an unlabeled (or "send..."-labeled) Compose Send arrow icon sitting immediately to
     * the right of a confirmed, populated chat input box on the exact same row.
     */
    static boolean isAdjacentSendCandidate(AccessibilityNodeInfo node, Rect inputBounds) {
        if (node == null || inputBounds == null || inputBounds.isEmpty()) return false;
        if (!node.isVisibleToUser() || !node.isEnabled() || hasSetTextAction(node)) return false;
        boolean clickable = node.isClickable()
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
        if (!clickable) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        if (containsAny(label, FORBIDDEN_CONTROL_WORDS) || containsAny(label, NON_SEND_ICON_WORDS)) return false;
        if (containsAny(id, FORBIDDEN_CONTROL_WORDS) || containsAny(id, NON_SEND_ICON_WORDS)) return false;
        if (!label.isEmpty() && !isChatSendLabel(label) && !label.startsWith("send")) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.isEmpty()) return false;
        int w = bounds.width();
        int h = bounds.height();
        if (w <= 0 || h <= 0 || w > 280 || h > 280) return false;
        boolean verticallyAligned = bounds.bottom > inputBounds.top && bounds.top < inputBounds.bottom;
        boolean toRight = bounds.left >= inputBounds.right - 24 && bounds.centerX() > inputBounds.centerX();
        return verticallyAligned && toRight;
    }

    /**
     * Recognizes Dasher's chat message box without inspecting password or InputType metadata.
     * Screen-level account/offer exclusion plus positive chat-composer verification in {@link OfferFilterService}
     * ensure only Dasher's customer chat box is ever populated.
     */
    static boolean isChatInput(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled()) {
            return false;
        }
        if (!hasSetTextAction(node) && !isEditTextClass(node)) {
            return false;
        }
        String label = combinedLowerText(node);
        String viewId = resourceEntryName(node);
        if (containsAny(label, NON_CHAT_INPUT_HINTS) || containsAny(viewId, NON_CHAT_INPUT_HINTS)) {
            return false;
        }
        return true;
    }

    /** Whether {@code node}'s visible text, contentDescription, or resource ID positively identifies a chat composer. */
    static boolean looksLikeChatComposer(AccessibilityNodeInfo node) {
        if (node == null) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        return containsAny(label, CHAT_COMPOSER_HINTS) || containsAny(id, CHAT_COMPOSER_HINTS);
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

    /** Stable non-PII key for deduplicating navigation taps across multi-screen chat open. */
    static String navKey(AccessibilityNodeInfo node, String label) {
        String norm = label == null ? "" : OfferControls.normalize(label);
        if (!norm.isEmpty()) return "lbl:" + norm;
        String id = resourceEntryName(node);
        return id.isEmpty() ? "node" : "id:" + id;
    }

    /** Used only when the user explicitly taps the Copy button (never as a fallback on Send). */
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

    private static boolean hasSetTextAction(AccessibilityNodeInfo node) {
        for (AccessibilityNodeInfo.AccessibilityAction action : node.getActionList()) {
            if (action.getId() == AccessibilityNodeInfo.ACTION_SET_TEXT) return true;
        }
        return false;
    }

    private static boolean isEditTextClass(AccessibilityNodeInfo node) {
        CharSequence cls = node.getClassName();
        return cls != null && cls.toString().toLowerCase(Locale.US).contains("edittext");
    }

    private static boolean isSafeRecipientSuffix(String rest) {
        return !rest.isEmpty() && !rest.contains("sent") && !rest.contains("failed")
                && !rest.contains("error") && !rest.contains("delivered")
                && !rest.contains("typing") && !rest.contains("received")
                && !rest.contains("support") && !rest.contains("doordash")
                && !rest.contains("help") && !rest.contains("dasher");
    }

    private static boolean containsWholeWord(String haystack, String word) {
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

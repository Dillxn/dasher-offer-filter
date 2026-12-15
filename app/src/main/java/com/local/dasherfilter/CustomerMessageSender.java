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
 * Bounded, user-approved helper for customer delivery messages: copies the exact approved message to the clipboard
 * and optionally opens Dasher's customer chat screen using a standard accessibility click. Never injects text into
 * other apps, never inspects input fields, and aborts immediately on any user touch, incoming offer, or deadline.
 */
final class CustomerMessageSender {
    /** Total wall-time budget for opening Dasher's chat screen after copying the approved message. */
    static final long DEADLINE_MS = 4_000L;
    /** Poll interval while waiting for Dasher's chat button or inbox row to appear. */
    static final long RECHECK_MS = 350L;
    /** Brief touch grace after tapping Copy & chat on our own overlay card so slow finger-up cannot self-cancel. */
    static final long TOUCH_GRACE_MS = 300L;
    /** Settle delay after an indirect tap (Contact / Messages) before selecting the customer row. */
    static final long NAV_SETTLE_MS = 700L;
    /** Grace before stopping on transient null Dasher bounds during an in-app activity transition. */
    static final long LEFT_DASHER_GRACE_MS = 1_200L;
    /** Maximum distinct navigation taps allowed to open chat (1 for direct chat, 2 for Contact/Messages -> customer). */
    static final int MAX_NAV_TAPS = 2;

    /** Direct chat-opening button labels (highest priority). */
    private static final Set<String> CHAT_OPEN_DIRECT_EXACT = new HashSet<>(Arrays.asList(
            "message", "message customer", "chat", "chat with customer", "customer chat",
            "in app chat", "in-app chat", "text", "text customer", "send message",
            "send a message", "open chat", "chat icon", "message icon", "chat button",
            "message button", "new message", "messaging", "start chat", "open conversation"));

    /** Secondary chat-opening labels that may open a sheet or inbox first. */
    private static final Set<String> CHAT_OPEN_INDIRECT_EXACT = new HashSet<>(Arrays.asList(
            "messages", "open messages", "view messages", "contact", "contact customer",
            "unread message", "unread messages"));

    private static final String[] FORBIDDEN_CONTROL_WORDS = {
            "decline", "accept", "call", "dial", "unassign", "end dash", "end_dash",
            "cancel", "help", "support", "delete", "remove", "report", "safety",
            "directions", "navigate", "agent"
    };

    private static final String[] NON_CHAT_ICON_WORDS = {
            "camera", "photo", "picture", "image", "gallery", "attach", "attachment", "clip",
            "mic", "microphone", "voice", "audio", "record", "emoji", "sticker", "gif",
            "more", "menu", "back", "close", "clear", "dismiss", "add", "plus",
            "location", "map"
    };

    private static final String[] CHAT_OPEN_ID_TOKENS = {
            "chat_button", "chat_btn", "btn_chat", "iv_chat", "chat_icon", "in_app_chat",
            "customer_chat", "message_button", "message_btn", "btn_message", "iv_message",
            "message_icon", "msg_button", "msg_btn", "text_customer", "messaging_button",
            "open_chat", "start_chat"
    };

    private static final String[] NON_BUTTON_ID_TOKENS = {
            "container", "list", "recycler", "root", "toolbar", "header", "badge", "count",
            "title", "subtitle", "preview", "body", "timestamp", "bubble", "banner",
            "snackbar", "toast", "input", "edit", "composer", "send", "status", "error"
    };

    private static final String[] NON_CUSTOMER_THREAD_WORDS = {
            "doordash", "dasher", "merchant", "store", "restaurant", "automated",
            "system", "messages", "inbox", "no messages", "chats"
    };

    private CustomerMessageSender() {}

    /** One in-flight, user-approved open-chat session (message is already copied to clipboard). */
    static final class Session {
        final CustomerMessages.Stage stage;
        final String customerFirstName;
        final long beganAt;
        final long deadlineAt;
        int navTaps;
        int lastNavRank;
        long lastNavTapAt = -1;
        String lastNavKey = "";
        long dasherAbsentSince = -1;

        Session(CustomerMessages.Stage stage, String customerFirstName, long beganAt) {
            this.stage = stage;
            this.customerFirstName = customerFirstName == null ? "" : customerFirstName.trim();
            this.beganAt = beganAt;
            this.deadlineAt = beganAt + DEADLINE_MS;
        }

        boolean expired(long now) {
            return now >= deadlineAt;
        }
    }

    /**
     * Ranks how strongly a label identifies Dasher's chat-opening control:
     * {@code 2} for a direct chat/message button, {@code 1} for an indirect Contact/Messages button, {@code 0} none.
     */
    static int chatOpenRank(String raw) {
        if (raw == null) return 0;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 48 || containsAny(norm, FORBIDDEN_CONTROL_WORDS)) return 0;
        if (CHAT_OPEN_DIRECT_EXACT.contains(norm)) return 2;
        if (CHAT_OPEN_INDIRECT_EXACT.contains(norm)) return 1;
        if (norm.startsWith("message ")) {
            String rest = norm.substring("message ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 2;
        }
        if (norm.startsWith("chat with ")) {
            String rest = norm.substring("chat with ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 2;
        }
        if (norm.startsWith("text ")) {
            String rest = norm.substring("text ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 2;
        }
        if (norm.startsWith("open chat")) {
            String rest = norm.substring("open chat".length()).trim();
            if (rest.isEmpty() || isSafeRecipientSuffix(rest)) return 2;
        }
        if (norm.startsWith("send message to ")) {
            String rest = norm.substring("send message to ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 2;
        }
        if (norm.startsWith("contact ")) {
            String rest = norm.substring("contact ".length()).trim();
            if (isSafeRecipientSuffix(rest)) return 1;
        }
        if (norm.contains("unread message")) {
            return 2;
        }
        return 0;
    }

    static boolean isChatOpenLabel(String raw) {
        return chatOpenRank(raw) > 0;
    }

    /** Ranks a node by its Android resource ID when its chat icon has no text or contentDescription. */
    static int chatOpenNodeRank(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled()) return 0;
        String id = resourceEntryName(node);
        if (id.isEmpty()) return 0;
        if (containsAny(id, FORBIDDEN_CONTROL_WORDS) || containsAny(id, NON_CHAT_ICON_WORDS)
                || containsAny(id, NON_BUTTON_ID_TOKENS)) {
            return 0;
        }
        String label = combinedLowerText(node);
        if (containsAny(label, FORBIDDEN_CONTROL_WORDS) || containsAny(label, NON_CHAT_ICON_WORDS)) return 0;
        for (String token : CHAT_OPEN_ID_TOKENS) {
            if (id.contains(token)) return 2;
        }
        if (id.equals("chat") || id.equals("message") || id.equals("messages")) return 2;
        if (id.contains("contact_customer") || id.equals("contact_button") || id.equals("btn_contact")) return 1;
        return 0;
    }

    /**
     * Whether {@code raw} is Dasher's customer Call icon/button (NOT store/support call), used solely as a geometric
     * anchor to locate an unlabeled Jetpack Compose chat bubble icon sitting immediately beside it on the customer row.
     */
    static boolean isCustomerCallAnchorLabel(String raw, String customerFirstName) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || norm.length() > 36) return false;
        if (norm.contains("support") || norm.contains("store") || norm.contains("merchant")
                || norm.contains("restaurant") || norm.contains("help") || norm.contains("dasher")) {
            return false;
        }
        if (norm.equals("call") || norm.equals("call customer")) return true;
        if (customerFirstName != null && customerFirstName.trim().length() >= 2) {
            String first = OfferControls.normalize(customerFirstName);
            if (!first.isEmpty() && (norm.equals("call " + first) || norm.startsWith("call " + first + " "))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Safe fallback for an unlabeled Jetpack Compose chat icon sitting side-by-side with the customer Call button on
     * Dasher's delivery card (same horizontal row, small circular icon size, zero forbidden/non-chat words).
     */
    static boolean isAdjacentToCallChatCandidate(AccessibilityNodeInfo node, Rect callBounds) {
        if (node == null || callBounds == null || callBounds.isEmpty()) return false;
        if (!node.isVisibleToUser() || !node.isEnabled()) return false;
        boolean clickable = node.isClickable()
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
        if (!clickable) return false;
        String label = combinedLowerText(node);
        String id = resourceEntryName(node);
        if (containsAny(label, FORBIDDEN_CONTROL_WORDS) || containsAny(label, NON_CHAT_ICON_WORDS)) return false;
        if (containsAny(id, FORBIDDEN_CONTROL_WORDS) || containsAny(id, NON_CHAT_ICON_WORDS)) return false;
        if (!label.isEmpty() && !isChatOpenLabel(label)) return false;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.isEmpty() || bounds.equals(callBounds)) return false;
        int w = bounds.width();
        int h = bounds.height();
        if (w <= 0 || h <= 0 || w > 220 || h > 220) return false;
        boolean sameRow = bounds.bottom > callBounds.top && bounds.top < callBounds.bottom;
        int horizGap = bounds.right <= callBounds.left ? callBounds.left - bounds.right
                : bounds.left >= callBounds.right ? bounds.left - callBounds.right : 0;
        return sameRow && horizGap <= 240 && Math.abs(bounds.centerX() - callBounds.centerX()) >= 24;
    }

    /**
     * Matches a customer conversation row inside Dasher's Messages inbox (used only after tapping Messages).
     * Never matches DoorDash Support, merchant threads, or any forbidden control.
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

    /** Stable non-PII key for deduplicating navigation taps across a 2-step chat open. */
    static String navKey(AccessibilityNodeInfo node, String label) {
        String norm = label == null ? "" : OfferControls.normalize(label);
        if (!norm.isEmpty()) return "lbl:" + norm;
        String id = resourceEntryName(node);
        return id.isEmpty() ? "node" : "id:" + id;
    }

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

    private static String lowerText(CharSequence value) {
        return value == null ? "" : value.toString().toLowerCase(Locale.US);
    }

    private static boolean containsAny(String haystack, String[] needles) {
        if (haystack == null || haystack.isEmpty()) return false;
        for (String needle : needles) {
            if (haystack.contains(needle)) return true;
        }
        return false;
    }
}

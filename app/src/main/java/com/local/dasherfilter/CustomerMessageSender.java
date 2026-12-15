package com.local.dasherfilter;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Bounded, single-approval accessibility helper for sending one user-approved customer delivery message inside Dasher.
 * Never starts without an explicit tap on {@link MessagePromptCard}'s Send button, aborts immediately on any user
 * touch, offer, account screen, or deadline, and falls back to copying the exact approved text to the clipboard if
 * Dasher's chat uses an external SMS app or unrecognized controls.
 */
final class CustomerMessageSender {
    /** Total wall-time budget for one approved send attempt before falling back to clipboard. */
    static final long DEADLINE_MS = 8_000L;
    /** Poll interval while waiting for Dasher's chat screen or Send button to become ready. */
    static final long RECHECK_MS = 350L;

    private static final Set<String> CHAT_OPEN_EXACT = new HashSet<>(Arrays.asList(
            "message", "message customer", "chat", "chat with customer",
            "text customer", "send message", "open chat", "contact customer"));
    private static final Set<String> CHAT_SEND_EXACT = new HashSet<>(Arrays.asList(
            "send", "send message", "send text"));
    private static final String[] FORBIDDEN_CONTROL_WORDS = {
            "decline", "accept", "call", "unassign", "end dash", "cancel", "help", "support",
            "delete", "remove", "report", "safety", "emergency", "911"
    };
    private static final String[] NON_CHAT_INPUT_HINTS = {
            "search", "address", "promo", "coupon", "pin", "code", "card", "cvv", "password", "email", "phone"
    };

    private CustomerMessageSender() {}

    /** One in-flight, explicitly user-approved send attempt (scanner thread only). */
    static final class Session {
        final CustomerMessages.Stage stage;
        final String text;
        final long beganAt;
        final long deadlineAt;
        boolean openedChat;
        boolean filledText;
        boolean tappedSend;

        Session(CustomerMessages.Stage stage, String text, long beganAt) {
            this.stage = stage;
            this.text = text;
            this.beganAt = beganAt;
            this.deadlineAt = beganAt + DEADLINE_MS;
        }

        boolean expired(long now) {
            return now >= deadlineAt;
        }
    }

    static boolean isChatOpenLabel(String raw) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || containsAny(norm, FORBIDDEN_CONTROL_WORDS)) return false;
        if (CHAT_OPEN_EXACT.contains(norm)) return true;
        if (norm.startsWith("message ") && norm.length() <= 28) {
            String rest = norm.substring("message ".length()).trim();
            return !rest.isEmpty() && !rest.contains("sent") && !rest.contains("failed")
                    && !rest.contains("error") && !rest.contains("delivered");
        }
        return false;
    }

    static boolean isChatSendLabel(String raw) {
        if (raw == null) return false;
        String norm = OfferControls.normalize(raw);
        if (norm.isEmpty() || containsAny(norm, FORBIDDEN_CONTROL_WORDS)) return false;
        return CHAT_SEND_EXACT.contains(norm);
    }

    static boolean isChatInput(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser() || !node.isEnabled() || !node.isEditable() || node.isPassword()) {
            return false;
        }
        boolean canSetText = false;
        for (AccessibilityNodeInfo.AccessibilityAction action : node.getActionList()) {
            if (action.getId() == AccessibilityNodeInfo.ACTION_SET_TEXT) {
                canSetText = true;
                break;
            }
        }
        if (!canSetText) {
            CharSequence cls = node.getClassName();
            if (cls == null || !cls.toString().toLowerCase(Locale.US).contains("edittext")) return false;
        }
        String hint = lowerText(node.getHintText());
        String desc = lowerText(node.getContentDescription());
        String viewId = lowerText(node.getViewIdResourceName());
        if (containsAny(hint, NON_CHAT_INPUT_HINTS) || containsAny(desc, NON_CHAT_INPUT_HINTS)
                || containsAny(viewId, NON_CHAT_INPUT_HINTS)) {
            return false;
        }
        return true;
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

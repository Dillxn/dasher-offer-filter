package com.local.dasherfilter;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.Locale;

/**
 * Dasher's own chat control, learned from the user's tap (0.6.89). The owner, 18 December 2026, on 0.6.88: "it *still*
 * is failing the chat navigation flow. it looks in places but doesn't find the chat button." His dash summary showed
 * the automatic send giving up at its deadline after Tasks and a sheet, while his own tap on the delivery screen had
 * opened Dasher's chat (CustomDDChatHolderActivity) at once.
 *
 * <p>When the user taps a control of Dasher's during a delivery and Dasher's chat window opens within {@link
 * #OPEN_WITHIN_MS}, that control's view id (Dasher's code name for it, such as {@code
 * com.doordash.driverapp:id/chat_button}; never a label, a name or anything of the customer's) is saved on the phone. A
 * send then ranks a control with that id above every word-matched one. The chat it opens is still checked by its own
 * title before anything is pasted (0.6.85): learning a control never decides whose chat it is.
 *
 * <p>Dasher's chat window is told by its class name having "chat" in it; while it is in front a message box counts as
 * a chat composer.
 */
final class ChatControlMemory {
    static final long OPEN_WITHIN_MS = 3_000L;
    private static final String PREFS = "chat_control";
    private static final String KEY_ID = "view_id";

    private static volatile String learnedId = "";
    private static volatile boolean loaded;

    /** Main thread: the user's last tap on Dasher during a delivery, waiting for a chat window. */
    private String pendingId = "";
    private String pendingClass = "";
    private long pendingAt = -1;

    private ChatControlMemory() {
    }

    static final ChatControlMemory INSTANCE = new ChatControlMemory();

    static void load(Context context) {
        if (loaded) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            learnedId = sane(prefs.getString(KEY_ID, ""));
        } catch (RuntimeException unavailable) {
            learnedId = "";
        }
        loaded = true;
    }

    /** The learned control's view id, "" for none. */
    static String learnedId() {
        return learnedId;
    }

    /** Whether {@code shortClass} (an activity or window class of Dasher's, without its package) is its chat. */
    static boolean chatWindow(String shortClass) {
        return shortClass != null && shortClass.toLowerCase(Locale.US).contains("chat");
    }

    /** Whether {@code node} is the learned control. */
    static boolean matches(AccessibilityNodeInfo node) {
        String id = learnedId;
        if (id.isEmpty() || node == null) return false;
        CharSequence own = node.getViewIdResourceName();
        return own != null && id.contentEquals(own);
    }

    /** Main thread: the user tapped {@code source} on Dasher during a delivery. */
    void noteTap(AccessibilityNodeInfo source, long at) {
        String id = "";
        String kind = "";
        if (source != null) {
            try {
                CharSequence name = source.getViewIdResourceName();
                id = name == null ? "" : name.toString();
                CharSequence cls = source.getClassName();
                if (cls != null) kind = cls.toString().substring(cls.toString().lastIndexOf('.') + 1);
            } catch (RuntimeException gone) {
                id = "";
            }
        }
        pendingId = id;
        pendingClass = kind;
        pendingAt = at;
    }

    /**
     * Main thread: Dasher showed a window of class {@code shortClass}. Returns a fixed-words log line when a chat window
     * followed the user's tap, else null.
     */
    String noteWindow(Context context, String shortClass, long at) {
        if (pendingAt < 0 || !chatWindow(shortClass)) return null;
        long after = at - pendingAt;
        String id = pendingId;
        String kind = pendingClass;
        pendingAt = -1;
        if (after < 0 || after > OPEN_WITHIN_MS) return null;
        String clean = sane(id);
        if (clean.isEmpty()) {
            return "your tap opened Dasher's chat (" + shortClass + "), but its control (" + shape(kind)
                    + ") has no view id to learn" + (id.isEmpty() ? "" : " Offer Filter can use");
        }
        boolean same = clean.equals(learnedId);
        learnedId = clean;
        loaded = true;
        if (!same) {
            try {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ID, clean).apply();
            } catch (RuntimeException unavailable) {
                // Kept for this run of the service only.
            }
        }
        return (same ? "your tap opened Dasher's chat again by its learned control " : "learned Dasher's chat control from your tap: ")
                + entry(clean) + " (" + shape(kind) + ", chat opened in " + after + " ms)";
    }

    /** A view id worth keeping: Dasher's, and never one for calling, sending or the offer's own controls. */
    static String sane(String id) {
        if (id == null) return "";
        String trimmed = id.trim();
        if (trimmed.isEmpty() || trimmed.length() > 120) return "";
        if (!trimmed.startsWith("com.doordash.")) return "";
        String entry = entry(trimmed).toLowerCase(Locale.US);
        for (String word : new String[] {"call", "phone", "dial", "accept", "decline", "reject", "unassign",
                "cancel"}) {
            if (entry.contains(word)) return "";
        }
        // Named for a chat (0.7.21): your tap on Dasher's red button (primary_action_button, "Start pickup" there) just
        // as a chat the app had opened came up was learned as the chat control, and every later message tapped it. A
        // saved one like it is forgotten as it is loaded.
        for (String word : new String[] {"chat", "message", "messaging", "msg", "contact", "inbox", "sms"}) {
            if (entry.contains(word)) return trimmed;
        }
        return "";
    }

    /** The id's entry name, after its package's ":id/". */
    static String entry(String id) {
        if (id == null) return "";
        int slash = id.lastIndexOf('/');
        return slash >= 0 && slash + 1 < id.length() ? id.substring(slash + 1) : id;
    }

    private static String shape(String kind) {
        return kind == null || kind.isEmpty() ? "a control" : kind;
    }

    /** Clear history forgets it too. */
    static void clear(Context context) {
        learnedId = "";
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
        } catch (RuntimeException unavailable) {
            // Nothing kept to clear.
        }
    }
}

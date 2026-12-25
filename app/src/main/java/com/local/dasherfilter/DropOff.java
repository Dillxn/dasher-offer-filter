package com.local.dasherfilter;

import java.util.List;
import java.util.Locale;

/**
 * When a drop-off is over (0.7.63; the owner, 25 December 2026: "missed drop off message which should happen post drop
 * off"): Dasher's last page of it was read ({@link #finishing}), and Dasher then shows what comes after it ({@link
 * #over}). Neither alone says so. Pure: labels in, a verdict out.
 */
final class DropOff {
    private DropOff() {
    }

    private static String plain(String label) {
        return label == null ? "" : label.trim().toLowerCase(Locale.US).replaceAll("[.!\u2026]+$", "").trim();
    }

    /** The drop-off steps' last page: Complete delivery, or the photo taken in. Never the delivery's own screen. */
    static boolean finishing(List<String> labels) {
        if (labels == null) return false;
        boolean complete = false;
        boolean photo = false;
        boolean success = false;
        for (String label : labels) {
            String plain = plain(label);
            if (plain.equals("directions") || plain.equals("complete delivery steps") || plain.equals("retake")
                    || plain.contains("failed") || plain.contains("try again")) return false;
            complete |= plain.equals("complete delivery") || plain.equals("complete drop-off")
                    || plain.equals("complete dropoff");
            photo |= plain.equals("take photo");
            success |= plain.equals("success");
        }
        return complete || (photo && success);
    }

    /**
     * What Dasher shows once {@code name}'s delivery is completed: its wait for offers, the next customer's delivery, or
     * the next pickup. A screen still naming them, or naming no one, says nothing.
     */
    static boolean over(List<String> labels, String name) {
        if (labels == null || labels.isEmpty() || finishing(labels) || CustomerMessageSender.isChatOrInboxScreen(labels)) {
            return false;
        }
        java.util.Set<String> shown = CustomerMessages.customerNamesOn(labels);
        if (shown.contains(name.toLowerCase(Locale.US))) return false;
        if (OfferEvidence.isIdle(labels)) return true;
        return DasherScene.showsRoute(labels) && (!shown.isEmpty() || CustomerMessages.isPickupScreen(labels));
    }
}

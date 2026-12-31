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
            // Its own sheet after an order's drop-off steps (0.8.8; 31 December 2026, 04:27 UTC: no thank-you went).
            complete |= plain.equals("confirm to complete delivery") || plain.equals("complete delivery") || plain.equals("complete drop-off")
                    || plain.equals("complete dropoff");
            photo |= plain.equals("take photo");
            success |= plain.equals("success");
        }
        return complete || (photo && success);
    }

    /** Dasher's own button for an order given to the customer in person. */
    static boolean handedOver(String label) {
        return plain(label).equals("handed order to customer");
    }

    /**
     * An order handed over in person ends on neither page above (0.7.93; 29 December 2026, 19:27 UTC): Dasher's sheet asks
     * to confirm it, with Confirm, Cancel and one sentence. That sentence, or your tap on {@link #handedOver} just before,
     * says which sheet it is: a Confirm and Cancel alone could be any question.
     */
    static boolean handedSheet(List<String> labels, boolean justTapped) {
        if (labels == null) return false;
        boolean confirm = false;
        boolean cancel = false;
        boolean says = false;
        int others = 0;
        for (String label : labels) {
            String plain = plain(label);
            if (plain.isEmpty()) continue;
            if (plain.equals("confirm")) confirm = true;
            else if (plain.equals("cancel")) cancel = true;
            else {
                others++;
                says |= plain.startsWith("confirm you handed order");
            }
        }
        return confirm && cancel && (says || (justTapped && others <= 2));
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

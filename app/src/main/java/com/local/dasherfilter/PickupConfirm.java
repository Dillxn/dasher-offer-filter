package com.local.dasherfilter;

import java.util.List;
import java.util.Locale;

/**
 * Dasher's Confirm pickup once its receipt photo is accepted (0.7.50; the owner, 24 December 2026: "if the receipt photo
 * was already accepted then the pickup is confirmed by default, that tap is not consequential despite its shallow
 * appearance"). A tap is judged by what it does, not by its button's words: here Dasher has taken every step, and the
 * button only moves its screen on. Everything before it stays the owner's. Pure: labels and facts in, a verdict out.
 */
final class PickupConfirm {
    static final String LABEL = "confirm pickup";

    private PickupConfirm() {
    }

    private static String plain(String label) {
        return label == null ? "" : label.trim().toLowerCase(Locale.US).replaceAll("[.!\u2026]+$", "").trim();
    }

    static boolean isLabel(CharSequence label) {
        String plain = label == null ? "" : plain(label.toString());
        return plain.equals(LABEL) || plain.equals("confirm pick up") || plain.equals("confirm pick-up");
    }

    static boolean isContinue(CharSequence label) {
        return label != null && plain(label.toString()).equals("continue");
    }

    /**
     * The order's own screen as Dasher leaves it after Confirm pickup (0.7.51): its Continue, and no step still asked.
     * Never a drop-off's screen (Directions), nor a page that confirms, submits or cancels anything.
     */
    static boolean movesOn(List<String> labels) {
        if (labels == null || offers(labels)) return false;
        boolean own = false;
        boolean next = false;
        for (String label : labels) {
            String plain = plain(label);
            if (plain.equals("current dash")) own = true;
            if (isContinue(label)) next = true;
            if (plain.equals("directions") || plain.equals("pickup steps") || plain.equals("submit")
                    || plain.equals("retake") || plain.equals("cancel") || plain.equals("confirm") || plain.equals("done")
                    || plain.equals("retry") || plain.contains("try again") || plain.contains("verify")
                    || plain.contains("photo") || plain.contains("failed") || plain.contains("uploading")
                    || plain.contains("couldn't") || plain.contains("couldn\u2019t") || plain.endsWith("?")) return false;
        }
        return own && next;
    }

    /** Dasher asks for the receipt's photo on this screen, or shows the one taken. */
    static boolean asksReceiptPhoto(List<String> labels) {
        if (labels == null) return false;
        for (String label : labels) {
            String plain = plain(label);
            if (plain.length() <= 48 && plain.contains("receipt") && (plain.contains("photo") || plain.contains("picture")
                    || plain.startsWith("scan ") || plain.startsWith("take ") || plain.startsWith("add "))) return true;
        }
        return false;
    }

    /**
     * Your own tap that ends Dasher's item check (0.7.56; the owner, 24 December 2026, asked whether the app should tap
     * the Confirm pickup behind it: "probably"): the item pages' main button, saying Submit or Confirm pickup.
     */
    static boolean endsItemCheck(String viewId, CharSequence words) {
        return viewId != null && viewId.endsWith("btn_primary_action") && words != null
                && (plain(words.toString()).equals("submit") || isLabel(words));
    }

    static boolean stepsList(List<String> labels) {
        if (labels != null) for (String label : labels) if (plain(label).equals("pickup steps")) return true;
        return false;
    }

    /**
     * Dasher's list of pickup steps, or the order's own screen, with Confirm pickup on it. A photo named there (0.7.62)
     * bars it only while none was taken at this store: Dasher keeps "Take receipt photo" on the list once it is done.
     */
    static boolean afterItemCheck(List<String> labels, boolean photoTaken) {
        if (!screen(labels)) return false;
        if (!photoTaken) for (String label : labels) {
            String plain = plain(label);
            if (plain.contains("photo") || plain.contains("picture")) return false;
        }
        return true;
    }

    static boolean offers(List<String> labels) {
        if (labels != null) for (String label : labels) if (isLabel(label)) return true;
        return false;
    }

    /**
     * The order's own screen or its list of pickup steps, with Confirm pickup and nothing else still asked: never the
     * item checklist ("Confirm pickup" beside "Continue" or "Can't verify items"), the photo's own page, or an error.
     */
    static boolean screen(List<String> labels) {
        if (!offers(labels)) return false;
        boolean own = false;
        for (String label : labels) {
            String plain = plain(label);
            if (plain.equals("pickup steps") || plain.equals("current dash")) own = true;
            if (plain.equals("continue") || plain.equals("submit") || plain.equals("retake") || plain.equals("cancel")
                    || plain.equals("done") || plain.equals("retry") || plain.contains("try again")
                    || plain.contains("can't verify") || plain.contains("can\u2019t verify") || plain.contains("cannot verify")
                    || plain.contains("couldn't") || plain.contains("couldn\u2019t") || plain.contains("failed")
                    || plain.contains("uploading")) return false;
        }
        return own;
    }
}

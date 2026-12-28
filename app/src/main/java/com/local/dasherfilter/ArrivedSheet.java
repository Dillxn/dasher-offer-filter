package com.local.dasherfilter;

import java.util.List;
import java.util.Locale;

/**
 * The note Dasher lays over its screen right after Arrived at store (0.7.63; the owner, 25 December 2026: "superfluous
 * manual tap steps like arriving at store"): a line or two about the order and one button, Got it. That tap only closes
 * it. A sheet that asks, or offers anything else to choose, is the owner's. Pure: labels in, a verdict out.
 */
final class ArrivedSheet {
    private ArrivedSheet() {
    }

    private static String plain(CharSequence label) {
        return label == null ? "" : label.toString().trim().toLowerCase(Locale.US).replaceAll("[.!]+$", "").trim();
    }

    static boolean isGotIt(CharSequence label) {
        return plain(label).equals("got it");
    }

    private static final java.util.regex.Pattern SCORE =
            java.util.regex.Pattern.compile("\\bshopp(?:ing|er|er's)(?:\\s+\\p{L}+)?\\s+score\\b");

    static boolean isOk(CharSequence label) {
        String plain = plain(label);
        return plain.equals("ok") || plain.equals("okay") || plain.equals("got it");
    }

    /**
     * Dasher's drawer with your shopping score on a shop order (0.7.83; the owner: "a 'this is your shopping score' drawer
     * with an 'ok' button that can be automated"). It says so, and has an OK that only closes it.
     */
    static boolean showsScore(List<String> labels) {
        if (labels == null) return false;
        boolean score = false;
        boolean ok = false;
        for (String label : labels) {
            ok |= isOk(label);
            score |= SCORE.matcher(plain(label)).find();
        }
        return score && ok;
    }

    /** A page with an OK this class does not know: its words, masked, go in the report. */
    static boolean unknownOk(List<String> labels) {
        if (labels == null || shows(labels) || showsScore(labels)) return false;
        for (String label : labels) if (isOk(label)) return true;
        return false;
    }

    static boolean shows(List<String> labels) {
        if (labels == null || labels.size() > 8) return false;
        int gotIt = 0;
        for (String label : labels) {
            String plain = plain(label);
            if (isGotIt(label)) gotIt++;
            if (plain.endsWith("?")) return false;
            // Only as a button: "Confirm with the store" is the note's own advice.
            if (plain.split(" +").length > 3) continue;
            if (plain.startsWith("accept") || plain.startsWith("decline")
                    || plain.startsWith("unassign") || plain.startsWith("cancel") || plain.startsWith("report")
                    || plain.startsWith("no ") || plain.startsWith("not ") || plain.startsWith("confirm") || plain.startsWith("continue") || plain.startsWith("submit")) return false;
        }
        return gotIt >= 1;
    }
}

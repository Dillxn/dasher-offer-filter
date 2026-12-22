package com.local.dasherfilter;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a screen you open before the store is made of, for the report (0.7.27; the owner, of the customer's name Dasher
 * hides until pickup: "one area is in the cog wheel button", "id rather you solve this question via logs"). Dasher's
 * own words from {@link #WORDS} only; every other word is an X, a number is #, and a label that names a customer says
 * only that it does. Never a name, an address or a customer's words.
 */
final class NameTrail {
    private static final int MAX_LABELS = 30;
    private static final int MAX_CHARS = 600;
    private static final Pattern PIECE = Pattern.compile("[\\p{L}\\p{M}'’]+|\\p{N}+|[^\\p{L}\\p{M}\\p{N}\\s]");
    private static final Set<String> WORDS = new HashSet<>(Arrays.asList(("order orders for customer deliver delivery "
            + "to from pickup pick up drop off dropoff settings help chat call text message messages details detail "
            + "items item view all dash end pause resume navigate navigation directions get contact support safety "
            + "instructions name your you unassign this arrived at store done close back by and the of with receipt "
            + "timeline current next task tasks issue report open more menu info information edit cancel share "
            + "location map route confirm continue start number account language sound sounds").split(" ")));

    private NameTrail() {
    }

    /** One label's shape: "Order for [customer]", "X X #". */
    static String shape(String label) {
        if (label == null) return "";
        if (!CustomerMessages.personRowName(label).isEmpty()) return "[customer]";
        StringBuilder out = new StringBuilder();
        Matcher pieces = PIECE.matcher(label);
        String last = "";
        while (pieces.find()) {
            String piece = pieces.group();
            String word = piece.toLowerCase(Locale.US);
            String kept = WORDS.contains(word) ? word : Character.isLetter(piece.codePointAt(0)) ? "X"
                    : Character.isDigit(piece.codePointAt(0)) ? "#" : ",.:•·-/()".contains(piece) ? piece : "";
            if (kept.isEmpty() || (kept.equals(last) && !WORDS.contains(word))) continue;
            if (out.length() > 0) out.append(' ');
            out.append(kept);
            last = kept;
            if (out.length() > 60) break;
        }
        boolean named = !CustomerMessages.customerNamesOn(java.util.Collections.singletonList(label)).isEmpty();
        return named ? out + " (names a customer)" : out.toString();
    }

    /** A screen's labels in their order, each by its shape. */
    static String shape(List<String> labels) {
        StringBuilder out = new StringBuilder();
        int shown = 0;
        for (String label : labels) {
            String one = shape(label);
            if (one.isEmpty()) continue;
            if (shown == MAX_LABELS || out.length() + one.length() > MAX_CHARS) {
                out.append(" | …");
                break;
            }
            if (shown++ > 0) out.append(" | ");
            out.append(one);
        }
        return out.toString();
    }
}

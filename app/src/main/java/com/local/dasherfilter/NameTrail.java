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

    /** Dasher's own words on its pickup and drop-off steps (0.7.36), only for {@link #steps}. */
    private static final Set<String> STEP_WORDS = new HashSet<>(Arrays.asList(("got it ok okay verify verified "
            + "verification complete completed success successful great good all set ready looks photo picture camera take "
            + "retake submit upload slide swipe skip later not now yes no correct check sealed bag bags pickup picked "
            + "steps step finish finished leave door hand me red card pay thanks rate review try again x shopping shopper score").split(" ")));
    /** A label of more words than this is a sentence, perhaps a customer's: never spelled out. */
    private static final int STEP_LABEL_WORDS = 5;

    private NameTrail() {
    }

    /** A step screen's short labels in Dasher's own words; anything longer is "(text)". */
    static String steps(List<String> labels) {
        StringBuilder out = new StringBuilder();
        int shown = 0;
        String last = "";
        for (String label : labels) {
            String one = label == null ? "" : step(label);
            if (one.isEmpty() || one.equals(last)) continue;
            last = one;
            if (shown == MAX_LABELS || out.length() + one.length() > MAX_CHARS) return out + " | …";
            if (shown++ > 0) out.append(" | ");
            out.append(one);
        }
        return out.toString();
    }

    static String step(String label) {
        if (!CustomerMessages.personRowName(label).isEmpty()
                || !CustomerMessages.customerNamesOn(java.util.Collections.singletonList(label)).isEmpty()) {
            return "[customer]";
        }
        String[] words = label.trim().toLowerCase(Locale.US).split("[^\\p{L}\\p{N}'’]+");
        if (words.length > STEP_LABEL_WORDS) return "(text)";
        StringBuilder out = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(WORDS.contains(word) || STEP_WORDS.contains(word) ? word
                    : Character.isDigit(word.codePointAt(0)) ? "#" : "X");
        }
        return out.toString();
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

    /** The label right under a chat's "Your Customer", or "" (0.7.83). In memory only. */
    static String underYourCustomer(List<String> labels) {
        boolean next = false;
        for (String label : labels) {
            if (label == null || label.trim().isEmpty()) continue;
            if (next) return label.trim();
            next = label.trim().toLowerCase(Locale.US).matches("your customer[.:]?");
        }
        return "";
    }

    /** Whether that label starts with {@code name}, as a whole word. */
    static boolean startsWithName(String line, String name) {
        String[] words = line == null ? new String[0] : line.trim().toLowerCase(Locale.US).split("[^\\p{L}\\p{M}'\u2019-]+");
        return words.length > 0 && name != null && !name.isEmpty() && words[0].equals(name.trim().toLowerCase(Locale.US));
    }

    /**
     * How the first labels of a chat are written (0.7.66), when none of them read as a name: X a word with a capital, x
     * one without, I and i a single letter; no word of it, Dasher's own Customer and Your apart.
     */
    static String heading(List<String> labels) {
        StringBuilder out = new StringBuilder();
        int shown = 0;
        for (String label : labels) {
            if (label == null || label.trim().isEmpty()) continue;
            if (shown == 8) break;
            if (shown++ > 0) out.append(" | ");
            String[] words = label.trim().split("\\s+");
            if (words.length > STEP_LABEL_WORDS) {
                out.append("(text)");
                continue;
            }
            for (int i = 0; i < words.length; i++) {
                if (i > 0) out.append(' ');
                String word = words[i];
                String bare = word.replaceAll("[^\\p{L}]", "");
                if (bare.equalsIgnoreCase("customer") || bare.equalsIgnoreCase("your")) out.append(bare.toLowerCase(Locale.US));
                else if (bare.isEmpty()) out.append(Character.isDigit(word.codePointAt(0)) ? "#" : "?");
                else {
                    boolean capital = Character.isUpperCase(bare.codePointAt(0));
                    out.append(bare.length() == 1 ? capital ? "I" : "i" : capital ? "X" : "x");
                }
                if (word.endsWith(".")) out.append('.');
            }
        }
        return out.toString();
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

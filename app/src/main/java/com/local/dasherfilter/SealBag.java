package com.local.dasherfilter;

import java.util.List;
import java.util.Locale;

/**
 * Dasher's "Verify items" by its own way out for a closed bag (0.7.62; the owner, 25 December 2026: "i'd like an off by
 * default "seal bag by social contract" toggle to automate the 'verify items' step via the 'can't verify items' > 'bag is
 * sealed' flow"). Only with that switch on. Four taps, each on a page known by all it shows: Verify items on the list of
 * pickup steps, Can't verify items, the one reason that says the bag is sealed, Submit. Any other page, or a second
 * sealed-like reason, is left to the owner; no other reason is ever chosen. Pure: labels and facts in, a verdict out.
 */
final class SealBag {
    /** The pages in the order they come. */
    enum Page { LIST, ITEMS, REASONS, OTHER }

    private SealBag() {
    }

    private static String plain(CharSequence label) {
        return label == null ? "" : label.toString().trim().toLowerCase(Locale.US).replace('\u2019', '\'')
                .replaceAll("[.!\u2026]+$", "").replaceAll("\\s+", " ");
    }

    /** Your tap that says you have the order. */
    static boolean startsPickup(CharSequence words) {
        return plain(words).matches("(start|begin|complete|continue)( with)?( the| your)? pick ?up( steps)?");
    }

    static boolean isVerify(CharSequence words) {
        String plain = plain(words);
        return plain.equals("verify items") || plain.equals("verify the items") || plain.equals("verify item");
    }

    /** The button of the item check that is still to do, on the list of pickup steps. */
    static boolean verifyId(String viewId) {
        return viewId != null && viewId.contains("pickup_step") && viewId.contains("order_verification");
    }

    static boolean isCant(CharSequence words) {
        return plain(words).matches("(can't|cannot|can not|unable to) verify( the| these| all)? items?");
    }

    static boolean cantId(String viewId) {
        return viewId != null && viewId.endsWith("btn_secondary_action");
    }

    /** "Bag is sealed" and the like, never one that says it is not. */
    static boolean isSealed(CharSequence words) {
        String plain = plain(words);
        return plain.matches("(the |my )?bags? ?(is|are|was|were|already|came)?( already)? sealed");
    }

    static boolean isSubmit(CharSequence words) {
        return plain(words).equals("submit");
    }

    static boolean submitId(String viewId) {
        return viewId != null && viewId.endsWith("btn_primary_action");
    }

    static Page page(List<String> labels) {
        if (labels == null) return Page.OTHER;
        boolean list = false;
        boolean verify = false;
        boolean cant = false;
        boolean submit = false;
        boolean confirms = false;
        int sealed = 0;
        for (String label : labels) {
            String plain = plain(label);
            if (plain.equals("pickup steps")) list = true;
            if (isVerify(label)) verify = true;
            if (isCant(label)) cant = true;
            if (isSubmit(label)) submit = true;
            if (isSealed(label)) sealed++;
            if (PickupConfirm.isLabel(label) || PickupConfirm.isContinue(label)) confirms = true;
            if (plain.contains("try again") || plain.equals("retry") || plain.contains("something went wrong")) {
                return Page.OTHER;
            }
        }
        if (submit) return cant && sealed == 1 ? Page.REASONS : Page.OTHER;
        if (cant) return confirms ? Page.ITEMS : Page.OTHER;
        return list && verify ? Page.LIST : Page.OTHER;
    }
}

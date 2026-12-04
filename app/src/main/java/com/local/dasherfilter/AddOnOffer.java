package com.local.dasherfilter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Explicit marginal evidence only. A bare figure on an add-on screen is never assumed to be an increment, and old
 * accepted-route travel totals are never subtracted from new totals: the route may already be partly driven.
 */
final class AddOnOffer {
    private static final String VALUE = "([0-9]{1,4}(?:[.,][0-9]{1,2})?)(?![0-9.,])";
    private static final String DELTA = "(?:\\+|\\badd(?:s|ed)?|\\badditional|\\bextra|\\bmore)\\s*";
    private static final String[] ADD_ON_PHRASES = {
            "add to route", "add this order", "add order", "add-on", "add on", "additional order",
            "another order", "on your route", "along your route"};
    private static final Pattern ADDED_PAY_LABEL = Pattern.compile("\\+\\s*\\$\\s*" + VALUE);
    private static final Pattern ADDED_STOPS_LINE = Pattern.compile("\\+\\s*[0-9]{1,2}\\s+stops?\\b");
    /** A part of the added pay named beside it ("Includes $0.50 for …"), not a second amount (0.6.49). */
    private static final Pattern INCLUDED_PAY = Pattern.compile("\\bincludes?\\s+\\$\\s*" + VALUE);

    /** Accepted route context before this add-on; fields are null when unknown. */
    final OfferSnapshot active;
    /** Explicitly added pay, miles, minutes, stops and item units. */
    final OfferSnapshot incremental;
    /** The route after accepting: explicit totals, or active context plus explicit increments. */
    final OfferSnapshot combined;

    private AddOnOffer(OfferSnapshot active, OfferSnapshot incremental, OfferSnapshot combined) {
        this.active = active;
        this.incremental = incremental;
        this.combined = combined;
    }

    /**
     * An add-on phrase, or Dasher's add-on card with no phrase at all: the screen's one amount is a label of nothing
     * but the added pay, with a route line that starts with the stops it adds ("+$9.40", "incl. tips",
     * "+1 stop (1.9 mi) • +7 min", the owner's 16 October 2026 report). Any other amount leaves it to the phrases: a
     * bare "+$" beside a total may be a bonus on it. A line that only names a part of that pay ("Includes $0.50 for
     * …") is not another amount (0.6.49, the owner's 18 November 2026 reports: "+$4.85" and "+$8.15" add-ons read as
     * "pay unknown").
     */
    static boolean isLikely(List<String> labels) {
        if (!OfferEvidence.bounded(labels)) return false;
        labels = OfferParser.withoutBusyBonus(labels);
        int amounts = 0;
        boolean addedPay = false;
        boolean addedStops = false;
        for (String raw : labels) {
            String label = OfferEvidence.normalize(raw).toLowerCase(Locale.US);
            for (String phrase : ADD_ON_PHRASES) {
                if (label.contains(phrase)) return true;
            }
            if (label.indexOf('$') >= 0 && !includedPay(label)) amounts++;
            addedPay |= ADDED_PAY_LABEL.matcher(label).matches();
            addedStops |= ADDED_STOPS_LINE.matcher(label).lookingAt();
        }
        return addedPay && addedStops && amounts == 1;
    }

    /**
     * Whether a lower-case label only names a part of the offer's pay ("Includes $0.50 for Platinum"), never the pay
     * itself: Dasher shows it above the amount it is part of, on add-ons and on standalone offers (0.6.49, 0.6.50).
     */
    static boolean includedPay(String lowerLabel) {
        return INCLUDED_PAY.matcher(lowerLabel).find();
    }

    /**
     * @param route accepted route context, or null when none is known
     * @param labels visible add-on labels
     */
    static AddOnOffer parse(OfferSnapshot route, List<String> labels) {
        OfferSnapshot active = route == null ? OfferSnapshot.UNKNOWN : route;
        if (!OfferEvidence.bounded(labels)) return new AddOnOffer(active, OfferSnapshot.UNKNOWN, OfferSnapshot.UNKNOWN);
        labels = OfferParser.withoutBusyBonus(labels);
        List<String> travelLabels = OfferParser.routeMetricLabels(labels);
        List<String> payLabels = new ArrayList<>();
        for (String label : labels) {
            if (!OfferParser.isRate(OfferEvidence.normalize(label).toLowerCase(Locale.US))) payLabels.add(label);
        }

        Measure addedPay = read(payLabels,
                DELTA + "(?:(?:pay|payout)\\s*)?\\$\\s*" + VALUE,
                "\\$\\s*" + VALUE + "\\s*(?:additional|extra|more)\\b");
        Measure totalPay = read(payLabels, "\\b(?:new\\s+)?total(?:\\s+(?:pay|payout))?\\s*[:=]?\\s*\\$\\s*" + VALUE);
        Measure addedMiles = delta(travelLabels, "(?:mi|miles?)");
        // Dasher's add-on card names its added distance in brackets after the stops it adds: "+1 stop (3.5 mi) • +12 min"
        // (0.6.52; before, only a "+" figure was read, so the whole route had no miles and no score).
        if (addedMiles.value == null && !addedMiles.conflict) {
            addedMiles = read(labels, "\\+\\s*[0-9]{1,2}\\s+stops?\\s*\\(\\s*" + VALUE + "\\s*(?:mi|miles?)\\s*\\)");
        }
        Measure totalMiles = total(travelLabels, "(?:distance|mileage|miles?)", "(?:mi|miles?)");
        Measure addedMinutes = delta(travelLabels, "(?:min|minutes?)");
        Measure totalMinutes = total(travelLabels, "(?:time|duration)", "(?:min|minutes?)");
        Measure addedStops = delta(labels, "stops?");
        Measure totalStops = total(labels, "stops?", "stops?");
        ItemCount itemEvidence = ItemCount.parse(labels);

        // Only explicit increments feed the verdict. Route reconciliation below is for route history.
        OfferSnapshot incremental = new OfferSnapshot(
                OfferEvidence.malformedMoney(payLabels) ? null : addedPay.money(),
                anyRange(travelLabels, OfferEvidence::distanceRange) ? null : addedMiles.number(),
                anyRange(travelLabels, OfferEvidence::timeRange) ? null : addedMinutes.integer(),
                anyRange(labels, OfferEvidence::stopRange) ? null : addedStops.integer())
                .withItems(itemEvidence.addedConflict ? null : itemEvidence.added, itemEvidence.applicable);

        Integer pay = addedPay.money();
        Integer payTotal = totalPay.money();
        if (OfferEvidence.malformedMoney(labels) || addedPay.conflict || totalPay.conflict) {
            pay = null;
            payTotal = null;
        } else if (pay != null && payTotal != null && active.payCents != null
                && (long) active.payCents + pay != payTotal) {
            // An increment and a total that disagree with the accepted route leave both unknown.
            pay = null;
            payTotal = null;
        } else {
            // Pay does not shrink as the route progresses, so it is the one total that may be differenced.
            if (pay == null && payTotal != null && active.payCents != null && payTotal >= active.payCents) {
                pay = payTotal - active.payCents;
            }
            if (payTotal == null && pay != null) payTotal = sum(active.payCents, pay);
        }

        boolean milesConflict = addedMiles.conflict || totalMiles.conflict
                || anyRange(travelLabels, OfferEvidence::distanceRange);
        Double miles = milesConflict ? null : addedMiles.number();
        Double milesTotal = milesConflict ? null : totalMiles.number();
        boolean minutesConflict = addedMinutes.conflict || totalMinutes.conflict
                || anyRange(travelLabels, OfferEvidence::timeRange);
        Integer minutes = minutesConflict ? null : addedMinutes.integer();
        Integer minutesTotal = minutesConflict ? null : totalMinutes.integer();
        boolean stopsConflict = addedStops.conflict || totalStops.conflict
                || anyRange(labels, OfferEvidence::stopRange);
        Integer stops = stopsConflict ? null : addedStops.integer();
        Integer stopsTotal = stopsConflict ? null : totalStops.integer();
        if (stops != null && stopsTotal != null && active.stops != null && (long) active.stops + stops != stopsTotal) {
            // As with pay: added stops and a new total that disagree with the accepted route leave both unknown.
            stops = null;
            stopsTotal = null;
        }

        // Totals may be composed from known context plus explicit increments, never the other way around.
        // Miles add as the decimals they were read as (3.1 + 2.2 is 5.3, never 5.300000000000001), so the per-mile
        // minimum, multiplied exactly, asks no extra cent of the combined route.
        if (milesTotal == null && miles != null && active.miles != null) {
            milesTotal = BigDecimal.valueOf(active.miles).add(BigDecimal.valueOf(miles)).doubleValue();
        }
        if (minutesTotal == null && minutes != null) minutesTotal = sum(active.minutes, minutes);
        if (stopsTotal == null && stops != null) stopsTotal = sum(active.stops, stops);

        // Shopping progress can change a remaining basket. Never derive an increment by subtracting old items,
        // or treat a route with no item evidence as having zero items. An unlabeled add-on count is ambiguous.
        Integer items = itemEvidence.addedConflict || itemEvidence.totalConflict ? null : itemEvidence.added;
        Integer itemsTotal = itemEvidence.addedConflict || itemEvidence.totalConflict ? null : itemEvidence.total;
        boolean itemsConflict = items != null && itemsTotal != null && active.items != null
                && (long) active.items + items != itemsTotal;
        if (itemsConflict) { items = null; itemsTotal = null; }
        if (!itemsConflict && !itemEvidence.addedConflict && !itemEvidence.totalConflict
                && itemsTotal == null && items != null) itemsTotal = sum(active.items, items);

        return new AddOnOffer(active, incremental,
                new OfferSnapshot(payTotal, milesTotal, minutesTotal, stopsTotal)
                        .withItems(itemsTotal, active.itemCountApplicable || itemEvidence.applicable));
    }

    String summary() {
        return "add-on explicit increment {" + incremental.summary() + "}; route context {" + combined.summary() + "}";
    }

    private static boolean anyRange(List<String> labels, Predicate<String> range) {
        for (String label : labels) {
            if (range.test(label)) return true;
        }
        return false;
    }

    private static Integer sum(Integer a, Integer b) {
        if (a == null || b == null || (long) a + b > Integer.MAX_VALUE) return null;
        return a + b;
    }

    private static Measure delta(List<String> labels, String unit) {
        return read(labels,
                DELTA + VALUE + "\\s*" + unit + "\\b",
                "(?<![\\d.,+\\-])\\b" + VALUE + "\\s*" + unit + "\\s*(?:additional|extra|more)\\b");
    }

    private static Measure total(List<String> labels, String name, String unit) {
        return read(labels, "\\b(?:new\\s+)?total(?:\\s+" + name + ")?\\s*[:=]?\\s*" + VALUE + "\\s*" + unit + "\\b");
    }

    /** Collects every match of every expression; two different values make the measure a conflict. */
    private static Measure read(List<String> labels, String... expressions) {
        Measure out = new Measure();
        for (String expression : expressions) {
            Pattern pattern = Pattern.compile("(?i)" + expression);
            for (String label : labels) {
                Matcher matcher = pattern.matcher(OfferEvidence.normalize(label));
                while (matcher.find()) out.observe(matcher.group(1));
            }
        }
        return out;
    }

    private static final class Measure {
        BigDecimal value;
        boolean conflict;

        void observe(String text) {
            try {
                BigDecimal next = new BigDecimal(text.replace(',', '.'));
                if (value != null && value.compareTo(next) != 0) conflict = true;
                value = next;
            } catch (NumberFormatException malformed) {
                conflict = true;
            }
        }

        Double number() {
            return conflict || value == null ? null : value.doubleValue();
        }

        Integer integer() {
            if (conflict || value == null) return null;
            try {
                return value.intValueExact();
            } catch (ArithmeticException fractional) {
                return null;
            }
        }

        Integer money() {
            if (conflict || value == null) return null;
            try {
                return value.movePointRight(2).intValueExact();
            } catch (ArithmeticException subCent) {
                return null;
            }
        }
    }
}

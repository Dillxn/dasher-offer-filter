package com.local.dasherfilter;

import java.math.BigDecimal;

/** Applies the selected standalone model at the bar with hard max stops and conservative unread facts.
 * Strict can decline from a known monetary failure; area needs every active quantity because compensation can
 * change its requirement. Add-ons use only saved strict minima. Automatic acceptance separately forces strict
 * resolved floors at a bar of at least 100. */
final class OfferRule {
    enum Result { DECLINE, KEEP, REVIEW }

    /** The reason of a KEEP that meets 100% of the minimums (with the bar at or below 100). */
    static final String MEETS_MINIMUMS = "meets your minimums";
    static final String PAY_NOT_FOUND = "pay not found";
    static final String VALUE_NOT_FOUND = "an enabled value was not found";
    static final String PAY_UNCLEAR = "pay unclear beside a +$ amount";
    static final String ADD_ON_UNCLEAR = "add-on has missing or ambiguous incremental/route evidence";
    static final String ADD_ON_ECONOMICS = "add-on marginal economics";
    static final String COMBINED_FAILS = "combined route fails: ";
    /** The reason of a standalone offer declined because a store it is from is on the skip list ({@link SkipList}). */
    static final String SKIP_LIST = "on your skip list";
    /** What 100% is from 0.6.68 while your best accept scores under your minimums ({@link FilterSettings#bestPercent}). */
    static final String BEST_ACCEPT = "your best accept";
    /** A pass at 100% or more of your best accept (0.6.68). */
    static final String MEETS_BEST = "meets your best accept";
    /** The pay-per-stop minimum's words in a reason (0.6.12; it was "flat minimum" for the minimum pay before). */
    static final String PAY_PER_STOP = "dollars per stop";

    static final class Decision {
        final Result result;
        final long requiredCents;
        final String reason;
        /** The facts the requirement was compared with: the offer, an add-on's increment, or its combined route. */
        final OfferSnapshot basis;
        /** The score ({@link AreaScore#scorePercent}): pay as a percent of what the minimums ask; -1 when none. */
        final int scorePercent;
        /** The bar this decision used. */
        final int minimumScalePercent;
        /**
         * KEEP only because the bar is below 100: the offer misses 100% of the minimums. Left to the user, never
         * auto-accepted, never the pass chime.
         */
        final boolean belowMinimums;
        /** Autopilot was on (it set the bar). */
        final boolean autopilot;
        /** Immutable local decision provenance; null only for hand-built/legacy decisions. */
        final FilterSettings scoringRules;
        final String scoreKind;
        /**
         * An add-on's route before it (what was already accepted) and its whole route after accepting it (0.6.52); null
         * for a standalone offer. Its history line keeps both, so its score is worked out from them, never stored.
         */
        final OfferSnapshot routeBefore;
        final OfferSnapshot routeAfter;

        Decision(Result result, long requiredCents, String reason) {
            this(result, requiredCents, reason, OfferSnapshot.UNKNOWN);
        }

        Decision(Result result, long requiredCents, String reason, OfferSnapshot basis) {
            this(result, requiredCents, reason, basis, -1);
        }

        Decision(Result result, long requiredCents, String reason, OfferSnapshot basis, int scorePercent) {
            this(result, requiredCents, reason, basis, scorePercent, FilterSettings.BAR_AT_MINIMUMS);
        }

        Decision(Result result, long requiredCents, String reason, OfferSnapshot basis, int scorePercent,
                 int minimumScalePercent) {
            this(result, requiredCents, reason, basis, scorePercent, minimumScalePercent, false, false);
        }

        Decision(Result result, long requiredCents, String reason, OfferSnapshot basis, int scorePercent,
                 int minimumScalePercent, boolean belowMinimums, boolean autopilot) {
            this(result, requiredCents, reason, basis, scorePercent, minimumScalePercent, belowMinimums, autopilot, null,
                    null, null);
        }

        private Decision(Result result, long requiredCents, String reason, OfferSnapshot basis, int scorePercent,
                         int minimumScalePercent, boolean belowMinimums, boolean autopilot, FilterSettings rules,
                         OfferSnapshot routeBefore, OfferSnapshot routeAfter) {
            this.scoringRules = rules;
            this.routeBefore = routeBefore;
            this.routeAfter = routeAfter;
            this.scoreKind = rules != null && rules.scoreByArea ? "area" : "strict";
            this.result = result;
            this.requiredCents = requiredCents;
            this.reason = reason;
            this.basis = basis;
            this.scorePercent = scorePercent < 0 ? -1 : scorePercent;
            this.minimumScalePercent = minimumScalePercent;
            this.belowMinimums = belowMinimums;
            this.autopilot = autopilot;
        }

        Decision withRules(FilterSettings rules) {
            return new Decision(result, requiredCents, reason, basis, scorePercent, minimumScalePercent,
                    belowMinimums, autopilot, rules, routeBefore, routeAfter);
        }

        /** This add-on decision with its route before and after accepting it (0.6.52). */
        Decision withRoute(OfferSnapshot before, OfferSnapshot after) {
            return new Decision(result, requiredCents, reason, basis, scorePercent, minimumScalePercent,
                    belowMinimums, autopilot, scoringRules, before, after);
        }

        /** "DECLINE: required at least $6.25 (dollars per hour)"; "KEEP: meets your minimums" when nothing is asked. */
        String summary() {
            if (requiredCents == 0) return result + ": " + reason;
            return result + ": required at least $" + BigDecimal.valueOf(requiredCents, 2).toPlainString()
                    + " (" + reason + ")";
        }
    }

    /** The rules applied to a standalone offer. */
    static Decision evaluate(OfferSnapshot offer, FilterSettings settings) {
        // The narrow +$ ceiling is only the original baseline policy, never newly raised working rates.
        if (offer.payCents == null && offer.payAtMostCents != null) settings = settings.withoutAutopilotAxes().withoutTimeAdjustment();
        return evaluateAt(offer, settings).withRules(settings);
    }

    private static Decision evaluateAt(OfferSnapshot offer, FilterSettings settings) {
        int bar = settings.minimumScalePercent;
        boolean autopilot = settings.autopilot;
        AreaScore.Asks asks = AreaScore.asks(settings, offer);
        int score = AreaScore.scorePercent(settings, offer);
        if (settings.maxStops > 0 && offer.stops != null && offer.stops > settings.maxStops) {
            return new Decision(Result.DECLINE, 0, offer.stops + " stops exceeds maximum " + settings.maxStops,
                    offer, score, bar, false, autopilot);
        }
        if (!settings.hasMonetaryRule()) {
            if (settings.maxStops > 0 && offer.stops == null) {
                return new Decision(Result.REVIEW, 0, VALUE_NOT_FOUND, offer, score, bar, false, autopilot);
            }
            return new Decision(Result.KEEP, 0, MEETS_MINIMUMS, offer, score, bar, false, autopilot);
        }
        if (offer.payCents == null && offer.payAtMostCents == null) {
            return new Decision(Result.REVIEW, 0, PAY_NOT_FOUND, offer, score, bar, false, autopilot);
        }
        AreaScore.Floors floors = AreaScore.floors(settings, offer);
        if (settings.scoreByArea && (floors.missing || floors.degenerateArea())) {
            return new Decision(Result.REVIEW, 0, floors.degenerateArea()
                    ? "area fitness undefined for a zero route" : VALUE_NOT_FOUND, offer, score, bar, false, autopilot);
        }
        long required = settings.scoreByArea ? AreaScore.requiredPay(settings, offer, bar) : asks.required(bar);
        // Missing values can only raise the requirement, so a shortfall against the known part is already final.
        if (offer.payCents != null && offer.payCents < required) {
            return new Decision(Result.DECLINE, required, atBar(settings, bar, asks.axis), offer, score, bar, false, autopilot);
        }
        if (offer.payCents == null) {
            // Only the most it can pay is known. The user's own rule for this one shape: decline when the offer as a
            // whole, Y + X, misses the user's own minimums, never anything stricter than them.
            int ceilingBar = Math.min(bar, FilterSettings.BAR_AT_MINIMUMS);
            if (asks.known != null) {
                long ceilingRequired = settings.scoreByArea ? AreaScore.requiredPay(settings, offer, ceilingBar)
                        : asks.required(ceilingBar);
                if (offer.payAtMostCents < ceilingRequired) {
                    return new Decision(Result.DECLINE, ceilingRequired, "pay at most "
                            + DecisionLog.money(offer.payAtMostCents) + " with its +$ amount; "
                            + atBar(ceilingBar, asks.axis, settings.scoreByArea), offer, score, bar, false, autopilot);
                }
            }
            return new Decision(Result.REVIEW, required, PAY_UNCLEAR, offer, score, bar, false, autopilot);
        }
        if (asks.missing || (settings.maxStops > 0 && offer.stops == null)) {
            return new Decision(Result.REVIEW, required, VALUE_NOT_FOUND, offer, score, bar, false, autopilot);
        }
        // The score is measured against the minimums at the bar (0.6.62); below them is at a bar of 100.
        // Below 100% is below what 100% means: your minimums, or from 0.6.68 your best accept while it scores under
        // them (one scale for the score, the bar and this check).
        boolean scaled = settings.hasAutopilotAxes() || settings.timeAware;
        int baselineScore = scaled || bar != FilterSettings.BAR_AT_MINIMUMS
                ? AreaScore.baselineScorePercent(settings, offer) : score;
        boolean below = (bar < FilterSettings.BAR_AT_MINIMUMS || scaled)
                && baselineScore >= 0 && baselineScore < FilterSettings.BAR_AT_MINIMUMS;
        String under = "below " + hundred(settings);
        String reason = settings.timeAware && settings.timeWeight.factor != TimeScore.ONE
                ? (below ? under + "; passes time-aware requirements" : "meets time-aware requirements")
                : settings.hasAutopilotAxes()
                ? below ? under + "; passes Autopilot's current minimums"
                        : "meets Autopilot's current minimums"
                : bar > FilterSettings.BAR_AT_MINIMUMS ? "meets the " + bar + "% bar"
                : below ? under + "; passes the " + bar + "% bar"
                : settings.bestScaled() ? MEETS_BEST
                : settings.scoreByArea ? "meets your area requirement" : MEETS_MINIMUMS;
        return new Decision(Result.KEEP, required, reason, offer, score, bar, below, autopilot);
    }

    /**
     * {@code decision} for a standalone offer from a store on the skip list: declined, its score, bar and rules kept
     * for its line, never below the minimums (so never left to the user or auto-accepted for that).
     */
    static Decision skipped(Decision decision) {
        return new Decision(Result.DECLINE, decision.requiredCents, SKIP_LIST, decision.basis, decision.scorePercent,
                decision.minimumScalePercent, false, decision.autopilot, decision.scoringRules, decision.routeBefore,
                decision.routeAfter);
    }

    /** Apply {@link #addOnRules} to the explicit increment at the current bar. */
    static Decision evaluateAddOn(AddOnOffer addOn, FilterSettings settings) {
        FilterSettings strict = addOnRules(settings);
        return evaluate(addOn.incremental, strict).withRoute(addOn.active, addOn.combined);
    }

    /**
     * The saved rules, strictly, for what an add-on adds: its miles and its minutes (0.8.3; the owner, 30 December
     * 2026: "it should judge add on orders by the mileage and minutes they add to the route"). Pay per stop is not
     * asked of it, unless it is the only money minimum set: with none left, every add-on would pass.
     */
    static FilterSettings addOnRules(FilterSettings settings) {
        FilterSettings strict = settings.withoutAutopilotAxes().withoutTimeAdjustment()
                .withScoreByArea(false).withAcceptanceLearning(false);
        return strict.hasMarginalRule() ? strict.withMinimums(0, strict.perMileCents, strict.perMinuteCents) : strict;
    }

    /** "dollars per mile", prefixed "82% bar: " when the bar is not 100. */
    private static String atBar(int bar, int axis, boolean area) {
        return barPrefix(bar) + (area ? "area requirement" : axisReason(axis));
    }

    /**
     * "85% of your best accept: area requirement" against a best score under the minimums (0.6.68), the bar's share of
     * what 100% asks; else "85% bar: …" as before.
     */
    private static String atBar(FilterSettings settings, int bar, int axis) {
        if (!settings.bestScaled()) return atBar(bar, axis, settings.scoreByArea);
        return bar + "% of " + BEST_ACCEPT + ": " + (settings.scoreByArea ? "area requirement" : axisReason(axis));
    }

    /** What 100% is for these rules (0.6.68): "your best accept" while it scores under the minimums, else them. */
    static String hundred(FilterSettings settings) {
        return settings != null && settings.bestScaled() ? BEST_ACCEPT : "your minimums";
    }

    private static String barPrefix(int bar) {
        return bar == FilterSettings.BAR_AT_MINIMUMS ? "" : bar + "% bar: ";
    }

    /**
     * The binding minimum's words: the first highest of pay per stop, per mile and per hour. Lines written before 0.6.12
     * keep their own words ("flat minimum").
     */
    private static String axisReason(int axis) {
        switch (axis) {
            case AreaScore.MILE: return "dollars per mile";
            case AreaScore.MINUTE: return "dollars per hour";
            default: return PAY_PER_STOP;
        }
    }

    /** Cents for {@code miles × rate}, rounded up; saturates rather than overflowing. */
    static long mileageCost(int rateCents, double miles) {
        return AreaScore.roundedCents(BigDecimal.valueOf(miles).multiply(BigDecimal.valueOf(rateCents)), 100);
    }

    /** Scale whole cents by a bar, rounded up; Long.MAX_VALUE stays the unreachable/saturated sentinel. */
    static long scaledCost(long cents, int minimumScalePercent) {
        if (minimumScalePercent == FilterSettings.BAR_AT_MINIMUMS || cents == Long.MAX_VALUE) return cents;
        return AreaScore.roundedCents(BigDecimal.valueOf(cents), minimumScalePercent);
    }

    private OfferRule() {}
}

package com.local.dasherfilter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Every word Autopilot shows, says or logs (finalSpec.autopilot.explainability), as pure builders: no Android class,
 * no clock, no storage. What they describe arrives as a {@link Status} ({@link AutopilotRuntime#status} assembles it),
 * a {@link Autopilot.Plan}, or plain numbers.
 *
 * <p>The words never promise earnings: pay per hour is only ever history ("paid"), the accepts still needed are "about"
 * and called an estimate, and no tier rule is claimed beyond "check the Dasher app". Wherever the acceptance rate is
 * shown (the status line, the chip, the details, the shared report's line and the plan's log line) it is the
 * carried-forward rate in whole percent, rounded half up ({@link #shownPercent}), so no two of them ever disagree by a
 * point; "below the goal" and the accepts still needed ({@code goal − shown}) follow that shown rate, so they never
 * contradict it ("AR 70% → 70%"). Display only: the engine keeps its exact arithmetic, and so does what a report
 * records ({@link Status#exactArPercent}). Screen readers hear the status in words ({@link #statusSaid}), never its
 * symbols. Log lines ({@code log*}) are fixed words and numbers only, never screen text.
 */
final class AutopilotText {
    // ---- The chip's actions (the radar's round button was Autopilot's until 0.6.1; it is the learner's now) ----

    static final String ACTION_CHANGE_GOAL = "Change acceptance goal";
    static final String ACTION_DETAILS = "Autopilot details";
    static final String TOAST_NEEDS_MINIMUM = "Set a pay, per-mile or hourly minimum first.";
    static final String TOAST_OFF = "Autopilot off · the bar is back at 100%";

    // ---- The goal chooser ----

    static final String CHOOSER_TITLE = "What matters more?";
    /**
     * Under the choices while Autopilot is off, so an answer never turns it on unawares (the chooser also opens after
     * the starter's "Use these" and the first resume, when no one asked for Autopilot by name; from 0.6.2 that is with
     * Autopilot already on by default, {@link #CHOOSER_ON_BY_DEFAULT}).
     */
    static final String CHOOSER_TURNS_ON = "Choosing one turns on Autopilot, which can lower the bar below your "
            + "minimums for an acceptance-rate goal. Not now leaves it off.";
    /**
     * Under the choices while Autopilot is on by default and no goal was chosen yet (0.6.2): it is already on, with the
     * suggested goal checked, and Not now keeps it so.
     */
    static final String CHOOSER_ON_BY_DEFAULT = "Autopilot is on with the suggested goal, pay first. Choose another, or "
            + "Not now to keep it. You can turn it off from its chip.";
    static final String CHOOSER_ABOUT = "About acceptance rate";
    static final String CHOOSER_NOT_NOW = "Not now";
    static final String ABOUT_ACCEPTANCE_RATE = "DoorDash computes acceptance rate over your recent offers (it "
            + "reports the last 100). Its rewards tiers use acceptance-rate minimums — check the Dasher app for your "
            + "current requirements.";

    // ---- The details dialog ----

    static final String DETAILS_TITLE = "Autopilot";
    static final String DETAILS_CHANGE_GOAL = "Change goal";
    static final String DETAILS_TYPICAL_MINIMUMS = "Use typical minimums";
    static final String DETAILS_TURN_OFF = "Turn off";
    static final String DETAILS_TURN_ON = "Turn on";
    static final String DETAILS_CLOSE = "Close";
    static final String DETAILS_OFF = "Autopilot is off: offers are judged at 100%, your best accept (with none, your "
            + "minimums).";
    static final String DETAILS_AR_NOT_SEEN = "Acceptance rate: not seen yet. Dasher shows it when an offer is "
            + "declined.";
    static final String DETAILS_AT_GOAL = "At or above your goal.";
    static final String DETAILS_NO_WAITING = "Not enough watched waiting yet to tell how often offers come.";
    static final String DETAILS_AUTO_ACCEPT = "Auto-accept takes every offer that passes Autopilot's bar, the same rule "
            + "the filter uses.";

    // ---- The minimums grew (0.5.1 to 0.6.20): the homepage's one-time note ----

    static final String GROWTH_UNDO = "Undo";
    static final String GROWTH_OK = "OK";

    // ---- The offer ticket ----

    static final String TICKET_EXEMPT = "Dasher said declining it does not lower your acceptance rate.";
    static final String TICKET_KEY = "How this offer was judged";

    // ---- The skyline ----

    static final String SKYLINE_DESCRIPTION = "Building height is pay in dollars. Each tree is the offer's score, "
            + "percent of your minimums as they are now; the green dashed line is your minimums, 100%. Building colour "
            + "is what happened: green passed, amber passed below your minimums or left for review, red filtered.";

    // ---- The diagnostic log (category "autopilot") ----

    static final String LOG_OFF = "off; bar back to " + Autopilot.BAR_OFF + "%";
    /** Autopilot turned on by default, once (0.6.2: a new install, or an install updating from an earlier version). */
    static final String LOG_ON_BY_DEFAULT = "on by default; bar " + Autopilot.BAR_OFF + "% until it plans";
    /**
     * Once (0.6.19, {@link AutopilotStore#undoToggleRestartOnce}): the accepted floor, which turning Autopilot on or
     * off restarted before 0.6.19, counts the hand accepts again (those of the last 7 days then; from 0.6.21 each for
     * the 24 offers after it).
     */
    static final String LOG_FLOOR_PAST_TOGGLES = "accepted floor: your accepts count again, each for the "
            + Autopilot.FLOOR_OFFERS + " offers after it (turning Autopilot on or off no longer restarts it)";
    static final String LOG_DEFERRED = "commit deferred: offer or decline in flight";
    static final String DISCARD_RULES = "plan discarded: rules changed";
    static final String DISCARD_OLD = "plan discarded: older than " + Autopilot.PLAN_MAX_AGE_MS / 60_000 + " min";
    static final String DISCARD_CLEARED = "plan discarded: history cleared";
    /** A plan worked out across turning Autopilot off and on, or another goal, whose state that change forgot. */
    static final String DISCARD_AUTOPILOT_CHANGED = "plan discarded: Autopilot or its goal changed";

    /**
     * What Autopilot is doing, as the homepage, the chip, the button, the details and the reports describe it. Pure:
     * {@link AutopilotRuntime#status} reads it from storage; tests build it directly.
     */
    static final class Status {
        /** The first of these that holds names the status line (finalSpec order). */
        enum Kind {
            /** Autopilot is off. */
            OFF,
            /** The screen reader is not running, so Autopilot cannot commit. */
            WAITS,
            /** No pay, per-mile or hourly minimum. */
            NEEDS_MINIMUM,
            /** Auto-decline is paused. */
            PAUSED,
            /** No plan yet for these rules. */
            CHECKING,
            /** Fewer than 20 counted offers. */
            LEARNING,
            /** Even the lowest bar passes too few offers for the goal. */
            PINNED,
            /** The acceptance rate is known and below the goal. */
            BELOW_GOAL,
            /** The acceptance rate is known and at or above the goal. */
            AT_GOAL,
            /** A goal, and no acceptance rate yet. */
            AR_UNKNOWN,
            /** Pay first, and its one-in-five floor binds. */
            PASS_FLOOR,
            /** Pay first. */
            PAY_FIRST
        }

        final FilterSettings rules;
        final boolean on;
        /** The bar deciding offers now (exactly 100 while Autopilot is off). */
        final int bar;
        /** The goal worked to, whole percent (Reach Platinum resolved, {@link Autopilot#goalPercent}); 0 pay first. */
        final int goal;
        /** The goal as chosen and stored ({@link FilterSettings#GOAL_PLATINUM} for Reach Platinum). */
        final int storedGoal;
        /** Dasher's Ratings page (0.6.60), or null; and what its top tier asks, or null. */
        final AutopilotStore.Ratings ratings;
        final DasherRatings.Target target;
        final boolean readerConnected;
        /** The latest plan for exactly these rules; null before the first one (or while off). */
        final Autopilot.Plan plan;
        /** Dasher's latest reading, or null. */
        final AutopilotStore.Reading reading;
        /** The last bar change, or null. */
        final AutopilotStore.Change lastChange;
        /** The last growth of the minimums, or null. */
        final AutopilotStore.Grew lastGrowth;
        /** Recovering and the stall correction: the plan's, else as stored. */
        final boolean recovering;
        final int extra;
        final long wallNow;
        /** A confirmed acceptance waiting for the scanner's safe point; no working rate changed yet. */
        final boolean axesPending;
        /** The acceptance rate in hundredths of a percent (-1 unknown): the plan's, else Dasher's latest reading. */
        final int arHundredths;
        final Autopilot.ArSource arSource;
        /** Accounted offers since Dasher's reading; -1 when not known. */
        final int arOffersSince;
        /** Accepted and declined offers behind the app's estimate; -1 unless estimated. */
        final int arCounted;
        /** The bar your own accepts set (0.6.64, {@link FilterStore#acceptBar}); 100 with none under your minimums. */
        final int acceptBar;
        final Kind kind;

        Status(FilterSettings rules, boolean readerConnected, Autopilot.Plan plan, AutopilotStore.Reading reading,
               AutopilotStore.Change lastChange, long wallNow) {
            this(rules, readerConnected, plan, reading, lastChange, false, 0, wallNow);
        }

        Status(FilterSettings rules, boolean readerConnected, Autopilot.Plan plan, AutopilotStore.Reading reading,
               AutopilotStore.Change lastChange, boolean storedRecovering, int storedExtra, long wallNow) {
            this(rules, readerConnected, plan, reading, lastChange, storedRecovering, storedExtra, null, wallNow);
        }

        Status(FilterSettings rules, boolean readerConnected, Autopilot.Plan plan, AutopilotStore.Reading reading,
               AutopilotStore.Change lastChange, boolean storedRecovering, int storedExtra,
               AutopilotStore.Grew lastGrowth, long wallNow) {
            this(rules, readerConnected, plan, reading, lastChange, storedRecovering, storedExtra, lastGrowth, wallNow,
                    false);
        }

        Status(FilterSettings rules, boolean readerConnected, Autopilot.Plan plan, AutopilotStore.Reading reading,
               AutopilotStore.Change lastChange, boolean storedRecovering, int storedExtra,
               AutopilotStore.Grew lastGrowth, long wallNow, boolean axesPending) {
            this(rules, readerConnected, plan, reading, lastChange, storedRecovering, storedExtra, lastGrowth, wallNow,
                    axesPending, null);
        }

        Status(FilterSettings rules, boolean readerConnected, Autopilot.Plan plan, AutopilotStore.Reading reading,
               AutopilotStore.Change lastChange, boolean storedRecovering, int storedExtra,
               AutopilotStore.Grew lastGrowth, long wallNow, boolean axesPending, AutopilotStore.Ratings ratings) {
            this(rules, readerConnected, plan, reading, lastChange, storedRecovering, storedExtra, lastGrowth, wallNow,
                    axesPending, ratings, FilterSettings.BAR_AT_MINIMUMS);
        }

        Status(FilterSettings rules, boolean readerConnected, Autopilot.Plan plan, AutopilotStore.Reading reading,
               AutopilotStore.Change lastChange, boolean storedRecovering, int storedExtra,
               AutopilotStore.Grew lastGrowth, long wallNow, boolean axesPending, AutopilotStore.Ratings ratings,
               int acceptBar) {
            if (rules == null) throw new IllegalArgumentException("rules");
            this.acceptBar = Math.max(Autopilot.BAR_MIN, Math.min(FilterSettings.BAR_AT_MINIMUMS, acceptBar));
            this.rules = rules;
            this.on = rules.autopilot;
            this.bar = rules.minimumScalePercent;
            this.storedGoal = rules.autopilotGoalPercent;
            this.ratings = ratings;
            this.target = ratings == null ? null : ratings.target();
            this.readerConnected = readerConnected;
            // A plan made for other rules (another goal, minimum or switch) says nothing about these.
            this.plan = on && plan != null && plan.rulesKey.equals(rules.rulesKey()) ? plan : null;
            this.goal = this.plan != null ? this.plan.goal
                    : Autopilot.goalPercent(storedGoal, target == null ? -1 : target.goal);
            this.reading = reading;
            this.lastChange = lastChange;
            this.lastGrowth = lastGrowth;
            this.recovering = this.plan != null ? this.plan.recovering : storedRecovering;
            this.extra = this.plan != null ? this.plan.extra : Math.max(0, Math.min(Autopilot.EXTRA_MAX, storedExtra));
            this.wallNow = wallNow;
            this.axesPending = on && axesPending;
            if (this.plan != null) {
                arHundredths = this.plan.arHundredths;
                arSource = this.plan.arSource;
                arOffersSince = this.plan.arOffersSince;
                arCounted = this.plan.arCounted;
            } else if (reading != null && reading.percent >= 0 && reading.percent <= 100) {
                arHundredths = 100 * reading.percent;
                arSource = Autopilot.ArSource.DASHER;
                arOffersSince = -1;
                arCounted = -1;
            } else {
                arHundredths = -1;
                arSource = Autopilot.ArSource.UNKNOWN;
                arOffersSince = -1;
                arCounted = -1;
            }
            this.kind = kind();
        }

        private Kind kind() {
            if (!on) return Kind.OFF;
            if (!readerConnected) return Kind.WAITS;
            if (!rules.hasMonetaryRule()) return Kind.NEEDS_MINIMUM;
            if (!rules.enabled) return Kind.PAUSED;
            if (plan == null || plan.mode == Autopilot.Mode.OFF || plan.mode == Autopilot.Mode.NO_RULES) {
                return Kind.CHECKING;
            }
            if (plan.mode == Autopilot.Mode.LEARNING) return Kind.LEARNING;
            if (plan.mode == Autopilot.Mode.PINNED) return Kind.PINNED;
            if (goal > 0) return arHundredths < 0 ? Kind.AR_UNKNOWN : belowGoal() ? Kind.BELOW_GOAL : Kind.AT_GOAL;
            return plan.mode == Autopilot.Mode.PASS_FLOOR ? Kind.PASS_FLOOR : Kind.PAY_FIRST;
        }

        /**
         * Autopilot is on with a goal, and the acceptance rate is known and, as shown ({@link #shownArPercent}), below
         * it: the one rule for amber, on the button's ring and on the chip alike.
         */
        boolean belowGoal() {
            int shown = shownArPercent();
            return on && goal > 0 && shown >= 0 && shown < goal;
        }

        /** Even the lowest bar passes too few offers for the goal. */
        boolean pinned() {
            return plan != null && plan.pinned;
        }

        /** The minimums are the typical ones already ($4.00, $1.00 a mile, $15 an hour): offering them is no change. */
        boolean typicalMinimums() {
            return AutopilotText.typicalMinimums(rules);
        }

        /**
         * About how many more accepts reach the goal: the goal less the rate as shown ("AR 9% → 70%: about 61 more
         * accepts"); 0 at or above it, or when unknown. An estimate for display; the engine keeps its exact need.
         */
        int acceptsNeeded() {
            return belowGoal() ? goal - shownArPercent() : 0;
        }

        /**
         * The acceptance rate as every Autopilot text shows it: whole percent, rounded half up (55.90% shows as 56%,
         * 54.90% as 55%); -1 when unknown. For display only: a report records {@link #exactArPercent}.
         */
        int shownArPercent() {
            return shownPercent(arHundredths);
        }

        /**
         * The acceptance rate exactly, to the hundredth of a percent (54.9), as the engine worked it out; -1 when
         * unknown. What a report records: OfferReport's rules object takes its "arPercent" from here, never from
         * {@link #shownArPercent}, whose rounding is for the eye only (the owner's decision D3).
         */
        double exactArPercent() {
            return arHundredths < 0 ? -1 : arHundredths / 100.0;
        }

        /** Whole minutes since Dasher's latest reading was seen; -1 without one. */
        long arAgeMinutes() {
            return reading == null ? -1 : Math.max(0, wallNow - reading.at) / 60_000;
        }

        /** The plan's mode ("RECOVERY"), or null before the first plan for these rules. */
        String modeName() {
            return plan == null ? null : plan.mode.name();
        }
    }

    // ---- Goals ----

    /**
     * The chooser's item for a goal (and the details' "Goal:" line): pay first, the default (0.6.18), and the opt-in
     * goals worded as protecting the acceptance rate.
     */
    static String goalLabel(int goal) {
        switch (FilterSettings.sanitizedGoal(goal)) {
            case FilterSettings.GOAL_PLATINUM:
                return "Reach Platinum — the acceptance rate your Dasher ratings need, plus 2";
            case FilterSettings.GOAL_TOP_TIER:
                return "Protect my acceptance rate — 70% or more (a top tier)";
            case FilterSettings.GOAL_TIER:
                return "Protect my acceptance rate — 50% or more (a tier)";
            default:
                return "Pay first — push for better pay, no acceptance-rate goal";
        }
    }

    /** The chooser's single-choice items, in {@link Autopilot#GOALS} order (pay first first, preselected). */
    static List<String> chooserItems() {
        List<String> items = new ArrayList<>();
        for (int goal : Autopilot.GOALS) items.add(goalLabel(goal));
        return Collections.unmodifiableList(items);
    }

    /** The chooser item checked for the stored goal; pay first (the first) for anything else. */
    static int chooserIndex(int goal) {
        int index = Autopilot.GOALS.indexOf(FilterSettings.sanitizedGoal(goal));
        return Math.max(0, index);
    }

    /** "Autopilot on · goal: acceptance rate 70% or more" / "Autopilot on · pay first". */
    static String toastTurnedOn(int goal) {
        int sane = FilterSettings.sanitizedGoal(goal);
        if (sane == FilterSettings.GOAL_PLATINUM) return "Autopilot on · goal: reach Platinum";
        return sane == FilterSettings.GOAL_PAY_FIRST ? "Autopilot on · pay first"
                : "Autopilot on · goal: acceptance rate " + sane + "% or more";
    }

    /** With Autopilot already on: "Autopilot goal: acceptance rate 50% or more" / "Autopilot goal: pay first". */
    static String toastGoalChanged(int goal) {
        int sane = FilterSettings.sanitizedGoal(goal);
        if (sane == FilterSettings.GOAL_PLATINUM) return "Autopilot goal: reach Platinum";
        return sane == FilterSettings.GOAL_PAY_FIRST ? "Autopilot goal: pay first"
                : "Autopilot goal: acceptance rate " + sane + "% or more";
    }

    // ---- The homepage status line ----

    /**
     * The homepage's one status line (in place of "Next match" while Autopilot is on; a tap opens the details), beside
     * the chip, which already says Autopilot's bar (or that it waits or is learning): only what the chip does not say,
     * in labels (the owner, 11 October 2026: each fact once, a label before a sentence; 0.6.3 took the bar off this
     * line, where it stood beside the chip's). Empty where the chip says it all (waiting for the screen reader). With
     * no money minimum, "Needs a minimum", the chip only "Auto"; pinned at the lowest bar, "Lowest bar · " before the
     * rest, the chip only its bar (0.6.3: the chips' words kept short, so they keep their room beside these in a split
     * screen). The first matching line wins, in the spec's order: auto-decline paused; no plan yet; learning; pinned;
     * below the goal; at or above it; no reading yet; pay first's floor; pay first. Where the plan's words would show,
     * a bar still rising to an accept's floor says so instead ({@link #showsRise}, 0.6.19: "Rising to 63%"). Screen
     * readers hear the whole status, the bar included, from the chip ({@link #chipDescription}).
     */
    static String statusLine(Status s) {
        if (showsRise(s)) return "Rising to " + risingTo(s) + "%";
        switch (s.kind) {
            case OFF:
                return "Autopilot off";
            case WAITS:
                return "";
            case NEEDS_MINIMUM:
                return "Needs a minimum";
            case PAUSED:
                return "Auto-decline paused";
            case CHECKING:
                return ""; // The chip already shows the actual bar; no missing plan is presented as empty history.
            case LEARNING:
                return "History: " + s.plan.counted + " of " + Autopilot.MIN_WINDOW + " eligible offers";
            case PINNED:
                if (s.bar == Autopilot.BAR_MIN) {
                    return "Lowest bar · " + (s.belowGoal() ? progress(s) : "lower a minimum to pass more");
                }
                return s.belowGoal() ? progress(s) : "Lower a minimum to pass more";
            case BELOW_GOAL:
                return progress(s);
            case AT_GOAL:
                return meterWords(s);
            case AR_UNKNOWN:
                return "Goal " + s.goal + "% · AR not seen yet";
            case PASS_FLOOR:
                return "Pay first · keeping 1 in 5";
            default:
                return "Pay first";
        }
    }

    /**
     * The bar an offer accepted by hand is lifting it to while the bar deciding offers is still below it (0.6.19): the
     * plan's floor binds, and during a dash its commit waits for the next safe point (no offer up, nor one moments
     * ago); off a dash it moves at once (0.6.20), so this shows only for that moment, or while screen reading is off;
     * -1 otherwise.
     */
    static int risingTo(Status s) {
        Autopilot.Plan plan = s.plan;
        return s.on && plan != null && plan.floorBinds() && s.bar < plan.floor ? plan.floor : -1;
    }

    /**
     * Whether the status line says where the bar is rising to ({@link #risingTo}) in place of its own words: only
     * where those follow the plan (pinned, no reading yet, pay first), never where the acceptance meter shows.
     */
    static boolean showsRise(Status s) {
        if (risingTo(s) < 0 || meters(s)) return false;
        switch (s.kind) {
            case PINNED:
            case AR_UNKNOWN:
            case PASS_FLOOR:
            case PAY_FIRST:
                return true;
            default:
                return false;
        }
    }

    /**
     * Below the goal: "55% / 70%" beside the acceptance meter (0.6.6; the words "AR 55% → 70%: about 15 more accepts"
     * stay in the chip's details and for screen readers).
     */
    private static String progress(Status s) {
        return meterWords(s);
    }

    /** "55% / 70%" ("~31% / 70%" when the rate is the app's own estimate): the meter's words. */
    static String meterWords(Status s) {
        return arShort(s) + " / " + s.goal + "%";
    }

    /**
     * The meter's label (0.6.8; from 0.6.11 on one line with its track): "LOWEST BAR" where Autopilot's bar is
     * pinned at its lowest, else "ACCEPTANCE".
     */
    static String meterLabel(Status s) {
        return s.kind == Status.Kind.PINNED && s.bar == Autopilot.BAR_MIN ? "LOWEST BAR  " : "ACCEPTANCE  ";
    }

    /** The meter's short label (0.6.11), where "ACCEPTANCE" leaves its track too little room: Dashers' own word. */
    static final String METER_SHORT = "AR  ";

    /**
     * The meter's words in their forms, longest first (0.6.11): "ACCEPTANCE 8% / 70%", "AR 8% / 70%", "AR 8%". The
     * status line shows the first that leaves the track its room on one line ({@link AcceptanceMeter.Words}).
     */
    static java.util.List<String> meterForms(Status s) {
        String rate = arShort(s);
        String goal = rate + " / " + s.goal + "%";
        return java.util.Arrays.asList(meterLabel(s) + goal, METER_SHORT + goal, METER_SHORT + rate);
    }

    /** The status line's words as shown: the meter's label and words where it meters, else {@link #statusLine}. */
    static String shownLine(Status s) {
        return meters(s) ? meterLabel(s) + meterWords(s) : statusLine(s);
    }

    /** Whether the status line shows the acceptance meter: Autopilot on with a goal and a known rate. */
    static boolean meters(Status s) {
        switch (s.kind) {
            case BELOW_GOAL:
            case AT_GOAL:
                return true;
            case PINNED:
                return s.belowGoal();
            default:
                return false;
        }
    }

    /** "56%" (Dasher's, carried forward) or "~31%" (the app's own estimate): whole percent, rounded half up. */
    static String arShort(Status s) {
        return (s.arSource == Autopilot.ArSource.ESTIMATE ? "~" : "") + s.shownArPercent() + "%";
    }

    /**
     * The chip and the status line as a screen reader says them, in whole sentences and words: no "→", "·", "~" or
     * "AR" ("Autopilot bar 82 percent. Acceptance rate 55 percent, goal 70 percent: about 15 more accepts."): the
     * chip's bar, then the same facts in the same order as {@link #statusLine}. The chip is heard so, with what a tap
     * does.
     */
    static String statusSaid(Status s) {
        if (showsRise(s)) {
            return barSaid(s) + " Rising to " + risingTo(s) + (s.plan.floorDeclined
                    ? " percent, just above an offer you declined."
                    : s.rules.hasAutopilotAxes() ? " percent, the bar held by your latest acceptance."
                    : " percent, the score of an offer you accepted.");
        }
        switch (s.kind) {
            case OFF:
                return "Autopilot off.";
            case WAITS:
                return "Autopilot waits for screen reading.";
            case NEEDS_MINIMUM:
                return "Autopilot needs a pay, per-mile or hourly minimum.";
            case PAUSED:
                return barSaid(s) + " Auto-decline paused.";
            case CHECKING:
                return barSaid(s);
            case LEARNING:
                return barSaid(s) + " History: " + s.plan.counted + " of " + Autopilot.MIN_WINDOW + " eligible offers.";
            case PINNED:
                return "Autopilot bar " + s.bar + " percent" + (s.bar == Autopilot.BAR_MIN ? ", the lowest." : ".")
                        + " " + (s.belowGoal() ? progressSaid(s) : "Lower a minimum to pass more.");
            case BELOW_GOAL:
                return barSaid(s) + " " + progressSaid(s);
            case AT_GOAL:
                return barSaid(s) + " " + arSaid(s) + ", goal " + s.goal + " percent.";
            case AR_UNKNOWN:
                return barSaid(s) + " Goal " + s.goal + " percent. Acceptance rate not seen yet.";
            case PASS_FLOOR:
                return barSaid(s) + " Pay first, keeping 1 in 5 offers.";
            default:
                return barSaid(s) + " Pay first.";
        }
    }

    /** "Autopilot bar 82 percent." */
    private static String barSaid(Status s) {
        return "Autopilot bar " + s.bar + " percent.";
    }

    /** "Acceptance rate 55 percent, goal 70 percent: about 15 more accepts." */
    private static String progressSaid(Status s) {
        int accepts = s.acceptsNeeded();
        return arSaid(s) + ", goal " + s.goal + " percent: about " + accepts + " more " + plural(accepts, "accept")
                + ".";
    }

    /** "Acceptance rate 55 percent" (Dasher's, carried forward), or "Estimated acceptance rate 31 percent". */
    private static String arSaid(Status s) {
        return (s.arSource == Autopilot.ArSource.ESTIMATE ? "Estimated acceptance rate " : "Acceptance rate ")
                + s.shownArPercent() + " percent";
    }

    // ---- The chip ----

    /**
     * Every word the chip shows, at its widest (its bar's widest is "Auto 150% ▲"), which the page keeps room for
     * beside the status line ({@link AutopilotChip.Row#widestChips}). A longer word added to the chip must be added
     * here (AutopilotTextTest holds it).
     */
    static final String[] CHIP_WIDEST = {"Auto off", "Auto waits", "Auto 100% ▲", "Auto"};

    /**
     * The one-line chip at the status line's start: "Auto off", the actual bar even with sparse history,
     * "Auto 82%", "Auto 82% ▲" (below the goal), "Auto waits"; "Auto" with no money minimum and "Auto 10%" pinned at the lowest bar, the status line beside
     * it saying the rest ({@link #statusLine}). Every word it shows is one of {@link #CHIP_WIDEST} or its bar, no wider
     * than theirs.
     */
    static String chip(Status s) {
        switch (s.kind) {
            case OFF:
                return "Auto off";
            case WAITS:
                return "Auto waits";
            case NEEDS_MINIMUM:
                return "Auto";
            case LEARNING:
                return chipBar(s);
            case PINNED:
                if (s.bar == Autopilot.BAR_MIN) return "Auto " + s.bar + "%";
                return chipBar(s);
            default:
                return chipBar(s);
        }
    }

    private static String chipBar(Status s) {
        return "Auto " + s.bar + "%" + (s.belowGoal() ? " ▲" : "");
    }

    /**
     * What a screen reader hears for the chip and the status line: the whole status in words ({@link #statusSaid}),
     * and what a tap does ("… Opens Autopilot details.").
     */
    static String chipDescription(Status s) {
        return statusSaid(s) + " Opens Autopilot details.";
    }

    // ---- The details dialog ----

    /** The details' lines in order; each appears only when its facts are known. */
    static List<String> detailsLines(Status s) {
        List<String> lines = new ArrayList<>();
        lines.add(detailsBar(s));
        String axes = detailsAxes(s);
        if (axes != null) lines.add(axes);
        if (s.axesPending) lines.add("Your latest acceptance will update each readable active minimum as soon as "
                + "no offer is up.");
        String floor = detailsFloor(s);
        if (floor != null) lines.add(floor);
        String accepted = detailsAcceptBar(s);
        if (accepted != null) lines.add(accepted);
        if (s.on) lines.add("Goal: " + goalLabel(s.storedGoal) + ".");
        String platinum = detailsPlatinum(s);
        if (platinum != null) lines.add(platinum);
        String ar = detailsAcceptanceRate(s);
        if (ar != null) lines.add(ar);
        String goal = detailsGoalProgress(s);
        if (goal != null) lines.add(goal);
        String pass = detailsPass(s);
        if (pass != null) lines.add(pass);
        String interval = detailsInterval(s);
        if (interval != null) lines.add(interval);
        String paid = detailsPaid(s);
        if (paid != null) lines.add(paid);
        String change = detailsLastChange(s);
        if (change != null) lines.add(change);
        String grew = detailsGrowth(s);
        if (grew != null) lines.add(grew);
        if (s.on) lines.add(s.rules.hasAutopilotAxes() ? "Auto-accept requires every saved and enabled learned "
                + "minimum at 100% or any higher bar, and Autopilot's working minimums wherever they ask more."
                : DETAILS_AUTO_ACCEPT);
        String pinned = detailsPinned(s);
        if (pinned != null) lines.add(pinned);
        return Collections.unmodifiableList(lines);
    }

    /**
     * "Bar: 35%. Offers scoring at least 35% of your minimums pass; 100% is exactly your minimums."; while off, that
     * offers meet exactly them. (0.6.67 says what the bar does; the owner, 22 November 2026: "I don't know what the 35%
     * bar rating means".)
     */
    static String detailsBar(Status s) {
        if (!s.on) return DETAILS_OFF;
        if (s.rules.hasAutopilotAxes()) return "Bar: " + s.bar + "%. Each acceptance sets Autopilot's working "
                + "minimums separately; later bar changes move them together.";
        if (s.rules.bestScaled()) return "Bar: " + s.bar + "%. Offers scoring at least " + s.bar + "% of your best "
                + "accept pass. 100% is your best accept, the best offer you accepted, which scores "
                + s.rules.bestPercent + "% of your minimums.";
        return "Bar: " + s.bar + "%. Offers scoring at least " + s.bar + "% of your minimums pass; 100% is exactly "
                + "your minimums.";
    }

    /**
     * What holds the bar deciding offers below {@code limit}, the bar your accepts set (0.6.67): "your Platinum goal",
     * "your 70% goal", or for pay first "keeping 1 in 5 offers passing", when the plan's acceptance-rate limit (pay
     * first's one in five) is what sets it; null when nothing holds it below that limit, or before a plan for these
     * rules. Autopilot's bar is the lower of the two (0.6.64), so an accept can set a bar the goal keeps it from.
     */
    static String barHeldBy(Status s, int limit) {
        if (s == null || !s.on || s.plan == null || s.bar >= limit) return null;
        switch (s.plan.mode) {
            case GOAL:
            case RECOVERY:
            case PINNED:
            case PASS_FLOOR:
                break;
            default:
                return null;
        }
        int goal = FilterSettings.sanitizedGoal(s.storedGoal);
        if (goal == FilterSettings.GOAL_PAY_FIRST) return "keeping 1 in 5 offers passing";
        return "your " + (goal == FilterSettings.GOAL_PLATINUM ? "Platinum" : goal + "%") + " goal";
    }

    /**
     * What holds Autopilot's bar where it is, in a word for the chart's purple line (0.6.67): "Platinum" (Reach
     * Platinum's acceptance-rate limit), "Goal" (a numeric goal's), "Pay first" (its one in five passing), "Accept" (an
     * accept under your minimums set it) or "Lowest" (even the lowest bar passes too few for the goal); null while the
     * bar is still on its way to the plan's target, before a plan for these rules, or with Autopilot off.
     */
    static String barLineWord(Status s) {
        if (s == null || !s.on || s.plan == null || s.plan.target != s.bar) return null;
        switch (s.plan.mode) {
            case ACCEPT_BAR:
                return "Accept";
            case PINNED:
                return "Lowest";
            case PASS_FLOOR:
                return "Pay first";
            case GOAL:
            case RECOVERY:
                return FilterSettings.sanitizedGoal(s.storedGoal) == FilterSettings.GOAL_PLATINUM ? "Platinum" : "Goal";
            default:
                return null;
        }
    }

    /**
     * The bar your accepts set, while under 100% (0.6.67): "An offer you accepted under your minimums scored 81%, so
     * the bar can go up to 81%. Your Platinum goal holds it at 37% for now." when the goal's limit is lower, else that
     * the bar is that score or less until an accept scoring more. Null at 100% or while off.
     */
    static String detailsAcceptBar(Status s) {
        if (!s.on || s.acceptBar >= FilterSettings.BAR_AT_MINIMUMS) return null;
        String held = barHeldBy(s, s.acceptBar);
        String head = "An offer you accepted under your minimums scored " + s.acceptBar + "%, so the bar ";
        if (held != null) {
            return head + "can go up to " + s.acceptBar + "%. " + capitalize(held) + " holds it at " + s.bar
                    + "% for now.";
        }
        return head + "is at most " + s.acceptBar + "% and offers like it pass. An accept scoring more raises it; one "
                + "at 100% or more puts it back to 100%" + (s.goal > 0 ? " unless you are below your goal" : "") + ".";
    }

    private static String capitalize(String words) {
        return words.isEmpty() ? words : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    /** The actual rates in force, including the current bar, without rounding the rule itself. */
    static String detailsAxes(Status s) {
        if (!s.rules.hasAutopilotAxes()) return null;
        long total = AreaScore.totalPayCents(s.rules, s.rules.minimumScalePercent);
        return "Working minimums now: " + workingMinimums(s.rules) + ". Your confirmed personal acceptance "
                + ago(s.wallNow - s.rules.autopilotAxes.acceptedAt) + " set each readable active minimum to that "
                + "offer's value, up or down. Unread and disabled measures stay as they are. Saved minimums and "
                + "learned bests stay separate. ≈ marks a rate rounded up for display."
                + (total >= 0 ? " " + totalPaySaid(total) : "");
    }

    /**
     * "Total pay counts a quarter of the score: each offer's total against $22.70, your latest acceptance's at this
     * bar." (0.6.31, Area mode only; {@link AreaScore#totalPayCounts}).
     */
    static String totalPaySaid(long totalCents) {
        return "Total pay counts a quarter of the score: each offer's total against " + DecisionLog.money(totalCents)
                + ", your latest acceptance's at this bar.";
    }

    static String workingMinimums(FilterSettings rules) {
        List<String> rates = new ArrayList<>();
        for (int axis : new int[] {AreaScore.PAY, AreaScore.MILE, AreaScore.MINUTE}) {
            if (!AutopilotAxes.active(rules, axis)) continue;
            rates.add(workingAxisRate(rules, axis) + (axis == AreaScore.PAY ? "/stop" : axis == AreaScore.MILE
                    ? "/mi" : "/hr"));
        }
        return rates.isEmpty() ? "none" : String.join(" · ", rates);
    }

    /** Currency per stop, mile or hour. A repeating accepted ratio is rounded only after the bar cancels exactly. */
    static String workingAxisRate(FilterSettings rules, int axis) {
        if (!AutopilotAxes.active(rules, axis)) return "off";
        AutopilotAxes.Rate rate = rules.autopilot ? rules.autopilotAxes.rate(axis) : null;
        if (rate != null) {
            BigInteger numerator = rate.numerator.multiply(BigInteger.valueOf(rules.minimumScalePercent))
                    .multiply(BigInteger.valueOf(axis == AreaScore.MINUTE ? 60 : 1));
            BigInteger denominator = rate.denominator.multiply(BigInteger.valueOf(100));
            BigInteger[] divided = numerator.divideAndRemainder(denominator);
            boolean rounded = divided[1].signum() != 0;
            BigInteger cents = rounded ? divided[0].add(BigInteger.ONE) : divided[0];
            return cents.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) >= 0 ? "out of range"
                    : (rounded ? "≈" : "") + DecisionLog.money(cents.longValue());
        }
        BigDecimal cents = AreaScore.floors(rules, RATE_EXAMPLE).effectiveCents()[axis];
        if (cents == null) return "unread";
        BigDecimal used = cents.multiply(BigDecimal.valueOf(rules.minimumScalePercent)).movePointLeft(2);
        long rounded = AreaScore.roundedCents(used, FilterSettings.BAR_AT_MINIMUMS);
        return rounded == Long.MAX_VALUE ? "out of range" : (used.compareTo(BigDecimal.valueOf(rounded)) == 0
                ? "" : "≈") + DecisionLog.money(rounded);
    }

    /** Display conversion only: one stop, one mile, one hour; never observed offer evidence. */
    private static final OfferSnapshot RATE_EXAMPLE = new OfferSnapshot(null, 1.0, 60, 1);

    /**
     * Explain the active personal-choice hold. From 0.6.44, a complete retained acceptance fixes the current bar
     * at its original score for the remaining counted offers, so a stale bar can move down as well as up. A newer
     * personal decline can hold it higher; that decline's own hold can outlast the acceptance's exact hold.
     */
    static String detailsFloor(Status s) {
        Autopilot.Plan plan = s.plan;
        if (!s.on || plan == null || (!plan.acceptedHold && !plan.floorBinds())) return null;
        int left = plan.floorOffersLeft;
        String next = " for your next " + (left == 1 ? "offer" : left + " offers");
        if (plan.acceptedHold && !plan.floorDeclined) {
            String holds = s.bar == plan.floor ? "The bar stays at " + plan.floor + "%" + next
                    : "The bar moves to " + plan.floor + "% as soon as no offer is up, and stays there" + next;
            return holds + ": your latest confirmed acceptance in history sets these working minimums and this "
                    + "hold from its recorded score. A newer acceptance replaces them; a newer personal decline can "
                    + "hold the bar higher. Changing your goal or minimums lets it go sooner.";
        }
        String holds = risingTo(s) >= 0
                ? "The bar rises to " + plan.floor + "% as soon as no offer is up, and stays at " + plan.floor
                        + "% or more" + next
                : "The bar stays at " + plan.floor + "% or more" + next;
        if (plan.floorDeclined) return holds + ": you declined an offer that scored "
                + (plan.floor >= Autopilot.BAR_MAX ? Autopilot.BAR_MAX - 1 + "% or more, and the bar goes no higher"
                        : plan.floor - 1 + "%, so offers no better are declined")
                + ". Your next acceptance replaces this hold. Changing your goal or minimums lets it go sooner.";
        if (plan.floorHealed) return holds + ": an offer you accepted after the one Autopilot's working minimums "
                + "follow scores " + plan.floor + "% now, and it holds the bar like any accept. Your next acceptance "
                + "replaces this hold. Changing your goal or minimums lets it go sooner.";
        if (s.rules.hasAutopilotAxes()) return holds + ": your latest acceptance set the working minimums to that "
                + "offer's own rates, and this hold. A newer acceptance replaces those levels and this hold. Changing "
                + "your goal or minimums lets it go sooner.";
        return holds + ": you accepted an offer that scored " + plan.floor + "% of " + hundred(s.rules)
                + ". Changing your goal or minimums lets it go sooner.";
    }

    /**
     * The acceptance rate: Dasher's ("55%, shown by Dasher 12 min ago (2 offers since)"), carried forward over the
     * offers since it when that moved it ("about 16% (Dasher showed 9% 12 min ago; 10 offers since)"), the app's own
     * estimate, or not seen yet. Null while Autopilot is off and nothing was read.
     */
    static String detailsAcceptanceRate(Status s) {
        if (s.arSource == Autopilot.ArSource.UNKNOWN || s.arHundredths < 0) return s.on ? DETAILS_AR_NOT_SEEN : null;
        int percent = s.shownArPercent();
        if (s.arSource == Autopilot.ArSource.ESTIMATE) {
            return "Acceptance rate: about " + percent + "%, estimated from " + s.arCounted + " of your recent offers.";
        }
        String when = s.reading == null ? "" : " " + ago(s.wallNow - s.reading.at);
        String since = s.arOffersSince < 0 ? "" : s.arOffersSince == 0 ? "no offers since"
                : s.arOffersSince + " " + plural(s.arOffersSince, "offer") + " since";
        if (s.reading != null && s.reading.percent != percent) {
            return "Acceptance rate: about " + percent + "% (Dasher showed " + s.reading.percent + "%" + when
                    + (since.isEmpty() ? "" : "; " + since) + ").";
        }
        return "Acceptance rate: " + percent + "%, shown by Dasher" + when + (since.isEmpty() ? "" : " (" + since + ")")
                + ".";
    }

    /** Below the goal, about how many more accepts (an estimate), or at or above it; null without a goal or a rate. */
    static String detailsGoalProgress(Status s) {
        if (!s.on || s.goal <= 0 || s.arHundredths < 0) return null;
        if (!s.belowGoal()) return DETAILS_AT_GOAL;
        int accepts = s.acceptsNeeded();
        return "Below your goal: about " + accepts + " more " + plural(accepts, "accept") + " to reach " + s.goal
                + "% (an estimate — DoorDash counts your last 100 offers, so older accepts also roll off).";
    }

    /**
     * "Of your last 20 offers, 18 would pass at 82% (your goal needs 16)."; pay first, or before the need is planned,
     * without the goal's part. Null without counted offers, and at the lowest bar while pinned (the pinned line says
     * it then).
     */
    static String detailsPass(Status s) {
        Autopilot.Plan plan = s.plan;
        if (plan == null || plan.counted <= 0) return null;
        if (plan.pinned && s.bar == Autopilot.BAR_MIN) return null;
        int pass = plan.passAt(s.bar);
        String goal = s.goal > 0 && plan.need >= 0
                ? " (your goal needs " + ceilPercentOf(plan.need, plan.counted) + ")" : "";
        if (plan.counted == 1) {
            return "Your last offer would" + (pass == 1 ? "" : " not") + " pass at " + s.bar + "%" + goal + ".";
        }
        return "Of your last " + plan.counted + " offers, " + pass + " would pass at " + s.bar + "%" + goal + ".";
    }

    /** How often offers came while the user waited with Dasher on screen (last 2 hours), or that it is not known. */
    static String detailsInterval(Status s) {
        if (s.plan == null) return null;
        long interval = s.plan.offerIntervalMs();
        if (interval < 0) return DETAILS_NO_WAITING;
        return "Offers came about every " + minutes(interval) + " while you waited with Dasher on screen (last 2 "
                + "hours).";
    }

    /**
     * History, never a promise: what the readable counted offers passing at the bar paid per hour of Dasher's own
     * time estimates, rounded to whole dollars. Null when none pass or none has minutes.
     */
    static String detailsPaid(Status s) {
        if (s.plan == null) return null;
        Autopilot.Paid paid = s.plan.paidAt(s.bar);
        long perHour = paid.centsPerHour();
        if (paid.count <= 0 || perHour < 0) return null;
        long dollars = (perHour + 50) / 100;
        return "Offers passing at " + s.bar + "% paid about " + DecisionLog.shortMoney(dollars * 100) + " per hour of "
                + "Dasher's own time estimates (" + paid.count + " " + plural(paid.count, "offer") + "). This is "
                + "history, not a promise: waiting and the drive back are not included.";
    }

    /** "Last change 4 min ago: 100% → 82% (acceptance rate below your goal)."; null when none is kept. */
    static String detailsLastChange(Status s) {
        AutopilotStore.Change change = s.lastChange;
        if (change == null) return null;
        if (Autopilot.Reason.ACCEPTED_AXES.name().equals(change.why)) return "Last change "
                + ago(s.wallNow - change.at) + ": " + (change.from == change.to ? ""
                        : change.from + "% → " + change.to + "%, the score of the offer you accepted, and ")
                + "Autopilot's working minimums followed each readable measure of " + (change.from == change.to
                        ? "your accepted offer." : "it.");
        String words = reasonWords(change.why);
        return "Last change " + ago(s.wallNow - change.at) + ": " + change.from + "% → " + change.to + "%"
                + (words.isEmpty() ? "" : " (" + words + ")") + ".";
    }

    /**
     * When the minimums last grew: "Your minimums last grew 8%, 3 h ago: $4.00 → $4.32 · $1.00/mi → $1.08/mi · $15/hr
     * → $16.20/hr."; null when no growth is kept.
     */
    static String detailsGrowth(Status s) {
        AutopilotStore.Grew grew = s.lastGrowth;
        if (grew == null) return null;
        return "Your minimums last grew " + grew.grown.percent + "%, " + ago(s.wallNow - grew.at) + ": "
                + grownMinimums(grew.grown) + ".";
    }

    /**
     * While pinned: how few offers even the lowest bar passes, and what helps: turning off max stops only when it is
     * set, and typical minimums only when the minimums are not those already. Null otherwise.
     */
    static String detailsPinned(Status s) {
        if (s.plan == null || !s.plan.pinned) return null;
        int pass = s.plan.passAt(Autopilot.BAR_MIN);
        List<String> help = new ArrayList<>();
        help.add("Lower a minimum");
        if (s.rules.maxStops > 0) help.add("turn off max stops");
        if (!s.typicalMinimums()) help.add("use typical minimums");
        String last = help.remove(help.size() - 1);
        String advice = help.isEmpty() ? last : String.join(", ", help) + (help.size() > 1 ? ", or " : " or ") + last;
        return "Even at the lowest bar (" + Autopilot.BAR_MIN + "%) only " + pass + " of your last " + s.plan.counted
                + " offers " + (pass == 1 ? "passes" : "pass") + ". " + advice + ".";
    }

    /** Typical minimums offered while pinned: only when the minimums are not those already. */
    private static boolean offersTypical(Status s) {
        return s.pinned() && !s.typicalMinimums();
    }

    /**
     * The details' buttons, in order. While on: "Change goal" ("Use typical minimums" while pinned, unless the
     * minimums are those already), "Turn off", "Close". While off only "Turn on" (which asks for the goal) and "Close":
     * a "Change goal" would turn Autopilot on too, which its words do not say.
     */
    static List<String> detailsButtons(Status s) {
        if (!s.on) return Collections.unmodifiableList(Arrays.asList(DETAILS_TURN_ON, DETAILS_CLOSE));
        return Collections.unmodifiableList(Arrays.asList(
                offersTypical(s) ? DETAILS_TYPICAL_MINIMUMS : DETAILS_CHANGE_GOAL, DETAILS_TURN_OFF, DETAILS_CLOSE));
    }

    // ---- The minimums grew ----

    /** The note's title: "Your minimums grew 8%". */
    static String growthTitle(Growth.Grown grown) {
        return "Your minimums grew " + grown.percent + "%";
    }

    /**
     * The note's one line: "Offers paid above your minimums for 30 offers over 2 days, so Autopilot raised them:
     * $4.00/stop → $4.32/stop · $1.00/mi → $1.08/mi · $15/hr → $16.20/hr." Only a growth made by 0.5.1 to 0.6.20 has
     * one: nothing grows the minimums from 0.6.21.
     */
    static String growthLine(AutopilotStore.Grew grew) {
        return "Offers paid above your minimums for " + grew.offers + " " + plural(grew.offers, "offer") + " over "
                + grew.days + " " + plural(grew.days, "day") + ", so Autopilot raised them: "
                + grownMinimums(grew.grown) + ".";
    }

    /**
     * The note as a screen reader hears it, in words: "Your minimums grew 8 percent. Offers paid above your minimums
     * for 30 offers over 2 days, so Autopilot raised them: pay per stop $4.00 to $4.32, per mile $1.00 to $1.08, per
     * hour $15 to $16.20."
     */
    static String growthSaid(AutopilotStore.Grew grew) {
        Growth.Grown g = grew.grown;
        List<String> parts = new ArrayList<>();
        if (g.flatAfter > 0) parts.add("pay per stop " + DecisionLog.money(g.flatBefore) + " to "
                + DecisionLog.money(g.flatAfter));
        if (g.mileAfter > 0) parts.add("per mile " + DecisionLog.money(g.mileBefore) + " to "
                + DecisionLog.money(g.mileAfter));
        if (g.minuteAfter > 0) parts.add("per hour " + DecisionLog.shortMoney(g.minuteBefore * 60L) + " to "
                + DecisionLog.shortMoney(g.minuteAfter * 60L));
        return "Your minimums grew " + g.percent + " percent. Offers paid above your minimums for " + grew.offers + " "
                + plural(grew.offers, "offer") + " over " + grew.days + " " + plural(grew.days, "day")
                + ", so Autopilot raised them: " + String.join(", ", parts) + ".";
    }

    /** The Undo's toast: "Minimums back to $4.00/stop · $1.00/mi · $15/hr". */
    static String growthUndoneToast(Growth.Grown g) {
        List<String> parts = new ArrayList<>();
        if (g.flatBefore > 0) parts.add(DecisionLog.money(g.flatBefore) + "/stop");
        if (g.mileBefore > 0) parts.add(DecisionLog.money(g.mileBefore) + "/mi");
        if (g.minuteBefore > 0) parts.add(DecisionLog.shortMoney(g.minuteBefore * 60L) + "/hr");
        return "Minimums back to " + String.join(" · ", parts);
    }

    /** Each set minimum before and after, as the page shows money: "$4.00/stop → $4.32/stop · $1.00/mi → $1.08/mi · $15/hr → …". */
    static String grownMinimums(Growth.Grown g) {
        List<String> parts = new ArrayList<>();
        if (g.flatAfter > 0) {
            parts.add(DecisionLog.money(g.flatBefore) + "/stop → " + DecisionLog.money(g.flatAfter) + "/stop");
        }
        if (g.mileAfter > 0) {
            parts.add(DecisionLog.money(g.mileBefore) + "/mi → " + DecisionLog.money(g.mileAfter) + "/mi");
        }
        if (g.minuteAfter > 0) {
            parts.add(DecisionLog.shortMoney(g.minuteBefore * 60L) + "/hr → "
                    + DecisionLog.shortMoney(g.minuteAfter * 60L) + "/hr");
        }
        return String.join(" · ", parts);
    }

    // ---- Why the bar moved ----

    /** A commit reason's words, e.g. "acceptance rate below your goal". */
    static String reasonWords(Autopilot.Reason reason) {
        return reason == null ? "" : reason.words;
    }

    /** The words of a stored reason name (the last change's "why"); "" for one this version does not know. */
    static String reasonWords(String name) {
        if (name == null || name.isEmpty()) return "";
        try {
            return Autopilot.Reason.valueOf(name).words;
        } catch (IllegalArgumentException unknown) {
            return "";
        }
    }

    // ---- The offer ticket and the below-minimums card ----

    /**
     * The ticket's score line: "Score 85% of your minimums · bar 82%" (the bar only when it was not 100), or
     * "Area score (retired rules) 121%" for a line an older version decided; null without a score.
     */
    static String ticketScoreLine(int scorePercent, int barPercent, int model) {
        if (scorePercent < 0) return null;
        if (model < 2) return "Area score (earlier rules) " + scorePercent + "%";
        return "Score " + scorePercent + "% of your minimums"
                + (barPercent != Autopilot.BAR_OFF ? " · bar " + barPercent + "%" : "");
    }

    /**
     * An offer's score against your minimums now (0.6.64; the owner, 20 November 2026, of an add-on whose whole route
     * set the minimums and still showed 180%): a standalone offer's own figures, an add-on's whole route after
     * accepting it; -1 when they or the rules lack what a score needs. The chart's trees stand at this.
     */
    static int scoreNow(DecisionLog.Entry entry, FilterSettings current) {
        if (entry == null || current == null || !current.hasMonetaryRule()) return -1;
        boolean incremental = entry.addOn && entry.model >= DecisionLog.INCREMENTAL_ADD_ON_MODEL;
        OfferSnapshot facts = entry.addOn && !incremental ? entry.routeAfter : entry.facts;
        if (incremental) current = OfferRule.addOnRules(current);
        if (facts == null || facts.payCents == null) return -1;
        return AreaScore.scorePercent(current, facts);
    }

    /** The ticket's score line, and its score now when that differs ("· now 100% of your best accept"). */
    static String ticketScoreLine(DecisionLog.Entry entry, FilterSettings current) {
        String line = ticketScoreLine(entry);
        int now = scoreNow(entry, current);
        if (line == null || now < 0 || now == entry.scorePercent) return line;
        return line + " · now " + now + (current.bestScaled() ? "% of your best accept" : "% of your minimums");
    }

    /**
     * A standalone line's score against the minimums themselves, without the best score it was judged against
     * (0.6.68); -1 when it has no rules snapshot or its figures cannot give one.
     */
    static int minimumsScore(DecisionLog.Entry entry) {
        if (entry == null || entry.addOn || entry.scoringRules == null || entry.facts == null) return -1;
        return AreaScore.scorePercent(entry.scoringRules.withBest(FilterSettings.BEST_NONE), entry.facts);
    }

    static String ticketScoreLine(DecisionLog.Entry entry) {
        if (entry.scorePercent < 0) return null;
        if (entry.addOn && entry.model >= DecisionLog.INCREMENTAL_ADD_ON_MODEL) {
            return "Add-on score " + entry.scorePercent + "% of " + OfferRule.hundred(entry.scoringRules)
                    + " · bar " + entry.barPercent + "%";
        }
        if (entry.addOn) return (entry.wholeRouteScored() ? "Whole-route score " + entry.scorePercent
                + "% of your minimums" : "Add-on score " + entry.scorePercent + "% of what its added miles and time ask")
                + (entry.barPercent != Autopilot.BAR_OFF ? " · bar " + entry.barPercent + "%" : "");
        if (usesAutopilotScore(entry)) return "Autopilot score " + entry.scorePercent + "% · bar "
                + entry.barPercent + "%";
        if (entry.scoringRules != null && entry.scoringRules.bestScaled()) {
            // 0.6.68: one score, against the best offer you accepted (100%); How this offer was judged says what it
            // is of your minimums.
            return ("area".equals(entry.scoreKind) ? "Area score " : "Score ") + entry.scorePercent
                    + "% of your best accept · bar " + entry.barPercent + "%";
        }
        if (entry.model >= 3 && "area".equals(entry.scoreKind)) {
            // 0.6.67: "of your minimums", as the strict line says, so 81% reads as under them, not over the bar.
            return "Area score " + entry.scorePercent + "% of your minimums · bar " + entry.barPercent + "%";
        }
        return ticketScoreLine(entry.scorePercent, entry.barPercent, entry.model);
    }

    /**
     * A passing offer below 100% of the minimums: why it passed, what the bar is, and that it is never auto-accepted
     * (0.6.67 says what the bar is; the owner, 22 November 2026: "I don't know what the 35% bar rating means").
     */
    static String ticketBelowMinimums(int barPercent) {
        return "Below your minimums (under 100%), but at or over Autopilot's " + barPercent + "% bar, the lowest score "
                + "it lets through, so it passes.";
    }

    static String ticketBelowMinimums(DecisionLog.Entry entry) {
        if (usesAutopilotScore(entry)) return "Below your saved or learned minimums: permitted by Autopilot's working "
                + "minimums. Never auto-accepted.";
        if (entry != null && entry.scoringRules != null && entry.scoringRules.bestScaled()) {
            return "Below your best accept (under 100%), but at or over Autopilot's " + entry.barPercent + "% bar, the "
                    + "lowest score it lets through, so it passes.";
        }
        return ticketBelowMinimums(entry.barPercent);
    }

    /** Read the decision's own snapshot: a later calibration never relabels an earlier score. */
    static boolean usesAutopilotScore(DecisionLog.Entry entry) {
        return entry != null && entry.scoringRules != null && entry.scoringRules.hasAutopilotAxes();
    }

    /**
     * What the homepage calls an offer that passed only because Autopilot's bar was below 100% (the latest offer's
     * line, its building and its marks on the constellation), so it never reads as a full pass: it is left to the user
     * and never auto-accepted.
     */
    static final String PASSED_BELOW_MINIMUMS = "Passed below your minimums";
    /** The same, for a line scored against your best accept (0.6.68): 100% was that offer, not your minimums. */
    static final String PASSED_BELOW_BEST = "Passed below your best accept";

    /** {@link #PASSED_BELOW_BEST} or {@link #PASSED_BELOW_MINIMUMS}, as the line's own rules scored it. */
    static String passedBelowWords(DecisionLog.Entry entry) {
        return entry != null && entry.scoringRules != null && entry.scoringRules.bestScaled() ? PASSED_BELOW_BEST
                : PASSED_BELOW_MINIMUMS;
    }

    /** Whether {@code outcome} is one of the passed-below words. */
    static boolean isPassedBelow(String outcome) {
        return PASSED_BELOW_MINIMUMS.equals(outcome) || PASSED_BELOW_BEST.equals(outcome);
    }

    /**
     * What 100% is for {@code rules} (0.6.68): "your best accept" while it scores under your minimums, else "your
     * minimums" ({@link OfferRule#hundred}).
     */
    static String hundred(FilterSettings rules) {
        return OfferRule.hundred(rules);
    }

    /**
     * An offer that passed only because Autopilot's bar was below 100% (its score under 100, or its reason saying so,
     * as an add-on's does): left to the user, never auto-accepted. Only a line this version decided.
     */
    static boolean passedBelowMinimums(DecisionLog.Entry entry) {
        if (entry == null || entry.result != OfferRule.Result.KEEP || entry.model < 2) return false;
        if (usesAutopilotScore(entry)) return entry.reason != null && entry.reason.contains("below your minimums");
        if (entry.barPercent >= FilterSettings.BAR_AT_MINIMUMS) return false;
        // 0.6.68: a line scored against your best accept says "below your best accept".
        return (entry.scorePercent >= 0 && entry.scorePercent < FilterSettings.BAR_AT_MINIMUMS)
                || entry.reason.contains("below your minimums") || entry.reason.contains("below " + OfferRule.BEST_ACCEPT);
    }

    /** The typical minimums ($2.00 a stop, $1.00 a mile, $15 an hour) are {@code rules}' already. */
    static boolean typicalMinimums(FilterSettings rules) {
        return rules != null && rules.flatCents == Autopilot.STARTER_FLAT_CENTS
                && rules.perMileCents == Autopilot.STARTER_PER_MILE_CENTS
                && rules.perMinuteCents == Autopilot.STARTER_PER_MINUTE_CENTS;
    }

    /**
     * The review-channel card (never the pass chime) of an offer that passed only because the bar is below 100:
     * "&lt;facts&gt;; below your minimums (85%), passed by Autopilot's 82% bar. Yours to accept."
     */
    static String belowMinimumsCard(String facts, int scorePercent, int barPercent) {
        return belowCard(facts, "your minimums", scorePercent, barPercent);
    }

    /** "&lt;facts&gt;; below your best accept (92%), passed by Autopilot's 85% bar. Yours to accept." (0.6.68). */
    private static String belowCard(String facts, String hundred, int scorePercent, int barPercent) {
        return (facts == null ? "" : facts) + "; below " + hundred + (scorePercent >= 0 ? " (" + scorePercent + "%)"
                : "") + ", passed by Autopilot's " + barPercent + "% bar. Yours to accept.";
    }

    /** As {@link #belowMinimumsCard(String, int, int)}, with the facts as a card shows them. */
    static String belowMinimumsCard(OfferSnapshot facts, int scorePercent, int barPercent) {
        return belowMinimumsCard((facts == null ? OfferSnapshot.UNKNOWN : facts).summary(), scorePercent, barPercent);
    }

    static String belowMinimumsCard(String facts, OfferRule.Decision decision) {
        return decision.scoringRules != null && decision.scoringRules.hasAutopilotAxes()
                ? (facts == null ? "" : facts) + "; below your saved or learned minimums, permitted by Autopilot's "
                        + "working minimums. Yours to accept."
                : belowCard(facts, hundred(decision.scoringRules), decision.scorePercent, decision.minimumScalePercent);
    }

    static String belowMinimumsCard(OfferSnapshot facts, OfferRule.Decision decision) {
        return belowMinimumsCard((facts == null ? OfferSnapshot.UNKNOWN : facts).summary(), decision);
    }

    // ---- The skyline ----

    static String skylineDescription(boolean hasAutopilotScores) {
        return skylineDescription(hasAutopilotScores, null);
    }

    /**
     * The skyline in words for {@code current} rules (0.6.68): with your best accept under your minimums, trees are
     * scores against it, and the green dashed line is your minimums where they stand on that scale.
     */
    static String skylineDescription(boolean hasAutopilotScores, FilterSettings current) {
        if (hasAutopilotScores) return "Building height is pay in dollars. Each tree is the score recorded under that "
                + "offer's rules; 100% is its scoring reference. Adjusted offers use an Autopilot score. Building "
                + "colour is what happened: green passed, amber passed below your minimums or left for review, red "
                + "filtered.";
        if (current == null || !current.bestScaled()) return SKYLINE_DESCRIPTION;
        return "Building height is pay in dollars. Each tree is the offer's score, percent of your best accept, the "
                + "best offer you accepted, which scores 100%; the green dashed line is your minimums, at "
                + AreaScore.minimumsLevel(current) + "%. Building colour is what happened: green passed, amber passed "
                + "below your best accept or left for review, red filtered.";
    }

    /** The dashed rail at the bar: "Bar 82%". */
    static String skylineBarRail(int barPercent) {
        return "Bar " + barPercent + "%";
    }

    /**
     * The skyline's words where its bar line steps (0.6.40): why the bar moved, in a word or two ("hold over" when an
     * accept's or a decline's hold ended and the bar came back); null for a reason this version has no word for.
     */
    static String barStepWord(AutopilotStore.Change change) {
        if (change == null) return null;
        if (change.released) return "hold over";
        switch (change.why) {
            case "ACCEPTED":
            case "ACCEPTED_AXES": return "accepted";
            case "DECLINED": return "declined";
            case "PINNED": return "lowest bar";
            case "RECOVERY": return "AR below goal";
            case "GOAL": return "for AR goal";
            case "PASS_FLOOR": return "1 in 5 pass";
            case "VALUE_UP": return "offers busier";
            case "VALUE_DOWN": return "offers slower";
            case "AT_MINIMUMS": return "at minimums";
            case "LEARNING": return "sparse history";
            case "LEARNED": return "learned mins";
            case "TURNED_ON": return "turned on";
            case "GOAL_CHANGED": return "new goal";
            case "RULES_CHANGED": return "new rules";
            case "CLEARED": return "cleared";
            case "MINIMUMS_GREW": return "mins grew";
            default: return null;
        }
    }

    /** The solid payout rail, only with a minimum pay: "Pay $3.28 min" ({@code ⌈bar × flat ÷ 100⌉}); else null. */
    static String skylinePayRail(int flatCents, int barPercent) {
        if (flatCents <= 0) return null;
        return "Pay " + DecisionLog.money((barPercent * (long) flatCents + 99) / 100) + " min";
    }

    // ---- The shared report ----

    /**
     * One line for the shared report and attached diagnostics: "Autopilot: on; goal 70%; bar 82%; mode RECOVERY;
     * recovering yes; extra 0; AR 55% (Dasher, 12 min ago, 2 offers since); last change 100%->82% (acceptance rate
     * below your goal) 4 min ago". The plan's part only once there is a plan; the acceptance rate only travels here.
     */
    static String reportLine(Status s) {
        List<String> parts = new ArrayList<>();
        parts.add("Autopilot: " + (s.on ? "on" : "off"));
        parts.add(s.goal == FilterSettings.GOAL_PAY_FIRST ? "pay first" : "goal " + s.goal + "%"
                + (s.storedGoal == FilterSettings.GOAL_PLATINUM ? " (Platinum" + (s.target == null ? ", ratings unread"
                : ", needs " + s.target.pointsNeeded + " AR pts") + ")" : ""));
        parts.add("bar " + s.bar + "%");
        if (s.plan != null) {
            parts.add("mode " + s.plan.mode.name());
            parts.add("recovering " + yesNo(s.plan.recovering));
            parts.add("extra " + s.plan.extra);
        }
        parts.add(reportAcceptanceRate(s));
        AutopilotStore.Change change = s.lastChange;
        if (change != null) {
            String words = reasonWords(change.why);
            parts.add("last change " + change.from + "%->" + change.to + "%" + (words.isEmpty() ? "" : " (" + words
                    + ")") + " " + ago(s.wallNow - change.at));
        }
        return String.join("; ", parts);
    }

    private static String reportAcceptanceRate(Status s) {
        if (s.arSource == Autopilot.ArSource.UNKNOWN || s.arHundredths < 0) return "AR unknown";
        int percent = s.shownArPercent();
        if (s.arSource == Autopilot.ArSource.ESTIMATE) {
            return "AR ~" + percent + "% (estimate, " + s.arCounted + " " + plural(s.arCounted, "offer") + ")";
        }
        List<String> about = new ArrayList<>();
        about.add("Dasher");
        if (s.reading != null) about.add(ago(s.wallNow - s.reading.at));
        if (s.arOffersSince >= 0) about.add(s.arOffersSince + " " + plural(s.arOffersSince, "offer") + " since");
        return "AR " + percent + "% (" + String.join(", ", about) + ")";
    }

    /**
     * Reach Platinum's line (0.6.60): "Platinum needs 85: your other ratings give 58, so acceptance rate needs 27
     * points, about 82% (from Dasher's Ratings page 2 h ago). Autopilot aims for 84%." Before the page was read, how
     * to have it read. Null for any other goal.
     */
    static String detailsPlatinum(Status s) {
        if (!s.on || s.storedGoal != FilterSettings.GOAL_PLATINUM) return null;
        DasherRatings.Target t = s.target;
        if (t == null) {
            return "Open Dasher's Ratings page (and its acceptance rate) once with Offer Filter on, and Autopilot will "
                    + "work out the acceptance rate Platinum needs. Until then it aims for "
                    + FilterSettings.GOAL_TOP_TIER + "%.";
        }
        String seen = " (from Dasher's Ratings page " + ago(s.wallNow - s.ratings.at)
                + (s.ratings.bands == null ? "; open its acceptance rate once to read the bands exactly" : "") + ")";
        String head = "Platinum needs " + t.topTier + ": your other ratings give " + t.otherPoints;
        if (t.pointsNeeded <= 0) {
            return head + ", enough on their own" + seen + ". Autopilot aims for " + s.goal + "% anyway.";
        }
        if (!t.reachable()) {
            return head + ", so acceptance rate would need " + t.pointsNeeded + " points, more than it gives" + seen
                    + ". Autopilot keeps as many offers as it can (" + s.goal + "%).";
        }
        return head + ", so acceptance rate needs " + t.pointsNeeded + " " + plural(t.pointsNeeded, "point")
                + ", about " + t.arNeeded + "%" + seen + ". Autopilot aims for " + s.goal + "%, "
                + DasherRatings.MARGIN + " points to spare.";
    }

    /** "ratings: overall 84, top 85, AR 77% = 26/30 pts, bands read; Platinum needs AR 82%, goal 84%". */
    static String logRatings(AutopilotStore.Ratings r) {
        DasherRatings.Overview o = r.overview;
        DasherRatings.Target t = r.target();
        return "ratings: overall " + o.overall + ", top " + (o.topTier > 0 ? String.valueOf(o.topTier) : "unread")
                + ", AR " + o.arPercent + "% = " + o.arPoints + "/" + o.arMaxPoints + " pts, bands "
                + (r.bands == null ? "default" : "read") + "; Platinum needs "
                + (t.reachable() ? "AR " + t.arNeeded + "%" : "more than AR gives") + ", goal " + t.goal + "%";
    }

    // ---- The diagnostic log (category "autopilot"): fixed words and numbers only ----

    /** "on; goal 70%" / "on; pay first". */
    static String logOn(int goal) {
        return "on; " + goalWords(goal);
    }

    /**
     * Once, when 0.6.18 moved a goal the user never chose to the default: "goal pay first by default (was the suggested
     * 70%)".
     */
    static String logGoalDefault(int was) {
        return "goal pay first by default (was the suggested " + FilterSettings.sanitizedGoal(was) + "%)";
    }

    /** "goal 50% (was 70%)"; pay first reads "pay first (was 70%)", and "goal 70% (was pay first)". */
    static String logGoal(int goal, int was) {
        int before = FilterSettings.sanitizedGoal(was);
        return goalWords(goal) + " (was " + (before == FilterSettings.GOAL_PAY_FIRST ? "pay first"
                : before == FilterSettings.GOAL_PLATINUM ? "Platinum" : before + "%")
                + ")";
    }

    /**
     * One plan: "plan 82% RECOVERY: need 80%, pass 18/20 at 82%, share bar 82%, ar 55% dasher (12 min ago, 2 since),
     * recovering yes, extra 0, lambda 17.1/h, mix 20, best 86%, ok 86-100%", then the accepted floor when there is one
     * ("floor 63%"; "floor 40% declined" for a decline's, 0.6.37) and, when it binds, the mode's own target
     * ("own 50%"). Figures a gated plan did not work out (the need, the share bar, the value's best and acceptable
     * bars) are left out.
     *
     * @param readingAt when Dasher's reading behind the plan was seen (wall clock), or -1
     */
    static String logPlan(Autopilot.Plan plan, long readingAt, long wallNow) {
        List<String> parts = new ArrayList<>();
        if (plan.need >= 0) parts.add("need " + plan.need + "%");
        parts.add("pass " + plan.passAtTarget + "/" + plan.counted + " at " + plan.target + "%");
        if (plan.barShare >= 0) parts.add("share bar " + plan.barShare + "%");
        parts.add("ar " + logAcceptanceRate(plan, readingAt, wallNow));
        parts.add("recovering " + yesNo(plan.recovering));
        parts.add("extra " + plan.extra);
        parts.add("lambda " + tenths(plan.offersPerHourTenths()) + "/h");
        parts.add("mix " + plan.mixSize);
        if (plan.bestBar >= 0) parts.add("best " + plan.bestBar + "%");
        if (plan.acceptableLow >= 0) parts.add("ok " + plan.acceptableLow + "-" + plan.acceptableHigh + "%");
        if (plan.floor >= 0) parts.add("floor " + plan.floor + "%" + (plan.floorDeclined ? " declined" : ""));
        if (plan.floorBinds()) parts.add("own " + plan.ownTarget + "%");
        return "plan " + plan.target + "% " + plan.mode.name() + ": " + String.join(", ", parts);
    }

    private static String logAcceptanceRate(Autopilot.Plan plan, long readingAt, long wallNow) {
        if (plan.arSource == Autopilot.ArSource.UNKNOWN || plan.arHundredths < 0) return "unknown";
        int percent = shownPercent(plan.arHundredths);
        if (plan.arSource == Autopilot.ArSource.ESTIMATE) {
            return "~" + percent + "% estimate (" + plan.arCounted + " counted)";
        }
        String ago = readingAt < 0 ? "" : Math.max(0, wallNow - readingAt) / 60_000 + " min ago, ";
        return percent + "% dasher (" + ago + Math.max(0, plan.arOffersSince) + " since)";
    }

    /** "commit 100% -> 82% (acceptance rate below your goal)". */
    static String logCommit(int from, int to, Autopilot.Reason reason) {
        return "commit " + from + "% -> " + to + "% (" + reasonWords(reason) + ")";
    }

    /** "minimums growth undone: $4.32 -> $4.00, $1.08/mi -> $1.00/mi, $16.20/hr -> $15.00/hr". */
    static String logGrowthUndone(Growth.Grown g) {
        return "minimums growth undone: " + logMinimums(g.flatAfter, g.mileAfter, g.minuteAfter, g.flatBefore,
                g.mileBefore, g.minuteBefore);
    }

    /** "$4.00 -> $4.32, $1.00/mi -> $1.08/mi, $15.00/hr -> $16.20/hr", the set minimums only. */
    private static String logMinimums(int flatFrom, int mileFrom, int minuteFrom, int flatTo, int mileTo,
                                      int minuteTo) {
        List<String> parts = new ArrayList<>();
        if (flatFrom > 0 || flatTo > 0) {
            parts.add(DecisionLog.money(flatFrom) + "/stop -> " + DecisionLog.money(flatTo) + "/stop");
        }
        if (mileFrom > 0 || mileTo > 0) {
            parts.add(DecisionLog.money(mileFrom) + "/mi -> " + DecisionLog.money(mileTo) + "/mi");
        }
        if (minuteFrom > 0 || minuteTo > 0) {
            parts.add(DecisionLog.money(minuteFrom * 60L) + "/hr -> " + DecisionLog.money(minuteTo * 60L) + "/hr");
        }
        return String.join(", ", parts);
    }

    /** "ar reading 55% (exempt no)"; a question that showed no single percent, "ar reading none (exempt yes)". */
    static String logReading(int percent, boolean exempt) {
        return "ar reading " + (percent >= 0 ? percent + "%" : "none") + " (exempt " + yesNo(exempt) + ")";
    }

    /** "ar exemptions ignored: 12 of 20 declines flagged" (the exemption valve). */
    static String logExemptionsIgnored(int exempt, int declined) {
        return "ar exemptions ignored: " + exempt + " of " + declined + " declines flagged";
    }

    /** "plan failed: IllegalStateException": the class only, never its message. */
    static String logPlanFailed(Throwable failure) {
        return "plan failed: " + (failure == null ? "unknown" : failure.getClass().getSimpleName());
    }

    /** "commit failed: IllegalStateException": the class only, never its message. */
    static String logCommitFailed(Throwable failure) {
        return "commit failed: " + (failure == null ? "unknown" : failure.getClass().getSimpleName());
    }

    // ---- Helpers ----

    /**
     * An acceptance rate in hundredths of a percent as Autopilot shows it: whole percent, rounded half up (5,590 → 56,
     * 5,490 → 55, 6,950 → 70); -1 when unknown (negative).
     */
    static int shownPercent(int hundredths) {
        return hundredths < 0 ? -1 : (hundredths + 50) / 100;
    }

    /** "goal 70%" or "pay first". */
    private static String goalWords(int goal) {
        int sane = FilterSettings.sanitizedGoal(goal);
        if (sane == FilterSettings.GOAL_PLATINUM) return "goal Platinum";
        return sane == FilterSettings.GOAL_PAY_FIRST ? "pay first" : "goal " + sane + "%";
    }

    /**
     * How long ago, in plain words: "less than a minute ago", "12 min ago", "3 h ago" (under two days), "4 days ago".
     * A time in the future (another clock) reads as just now.
     */
    static String ago(long ms) {
        long minutes = Math.max(0, ms) / 60_000;
        if (minutes < 1) return "less than a minute ago";
        if (minutes < 60) return minutes + " min ago";
        long hours = minutes / 60;
        if (hours < 48) return hours + " h ago";
        return hours / 24 + " days ago";
    }

    /** "3.5 min" (tenths below ten minutes, rounded half up; "2 min" when whole), "17 min" from ten minutes. */
    static String minutes(long ms) {
        long tenths = Math.max(1, (Math.max(0, ms) + 3_000) / 6_000);
        if (tenths >= 100) return (Math.max(0, ms) + 30_000) / 60_000 + " min";
        return (tenths % 10 == 0 ? String.valueOf(tenths / 10) : tenths / 10 + "." + tenths % 10) + " min";
    }

    /** Tenths as a decimal: 171 → "17.1". */
    private static String tenths(long tenths) {
        long value = Math.max(0, tenths);
        return value / 10 + "." + value % 10;
    }

    /** {@code ⌈percent × count ÷ 100⌉}: how many of {@code count} offers a share of {@code percent}% is. */
    private static int ceilPercentOf(int percent, int count) {
        return (int) ((percent * (long) count + 99) / 100);
    }

    private static String plural(long count, String word) {
        return count == 1 ? word : word + "s";
    }

    private static String yesNo(boolean value) {
        return value ? "yes" : "no";
    }

    private AutopilotText() {}
}

package com.local.dasherfilter;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Saved rules (0.5.0, rules model 2), Autopilot's switch, goal and bar, and the last user-visible status line.
 *
 * <p>Two writers share prefs "offer_filter". {@link #save} (the user's rules, main thread) writes only enabled, the
 * three money minimums and max stops, and, given the rules its change was made from, only what that change changed. The
 * bar is written only by {@link #commitAutopilotBar} (Autopilot, compare-and-set at a safe point on the scanner thread)
 * and reset to exactly 100 by {@link #setAutopilot} turning Autopilot off; {@link #save} never writes it, so a rule
 * saved from a stale copy can never restore an old bar. Autopilot never writes the minimums (0.6.21; from 0.5.1 to
 * 0.6.20 it could grow them, {@link Growth}, and only a growth made then can still be undone, {@link #undoGrowth}). A
 * save writes only the fields the user changed ({@link #save(Context, FilterSettings, FilterSettings)}).
 *
 * <p>"Minimums since" ({@link #minimumsSince}) is when the current minimums took effect: set whenever the minimum pay,
 * per mile or per minute changes (the user's save, a growth's Undo, the 0.5.0 migration; a growth until 0.6.20), never
 * by the bar.
 *
 * <p>The first {@link #load} after the update runs {@link #migrateToModel2} once: the retired rules (score by area,
 * per stop, per item, hotspot, the minimums scale) and every learned minimum leave, per stop is folded into minimum pay
 * and the old scale is built into the minimums, rounded up.
 */
final class FilterStore {
    private static final String PREFS = "offer_filter";
    private static final String ENABLED = "enabled";
    private static final String FLAT = "flat";
    private static final String PER_MILE = "mile";
    private static final String PER_MINUTE = "minute";
    private static final String MAX_STOPS = "max_stops";

    /**
     * Autopilot on: only Autopilot moves the bar, between offers. On by default from 0.6.2 ({@link #AUTOPILOT_SCHEMA});
     * off once the user turns it off.
     */
    private static final String AUTOPILOT_ON = "autopilot_on";
    /** Autopilot's acceptance-rate goal: 70, 50 or 0 (pay first). */
    private static final String AUTOPILOT_GOAL = "autopilot_goal";
    /** The goal chooser was shown and answered (or Autopilot was set) at least once. */
    private static final String AUTOPILOT_GOAL_ASKED = "autopilot_goal_asked";
    /**
     * The user picked the stored goal themselves (0.6.18): written when a choice in the goal chooser applies it
     * ({@link #setAutopilot} with Autopilot on), and by {@link #initializeGoalDefault} for a stored 50% or pay first,
     * which only the chooser could ever have set. Absent for the suggested goal, kept by Not now, Back or turning
     * Autopilot off. Before 0.6.18 nothing kept this, so a stored 70% could not be told from the suggested one.
     */
    private static final String AUTOPILOT_GOAL_CHOSEN = "autopilot_goal_chosen";
    /** The bar while Autopilot is on, in percent of the minimums; ignored (exactly 100) while it is off. */
    private static final String AUTOPILOT_BAR = "autopilot_bar_percent";
    /** Exact independent working references; never written back to the saved or learned minimums. */
    private static final String AUTOPILOT_AXES = "autopilot_axes_v1";
    /** One confirmed acceptance waiting for the scanner's next safe point. */
    private static final String AUTOPILOT_AXES_PENDING = "autopilot_axes_pending_v1";
    private static final String AUTOPILOT_AXES_EPOCH = "autopilot_axes_epoch_v1";
    private static final String AUTOPILOT_RESUME_BAR = "autopilot_axes_resume_bar_v1";
    /** Confirmations observed before a deliberate reset or new requirements cannot reconstruct cleared axes. */
    private static final String AUTOPILOT_HISTORY_SINCE = "autopilot_history_since_v1";
    private static long autopilotObservationSequence;
    private static long lastAutopilotAcceptanceSequence;
    /** The lowest and highest bar Autopilot may set: {@link Autopilot#BAR_MIN}'s 10 (50 before 0.6.32) and 150. */
    static final int BAR_MIN = 10;
    /** The bar never asks more than the minimums (0.6.62; 150 before). */
    static final int BAR_MAX = 100;
    /** Which rules model the stored values are in: absent (1) before 0.5.0, {@link #MODEL} after. */
    private static final String RULES_MODEL = "rules_model";
    static final int MODEL = 2;
    /** What the 0.5.0 migration changed, as JSON, until the homepage's notice is dismissed. */
    private static final String MODEL_NOTICE = "model_notice";
    /**
     * When the current minimums took effect (wall clock): written with every change of minimum pay, per mile or per
     * minute, never by the bar; an install from before 0.5.1 gets it at its first load (its older lines say nothing of
     * which minimums judged them).
     */
    private static final String MINIMUMS_SINCE = "minimums_since";
    /**
     * "Let my minimums grow" (0.5.1 to 0.6.20): retired with the growth it switched, so a stored choice is removed
     * ({@link #forgetGrowSwitch}).
     */
    private static final String RETIRED_AUTOPILOT_GROW = "autopilot_grow";
    // Fresh restoration state. The model-2 migration's deleted evidence is never read into these keys.
    private static final String LEARNER_SCHEMA = "learner_v3_schema";
    /** 1: 0.6.0's fresh state, learning off; 2: learning on by default (0.6.1). */
    /**
     * 3 (0.6.68): the Learn switch is gone (the owner, 25 November 2026: "idk even what learn is. i think it can be
     * deprecated"), so learning is turned on once more for everyone, and nothing in the app turns it off.
     */
    private static final int LEARNER_SCHEMA_NOW = 3;
    /**
     * Autopilot on by default (0.6.2; the owner, 12 October 2026): 1 once {@link #initializeAutopilot} has turned it
     * on, for a new install and, once, for an install updating from an earlier version. From then on the user's own
     * switch decides.
     */
    private static final String AUTOPILOT_SCHEMA = "autopilot_default_schema";
    private static final int AUTOPILOT_SCHEMA_NOW = 1;
    /**
     * Pay first is the default goal (0.6.18; the owner chose "Earnings first", 14 October 2026): 1 once
     * {@link #initializeGoalDefault} has moved a goal the user never chose to pay first, once only. From then on the
     * user's own choice decides.
     */
    static final String GOAL_DEFAULT_SCHEMA = "autopilot_goal_default_schema";
    private static final int GOAL_DEFAULT_SCHEMA_NOW = 1;
    /**
     * The pay minimum is pay per stop (0.6.12; the owner, 13 October 2026: "swap overall payout for pay per stop"): 1
     * once {@link #initializePayPerStop}'s first step has run (0.6.12's rule C, max(1, stops − 1), the saved number
     * unchanged); 2 once its second step has run (0.6.14; the owner, 14 October 2026: "i don't want the pay per stop to
     * not count the pickup"): every stop counts, the pickup included; the saved number is unchanged.
     */
    static final String PAY_PER_STOP_SCHEMA = "pay_per_stop_schema";
    private static final int PAY_PER_STOP_SCHEMA_RULE_C = 1;
    private static final int PAY_PER_STOP_SCHEMA_NOW = 2;
    /**
     * Test seam: whether {@link #initializeAutopilot} turns Autopilot on. On in the app. Tests written before 0.6.2 run
     * as an install whose user keeps Autopilot off (ConsentedTestApp turns this off); AutopilotDefaultTest turns it
     * back on to test the default itself.
     */
    static volatile boolean autopilotOnByDefault = true;
    static final String TIME_AWARE = "time_aware_v1";
    static final String AREA_MODE = "area_mode_v3";
    /**
     * Area is the default mode (0.6.27; the owner, 17 October 2026: "it should be on area score mode by default"): 1
     * once {@link #initializeAreaDefault} has run, turning area scoring on for a new install and, once, for an install
     * updating whose user never picked a mode. From then on the user's own pick decides.
     */
    private static final String AREA_DEFAULT_SCHEMA = "area_mode_default_schema";
    private static final int AREA_DEFAULT_SCHEMA_NOW = 1;
    /**
     * The user picked the mode themselves in How offers are judged (0.6.27, {@link #setScoreByArea}). Before 0.6.27
     * nothing kept this, so a stored Strict could not be told from the default.
     */
    private static final String AREA_MODE_CHOSEN = "area_mode_chosen";
    /**
     * Test seam: whether {@link #initializeAreaDefault} turns area scoring on. On in the app. Tests written before
     * 0.6.27 run as an install whose user keeps Strict (ConsentedTestApp turns this off); AreaModeDefaultTest turns it
     * back on to test the default itself.
     */
    static volatile boolean areaModeByDefault = true;
    static final String ACCEPTANCE_LEARNING = "acceptance_learning_v3";
    static final String ACCEPTED_PAY = "accepted_v3_pay";
    /** The pay best's stops, the pickup included ({@link AreaScore#payUnits}; 0.6.14); 1 when absent. */
    static final String ACCEPTED_PAY_UNITS = "accepted_v3_pay_units";
    static final String ACCEPTED_MILE_PAY = "accepted_v3_mile_pay";
    static final String ACCEPTED_MILES = "accepted_v3_miles";
    static final String ACCEPTED_MINUTE_PAY = "accepted_v3_minute_pay";
    static final String ACCEPTED_MINUTES = "accepted_v3_minutes";
    private static final String LEARNING_EPOCH = "learner_v3_epoch";
    private static final String MINIMA_REVISION = "learner_v3_minima_revision";
    private static final String ADOPTION = "learner_v3_adoption";
    /**
     * The bar your own accepts set (0.6.64): an accept under 100% of your minimums lowers it to that offer's score; an
     * accept at 100% or more puts it back at 100, unless you are below your acceptance-rate goal. Autopilot's bar is at
     * most this. 100 when none.
     */
    private static final String ACCEPT_BAR = "accept_bar";
    /** The id of the accept whose minimums the homepage's note shows (0.6.62). */
    private static final String ACCEPT_NOTE = "accept_note";
    /** The homepage's note of the last learned raise ({@link LearnedRaise}). */
    private static final String LEARNED_RAISE = "learner_v3_raise_note";

    // ---- Retired by the 0.5.0 migration: removed, never read as rules again, never reused. ----
    private static final String PER_STOP = "per_stop";
    private static final String PER_ITEM = "per_item";
    private static final String HOTSPOT_PROXIMITY = "hotspot_proximity_hundredths";
    private static final String MINIMUM_SCALE = "minimum_scale_percent";
    private static final String RISING_OFFERS = "rising_offers";
    private static final String SCORE_BY_AREA = "score_by_area";
    private static final List<String> LEARNED_KEYS = Collections.unmodifiableList(Arrays.asList(
            "last_accepted",
            "best_minute_pay", "best_minutes", "best_mile_pay", "best_miles_bits", "best_stop_pay", "best_stops",
            "best_item_pay", "best_items",
            "declined_pay", "declined_minute_pay", "declined_minutes", "declined_mile_pay", "declined_miles_bits",
            "declined_stop_pay", "declined_stops"));
    private static final List<String> LEARNING_TIMES = Collections.unmodifiableList(Arrays.asList(
            "learning_on_since", "learning_off_at", "adaptive_reset_at"));
    /** The 25 keys 0.5.0 retires: six rules, sixteen learned values and three learning times. */
    static final List<String> RETIRED_KEYS;

    static {
        List<String> retired = new ArrayList<>(Arrays.asList(PER_STOP, PER_ITEM, HOTSPOT_PROXIMITY, MINIMUM_SCALE,
                RISING_OFFERS, SCORE_BY_AREA));
        retired.addAll(LEARNED_KEYS);
        retired.addAll(LEARNING_TIMES);
        RETIRED_KEYS = Collections.unmodifiableList(retired);
    }

    /** Rules saved by any version: an install that has none of these (nor a retired key) is fresh. */
    private static final List<String> RULE_KEYS = Collections.unmodifiableList(Arrays.asList(
            ENABLED, FLAT, PER_MILE, PER_MINUTE, MAX_STOPS));
    /** The held hand-decline record of older versions, retired with the learning it fed. */
    static final String RETIRED_MANUAL_DECLINES = "offer_filter_manual_declines";

    /**
     * Where older versions kept the extra-stop fee, added on top of the other minimums for each stop after two. It is
     * retired, never read as a rule: per stop, which replaced it, is itself retired in 0.5.0, and reading the fee as
     * anything would silently change which offers are declined. Its handling below is unchanged; only its words say
     * what 0.5.0 offers instead (max stops).
     */
    private static final String RETIRED_EXTRA_STOP_FEE = "stop";
    /** What the homepage says once when a set extra-stop fee was retired. */
    private static final String STOP_FEE_NOTICE = "stop_fee_notice";
    private static final String DOORDASH_OFFER_CHANNEL = "doordash_offer_channel";
    /** Evidence from a post, separate from older versions' channel-configuration-only flag. */
    private static final String DOORDASH_POST_SOUNDED = "doordash_post_sounded";
    /**
     * Whether Dasher's offer channel alerts (sound or vibration at default importance or above), as Android's ranking
     * of its last offer notification said; absent until one was seen with its channel.
     */
    private static final String DOORDASH_CHANNEL_ALERTS = "doordash_channel_alerts";
    private static final String LAST_STATUS = "last_status";
    /** Where 0.4.13 and earlier kept an address for emailing reports; Share replaced that, so it is removed. */
    private static final String RETIRED_REPORT_EMAIL = "report_email";
    private static final String SILENCE_WHILE_DECLINING = "silence_while_declining";
    private static final String DECLINE_AFTER_WAIT = "decline_after_wait";
    /** From 0.7.25, whole seconds; DECLINE_AFTER_WAIT is only read for what it was before. */
    private static final String DECLINE_WAIT_SECONDS = "decline_wait_seconds";
    /** Peek at background offers ({@link Peek}); on unless turned off. */
    private static final String PEEK = "peek_background_offers";
    /** Accepting a delivery is a separate, explicit opt-in; upgrades never enable it. */
    private static final String AUTO_ACCEPT = "auto_accept_matching_offers";

    /**
     * Test seam: runs inside the migration after its edit is built and before it is applied, so a test can stop it
     * there (by throwing) as a crash would. Null in the app.
     */
    static volatile Runnable migrationInterruptForTests;
    /** The wall clock "minimums since" is stamped with (tests set their own). */
    static volatile LongSupplier wallClock = System::currentTimeMillis;

    static FilterSettings load(Context context) {
        SharedPreferences prefs = prefs(context);
        retireExtraStopFee(context, prefs);
        migrateToModel2(context, prefs);
        initializePayPerStop(context, prefs);
        initializeAutopilot(context, prefs);
        initializeLearning(prefs);
        initializeAreaDefault(context, prefs);
        initializeOneMinimums(context, prefs);
        stampMinimumsSince(prefs);
        BestScore.warm(context);
        return read(prefs);
    }

    /** 1 once {@link #initializeOneMinimums} ran (0.6.62). */
    private static final String ONE_MINIMUMS_SCHEMA = "one_minimums_schema";

    /**
     * 0.6.62's one set of minimums, once: learned bests that asked more than a saved minimum (with learning on) become
     * the saved minimums, as Adopt did, so nothing asks less than the moment before; then the learned bests, Autopilot's
     * working minimums, any pending one, the learned raise's note and Adopt's record go. The bar is held to 100% at most
     * when read.
     */
    private static void initializeOneMinimums(Context context, SharedPreferences prefs) {
        if (prefs.getInt(ONE_MINIMUMS_SCHEMA, 0) >= 1) return;
        synchronized (FilterStore.class) {
            if (prefs.getInt(ONE_MINIMUMS_SCHEMA, 0) >= 1) return;
            SharedPreferences.Editor edit = prefs.edit().putInt(ONE_MINIMUMS_SCHEMA, 1);
            AcceptedFloors learned = accepted(prefs);
            if (prefs.getBoolean(ACCEPTANCE_LEARNING, true) && !learned.isEmpty()) {
                int[] asks = adoptedAsks(learned);
                int[] saved = {prefs.getInt(FLAT, 0), prefs.getInt(PER_MILE, 0), prefs.getInt(PER_MINUTE, 0)};
                boolean none = saved[0] == 0 && saved[1] == 0 && saved[2] == 0;
                String[] keys = {FLAT, PER_MILE, PER_MINUTE};
                for (int axis = 0; axis < 3; axis++) {
                    if (asks[axis] > saved[axis] && (none || saved[axis] > 0)) edit.putInt(keys[axis], asks[axis]);
                }
            }
            writeAccepted(edit, AcceptedFloors.NONE);
            edit.remove(AUTOPILOT_AXES).remove(AUTOPILOT_AXES_PENDING).remove(LEARNED_RAISE).remove(ADOPTION);
            if (prefs.getInt(AUTOPILOT_RESUME_BAR, FilterSettings.BAR_AT_MINIMUMS) > BAR_MAX) {
                edit.putInt(AUTOPILOT_RESUME_BAR, BAR_MAX);
            }
            edit.commit();
        }
        // Cost per mile only weighed Autopilot's pay-first value moves, which 0.6.62 removes: it goes too.
        if (context != null) context.getSharedPreferences("cost_per_mile", Context.MODE_PRIVATE).edit().clear().apply();
    }

    /**
     * Pay per stop's first step (0.6.12's rule C, max(1, stops − 1)), once: the saved pay minimum keeps its number and
     * becomes a per-stop minimum. A stored learned pay best counts as one unit. Always followed at once by
     * {@link #initializePickupCounted}, which makes every stop count (0.6.14). With a money
     * minimum or a learned pay best, "minimums since" moves to now: lines judged by the minimum pay say nothing about
     * pay per stop ({@link Growth}). Adoption, the learned raise's note, growth records, auto-accept, auto-decline and
     * Autopilot stay as they are. One fixed line in the diagnostic log, outside the lock; never Autopilot's runtime
     * (whose lock is taken before this class's).
     */
    private static void initializeRuleC(Context context, SharedPreferences prefs) {
        if (prefs.getInt(PAY_PER_STOP_SCHEMA, 0) >= PAY_PER_STOP_SCHEMA_RULE_C) return;
        int flat;
        boolean stored = false;
        synchronized (FilterStore.class) {
            if (prefs.getInt(PAY_PER_STOP_SCHEMA, 0) >= PAY_PER_STOP_SCHEMA_RULE_C) return;
            for (String key : RULE_KEYS) stored |= prefs.contains(key);
            SharedPreferences.Editor edit = prefs.edit().putInt(PAY_PER_STOP_SCHEMA, PAY_PER_STOP_SCHEMA_RULE_C);
            flat = prefs.getInt(FLAT, 0);
            int learnedPay = prefs.getInt(ACCEPTED_PAY, 0);
            if (learnedPay > 0 && !prefs.contains(ACCEPTED_PAY_UNITS)) edit.putInt(ACCEPTED_PAY_UNITS, 1);
            if (flat > 0 || prefs.getInt(PER_MILE, 0) > 0 || prefs.getInt(PER_MINUTE, 0) > 0 || learnedPay > 0) {
                policyChangedSince(prefs, edit);
            }
            edit.commit();
        }
        // A new install has nothing to reinterpret: no line.
        if (stored && context != null) DiagnosticLog.log(context, "rules", payPerStopLog(flat));
    }

    /**
     * Pay per stop (0.6.12, the pickup counted from 0.6.14), once each, in order: rule C's step, then the pickup's.
     */
    private static void initializePayPerStop(Context context, SharedPreferences prefs) {
        initializeRuleC(context, prefs);
        initializePickupCounted(context, prefs);
    }

    /**
     * Rule C's one line: "pay per stop: minimum pay $13.00 is now a per-stop minimum". From 0.6.14 the pickup step's
     * line ({@link #PICKUP_COUNTED_LOG}) always follows it and says how stops are counted.
     */
    static String payPerStopLog(int flatCents) {
        return "pay per stop: " + (flatCents > 0 ? "minimum pay " + DecisionLog.money(flatCents)
                + " is now a per-stop minimum" : "no pay minimum set");
    }

    /**
     * Pay per stop counts the pickup (0.6.14), once, after rule C's step: every stop Dasher shows counts, the pickup
     * included, so a single order (Dasher's two stops) asks the number twice (the owner, 14 October 2026: "if I say I
     * want $5 per stop then a single pickup and single dropoff dash would require $10"). The saved number is untouched.
     * A stored learned pay best's units become units + 1 (its stop count rises by one under the new count, so its floor
     * stays the accepted pay ÷ that offer's own stops + 1¢), in the learned raise's note too, so the note still matches.
     * With a money minimum or a learned pay best, "minimums since" moves to now ({@link Growth}). One fixed line in the
     * diagnostic log, outside the lock, none on a new install; never Autopilot's runtime.
     */
    private static void initializePickupCounted(Context context, SharedPreferences prefs) {
        if (prefs.getInt(PAY_PER_STOP_SCHEMA, 0) >= PAY_PER_STOP_SCHEMA_NOW) return;
        boolean stored = false;
        synchronized (FilterStore.class) {
            if (prefs.getInt(PAY_PER_STOP_SCHEMA, 0) >= PAY_PER_STOP_SCHEMA_NOW) return;
            for (String key : RULE_KEYS) stored |= prefs.contains(key);
            SharedPreferences.Editor edit = prefs.edit().putInt(PAY_PER_STOP_SCHEMA, PAY_PER_STOP_SCHEMA_NOW);
            int flat = prefs.getInt(FLAT, 0);
            int learnedPay = prefs.getInt(ACCEPTED_PAY, 0);
            if (learnedPay > 0) {
                edit.putInt(ACCEPTED_PAY_UNITS, Math.max(1, prefs.getInt(ACCEPTED_PAY_UNITS, 1)) + 1);
                String note = pickupCountedRaise(prefs.getString(LEARNED_RAISE, null));
                if (note != null) edit.putString(LEARNED_RAISE, note);
                else edit.remove(LEARNED_RAISE);
            }
            if (flat > 0 || prefs.getInt(PER_MILE, 0) > 0 || prefs.getInt(PER_MINUTE, 0) > 0 || learnedPay > 0) {
                policyChangedSince(prefs, edit);
            }
            edit.commit();
        }
        if (stored && context != null) DiagnosticLog.log(context, "rules", PICKUP_COUNTED_LOG);
    }

    /** The learned raise's note with its pay best's units + 1, or null when there is no note or it is unreadable. */
    private static String pickupCountedRaise(String raw) {
        if (raw == null) return null;
        try {
            JSONObject json = new JSONObject(raw);
            if (json.optInt("pay", 0) > 0) json.put("payUnits", Math.max(1, json.optInt("payUnits", 1)) + 1);
            return json.toString();
        } catch (JSONException malformed) { return null; }
    }

    /** The pickup step's one line (0.6.14). */
    static final String PICKUP_COUNTED_LOG = "pay per stop now counts every stop, the pickup included (number "
            + "unchanged, so a single order asks twice what it did)";

    /** "Minimums since" for an install that has none yet (one from before 0.5.1, or a new one): now. */
    private static void stampMinimumsSince(SharedPreferences prefs) {
        if (prefs.contains(MINIMUMS_SINCE)) return;
        synchronized (FilterStore.class) {
            if (!prefs.contains(MINIMUMS_SINCE)) prefs.edit().putLong(MINIMUMS_SINCE, wallClock.getAsLong()).apply();
        }
    }

    /**
     * When the current minimums took effect (wall clock): lines Autopilot decided before it say nothing about them
     * ({@link Growth}).
     */
    static long minimumsSince(Context context) {
        SharedPreferences prefs = prefs(context);
        migrateToModel2(context, prefs);
        initializePayPerStop(context, prefs);
        stampMinimumsSince(prefs);
        return prefs.getLong(MINIMUMS_SINCE, 0);
    }

    /**
     * The stored rules. Autopilot's bar is {@link #BAR_MIN}–{@link #BAR_MAX} while it is on and exactly 100 while it
     * is off; the goal is 70, 50 or 0.
     */
    private static FilterSettings read(SharedPreferences prefs) {
        boolean autopilot = prefs.getBoolean(AUTOPILOT_ON, false);
        int bar = autopilot ? bar(prefs) : FilterSettings.BAR_AT_MINIMUMS;
        FilterSettings rules = new FilterSettings(prefs.getBoolean(ENABLED, false), prefs.getInt(FLAT, 0), prefs.getInt(PER_MILE, 0),
                prefs.getInt(PER_MINUTE, 0), prefs.getInt(MAX_STOPS, 0), autopilot,
                FilterSettings.sanitizedGoal(prefs.getInt(AUTOPILOT_GOAL, FilterSettings.GOAL_DEFAULT)), bar,
                prefs.getBoolean(AREA_MODE, false), prefs.getBoolean(ACCEPTANCE_LEARNING, true),
                // 0.6.62, the clean model: one set of minimums. No learned layer and no Autopilot working minimums.
                AcceptedFloors.NONE, AutopilotAxes.NONE)
                .withTimeAware(prefs.getBoolean(TIME_AWARE, false));
        // 0.6.68: scores and the bar are measured against the best offer you accepted (BestScore).
        return rules.withTimeWeight(TimeScoreRuntime.weight(rules)).withBest(BestScore.percent(rules));
    }

    /**
     * The learner's state: schema 1 (0.6.0) starts it empty and off; schema 2 (0.6.1, the owner, 11 October 2026:
     * learning "should be on by default") turns learning on, once, for 0.6.0 installs too, keeping their bests. From
     * then on the user's own switch decides.
     */
    private static void initializeLearning(SharedPreferences prefs) {
        synchronized (FilterStore.class) {
            int schema = prefs.getInt(LEARNER_SCHEMA, 0);
            if (schema >= LEARNER_SCHEMA_NOW) return;
            SharedPreferences.Editor edit = prefs.edit().putInt(LEARNER_SCHEMA, LEARNER_SCHEMA_NOW)
                    .putBoolean(ACCEPTANCE_LEARNING, true);
            if (schema < 1) {
                edit.putBoolean(AREA_MODE, false).putLong(LEARNING_EPOCH, 1).putLong(MINIMA_REVISION, 0)
                        .remove(ADOPTION);
                writeAccepted(edit, AcceptedFloors.NONE);
            } else {
                // Learning starts now: nothing seen while it was off may teach it.
                advanceEpoch(prefs, edit);
            }
            edit.apply();
        }
    }

    /**
     * Area scoring by default (0.6.27; the owner, 17 October 2026: "it should be on area score mode by default"): a new
     * install, and once an install updating from an earlier version whose user never picked a mode
     * ({@link #AREA_MODE_CHOSEN}), score offers by area. Nothing before 0.6.27 kept whether Strict was picked, so an
     * earlier install's Strict moves to Area once, as Autopilot's and learning's defaults moved earlier installs (one
     * tap in How offers are judged brings Strict back, and from then on it is kept as picked). Runs after the learner's
     * first state (which writes Strict) and before every read of the mode. As the user's own change of mode does, it
     * moves the learner's epoch on; unlike it, "minimums since" and Autopilot's accepted floor stay (not the user's
     * change; hand accepts are rescored under the current rules anyway), and Autopilot's runtime is never called (its
     * lock is taken before this class's): the mode is in the rules key, so a plan made under Strict is stale. One
     * fixed line in the log when the mode moved.
     */
    private static void initializeAreaDefault(Context context, SharedPreferences prefs) {
        if (prefs.getInt(AREA_DEFAULT_SCHEMA, 0) >= AREA_DEFAULT_SCHEMA_NOW) return;
        boolean moved = false;
        synchronized (FilterStore.class) {
            if (prefs.getInt(AREA_DEFAULT_SCHEMA, 0) >= AREA_DEFAULT_SCHEMA_NOW) return;
            SharedPreferences.Editor edit = prefs.edit().putInt(AREA_DEFAULT_SCHEMA, AREA_DEFAULT_SCHEMA_NOW);
            if (areaModeByDefault && !prefs.getBoolean(AREA_MODE_CHOSEN, false)
                    && !prefs.getBoolean(AREA_MODE, false)) {
                edit.putBoolean(AREA_MODE, true);
                advanceEpoch(prefs, edit);
                moved = true;
            }
            edit.commit();
        }
        if (moved && context != null) DiagnosticLog.log(context, "rules", AREA_BY_DEFAULT_LOG);
    }

    /** The area default's one line (0.6.27). */
    static final String AREA_BY_DEFAULT_LOG = "area scoring on by default (How offers are judged chooses Strict)";

    /**
     * Autopilot on by default (0.6.2; the owner, 12 October 2026: Autopilot "should be on by default"): a new install,
     * and once an install updating from an earlier version whatever it had, get Autopilot on with its stored goal (the
     * suggested one when none was chosen: 70% then, pay first from 0.6.18, {@link #initializeGoalDefault}) and the bar
     * at exactly the minimums. Nothing else changes: not the
     * minimums, "minimums since" or whether the goal was asked (the goal chooser still asks
     * once, with Autopilot already on). It makes no jump: Autopilot moves the bar from 100% only by its own commits, at
     * its safe points, and plans nothing before the current notice is accepted. Runs after the model-2 migration
     * (which writes it off) and before every read of the switch. It writes prefs, forgets any goal state left from an
     * earlier time Autopilot was on, and logs one fixed line, never calling Autopilot's runtime (whose lock is taken
     * before this class's); the app was just installed or updated, so the runtime holds no plan of its own yet.
     */
    private static void initializeAutopilot(Context context, SharedPreferences prefs) {
        initializeAutopilotOn(context, prefs);
        initializeGoalDefault(context, prefs);
        forgetGrowSwitch(prefs);
    }

    /**
     * "Let my minimums grow" went with the growth it switched (0.6.21, the owner: "mins should grow as we accept offers
     * with higher mins when adaptive / learned mins is on. autopilot is the buffer"): a stored choice is removed, once.
     */
    private static void forgetGrowSwitch(SharedPreferences prefs) {
        if (!prefs.contains(RETIRED_AUTOPILOT_GROW)) return;
        synchronized (FilterStore.class) {
            prefs.edit().remove(RETIRED_AUTOPILOT_GROW).apply();
        }
    }

    private static void initializeAutopilotOn(Context context, SharedPreferences prefs) {
        if (prefs.getInt(AUTOPILOT_SCHEMA, 0) >= AUTOPILOT_SCHEMA_NOW) return;
        boolean turnedOn = false;
        synchronized (FilterStore.class) {
            if (prefs.getInt(AUTOPILOT_SCHEMA, 0) >= AUTOPILOT_SCHEMA_NOW) return;
            SharedPreferences.Editor edit = prefs.edit().putInt(AUTOPILOT_SCHEMA, AUTOPILOT_SCHEMA_NOW);
            if (autopilotOnByDefault && !prefs.getBoolean(AUTOPILOT_ON, false)) {
                edit.putBoolean(AUTOPILOT_ON, true).putInt(AUTOPILOT_BAR, FilterSettings.BAR_AT_MINIMUMS)
                        .putInt(AUTOPILOT_GOAL, FilterSettings.sanitizedGoal(
                                prefs.getInt(AUTOPILOT_GOAL, FilterSettings.GOAL_DEFAULT)));
                turnedOn = true;
            }
            edit.commit();
        }
        if (!turnedOn || context == null) return;
        // As turning it on does: no recovery or stall correction left from an earlier time it was on (outside this
        // class's lock; Autopilot's store takes no other).
        AutopilotStore.resetGoalState(context);
        DiagnosticLog.log(context, "autopilot", AutopilotText.LOG_ON_BY_DEFAULT);
    }

    /**
     * Pay first is the default goal (0.6.18; the owner, 14 October 2026: "no reason auto pilot should have dropped to
     * %50 when the latest order is above that... it's goal is to arm wrestle with the dispatch algorithm to ratchet up
     * earnings", then "Earnings first"). Once only, after the model-2 migration and the Autopilot default (which write a
     * goal where none is stored): a goal the user picked stays; any other becomes pay first.
     * <p>Which goal the user picked (best judgment, as nothing before 0.6.18 kept it): one marked chosen
     * ({@link #AUTOPILOT_GOAL_CHOSEN}), and a stored 50% or pay first, which only the goal chooser could ever set (they
     * are marked chosen now; a new install's pay first is written with this step done, by the model-2 migration, and is
     * not). A stored 70% is the suggested goal: 0.5.0's migration wrote it into every install, 0.6.2
     * turned Autopilot on with it, the chooser came with it checked and Not now or Back kept it ("asked" is set by those
     * as much as by a pick, and by turning Autopilot off), so a 70% the user tapped cannot be told from one they only
     * kept; it moves to pay first, which the owner's decision is for, and notice 26 says so (one tap in the chooser
     * brings 70% back, and from then on it is marked chosen). A new install simply has pay first.
     * <p>The goal-relative state (recovering, the stall correction) goes with the old goal; the accepted floor stays (it
     * restarts only at the user's own change) and Autopilot's runtime is never called (its lock is taken before this
     * class's): the stored goal is in the rules key, so a plan for the old goal is stale. One fixed line in the log when
     * a goal moved.
     */
    private static void initializeGoalDefault(Context context, SharedPreferences prefs) {
        if (prefs.getInt(GOAL_DEFAULT_SCHEMA, 0) >= GOAL_DEFAULT_SCHEMA_NOW) return;
        int moved = -1;
        synchronized (FilterStore.class) {
            if (prefs.getInt(GOAL_DEFAULT_SCHEMA, 0) >= GOAL_DEFAULT_SCHEMA_NOW) return;
            SharedPreferences.Editor edit = prefs.edit().putInt(GOAL_DEFAULT_SCHEMA, GOAL_DEFAULT_SCHEMA_NOW);
            boolean stored = prefs.contains(AUTOPILOT_GOAL);
            int goal = stored ? prefs.getInt(AUTOPILOT_GOAL, FilterSettings.GOAL_DEFAULT) : FilterSettings.GOAL_DEFAULT;
            if (prefs.getBoolean(AUTOPILOT_GOAL_CHOSEN, false)) {
                // The user's pick stands.
            } else if (stored && (goal == FilterSettings.GOAL_TIER || goal == FilterSettings.GOAL_PAY_FIRST)) {
                edit.putBoolean(AUTOPILOT_GOAL_CHOSEN, true);
            } else {
                edit.putInt(AUTOPILOT_GOAL, FilterSettings.GOAL_DEFAULT);
                int was = FilterSettings.sanitizedGoal(goal);
                if (stored && was != FilterSettings.GOAL_DEFAULT) moved = was;
            }
            edit.commit();
        }
        if (moved < 0 || context == null) return;
        // As a change of goal does: no recovery or stall correction toward the old goal (outside this class's lock).
        AutopilotStore.resetGoalState(context);
        DiagnosticLog.log(context, "autopilot", AutopilotText.logGoalDefault(moved));
    }

    /** Whether the user picked the stored goal themselves (0.6.18, {@link #AUTOPILOT_GOAL_CHOSEN}). */
    static boolean goalChosen(Context context) {
        SharedPreferences prefs = prefs(context);
        migrateToModel2(context, prefs);
        initializePayPerStop(context, prefs);
        initializeAutopilot(context, prefs);
        return prefs.getBoolean(AUTOPILOT_GOAL_CHOSEN, false);
    }

    private static AcceptedFloors accepted(SharedPreferences prefs) {
        if (prefs.getInt(LEARNER_SCHEMA, 0) < 1) return AcceptedFloors.NONE;
        return new AcceptedFloors(prefs.getInt(ACCEPTED_PAY, 0), prefs.getInt(ACCEPTED_PAY_UNITS, 1),
                prefs.getInt(ACCEPTED_MILE_PAY, 0),
                Double.longBitsToDouble(prefs.getLong(ACCEPTED_MILES, 0)),
                prefs.getInt(ACCEPTED_MINUTE_PAY, 0), prefs.getInt(ACCEPTED_MINUTES, 0));
    }

    private static void writeAccepted(SharedPreferences.Editor edit, AcceptedFloors accepted) {
        edit.putInt(ACCEPTED_PAY, accepted.highestPayCents).putInt(ACCEPTED_PAY_UNITS, accepted.payUnits)
                .putInt(ACCEPTED_MILE_PAY, accepted.milePay)
                .putLong(ACCEPTED_MILES, Double.doubleToLongBits(accepted.miles))
                .putInt(ACCEPTED_MINUTE_PAY, accepted.minutePay).putInt(ACCEPTED_MINUTES, accepted.minutes);
    }

    private static long advanceEpoch(SharedPreferences prefs, SharedPreferences.Editor edit) {
        long next = prefs.getLong(LEARNING_EPOCH, 0) + 1;
        edit.putLong(LEARNING_EPOCH, next);
        return next;
    }

    private static long minimaChanged(SharedPreferences prefs, SharedPreferences.Editor edit) {
        long next = minimaRevised(prefs, edit);
        advanceEpoch(prefs, edit);
        return next;
    }

    /**
     * The user's own knob or badge: the revision moves (so an older Adopt can no longer be undone over it), but an
     * offer on screen can still teach. Its lesson is that offer's own figures, whatever the minimums now say (the
     * owner's 11 October report: a knob stepped over a $14.40 offer he then accepted, and it taught nothing).
     */
    private static long minimaRevised(SharedPreferences prefs, SharedPreferences.Editor edit) {
        long next = prefs.getLong(MINIMA_REVISION, 0) + 1;
        edit.putLong(MINIMA_REVISION, next).remove(ADOPTION);
        return next;
    }

    private static void policyChangedSince(SharedPreferences prefs, SharedPreferences.Editor edit) {
        edit.putLong(MINIMUMS_SINCE, Math.max(wallClock.getAsLong(), prefs.getLong(MINIMUMS_SINCE, 0) + 1));
    }

    /** The stored bar held to {@link #BAR_MIN}–{@link #BAR_MAX}; 100 when none is stored. */
    private static int bar(SharedPreferences prefs) {
        return clamp(prefs.getInt(AUTOPILOT_BAR, FilterSettings.BAR_AT_MINIMUMS), BAR_MIN, BAR_MAX);
    }

    /**
     * Removes an extra-stop fee saved by an older version, once; nothing takes its value, which meant something no
     * rule of 0.5.0 means (max stops is what limits stacked orders now). A fee that was set is noted in the diagnostic
     * log and the status, and the homepage says so once; if it was the only rule, auto-decline is paused in the same
     * edit, so the page never shows an active filter that filters nothing. A fee of 0 was never a rule and goes
     * silently.
     */
    private static void retireExtraStopFee(Context context, SharedPreferences prefs) {
        if (!prefs.contains(RETIRED_EXTRA_STOP_FEE)) return;
        Object saved;
        boolean paused = false;
        synchronized (FilterStore.class) {
            if (!prefs.contains(RETIRED_EXTRA_STOP_FEE)) return;
            saved = prefs.getAll().get(RETIRED_EXTRA_STOP_FEE);
            SharedPreferences.Editor edit = prefs.edit().remove(RETIRED_EXTRA_STOP_FEE);
            if (saved instanceof Integer && (Integer) saved > 0) {
                FilterSettings left = read(prefs);
                paused = left.enabled && !left.hasAnyRule();
                if (paused) edit.putBoolean(ENABLED, false);
                String notice = "Your " + DecisionLog.money((Integer) saved) + " extra-stop fee was removed; it is "
                        + "not a rule any more. Use Max stops to limit stacked orders."
                        + (paused ? " It was your only rule, so auto-decline is paused." : "");
                edit.putString(STOP_FEE_NOTICE, notice).putString(LAST_STATUS, stamped(notice));
            }
            edit.apply();
        }
        if (!(saved instanceof Integer) || (Integer) saved <= 0) return;
        DiagnosticLog.log(context, "rules", "the old extra-stop fee of " + DecisionLog.money((Integer) saved)
                + " was retired; it is not a rule any more (max stops limits stacked orders)"
                + (paused ? "; no rule was left, so auto-decline was paused" : ""));
    }

    /**
     * The note about a retired extra-stop fee, once: it is forgotten as it is taken, so the homepage shows it the first
     * time it opens after the update and never again. Null when there is none.
     */
    static String takeStopFeeNotice(Context context) {
        SharedPreferences prefs = prefs(context);
        synchronized (FilterStore.class) {
            String notice = prefs.getString(STOP_FEE_NOTICE, null);
            if (notice != null) prefs.edit().remove(STOP_FEE_NOTICE).apply();
            return notice;
        }
    }

    // ---- The 0.5.0 migration (rules model 2) ----

    /**
     * Moves stored rules to model 2, once; again only if an older version wrote a retired key since (a downgrade and
     * upgrade). Idempotent, and crash-safe: everything it changes in prefs "offer_filter" is one edit applied at once,
     * so a crash leaves either the old rules (and this runs again from them) or the new ones. The retired hand-decline
     * record is deleted before that edit, so no crash can leave it behind.
     *
     * <ul>
     *   <li>Per stop is folded into minimum pay as {@code min(100000, max(flat, 2 × per stop))}: a single order (two
     *       stops) is judged exactly as before.</li>
     *   <li>The old minimums scale is built into each money minimum, rounded up so nothing gets looser:
     *       {@code ⌈x × scale ÷ 100⌉}, at most 100000; 0 stays off.</li>
     *   <li>The 25 {@link #RETIRED_KEYS} are removed.</li>
     *   <li>Auto-decline is paused when it was on and no rule is left; auto-accept is turned off once when a retired
     *       rule or learned value was in use, the scale was not 100, or only max stops is left.</li>
     *   <li>Autopilot starts off, goal 70, bar 100 (each only if absent); from 0.6.2 {@link #initializeAutopilot}
     *       then turns it on, once.</li>
     *   <li>An install that had rules gets one "rules" log line, and a notice ({@link #peekModelNotice}) and status
     *       when the meaning of its rules changed; its minimums take effect now ({@link #minimumsSince}).</li>
     * </ul>
     */
    static void migrateToModel2(Context context, SharedPreferences prefs) {
        if (!needsModel2(prefs)) return;
        Migration done;
        synchronized (FilterStore.class) {
            if (!needsModel2(prefs)) return;
            done = Migration.of(prefs.getAll());
            try {
                context.deleteSharedPreferences(RETIRED_MANUAL_DECLINES);
            } catch (RuntimeException unavailable) {
                // Nothing reads it any more; a file that cannot be deleted now is harmless.
            }
            SharedPreferences.Editor edit = prefs.edit();
            done.writeTo(edit);
            if (!done.fresh) edit.putLong(MINIMUMS_SINCE, wallClock.getAsLong());
            Runnable interrupt = migrationInterruptForTests;
            if (interrupt != null) interrupt.run();
            edit.apply();
        }
        if (!done.fresh) DiagnosticLog.log(context, "rules", done.logLine());
    }

    /** Stored values are not yet model 2, or an older version wrote a retired key since. */
    private static boolean needsModel2(SharedPreferences prefs) {
        if (prefs.getInt(RULES_MODEL, 1) < MODEL) return true;
        for (String key : RETIRED_KEYS) {
            if (prefs.contains(key)) return true;
        }
        return false;
    }

    /** What the 0.5.0 migration finds in stored values and makes of them: exact integer arithmetic only. */
    static final class Migration {
        /** Nothing about rules was ever stored: nothing to tell the user and nothing to log. */
        final boolean fresh;
        final boolean enabled;
        final int flat;
        final int mile;
        final int minute;
        final int maxStops;
        final int perStop;
        final int perItem;
        final int hotspot;
        /** The old minimums scale, 1–200 (100 when none was stored). */
        final int scale;
        final boolean rising;
        final boolean area;
        /** A learned value of the adaptive minimum was stored. */
        final boolean learned;
        final boolean autoAcceptWasOn;
        /** Minimum pay with per stop folded in, before the scale is built in. */
        final int foldedFlat;
        final int newFlat;
        final int newMile;
        final int newMinute;
        /** A retired rule or learned value was in use, or the scale was not 100: the rules' meaning changed. */
        final boolean retiredInUse;
        final boolean autoAcceptOff;
        final boolean paused;
        /** Autopilot settings already stored (a downgrade and upgrade): kept as they are. */
        private final boolean storedAutopilot;
        private final boolean storedGoal;
        private final boolean storedBar;
        /** The pay-per-stop step already stored (a downgrade and upgrade): never moved back. */
        private final int storedPayPerStop;

        private Migration(Map<String, ?> stored) {
            boolean anyRule = false;
            for (String key : RULE_KEYS) anyRule |= stored.containsKey(key);
            boolean anyRetired = false;
            for (String key : RETIRED_KEYS) anyRetired |= stored.containsKey(key);
            boolean anyLearned = false;
            for (String key : LEARNED_KEYS) anyLearned |= stored.containsKey(key);
            fresh = !anyRule && !anyRetired;
            enabled = bool(stored.get(ENABLED));
            flat = money(stored.get(FLAT));
            mile = money(stored.get(PER_MILE));
            minute = money(stored.get(PER_MINUTE));
            maxStops = Math.max(0, integer(stored.get(MAX_STOPS), 0));
            perStop = money(stored.get(PER_STOP));
            perItem = money(stored.get(PER_ITEM));
            hotspot = Math.max(0, integer(stored.get(HOTSPOT_PROXIMITY), 0));
            // A scale that is missing or not a number was never a scale: exactly the minimums.
            scale = clamp(integer(stored.get(MINIMUM_SCALE), FilterSettings.BAR_AT_MINIMUMS), 1, 200);
            rising = bool(stored.get(RISING_OFFERS));
            area = bool(stored.get(SCORE_BY_AREA));
            learned = anyLearned;
            autoAcceptWasOn = bool(stored.get(AUTO_ACCEPT));
            foldedFlat = perStop > 0 ? (int) Math.min(FilterSettings.MOST_CENTS, Math.max(flat, 2L * perStop)) : flat;
            newFlat = bake(foldedFlat, scale);
            newMile = bake(mile, scale);
            newMinute = bake(minute, scale);
            retiredInUse = perStop > 0 || perItem > 0 || hotspot > 0 || rising || area || learned
                    || scale != FilterSettings.BAR_AT_MINIMUMS;
            boolean moneyLeft = newFlat > 0 || newMile > 0 || newMinute > 0;
            autoAcceptOff = autoAcceptWasOn && (retiredInUse || (!moneyLeft && maxStops > 0));
            paused = enabled && !moneyLeft && maxStops == 0;
            storedAutopilot = stored.containsKey(AUTOPILOT_ON);
            storedGoal = stored.containsKey(AUTOPILOT_GOAL);
            storedBar = stored.containsKey(AUTOPILOT_BAR);
            storedPayPerStop = integer(stored.get(PAY_PER_STOP_SCHEMA), 0);
        }

        /** The migration of these stored values (prefs "offer_filter", as {@code getAll()} returns them). */
        static Migration of(Map<String, ?> stored) {
            return new Migration(stored);
        }

        /** The scale built into a minimum, rounded up to a whole cent: {@code ⌈x × scale ÷ 100⌉}, at most 100000. */
        static int bake(int cents, int scale) {
            if (cents <= 0) return 0;
            return (int) Math.min(FilterSettings.MOST_CENTS, (cents * (long) scale + 99) / 100);
        }

        /** The learning was on or left values behind: the adaptive minimum is what retires. */
        boolean adaptive() {
            return rising || learned;
        }

        /** The user is told what changed (and the status says so). */
        boolean notice() {
            return !fresh && (retiredInUse || autoAcceptOff || paused);
        }

        private void writeTo(SharedPreferences.Editor edit) {
            if (!fresh) edit.putInt(FLAT, newFlat).putInt(PER_MILE, newMile).putInt(PER_MINUTE, newMinute);
            for (String key : RETIRED_KEYS) edit.remove(key);
            if (paused) edit.putBoolean(ENABLED, false);
            if (autoAcceptOff) edit.putBoolean(AUTO_ACCEPT, false);
            // Only when absent: a downgrade and upgrade keeps the Autopilot settings it had.
            if (!storedAutopilot) edit.putBoolean(AUTOPILOT_ON, false);
            // A goal written here is the default (pay first from 0.6.18), never the user's pick: nothing for the goal
            // step to move or keep.
            if (!storedGoal) {
                edit.putInt(AUTOPILOT_GOAL, FilterSettings.GOAL_DEFAULT)
                        .putInt(GOAL_DEFAULT_SCHEMA, GOAL_DEFAULT_SCHEMA_NOW);
            }
            if (!storedBar) edit.putInt(AUTOPILOT_BAR, FilterSettings.BAR_AT_MINIMUMS);
            edit.putInt(RULES_MODEL, MODEL);
            // Rules moved to model 2 here are judged per stop from the start (0.6.12): their notice and line say what
            // changed, and the minimums' time is stamped with them; rule C's step has nothing left to say. The pickup
            // step (0.6.14) still runs after and says that every stop now counts.
            // A phone that went back to an older version and forward again keeps the step it had: the pickup step
            // runs once only.
            edit.putInt(PAY_PER_STOP_SCHEMA, Math.max(storedPayPerStop, PAY_PER_STOP_SCHEMA_RULE_C));
            if (notice()) {
                edit.putString(MODEL_NOTICE, noticeJson())
                        .putString(LAST_STATUS, stamped("Rules simplified for " + RELEASE));
            }
        }

        /**
         * The notice's facts: {area, adaptive, perStop, foldedFlat, flatBefore, buffer (the old scale), newFlat,
         * newMile, newMinute, perItem, hotspot, autoAcceptOff, paused}, money in cents.
         */
        String noticeJson() {
            try {
                return new JSONObject().put("area", area).put("adaptive", adaptive()).put("perStop", perStop)
                        .put("foldedFlat", foldedFlat).put("flatBefore", flat).put("buffer", scale)
                        .put("newFlat", newFlat).put("newMile", newMile).put("newMinute", newMinute)
                        .put("perItem", perItem).put("hotspot", hotspot).put("autoAcceptOff", autoAcceptOff)
                        .put("paused", paused).toString();
            } catch (JSONException impossible) {
                return "{}";
            }
        }

        /**
         * One fixed-words line for the diagnostic log, e.g. "rules model 2: flat 1950 -> 2040 (per stop 1275 folded,
         * buffer 80% built in); mile 500 -> 400; minute 60 -> 48; retired: per item 1790, score by area, adaptive
         * (learned values cleared), hotspot no; auto-accept turned off; paused no".
         */
        String logLine() {
            List<String> why = new ArrayList<>();
            if (perStop > 0) why.add("per stop " + perStop + " folded");
            if (scale != FilterSettings.BAR_AT_MINIMUMS) why.add("buffer " + scale + "% built in");
            return "rules model " + MODEL + ": flat " + flat + " -> " + newFlat
                    + (why.isEmpty() ? "" : " (" + String.join(", ", why) + ")")
                    + "; mile " + mile + " -> " + newMile + "; minute " + minute + " -> " + newMinute
                    + "; retired: per item " + (perItem > 0 ? String.valueOf(perItem) : "no")
                    + ", score by area" + (area ? "" : " no")
                    + ", adaptive" + (adaptive() ? " (learned values cleared)" : " no")
                    + ", hotspot " + (hotspot > 0 ? String.valueOf(hotspot) : "no")
                    + "; auto-accept " + (autoAcceptOff ? "turned off" : "unchanged")
                    + "; paused " + (paused ? "yes" : "no");
        }

        private static int money(Object value) {
            return clamp(integer(value, 0), 0, FilterSettings.MOST_CENTS);
        }

        /** A stored whole number; anything else (absent, or a type no version wrote here) is {@code otherwise}. */
        private static int integer(Object value, int otherwise) {
            if (value instanceof Integer) return (Integer) value;
            if (value instanceof Long) {
                return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, (Long) value));
            }
            return otherwise;
        }

        private static boolean bool(Object value) {
            return Boolean.TRUE.equals(value);
        }
    }

    /** The release whose migration this is, as its notice and status say. */
    private static final String RELEASE = "0.5.0";

    /**
     * What the 0.5.0 migration changed, as the JSON {@link Migration#noticeJson} describes, until
     * {@link #dismissModelNotice}; null when there is nothing to tell. It survives the homepage being recreated.
     */
    static String peekModelNotice(Context context) {
        SharedPreferences prefs = prefs(context);
        migrateToModel2(context, prefs);
        initializePayPerStop(context, prefs);
        return prefs.getString(MODEL_NOTICE, null);
    }

    /** The user answered the notice: it is not shown again. */
    static void dismissModelNotice(Context context) {
        SharedPreferences prefs = prefs(context);
        synchronized (FilterStore.class) {
            if (prefs.contains(MODEL_NOTICE)) prefs.edit().remove(MODEL_NOTICE).apply();
        }
    }

    // ---- The user's rules ----

    /**
     * Saves the user's rules: auto-decline on or off, the three money minimums and max stops, nothing else. Autopilot's
     * switch, goal and bar are never written here ({@link #setAutopilot}, {@link #commitAutopilotBar}), so this can
     * never put back a bar Autopilot has since moved. Values saved here are already model 2: a pending migration runs
     * first, so they are never folded or scaled again. A change of minimum pay, per mile or per minute moves "minimums
     * since" ({@link #minimumsSince}).
     */
    static void save(Context context, FilterSettings settings) {
        save(context, null, settings);
    }

    /**
     * Saves the user's change from {@code base} (the rules as loaded when the change was made) to {@code next}: only
     * the fields it changed are written, so a change made from a copy loaded before another write of the minimums (a
     * growth's Undo; a growth until 0.6.20) never puts the old ones back (pausing writes only the switch; one knob only
     * its own minimum). A null {@code base} writes every field, as {@link #save(Context, FilterSettings)} does.
     */
    static void save(Context context, FilterSettings base, FilterSettings next) {
        SharedPreferences prefs = prefs(context);
        migrateToModel2(context, prefs);
        initializePayPerStop(context, prefs);
        initializeAutopilot(context, prefs);
        initializeLearning(prefs);
        initializeAreaDefault(context, prefs);
        synchronized (FilterStore.class) {
            FilterSettings stored = read(prefs);
            SharedPreferences.Editor edit = prefs.edit();
            if (base == null || next.enabled != base.enabled) edit.putBoolean(ENABLED, next.enabled);
            boolean learning = base == null || next.acceptanceLearning != base.acceptanceLearning
                    ? next.acceptanceLearning : stored.acceptanceLearning;
            boolean area = base == null || next.scoreByArea != base.scoreByArea ? next.scoreByArea : stored.scoreByArea;
            boolean time = base == null || next.timeAware != base.timeAware ? next.timeAware : stored.timeAware;
            edit.putBoolean(TIME_AWARE, time);
            edit.putBoolean(ACCEPTANCE_LEARNING, learning).putBoolean(AREA_MODE, area);
            boolean enabled = base == null || next.enabled != base.enabled ? next.enabled : stored.enabled;
            if (enabled != stored.enabled || learning != stored.acceptanceLearning || area != stored.scoreByArea || time != stored.timeAware) {
                advanceEpoch(prefs, edit);
            }
            if (learning != stored.acceptanceLearning || area != stored.scoreByArea || time != stored.timeAware) {
                policyChangedSince(prefs, edit);
            }
            int flat = base == null || next.flatCents != base.flatCents ? next.flatCents : stored.flatCents;
            int mile = base == null || next.perMileCents != base.perMileCents ? next.perMileCents : stored.perMileCents;
            int minute = base == null || next.perMinuteCents != base.perMinuteCents ? next.perMinuteCents
                    : stored.perMinuteCents;
            edit.putInt(FLAT, flat).putInt(PER_MILE, mile).putInt(PER_MINUTE, minute);
            if (base == null || next.maxStops != base.maxStops) edit.putInt(MAX_STOPS, next.maxStops);
            if (flat != stored.flatCents || mile != stored.perMileCents || minute != stored.perMinuteCents
                    || !prefs.contains(MINIMUMS_SINCE)) {
                edit.putLong(MINIMUMS_SINCE, wallClock.getAsLong());
                minimaRevised(prefs, edit);
            }
            int maxStops = base == null || next.maxStops != base.maxStops ? next.maxStops : stored.maxStops;
            if (flat != stored.flatCents || mile != stored.perMileCents || minute != stored.perMinuteCents
                    || maxStops != stored.maxStops || learning != stored.acceptanceLearning || area != stored.scoreByArea || time != stored.timeAware) {
                // The user's new requirements must be visible immediately, not hidden behind an old working shape.
                // An offer already on screen may still teach when the user subsequently accepts it.
                edit.remove(AUTOPILOT_AXES).remove(AUTOPILOT_AXES_PENDING).remove(AUTOPILOT_RESUME_BAR);
                endAutopilotHistory(prefs, edit, wallClock.getAsLong());
            }
            edit.apply();
        }
    }

    // ---- Autopilot's switch, goal and bar ----

    /**
     * Turns Autopilot on or off with {@code goal} (70, 50 or 0; anything else is pay first), the user's choice; the goal
     * now counts as asked. Turning it on (only a pick in the goal chooser does) also marks the goal chosen (0.6.18);
     * turning it off keeps whatever was. Turning it off puts the bar back at exactly the minimums at once; turning it on
     * from off starts the bar there too, and with Autopilot already on (a new goal) the bar stays until Autopilot moves
     * it.
     */
    static void setAutopilot(Context context, boolean on, int goal) {
        SharedPreferences prefs = prefs(context);
        migrateToModel2(context, prefs);
        initializePayPerStop(context, prefs);
        // The default first, so a choice made before the rules were ever loaded is the one that stands.
        initializeAutopilot(context, prefs);
        synchronized (FilterStore.class) {
            boolean wasOn = prefs.getBoolean(AUTOPILOT_ON, false);
            SharedPreferences.Editor edit = prefs.edit().putBoolean(AUTOPILOT_ON, on)
                    .putInt(AUTOPILOT_GOAL, FilterSettings.sanitizedGoal(goal))
                    .putBoolean(AUTOPILOT_GOAL_ASKED, true);
            if (on) edit.putBoolean(AUTOPILOT_GOAL_CHOSEN, true);
            if (on != wasOn) {
                // A toggle cancels unconfirmed observations. A choice already confirmed while Autopilot was on
                // remains pending across a same-goal pause, ready for the next safe point after resuming.
                edit.putLong(AUTOPILOT_AXES_EPOCH, prefs.getLong(AUTOPILOT_AXES_EPOCH, 0) + 1);
                if (!on) {
                    edit.putInt(AUTOPILOT_RESUME_BAR, bar(prefs));
                    edit.putInt(AUTOPILOT_BAR, FilterSettings.BAR_AT_MINIMUMS);
                } else {
                    boolean shaped = !AutopilotAxes.decode(prefs.getString(AUTOPILOT_AXES, "")).isEmpty()
                            || pendingAutopilotAxes(context) != null;
                    edit.putInt(AUTOPILOT_BAR, shaped
                            ? clamp(prefs.getInt(AUTOPILOT_RESUME_BAR, FilterSettings.BAR_AT_MINIMUMS), BAR_MIN, BAR_MAX)
                            : FilterSettings.BAR_AT_MINIMUMS);
                }
            }
            if (FilterSettings.sanitizedGoal(prefs.getInt(AUTOPILOT_GOAL, FilterSettings.GOAL_DEFAULT))
                    != FilterSettings.sanitizedGoal(goal)) {
                edit.remove(AUTOPILOT_AXES).remove(AUTOPILOT_AXES_PENDING).remove(AUTOPILOT_RESUME_BAR);
                endAutopilotHistory(prefs, edit, wallClock.getAsLong());
                advanceAutopilotEvidence(prefs, edit);
                if (on && !wasOn) edit.putInt(AUTOPILOT_BAR, FilterSettings.BAR_AT_MINIMUMS);
            }
            edit.apply();
        }
    }

    /** Whether the goal chooser was answered (or Autopilot set) at least once. */
    static boolean goalAsked(Context context) {
        return prefs(context).getBoolean(AUTOPILOT_GOAL_ASKED, false);
    }

    static void setGoalAsked(Context context, boolean asked) {
        prefs(context).edit().putBoolean(AUTOPILOT_GOAL_ASKED, asked).apply();
    }

    /**
     * Autopilot moves the bar from {@code expected} to {@code next}: compare-and-set, under the same lock as every
     * other rules write, with one apply. Nothing happens (false) when Autopilot is off, the stored bar is no longer
     * {@code expected} (as {@link #load} reads it), or {@code next} is outside {@link #BAR_MIN}–{@link #BAR_MAX}. It
     * changes nothing else: no rule save, no replay, no rescan; the next read simply loads the new bar.
     */
    static boolean commitAutopilotBar(Context context, int expected, int next) {
        if (next < BAR_MIN || next > BAR_MAX) return false;
        SharedPreferences prefs = prefs(context);
        migrateToModel2(context, prefs);
        initializePayPerStop(context, prefs);
        initializeAutopilot(context, prefs);
        synchronized (FilterStore.class) {
            if (!prefs.getBoolean(AUTOPILOT_ON, false) || bar(prefs) != expected) return false;
            prefs.edit().putInt(AUTOPILOT_BAR, next).apply();
            return true;
        }
    }

    /** Snapshot guard for a history-derived repair; a consent transition invalidates the plan, not its history. */
    static final class AutopilotReconciliation {
        final FilterSettings rules;
        final long epoch, consentAt, historySince;
        final int consentVersion;

        private AutopilotReconciliation(FilterSettings rules, SharedPreferences prefs, SharedPreferences consent) {
            this.rules = rules;
            epoch = prefs.getLong(AUTOPILOT_AXES_EPOCH, 0);
            historySince = prefs.getLong(AUTOPILOT_HISTORY_SINCE, 0);
            consentAt = consent.getLong(Consent.ACCEPTED_AT, 0);
            consentVersion = consent.getInt(Consent.ACCEPTED_VERSION, 0);
        }

        boolean matches(Context context) {
            SharedPreferences prefs = prefs(context);
            SharedPreferences consent = context.getSharedPreferences(Consent.PREFS, Context.MODE_PRIVATE);
            FilterSettings now = read(prefs);
            return Consent.accepted(context) && now.autopilot && rules.rulesKey().equals(now.rulesKey())
                    && rules.minimumScalePercent == now.minimumScalePercent
                    && epoch == prefs.getLong(AUTOPILOT_AXES_EPOCH, 0)
                    && historySince == prefs.getLong(AUTOPILOT_HISTORY_SINCE, 0)
                    && consentAt == consent.getLong(Consent.ACCEPTED_AT, 0)
                    && consentVersion == consent.getInt(Consent.ACCEPTED_VERSION, 0);
        }
    }

    static AutopilotReconciliation captureAutopilotReconciliation(Context context) {
        load(context);
        synchronized (FilterStore.class) {
            if (!Consent.accepted(context)) return null;
            SharedPreferences prefs = prefs(context);
            FilterSettings rules = read(prefs);
            return !rules.autopilot ? null : new AutopilotReconciliation(rules, prefs,
                    context.getSharedPreferences(Consent.PREFS, Context.MODE_PRIVATE));
        }
    }

    /** Called only with unchanged history at the scanner's normal safe point. No saved or learned knob is changed. */
    static boolean commitReconciledAutopilot(Context context, AutopilotReconciliation guard,
                                            AutopilotAxes axes, int bar) {
        synchronized (FilterStore.class) {
            if (guard == null || axes == null || axes.isEmpty() || bar < BAR_MIN || bar > BAR_MAX
                    || !guard.matches(context) || pendingAutopilotAxes(context) != null) return false;
            prefs(context).edit().putString(AUTOPILOT_AXES, axes.encode()).putInt(AUTOPILOT_BAR, bar).apply();
            return true;
        }
    }

    // ---- Prospective personal acceptances calibrate Autopilot's independent working axes (0.6.29) ----

    /** Live, one-use evidence. A restart never reconstructs an unconfirmed acceptance from history. */
    static final class AutopilotPermit {
        final long epoch, consentAt, observedAt, sequence;
        final int consentVersion;
        final OfferSnapshot observed;
        private boolean consumed;
        /** The offer's Autopilot score as its latest decision showed it (0.6.40); -1 until one was worked out. */
        private volatile int seenScore = -1;
        private volatile TimeScore.Weight seenTimeWeight = TimeScore.Weight.NONE;

        /** This showing's latest decision scored it {@code score} (-1, not worked out, keeps the last known one). */
        void noteScore(int score, FilterSettings rules) {
            if (score >= 0) {
                seenTimeWeight = rules.timeWeight;
                seenScore = score;
            } else if (seenScore < 0) seenTimeWeight = rules.timeWeight;
        }

        private AutopilotPermit(SharedPreferences prefs, SharedPreferences consent, OfferSnapshot observed) {
            epoch = prefs.getLong(AUTOPILOT_AXES_EPOCH, 0);
            consentVersion = consent.getInt(Consent.ACCEPTED_VERSION, 0);
            consentAt = consent.getLong(Consent.ACCEPTED_AT, 0);
            observedAt = SystemClock.elapsedRealtime();
            sequence = ++autopilotObservationSequence;
            this.observed = observed;
        }
    }

    /**
     * Captured only at the first observation of a standalone offer, independently of the Learn switch; never while
     * auto-decline is paused (0.6.35: a paused offer's score shows, and taking it by hand moves no minimum).
     */
    static AutopilotPermit captureAutopilotAcceptance(Context context, OfferSnapshot observed, boolean skipped) {
        // 0.6.62: an accept sets the minimums themselves (recordConfirmedManualAcceptance); no working minimums.
        if (observed != null) return null;
        load(context);
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            FilterSettings rules = read(prefs);
            // A paused auto-decline still learns from your own accepts (0.6.59): a pause stops taps, not lessons.
            if (!Consent.accepted(context) || !rules.autopilot || !rules.hasMonetaryRule()
                    || rules.maxStops > 0 && observed.stops != null && observed.stops > rules.maxStops) return null;
            return new AutopilotPermit(prefs, context.getSharedPreferences(Consent.PREFS, Context.MODE_PRIVATE), observed);
        }
    }

    enum AutopilotAcceptance { QUEUED, OFF, STALE, UNKNOWN }

    /** A confirmed acceptance staged as one atomic update; its effective values do not change until a safe point. */
    static final class PendingAutopilotAxes {
        final AutopilotAxes axes;
        final String rulesKey, selectionKey, encoded;
        final int bar, consentVersion;
        final long consentAt;

        private PendingAutopilotAxes(AutopilotAxes axes, FilterSettings before, SharedPreferences consent)
                throws JSONException {
            this.axes = axes;
            rulesKey = pricingKey(before);
            selectionKey = selectionKey(before);
            bar = before.minimumScalePercent;
            consentVersion = consent.getInt(Consent.ACCEPTED_VERSION, 0);
            consentAt = consent.getLong(Consent.ACCEPTED_AT, 0);
            encoded = new JSONObject().put("axes", axes.encode()).put("rules", rulesKey)
                    .put("selection", selectionKey).put("bar", bar)
                    .put("consent", consentVersion).put("consentAt", consentAt).toString();
        }

        private PendingAutopilotAxes(String encoded) throws JSONException {
            JSONObject json = new JSONObject(encoded);
            this.encoded = encoded;
            axes = AutopilotAxes.decode(json.getString("axes"));
            rulesKey = json.getString("rules");
            selectionKey = json.getString("selection");
            bar = json.getInt("bar");
            consentVersion = json.getInt("consent");
            consentAt = json.getLong("consentAt");
        }

        boolean matches(Context context, FilterSettings current) {
            return compatibleForMerge(context, current) && rulesKey.equals(pricingKey(current));
        }

        /** A later confirmed offer may add a learned best before it fills in the previous pending working axes. */
        boolean compatibleForMerge(Context context, FilterSettings current) {
            SharedPreferences consent = context.getSharedPreferences(Consent.PREFS, Context.MODE_PRIVATE);
            return current.autopilot && Consent.accepted(context) && bar == current.minimumScalePercent
                    && selectionKey.equals(selectionKey(current))
                    && consentVersion == consent.getInt(Consent.ACCEPTED_VERSION, 0)
                    && consentAt == consent.getLong(Consent.ACCEPTED_AT, 0);
        }

        private static String pricingKey(FilterSettings rules) {
            // Pausing auto-decline changes no minimum and cannot cancel a choice already confirmed.
            // A later time window likewise cannot discard the already normalized, confirmed reference.
            return rules.withEnabled(true).withTimeWeight(TimeScore.Weight.NONE).withBest(FilterSettings.BEST_NONE).rulesKey();
        }

        private static String selectionKey(FilterSettings rules) {
            return rules.withEnabled(true).withoutAutopilotAxes().withAccepted(AcceptedFloors.NONE)
                    .withTimeWeight(TimeScore.Weight.NONE).withBest(FilterSettings.BEST_NONE).rulesKey();
        }
    }

    /** Only the service's confirmed personal standalone branch calls this through AutopilotRuntime. */
    static AutopilotAcceptance queueAutopilotAcceptance(Context context, AutopilotPermit permit,
                                                       OfferSnapshot offer, long acceptedAt) {
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            FilterSettings before = read(prefs);
            if (!Consent.accepted(context) || !before.autopilot) return AutopilotAcceptance.OFF;
            SharedPreferences consent = context.getSharedPreferences(Consent.PREFS, Context.MODE_PRIVATE);
            long elapsed = SystemClock.elapsedRealtime();
            if (permit == null || permit.consumed || permit.sequence <= lastAutopilotAcceptanceSequence
                    || permit.epoch != prefs.getLong(AUTOPILOT_AXES_EPOCH, 0)
                    || permit.consentVersion != consent.getInt(Consent.ACCEPTED_VERSION, 0)
                    || permit.consentAt != consent.getLong(Consent.ACCEPTED_AT, 0)
                    || elapsed < permit.observedAt || elapsed - permit.observedAt > 5 * 60_000L
                    || offer == null || offer.contradicts(permit.observed)) return AutopilotAcceptance.STALE;
            permit.consumed = true;
            lastAutopilotAcceptanceSequence = permit.sequence;
            if (before.maxStops > 0 && offer.stops != null && offer.stops > before.maxStops) {
                return AutopilotAcceptance.UNKNOWN;
            }
            PendingAutopilotAxes pending = pendingAutopilotAxes(context);
            boolean merge = pending != null && pending.compatibleForMerge(context, before);
            AutopilotAxes previous = merge ? pending.axes : before.autopilotAxes;
            FilterSettings observed = before.withTimeWeight(permit.seenTimeWeight);
            // A shape still waiting for its safe point moves the bar to its reference there (0.6.40): this one is
            // worked out from that bar, as if the first had landed.
            AutopilotAxes next = previous.withOffer(merge ? observed.withMinimumScalePercent(previous.referenceBar)
                    : observed, offer, acceptedAt, permit.seenScore);
            if (next == previous || next.isEmpty()) return AutopilotAcceptance.UNKNOWN;
            try {
                PendingAutopilotAxes update = new PendingAutopilotAxes(next, before, consent);
                prefs.edit().putString(AUTOPILOT_AXES_PENDING, update.encoded).apply();
                return AutopilotAcceptance.QUEUED;
            } catch (JSONException impossible) {
                return AutopilotAcceptance.UNKNOWN;
            }
        }
    }

    static PendingAutopilotAxes pendingAutopilotAxes(Context context) {
        synchronized (FilterStore.class) {
            String raw = prefs(context).getString(AUTOPILOT_AXES_PENDING, "");
            if (raw.isEmpty() || raw.length() > 16_384) return null;
            try {
                PendingAutopilotAxes pending = new PendingAutopilotAxes(raw);
                return pending.axes.isEmpty() ? null : pending;
            } catch (JSONException | IllegalArgumentException invalid) {
                return null;
            }
        }
    }

    /**
     * Compare-and-set of the entire working shape and the bar it sets, its reference (0.6.40: the accepted offer's own
     * score; the bar was left as it was before), preserving saved minimums and learned bests.
     */
    static boolean commitAutopilotAxes(Context context, PendingAutopilotAxes pending) {
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            if (pending == null || !pending.encoded.equals(prefs.getString(AUTOPILOT_AXES_PENDING, ""))
                    || !pending.matches(context, read(prefs))) return false;
            prefs.edit().putString(AUTOPILOT_AXES, pending.axes.encode()).remove(AUTOPILOT_AXES_PENDING)
                    .putInt(AUTOPILOT_BAR, clamp(pending.axes.referenceBar, BAR_MIN, BAR_MAX)).apply();
            return true;
        }
    }

    static void discardAutopilotAxesIf(Context context, PendingAutopilotAxes pending) {
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            if (pending != null && pending.encoded.equals(prefs.getString(AUTOPILOT_AXES_PENDING, ""))) {
                prefs.edit().remove(AUTOPILOT_AXES_PENDING).apply();
            }
        }
    }

    /** A deliberate change of requirements or Clear history removes the derived working shape. */
    static void clearAutopilotAxes(Context context, boolean invalidateEvidence) {
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            SharedPreferences.Editor edit = prefs.edit().remove(AUTOPILOT_AXES).remove(AUTOPILOT_AXES_PENDING)
                    .remove(AUTOPILOT_RESUME_BAR);
            endAutopilotHistory(prefs, edit, wallClock.getAsLong());
            if (invalidateEvidence) advanceAutopilotEvidence(prefs, edit);
            edit.apply();
        }
    }

    private static void advanceAutopilotEvidence(SharedPreferences prefs, SharedPreferences.Editor edit) {
        edit.putLong(AUTOPILOT_AXES_EPOCH, prefs.getLong(AUTOPILOT_AXES_EPOCH, 0) + 1)
                .remove(AUTOPILOT_AXES_PENDING);
    }

    static long autopilotHistorySince(Context context) {
        return prefs(context).getLong(AUTOPILOT_HISTORY_SINCE, 0);
    }

    /** In the same write as a deliberate clear; consent transitions and Adopt do not advance this boundary. */
    private static void endAutopilotHistory(SharedPreferences prefs, SharedPreferences.Editor edit, long wall) {
        edit.putLong(AUTOPILOT_HISTORY_SINCE, Math.max(wall, prefs.getLong(AUTOPILOT_HISTORY_SINCE, 0)));
    }

    // ---- The minimums grew (0.5.1 to 0.6.20): the Undo of a growth made then ----

    /**
     * Undo of a growth: the minimums from before it come back, by compare-and-set, only while they are still exactly
     * the grown ones, in effect since the growth ({@code grewAt}). It counts as the user's change: the minimums take
     * effect at {@code wall}. The bar is Autopilot's: it is not written here.
     */
    static boolean undoGrowth(Context context, Growth.Grown grown, long grewAt, long wall) {
        if (grown == null) return false;
        SharedPreferences prefs = prefs(context);
        migrateToModel2(context, prefs);
        initializePayPerStop(context, prefs);
        synchronized (FilterStore.class) {
            FilterSettings stored = read(prefs);
            if (stored.flatCents != grown.flatAfter || stored.perMileCents != grown.mileAfter
                    || stored.perMinuteCents != grown.minuteAfter || prefs.getLong(MINIMUMS_SINCE, 0) != grewAt) {
                return false;
            }
            SharedPreferences.Editor edit = prefs.edit().putInt(FLAT, grown.flatBefore).putInt(PER_MILE, grown.mileBefore)
                    .putInt(PER_MINUTE, grown.minuteBefore).putLong(MINIMUMS_SINCE, wall)
                    .remove(AUTOPILOT_AXES).remove(AUTOPILOT_AXES_PENDING).remove(AUTOPILOT_RESUME_BAR);
            endAutopilotHistory(prefs, edit, wall);
            minimaChanged(prefs, edit);
            edit.apply();
            return true;
        }
    }

    // ---- Confirmed manual acceptance learning (fresh 0.6.0 state) ----

    /** How offers are judged, as the user picks it there: kept as their pick from 0.6.27 ({@link #AREA_MODE_CHOSEN}). */
    static void setScoreByArea(Context context, boolean on) {
        FilterSettings before = load(context);
        synchronized (FilterStore.class) {
            prefs(context).edit().putBoolean(AREA_MODE_CHOSEN, true).apply();
        }
        save(context, before, before.withScoreByArea(on));
        if (before.scoreByArea != on) AutopilotRuntime.rulesChanged(context);
    }

    static void setTimeAware(Context context, boolean on) {
        FilterSettings before = load(context);
        if (before.timeAware != on) TimeScoreRuntime.clear();
        save(context, before, before.withTimeAware(on));
        if (before.timeAware != on) AutopilotRuntime.rulesChanged(context);
    }

    static void setAcceptanceLearning(Context context, boolean on) {
        FilterSettings before = load(context);
        save(context, before, before.withAcceptanceLearning(on));
        if (before.acceptanceLearning != on) AutopilotRuntime.rulesChanged(context);
    }

    /** Ephemeral, single-use authority to learn from one observed offer; never persisted or reconstructed. */
    static final class LearningPermit {
        final long epoch, consentAt, observedAt;
        final int consentVersion;
        final OfferSnapshot observed;
        private LearningPermit(long epoch, int consentVersion, long consentAt, OfferSnapshot observed) {
            this.epoch = epoch; this.consentVersion = consentVersion; this.consentAt = consentAt;
            this.observed = observed; this.observedAt = SystemClock.elapsedRealtime();
        }
    }

    /** Called at an offer's first observation, not when its eventual acceptance arrives. */
    static LearningPermit captureLearning(Context context, OfferSnapshot observed) {
        if (observed == null) return null;
        load(context);
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            FilterSettings rules = read(prefs);
            // Learning works however auto-decline's switch is (0.6.57 with no minimum set; 0.6.59 always, the owner,
            // 20 November 2026, of an accept made while paused: it "should have set the min").
            if (!Consent.accepted(context) || !rules.acceptanceLearning) {
                return null;
            }
            SharedPreferences consent = context.getSharedPreferences(Consent.PREFS, Context.MODE_PRIVATE);
            return new LearningPermit(prefs.getLong(LEARNING_EPOCH, 0),
                    consent.getInt(Consent.ACCEPTED_VERSION, 0), consent.getLong(Consent.ACCEPTED_AT, 0), observed);
        }
    }

    /**
     * What an accept did. LOWERED and LIFTED: it scored under 100% and the bar your accepts set moved down or up to its
     * score (LIFTED from 0.6.67: an earlier, lower accept had set it lower; 0.6.64 to 0.6.66 called that SET and said
     * the bar went back to 100%). SET: it scored 100% or more and put that bar back to 100%.
     */
    enum AcceptedLesson { RAISED, LOWERED, LIFTED, SET, SAVED, UNCHANGED, OFF, STALE, UNKNOWN }

    /** Only the existing outcome detector's confirmed manual standalone branch may consume this permit. */
    static AcceptedLesson recordConfirmedManualAcceptance(Context context, LearningPermit permit, OfferSnapshot offer) {
        AcceptedLesson result;
        // Outside this class's lock: Autopilot's runtime lock comes first (see AutopilotRuntime's LOCK).
        boolean belowGoal = AutopilotRuntime.belowGoal(context);
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            FilterSettings before = read(prefs);
            if (!Consent.accepted(context) || !before.acceptanceLearning) {
                return AcceptedLesson.OFF;
            }
            SharedPreferences consent = context.getSharedPreferences(Consent.PREFS, Context.MODE_PRIVATE);
            long elapsed = SystemClock.elapsedRealtime();
            // 0.6.63: judged at the accept itself. A pause, a resume, a rules change or a long look at the offer
            // since it came no longer voids the lesson (each advanced the epoch, and an accept then taught nothing);
            // the notice accepted then and now, and figures that match what was first read, still must.
            if (permit == null || permit.consentVersion != consent.getInt(Consent.ACCEPTED_VERSION, 0)
                    || permit.consentAt != consent.getLong(Consent.ACCEPTED_AT, 0)
                    || offer == null || offer.contradicts(permit.observed)) return AcceptedLesson.STALE;
            SharedPreferences.Editor edit = prefs.edit();
            // Consumed even if no best changes: duplicate outcomes cannot replay it.
            long lesson = advanceEpoch(prefs, edit);
            if (offer.payCents == null || offer.payCents <= 0) {
                edit.apply();
                return AcceptedLesson.UNKNOWN;
            }
            // 0.6.62 (the owner, 20 November 2026): the offer you accepted sets your minimums, up or down, on each
            // measure it read: "one is accepting the lower paying offer and bypassing the filter for a reason and the
            // minimums should be responsive to that". With none set, it sets all three; an axis you turned off
            // stays off. Undo is on the homepage's note and in How offers are judged (0.6.68).
            // 0.6.64 (the owner, 20 November 2026): minimums are tracked and raised per axis, and "a higher scoring
            // offer shouldn't lower your mins"; "an accept of a lower score doesn't change your mins but instead lowers
            // the score bar", qualified: "the bar resetting to 100% if we are below platinum on that goal".
            int[] was = {before.flatCents, before.perMileCents, before.perMinuteCents};
            boolean none = was[0] == 0 && was[1] == 0 && was[2] == 0;
            int[] rates = acceptedRates(offer);
            int barWas = acceptBar(prefs);
            // 0.6.68 (the owner, 25 November 2026: "mins should always be the highest we've accepted (regardless of
            // derivative scores)"): every accept raises each minimum it beat to its own rate, whatever it scores; none
            // is ever lowered, and a measure you turned off stays off. With none set, it sets all three.
            int[] next = was.clone();
            if (none) {
                next = rates;
            } else {
                for (int axis = 0; axis < 3; axis++) {
                    if (was[axis] > 0 && rates[axis] > was[axis]) next[axis] = rates[axis];
                }
            }
            boolean up = false;
            for (int axis = 0; axis < 3; axis++) up |= next[axis] != was[axis];
            // The bar your accepts set follows its score under the minimums it leaves, as a percent of the best accept
            // with it counted: 100% or more (your best accept) puts that bar back at 100% unless you are below your
            // acceptance-rate goal; under 100%, the bar becomes its score, so offers like it pass (0.6.64's rule).
            int score = none ? -1 : BestScore.scoreWith(before.withAutopilot(false, before.autopilotGoalPercent)
                    .withMinimums(next[0], next[1], next[2]), offer);
            int bar = barWas;
            if (score >= FilterSettings.BAR_AT_MINIMUMS) {
                if (!belowGoal) bar = FilterSettings.BAR_AT_MINIMUMS;
            } else if (score >= 0) {
                bar = Math.max(BAR_MIN, score);
            } else if (!up) {
                edit.apply();
                return AcceptedLesson.UNKNOWN;
            }
            if (!up && bar == barWas) {
                edit.apply();
                return AcceptedLesson.UNCHANGED;
            }
            result = up ? AcceptedLesson.RAISED : bar < barWas ? AcceptedLesson.LOWERED
                    : score >= FilterSettings.BAR_AT_MINIMUMS ? AcceptedLesson.SET : AcceptedLesson.LIFTED;
            long wall = wallClock.getAsLong();
            long revision;
            if (up) {
                edit.putInt(FLAT, next[0]).putInt(PER_MILE, next[1]).putInt(PER_MINUTE, next[2])
                        .putLong(MINIMUMS_SINCE, wall);
                revision = minimaChanged(prefs, edit);
                policyChangedSince(prefs, edit);
            } else {
                revision = minimaRevised(prefs, edit);
            }
            edit.putInt(ACCEPT_BAR, bar);
            Adoption change = new Adoption(lesson, wall, revision, before, next[0], next[1], next[2], barWas, bar);
            edit.putString(ADOPTION, change.encode()).putLong(ACCEPT_NOTE, lesson);
            edit.apply();
        }
        // A lesson's jump is its own, not the user's (0.6.11).
        AutopilotRuntime.learned(context);
        return result;
    }

    /** A consent transition invalidates pending evidence while preserving already stored bests. */
    static void invalidateLearningEvidence(Context context) {
        SharedPreferences prefs = prefs(context);
        initializeLearning(prefs);
        synchronized (FilterStore.class) {
            SharedPreferences.Editor edit = prefs.edit();
            advanceEpoch(prefs, edit);
            advanceAutopilotEvidence(prefs, edit);
            edit.apply();
        }
    }

    /** Caller confirms Reset. Clear history uses the same derived-data boundary; adopted settings stay. */
    static void resetAccepted(Context context) {
        clearAccepted(context);
        AutopilotRuntime.rulesChanged(context);
    }

    private static void clearAccepted(Context context) {
        SharedPreferences prefs = prefs(context);
        initializeLearning(prefs);
        synchronized (FilterStore.class) {
            SharedPreferences.Editor edit = prefs.edit().remove(ADOPTION).remove(LEARNED_RAISE)
                    .remove(AUTOPILOT_AXES).remove(AUTOPILOT_AXES_PENDING).remove(AUTOPILOT_RESUME_BAR)
                    .remove(ACCEPT_BAR);
            endAutopilotHistory(prefs, edit, wallClock.getAsLong());
            policyChangedSince(prefs, edit);
            writeAccepted(edit, AcceptedFloors.NONE);
            advanceEpoch(prefs, edit);
            advanceAutopilotEvidence(prefs, edit);
            edit.apply();
        }
    }

    // DecisionLog.clear owns the accompanying Autopilot history invalidation; avoid calling back under its lock.
    static void clearLearningHistory(Context context) { clearAccepted(context); }

    static final class Adoption {
        final long id, at, revision;
        final int flatBefore, mileBefore, minuteBefore, flatAfter, mileAfter, minuteAfter;
        /** The accept bar before and after (0.6.64); 100 and 100 for a change of minimums alone. */
        final int barBefore, barAfter;
        Adoption(long id, long at, long revision, FilterSettings before, int flat, int mile, int minute) {
            this(id, at, revision, before, flat, mile, minute, FilterSettings.BAR_AT_MINIMUMS,
                    FilterSettings.BAR_AT_MINIMUMS);
        }
        Adoption(long id, long at, long revision, FilterSettings before, int flat, int mile, int minute,
                 int barBefore, int barAfter) {
            this.id = id; this.at = at; this.revision = revision;
            flatBefore = before.flatCents; mileBefore = before.perMileCents; minuteBefore = before.perMinuteCents;
            flatAfter = flat; mileAfter = mile; minuteAfter = minute;
            this.barBefore = barBefore; this.barAfter = barAfter;
        }
        private Adoption(JSONObject json) throws JSONException {
            id = json.getLong("id"); at = json.getLong("at"); revision = json.getLong("revision");
            flatBefore = json.getInt("flatBefore"); mileBefore = json.getInt("mileBefore");
            minuteBefore = json.getInt("minuteBefore"); flatAfter = json.getInt("flatAfter");
            mileAfter = json.getInt("mileAfter"); minuteAfter = json.getInt("minuteAfter");
            barBefore = json.optInt("barBefore", FilterSettings.BAR_AT_MINIMUMS);
            barAfter = json.optInt("barAfter", FilterSettings.BAR_AT_MINIMUMS);
        }
        String encode() {
            try {
                return new JSONObject().put("id", id).put("at", at).put("revision", revision)
                        .put("flatBefore", flatBefore).put("mileBefore", mileBefore).put("minuteBefore", minuteBefore)
                        .put("flatAfter", flatAfter).put("mileAfter", mileAfter).put("minuteAfter", minuteAfter)
                        .put("barBefore", barBefore).put("barAfter", barAfter).toString();
            } catch (JSONException impossible) { throw new IllegalStateException(impossible); }
        }
        boolean matches(SharedPreferences prefs, FilterSettings current) {
            return id > 0 && revision > 0 && validRange(flatBefore, flatAfter) && validRange(mileBefore, mileAfter)
                    && validRange(minuteBefore, minuteAfter) && revision == prefs.getLong(MINIMA_REVISION, 0)
                    && current.flatCents == flatAfter && current.perMileCents == mileAfter
                    && current.perMinuteCents == minuteAfter && acceptBar(prefs) == barAfter;
        }
        boolean minimumsChanged() {
            return flatBefore != flatAfter || mileBefore != mileAfter || minuteBefore != minuteAfter;
        }
        private static boolean validRange(int before, int after) {
            // An accept can lower a minimum too (0.6.62).
            return before >= 0 && after >= 0 && before <= FilterSettings.MOST_CENTS && after <= FilterSettings.MOST_CENTS;
        }
    }

    /**
     * A learned raise's note left waiting by 0.6.60 or earlier: adopted now, as a new raise is from 0.6.61, and the note
     * goes. Whether minimums changed.
     */
    static boolean adoptWaitingRaise(Context context) {
        LearnedRaise raise = learnedRaise(context);
        if (raise == null) return false;
        closeLearnedRaise(context, raise.id);
        return adopt(context, true);
    }

    /** Raises any lower saved minimum to the learned bests; {@code notify}: as the user's change for Autopilot. */
    private static boolean adopt(Context context, boolean notify) {
        load(context);
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            FilterSettings before = read(prefs);
            int[] asks = adoptedAsks(before.accepted);
            int flat = Math.max(before.flatCents, asks[0]);
            int mile = Math.max(before.perMileCents, asks[1]);
            int minute = Math.max(before.perMinuteCents, asks[2]);
            if (flat == before.flatCents && mile == before.perMileCents && minute == before.perMinuteCents) return false;
            long wall = wallClock.getAsLong();
            SharedPreferences.Editor edit = prefs.edit().putInt(FLAT, flat).putInt(PER_MILE, mile)
                    .putInt(PER_MINUTE, minute).putLong(MINIMUMS_SINCE, wall);
            // Adopt keeps the accepted working rates. Preserve an eligible confirmed update even if it has not
            // reached the safe point yet, including one retained while Autopilot is off. Never revive stale policy.
            PendingAutopilotAxes pending = pendingAutopilotAxes(context);
            FilterSettings pricing = before.autopilot ? before
                    : before.withAutopilot(true, before.autopilotGoalPercent).withMinimumScalePercent(
                            clamp(prefs.getInt(AUTOPILOT_RESUME_BAR, FilterSettings.BAR_AT_MINIMUMS), BAR_MIN, BAR_MAX));
            if (pending != null && pending.matches(context, pricing)) {
                try {
                    PendingAutopilotAxes rebound = new PendingAutopilotAxes(pending.axes,
                            pricing.withMinimums(flat, mile, minute),
                            context.getSharedPreferences(Consent.PREFS, Context.MODE_PRIVATE));
                    edit.putString(AUTOPILOT_AXES_PENDING, rebound.encoded);
                } catch (JSONException impossible) {
                    throw new IllegalStateException(impossible);
                }
            }
            long revision = minimaChanged(prefs, edit);
            Adoption adoption = new Adoption(prefs.getLong(LEARNING_EPOCH, 0) + 1, wall, revision,
                    before, flat, mile, minute);
            // The learned minimums are now the user's own: no learned raise is left to note.
            edit.putString(ADOPTION, adoption.encode()).remove(LEARNED_RAISE).apply();
        }
        // Adopt only raises the minimums: Autopilot's accepted floor stays (0.6.11). A lesson's own adoption is
        // followed by the lesson's jump (AutopilotRuntime.learned).
        if (notify) AutopilotRuntime.adopted(context);
        return true;
    }

    private static int adoptedRate(int pay, double amount) {
        return BigDecimal.valueOf(pay).divide(BigDecimal.valueOf(amount), 0, RoundingMode.CEILING)
                .min(BigDecimal.valueOf(FilterSettings.MOST_CENTS)).intValue();
    }

    static Adoption pendingAdoption(Context context) {
        load(context);
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            String raw = prefs.getString(ADOPTION, null);
            if (raw == null) return null;
            try {
                Adoption adoption = new Adoption(new JSONObject(raw));
                if (adoption.matches(prefs, read(prefs))) return adoption;
            } catch (JSONException malformed) { /* Corrupt data is never restore authority. */ }
            prefs.edit().remove(ADOPTION).apply();
            return null;
        }
    }

    static boolean undoAdoption(Context context, long id) {
        synchronized (FilterStore.class) {
            Adoption a = pendingAdoption(context);
            if (a == null || a.id != id) return false;
            SharedPreferences prefs = prefs(context);
            SharedPreferences.Editor edit = prefs.edit().putLong(MINIMUMS_SINCE, wallClock.getAsLong())
                    .remove(AUTOPILOT_AXES).remove(AUTOPILOT_AXES_PENDING).remove(AUTOPILOT_RESUME_BAR);
            endAutopilotHistory(prefs, edit, wallClock.getAsLong());
            if (a.flatBefore != a.flatAfter) edit.putInt(FLAT, a.flatBefore);
            if (a.mileBefore != a.mileAfter) edit.putInt(PER_MILE, a.mileBefore);
            if (a.minuteBefore != a.minuteAfter) edit.putInt(PER_MINUTE, a.minuteBefore);
            edit.putInt(ACCEPT_BAR, a.barBefore);
            minimaChanged(prefs, edit);
            edit.apply();
        }
        AutopilotRuntime.rulesChanged(context);
        return true;
    }

    // ---- The homepage's note of a learned raise ----

    /**
     * The homepage's note of a learned raise (0.6.1; the owner, 11 October 2026): a new high the user accepted made
     * a learned minimum ask more than the saved one. Learning raises only the learned minimums, which apply on top of
     * the saved ones; the saved minimums never move by themselves ("this shouldn't happen ... we have the adopt mins
     * feature for that"). The note says what the learned minimums now ask above the saved ones, with Adopt and OK.
     * It shows only while the bests are still exactly the ones that lesson stored, learning is on and a learned
     * minimum still asks more than its saved one; OK, Adopt, a later lesson, Reset and Clear history end it.
     */
    static final class LearnedRaise {
        /** The lesson's learning generation, unique to it. */
        final long id;
        /** The learned bests that lesson stored. */
        final AcceptedFloors bests;
        /** What the learned bests ask in the knobs' own units (Adopt's arithmetic), or 0 on an axis where they ask no more than the saved minimum. */
        final int flat, mile, minute;
        /** The saved minimums then. */
        final int savedFlat, savedMile, savedMinute;

        private LearnedRaise(long id, AcceptedFloors bests, FilterSettings saved) {
            this.id = id;
            this.bests = bests;
            int[] asks = adoptedAsks(bests);
            savedFlat = saved.flatCents; savedMile = saved.perMileCents; savedMinute = saved.perMinuteCents;
            flat = asks[0] > savedFlat ? asks[0] : 0;
            mile = asks[1] > savedMile ? asks[1] : 0;
            minute = asks[2] > savedMinute ? asks[2] : 0;
        }

        /** Some learned minimum asks more than its saved one. */
        boolean above() {
            return flat > 0 || mile > 0 || minute > 0;
        }

    }

    /** The learned raise whose note waits, or null (and a note that can no longer show is forgotten). */
    static LearnedRaise learnedRaise(Context context) {
        load(context);
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            String raw = prefs.getString(LEARNED_RAISE, null);
            if (raw == null) return null;
            FilterSettings current = read(prefs);
            try {
                JSONObject json = new JSONObject(raw);
                AcceptedFloors bests = new AcceptedFloors(json.getInt("pay"), json.optInt("payUnits", 1),
                        json.getInt("milePay"),
                        json.getDouble("miles"), json.getInt("minutePay"), json.getInt("minutes"));
                if (bests.equals(current.accepted)) {
                    LearnedRaise raise = new LearnedRaise(json.getLong("id"), bests, current);
                    // Learning switched off hides it without forgetting it: the bests still stand.
                    if (!current.acceptanceLearning) return null;
                    if (raise.above()) return raise;
                }
            } catch (JSONException malformed) { /* A corrupt note is simply not shown. */ }
            prefs.edit().remove(LEARNED_RAISE).apply();
            return null;
        }
    }

    /** OK (or Adopt) on the note of the learned raise {@code id}: the note goes. */
    static void closeLearnedRaise(Context context, long id) {
        synchronized (FilterStore.class) {
            SharedPreferences prefs = prefs(context);
            String raw = prefs.getString(LEARNED_RAISE, null);
            if (raw == null) return;
            try {
                if (new JSONObject(raw).getLong("id") != id) return;
            } catch (JSONException malformed) { /* Removed below. */ }
            prefs.edit().remove(LEARNED_RAISE).apply();
        }
    }

    /**
     * What {@code bests} ask in the knobs' units, Adopt's arithmetic: {⌈(pay + 1¢) ÷ its stops, the pickup
     * included⌉, ⌈pay ÷ miles⌉, ⌈pay ÷ minutes⌉}.
     */
    /**
     * What an accepted offer pays on each measure, rounded down to whole cents so it meets them exactly: {⌊pay ÷ its
     * stops, the pickup included⌋, ⌊pay ÷ miles⌋, ⌊pay ÷ minutes⌋}; 0 where it read no such figure.
     */
    static int[] acceptedRates(OfferSnapshot offer) {
        int[] rates = new int[3];
        if (offer == null || offer.payCents == null || offer.payCents <= 0) return rates;
        long pay = offer.payCents;
        Integer units = AreaScore.payUnits(offer.stops);
        if (units != null) rates[0] = rate(pay / units);
        if (offer.miles != null && offer.miles > 0) {
            rates[1] = rate(BigDecimal.valueOf(pay).divide(BigDecimal.valueOf(offer.miles), 0, RoundingMode.FLOOR)
                    .longValue());
        }
        if (offer.minutes != null && offer.minutes > 0) rates[2] = rate(pay / offer.minutes);
        return rates;
    }

    private static int rate(long cents) {
        return (int) Math.max(0, Math.min(FilterSettings.MOST_CENTS, cents));
    }

    /** The bar your own accepts set (0.6.64), {@link #BAR_MIN}–100; 100 when none. */
    static int acceptBar(Context context) {
        return acceptBar(prefs(context));
    }

    private static int acceptBar(SharedPreferences prefs) {
        return clamp(prefs.getInt(ACCEPT_BAR, FilterSettings.BAR_AT_MINIMUMS), BAR_MIN, FilterSettings.BAR_AT_MINIMUMS);
    }

    /** The homepage note of the last accept that set the minimums: its Undo record, or null once closed or stale. */
    static Adoption acceptNote(Context context) {
        Adoption change = pendingAdoption(context);
        if (change == null) return null;
        return prefs(context).getLong(ACCEPT_NOTE, 0) == change.id ? change : null;
    }

    /** OK on that note: it goes; Undo stays in How offers are judged (0.6.68; Learned minimums before). */
    static void closeAcceptNote(Context context) {
        prefs(context).edit().remove(ACCEPT_NOTE).apply();
    }

    private static int[] adoptedAsks(AcceptedFloors a) {
        return new int[] {
                (int) Math.min(FilterSettings.MOST_CENTS,
                        a.highestPayCents > 0 ? (a.highestPayCents + 1L + a.payUnits - 1) / a.payUnits : 0),
                a.hasPerMile() ? adoptedRate(a.milePay, a.miles) : 0,
                a.hasPerMinute() ? adoptedRate(a.minutePay, a.minutes) : 0};
    }

    // ---- Dasher's offer channel, status and switches ----

    static void recordDoorDashOfferChannel(Context context, String channelId) {
        if (channelId == null || channelId.trim().isEmpty()) return;
        SharedPreferences prefs = prefs(context);
        if (!channelId.equals(prefs.getString(DOORDASH_OFFER_CHANNEL, ""))) {
            prefs.edit().putString(DOORDASH_OFFER_CHANNEL, channelId).remove(DOORDASH_POST_SOUNDED).apply();
        }
    }

    static String doorDashOfferChannel(Context context) {
        return prefs(context).getString(DOORDASH_OFFER_CHANNEL, "");
    }

    /**
     * Channel settings alone never create a mandatory Fix. A known Silent setting can clear a previously observed
     * alert; a channel Android does not describe changes nothing.
     */
    static void recordDoorDashChannel(Context context, android.app.NotificationChannel channel) {
        recordDoorDashChannel(context, channel, false);
    }

    /** A fresh post Android indicated sounded, under the same evidence rule used to avoid a second ring. */
    static void recordDoorDashChannel(Context context, android.app.NotificationChannel channel, boolean postSounded) {
        SharedPreferences prefs = prefs(context);
        boolean configuredToAlert = channel != null
                && channel.getImportance() >= android.app.NotificationManager.IMPORTANCE_DEFAULT
                && (channel.getSound() != null || channel.shouldVibrate());
        if (postSounded) {
            prefs.edit().putBoolean(DOORDASH_POST_SOUNDED, true).remove(DOORDASH_CHANNEL_ALERTS).apply();
        } else if (channel != null && !configuredToAlert) {
            prefs.edit().remove(DOORDASH_POST_SOUNDED).remove(DOORDASH_CHANNEL_ALERTS).apply();
        }
    }

    /**
     * Whether Android indicated an offer post sounded and its channel has not since been seen Silent. Unknown
     * ranking and replays cannot create this evidence; old channel-configuration-only flags are not evidence.
     */
    static boolean doorDashChannelAlerts(Context context) {
        return prefs(context).getBoolean(DOORDASH_POST_SOUNDED, false);
    }

    static void setLastStatus(Context context, String status) {
        prefs(context).edit().putString(LAST_STATUS, stamped(status)).apply();
    }

    private static String stamped(String status) {
        String timestamp = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date());
        return timestamp + "\n" + status;
    }

    static String lastStatus(Context context) {
        return prefs(context).getString(LAST_STATUS, "No offer evaluated yet.");
    }

    /** Removes the email address older versions kept, now that nothing uses it. */
    static void forgetRetiredEmail(Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs.contains(RETIRED_REPORT_EMAIL)) prefs.edit().remove(RETIRED_REPORT_EMAIL).apply();
    }

    /** Whether Dasher's own offer ring is turned down while a filtered offer is declined. On unless turned off. */
    static boolean silenceWhileDeclining(Context context) {
        return prefs(context).getBoolean(SILENCE_WHILE_DECLINING, true);
    }

    static void setSilenceWhileDeclining(Context context, boolean on) {
        prefs(context).edit().putBoolean(SILENCE_WHILE_DECLINING, on).apply();
    }

    /** The longest wait of Settings' Auto-decline slider, in seconds. */
    static final int DECLINE_WAIT_MAX_S = 10;

    /**
     * How many seconds an offer shows on Dasher's screen before it is declined, so the user can take it by hand: 0 (at
     * once, unless set) to {@link #DECLINE_WAIT_MAX_S} (0.7.25, the owner: "make the auto decline toggle a quantized
     * slider instead from 0s to 10s to off"; 0.6.35 had a switch for 10 seconds, still read until the slider is moved).
     * The slider's Off is not kept here: it is the same pause as the mascot's.
     */
    static int declineWaitSeconds(Context context) {
        SharedPreferences prefs = prefs(context);
        int before = prefs.getBoolean(DECLINE_AFTER_WAIT, false) ? DECLINE_WAIT_MAX_S : 0;
        return Math.max(0, Math.min(DECLINE_WAIT_MAX_S, prefs.getInt(DECLINE_WAIT_SECONDS, before)));
    }

    static boolean declineAfterWait(Context context) {
        return declineWaitSeconds(context) > 0;
    }

    static void setDeclineWaitSeconds(Context context, int seconds) {
        prefs(context).edit().putInt(DECLINE_WAIT_SECONDS, Math.max(0, Math.min(DECLINE_WAIT_MAX_S, seconds))).apply();
    }

    /**
     * Whether Peek may bring Dasher up for a moment to read a background offer its notification cannot judge
     * ({@link Peek}). On unless turned off (the user's choice), so also on for an install that never stored it.
     */
    static boolean peek(Context context) {
        return prefs(context).getBoolean(PEEK, true);
    }

    static void setPeek(Context context, boolean on) {
        prefs(context).edit().putBoolean(PEEK, on).apply();
    }

    static boolean autoAcceptEnabled(Context context) {
        return prefs(context).getBoolean(AUTO_ACCEPT, false);
    }

    static void setAutoAcceptEnabled(Context context, boolean on) {
        prefs(context).edit().putBoolean(AUTO_ACCEPT, on).apply();
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private FilterStore() {}
}

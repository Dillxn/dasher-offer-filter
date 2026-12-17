package com.local.dasherfilter;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextUtils;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The panel beside the radar (0.6.86; the owner of 0.6.84's homepage: the graph and the radar are the stars). It says
 * what your recent offers were like and what share of them your rules pass as they stand now: the share passing, the
 * typical pay, pay per mile and pay per active hour, and how many offers that is from. Derived from the history the
 * app already keeps (the latest {@link DecisionLog#MAX_ENTRIES} decisions) and the rules now; it keeps nothing.
 */
final class RecentOffers {
    static final String TITLE = "Recent offers";
    static final String DETAILS = "Your recent offers (the latest " + DecisionLog.MAX_ENTRIES + " the app keeps), each "
            + "counted once. Would pass now is the share of them your minimums and Autopilot's bar pass as they stand "
            + "now, among those whose figures were read; it changes as you move a knob. Typical pay is the middle "
            + "offer's pay. Per mile and per active hour are all their pay over all their miles, and over Dasher's own "
            + "minutes for them. This is history, not a promise.";

    /** What the panel shows: none of it is kept. */
    static final class Stats {
        /** Offers counted, each once; those the rules decide now (pass or not), and those they pass. */
        final int counted;
        final int judged;
        final int passing;
        /** The middle offer's pay in cents (the lower middle of an even count); -1 with none. */
        final long typicalPay;
        /** All their pay over all their miles, in cents a mile, and over their minutes, in cents an hour; -1 with none. */
        final long perMile;
        final long perActiveHour;

        Stats(int counted, int judged, int passing, long typicalPay, long perMile, long perActiveHour) {
            this.counted = counted;
            this.judged = judged;
            this.passing = passing;
            this.typicalPay = typicalPay;
            this.perMile = perMile;
            this.perActiveHour = perActiveHour;
        }

        /** The share passing in whole percent, rounded half up; -1 while none can be judged. */
        int passPercent() {
            return judged <= 0 ? -1 : (int) ((passing * 200L + judged) / (2L * judged));
        }
    }

    /**
     * The stats for {@code entries} (the retained history, newest first) under {@code rules}; null with no offer to count.
     * Only standalone offers with their pay read count, each once: an add-on, a re-check, a misread offer and the same
     * offer read again within {@link HourBlocks#SAME_OFFER_MS} are left out.
     */
    static Stats of(List<DecisionLog.Entry> entries, FilterSettings rules) {
        if (entries == null) return null;
        List<DecisionLog.Entry> counted = new ArrayList<>();
        List<Long> pays = new ArrayList<>();
        int judged = 0;
        int passing = 0;
        long milePay = 0;
        double miles = 0;
        long minutePay = 0;
        long minutes = 0;
        for (DecisionLog.Entry entry : entries) {
            if (entry.addOn || entry.replay || entry.action == DecisionLog.Action.REPLAY) continue;
            OfferSnapshot facts = entry.facts;
            if (facts == null || facts.payCents == null || facts.payCents <= 0 || OfferSanity.looksMisread(facts)) {
                continue;
            }
            if (readAgain(entry, counted)) continue;
            counted.add(entry);
            pays.add((long) facts.payCents);
            if (facts.miles != null && facts.miles > 0) {
                milePay += facts.payCents;
                miles += facts.miles;
            }
            if (facts.minutes != null && facts.minutes > 0) {
                minutePay += facts.payCents;
                minutes += facts.minutes;
            }
            if (rules != null) {
                OfferRule.Result result = OfferRule.evaluate(facts, rules).result;
                if (result == OfferRule.Result.KEEP) {
                    judged++;
                    passing++;
                } else if (result == OfferRule.Result.DECLINE) {
                    judged++;
                }
            }
        }
        if (counted.isEmpty()) return null;
        Collections.sort(pays);
        long typical = pays.get((pays.size() - 1) / 2);
        long perMile = miles > 0 ? (long) Math.floor(milePay / miles) : -1;
        long perHour = minutes > 0 ? minutePay * 60 / minutes : -1;
        return new Stats(counted.size(), judged, passing, typical, perMile, perHour);
    }

    private static boolean readAgain(DecisionLog.Entry entry, List<DecisionLog.Entry> counted) {
        for (DecisionLog.Entry other : counted) {
            if (Math.abs(other.at - entry.at) <= HourBlocks.SAME_OFFER_MS
                    && entry.facts.payCents.equals(other.facts.payCents) && !entry.facts.contradicts(other.facts)) {
                return true;
            }
        }
        return false;
    }

    /** "$2.10": cents as dollars and cents. */
    static String money(long cents) {
        return DecisionLog.money(cents);
    }

    /** The panel: drawn text, sized to its box, one view for screen readers. */
    @SuppressLint("ViewConstructor")
    static final class Panel extends View {
        private final Ui ui;
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Stats stats;

        Panel(Context context, Ui ui) {
            super(context);
            this.ui = ui;
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }

        void show(Stats stats) {
            this.stats = stats;
            setContentDescription(said(stats));
            invalidate();
        }

        Stats stats() {
            return stats;
        }

        /** The panel in words, for screen readers. */
        static String said(Stats stats) {
            if (stats == null) return TITLE + ": no offers yet.";
            StringBuilder words = new StringBuilder(TITLE).append(": ");
            int share = stats.passPercent();
            words.append(share < 0 ? "none judged by your rules now" : share + "% would pass now").append(". ");
            if (stats.typicalPay >= 0) words.append("Typical pay ").append(money(stats.typicalPay)).append(". ");
            if (stats.perMile >= 0) words.append(money(stats.perMile)).append(" a mile. ");
            if (stats.perActiveHour >= 0) {
                words.append(HourBlocks.dollars(stats.perActiveHour)).append(" an active hour. ");
            }
            return words.append("From ").append(stats.counted).append(stats.counted == 1 ? " offer." : " offers.")
                    .toString();
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(isClickable() ? android.widget.Button.class.getName() : View.class.getName());
        }

        @Override protected void onDraw(Canvas canvas) {
            Stats s = stats;
            if (s == null) return;
            float left = ui.dp(6);
            float right = getWidth() - ui.dp(8);
            float wide = right - left;
            if (wide < ui.dp(60)) return;
            int share = s.passPercent();
            String[] values = {
                    s.typicalPay >= 0 ? money(s.typicalPay) : "–",
                    s.perMile >= 0 ? money(s.perMile) : "–",
                    s.perActiveHour >= 0 ? HourBlocks.dollars(s.perActiveHour) : "–"};
            String[] labels = {"typical pay", "per mile", "per active hr"};
            // Sizes at full scale, in px: heading, the share, its words, each row, the count.
            float heading = Math.min(ui.sp(10), ui.dp(12));
            float big = Math.min(ui.sp(30), ui.dp(36));
            float under = Math.min(ui.sp(12), ui.dp(14));
            float row = Math.min(ui.sp(15), ui.dp(18));
            float note = Math.min(ui.sp(11), ui.dp(13));
            boolean withNote = true;
            float scale = 1;
            for (int pass = 0; pass < 2; pass++) {
                float total = height(heading, big, under, row, note, withNote, 1);
                scale = Math.min(1, (getHeight() - ui.dp(8)) / total);
                if (scale >= 0.78f || !withNote) break;
                withNote = false;
            }
            scale = Math.max(0.6f, scale);
            float total = height(heading, big, under, row, note, withNote, scale);
            float y = Math.max(ui.dp(4), (getHeight() - total) / 2);
            text.setTextAlign(Paint.Align.LEFT);
            // RECENT OFFERS
            text.setTextSize(heading * scale);
            text.setFakeBoldText(false);
            text.setLetterSpacing(0.06f);
            text.setColor(ui.inkSecondary);
            y = line(canvas, "RECENT OFFERS", left, y, wide);
            text.setLetterSpacing(0);
            y += ui.dp(2) * scale;
            // 62%
            text.setTextSize(big * scale);
            text.setFakeBoldText(true);
            text.setColor(ui.ink);
            y = line(canvas, share < 0 ? "–" : share + "%", left, y, wide);
            // would pass now
            text.setTextSize(under * scale);
            text.setFakeBoldText(false);
            text.setColor(ui.inkSecondary);
            y = line(canvas, share < 0 ? "set a minimum to judge" : "would pass now", left, y, wide);
            y += ui.dp(6) * scale;
            // The rows: a value column, then its words.
            text.setTextSize(row * scale);
            text.setFakeBoldText(true);
            float column = 0;
            for (String value : values) column = Math.max(column, text.measureText(value));
            float gap = ui.dp(6);
            for (int i = 0; i < values.length; i++) {
                text.setTextSize(row * scale);
                text.setFakeBoldText(true);
                text.setColor(ui.ink);
                float baseline = y - text.ascent();
                canvas.drawText(values[i], left, baseline, text);
                text.setTextSize(under * scale);
                text.setFakeBoldText(false);
                text.setColor(ui.inkMuted);
                float room = wide - column - gap;
                if (room > ui.dp(24)) {
                    CharSequence words = TextUtils.ellipsize(labels[i], new android.text.TextPaint(text), room,
                            TextUtils.TruncateAt.END);
                    canvas.drawText(words.toString(), left + column + gap, baseline, text);
                }
                text.setTextSize(row * scale);
                y += Ui.lineHeight(text) + ui.dp(1) * scale;
            }
            if (withNote) {
                y += ui.dp(4) * scale;
                text.setTextSize(note * scale);
                text.setFakeBoldText(false);
                text.setColor(ui.inkMuted);
                line(canvas, "from " + s.counted + (s.counted == 1 ? " offer" : " offers"), left, y, wide);
            }
        }

        private float height(float heading, float big, float under, float row, float note, boolean withNote,
                             float scale) {
            Paint measure = new Paint(text);
            float total = 0;
            measure.setTextSize(heading * scale);
            total += Ui.lineHeight(measure) + ui.dp(2) * scale;
            measure.setTextSize(big * scale);
            measure.setFakeBoldText(true);
            total += Ui.lineHeight(measure);
            measure.setTextSize(under * scale);
            measure.setFakeBoldText(false);
            total += Ui.lineHeight(measure) + ui.dp(6) * scale;
            measure.setTextSize(row * scale);
            total += 3 * (Ui.lineHeight(measure) + ui.dp(1) * scale);
            if (withNote) {
                measure.setTextSize(note * scale);
                total += ui.dp(4) * scale + Ui.lineHeight(measure);
            }
            return total;
        }

        /** {@code words} on one line from ({@code left}, {@code top}), cut to {@code wide}; the next line's top. */
        private float line(Canvas canvas, String words, float left, float top, float wide) {
            CharSequence fitted = TextUtils.ellipsize(words, new android.text.TextPaint(text), wide,
                    TextUtils.TruncateAt.END);
            canvas.drawText(fitted.toString(), left, top - text.ascent(), text);
            return top + Ui.lineHeight(text);
        }
    }

    private RecentOffers() {}
}

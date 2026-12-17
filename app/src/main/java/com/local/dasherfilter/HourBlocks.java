package com.local.dasherfilter;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The hours strip over the skyline (0.6.86; the owner of 0.6.84's homepage: the graph is a star, and "this should tie
 * in to the feature that shows earnings by hour"). It replaces 0.6.2's offer clock and its eight fixed 3-hour slots
 * with blocks of the day found in the history: the hours offers came in, in runs, a long run split where what offers
 * paid for their time changes most. Each block shows pay per active hour, the offers' pay over Dasher's own minutes for
 * them (the same measure as the skyline's blue line, there over accepts, here over every offer that came), deeper gold
 * where it pays better; a block with fewer than {@link #FEWEST} offers is drawn dashed, and the block you are in is
 * outlined.
 *
 * <p>Pure and deterministic: it reads only the history the app already keeps (the latest {@link DecisionLog#MAX_ENTRIES}
 * decisions), the time zone and the clock, and keeps nothing of its own. History, never a promise.
 */
final class HourBlocks {
    /** A block with fewer offers than this is drawn dashed: too few to say much. */
    static final int FEWEST = 5;
    /** No strip before this many offers with their pay and minutes read. */
    static final int LEAST_OFFERS = 10;
    /** A run of hours longer than this is split, where pay per active hour changes most, into blocks of 2 hours or more. */
    static final int MOST_HOURS = 4;
    /**
     * Lines of one offer read again this close together count once: the same pay with no fact that differs (a screen
     * reading and Dasher's notification of it, which may lack the miles, included).
     */
    static final long SAME_OFFER_MS = 90_000;
    static final String TITLE = "Pay per active hour";
    static final String DETAILS = "What the offers that came in each part of the day paid for their time: their pay "
            + "over Dasher's own minutes for them, as dollars an hour. The parts are found in your history, from the "
            + "hours your offers came in. Deeper gold pays better; dashed blocks have fewer than " + FEWEST
            + " offers. The outlined block is the one you are in now. This is history, not a promise.";

    /** One block of the day: from {@link #start} (an hour, 0 to 23) for {@link #hours} hours. */
    static final class Block {
        final int start;
        final int hours;
        final int offers;
        final long pay;
        final long minutes;

        Block(int start, int hours, int offers, long pay, long minutes) {
            this.start = start;
            this.hours = hours;
            this.offers = offers;
            this.pay = pay;
            this.minutes = minutes;
        }

        /** Pay per active hour in whole cents, rounded down. */
        long centsPerHour() {
            return minutes <= 0 ? 0 : pay * 60 / minutes;
        }

        boolean few() {
            return offers < FEWEST;
        }

        boolean holds(int hour) {
            return Math.floorMod(hour - start, 24) < hours;
        }
    }

    /** The blocks in the order the strip shows them, left to right. */
    final List<Block> blocks;
    /** The part of the day the strip shows: from {@link #axisStart} for {@link #axisHours} hours. */
    final int axisStart;
    final int axisHours;
    /** The hour the strip was made in (0 to 23), the minutes into it, and the time zone the offers were sorted by. */
    final int nowHour;
    final int nowMinute;
    final ZoneId zone;
    /** Offers counted in all. */
    final int total;
    /** The highest pay per active hour among blocks with {@link #FEWEST} offers or more (else among all). */
    final long best;

    private HourBlocks(List<Block> blocks, int axisStart, int axisHours, int nowHour, int nowMinute, ZoneId zone,
                       int total) {
        this.blocks = Collections.unmodifiableList(blocks);
        this.axisStart = axisStart;
        this.axisHours = axisHours;
        this.nowHour = nowHour;
        this.nowMinute = nowMinute;
        this.zone = zone;
        this.total = total;
        long most = 0;
        long mostFew = 0;
        for (Block block : blocks) {
            if (!block.few()) most = Math.max(most, block.centsPerHour());
            mostFew = Math.max(mostFew, block.centsPerHour());
        }
        best = most > 0 ? most : mostFew;
    }

    /**
     * The strip for {@code entries} (the retained history, newest first), or null while fewer than {@link #LEAST_OFFERS}
     * offers have their pay and minutes read. Only standalone offers count, each once: an add-on, a re-check, the same
     * offer read again within {@link #SAME_OFFER_MS}, a misread one and one without its pay or minutes are left out.
     */
    static HourBlocks of(List<DecisionLog.Entry> entries, ZoneId zone, long nowMillis) {
        if (entries == null || zone == null) return null;
        int[] offers = new int[24];
        long[] pay = new long[24];
        long[] minutes = new long[24];
        List<DecisionLog.Entry> counted = new ArrayList<>();
        for (DecisionLog.Entry entry : entries) {
            if (entry.addOn || entry.replay || entry.action == DecisionLog.Action.REPLAY) continue;
            OfferSnapshot facts = entry.facts;
            if (facts == null || facts.payCents == null || facts.minutes == null) continue;
            if (facts.payCents <= 0 || facts.minutes <= 0 || OfferSanity.looksMisread(facts)) continue;
            if (readAgain(entry, counted)) continue;
            counted.add(entry);
            int hour = Instant.ofEpochMilli(entry.at).atZone(zone).getHour();
            offers[hour]++;
            pay[hour] += facts.payCents;
            minutes[hour] += facts.minutes;
        }
        if (counted.size() < LEAST_OFFERS) return null;
        ZonedDateTime now = Instant.ofEpochMilli(nowMillis).atZone(zone);
        List<int[]> runs = runs(offers);
        List<Block> blocks = new ArrayList<>();
        for (int[] run : runs) split(run[0], run[1], offers, pay, minutes, blocks);
        int[] axis = axis(offers, now.getHour());
        // Left to right along the axis.
        final int start = axis[0];
        blocks.sort((a, b) -> Integer.compare(Math.floorMod(a.start - start, 24), Math.floorMod(b.start - start, 24)));
        return new HourBlocks(blocks, axis[0], axis[1], now.getHour(), now.getMinute(), zone, counted.size());
    }

    /** The same offer as one already counted: the same pay and nothing that differs, read within the minute and a half. */
    private static boolean readAgain(DecisionLog.Entry entry, List<DecisionLog.Entry> counted) {
        for (DecisionLog.Entry other : counted) {
            if (Math.abs(other.at - entry.at) <= SAME_OFFER_MS && entry.facts.payCents.equals(other.facts.payCents)
                    && !entry.facts.contradicts(other.facts)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The runs of hours with offers, around the clock, as {start, hours}. With offers in every hour, one run of 24 from
     * the hour with the fewest (the earliest of them).
     */
    static List<int[]> runs(int[] offers) {
        List<int[]> runs = new ArrayList<>();
        int quiet = -1;
        for (int h = 0; h < 24; h++) {
            if (offers[h] == 0) {
                quiet = h;
                break;
            }
        }
        if (quiet < 0) {
            int fewest = 0;
            for (int h = 1; h < 24; h++) if (offers[h] < offers[fewest]) fewest = h;
            runs.add(new int[] {fewest, 24});
            return runs;
        }
        // From the first quiet hour round the clock, so no run is cut at midnight.
        int start = -1;
        for (int i = 1; i <= 24; i++) {
            int h = (quiet + i) % 24;
            boolean active = offers[h] > 0;
            if (active && start < 0) start = h;
            if (!active && start >= 0) {
                runs.add(new int[] {start, Math.floorMod(h - start, 24)});
                start = -1;
            }
        }
        return runs;
    }

    /**
     * The run from {@code start} for {@code hours} hours into {@code out} as blocks: whole while {@link #MOST_HOURS} or
     * shorter, else split where the two sides' pay per active hour differ most (each side 2 hours or more; on a tie,
     * nearest the middle, then the earlier), and each side so again.
     */
    private static void split(int start, int hours, int[] offers, long[] pay, long[] minutes, List<Block> out) {
        if (hours <= MOST_HOURS) {
            int n = 0;
            long p = 0;
            long m = 0;
            for (int i = 0; i < hours; i++) {
                int h = (start + i) % 24;
                n += offers[h];
                p += pay[h];
                m += minutes[h];
            }
            out.add(new Block(start, hours, n, p, m));
            return;
        }
        int bestAt = -1;
        double bestGap = -1;
        int bestFromMiddle = Integer.MAX_VALUE;
        for (int k = 2; k <= hours - 2; k++) {
            double left = rate(start, k, pay, minutes);
            double right = rate((start + k) % 24, hours - k, pay, minutes);
            double gap = Math.abs(left - right);
            int fromMiddle = Math.abs(2 * k - hours);
            if (gap > bestGap || gap == bestGap && fromMiddle < bestFromMiddle) {
                bestAt = k;
                bestGap = gap;
                bestFromMiddle = fromMiddle;
            }
        }
        split(start, bestAt, offers, pay, minutes, out);
        split((start + bestAt) % 24, hours - bestAt, offers, pay, minutes, out);
    }

    private static double rate(int start, int hours, long[] pay, long[] minutes) {
        long p = 0;
        long m = 0;
        for (int i = 0; i < hours; i++) {
            int h = (start + i) % 24;
            p += pay[h];
            m += minutes[h];
        }
        return m <= 0 ? 0 : p * 60.0 / m;
    }

    /**
     * The part of the day the strip shows, {start, hours}: the whole day less its longest stretch with no offers (the
     * first of equal ones), reaching out to the hour you are in when that stretch holds it, by the nearer side (back, on
     * a tie, so the hours ahead show).
     */
    static int[] axis(int[] offers, int nowHour) {
        int gapStart = -1;
        int gapHours = 0;
        for (int h = 0; h < 24; h++) {
            // Only where a stretch with no offers begins: a quiet hour after an hour with offers.
            if (offers[h] != 0 || offers[(h + 23) % 24] == 0) continue;
            int length = 0;
            while (length < 24 && offers[(h + length) % 24] == 0) length++;
            if (length > gapHours) {
                gapStart = h;
                gapHours = length;
            }
        }
        if (gapHours == 0) {
            int fewest = 0;
            for (int h = 1; h < 24; h++) if (offers[h] < offers[fewest]) fewest = h;
            return new int[] {fewest, 24};
        }
        int start = (gapStart + gapHours) % 24;
        int hours = 24 - gapHours;
        int into = Math.floorMod(nowHour - start, 24);
        if (into >= hours) {
            int back = 24 - into;
            int ahead = into - hours + 1;
            if (back <= ahead) {
                start = Math.floorMod(nowHour, 24);
                hours += back;
            } else {
                hours += ahead;
            }
        }
        return new int[] {start, hours};
    }

    /** The block you are in now; null when the hour you are in had no offers. */
    Block nowBlock() {
        for (Block block : blocks) if (block.holds(nowHour)) return block;
        return null;
    }

    /** Whether this strip still stands at {@code nowMillis}: the same hour, in the same time zone. */
    boolean current(long nowMillis, ZoneId zone) {
        return this.zone.equals(zone) && nowHour == Instant.ofEpochMilli(nowMillis).atZone(zone).getHour();
    }

    /** "$24": whole dollars an active hour, rounded half up. */
    static String dollars(long centsPerHour) {
        return "$" + (centsPerHour + 50) / 100;
    }

    /** "10a", "12p": an hour's short name for the strip's labels. */
    static String shortHour(int hour) {
        int h = Math.floorMod(hour, 24);
        int twelve = h % 12 == 0 ? 12 : h % 12;
        return twelve + (h < 12 ? "a" : "p");
    }

    /** "10 AM", "noon", "midnight": an hour's name for screen readers and the details. */
    static String saidHour(int hour) {
        int h = Math.floorMod(hour, 24);
        if (h == 0) return "midnight";
        if (h == 12) return "noon";
        return (h % 12) + (h < 12 ? " AM" : " PM");
    }

    /** The strip in words, for screen readers. */
    String said() {
        StringBuilder words = new StringBuilder(TITLE).append(" by time of day, from ").append(total)
                .append(" offers. ");
        for (Block block : blocks) {
            String from = saidHour(block.start);
            words.append(Character.toUpperCase(from.charAt(0))).append(from, 1, from.length()).append(" to ")
                    .append(saidHour(block.start + block.hours)).append(": ").append(dollars(block.centsPerHour()))
                    .append(" an active hour, ").append(block.offers).append(block.offers == 1 ? " offer" : " offers");
            words.append(block.holds(nowHour) ? ", now. " : ". ");
        }
        return words.append("History, not a promise.").toString();
    }

    /** Each block on a line of its own, for the details: "6 PM–9 PM  $24/active hr · 12 offers (now)". */
    String table() {
        StringBuilder lines = new StringBuilder();
        for (Block block : blocks) {
            if (lines.length() > 0) lines.append('\n');
            lines.append(saidHour(block.start)).append('–').append(saidHour(block.start + block.hours)).append("  ")
                    .append(dollars(block.centsPerHour())).append("/active hr · ").append(block.offers)
                    .append(block.offers == 1 ? " offer" : " offers");
            if (block.few()) lines.append(" (few)");
            if (block.holds(nowHour)) lines.append(" (now)");
        }
        return lines.toString();
    }

    /**
     * The strip as a drawing in its row: a heading where the row is tall enough ("PAY PER ACTIVE HOUR" and the offers
     * counted), the blocks along the part of the day shown with their rates, and the hours under them.
     */
    static final class Face extends Drawable {
        /** It fades in over this long as it comes into its row, never popping in. */
        static final long APPEAR_MS = 200;
        /** Drawn from this wide; its sides 8 dp in there, widening to 12 dp by 20 dp more. */
        static final float LEAST_WIDE_DP = 100;
        /** The heading line is drawn from this tall a row. */
        static final float HEADING_FROM_DP = 64;
        private static final float SIDE_LEAST_DP = 8;
        private static final float SIDE_MORE_DP = 4;
        private static final float SIDE_OVER_DP = 20;
        private final Ui ui;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final DashPathEffect dashes;
        private HourBlocks strip;
        private int alpha = 255;
        private int drawAlpha = 255;
        private long appearedAt = Long.MIN_VALUE;

        Face(Ui ui) {
            this.ui = ui;
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            dashes = new DashPathEffect(new float[] {ui.dp(3), ui.dp(2.5f)}, 0);
        }

        /** What to draw; null draws nothing. */
        void show(HourBlocks strip) {
            if (this.strip == strip) return;
            if (this.strip == null && strip != null) appearedAt = SystemClock.uptimeMillis();
            this.strip = strip;
            invalidateSelf();
        }

        HourBlocks strip() {
            return strip;
        }

        /** The room at each side of a face {@code wide} pixels across: 8 dp at 100 dp, 12 dp from 120 dp, in step. */
        float sideFor(float wide) {
            float more = Math.max(0, Math.min(1, (wide - ui.dp(LEAST_WIDE_DP)) / ui.dp(SIDE_OVER_DP)));
            return ui.dp(SIDE_LEAST_DP) + ui.dp(SIDE_MORE_DP) * more;
        }

        /** The strip's gold: a block's fill at {@code depth} (0 to 1) of the best block's pay. */
        private int gold(float depth) {
            int base = ui.dark ? 0xFFE7B85A : 0xFFB98322;
            int alpha = Math.round(255 * (0.18f + 0.82f * Math.max(0, Math.min(1, depth))));
            return (base & 0x00FFFFFF) | (alpha << 24);
        }

        private int goldLine() {
            return ui.dark ? 0xFFE7B85A : 0xFF8A5F10;
        }

        @Override public void draw(Canvas canvas) {
            HourBlocks s = strip;
            android.graphics.Rect b = getBounds();
            if (s == null || b.height() < ui.dp(32) || b.width() < ui.dp(LEAST_WIDE_DP)) return;
            long since = SystemClock.uptimeMillis() - appearedAt;
            float appear = since >= APPEAR_MS || since < 0 ? 1f : since / (float) APPEAR_MS;
            drawAlpha = Math.round(alpha * appear);
            if (appear < 1f) invalidateSelf();
            float side = sideFor(b.width());
            float left = b.left + side;
            float right = b.right - side;
            float small = Math.min(ui.sp(10), ui.dp(12));
            label.setTextSize(small);
            label.setFakeBoldText(false);
            float labelsTop = b.bottom - ui.dp(2) - Ui.lineHeight(label);
            float top = b.top + ui.dp(4);
            if (b.height() >= ui.dp(HEADING_FROM_DP)) {
                // The heading: what the blocks measure at the left, how many offers at the right.
                label.setTextAlign(Paint.Align.LEFT);
                label.setColor(faded(ui.inkSecondary));
                label.setLetterSpacing(0.06f);
                String heading = "PAY PER ACTIVE HOUR";
                String count = s.total + " offers";
                float baseline = top - label.ascent();
                if (label.measureText(heading) + label.measureText(count) + ui.dp(12) <= right - left) {
                    canvas.drawText(heading, left, baseline, label);
                    label.setTextAlign(Paint.Align.RIGHT);
                    label.setColor(faded(ui.inkMuted));
                    canvas.drawText(count, right, baseline, label);
                } else if (label.measureText(heading) <= right - left) {
                    canvas.drawText(heading, left, baseline, label);
                }
                label.setLetterSpacing(0);
                top = baseline + label.descent() + ui.dp(4);
            }
            float blocksBottom = labelsTop - ui.dp(2);
            if (blocksBottom - top < ui.dp(12)) return;
            float hourWide = (right - left) / s.axisHours;
            float round = Math.min(ui.dp(6), (blocksBottom - top) / 2);
            // The day's empty hours: a hairline along the bottom, so the gaps read as hours with no offers.
            line.setPathEffect(null);
            line.setStrokeWidth(Math.max(1, ui.dp(1)));
            line.setColor(faded(ui.gridline));
            canvas.drawLine(left, blocksBottom, right, blocksBottom, line);
            Block now = s.nowBlock();
            for (Block block : s.blocks) {
                float x0 = left + hourWide * Math.floorMod(block.start - s.axisStart, 24) + ui.dp(1.5f);
                float x1 = x0 + hourWide * block.hours - ui.dp(3);
                if (x1 <= x0) continue;
                rect.set(x0, top, x1, blocksBottom);
                float depth = s.best <= 0 ? 0 : block.centsPerHour() / (float) s.best;
                if (block.few()) {
                    line.setPathEffect(dashes);
                    line.setStrokeWidth(ui.dp(1.5f));
                    line.setColor(faded(goldLine()));
                    rect.inset(ui.dp(0.75f), ui.dp(0.75f));
                    canvas.drawRoundRect(rect, round, round, line);
                    rect.inset(-ui.dp(0.75f), -ui.dp(0.75f));
                    line.setPathEffect(null);
                } else {
                    fill.setStyle(Paint.Style.FILL);
                    fill.setColor(faded(gold(depth)));
                    canvas.drawRoundRect(rect, round, round, fill);
                }
                if (block == now) {
                    line.setStrokeWidth(ui.dp(2));
                    line.setColor(faded(ui.ink));
                    rect.inset(-ui.dp(1), -ui.dp(1));
                    canvas.drawRoundRect(rect, round + ui.dp(1), round + ui.dp(1), line);
                    rect.inset(ui.dp(1), ui.dp(1));
                }
                // Its rate inside it where it fits.
                String value = dollars(block.centsPerHour());
                float size = Math.min(Math.min(ui.sp(13), ui.dp(16)), (blocksBottom - top) * 0.62f);
                label.setTextSize(size);
                label.setFakeBoldText(true);
                label.setTextAlign(Paint.Align.CENTER);
                if (size >= ui.dp(8) && label.measureText(value) + ui.dp(4) <= x1 - x0) {
                    boolean deep = !block.few() && depth > 0.62f;
                    label.setColor(faded(block.few() ? ui.inkSecondary : deep && !ui.dark ? 0xFFFFFFFF
                            : deep ? 0xFF1A1206 : ui.ink));
                    float middle = (top + blocksBottom) / 2;
                    canvas.drawText(value, (x0 + x1) / 2, middle - (label.ascent() + label.descent()) / 2, label);
                }
                label.setFakeBoldText(false);
            }
            if (now == null) {
                // The hour you are in had no offers: a tick where now stands on the axis.
                int into = Math.floorMod(s.nowHour - s.axisStart, 24);
                if (into < s.axisHours) {
                    float x = left + hourWide * (into + s.nowMinute / 60f);
                    line.setStrokeWidth(ui.dp(2));
                    line.setColor(faded(ui.ink));
                    canvas.drawLine(x, top + ui.dp(2), x, blocksBottom, line);
                }
            }
            // The hours under the blocks: each block's start and the axis's end, where they fit; "now" bold under the
            // block you are in.
            label.setTextSize(small);
            label.setTextAlign(Paint.Align.CENTER);
            float baseline = b.bottom - ui.dp(2) - label.descent();
            float lastRight = Float.NEGATIVE_INFINITY;
            List<Integer> marks = new ArrayList<>();
            for (Block block : s.blocks) {
                int at = Math.floorMod(block.start - s.axisStart, 24);
                if (!marks.contains(at)) marks.add(at);
                int end = at + block.hours;
                if (!marks.contains(end)) marks.add(end);
            }
            Collections.sort(marks);
            for (int at : marks) {
                if (at > s.axisHours) continue;
                String text = shortHour(s.axisStart + at);
                float x = left + hourWide * at;
                float half = label.measureText(text) / 2;
                x = Math.max(left + half, Math.min(right - half, x));
                if (x - half < lastRight + ui.dp(4)) continue;
                label.setColor(faded(ui.inkMuted));
                canvas.drawText(text, x, baseline, label);
                lastRight = x + half;
            }
        }

        private int faded(int color) {
            return drawAlpha >= 255 ? color : (color & 0x00FFFFFF) | ((Color.alpha(color) * drawAlpha / 255) << 24);
        }

        @Override public void setAlpha(int alpha) {
            this.alpha = alpha;
            invalidateSelf();
        }

        @Override public void setColorFilter(ColorFilter filter) {
            fill.setColorFilter(filter);
            line.setColorFilter(filter);
            label.setColorFilter(filter);
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}

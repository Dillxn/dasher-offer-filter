package com.local.dasherfilter;

/**
 * Where each part of the homepage stands in one window: one fluid layout, the same at every size (the owner, 7 October
 * 2026, on 0.5.1's split screen: "I do not like how it only shows the map or the radar"; "it should be gradual and
 * seamless"). From the top: the band, the lines that need the user, then the stage, and the road along the bottom.
 *
 * <p>The band never fades. Its first row holds the mascot, the latest offer's tile ({@link VerdictTile}) and the dash's
 * counts at its end; its second, Autopilot's chip and the status words; the header's buttons stand at the second row's
 * end where the window is wide enough for them beside the chips, else on a third row of their own under it. How the
 * band folds goes by the window's width alone, never its height: over {@link #NARROW_DP} up to the width at which the
 * buttons fit beside the chips, the mascot shrinks from 64 to 48 dp into the corner, the room above it closes and the
 * status words' end pulls in to leave the buttons their room; from there, over {@link #RISE_DP}, the buttons rise into
 * the chips' row. Since 0.6.8 the buttons also lift into the first row, beside the tile, where the folded mascot, a
 * readable tile ({@link #TILE_FIT_DP}) and the buttons fit there.
 *
 * <p>The stage (0.6.86, the owner of 0.6.84's homepage: "my map is sparse and takes up a lot of real estate ... the
 * graph and atlas are the stars"). In a tall window it is stacked: the hours strip ({@link HourBlocks}) over the
 * skyline, both the page's width; under them the radar with the panel of recent offers beside it; then the Places
 * strip, the offer map zoomed to the places that matter. In a short window the radar and the skyline (under its hours
 * strip) stand side by side, and a wide one keeps a Places column beside the skyline. As the window shrinks, what must
 * go gives way least important first: the road; the skyline's height above {@link #CHART_MOST_DP} and Places' above
 * {@link #MAP_DP}; the skyline down to what it had beside the radar; Places down to its least and then away (this
 * drops the October 2026 rule that every picture stays at every size, for the map alone); the hours strip down to its
 * caption row; and then the stage turns, gradually, to side by side ({@link #turnsFrom}). In the turn every edge moves
 * together: first up and down (the skyline's column shortens to the strip's line as the radar comes up beside it),
 * then across (the skyline and the strip narrow to the right of the radar as the panel fades), none faster than
 * {@link #TURN_RATE} times the window's edge. Side by side, the radar's icons tuck in towards its rim so its circle
 * keeps its least in a radar as short as {@link #TUCKED_DP}, and only below that does the stage fade.
 *
 * <p>Every size and place is a continuous function of the window's width and height, with no threshold anywhere. A part
 * is used (touched, heard) only while it is wholly there; the band and the lines never go, and below what they need the
 * page scrolls.
 *
 * <p>Pure arithmetic in pixels with no Android type, so every window size can be checked.
 */
final class FluidLayout {
    // ---- The band ----
    /** The band's sides, and the room between its parts (the tile and the counts, the chips and the buttons). */
    static final float BAND_SIDE_DP = 4;
    static final float BAND_GAP_DP = 4;
    /** The room above the band while its first row is open (none once it is folded). */
    static final float STRIP_TOP_DP = 8;
    /** The mascot's ring across and its room from the page's left, open and folded; and the room before the tile. */
    static final float MASCOT_DP = 64;
    static final float MASCOT_FOLDED_DP = 48;
    static final float MASCOT_LEFT_DP = 12;
    static final float MASCOT_LEFT_FOLDED_DP = 4;
    static final float TILE_GAP_DP = 12;
    static final float TILE_GAP_FOLDED_DP = 4;
    /** The chips' row and the buttons' (a touch target and its room each), and the least of the first row. */
    static final float ROW_DP = 56;
    static final float ROW1_LEAST_DP = 48;
    /**
     * The band folds over {@link #NARROW_DP} of the width up to where the buttons fit beside the chips, and the
     * buttons rise over {@link #RISE_DP} from there. With a fifth button (Open Dasher, until 0.6.34) that width is
     * up to {@link #FULL_SCREEN_EXTRA_DP} more, in step with the buttons' width past {@link #FOUR_BUTTONS_DP} over one
     * more button's {@link #BUTTON_STEP_DP}.
     */
    static final float NARROW_DP = 68;
    static final float RISE_DP = 40;
    static final float FULL_SCREEN_EXTRA_DP = 64;
    static final float FOUR_BUTTONS_DP = 212;
    static final float BUTTON_STEP_DP = 52;
    /**
     * The latest offer's tile reads at this width beside the buttons: from where the folded mascot, this tile and the
     * buttons fit in the first row, the buttons rise into it over {@link #LIFT_RISE_DP} (0.6.8, the owner's mockup:
     * the buttons in the verdict's row beside Dasher), once the tile has pulled in to leave them their room.
     */
    static final float TILE_FIT_DP = 140;
    static final float LIFT_RISE_DP = 32;

    // ---- The stage ----
    /** The parts' heights where each reads well, and their least. */
    static final float ROAD_DP = 78;
    /** The hours strip over the skyline: its least (the caption row it grew from, side by side) and where it reads well. */
    static final float CAPTION_DP = 48;
    static final float HOURS_DP = 82;
    /** The skyline beside the radar: where it reads well and its least; stacked, the most it takes before the map grows. */
    static final float CHART_DP = 80;
    static final float CHART_LEAST_DP = 56;
    static final float CHART_MOST_DP = 300;
    /** The Places strip: where it reads well, its least (it fades away below that) and the most it takes. */
    static final float MAP_DP = 150;
    static final float MAP_LEAST_DP = 84;
    static final float MAP_MOST_DP = 260;
    static final float AREA_LINE_DP = 48;
    /** The radar's radius where it reads well, its least, and the most it has under the skyline (stacked). */
    static final float RADIUS_DP = 84;
    static final float RADIUS_LEAST_DP = 56;
    static final float RADIUS_TALL_DP = 104;
    /**
     * The fastest any part moves while the stage turns, against the window's edge (0.6.86: 8, from 5, so the turn's
     * in-between arrangements span fewer window heights).
     */
    static final float TURN_RATE = 8f;
    /** Side by side, the skyline's column fades by the width alone as it narrows below this. */
    static final float COLUMN_LEAST_DP = 100;
    /** Side by side in a wide window, a Places column opens beside the skyline once its column passes this width. */
    static final float CHART_WIDE_DP = 440;
    static final float MAP_COLUMN_MOST_DP = 360;
    /** The panel beside the radar is wholly there from this width (it fades in from narrower). */
    static final float PANEL_LEAST_DP = 132;
    /** The least stage before anything fades, side by side: the radar's least circle with its icons tucked in. */
    static final float TUCKED_DP = 116;

    // ---- The radar's icons: the constellation's own as the page's sky (MinimumsStarView) ----
    /**
     * An icon stands this far from the end of its spoke where the radar has its room, down to the least as the page
     * tucks it in towards the rim in a radar shorter than 132 dp; it is this large, and keeps this far inside the
     * radar's box.
     */
    static final float ICON_GAP_DP = MinimumsStarView.ICON_GAP_DP;
    static final float ICON_GAP_LEAST_DP = MinimumsStarView.ICON_GAP_LEAST_DP;
    static final float ICON_DP = MinimumsStarView.BACKDROP_ICON_DP;
    static final float ICON_EDGE_DP = MinimumsStarView.ICON_EDGE_DP;
    /** The room kept past the circle's rim at the radar's top and bottom: this much, the least as the icons tuck in. */
    static final float RIM_EDGE_DP = 4;
    static final float RIM_EDGE_LEAST_DP = 2;
    /** The radar's spokes stand 30 degrees above and below level; its icons' middles stand this far past their ends. */
    private static final float COS = (float) Math.cos(Math.toRadians(MinimumsStarView.SPREAD));
    private static final float SIN = (float) Math.sin(Math.toRadians(MinimumsStarView.SPREAD));
    private static final float ICON_ACROSS_DP = 4 + 11 + 4;

    /** A box in the page's pixels. */
    static final class Box {
        float left;
        float top;
        float right;
        float bottom;

        void set(float left, float top, float right, float bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        float width() {
            return right - left;
        }

        float height() {
            return bottom - top;
        }

        @Override public String toString() {
            return "[" + Math.round(left) + "," + Math.round(top) + "][" + Math.round(right) + ","
                    + Math.round(bottom) + "]";
        }
    }

    private final float density;

    // ---- What the page measured, in pixels ----
    /** The page's width, and the height it is given (zero or less: as short as it can be). */
    int width;
    int height;
    int linesHeight;
    /** Whether the line naming the map's chosen area is shown (it then stands under the map). */
    boolean areaLine;
    /** Whether the offer map works (on, with location allowed): without it, Places takes no room (0.6.86). */
    boolean places = true;
    /** The latest offer's tile's own height ({@link VerdictTile#heightFor}), the same whatever it shows. */
    int tileHeight;
    /** The counts' own width ({@link FilterHeroView#countsWidth}). */
    int countsWidth;
    /** The chips side by side at their widest words ({@link AutopilotChip.Row#widestChips}). */
    int chipsMost;
    /** The header's buttons side by side: the header's own width less its title's room. */
    int buttonsWidth;

    // ---- Where everything stands, in pixels ----
    /** The band: the mascot, the tile and the counts in its first row; the chips' row; the header with its buttons. */
    final Box mascot = new Box();
    final Box tile = new Box();
    final Box counts = new Box();
    final Box chipRow = new Box();
    final Box header = new Box();
    final Box lines = new Box();
    final Box stage = new Box();
    final Box radar = new Box();
    /** The hours strip (the skyline's caption row before 0.6.86) and the skyline under it. */
    final Box caption = new Box();
    final Box chart = new Box();
    /** The recent offers' panel beside the radar, stacked (0.6.86). */
    final Box panel = new Box();
    final Box map = new Box();
    final Box area = new Box();
    final Box road = new Box();
    /** The radar's circle in the page: its middle and radius; and how far its icons stand from the spokes' ends. */
    float radarX;
    float radarY;
    float radius;
    float iconGap;
    /** How much of each part that can fade is there (1: wholly, 0: gone). */
    float horizonShown;
    float stageShown;
    float roadShown;
    float mapShown;
    float panelShown;
    /** The turn, from stacked (0) to side by side (1); and the same again, as the inner turn was before 0.6.8. */
    float turn;
    float inner;
    /**
     * How far the band has folded: the mascot into the corner with the status words' end pulled in (0 to 1), then the
     * buttons risen into the chips' row (0 to 1); and the band's height.
     */
    float narrow;
    float rise;
    /** How far the buttons have lifted from the chips' row into the first row (0 to 1). */
    float lift;
    float band;
    /** The page's whole height: the height given, or what never goes when that is more. */
    int total;

    FluidLayout(float density) {
        this.density = density;
    }

    private float dp(float value) {
        return value * density;
    }

    private static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }

    // ---- The radar's own box: its circle, the spokes' icons above and below them, and a little edge. ----

    /**
     * How far the icons stand from the spokes' ends in a radar {@code height} pixels tall, in pixels: the whole
     * {@link #ICON_GAP_DP} from 132 dp up, tucked in towards the rim below that, to {@link #ICON_GAP_LEAST_DP} at
     * {@link #TUCKED_DP}, so the radar keeps its least circle down to that height.
     */
    float gapFor(float height) {
        return dp(Math.max(ICON_GAP_LEAST_DP, Math.min(ICON_GAP_DP, (height / density - TUCKED_DP) / 2
                + ICON_GAP_LEAST_DP)));
    }

    /** The room kept past the rim at the radar's top and bottom while its icons stand {@code gap} pixels out. */
    float rimEdge(float gap) {
        return dp(RIM_EDGE_LEAST_DP + (gap / density - ICON_GAP_LEAST_DP) * (RIM_EDGE_DP - RIM_EDGE_LEAST_DP)
                / (ICON_GAP_DP - ICON_GAP_LEAST_DP));
    }

    /** The height the radar's box needs for a circle of {@code radius}, its icons the whole gap out. */
    float radarHeight(float radius) {
        return 2 * Math.max(radius + rimEdge(dp(ICON_GAP_DP)), SIN * radius + dp(ICON_GAP_DP + ICON_DP + ICON_EDGE_DP));
    }

    /** The width it needs: the spokes' icons inside the box (the circle's rim may run past its sides, faded). */
    float radarWidth(float radius) {
        return 2 * (COS * radius + dp(ICON_ACROSS_DP));
    }

    /**
     * The largest circle a box {@code width} by {@code height} holds, its icons as far out as that height lets them
     * stand ({@link #gapFor}); 0 for none. Above the circle's top or above the upper icons, whichever stands higher.
     */
    float radiusIn(float width, float height) {
        float gap = gapFor(height);
        float across = (width / 2 - dp(ICON_ACROSS_DP)) / COS;
        float rim = height / 2 - rimEdge(gap);
        float icons = (height / 2 - (gap + dp(ICON_DP + ICON_EDGE_DP))) / SIN;
        return Math.max(0, Math.min(across, Math.min(rim, icons)));
    }

    // ---- The band ----

    /**
     * The width from which the buttons rise into the chips' row: the band's sides, the chips at their widest, the
     * buttons and the room between them, and with a fifth button up to {@link #FULL_SCREEN_EXTRA_DP} more.
     */
    private float risesFrom() {
        return risesFromWithoutExtra() + dp(FULL_SCREEN_EXTRA_DP) * fullScreen();
    }

    private float risesFromWithoutExtra() {
        return dp(BAND_SIDE_DP) + chipsMost + dp(BAND_GAP_DP) + buttonsWidth + dp(BAND_SIDE_DP);
    }

    /** How much the band is a full screen's (its five buttons): 0 to 1. */
    private float fullScreen() {
        return clamp((buttonsWidth - dp(FOUR_BUTTONS_DP)) / dp(BUTTON_STEP_DP));
    }

    /** The folded band's height: what it is once the buttons stand in the chips' row. */
    private float bandFolded;

    /**
     * The band, by the window's width alone. Its first row is as tall as the mascot, the tile or a touch target,
     * whichever is tallest: the mascot at its start, the counts at its end (their whole width where the window has it,
     * else what there is past the mascot) and the tile between them, all in the row's middle. The chips' row under it
     * from the mascot's left, as wide as the chips at their widest at least, else to where the buttons' room begins
     * once the band folds; the header's buttons at the end of the row under that, rising into the chips' row as the
     * window widens. The header's box takes its title's room at the buttons' left, and keeps its whole width where the
     * window has it, so no button is squeezed.
     */
    private void band() {
        float risesFrom = risesFrom();
        // 0.6.12 (the owner, 13 October 2026, of 0.6.11 on his 411 dp full screen: "still awkward negative space gaps"): on
        // a full screen's band (its five buttons) the status words keep the row's whole width until the buttons are about
        // to rise beside them, then pull in over NARROW_DP, and only then do the buttons rise; before 0.6.12 they pulled
        // in ahead of it, leaving the row's end empty over the buttons' own row. Beside Dasher it stays as it was, so the
        // mockup's window keeps its buttons in the tile's row.
        float shift = dp(NARROW_DP) * fullScreen();
        float pulled = clamp((width - (risesFrom - dp(NARROW_DP) + shift)) / dp(NARROW_DP));
        // A full screen's buttons rise over a quarter more, so the stage under the band grows no faster than its turn
        // allows where they rise later.
        float riseSpan = dp(RISE_DP) * (1 + 0.25f * fullScreen());
        rise = clamp((width - risesFrom - shift) / riseSpan);
        // The buttons lift into the first row in two steps, one after the other, so nothing overlaps on the way and
        // nothing moves more than three times as fast as the window's edge: the tile pulls in to leave them their room,
        // then they rise into it.
        float pull = buttonsWidth + dp(BAND_GAP_DP);
        float making = pull / 3;
        float rising = dp(LIFT_RISE_DP);
        float liftsFrom = Math.max(risesFrom + shift + riseSpan, dp(MASCOT_LEFT_FOLDED_DP + MASCOT_FOLDED_DP
                + TILE_GAP_FOLDED_DP + TILE_FIT_DP + BAND_GAP_DP + BAND_SIDE_DP) + countsWidth + pull);
        float room = clamp((width - (liftsFrom - making)) / making);
        lift = clamp((width - liftsFrom) / rising);
        narrow = clamp((width - (risesFrom - dp(NARROW_DP))) / dp(NARROW_DP));
        float ring = dp(MASCOT_DP - (MASCOT_DP - MASCOT_FOLDED_DP) * narrow);
        float left = dp(MASCOT_LEFT_DP - (MASCOT_LEFT_DP - MASCOT_LEFT_FOLDED_DP) * narrow);
        float top = dp(STRIP_TOP_DP) * (1 - narrow);
        float first = Math.max(Math.max(ring, tileHeight), dp(ROW1_LEAST_DP));
        float firstFolded = Math.max(Math.max(dp(MASCOT_FOLDED_DP), tileHeight), dp(ROW1_LEAST_DP));
        float second = top + first;
        mascot.set(left, top + (first - ring) / 2, left + ring, top + (first + ring) / 2);
        float countsTall = dp(FilterHeroView.COUNTS_HEIGHT_DP);
        // The tile is never squeezed under a touch target's width: wide counts (a large font) give way to it.
        float tileGap = dp(TILE_GAP_DP - (TILE_GAP_DP - TILE_GAP_FOLDED_DP) * narrow);
        float countsLeft = Math.max(width - dp(BAND_SIDE_DP) - countsWidth - pull * room,
                mascot.right + tileGap + dp(ROW1_LEAST_DP) + dp(BAND_GAP_DP));
        counts.set(countsLeft, top + (first - countsTall) / 2, Math.max(countsLeft,
                width - dp(BAND_SIDE_DP) - pull * room),
                top + (first + countsTall) / 2);
        float tileLeft = Math.min(mascot.right + tileGap, counts.left);
        float tileRight = counts.left - dp(BAND_GAP_DP);
        tile.set(tileLeft, top + (first - tileHeight) / 2, Math.max(tileLeft, tileRight),
                top + (first + tileHeight) / 2);
        float wordsEnd = width - dp(BAND_SIDE_DP) - pull * pulled;
        chipRow.set(left, second, Math.min(width, Math.max(wordsEnd, left + chipsMost)), second + dp(ROW_DP));
        float buttonsTop = (second + dp(ROW_DP) * (1 - rise)) * (1 - lift)
                + Math.max(0, top + (first - dp(ROW_DP)) / 2) * lift;
        float buttonsLeft = Math.max(0, width - dp(BAND_SIDE_DP) - buttonsWidth);
        // On a row of their own the buttons spread across it (the header's box the band's width), closing in to the
        // row's end before they rise beside the words, no faster than the band's rate.
        float closed = Math.max(0, buttonsLeft - dp(BAND_GAP_DP));
        float span = Math.max(dp(NARROW_DP), (chipsMost + shift + risesFrom - risesFromWithoutExtra()) / 1.9f);
        float spread = clamp((risesFrom + shift - width) / span);
        float headerLeft = closed * (1 - spread) + Math.min(closed, dp(BAND_SIDE_DP)) * spread;
        header.set(headerLeft, buttonsTop, Math.max(headerLeft, Math.min(width, closed + buttonsWidth + dp(BAND_GAP_DP))),
                buttonsTop + dp(ROW_DP));
        band = second + dp(ROW_DP) + dp(ROW_DP) * (1 - rise);
        bandFolded = firstFolded + dp(ROW_DP);
    }

    /**
     * Works out where everything stands. The band first, by the width alone, then the lines under it. The road takes
     * room only beyond what every part reads well at, and only as if the band were folded, so the band's fold gives
     * its room to the stage, never to the road.
     */
    void solve() {
        band();
        lines.set(0, band, width, band + linesHeight);
        float folded = height - linesHeight - bandFolded;
        float under = Math.max(0, height - band - linesHeight);
        float roadHeight = Math.max(0, Math.min(dp(ROAD_DP), Math.min(under, folded - dp(ROW_DP)) - settled()));
        float stageHeight = under - roadHeight;
        stage.set(0, lines.bottom, width, lines.bottom + stageHeight);
        road.set(0, stage.bottom, width, stage.bottom + roadHeight);
        roadShown = roadHeight / dp(ROAD_DP);
        arrange(stageHeight);
        total = Math.max(height, Math.round(road.bottom));
    }

    /**
     * The stage at which the road begins: stacked, with the turn over (its longest moves, at most the hours strip, the
     * skyline and the radar's tier down and the page's width across, at {@link #TURN_RATE}), the hours strip grown and
     * the Places strip (when it works) at its own height.
     */
    private float settled() {
        float turned = (dp(HOURS_DP) + stackedChartLeast() + tallTier() + width) / TURN_RATE;
        float grown = dp(HOURS_DP - CAPTION_DP) + (places ? dp(MAP_DP) + (areaLine ? dp(AREA_LINE_DP) : 0) : 0);
        return turnsFrom() + Math.max(turned, grown);
    }

    // ---- Stacked: the hours strip and the skyline the page's width, the radar and the panel, then Places ----

    /** The radar's circle under the skyline: as large as half the page holds, between its least and its most there. */
    private float tallRadius() {
        return Math.max(dp(RADIUS_LEAST_DP), Math.min(dp(RADIUS_TALL_DP), radiusIn(width / 2f, Float.MAX_VALUE)));
    }

    /** The radar's column under the skyline, and its tier's height. */
    private float tallSide() {
        return Math.min(width, radarWidth(tallRadius()));
    }

    private float tallTier() {
        return radarHeight(tallRadius());
    }

    /**
     * The stage's height from which it turns from side by side towards stacked: where the skyline, the page's width over
     * the radar's tier with the hours strip at its least, has about the room it had in its column beside the radar.
     */
    float turnsFrom() {
        float share = Math.max(0.05f, tallSide() / Math.max(1f, width));
        return dp(CAPTION_DP) + tallTier() / share;
    }

    /** The skyline's height stacked, where the turn begins. */
    private float stackedChartLeast() {
        return Math.max(dp(CHART_LEAST_DP), turnsFrom() - dp(CAPTION_DP) - tallTier());
    }

    // The parts' boxes as {left, top, right, bottom}: side by side (s), stacked (t) and as laid out (c): the radar,
    // the hours strip, the skyline, the panel, the map and its area's line.
    private final float[][] s = new float[6][4];
    private final float[][] t = new float[6][4];
    private final float[][] c = new float[6][4];
    private static final int RADAR = 0;
    private static final int HOURS = 1;
    private static final int CHART = 2;
    private static final int PANEL = 3;
    private static final int MAP = 4;
    private static final int AREA = 5;

    /**
     * Stacked in a stage {@code height} tall, at least {@link #turnsFrom}: the hours strip over the skyline, the radar
     * and the panel beside it, then Places, each the page's width but the radar. Growing from the turn, the hours strip
     * grows to {@link #HOURS_DP} first, then Places to {@link #MAP_DP}, then the skyline to {@link #CHART_MOST_DP}, then
     * Places to {@link #MAP_MOST_DP}, and the skyline takes the rest; so as the window shrinks Places gives way first.
     */
    private void stacked(float top, float height) {
        float tier = tallTier();
        float side = tallSide();
        float chart = stackedChartLeast();
        float more = Math.max(0, height - dp(CAPTION_DP) - chart - tier);
        float grow = Math.min(more, dp(HOURS_DP - CAPTION_DP));
        float hours = dp(CAPTION_DP) + grow;
        more -= grow;
        float strip = 0;
        if (places) {
            grow = Math.min(more, dp(MAP_DP) + (areaLine ? dp(AREA_LINE_DP) : 0));
            strip = grow;
            more -= grow;
        }
        grow = Math.min(more, Math.max(0, dp(CHART_MOST_DP) - chart));
        chart += grow;
        more -= grow;
        if (places) {
            grow = Math.min(more, dp(MAP_MOST_DP - MAP_DP));
            strip += grow;
            more -= grow;
        }
        chart += more;
        float y = top;
        put(t[HOURS], 0, y, width, y + hours);
        y += hours;
        put(t[CHART], 0, y, width, y + chart);
        y += chart;
        put(t[RADAR], 0, y, side, y + tier);
        put(t[PANEL], side, y, width, y + tier);
        y += tier;
        float line = areaLine ? Math.min(dp(AREA_LINE_DP), strip / 2) : 0;
        put(t[MAP], 0, y, width, y + strip - line);
        put(t[AREA], 0, y + strip - line, width, y + strip);
    }

    // ---- Side by side: the radar beside the skyline (and Places beside it, in a wide window) ----

    /**
     * The radar's column side by side in a stage {@code height} tall: as wide as its circle there needs, at most half
     * the page, at least its least circle's (or half the page, if less), and leaving the skyline its least where it can.
     */
    private float sideBySideRadar(float height) {
        float half = width / 2f;
        float least = Math.min(radarWidth(dp(RADIUS_LEAST_DP)), half);
        float side = Math.max(Math.min(radarWidth(radiusIn(Float.MAX_VALUE, height)), half), least);
        return Math.min(side, Math.max(least, width - dp(COLUMN_LEAST_DP)));
    }

    /**
     * Side by side in a stage {@code height} tall: the radar on the left, the stage's height; the hours strip at its
     * least over the skyline; and, in a window wide enough, Places in a column of its own at the right (over its area's
     * line). No panel.
     */
    private void sideBySide(float top, float height) {
        float bottom = top + height;
        float side = sideBySideRadar(height);
        float rest = width - side;
        float column = places ? Math.max(0, Math.min(dp(MAP_COLUMN_MOST_DP), rest - dp(CHART_WIDE_DP))) : 0;
        float right = width - column;
        put(s[RADAR], 0, top, side, bottom);
        put(s[HOURS], side, top, right, top + Math.min(dp(CAPTION_DP), height));
        put(s[CHART], side, s[HOURS][3], right, bottom);
        put(s[PANEL], right, bottom, right, bottom);
        float line = areaLine && column > 0 ? Math.min(dp(AREA_LINE_DP), height / 2) : 0;
        put(s[MAP], right, top, width, bottom - line);
        put(s[AREA], right, bottom - line, width, bottom);
    }

    /**
     * The stage {@code height} tall. Up to {@link #turnsFrom} it stands side by side; from there it turns, gradually,
     * to stacked. Every edge moves together, so all arrive at once: first up and down, then across, the longest move at
     * {@link #TURN_RATE} pixels for each pixel of the stage's height. The panel stands where it ends and comes in as the
     * skyline widens over the radar. Below {@link #TUCKED_DP} the stage fades.
     */
    private void arrange(float height) {
        float top = stage.top;
        sideBySide(top, height);
        copy(s, c);
        float from = turnsFrom();
        float second = 0;
        mapComing = 1;
        if (height <= from) {
            turn = 1;
        } else {
            stacked(top, height);
            float travelled = TURN_RATE * (height - from);
            // Places slides from its column beside the skyline only as far as that column shows; with none (most
            // windows) it stands where it ends and comes in with the panel, so it neither holds the turn back nor jumps.
            float seen = clamp((s[MAP][2] - s[MAP][0]) / dp(COLUMN_LEAST_DP));
            float down = 1;
            float across = 1;
            for (int k = 0; k < c.length; k++) {
                if (k == PANEL) continue;
                float weight = k == MAP || k == AREA ? seen : 1;
                down = Math.max(down, weight * Math.max(Math.abs(s[k][1] - t[k][1]), Math.abs(s[k][3] - t[k][3])));
                across = Math.max(across, weight * Math.max(Math.abs(s[k][0] - t[k][0]),
                        Math.abs(s[k][2] - t[k][2])));
            }
            float first = Math.min(1, travelled / down);
            second = Math.min(1, Math.max(0, travelled - down) / across);
            for (int k = 0; k < c.length; k++) {
                if (k == PANEL) continue;
                c[k][0] = lerp(s[k][0], t[k][0], second);
                c[k][1] = lerp(s[k][1], t[k][1], first);
                c[k][2] = lerp(s[k][2], t[k][2], second);
                c[k][3] = lerp(s[k][3], t[k][3], first);
                if (k == MAP || k == AREA) {
                    for (int e = 0; e < 4; e++) c[k][e] = lerp(t[k][e], c[k][e], seen);
                }
            }
            mapComing = seen + (1 - seen) * second;
            System.arraycopy(t[PANEL], 0, c[PANEL], 0, 4);
            c[PANEL][0] = Math.min(c[PANEL][2], Math.max(t[PANEL][0], c[RADAR][2]));
            turn = 1 - 0.5f * first - 0.5f * second;
        }
        inner = turn;
        radar.set(c[RADAR][0], c[RADAR][1], c[RADAR][2], c[RADAR][3]);
        caption.set(c[HOURS][0], c[HOURS][1], c[HOURS][2], c[HOURS][3]);
        chart.set(c[CHART][0], c[CHART][1], c[CHART][2], c[CHART][3]);
        panel.set(c[PANEL][0], c[PANEL][1], c[PANEL][2], c[PANEL][3]);
        map.set(c[MAP][0], c[MAP][1], c[MAP][2], c[MAP][3]);
        area.set(c[AREA][0], c[AREA][1], c[AREA][2], c[AREA][3]);
        iconGap = gapFor(radar.height());
        radius = radiusIn(radar.width(), radar.height());
        radarX = (radar.left + radar.right) / 2;
        radarY = (radar.top + radar.bottom) / 2;
        // The skyline fades only as its column narrows below its least; Places as its column narrows or its strip
        // shortens below their least; the panel by its width, once the turn brings it in.
        horizonShown = clamp(chart.width() / dp(COLUMN_LEAST_DP));
        mapShown = places ? mapComing
                * clamp(Math.min(map.width() / dp(COLUMN_LEAST_DP), map.height() / dp(MAP_LEAST_DP))) : 0;
        panelShown = second * clamp(panel.width() / dp(PANEL_LEAST_DP));
        // A pixel's rounding short of its least the stage is still wholly there (its knobs keep their touches); it
        // fades from there at the same rate, never in a step.
        stageShown = Math.min(1, height / (dp(TUCKED_DP) - 1));
    }

    /** How far Places has come in through the turn (1 outside it). */
    private float mapComing = 1;

    private static float lerp(float from, float to, float share) {
        return from + (to - from) * share;
    }

    private static void copy(float[][] from, float[][] to) {
        for (int k = 0; k < from.length; k++) System.arraycopy(from[k], 0, to[k], 0, 4);
    }

    private static void put(float[] box, float left, float top, float right, float bottom) {
        box[0] = left;
        box[1] = top;
        box[2] = right;
        box[3] = bottom;
    }
}

package com.local.dasherfilter;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import java.util.function.BooleanSupplier;
import android.view.WindowManager;
import android.widget.Toast;

/**
 * Keeps the filter's tab ({@link DasherTab}) over Dasher while Dasher fills the screen, and over Dasher's half of a
 * split screen beside another app (Maps beside Dasher is a driving layout of its own: the owner's approval, A2); split
 * beside Offer Filter's own half, which has the mascot, only its slim coloured peek over an offer that passes or needs
 * review (0.6.3, the owner: the colour code in split mode too), and no tab otherwise. It is an accessibility overlay:
 * no extra permission. It starts on the left edge a little above the middle; the user drags it up or down either
 * edge, or across to the other edge (it lands on the nearer one), and it stays where it was put, one place for
 * portrait, one for landscape and one for a split screen. A drag is never a tap. At rest about half of it is tucked past the edge. During
 * an offer or its confirmation, during a delivery, and on a screen not recognised during a dash, only a slim peek
 * shows, so it covers none of Dasher's offer or delivery; over an offer that passes it is green, over one that needs
 * review amber (presentation only). Away from an offer a tap on the peek brings the tab out for a few seconds; over an
 * offer the peek takes no touches at all, so every touch there is Dasher's. A tap on the tab brings Offer Filter's own
 * screen in front of Dasher, as it was, and the same tab on Offer Filter's screen, with Dasher's icon, goes back
 * (0.6.33, with split screen retired: the owner, 22 October 2026, "instead can we have an easy way to swap back to the
 * offerfilter app?"; the twin since 0.6.34, in its place: {@link #tabOnRight}). A touch held
 * on the tab pauses or resumes auto-decline, as tapping the mascot does (a tap did that before 0.6.33); with no rule
 * saved yet, both open Offer Filter. A tap during an automatic decline is a touch like any other, so that offer is
 * handed back to the user.
 *
 * <p>Beside the tab (or, in split screen beside another app, at the top of Dasher's half) a {@link DasherGuide} points
 * toward the best offer area, only while Dasher's screen positively shows the wait for offers
 * ({@link DasherScene#WAITING}): never over an offer, a confirmation, a delivery or a screen not recognised. Beside
 * Offer Filter's own half it does not show: that half's offer map and its area line say the same, how far and which
 * way included (0.6.3, the owner: "we have two sections displaying nearest hotspot in split mode"). Touches pass
 * through it. Under the tab, over
 * the wait for offers only and while Dasher fills the screen, the {@link BackToMapChip} offers a way back to the map
 * the user was in when the screen reader says so; from any change of Dasher's until a read sees it, it takes no
 * touches ({@link #dasherChanged}). A tap on the tab acts only while Android's list of windows still has Dasher on
 * screen: the screen reader hears nothing of another app coming in front.
 *
 * <p>Beside the tab's shown part, a {@link ScoreTag} says what the offer on screen scored, once the rules decided
 * it: while the app declines it, while it passes and while it is the user's to decide, and for
 * {@link #SCORE_STAYS_MS} after a declined one left, so a quick glance still catches it (0.6.21, the owner,
 * a map beside Dasher: "I want to be able to see at a small glance the score of the offer as it's being declined").
 * Never beside Offer Filter's own half, whose homepage has it; touches pass through it, and the guide waits until it
 * goes.
 *
 * <p>All are laid out in screen coordinates (as Android reports Dasher's window bounds), not below the status bar,
 * so they land where they are placed over Dasher. All of it runs on the main thread.
 */
final class DasherOverlay implements DasherTab.Listener {
    /** Where the tab's top sits until the user moves it, as a share of the screen's height. */
    static final float TOP_SHARE = 0.38f;
    private static final String PREFS = "dasher_overlay";
    private static final String SHOWN = "shown";
    private static final String RIGHT = "tab_right_";
    private static final String TOP = "tab_top_";
    /** A tab tucked away for a delivery comes out at a tap for this long after the last tap, then tucks away again. */
    static final long OUT_FOR_MS = 6_000;
    /** The tab keeps this far from the top and the bottom of Dasher's window (the status and navigation bars). */
    static final int TOP_MARGIN_DP = 48;
    static final int BOTTOM_MARGIN_DP = 64;
    /** One "Move up" or "Move down" from a screen reader. */
    static final int STEP_DP = 64;
    /** Between the tab and the guide beside it. */
    private static final int GUIDE_GAP_DP = 6;
    /** Between the tab and the Back to map chip under it. */
    private static final int CHIP_GAP_DP = 8;
    /** In split screen, the guide's top is this far below the top of Dasher's half (below the status bar). */
    static final int GUIDE_BELOW_TOP_DP = 72;

    /** A declined offer's score stays beside the tab this long after the offer left. */
    static final long SCORE_STAYS_MS = 5_000;
    /** Between the tab's shown part and the score tag beside it. */
    private static final int SCORE_GAP_DP = 4;

    /** The guide is worked out again at most this often (it reads the areas and the last known position). */
    static final long GUIDE_EVERY_MS = 10_000;

    private final AccessibilityService service;
    private DasherTab tab;
    private DasherGuide guide;
    private BackToMapChip chip;
    private ScoreTag scoreTag;
    /** The store Dasher's directions head to, beside the tab on the way to a pickup (0.6.88). */
    private StoreTag storeTag;
    /** What the store tag names ("" for none): set before each sync. */
    private String pickupStore = "";
    private MessagePromptCard messageCard;
    /** Current customer delivery lifecycle message suggestion, or null when none should show. */
    private CustomerMessages.Prompt messagePrompt;
    private boolean messagePromptCurrent;
    private MessagePromptCard.Listener messageListener;
    private Runnable openMessagePrompt;
    /** When you opened the message card from the tab: then it comes up whole. */
    private long openedByHandAt = -10_000L;
    /**
     * What the score tag shows: a score (-1 for none) and what came of its offer (DECLINE, KEEP or REVIEW), and
     * whether its DECLINE is only what auto-decline would do (paused, 0.6.35: nothing tapped).
     */
    private int tagScore = -1;
    private OfferRule.Result tagResult;
    private boolean tagWould;
    /** Until when (uptime) a declined offer's score stays now that its offer left; 0 while the offer is up. */
    private long tagStaysUntil;
    private final Runnable tagAgain = this::tagTimedOut;
    /** What a tap on the chip does (the screen reader's: back to the map), or null for nothing. */
    private Runnable backToMap;
    /**
     * What a tap on the tab does (the screen reader's: Offer Filter's own screen in front), whether Android took it;
     * null for nothing.
     */
    private BooleanSupplier openOurs;
    /** Whether the screen reader wants the chip shown now. */
    private boolean chipWanted;
    /**
     * Whether the read that wants the chip shown began after Dasher's last change: only then does the chip take touches.
     * Any change of Dasher's since may be an offer drawing under it, which is never under a chip that takes touches
     * (every touch there is Dasher's) until a read after the change finds the wait for offers still there.
     */
    private boolean chipCurrent;
    private DasherGuide.Pointer pointer;
    private long pointerAt = -GUIDE_EVERY_MS;
    private long pointerVersion = -1;
    private final Rect area = new Rect();
    private boolean split;
    /** Split with Offer Filter's own half beside Dasher's: the mascot is there, so no tab. */
    private boolean oursBeside;
    /** The offer on screen passes (KEEP) or needs review (REVIEW): the slim peek's tint; null otherwise. */
    private OfferRule.Result verdict;
    private DasherScene scene = DasherScene.UNKNOWN;
    /** Whether a dash is on, as far as the app has seen ({@link Dashing#now}). */
    private boolean dashing;
    /** Until when (uptime) a tab tucked away for a delivery stays out after a tap. */
    private long outUntil;
    private boolean dragging;
    private boolean suspended;
    private int dragFromX;
    private int dragFromY;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tuckAgain = this::layoutTab;
    private Ui ui;

    DasherOverlay(AccessibilityService service) {
        this.service = service;
    }

    /** Whether the tab may show over Dasher; on unless turned off (no switch: it is always on for users). */
    static boolean enabled(Context context) {
        return prefs(context).getBoolean(SHOWN, true);
    }

    static void setEnabled(Context context, boolean on) {
        prefs(context).edit().putBoolean(SHOWN, on).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Whether anything of it is over Dasher now. */
    boolean isShowing() {
        return !suspended && (tab != null || guide != null || messageCard != null);
    }

    DasherTab tab() {
        return tab;
    }

    DasherGuide guide() {
        return guide;
    }

    BackToMapChip chip() {
        return chip;
    }

    ScoreTag scoreTag() {
        return scoreTag;
    }

    MessagePromptCard messageCard() {
        return messageCard;
    }

    /** What a tap on the Back to map chip does (main thread). */
    void setBackToMap(Runnable tap) {
        backToMap = tap;
    }

    /** What a tap on the tab does (main thread): Offer Filter's own screen in front; whether Android took it. */
    void setOpenOurs(BooleanSupplier tap) {
        openOurs = tap;
    }

    /** Callbacks for the customer delivery message approval card (main thread). */
    void setMessageListener(MessagePromptCard.Listener listener) {
        messageListener = listener;
    }

    /**
     * The store Dasher's own directions head to on the way to a pickup ("" for none), shown beside the tab from the
     * next sync (0.6.88).
     */
    void setPickupStore(String store) {
        pickupStore = store == null ? "" : store.trim();
    }

    /** Opens a manual customer message prompt when the tucked tab is tapped during a delivery (main thread). */
    void setOpenMessagePrompt(Runnable tap) {
        openMessagePrompt = tap;
    }

    /**
     * Follows Dasher: {@code dasher} is where it is on screen (null when it is not), {@code split} whether that is
     * one half of a split screen, and {@code scene} what the last read made of Dasher's screen. Split, the other half is
     * taken for Offer Filter's own (no tab).
     */
    void sync(Rect dasher, boolean split, DasherScene scene) {
        sync(dasher, split, split, scene, null, -1, false, false, false, null, false);
    }

    /**
     * As {@link #sync(Rect, boolean, DasherScene)}: {@code oursBeside} whether the other half of a split screen is
     * Offer Filter's own (no tab then; beside another app the tab shows over Dasher's half), {@code verdict} the
     * decided offer on screen's KEEP or REVIEW (the slim peek's tint; DECLINE for one auto-decline would decline but
     * does not, for the score tag's outline), {@code backToMap} whether the Back to map chip
     * shows, and {@code chipCurrent} whether the read that wants it began after Dasher's last change (only then does
     * it take touches).
     */
    void sync(Rect dasher, boolean split, boolean oursBeside, DasherScene scene, OfferRule.Result verdict,
              boolean backToMap, boolean chipCurrent) {
        sync(dasher, split, oursBeside, scene, verdict, -1, false, backToMap, chipCurrent, null, false);
    }

    /**
     * As above, with the offer on screen's {@code score} (-1 for none) for the score tag, and whether the app's
     * Decline of it was taken ({@code declining}).
     */
    void sync(Rect dasher, boolean split, boolean oursBeside, DasherScene scene, OfferRule.Result verdict, int score,
              boolean declining, boolean backToMap, boolean chipCurrent) {
        sync(dasher, split, oursBeside, scene, verdict, score, declining, backToMap, chipCurrent, null, false);
    }

    /**
     * As above, with an optional customer delivery lifecycle message prompt ({@code messagePrompt}) and whether the
     * read that produced it began after Dasher's last change ({@code messagePromptCurrent}).
     */
    void sync(Rect dasher, boolean split, boolean oursBeside, DasherScene scene, OfferRule.Result verdict, int score,
              boolean declining, boolean backToMap, boolean chipCurrent,
              CustomerMessages.Prompt messagePrompt, boolean messagePromptCurrent) {
        if (dasher == null || dasher.isEmpty() || !enabled(service)) {
            hide();
            return;
        }
        suspended = false;
        area.set(dasher);
        this.split = split;
        this.oursBeside = split && oursBeside;
        this.scene = scene == null ? DasherScene.UNKNOWN : scene;
        this.verdict = verdict;
        this.chipWanted = backToMap;
        this.chipCurrent = backToMap && chipCurrent;
        this.messagePrompt = messagePrompt;
        this.messagePromptCurrent = messagePrompt != null && messagePromptCurrent;
        dashing = Dashing.now(service);
        noteScore(score, declining);
        // Beside Offer Filter's own half (which has the mascot) only the slim peek over a decided offer shows, in its
        // verdict's colour (the owner, 12 October 2026: "the color code should be available on split mode too"): it
        // takes no touches and covers none of the offer, as over Dasher full screen.
        if (this.oursBeside && !colourOnly()) {
            hideTab();
        } else {
            if (tab == null) show();
            if (tab != null) {
                tab.setVisibility(android.view.View.VISIBLE);
                tab.show(state(FilterStore.load(service)));
                if (!dragging) layoutTab();
            }
        }
        syncScore();
        syncStoreTag();
        syncGuide();
        syncChip();
        syncMessageCard();
    }

    /** Beside Offer Filter's own half: over an offer that passes or needs review, the coloured peek alone. */
    private boolean colourOnly() {
        return oursBeside && scene == DasherScene.OFFER
                && (verdict == OfferRule.Result.KEEP || verdict == OfferRule.Result.REVIEW);
    }

    // ---- The tab's place ----

    /** One place per orientation, as Dasher's window is now, and one for Dasher's half of a split screen. */
    private String orientation() {
        if (split) return "split";
        return orientation(area.width(), area.height());
    }

    /** The tab's place is kept for each orientation: "landscape" for a window wider than tall, else "portrait". */
    static String orientation(int width, int height) {
        return width > height ? "landscape" : "portrait";
    }

    private boolean onRight() {
        return tabOnRight(service, orientation());
    }

    /**
     * Which edge the tab is on in {@code orientation}, as the user left it (the left until moved): Offer Filter's own
     * tab on its home screen (0.6.34) sits on the same one.
     */
    static boolean tabOnRight(Context context, String orientation) {
        return prefs(context).getBoolean(RIGHT + orientation, false);
    }

    /** Where the tab's top is in {@code orientation}, as a share of its window's height. */
    static float tabTopShare(Context context, String orientation) {
        return prefs(context).getFloat(TOP + orientation, TOP_SHARE);
    }

    /** The tab moved, here or on Offer Filter's home screen: both follow. */
    static void rememberTab(Context context, String orientation, boolean right, float share) {
        prefs(context).edit().putBoolean(RIGHT + orientation, right).putFloat(TOP + orientation, share).apply();
    }

    private int minTop() {
        return minTop(area.top, area.height(), ui());
    }

    private int maxTop() {
        return maxTop(area.top, area.height(), ui());
    }

    /** The highest the tab's top may be on a window from {@code top}, {@code height} tall: below its status bar. */
    static int minTop(int top, int height, Ui ui) {
        return Math.min(top + ui.dp(TOP_MARGIN_DP), top + (height - ui.dp(DasherTab.HEIGHT_DP)) / 2);
    }

    /** The lowest: above its navigation bar. */
    static int maxTop(int top, int height, Ui ui) {
        return Math.max(top + height - ui.dp(DasherTab.HEIGHT_DP) - ui.dp(BOTTOM_MARGIN_DP), minTop(top, height, ui));
    }

    /** Where the tab's top is: as the user left it, else a little above the middle; never off its edge's band. */
    private int tabTop() {
        return tabTop(area.top, area.height(), tabTopShare(service, orientation()), ui());
    }

    /** As above, on a window from {@code top}, {@code height} tall: Offer Filter's own tab is placed the same way. */
    static int tabTop(int top, int height, float share, Ui ui) {
        return clamp(top + Math.round(height * share), minTop(top, height, ui), maxTop(top, height, ui));
    }

    private void remember(boolean right, int top) {
        float share = area.height() > 0 ? (top - area.top) / (float) area.height() : TOP_SHARE;
        rememberTab(service, orientation(), right, share);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Whether the tab tucks away until tapped: during a delivery, and on a screen not recognised during a dash, which
     * is most likely a delivery or shopping screen in words not known yet.
     */
    private boolean tucksAway() {
        return scene == DasherScene.ROUTE || (scene == DasherScene.UNKNOWN && dashing);
    }

    /** How the tab shows now: a slim peek over an offer, and while it tucks away unless a tap brought it out. */
    private DasherTab.Look restingLook() {
        if (scene == DasherScene.OFFER) return DasherTab.Look.PEEK;
        if (tucksAway() && SystemClock.uptimeMillis() >= outUntil) return DasherTab.Look.PEEK;
        return DasherTab.Look.REST;
    }

    /** Puts the tab on its edge at its place, looking as it should now. */
    private void layoutTab() {
        if (tab == null || dragging || suspended) return;
        DasherTab.Look look = restingLook();
        boolean right = onRight();
        tab.setLook(look, right, tucksAway());
        // Over an offer, the slim peek says what the rules made of it: green passes, amber needs review.
        tab.setVerdict(scene == DasherScene.OFFER ? verdict : null);
        int width = ui().dp(DasherTab.widthDp(look));
        int top = tabTop();
        tab.setMoves(top > minTop(), top < maxTop());
        place(tab, right ? area.right - width : area.left, top, width);
        touchable(scene != DasherScene.OFFER);
        syncScore();
    }

    /** Over an offer the peek takes no touches at all: every touch there is Dasher's (the touch watch still sees it). */
    private void touchable(boolean on) {
        if (tab == null || !(tab.getLayoutParams() instanceof WindowManager.LayoutParams)) return;
        WindowManager.LayoutParams params = (WindowManager.LayoutParams) tab.getLayoutParams();
        int flags = on ? params.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                : params.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if (flags == params.flags) return;
        params.flags = flags;
        try {
            service.getSystemService(WindowManager.class).updateViewLayout(tab, params);
        } catch (RuntimeException gone) {
            // The window went with the service.
        }
    }

    private void tuckLater() {
        main.removeCallbacks(tuckAgain);
        main.postDelayed(tuckAgain, Math.max(0, outUntil - SystemClock.uptimeMillis()));
    }

    // ---- What the user does with the tab ----

    @Override public void tapped() {
        if (suspended) return;
        DasherTab view = tab;
        if (view == null) return;
        // Only over Dasher: another app may have come in front since the screen reader last looked (Android tells it
        // nothing of other apps), so with Dasher not in front by Android's own list of windows now, a tap on the tab
        // does nothing (never opens anything, nor pauses auto-decline, from over a map) and the tab goes until a look
        // puts it back.
        if (!OfferFilterService.isDasherOnScreenNow()) {
            suspend();
            return;
        }
        if (tucksAway()) {
            // Out for a few seconds after each tap, then tucked away again.
            boolean wasTucked = view.look() == DasherTab.Look.PEEK;
            outUntil = SystemClock.uptimeMillis() + OUT_FOR_MS;
            tuckLater();
            if (wasTucked) {
                layoutTab();
                if (scene == DasherScene.ROUTE && messagePrompt == null && CustomerMessageStore.enabled(service)) {
                    Runnable open = openMessagePrompt;
                    openedByHandAt = SystemClock.uptimeMillis();
                    if (open != null) open.run();
                }
                return;
            }
        } else if (view.look() == DasherTab.Look.PEEK) {
            // Over an offer it stays tucked away: the touch is only a touch.
            return;
        }
        openOurs();
    }

    /**
     * A touch held on the tab (or a screen reader's long press): pauses or resumes auto-decline, under the same rules as
     * a tap. Tucked away, it only brings the tab out, as a tap does; over an offer it is only a touch.
     */
    @Override public void held() {
        if (suspended) return;
        DasherTab view = tab;
        if (view == null) return;
        if (!OfferFilterService.isDasherOnScreenNow()) {
            suspend();
            return;
        }
        if (view.look() == DasherTab.Look.PEEK) {
            if (tucksAway()) tapped();
            return;
        }
        if (tucksAway()) {
            outUntil = SystemClock.uptimeMillis() + OUT_FOR_MS;
            tuckLater();
        }
        toggle(view);
    }

    /**
     * The tab's tap: Offer Filter's own screen in front of Dasher, its task as it was, so a dash goes back and forth
     * by the tab and its twin on Offer Filter's screen. The tab goes at once, never over Offer Filter's screen as it
     * comes; a look puts it back over Dasher once Dasher is in front again. Refused, a toast says where Offer Filter
     * is.
     */
    private void openOurs() {
        BooleanSupplier open = openOurs;
        boolean opened;
        try {
            opened = open != null && open.getAsBoolean();
        } catch (RuntimeException refused) {
            opened = false;
        }
        if (opened) {
            suspend();
            return;
        }
        Toast.makeText(service, "Open " + AppName.NAME + " from its icon.", Toast.LENGTH_SHORT).show();
    }

    @Override public void dragStarted() {
        if (tab == null || suspended) return;
        dragging = true;
        hideScore();
        hideStoreTag();
        hideGuide();
        hideChip();
        hideMessageCard();
        boolean right = onRight();
        tab.setLook(DasherTab.Look.FLOATING, right, false);
        int width = ui().dp(DasherTab.WIDTH_DP);
        dragFromX = right ? area.right - width : area.left;
        dragFromY = tabTop();
        place(tab, dragFromX, dragFromY, width);
    }

    @Override public void dragged(float dx, float dy) {
        if (tab == null || !dragging || suspended) return;
        int width = ui().dp(DasherTab.WIDTH_DP);
        place(tab, clamp(dragFromX + Math.round(dx), area.left, Math.max(area.left, area.right - width)),
                clamp(dragFromY + Math.round(dy), minTop(), maxTop()), width);
    }

    @Override public void dropped() {
        if (tab == null || !dragging || suspended) return;
        dragging = false;
        WindowManager.LayoutParams params = (WindowManager.LayoutParams) tab.getLayoutParams();
        // It lands on the nearer edge, where it was let go.
        boolean right = params.x + ui().dp(DasherTab.WIDTH_DP) / 2 > area.centerX();
        remember(right, clamp(params.y, minTop(), maxTop()));
        layoutTab();
        syncStoreTag();
        syncGuide();
        syncChip();
        syncMessageCard();
    }

    @Override public boolean move(DasherTab.Move how) {
        if (tab == null || dragging || suspended) return false;
        boolean right = onRight();
        int top = tabTop();
        int next = how == DasherTab.Move.UP ? clamp(top - ui().dp(STEP_DP), minTop(), maxTop())
                : how == DasherTab.Move.DOWN ? clamp(top + ui().dp(STEP_DP), minTop(), maxTop()) : top;
        if (how == DasherTab.Move.OTHER_SIDE) right = !right;
        else if (next == top) return false;
        remember(right, next);
        layoutTab();
        syncStoreTag();
        syncGuide();
        syncChip();
        syncMessageCard();
        return true;
    }

    // ---- The Back to map chip ----

    /**
     * Under the tab, on its edge: only while the screen reader wants it, Dasher fills the screen and shows the wait for
     * offers (never over an offer, its question or a delivery), and the tab is not being moved.
     */
    private void syncChip() {
        boolean wanted = chipWanted && !suspended && !dragging && !split && scene == DasherScene.WAITING
                && !area.isEmpty();
        if (!wanted) {
            hideChip();
            return;
        }
        Ui ui = ui();
        if (chip == null) {
            BackToMapChip view = new BackToMapChip(service, ui);
            view.setOnClickListener(tapped -> {
                Runnable tap = backToMap;
                chipWanted = false;
                hideChip();
                if (tap != null) tap.run();
            });
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, ui.dp(BackToMapChip.HEIGHT_DP),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | (chipCurrent ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            try {
                service.getSystemService(WindowManager.class).addView(view, params);
                chip = view;
            } catch (RuntimeException refused) {
                DiagnosticLog.log(service, "accessibility", "back-to-map chip unavailable: "
                        + refused.getClass().getSimpleName());
                return;
            }
        }
        chip.measure(0, 0);
        int width = chip.getMeasuredWidth();
        boolean right = tab != null ? tab.onRight() : onRight();
        int x = right ? Math.max(area.left, area.right - width) : area.left;
        int lowest = Math.max(minTop(), area.bottom - ui.dp(BackToMapChip.HEIGHT_DP) - ui.dp(BOTTOM_MARGIN_DP));
        int y = clamp(tabTop() + ui.dp(DasherTab.HEIGHT_DP) + ui.dp(CHIP_GAP_DP), minTop(), lowest);
        place(chip, x, y, WindowManager.LayoutParams.WRAP_CONTENT);
        chipTouchable(chipCurrent);
    }

    /**
     * Main thread, at each of Dasher's events but a click (a click puts all of it away): what Dasher changed may be an
     * offer drawing under the chip, which no read has seen yet. Until one has, the chip takes no touches (every touch
     * there is Dasher's); it stays in view, so a screen that changes all the time does not make it blink.
     */
    void dasherChanged() {
        if (chip != null && chipCurrent) {
            chipCurrent = false;
            chipTouchable(false);
        }
    }

    /** Whether the chip is on screen and takes touches (tests). */
    boolean chipTakesTouches() {
        if (chip == null || !(chip.getLayoutParams() instanceof WindowManager.LayoutParams)) return false;
        return (((WindowManager.LayoutParams) chip.getLayoutParams()).flags
                & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0;
    }

    private void chipTouchable(boolean on) {
        if (chip == null || !(chip.getLayoutParams() instanceof WindowManager.LayoutParams)) return;
        WindowManager.LayoutParams params = (WindowManager.LayoutParams) chip.getLayoutParams();
        int flags = on ? params.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                : params.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if (flags == params.flags) return;
        params.flags = flags;
        try {
            service.getSystemService(WindowManager.class).updateViewLayout(chip, params);
        } catch (RuntimeException gone) {
            // The window went with the service.
        }
    }

    private void hideChip() {
        if (chip == null) return;
        BackToMapChip view = chip;
        chip = null;
        remove(view);
    }

    // ---- The score tag ----

    /**
     * What the tag shows: the offer on screen's score once the rules decided it; a declined offer's stays for
     * {@link #SCORE_STAYS_MS} once its offer left, a passing one's goes with it, as does one auto-decline would decline
     * but does not (paused, 0.6.35, or the user's own change while it showed: verdict DECLINE, nothing tapped).
     */
    private void noteScore(int score, boolean declining) {
        boolean would = !declining && verdict == OfferRule.Result.DECLINE;
        OfferRule.Result result = declining || would ? OfferRule.Result.DECLINE
                : verdict == OfferRule.Result.KEEP || verdict == OfferRule.Result.REVIEW ? verdict : null;
        if (scene == DasherScene.OFFER && score >= 0 && result != null) {
            tagScore = score;
            tagResult = result;
            tagWould = would;
            tagStaysUntil = 0;
            main.removeCallbacks(tagAgain);
        } else if (tagScore >= 0) {
            long now = SystemClock.uptimeMillis();
            if (tagResult != OfferRule.Result.DECLINE || tagWould) {
                tagScore = -1;
            } else if (tagStaysUntil == 0) {
                tagStaysUntil = now + SCORE_STAYS_MS;
                main.postDelayed(tagAgain, SCORE_STAYS_MS);
            } else if (now >= tagStaysUntil) {
                tagScore = -1;
            }
        }
    }

    private void tagTimedOut() {
        if (tagStaysUntil != 0 && SystemClock.uptimeMillis() >= tagStaysUntil) tagScore = -1;
        syncScore();
        syncGuide();
    }

    /**
     * Beside the tab's shown part, level with its middle: never beside Offer Filter's own half, whose homepage shows the
     * offer, nor while the tab is moved or away.
     */
    private void syncScore() {
        boolean wanted = tagScore >= 0 && tab != null && tab.getVisibility() == android.view.View.VISIBLE
                && !oursBeside && !suspended && !dragging && !area.isEmpty();
        if (!wanted) {
            hideScore();
            return;
        }
        Ui ui = ui();
        if (scoreTag == null) {
            ScoreTag view = new ScoreTag(service, ui);
            view.show(tagScore, tagResult, tagWould);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, ui.dp(ScoreTag.HEIGHT_DP),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            try {
                service.getSystemService(WindowManager.class).addView(view, params);
                scoreTag = view;
            } catch (RuntimeException refused) {
                DiagnosticLog.log(service, "accessibility", "score tag unavailable: "
                        + refused.getClass().getSimpleName());
                return;
            }
        } else {
            scoreTag.show(tagScore, tagResult, tagWould);
            scoreTag.setVisibility(android.view.View.VISIBLE);
        }
        scoreTag.measure(0, 0);
        int width = scoreTag.getMeasuredWidth();
        int beside = ui.dp(DasherTab.shownDp(tab.look()) + SCORE_GAP_DP);
        int x = tab.onRight() ? Math.max(area.left, area.right - beside - width) : area.left + beside;
        int y = tabTop() + (ui.dp(DasherTab.HEIGHT_DP) - ui.dp(ScoreTag.HEIGHT_DP)) / 2;
        place(scoreTag, x, y, WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private void hideScore() {
        if (scoreTag == null) return;
        ScoreTag view = scoreTag;
        scoreTag = null;
        remove(view);
    }

    // ---- The store tag (0.6.88) ----

    /**
     * Beside the tab's shown part, level with its middle, as the score tag is: the store Dasher's directions head to.
     * Never with the score tag (an offer comes first), beside Offer Filter's own half, nor while the tab is moved or
     * away; never wider than Dasher's window leaves beside the tab.
     */
    StoreTag storeTag() {
        return storeTag;
    }

    private void syncStoreTag() {
        boolean wanted = !pickupStore.isEmpty() && scoreTag == null && tab != null
                && tab.getVisibility() == android.view.View.VISIBLE && scene != DasherScene.OFFER
                && !oursBeside && !suspended && !dragging && !area.isEmpty();
        if (!wanted) {
            hideStoreTag();
            return;
        }
        Ui ui = ui();
        int beside = ui.dp(DasherTab.shownDp(tab.look()) + SCORE_GAP_DP);
        int widest = Math.max(ui.dp(96), area.width() - beside - ui.dp(16));
        if (storeTag == null) {
            StoreTag view = new StoreTag(service, ui);
            view.show(pickupStore, widest);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, ui.dp(StoreTag.HEIGHT_DP),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            try {
                service.getSystemService(WindowManager.class).addView(view, params);
                storeTag = view;
            } catch (RuntimeException refused) {
                DiagnosticLog.log(service, "accessibility", "store tag unavailable: "
                        + refused.getClass().getSimpleName());
                return;
            }
        } else {
            storeTag.show(pickupStore, widest);
            storeTag.setVisibility(android.view.View.VISIBLE);
        }
        storeTag.measure(0, 0);
        int width = storeTag.getMeasuredWidth();
        int x = tab.onRight() ? Math.max(area.left, area.right - beside - width) : area.left + beside;
        int y = tabTop() + (ui.dp(DasherTab.HEIGHT_DP) - ui.dp(StoreTag.HEIGHT_DP)) / 2;
        place(storeTag, x, y, WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private void hideStoreTag() {
        if (storeTag == null) return;
        StoreTag view = storeTag;
        storeTag = null;
        remove(view);
    }

    // ---- The guide ----

    private void syncGuide() {
        long now = SystemClock.uptimeMillis();
        if (now - pointerAt >= GUIDE_EVERY_MS || AreaMap.version() != pointerVersion) {
            pointerAt = now;
            pointerVersion = AreaMap.version();
            try {
                pointer = DasherGuide.best(service);
            } catch (RuntimeException unreadable) {
                pointer = null;
            }
        }
        // Only over the wait for offers; never while the tab is being moved, or beside a tab that is not there; never
        // beside Offer Filter's own half, whose offer map and area line say the same (each fact once); and not while
        // the score tag is up.
        if (suspended || pointer == null || scene != DasherScene.WAITING || dragging || area.isEmpty()
                || (!split && tab == null) || oursBeside || scoreTag != null) {
            hideGuide();
            return;
        }
        Ui ui = ui();
        if (guide == null) {
            DasherGuide view = new DasherGuide(service, ui);
            view.show(pointer.label, pointer.bearing);
            view.measure(0, 0);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, ui.dp(DasherGuide.HEIGHT_DP),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            try {
                service.getSystemService(WindowManager.class).addView(view, params);
                guide = view;
            } catch (RuntimeException refused) {
                DiagnosticLog.log(service, "accessibility", "area guide unavailable: "
                        + refused.getClass().getSimpleName());
                return;
            }
        } else {
            guide.show(pointer.label, pointer.bearing);
        }
        guide.measure(0, 0);
        int width = guide.getMeasuredWidth();
        int x;
        int y;
        if (split) {
            // Centred near the top of Dasher's half, under its own top buttons. With Dasher's half at the top of the
            // screen, its window starts under the status bar, and so do its top buttons.
            x = area.left + Math.max(0, (area.width() - width) / 2);
            int statusBar = statusBarHeight(service);
            y = area.top + (area.top < statusBar ? statusBar : 0) + ui.dp(GUIDE_BELOW_TOP_DP);
        } else {
            // Beside the tab, on the side away from its edge.
            int beside = ui.dp(DasherTab.shownDp(tab.look()) + GUIDE_GAP_DP);
            x = tab.onRight() ? Math.max(area.left, area.right - beside - width) : area.left + beside;
            y = tabTop() + (ui.dp(DasherTab.HEIGHT_DP) - ui.dp(DasherGuide.HEIGHT_DP)) / 2;
        }
        place(guide, x, y, WindowManager.LayoutParams.WRAP_CONTENT);
    }

    /**
     * The status bar's height (Android's own dimension, looked up by name since this build has no generated R
     * class), or 24 dp when Android does not say. The overlay's windows are placed in screen coordinates and have no
     * insets of their own to ask, so the dimension is what there is.
     */
    @SuppressWarnings({"DiscouragedApi", "InternalInsetResource"})
    static int statusBarHeight(Context context) {
        android.content.res.Resources resources = context.getResources();
        int id = resources.getIdentifier("status_bar_height", "dimen", "android");
        int height = 0;
        try {
            if (id != 0) height = resources.getDimensionPixelSize(id);
        } catch (RuntimeException missing) {
            height = 0;
        }
        return height > 0 ? height : Math.round(24 * resources.getDisplayMetrics().density);
    }

    /** Made once: the overlay follows the phone's theme as it was when the service started. */
    private Ui ui() {
        if (ui == null) ui = new Ui(service);
        return ui;
    }

    private void place(android.view.View view, int x, int y, int width) {
        if (!(view.getLayoutParams() instanceof WindowManager.LayoutParams)) return;
        WindowManager.LayoutParams params = (WindowManager.LayoutParams) view.getLayoutParams();
        if (params.x == x && params.y == y && params.width == width) return;
        params.x = x;
        params.y = y;
        params.width = width;
        try {
            service.getSystemService(WindowManager.class).updateViewLayout(view, params);
        } catch (RuntimeException gone) {
            // The window went with the service.
        }
    }

    static FilterHeroView.State state(FilterSettings saved) {
        return saved.enabled ? FilterHeroView.State.ON
                : saved.hasAnyRule() ? FilterHeroView.State.PAUSED : FilterHeroView.State.OFF;
    }

    private void show() {
        WindowManager windows = service.getSystemService(WindowManager.class);
        if (windows == null) return;
        Ui ui = ui();
        DasherTab view = new DasherTab(service, ui, this);
        DasherTab.Look look = restingLook();
        boolean right = onRight();
        view.setLook(look, right, tucksAway());
        int width = ui.dp(DasherTab.widthDp(look));
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(width,
                ui.dp(DasherTab.HEIGHT_DP), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | (scene == DasherScene.OFFER ? WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : 0),
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = right ? area.right - width : area.left;
        params.y = tabTop();
        try {
            windows.addView(view, params);
            tab = view;
        } catch (RuntimeException refused) {
            DiagnosticLog.log(service, "accessibility", "filter tab unavailable: " + refused.getClass().getSimpleName());
        }
    }

    /** A new Dasher window makes the old controls inert until a fresh screen classification. */
    void suspend() {
        suspended = true;
        dragging = false;
        if (tab != null) {
            touchable(false);
            tab.setVisibility(android.view.View.INVISIBLE);
        }
        // The score tag goes out of sight with the tab, its window kept: over Dasher's question, which comes in a new
        // window, the declined offer's score comes back with the next read, without its window going and coming.
        if (scoreTag != null) scoreTag.setVisibility(android.view.View.INVISIBLE);
        if (storeTag != null) storeTag.setVisibility(android.view.View.INVISIBLE);
        hideGuide();
        hideChip();
        hideMessageCard();
    }

    void hide() {
        suspended = false;
        tagScore = -1;
        main.removeCallbacks(tagAgain);
        hideTab();
        hideScore();
        hideStoreTag();
        hideGuide();
        hideChip();
        hideMessageCard();
    }

    // ---- The customer message approval card ----

    /**
     * Shown only over Dasher's delivery screens ({@link DasherScene#ROUTE}) when the opt-in customer messaging feature
     * has a ready suggestion, never over an offer, confirmation, wait screen, or another app.
     */
    private static final int SMALL_CARD_DP = 230;

    private void syncMessageCard() {
        boolean wanted = messagePrompt != null && !suspended && !dragging && !oursBeside
                && verdict == null && !area.isEmpty() && CustomerMessageStore.tracking(service);
        if (!wanted) {
            hideMessageCard();
            return;
        }
        Ui ui = ui();
        int width = Math.min(Math.max(ui.dp(220), area.width() - ui.dp(MessagePromptCard.SIDE_MARGIN_DP * 2)),
                ui.dp(MessagePromptCard.MAX_WIDTH_DP));
        if (messageCard == null) {
            MessagePromptCard view = new MessagePromptCard(service, ui, messageListener);
            if (DashAutomationStore.enabled(service) && SystemClock.uptimeMillis() - openedByHandAt > 3_000L) {
                view.startSmall(this::syncMessageCard);
                width = Math.min(width, ui.dp(SMALL_CARD_DP));
            }
            view.show(messagePrompt);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    width, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            int statusBar = statusBarHeight(service);
            params.x = area.left + Math.max(0, (area.width() - width) / 2);
            params.y = area.top + (area.top < statusBar ? statusBar : 0) + ui.dp(MessagePromptCard.BELOW_STATUS_DP);
            try {
                service.getSystemService(WindowManager.class).addView(view, params);
                messageCard = view;
            } catch (RuntimeException refused) {
                DiagnosticLog.log(service, "accessibility", "message prompt card unavailable: "
                        + refused.getClass().getSimpleName());
                return;
            }
        } else {
            if (messageCard.small()) width = Math.min(width, ui.dp(SMALL_CARD_DP));
            messageCard.show(messagePrompt);
        }
        int statusBar = statusBarHeight(service);
        int x = area.left + Math.max(0, (area.width() - width) / 2);
        int y = area.top + (area.top < statusBar ? statusBar : 0) + ui.dp(MessagePromptCard.BELOW_STATUS_DP);
        place(messageCard, x, y, width);
    }

    private void hideMessageCard() {
        if (messageCard == null) return;
        MessagePromptCard view = messageCard;
        messageCard = null;
        remove(view);
    }

    private void hideTab() {
        if (tab == null) return;
        DasherTab view = tab;
        tab = null;
        dragging = false;
        main.removeCallbacks(tuckAgain);
        remove(view);
    }

    private void hideGuide() {
        if (guide == null) return;
        DasherGuide view = guide;
        guide = null;
        remove(view);
    }

    private void remove(android.view.View view) {
        try {
            service.getSystemService(WindowManager.class).removeViewImmediate(view);
        } catch (RuntimeException alreadyGone) {
            // The window went with the service.
        }
    }

    /** Pauses or resumes auto-decline, keeping every saved rule; with none saved, opens Offer Filter to add one. */
    private void toggle(DasherTab view) {
        FilterSettings saved = FilterStore.load(service);
        if (!saved.enabled && !saved.hasAnyRule()) {
            openOurs();
            return;
        }
        FilterSettings next = saved.withEnabled(!saved.enabled);
        FilterStore.save(service, saved, next);
        if (next.enabled) TimeModeGuard.resumed(service);
        OfferNotificationService.rulesChanged();
        OfferFilterService.requestCheckForRules();
        view.show(state(next));
        view.announceForAccessibility(next.enabled ? "Auto-decline on" : "Auto-decline paused");
        Toast.makeText(service, next.enabled ? "Auto-decline is on." : "Paused. Nothing will be declined.",
                Toast.LENGTH_SHORT).show();
    }
}

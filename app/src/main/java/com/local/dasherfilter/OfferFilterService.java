package com.local.dasherfilter;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.app.UiModeManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.os.StrictMode;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Reads only the visible Dasher window and may request Decline on a readable, known-failing offer. A notification
 * is never authority to click another offer, and a successful click is a request, not a confirmed decline. In split
 * screen, Dasher's half is read even while the user is in the other half, so an offer there is judged at once.
 *
 * <p>Threads. Reading a screen means asking Android for its windows and walking up to {@link #MAX_SCAN_NODES} nodes,
 * each a call into Dasher's process: a fraction of a second on a slow phone, for every one of Dasher's many events.
 * Offer Filter's own screen shares the main thread, so all of that runs on the service's own scanner thread
 * instead: every look at the windows, every read, every tap, the decline confirmation, the touch takeover and the
 * sound guard. The main thread only notes each event and hands it over; a read already queued is not queued again.
 * What other threads may ask (whether Dasher is on screen, whether the user took an offer over) is published by the
 * scanner as immutable snapshots. What touches the history, the last status and our cards goes back to the main thread
 * in order, where Dasher's notifications are handled, so a screen reading and a notification of the same offer are
 * folded one after the other, never at once. Views (the tab, the guide, the touch watch) and toasts are only ever
 * touched on the main thread.
 *
 * <p>Autopilot ({@link AutopilotRuntime}). Autopilot plans on a thread of its own and moves the bar only here, on the
 * scanner thread, between offers: its commit runs only at a safe point ({@link #safeForBarChange}), never while an
 * offer is up or was seen in the last {@link #BAR_CHANGE_QUIET_MS}, a decline, its question, an automatic acceptance, a
 * peek or a decline-error recovery is under way, or a takeover still holds, so no decision under way ever meets a bar
 * it was not made at. Dasher's decline question is handed to Autopilot as it is read (a copy of its labels, parsed on
 * Autopilot's thread): the tap is never delayed for it.
 *
 * <p>Offer reads first. Every call into Dasher waits for Dasher's own UI thread, which is busiest exactly while an offer
 * animates in, so the scanner never makes an offer's read wait for work that can wait. A window change, and any event
 * of Dasher's while an offer or confirmation is up or a decline is under way (or one was seen in the last
 * {@link #HOT_MS}), is handed to the front of the scanner's queue. What is not essential (the window watch, reading
 * around a click, the after-offer captures and settling) does not run while an offer or confirmation is up or a decline
 * is under way, runs only after the read an event asked for, and stops at its next call into Dasher when Dasher sends
 * another event. After the first Decline tap, Dasher's question is looked for every {@link #CONFIRM_POLL_MS} for
 * {@link #CONFIRM_POLL_WINDOW_MS} without reading any window twice, and tapped the moment it is found.
 *
 * <p>Never starve Dasher (the 6 October 2026 incident: Dasher stopped answering its user while it was read). Reads are
 * made cheap rather than late: a map's subtree is never walked ({@link MapNodes}); figures a screen explains itself (a
 * dash's earnings, a pickup's order total, a route's own time and distance) are no sign of an offer, so such a screen
 * gets the 150 ms quiet gap instead of a read at every change; an unchanged offer already decided and left to the
 * user gets that gap too; and a read after one that showed nothing asks for Dasher's nodes with a prefetch Dasher may
 * break off. The 150 ms gap stays the only wait before a read that can find a readable offer. The
 * {@link ReadBudget} holds back only reads that cannot: what a timer asks for, and the changes of a screen too big to
 * read in full that showed nothing of an offer. With no rule set nothing of Dasher's is read at all: Android's list of
 * windows alone places the tab, and once Dasher changed its screen unread, as a slim peek that takes no touches. Paused
 * with a rule set (0.6.35, the owner: "we still show what we would recommend and it's score even if the user toggles
 * off actual decline"), Dasher is read as ever and each offer scored and shown beside the tab, and nothing is tapped.
 *
 * <p>The user's decline. From the first Decline tap, the offer is handed back the moment the user acts on it: a touch
 * that is not the echo of one of the app's own taps ({@link OwnTaps}), a click Dasher reports on any node the app did
 * not tap, or the offer showing again after its screen gave way to its question with no tap of the question's Decline
 * taken ({@link DeclineEpisode}). In split screen with the bounds of Dasher's half known, a touch counts only on
 * Dasher's half (the user's decision): one Offer Filter's own screen reports too was on its own half, and while that is
 * being judged nothing is tapped on the offer. Dasher's question is tried {@link DeclineState#MAX_CONFIRMATION_TRIES}
 * times at most, {@link #CONFIRM_RETRY_MS} apart, and then left to the user; an offer whose screen gave way is never
 * declined again, except once after Dasher closed the question the app confirmed and kept showing the offer.
 *
 * <p>Split screen. Dasher's half is read only while it is really in view beside the app the user is in
 * ({@link SplitWindows#covered}), and every screen line carries where Dasher was ({@link SplitWindows#field}).
 *
 * <p>Peek ({@link Peek}). The one time the app opens Dasher by itself: Dasher's notification brought an offer it cannot
 * judge while Dasher is hidden, the phone unlocked and the Peek switch on. Dasher's own launch intent is started from
 * here, the offer is read and decided as any offer on screen, and once the app's own decline of it completed, the app
 * that was in front is opened again. Anything of the user's during it (a touch, a tap on Dasher, the decline handed
 * back), a passing or unclear offer, another offer, or its time running out leaves Dasher up. Dasher up without
 * drawing the offer gets Dasher's own notification tap once; the screen off or the phone locked holds the peek for
 * the unlock ({@link Peek#RESUME_MS}).
 */
public final class OfferFilterService extends AccessibilityService {
    private static final String DASHER_PACKAGE = "com.doordash.driverapp";
    private static final long OVERLAY_CHECK_MS = 1_500L;
    private static final long RECHECK_WINDOW_MS = 3000;
    private static final long RECHECK_INTERVAL_MS = 200;
    /**
     * While nothing is up, Dasher's map and clocks change its screen many times a second. The first change after a
     * quiet spell this long is read at once; the later changes of a burst wait for one read this long after the last
     * one, the last change included. A window change, any sign of an offer or confirmation on the last read, a decline
     * under way or a screen still settling is read at once. This is the only wait before a read that can find a
     * readable offer: the read budget ({@link ReadBudget}) holds back only a screen too big to read in full that showed
     * nothing of an offer, and timers' reads.
     */
    static final long QUIET_SCAN_GAP_MS = 150;
    /**
     * While Dasher is on screen, the windows are looked at this often (leaving it sends no event of Dasher's), unless a
     * read looked moments ago.
     */
    static final long WINDOW_WATCH_MS = 500;
    /**
     * After the user's tap on Dasher, the tab, guide and chip stay away this long, and come back only with a read
     * begun then that finds Dasher still in front: a tap that opens another app (Navigate's map) has it in front by
     * then, and nothing of ours lingers over it.
     */
    static final long TAP_SETTLE_MS = 500;
    /**
     * A read slower than this is logged, so a report shows the phone's real timings: every one while an offer or
     * confirmation is up or a decline is under way, otherwise once a minute at most.
     */
    static final long SLOW_SCAN_MS = 150;
    static final long SLOW_SCAN_LOG_EVERY_MS = 60_000;
    /**
     * An offer or confirmation seen this recently keeps every event of Dasher's urgent: its read goes to the front of
     * the scanner's queue, ahead of anything that can wait.
     */
    static final long HOT_MS = 3_000;
    /** After the first Decline tap, Dasher's question is looked for this often, for this long. */
    static final long CONFIRM_POLL_MS = 100;
    static final long CONFIRM_POLL_WINDOW_MS = 3_000;
    /** A quiet window can gain a delayed question without an accessibility event; read it at most once a second. */
    static final long CONFIRM_QUIET_READ_MS = 1_000;
    /**
     * Besides the window a read just read, Dasher's question is looked for in this many of Dasher's other windows at
     * most (the newest first), each read to this many nodes at most: a dialog is a few nodes, never a whole screen.
     */
    private static final int MAX_CONFIRM_WINDOWS = 2;
    static final int MAX_CONFIRM_NODES = 200;
    /**
     * A read waiting for Dasher's question stops when a window change comes this many times in a row at most (the
     * question's own window, perhaps): the read for that change, first in the queue, reads the new window at once.
     */
    private static final int MAX_CUT_READS = 2;
    /** A confirmation waits for the touch watch to come up this long at most, then is tapped all the same. */
    static final long WATCH_HOLD_MS = 50;
    /**
     * After a peek's or a card's launch of Dasher (or Dasher's own notification tap), Dasher's own window changes are
     * named in the log this long, by their class only, at most {@link #LAUNCH_WINDOW_LINES} for each launch.
     */
    static final long LAUNCH_WATCH_MS = 8_000;
    /**
     * An offer's notification came with Dasher on screen: Dasher draws the offer within about 4 s of it (the
     * owner's report of 7 October 2026), so with none of it drawn this long after, Dasher's own notification tap is
     * sent once ({@link #offerPostedOnScreen}).
     */
    static final long ON_SCREEN_DRAW_MS = 5_000;
    /**
     * Dasher's gear on its Finding offers ({@link #GEAR_LABEL}) is tapped for an offer Dasher announced and did not
     * draw, in place of Dasher's own notification tap (the owner's choice, 14 October 2026: "Tap it"), only once the
     * touch watch has seen no touch this long; a card's or the on-screen check's wait for that quiet ends
     * {@link #GEAR_WAIT_MS} after it began.
     */
    static final long GEAR_QUIET_MS = 2_000;
    static final long GEAR_WAIT_MS = 6_000;
    /** What came of the gear's tap for a card's or the on-screen check's offer is logged by this long after it. */
    static final long GEAR_OUTCOME_MS = 5_000;
    /** The gear's own words on Dasher's Finding offers, as Dasher names it to screen readers. */
    static final String GEAR_LABEL = "Open Settings";
    static final int LAUNCH_WINDOW_LINES = 6;
    /** Dasher's window changing after its own notification tap is not Dasher leaving the screen, this long. */
    static final long OWN_TAP_SETTLE_MS = 2_000;
    /**
     * A card that says Dasher did not show its offer sends Dasher's own notification intent first; with nothing of
     * Dasher's come up this long after (Android may block that start without a word), Dasher's launcher follows once.
     */
    static final long OWN_FIRST_WAIT_MS = 1_500;
    /** After Android's word that the user is present, a keyguard still said locked is looked at again this often... */
    static final long UNLOCK_RETRY_MS = 200;
    /** ...this long at most. */
    static final long UNLOCK_RETRY_WINDOW_MS = 2_000;
    /** After Dasher's half changed size, whether an offer's facts showed is said this long at most. */
    static final long RESIZE_FACTS_MS = 5_000;
    /**
     * A touch this soon after one of the app's own taps (or during it) is that tap's echo, not the user's: Android can
     * report the app's own action to the touch watch as a touch outside it. Each tap has a window of its own.
     */
    static final long OWN_ACTION_ECHO_MS = OwnTaps.TOUCH_ECHO_MS;
    /**
     * In split screen, a touch the watch reports is in Offer Filter's own half when Offer Filter's screen had a finger
     * land at the same time: both reports of one touch carry its time, so they are this far apart at most.
     */
    static final long SAME_TOUCH_MS = 50;
    /**
     * In split screen, how long a touch the watch reports waits for Offer Filter's screen to report it too (Android
     * tells both on the main thread, in either order). Meanwhile no tap of the app's goes to the offer being declined;
     * a touch Offer Filter's screen never reported is then the user's, on Dasher's half (or another app's: Android
     * does not say where a touch outside the watch landed in another app's window).
     */
    static final long OWN_HALF_WAIT_MS = 100;
    /**
     * A try at Dasher's question that Android refused, or that Dasher did not act on, is tried again this long after
     * after a refused try; taken requests wait 2–3 seconds for Dasher, each followed by a fresh read.
     */
    static final long CONFIRM_RETRY_MS = 300;
    /**
     * An offer on Dasher's screen shows for the Auto-decline slider's seconds ({@link FilterStore#declineWaitSeconds})
     * before its first Decline, unless its countdown has this many seconds or less left by then.
     */
    static final int DECLINE_WAIT_LAST_S = 3;
    /** Reading around a click held back by Dasher's events is tried this many times, this long at most. */
    private static final int CLICK_READ_TRIES = 3;
    private static final long CLICK_READ_WAIT_MS = 2_000;
    /** Settling what came after an offer waits this long while an offer is up or a decline is under way. */
    private static final long BUSY_RETRY_MS = 250;
    private static final int MAX_SCAN_DEPTH = 60;
    private static final int MAX_SCAN_NODES = 1500;
    private static final int MAX_CLICK_TARGET_ANCESTORS = 8;
    private static final int MAX_ACCEPT_LABEL_ANCESTORS = 4;
    /** A click on the very node the app tapped this soon after is that tap's echo (see {@link OwnTaps}). */
    private static final long OWN_TARGET_ECHO_MS = OwnTaps.TARGET_ECHO_MS;
    /** A manual Decline counts for the offer seen on screen at most this long ago. */
    private static final long MANUAL_DECLINE_OFFER_AGE_MS = 90_000;
    /** Below a tapped node, its labels are looked for this deep and in this many nodes at most. */
    private static final int MAX_TAP_SUBTREE_DEPTH = 3;
    private static final int MAX_TAP_SUBTREE_NODES = 24;
    /** A tap away from any offer is logged (its shape only, no words) at most this often. */
    private static final long BARE_TAP_LOG_MS = 10_000;
    /** Dasher's screens after an offer left are kept in the screens log this long after, this many at most. */
    private static final long AFTERMATH_CAPTURE_MS = 30_000;
    private static final int AFTERMATH_LINES = 3;
    /**
     * Dasher's other screens are kept only while a dash is on ({@link Dashing#on}) or this soon after an offer, so
     * the screens log holds the dash and nothing of the phone's other uses of Dasher (its wallet, its earnings).
     */
    static final long CAPTURE_AFTER_OFFER_MS = 10 * 60_000L;
    /** A decline the notification path requested this recently makes Dasher's decline question not the user's. */
    private static final long NOTIFICATION_DECLINE_MS = 60_000;
    /** How far back an offer's history line still takes the steps of what the user did with it. */
    private static final long STEP_WINDOW_MS = 10 * 60_000L;
    /** A declined offer or its confirmation still showing this long after the decline tap is reported as stuck. */
    static final long STUCK_MS = 5_000;
    /** How long a takeover lasts at most; offers expire well before this. */
    static final long TAKEOVER_MS = 120_000;
    /** Autopilot moves the bar only this long after the last offer or decline was seen at the soonest. */
    static final long BAR_CHANGE_QUIET_MS = 10_000;
    /** Taps that prove delivery progress, making stored travel estimates stale. */
    private static final List<String> PROGRESS_TAPS = Arrays.asList(
            "confirm pickup", "complete pickup", "complete delivery", "confirm dropoff");

    /** The touch watch, as the main thread last left it. */
    private static final int WATCH_DOWN = 0;
    private static final int WATCH_UP = 1;
    /** Android would not add it: nothing to wait for (a decline goes on without it, as it always has). */
    private static final int WATCH_REFUSED = 2;
    /** Offer Filter's own window IDs remembered at most; more and they are forgotten (and learned again). */
    private static final int MAX_OWN_WINDOWS = 32;
    /** No time yet. */
    private static final long NEVER = Long.MIN_VALUE;

    private static volatile OfferFilterService active;
    /** For tests: reads run on this looper (the main looper, say) instead of the service's own thread. */
    static volatile Looper scanLooperForTests;
    /** For tests: runs on the scanner thread as it begins handing an offer back after a touch. */
    static volatile Runnable takeoverBeginsForTests;
    /**
     * For tests: runs right before each node is fetched from Dasher (a child or a parent, each a call into Dasher's
     * process), so a phone whose Dasher is slow to answer can be simulated.
     */
    static volatile Runnable nodeFetchForTests;

    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean scannerFaulted;
    /**
     * How long after a fault the screen reader restarts itself, once a dash (0.6.18, pilot safety Q6: fail closed,
     * retry once, say so while off).
     */
    static final long SCANNER_RESTART_MS = 5_000;
    /** The dash ({@link Dashing#currentStart}, 0 for none) whose fault was given its one restart; none yet. */
    private long scannerRestartedDash = Long.MIN_VALUE;
    /** The one automatic restart after a fault, on the main thread. */
    private final Runnable scannerRestart = this::restartAfterFault;
    private boolean restartStateLoaded;
    private HandlerThread scannerThread;
    /** The scanner thread's handler: everything below marked "scanner" is touched only there. */
    private Handler scanner;
    /** Set on the main thread when the service stops; nothing automatic starts after it. */
    private volatile boolean stopped;
    /**
     * For tests: the windows Android lists, so a slow phone can be simulated. Called on the scanner thread, and by
     * {@link #isDasherOnScreenNow} on the notification path's.
     */
    volatile Supplier<List<AccessibilityWindowInfo>> windowSource = this::getWindows;
    /** Activity boundary is replaceable in adapter tests, like the accessibility window source. */
    volatile java.util.function.Consumer<Intent> peekStarter = this::startActivity;

    /** Sends Dasher's own notification tap (a pending intent Dasher made) with the given start options. */
    interface OwnTapSender {
        void send(PendingIntent intent, Bundle options) throws PendingIntent.CanceledException;
    }

    /** Where Dasher's own notification tap is sent from: replaceable in adapter tests, as {@link #peekStarter} is. */
    volatile OwnTapSender ownTapSender = (intent, options) -> intent.send(this, 0, null, null, null, null, options);

    // ---- Published for other threads: written only on the scanner thread, each an immutable value ----

    /** What the last look at the windows found. */
    private volatile Screen screen = Screen.UNKNOWN;
    /**
     * Whether the last complete read of Dasher found a screen of the dash: an offer, its wait for offers, or a pickup or
     * delivery screen by its own words (a stored route alone is not one). The screen hold goes by it while Dasher is in
     * front ({@link ScreenAwake}).
     */
    private volatile boolean dashOnScreen;
    /** The offer the user took over by touching the screen: nothing automatic happens to it again. */
    private volatile Takeover takeover = Takeover.NONE;
    /** When the app last tapped Dasher's decline question's Decline (uptime), {@link #NEVER} before. */
    private volatile long lastConfirmedAt = NEVER;
    /** The offer whose decline is under way (the touch watch is wanted), else null. */
    private volatile OfferSnapshot decliningOffer;
    /** Every action of the user's up to this count has been handed back; written after the takeover is published. */
    private volatile long userActionsTaken;
    /** When the first Decline tap of the decline under way was made (uptime): a click before it is not on it. */
    private volatile long declineBeganAt = Long.MAX_VALUE;
    /** When Offer Filter's own screen last had a finger land (its event time, uptime): it was not on Dasher's half. */
    private static volatile long ownScreenTouchAt = NEVER;

    // ---- Handed over: set on the main thread, taken on the scanner thread ----

    /**
     * The user's touches and clicks during a decline, counted on the main thread; the scanner hands the offer back
     * before any further tap.
     */
    private final AtomicLong userActions = new AtomicLong();
    /** Whether the last of them was a click Dasher reported (else a touch), and what it was, for the log. */
    private volatile boolean userActionWasClick;
    private volatile String userActionWhat = "";
    /** {@link #WATCH_DOWN}, {@link #WATCH_UP} or {@link #WATCH_REFUSED}: written on the main thread after each change. */
    private volatile int watchState = WATCH_DOWN;
    /** How often Android would not add the touch watch: written on the main thread only. */
    private volatile int watchRefusals;
    /** A look at the windows owed to the notification path, which saw Dasher gone before the scanner did. */
    private final AtomicBoolean lookQueued = new AtomicBoolean();
    /**
     * Offer Filter's own windows, by ID: never Dasher, so their roots are never asked for (only Offer Filter's own main
     * thread can give them, and it may be busy drawing). Window IDs are not reused. Any thread may read it.
     */
    private final Set<Integer> ownWindows = ConcurrentHashMap.newKeySet();
    private final Set<Integer> otherWindows = ConcurrentHashMap.newKeySet();
    private final Set<Integer> overlayWindows = ConcurrentHashMap.newKeySet();
    private volatile AccessibilityWindowInfo lastReadableWindow;
    private int remoteFetches;
    /**
     * Dasher's events since the scanner last took them: one hand-off for any number of them, queued nowhere
     * ({@link #QUEUED_NONE}), at the back of the scanner's queue, or at its front (an event that may be an offer).
     */
    private final AtomicInteger queued = new AtomicInteger(QUEUED_NONE);
    private static final int QUEUED_NONE = 0;
    private static final int QUEUED_BACK = 1;
    private static final int QUEUED_FRONT = 2;
    /** Whether a window change (not only content changes) is among them. */
    private final AtomicBoolean changeNoted = new AtomicBoolean();
    /** The clicks among them, in order. */
    private final ConcurrentLinkedQueue<Click> clicks = new ConcurrentLinkedQueue<>();
    /** When the first of them came (uptime), for the slow-read log. */
    private volatile long eventsQueuedAt;
    /** Every event of Dasher's so far: work that is not essential stops at its next step when this changes. */
    private final AtomicLong dasherEvents = new AtomicLong();
    /**
     * Every check an offer's notification asked for so far ({@link #requestCheckFromNotification}): a read under way of a
     * screen with nothing of an offer on it stops at its next call into Dasher when this changes, and the check, first
     * in the queue, reads the newest screen.
     */
    private final AtomicLong offerChecks = new AtomicLong();
    /** Every window change so far (not content changes or clicks): a read waiting for Dasher's question stops on it. */
    private final AtomicLong windowChanges = new AtomicLong();
    /**
     * Published by the scanner after each read: an offer or confirmation is up or a decline is under way, and until
     * when (uptime) an offer seen lately keeps Dasher's events urgent.
     */
    private volatile boolean busyPublished;
    private volatile long hotUntil = Long.MIN_VALUE / 2;
    /**
     * The app's own taps, each with its echo window: a touch during one or within {@link #OWN_ACTION_ECHO_MS} after it
     * is its echo, and so is a click on the node it tapped. Written on the scanner, read by the touch watch and by the
     * main thread's look at each click.
     */
    private final OwnTaps ownTaps = new OwnTaps();
    /** When the user's last touch during a decline landed, and how long after the app's own tap (ms, -1 none). */
    private volatile long touchSinceOwnAction = -1;
    /**
     * Whether a peek is under way, so the touch watch is up for all of it and a click on Dasher counts (written on the
     * scanner thread), and when it began (uptime): a touch or click before it is not during it.
     */
    private volatile boolean peekWatched;
    private volatile long peekBeganAt = Long.MAX_VALUE;
    /** Published immediately by the main thread, before the scanner can open an app. */
    private volatile long quietTouchAt = Long.MIN_VALUE;
    /** A return is queued for one guarded main-loop task; the touch watch stays up until that task starts it. */
    private volatile boolean peekReturning;
    /** The user's touches and clicks during peeks, counted on the main thread: any during a peek leaves Dasher up. */
    private final AtomicLong peekActions = new AtomicLong();
    /**
     * How far the peek under way has come, for the main thread (written on the scanner): while it arms, a touch only
     * means the phone is not quiet; while Dasher opens, it counts once Dasher is up.
     */
    private volatile Peek.Phase peekPhase = Peek.Phase.NONE;
    /**
     * While Dasher opens for a peek (main thread writes, uptime): the first event's own time since the launch (no
     * later than Dasher's window appearing; {@link #APPEARED_UNKNOWN} when that event carried no usable time), the
     * latest touch the watch saw meanwhile, and whether a click on Dasher came. A touch only before Dasher appeared was
     * meant for the app the user was in.
     */
    private volatile long dasherAppearedAt = NEVER;
    private volatile long openingTouchAt = NEVER;
    private volatile boolean openingClicked;
    /** The first event after a peek's launch carried no usable time of its own: it bounds nothing. */
    private static final long APPEARED_UNKNOWN = NEVER + 1;
    /**
     * While Dasher opens for a peek (scanner): when (uptime, taken before asking) the last look at Android's list
     * found no application window but the one the user was in, so Dasher's window appeared after it; {@link #NEVER}
     * for no such look.
     */
    private long openingClearAt = NEVER;
    /**
     * Dasher's own window changes (its TYPE_WINDOW_STATE_CHANGED events), counted on the main thread: one while a peek
     * waits for the quiet is Dasher coming up by the user's hand (its own notification, its icon), and no peek follows.
     */
    private final AtomicLong dasherWindowEvents = new AtomicLong();
    /** When (Peek's clock) the user last tapped one of our cards: a post kept for the unlock is not looked at after it. */
    private volatile long cardTapAt = NEVER;
    /** Until when (uptime) Dasher's window changes are named in the log after a launch; how many were (main thread). */
    private volatile long launchWatchUntil = NEVER;
    private int launchWindowLines;
    /** Clicks on Dasher that are not the echo of a tap of the app's (main thread counts): a card's watch goes by it. */
    private final AtomicLong dasherClicks = new AtomicLong();
    /**
     * Until when (uptime) the tab, guide and chip stay put away after the user's last tap on Dasher (main thread
     * writes): the tap may take them to another app (Navigate opens a map), and Android tells this screen reader
     * nothing of another app coming in front (only Dasher's events reach it). Only a read begun by then, finding Dasher
     * still in front, brings them back ({@link #afterUserTap}).
     */
    private volatile long userTapSettleAt = NEVER;
    /** Cameras an app has open now, as Android's availability callback says (no permission needed). */
    private final Set<String> camerasInUse = ConcurrentHashMap.newKeySet();
    private CameraManager.AvailabilityCallback cameraWatch;

    // ---- Main thread only ----

    private TouchWatch touchWatch;
    private HelloCover helloCover;
    /** The delivery whose hello the cover last stood for (scanner thread). */
    private long helloCoverSeed = -1;
    private boolean helloCoverAsked;
    private DasherOverlay overlay;
    /**
     * Touches in split screen not judged yet: each its time and when (uptime) it is judged the user's unless Offer
     * Filter's own screen reported it first.
     */
    private final java.util.ArrayDeque<long[]> heldTouches = new java.util.ArrayDeque<>();
    /** How many there are (written on the main thread): while any, no tap of the app's goes to the declined offer. */
    private volatile int touchesHeld;
    private final Runnable judgeTouches = this::judgeHeldTouches;
    /**
     * The screen turning off and on, and the phone unlocked: a sighting of Dasher beside does not age while it is off;
     * a peek is held for the unlock, and an offer refused for the lock is looked at again then.
     */
    private final BroadcastReceiver screenState = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_USER_PRESENT.equals(intent.getAction())) {
                if (!stopped) scanner.postAtFrontOfQueue(() -> {
                    if (scannerFaulted) return;
                    // The read just below is the fresh one a held peek resumes from: no second read of Dasher.
                    unlocked(false, true);
                    scanNow(SystemClock.uptimeMillis(), "unlock");
                });
                return;
            }
            boolean on = !Intent.ACTION_SCREEN_OFF.equals(intent.getAction());
            if (screenAwake != null) {
                if (on) screenAwake.screenOn(); else screenAwake.screenOff();
            }
            if (!stopped) scanner.postAtFrontOfQueue(() -> {
                if (!on) suspendScreenReading();
                else if (!scannerFaulted) {
                    // The screen on with no keyguard to dismiss (none set, or one the phone skips): unlocked too.
                    if (phoneReadable()) unlocked(false, false);
                    scanNow(SystemClock.uptimeMillis(), "screen on");
                }
            });
        }
    };
    /** The unlock looked at again while the keyguard still said locked after Android's word the user is present. */
    private final Runnable unlockRetry = this::retryUnlock;

    private void retryUnlock() {
        if (stopped || scannerFaulted || unlockRetryUntil == NEVER) return;
        if (phoneReadable()) {
            unlockRetryUntil = NEVER;
            unlocked(true, false);
            return;
        }
        if (SystemClock.uptimeMillis() >= unlockRetryUntil) unlockRetryUntil = NEVER;
        else scanner.postDelayed(unlockRetry, UNLOCK_RETRY_MS);
    }
    private boolean screenStateWatched;
    private ScreenAwake screenAwake;

    /**
     * Dasher's own windows, by ID, as reads found them (written on the scanner thread, any thread may read): the log's
     * window field names Dasher's window from Android's list alone, without asking Dasher.
     */
    private final Set<Integer> dasherWindowIds = ConcurrentHashMap.newKeySet();
    /** The Directions watch (0.6.11, diagnostics only). */
    private final DirectionsWatch directionsWatch = new DirectionsWatch();
    /** The class Dasher's last window change named, short (Android's own classes aside), or null (main thread). */
    private volatile String lastDasherClass;

    // ---- Scanner thread only ----

    /** The last look's window field ({@link SplitWindows#field}), for the screen lines. */
    private String readWin = "win=unknown";
    /** Why Dasher's half beside the active app was last left unread (logged once per change), "" for none. */
    private String coverNoted = "";
    private final DeclineState declineState = new DeclineState();
    private final DeclineErrorRecovery declineError = new DeclineErrorRecovery();
    /** Published before a first-step request; a toast keeps this identity, never whatever offer is current later. */
    private volatile ErrorAttempt errorAttempt;
    private final Runnable errorRecoveryCheck = () -> {
        if (!stopped && declineError.pending()) scanNow(SystemClock.uptimeMillis(), "decline error recovery");
    };
    /** The decline under way, as far as Dasher's question goes: never a second first Decline once it was seen. */
    private final DeclineEpisode episode = new DeclineEpisode();
    /** The peek at a background offer under way, if any ({@link Peek}). */
    private final Peek peek = new Peek();
    /** When an acceptance or the user's Accept tap was last seen (Peek's clock), {@link #NEVER} for never. */
    private long lastAcceptAt = NEVER;
    /**
     * The latest acceptance seen ({@link #lastAcceptAt}) and the offer accepted, when known, published for the
     * notification path ({@link #acceptedLately}); null for none. Immutable, replaced whole.
     */
    private volatile AcceptSeen acceptSeen;

    /**
     * When the first read of Dasher's "End your current dash?" now followed began (uptime), {@link #NEVER} while none is
     * followed: an "End dash" click before it was the dash screen's own button, which only asks the question.
     */
    private long endQuestionAt = NEVER;
    /** The first read since that question showing neither it nor anything of the dash (uptime); {@link #NEVER} for none. */
    private long endGoneAt = NEVER;
    /** The user's "End dash" on that question, by the click's own time (uptime); {@link #NEVER} for none seen. */
    private long endTapAt = NEVER;

    /** An acceptance the screen reader saw: when (Peek's clock), and the offer, or null when no offer was read. */
    private static final class AcceptSeen {
        final long at;
        final OfferSnapshot offer;

        AcceptSeen(long at, OfferSnapshot offer) {
            this.at = at;
            this.offer = offer;
        }
    }
    /** After going back: the app gone back to, and when, while whether it is in front again is looked at. */
    private Peek.Front backCheckFront;
    private long backCheckFrom;
    /** The timing of the peek that just ended, for its "returned" line. */
    private String lastPeekTiming;
    /**
     * The latest fresh post refused only because the screen was off or the phone locked (memory only): looked at
     * again at the unlock ({@link Peek#UNLOCK_POST_MS}). Or ({@link #lockedPostForFront}) refused only because no app
     * was in front, the shade or another system surface active: looked at again right after the read that finds an
     * app in front, no older than it could have been then ({@link #lockedPostMaxAge}).
     */
    private Peek.Request lockedPost;
    /** When it was kept (Peek's clock), and how old its post was then: its age at the unlock goes by both. */
    private long lockedPostKeptAt = NEVER;
    private long lockedPostAgeWhenKept;
    /** Whether it waits for an app in front, not for the unlock. */
    private boolean lockedPostForFront;
    /** The oldest its post may be when looked at again. */
    private long lockedPostMaxAge = Peek.UNLOCK_POST_MS;
    /** Dasher's own window changes as it was kept: one since, and the user opened Dasher; the catch-up does not arm. */
    private long lockedPostDasherWindows;
    /** Dasher's own window changes as the peek under way was armed (or, for a catch-up, as its post was kept). */
    private long armedDasherWindows;
    /**
     * The user's clicks on Dasher as the peek under way was held for the unlock, and when (uptime) it was held: none can
     * reach Dasher behind the keyguard, so one counted since, or one Dasher reports later with its own time after the
     * hold began, came after the unlock (its read may be the very one that resumes the peek), and Dasher stays up.
     */
    private long heldClicks;
    private long heldUptime = NEVER;
    /** Whether the peek armed now is a post kept for the unlock, looked at again after it (the catch-up). */
    private boolean catchUpArming;
    /**
     * Android's word that the user is present can come a moment before the keyguard says it is gone: until when
     * (uptime) the unlock is looked at again ({@link #UNLOCK_RETRY_MS} apart), {@link #NEVER} while not.
     */
    private long unlockRetryUntil = NEVER;
    /** What the last read during a peek made of Dasher's screen, in fixed words, for the "[peek] no offer" line. */
    private String peekScreen = "unreadable";
    /** What a peek cost Dasher's UI thread: reads, nodes, slow remote fetches, the slowest read, Dasher's events. */
    private int peekReads;
    private int peekNodes;
    private int peekFetches;
    private long peekSlowest;
    private long peekEventsAtOpen;
    /** A card tap opened Dasher with its launcher: Dasher's own notification tap may follow once. */
    private CardOpen cardOpen;
    /**
     * An offer's notification came with Dasher already on screen: Dasher's own notification tap follows once if Dasher
     * draws none of the offer ({@link #offerPostedOnScreen}).
     */
    private OnScreenWait onScreenWait;
    /** A card's or the on-screen check's wait to tap Dasher's gear for a stuck offer, once the phone is quiet. */
    private GearWait gearWait;
    /**
     * The touch watch is wanted for {@link #gearWait} (the main thread reads it in {@link #syncWatch}); the user's
     * touches since that wait began (uptime, {@link #gearWatchBeganAt}) are counted, the app's own taps' echo aside.
     */
    private volatile boolean gearWatched;
    private volatile long gearWatchBeganAt = Long.MAX_VALUE;
    private final AtomicLong gearTouches = new AtomicLong();
    /** Dasher's gear tapped for a card's or the on-screen check's offer: its path and when (Peek's clock). */
    private String gearTappedFor;
    private long gearTappedAt = NEVER;
    /** A fresh background post awaiting a normal visible read; observation only, no launch/tap authority. */
    private Peek.Request laterVisiblePost;
    private long laterVisibleGeneration;
    private long laterVisibleUntil;
    private boolean laterVisibleUnknown;
    private final Runnable forgetLaterVisiblePost = () -> laterVisiblePost = null;
    /**
     * A card that says Dasher did not show its offer sent Dasher's own notification intent first: its tag, when
     * (Peek's clock) and Dasher's own window changes then. Dasher's launcher follows once if nothing of Dasher's came.
     */
    private String ownFirstTag;
    private long ownFirstAt = NEVER;
    private long ownFirstWindows;
    /** Whether the last read showed any of an offer's figures (pay, its bound, miles, minutes, stops, items). */
    private boolean readFigures;
    /** Whether the last read found Dasher's screen too big to read: perhaps an offer. */
    private boolean readTooBig;
    /** The last "[screen] pay not found" shape logged, so the same screen read again writes nothing. */
    private String lastPayNotFound = "";
    /** Dasher's share of the screen at the last read, and a change of it still waiting for an offer's facts. */
    private int dasherShare = -1;
    private String resizedFrom;
    private long resizedAt = NEVER;
    /** What the last look found of the windows a return goes by ({@link #returnSignature}). */
    private long lastReturnSignature;
    private final AcceptedOfferTracker acceptedTracker = new AcceptedOfferTracker(OfferNotificationService::offerStamp);
    private OfferSnapshot learningObservedOffer;
    private boolean learningObservedAddOn;
    private FilterStore.LearningPermit learningPermit;
    private FilterStore.AutopilotPermit autopilotAcceptancePermit;
    private final AutoAccept autoAccept = new AutoAccept();
    /** Any user touch during the quiet interval cancels automatic acceptance of that offer, including in split. */
    private final AtomicLong autoAcceptActions = new AtomicLong();
    private volatile boolean autoAcceptWatched;
    private volatile long autoAcceptBeganAt;
    private volatile long watchReadyAt;
    private long autoAcceptActionBaseline;
    /** Armed numeric offer, retained when AutoAccept.observe clears a candidate without sending a request. */
    private OfferSnapshot autoAcceptWatchedOffer;
    private String autoAcceptWatchedKey = "";
    private OfferSnapshot autoRequestedOffer;
    private long autoRequestedAt;
    private long ownTapAt = Long.MIN_VALUE / 2;
    /** The node the app last tapped, so its echo is known even when it comes late. */
    private AccessibilityNodeInfo ownTapTarget;
    /** The last offer read's Accept and Decline controls, and when (uptime): a tap on one names it. */
    private AccessibilityNodeInfo offerAcceptTarget;
    private AccessibilityNodeInfo offerDeclineTarget;
    private long offerTargetsAt = Long.MIN_VALUE / 2;
    /**
     * When the first read after that offer showed neither of its controls nor their labels (uptime), {@link #NEVER}
     * while it shows: a click after it is not on them.
     */
    private long offerTargetsEndedAt = NEVER;
    private long bareTapLoggedAt = Long.MIN_VALUE / 2;
    /** Which offer's aftermath the screens log is keeping, and how many of its screens it kept. */
    private long aftermathOf = -1;
    private int aftermathLines;
    /** A complete read lost the offer controls without a fresh offer/question/countdown. Observation only. */
    private boolean acceptanceObservationEligible;
    private static final long ACCEPTANCE_OBSERVATION_MS = 1_000;
    private long outcomeEvidenceKey = -1;
    private int outcomeEvidenceLines;
    private String lastOutcomeEvidence = "";

    private OfferSilencer silencer;
    private long recheckUntil;
    private boolean recheckPending;
    private boolean quietScanPending;
    private long quietScanEventAt;
    /** When the last read of a burst of content changes while nothing was up ended (uptime). */
    private long quietReadEndAt = Long.MIN_VALUE / 2;
    private boolean watchPending;
    /** When the windows were last looked at (uptime). */
    private long lastLookAt = Long.MIN_VALUE / 2;
    /** Whether the touch watch was last asked to run, and when it was last asked to come up (uptime). */
    private boolean touchWatchOn;
    /** The refusals of the touch watch already taken into account. */
    private int watchRefusalsSeen;
    private long watchAskedAt = Long.MIN_VALUE / 2;
    /**
     * A confirmation not tapped yet because the touch watch was not up: tapped the moment it is, or once it has been
     * asked for {@link #WATCH_HOLD_MS}, whichever comes first (its authority is checked again then).
     */
    private Scan heldConfirmation;
    /** When the first Decline tap of the offer being declined was made, and when its question was found (uptime). */
    private long firstTapAt = NEVER;
    private long confirmationFoundAt = NEVER;
    /** Until when (uptime) Dasher's question is looked for every {@link #CONFIRM_POLL_MS}; {@link #NEVER} for not. */
    private long confirmPollUntil = NEVER;
    private boolean confirmPollPending;
    /** Dasher's events as the last read began: a poll reads when they, or the windows, changed since. */
    private long lastReadEvents = -1;
    /** The offer notifications' checks as this read began ({@link #offerChecks}). */
    private long readOfferChecks;
    /** A read is due {@link #CONFIRM_RETRY_MS} after the last try at Dasher's question. */
    private boolean confirmRetryPending;
    /** Whether this read showed a question about declining (taken for the declined offer's or not). */
    private boolean readShowsQuestion;
    /**
     * Whether this read found the declined offer's question with no Decline in it that can be tapped yet: its sheet
     * still sliding up into Dasher's half, the lower part (its Decline among it) below the edge, which Android reports
     * not visible to the user. It comes on screen with no event of Dasher's, and Android's list of windows may not say
     * so for a while: the poll reads it again at its next tick ({@link #confirmPoll}). Nothing off screen is tapped.
     */
    private boolean questionDrawing;
    /** Whether this read left a window that might be Dasher's question unread (too many, too big, or no root). */
    private boolean questionLookIncomplete;
    /** Dasher's other windows this read listed and read, looking for the question. */
    private int otherWindowsListed;
    private int otherWindowsRead;
    /** Reads that looked for the question since the first Decline tap, and the last "not found" logged and repeats. */
    private int questionLooks;
    private String questionMissed = "";
    private int questionMissRepeats;
    /** Why the app's last tap was refused, for the log. */
    private String lastRefusal = "";
    /**
     * Auto-decline's wait (Settings, 0.6.35, the owner: "we could also make auto decline timing configurable like
     * immediate vs 10s"): the offer whose first Decline waits ({@link #declineWait}) and since when (uptime), the
     * user's clicks on Dasher and touches counted then, and whether either came since, which leaves it theirs until
     * another offer shows. Scanner thread; the main thread reads the two volatile ones for the touch watch.
     */
    private OfferSnapshot declineWaitOffer;
    private long declineWaitSince = NEVER;
    private long declineWaitClicks;
    private long declineWaitTouches;
    private boolean declineWaitYours;
    /**
     * The offer a touch or tap of the user's made theirs during its wait, as a takeover is: Dasher's notification of it
     * is then neither declined nor hidden ({@link #userHasOffer}), even with Dasher away.
     */
    private volatile Takeover declineWaitTaken = Takeover.NONE;
    /** This read came to the wait (and did not tap). */
    private boolean declineWaitReached;
    private volatile boolean declineWaitWatched;
    private volatile long declineWaitBeganAt = Long.MAX_VALUE;
    /** The user's touches during a wait, counted on the main thread as the touch watch reports them. */
    private final AtomicLong declineWaitTouched = new AtomicLong();
    /** At the wait's end, or at a touch during it: the offer is read again, and declined or left to the user. */
    private final Runnable declineWaitRead = () -> {
        if (stopped) return;
        if (checkOffer("decline wait", SystemClock.uptimeMillis(), MAX_SCAN_NODES)) scheduleRecheck();
        watchWindows();
    };
    /** A first-step Decline Android refused is tried this many times at most, each on a fresh read. */
    static final int MAX_REFUSED_TRIES = DeclineState.MAX_ATTEMPTS;
    /** The offer ({@link DeclineState#offerKey}) whose first-step Decline Android refused, "" for none. */
    private String refusedKey = "";
    /** How many times, the last one when (uptime), and the user's clicks on Dasher counted then. */
    private int refusedTries;
    private long refusedAt = NEVER;
    private long refusedClicks;
    /** The user's clicks on Dasher counted as this read began. */
    private long readClicks;
    /** Reads waiting for Dasher's question cut short in a row by a window change. */
    private int cutReads;
    /** The window changes so far as this read began, and how many nodes it reads at most. */
    private long readWindowChanges;
    private int readCap = MAX_SCAN_NODES;
    /** What the last look at the windows found, as {@link #windowsSignature}. */
    private long lastLookWindows;
    /** When a read last showed an offer or confirmation, or a decline was under way (uptime). */
    private long offerSeenAt = Long.MIN_VALUE / 2;
    /**
     * Whether a complete read of Dasher's own screen said what it shows since screen reading connected, and since
     * reading stopped over an offer (nothing of Dasher's is read with no rule set). Until then an offer that a read
     * before the connection or the stop decided at the bar it was shown under may still be up, and nothing says
     * otherwise, so Autopilot's bar does not move ({@link #safeForBarChange}). A look at the windows alone says nothing
     * of it. Set on the scanner thread; cleared as screen reading connects, or stops over an offer.
     */
    private volatile boolean dasherScreenKnown;
    /** When a read last found a readable offer, its Accept and Decline both (uptime); on the scanner. */
    private long offerReadAt = NEVER;
    /** Clicks still to be read around, after the read their events asked for. */
    private final java.util.ArrayDeque<LateClick> lateClicks = new java.util.ArrayDeque<>();
    private boolean lateClicksPending;
    /** This read's time so far in listing the windows, fetching roots and walking nodes (ns). */
    private long readWindowsNanos;
    private long readRootNanos;
    private long readTraversalNanos;
    /** When the last read ended (uptime). */
    private long lastScanEndAt = Long.MIN_VALUE / 2;
    /** What started this read, and how long it waited after that (ms), for the decline line. */
    private String readTrigger = "";
    private long readWaitedMs;
    /** Notification generation when the last decline was requested; a newer offer revokes confirmation. */
    private long declineGeneration;
    /** The bar that authorized the last first-step request: the decline is pinned to it. */
    private int declineMinimumScale = 100;
    /** The offer whose Decline was last tapped: only its own confirmation may be tapped. */
    private OfferSnapshot declinedOffer = OfferSnapshot.UNKNOWN;
    /** Its decision-log entry, upgraded when the confirmation is tapped too. */
    private DecisionLog.Entry declinedEntry;
    private String declinedKey = "";
    private long declinedAt;
    private String authorityEndReason = "";
    private long lastReadDurationMs;
    private long currentReadStartedAt;
    private long firstTapWindows;
    private long previousCountdownAt;
    private int previousCountdown = -1;
    /** A proven fresh countdown keeps its history boundary until its first screen record. */
    private boolean newScreenInstancePending;
    private long takeoverGeneration;
    private volatile long lateCompletionUntil;
    private long lateCompletionUserActions;
    private int lateCompletionTries;
    private long takeoverDisplayUntil;
    private boolean takeoverDisplayEligible;
    /**
     * The user took the offer back before the app's tap on Dasher's question was made, and it came while they were
     * positively waiting: Dasher declines only once its question is confirmed, so a delivery screen after it is their
     * acceptance, counted and taught as one (the owner's 11 October report: a $17.50 offer he took back from Peek's
     * decline and accepted taught nothing).
     */
    private boolean takeoverTeaches;
    private boolean declinedHadRoute;
    private boolean declinedDuringRoute;
    private OfferSnapshot boundedOffer;
    private long boundedUntil;
    private Set<String> boundedLabels = Collections.emptySet();
    private boolean inheritedBoundAllowed;
    private volatile ReadIdentity readIdentity;
    private Boolean rulesEnabled;
    private String evidenceWithoutControls = "";
    private String lastCompletedTrigger = "";

    /** A card's tap opened Dasher with its launcher (scanner thread): the offer may still need Dasher's own tap. */
    private static final class CardOpen {
        final String tag;
        final PendingIntent own;
        final long openedAt;
        final long clicks;
        long upAt = NEVER;
        boolean offerSign;

        CardOpen(String tag, PendingIntent own, long openedAt, long clicks) {
            this.tag = tag;
            this.own = own;
            this.openedAt = openedAt;
            this.clicks = clicks;
        }
    }

    /** An offer's notification that came while Dasher was on screen, waiting for Dasher to draw the offer. */
    private static final class OnScreenWait {
        final String tag;
        final PendingIntent own;
        /** When the notification path handed it over (Peek's clock). */
        final long postedAt;
        /** The same on the screen reader's clock (uptime), as {@link #offerReadAt} is kept. */
        final long postedUptime;
        final long clicks;

        OnScreenWait(String tag, PendingIntent own, long postedAt, long postedUptime, long clicks) {
            this.tag = tag;
            this.own = own;
            this.postedAt = postedAt;
            this.postedUptime = postedUptime;
            this.clicks = clicks;
        }
    }

    /** A card's or the on-screen check's wait to tap Dasher's gear for a stuck offer ({@link #startGear}). */
    private static final class GearWait {
        /** "card" or "on screen", as the [alert] lines name it. */
        final String path;
        final String tag;
        final PendingIntent own;
        final long clicks;
        /** {@link #gearTouches} as the wait began, and when (uptime). */
        final long touches;
        final long beganAt;
        /** An offer read since then (uptime) is the stuck one drawn, or another: nothing is tapped for it. */
        final long offerSince;
        /** What its [alert] line says first ("Dasher showed none of the offer 5.0 s after its notification; "). */
        final String before;

        GearWait(String path, String tag, PendingIntent own, long clicks, long touches, long beganAt, long offerSince,
                 String before) {
            this.path = path;
            this.tag = tag;
            this.own = own;
            this.clicks = clicks;
            this.touches = touches;
            this.beganAt = beganAt;
            this.offerSince = offerSince;
            this.before = before;
        }
    }

    private static final class ReadIdentity {
        final OfferSnapshot facts;
        final List<String> labels;
        final long at;
        ReadIdentity(OfferSnapshot facts, List<String> labels, long at) {
            this.facts = facts;
            this.labels = new ArrayList<>(labels);
            this.at = at;
        }
    }

    static boolean sameForegroundOfferNotification(List<String> labels) {
        OfferFilterService service = active;
        ReadIdentity read = service == null ? null : service.readIdentity;
        return read != null && sameForegroundNotice(labels, read.facts, read.labels,
                SystemClock.uptimeMillis() - read.at);
    }

    static boolean sameForegroundNotice(List<String> notice, OfferSnapshot facts, List<String> screen, long age) {
        OfferSnapshot seen = OfferParser.parseNotification(notice).withoutPayBound();
        if (seen.contradicts(facts) || age < 0 || age > OfferPairing.OFFER_MS) return false;
        if (seen.payCents != null) return seen.agreesWith(facts) && age <= OfferPairing.NOTICE_LAG_MS;
        String store = OfferNotificationService.store(notice).toLowerCase(java.util.Locale.US);
        String screenStore = OfferNotificationService.store(screen).toLowerCase(java.util.Locale.US);
        // A named different merchant is positive contradiction; a screen with no merchant wording is unknown.
        if (!store.isEmpty() && !screenStore.isEmpty() && !store.equals(screenStore)) return false;
        if (!store.isEmpty()) {
            if (store.equals(screenStore)) return true;
            for (String label : screen) {
                if (OfferEvidence.normalize(label).toLowerCase(java.util.Locale.US).equals(store)) return true;
            }
        }
        return age <= OfferPairing.NOTICE_LAG_MS;
    }

    private void endAuthority(String reason, boolean reset) {
        errorAttempt = null;
        declineError.end();
        scanner.removeCallbacks(errorRecoveryCheck);
        if (declineState.confirmationUntil() != 0 && authorityEndReason.isEmpty()) {
            authorityEndReason = reason;
            confirmLog("authority ended: " + reason);
        }
        if (reset) declineState.reset(); else declineState.endConfirmation();
        scanner.removeCallbacks(declineRetry);
    }

    private void recoverLateCompletion(long now, String evidence) {
        if (lateCompletionUntil == 0 || now > lateCompletionUntil || userActions.get() != lateCompletionUserActions) {
            lateCompletionUntil = 0;
            return;
        }
        if (declinedEntry != null) {
            DecisionLog.Entry completed = declinedEntry;
            onMain(() -> DecisionLog.correctConfirmation(this, completed));
            confirmLog("Dasher completed after the not-confirmed verdict (" + evidence + "); corrected the outcome after try "
                    + lateCompletionTries);
        }
        lateCompletionUntil = 0;
    }
    /** Whether the latest read showed the declined offer or its own confirmation, so its ring may be turned down. */
    private boolean declinedOfferShowing;
    /** Whether the latest read showed an offer or a confirmation. */
    private boolean offerOnScreen;
    /**
     * Whether the latest read showed any sign of an offer: pay, a distance, time or stops, Accept or Decline even
     * without a button, a confirmation, or a screen too big to read. Its next changes are then read at once.
     */
    private boolean offerEvidence;
    private boolean quietTakenOver;
    /**
     * What the last read made of Dasher's screen, for the tab and guide over it: the guide shows only while it is
     * {@link DasherScene#WAITING}, the tab tucks away during an offer or a delivery.
     */
    private DasherScene scene = DasherScene.UNKNOWN;
    /** Numeric facts for the wait estimator, handed off only after this read made its decision/tap. */
    private OfferSnapshot waitReadOffer;
    private boolean waitReadExcluded;
    private boolean waitReadNewInstance;
    /** This read's labels once it has read a screen without finding it too big, else null. */
    private List<String> sceneLabels;
    /** The node of Dasher's gear ({@link #GEAR_LABEL}) that read found, else null. */
    private AccessibilityNodeInfo readGear;
    /**
     * When (uptime) the last read that read Dasher's screen whole began, {@link #NEVER} before the first: a tap on
     * Dasher's gear waits for one begun after its own check.
     */
    private long judgedReadAt = NEVER;
    /** Whether this read was skipped: Android did not give the active window. */
    private boolean readSkipped;
    /**
     * What the last read decided of the offer on screen, for the slim bar's tint and the score tag only (S10,
     * presentation): KEEP or REVIEW left to the user; DECLINE for one auto-decline would decline but does not (paused,
     * 0.6.35, or the user's own change while it showed); null for the app's decline, a takeover or no offer decided.
     */
    private OfferRule.Result offerVerdict;
    /**
     * The offer on screen's score as the last read decided it (its pay as a percent of what the minimums ask), for the
     * score tag beside the slim bar (0.6.21, the owner: "I want to be able to see at a small glance the score of the
     * offer as it's being declined"), and whether the app's Decline of it was taken; -1 for an offer the user took
     * over, or none decided. Paused, it is shown as ever (0.6.35). The offer the app declined keeps its score over its
     * question.
     */
    private int offerScore = -1;
    private boolean offerDeclining;
    /** The score of the offer whose Decline was last taken, for the tag over its question. */
    private int declinedScore = -1;
    /** The last state the overlay was given, and when (uptime). */
    private OverlayState overlayGiven;
    private long overlayGivenAt;
    /** In-memory customer delivery lifecycle message tracker (scanner thread only; never persisted or logged). */
    private final CustomerMessages.Tracker messageTracker = new CustomerMessages.Tracker();
    /** In-memory pickup/destination GPS proximity tracker for customer messages only (never persisted or logged). */
    private final DeliveryLocation.Tracker deliveryLocation = new DeliveryLocation.Tracker();
    private CustomerMessages.Prompt messagePrompt;
    private CustomerMessageSender.Session messageSend;
    /**
     * Automate dash steps' GPS watch on the way to the store (0.6.87): how often the phone's latest fix is looked at
     * (no read of Dasher), and how long it must place you at the store, parked in one place, before the arrival step
     * starts (0.6.88: 20 s within {@link #ARRIVAL_DRIFT_METERS}; 0.6.87's 5 s ended directions at a red light near the
     * store, the owner: "ended gps before I arrived at restaurant").
     */
    private static final long ARRIVAL_CHECK_MS = 1_500L;
    private static final long ARRIVAL_DWELL_MS = 2_000L;
    /** Dasher's directions counting at most this far to go: you are at the store (0.6.98). */
    private static final double ARRIVAL_NAV_HERE_MILES = 0.05;
    /** How long they say so, with the phone not moving, before the arrival step (0.6.98). */
    private static final double ARRIVAL_NAV_PIN_METERS = 150.0;
    private static final long ARRIVAL_NAV_DWELL_MS = 3_000L;
    private long navHereSince = -1;
    private static final double ARRIVAL_DRIFT_METERS = 25.0;
    /** Dasher's own directions still showing this far to go (to the store or its next turn): not there yet. */
    private static final double ARRIVAL_NAV_MILES = 0.15;
    /** When the watch first found you at the store this time (-1: not on its last look), and how far from its pin. */
    private long arrivalSeenSince = -1;
    private double arrivalSeenMeters = Double.NaN;
    /**
     * A send or dash step the screen going off stopped (0.6.88; the owner: "i think I turned off the screen. can it
     * work like that?"). Nothing can be read or tapped with the screen off, so it waits, in memory only, and picks up
     * once the phone is unlocked and the user has left the screen alone {@link #HELD_QUIET_MS}: a send you approved
     * (within {@link #HELD_SEND_MS}), directions a step was opening (within {@link #HELD_DIRECTIONS_MS}), or an
     * automatic step, which is simply due again.
     */
    /**
     * This dash's customers so far, by first name in lower case, with when last named (memory only, 0.6.88): a hello
     * sent while Dasher hides the name never goes into a chat naming one of them. Forgotten after
     * {@link #EARLIER_CUSTOMER_MS}, with the delivery's messages, Clear history or the service stopping.
     */
    private final java.util.LinkedHashMap<String, Long> earlierCustomers = new java.util.LinkedHashMap<>();
    static final long EARLIER_CUSTOMER_MS = 8 * 3_600_000L;
    private static final int EARLIER_CUSTOMERS_MOST = 16;
    /** Until when no hello goes without a name: the last one's chat named someone other than its customer. */
    private long namelessOffUntil = -1;
    private HeldSend heldSend;
    private CustomerMessages.Stage heldDirections;
    private boolean heldAutomatic;
    private long heldSince = -1;
    private long heldReadableSince = -1;
    private volatile boolean heldWatched;
    private volatile long heldLastTouchAt = -1;
    static final long HELD_SEND_MS = 10 * 60_000L;
    static final long HELD_DIRECTIONS_MS = 3 * 60_000L;
    static final long HELD_QUIET_MS = 2_000L;
    /** After your touch stopped a step: how long you leave the phone alone before it picks up again (0.6.98). */
    // Never equal to HELD_QUIET_MS: the two waits are told apart by it.
    static final long TOUCH_QUIET_MS = 2_500L;
    /** A step your touch held is dropped after this long: by then you have taken it over. */
    static final long TOUCH_HELD_MS = 90_000L;
    /** The quiet the held step waits for: {@link #HELD_QUIET_MS}, or {@link #TOUCH_QUIET_MS} after a touch. */
    private long heldQuietMs = HELD_QUIET_MS;
    /** Stages whose automatic message a touch already held once for this customer: the next touch leaves its card. */
    private final List<CustomerMessages.Stage> touchHeld = new ArrayList<>();
    private String touchHeldFor = "";
    private final Runnable heldTick = this::resumeHeld;

    /** A send you approved, stopped by the screen going off before Send: made as approved once the phone is back. */
    private static final class HeldSend {
        final CustomerMessages.Prompt prompt;
        final String recipient;
        final String initial;
        final boolean nameless;
        final boolean directions;

        HeldSend(CustomerMessages.Prompt prompt, String recipient, String initial, boolean nameless,
                 boolean directions) {
            this.prompt = prompt;
            this.recipient = recipient;
            this.initial = initial;
            this.nameless = nameless;
            this.directions = directions;
        }
    }
    private boolean dashFlowScheduled;
    private final Runnable dashFlowTick = this::dashFlowCheck;
    private boolean messageSendTickScheduled;
    private volatile boolean messageSendWatched;
    private volatile long messageSendBeganAt;
    private String lastOfferStore = "";
    /** That offer's store address (0.7.30, memory only), "" with several stores or none read. */
    private String lastOfferAddress = "";
    private String lastOfferAddressOf = "";
    /** A window transition hides old overlay controls until a read started afterward classifies the new screen. */
    private final AtomicLong overlayTransition = new AtomicLong();
    private long overlayApprovedTransition;
    /** The last declined offer already logged as stuck. */
    private String reportedStuck = "";
    /** The last offer counted as unreadable for the opt-in dash summary, so repeated reads count it once. */
    private String countedUnreadable = "";
    private String lastStatus = "";
    private String lastDiagnosticSignature = "";
    /** This read's cost so far: nodes visited and windows listed. */
    private int scanNodes;
    private int scanWindows;
    private long slowLoggedAt = Long.MIN_VALUE / 2;
    /** For tests: how many window roots the scanner has asked Android for. */
    int rootFetches;

    // ---- Read budget (scanner thread): Dasher is never read faster than it can draw ({@link ReadBudget}) ----

    /** A root fetched for an offer's read: Dasher's nodes come with it, all at once (as always). */
    private static final int ROOT_FOR_OFFER = AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_HYBRID
            | AccessibilityNodeInfo.FLAG_PREFETCH_UNINTERRUPTIBLE;
    /** A root fetched for a routine read (after one that showed nothing of an offer): its prefetch yields to Dasher. */
    private static final int ROOT_ROUTINE = AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_HYBRID;
    /** A root fetched only to learn whose window it is: the root alone, nothing below it. */
    private static final int ROOT_IDENTITY = 0;
    private final ReadBudget budget = new ReadBudget();
    private final ReadLoad load = new ReadLoad();
    /**
     * The last minute's read load line, also put on each turn-by-turn navigation line of the screens log, which a
     * report keeps long enough to show what reading cost Dasher while it navigated (the owner, 7 October 2026:
     * "navigation is still sometimes broken in door dash app").
     */
    private String lastLoadLine = "";
    /**
     * Whether the last read showed a sign of an offer for scheduling the next one ({@link #schedulingEvidence}): as
     * {@link #offerEvidence}, less the figures a screen Dasher's own words name explains itself (a dash's earnings, an
     * order's total, a route's travel time and distance).
     */
    private boolean readEvidence;
    /**
     * Whether the last read showed an offer already decided and left to the user (it passes, or needs review), the same
     * offer as the read before, with no decline, question or automatic acceptance under way: its changes get the quiet
     * gap, as an unchanged decided offer under takeover does. Set by each read.
     */
    private boolean quietDecided;
    /**
     * The offer the last read decided and left to the user ({@link DeclineState#offerKey}), "" for none; and the read
     * before's, while a read is under way.
     */
    private String decidedKey = "";
    /** The offer last left to the user because their own rules changed while it showed (logged once for it). */
    private String keptForUserKey = "";
    private String decidedBefore = "";
    /** As {@link #decidedKey}, for an offer waiting for its decline (Auto-decline's wait). */
    private String waitingKey = "";
    private String waitingBefore = "";
    /** Whether a delivery or route is under way: a stored route, or the last read a delivery, pickup or map route. */
    private boolean deliveryCalm;
    /** Until when (uptime) a fresh read asked for by an offer's notification keeps the old cadence. */
    private long freshUntil = NEVER;
    /** Whether the read under way is a routine one: its root is asked for without uninterruptible prefetch. */
    private boolean routineRead;
    /** The prefetch a known Dasher window's root is asked with: an offer read's, a routine read's, or none. */
    private int rootPrefetch = ROOT_IDENTITY;
    /** This read's first walk of a Dasher window. */
    private Scan readPrimary;
    /** A rules change's read is queued, and when the last one began (uptime): one every quiet gap at most. */
    private final AtomicBoolean rulesCheckQueued = new AtomicBoolean();
    private long rulesCheckAt = Long.MIN_VALUE / 2;
    /** This read's slowest single call into Dasher (ms), its map subtrees left unread, and whether it read content. */
    private long readSlowestFetchMs;
    private int readMaps;
    private int readMapChildren;
    private boolean readContent;
    private boolean readCut;
    /** The kinds of screen whose map subtree skip was logged (once each). */
    private final Set<String> mapsLogged = new java.util.HashSet<>();
    private long yieldLoggedAt = NEVER;
    private boolean loadTickPending;
    /** The deferred read's due time, while {@link #quietScanPending}. */
    private long quietScanDue = NEVER;
    /**
     * No rule set: nothing of Dasher's is read; only Android's list of windows, for the tab. Written on the scanner
     * thread; the main thread reads it so a click's node is not fetched either.
     */
    private volatile boolean passive;
    /**
     * Not reading (no rule set), and no event (Dasher's, or a change in Android's list of windows) came since the last
     * read began: what that read made of the screen still stands for the tab. Cleared by the next event, after which
     * the tab takes no touches.
     */
    private volatile boolean pausedSceneStands;
    /** Not reading, Dasher changed its screen unread: the tab over it is the slim peek that takes no touches. */
    private final Runnable pausedSceneGone = () -> {
        if (stopped || !passive || scene == DasherScene.OFFER) return;
        scene = DasherScene.OFFER;
        syncOverlay();
    };
    /** From the main thread with each hand-off: an event's own words showed a sign of an offer, or a new Dasher window. */
    private final AtomicBoolean eventHint = new AtomicBoolean();
    /** For tests: root fetches with uninterruptible prefetch, and of the root alone. */
    int uninterruptibleRootFetches;
    int identityRootFetches;
    /** For tests: reads of Dasher's content (each a walk of its nodes). */
    int contentReads;
    /** For tests: runs before each child is fetched, with its parent. */
    static volatile java.util.function.Consumer<AccessibilityNodeInfo> childFetchForTests;
    /** For tests: runs before each root is asked for (a call into the window's app), with its prefetch flags. */
    static volatile java.util.function.IntConsumer rootFetchForTests;
    /** For tests: runs before a click event is asked for its node (on a phone, a call into the app that clicked). */
    static volatile Runnable clickSourceForTests;
    private final Runnable loadTick = this::logReadLoad;

    /** Re-scans while a screen is still settling or a decline confirmation is pending. */
    private final Runnable recheck = new Runnable() {
        @Override public void run() {
            recheckPending = false;
            // A read for Dasher's events is queued: it reads the newest screen, and keeps reading after it.
            if (stopped || queued.get() != QUEUED_NONE) return;
            long now = SystemClock.uptimeMillis();
            // A timer's read of a screen with nothing of an offer on it waits on the read budget.
            if (timerBudgeted(now)) {
                long due = budget.dueAt(now, calmReads(now));
                if (now < due) {
                    if (due < recheckUntil) {
                        recheckPending = true;
                        scanner.postAtTime(this, due);
                    }
                    watchWindows();
                    return;
                }
                budget.take(now, calmReads(now));
                routineRead = true;
            }
            boolean more;
            try {
                more = checkOffer("recheck", now, MAX_SCAN_NODES);
            } finally {
                routineRead = false;
            }
            if (more && (now < recheckUntil || declineState.hasPendingConfirmation(now))) scheduleRecheck();
            watchWindows();
        }
    };
    /**
     * The read owed to the later changes of a burst of content changes while nothing was up (or an unchanged decided
     * offer was): {@link #QUIET_SCAN_GAP_MS} after the last such read, or on the read budget while the last read was of
     * a screen too big to read, or of a delivery screen, that showed nothing of an offer ({@link #eventBudgeted}).
     */
    private final Runnable quietScan = new Runnable() {
        @Override public void run() {
            quietScanPending = false;
            quietScanDue = NEVER;
            if (stopped) return;
            long now = SystemClock.uptimeMillis();
            if (eventBudgeted(now)) {
                long due = eventDue();
                if (now < due) {
                    deferRead(quietScanEventAt, due);
                    return;
                }
                budgetedReadNow(quietScanEventAt, "content burst");
                return;
            }
            quietRead(quietScanEventAt, "content burst");
            readLateClicks();
        }
    };
    /**
     * While Dasher is on screen, a light look that it still is (no read of its content): switching apps sends no
     * event of Dasher's, and the tab over Dasher goes by what this finds. Skipped while reads are looking anyway, and
     * whenever a read Dasher's events asked for is queued. It is not essential: while an offer or confirmation is up
     * or a decline is under way it asks Dasher nothing (only Android's list of windows, and a read follows at once when
     * that list changed), and otherwise it stops at its next step when Dasher sends an event.
     */
    private final Runnable windowWatch = new Runnable() {
        @Override public void run() {
            watchPending = false;
            if (stopped || scannerFaulted) return;
            if (!phoneReadable()) { suspendScreenReading(); return; }
            long now = SystemClock.uptimeMillis();
            if (queued.get() != QUEUED_NONE) {
                watchWindows(now + WINDOW_WATCH_MS);
                return;
            }
            if (now - lastLookAt < WINDOW_WATCH_MS) {
                watchWindows();
                return;
            }
            if (busy(now)) {
                if (windowsChangedSinceLastLook()) scanNow(now, "windows changed");
                else syncWaitHeartbeat();
                watchWindows(now + WINDOW_WATCH_MS);
                return;
            }
            // Nothing is up: where Dasher is comes from Android's list of windows and the IDs of the windows already
            // known (Dasher's, Offer Filter's, another app's), never from Dasher's root ({@link #lookAndPlace}).
            lookAndPlace(true);
            watchWindows();
        }
    };

    /** The notification path saw Dasher gone before the scanner did: look now, so the tab and the snapshot follow. */
    private final Runnable lookAgain = new Runnable() {
        @Override public void run() {
            lookQueued.set(false);
            if (stopped) return;
            lookAndPlace(false);
            watchWindows();
        }
    };
    /** The touch watch came up: a confirmation held back for it is tapped now. */
    private final Runnable watchCameUp = () -> {
        if (!stopped) tapHeldConfirmation("touch watch up");
    };
    /** The touch watch is still not up {@link #WATCH_HOLD_MS} after it was asked for: the confirmation goes on. */
    private final Runnable watchHoldOver = () -> {
        if (!stopped) tapHeldConfirmation("touch watch not up after " + WATCH_HOLD_MS + " ms");
    };
    /**
     * After the first Decline tap, every {@link #CONFIRM_POLL_MS}: Dasher's question is looked for. A read that
     * Dasher's events asked for comes first and looks anyway; otherwise Android's list of windows is asked for (not
     * Dasher), and the windows are read (each at most once, and only so far) when that list, or Dasher's events,
     * changed since the last read began, or when the last read found the question still coming on screen
     * ({@link #questionDrawing}). A quiet window gets a bounded read once a second in case Dasher omitted its event.
     * Ends after {@link #CONFIRM_POLL_WINDOW_MS}, or once the question is tapped.
     */
    private final Runnable confirmPoll = new Runnable() {
        @Override public void run() {
            confirmPollPending = false;
            if (stopped) return;
            long now = SystemClock.uptimeMillis();
            if (!polling(now)) {
                endConfirmationPoll(now);
                return;
            }
            if (queued.get() == QUEUED_NONE
                    && (dasherEvents.get() != lastReadEvents || windowsChangedSinceLastLook() || questionDrawing
                    || now - lastScanEndAt >= CONFIRM_QUIET_READ_MS)) {
                // Once the question is tapped, the offer closing is read again every moment, as after any read.
                if (checkOffer("confirmation poll", now, MAX_CONFIRM_NODES)) scheduleRecheck();
                watchWindows();
            }
            schedulePoll();
        }
    };
    /** {@link #CONFIRM_RETRY_MS} after a try at Dasher's question: read, so a retry (or giving up) is never late. */
    private final Runnable confirmRetry = () -> {
        confirmRetryPending = false;
        if (stopped) return;
        long now = SystemClock.uptimeMillis();
        if (!declineState.hasPendingConfirmation(now) || declineState.confirmationTries() == 0) return;
        if (checkOffer("confirmation retry", now, MAX_SCAN_NODES)) scheduleRecheck();
        watchWindows();
    };
    /** {@link #CONFIRM_RETRY_MS} after Android refused a first-step Decline: read afresh, even without an event. */
    private final Runnable refusalRetry = () -> {
        if (stopped || refusedKey.isEmpty()) return;
        if (checkOffer("refused-Decline retry", SystemClock.uptimeMillis(), MAX_SCAN_NODES)) scheduleRecheck();
        watchWindows();
    };
    /** A taken first-step request stalled: read afresh before its patient, bounded retry, even without an event. */
    private final Runnable declineRetry = () -> {
        if (stopped) return;
        long now = SystemClock.uptimeMillis();
        if (!awaitingConfirmation(now) || !episode.active(now) || episode.left()) return;
        if (checkOffer("first-step retry", now, MAX_SCAN_NODES)) scheduleRecheck();
        watchWindows();
    };
    private final Runnable autoAcceptCheck = () -> {
        if (stopped || !autoAcceptWatched) return;
        scanNow(SystemClock.uptimeMillis(), "auto-accept verification");
    };
    /** {@link DeclineEpisode#GLITCH_MS} after the declined offer showed again once its question was confirmed. */
    private final Runnable episodeCheck = () -> {
        if (stopped) return;
        long now = SystemClock.uptimeMillis();
        if (!episode.holding(now)) return;
        if (checkOffer("offer still showing", now, MAX_SCAN_NODES)) scheduleRecheck();
        watchWindows();
    };
    /** Clicks left for after the read their events asked for. */
    private final Runnable lateClicksRun = () -> {
        lateClicksPending = false;
        if (!stopped) readLateClicks();
    };
    /** Polls Dasher while a user-approved customer message send (or post-send un-navigation) is in flight. */
    private final Runnable messageSendTick = () -> {
        messageSendTickScheduled = false;
        CustomerMessageSender.Session session = messageSend;
        if (stopped || session == null) return;
        long now = SystemClock.uptimeMillis();
        // The screen off or the phone locked: held for the unlock, never run out (0.6.88).
        if (!scannerFaulted && !phoneReadable()) {
            holdForScreenOff(now);
            return;
        }
        if (session.expired(now)) {
            if (session.arriving) completeMessageSend("arrive_deadline");
            else if (session.navigating) completeMessageSend(session.navFirstSeenAt >= 0 ? "nav_open" : "nav_deadline");
            else if (session.tappedSend) completeMessageSend("return_deadline");
            else cancelMessageSend("deadline", true);
            return;
        }
        scanNow(now, session.arriving ? "dash flow arrival"
                : session.navigating ? "dash flow directions" : "customer message send");
        // If scanNow returned early (e.g., transient null root during Delivery -> Chat animation), keep polling.
        if (!stopped && messageSend != null && !messageSendTickScheduled) {
            scheduleMessageSendTick(messageSend.navigating
                    ? CustomerMessageSender.NAV_RECHECK_MS : CustomerMessageSender.RECHECK_MS);
        }
    };
    /** Re-checks whether a cadence cooldown or 5-min store-wait prompt is ready on a static delivery screen. */
    private final Runnable messageCadenceTick = () -> {
        if (stopped || messageSend != null || offerOnScreen || readShowsQuestion || decliningOffer != null) return;
        if (!CustomerMessageStore.tracking(this) || !Consent.accepted(this) || !messageTracker.isActive()) return;
        if (!isRouteForMessages()) return;
        long now = SystemClock.uptimeMillis();
        CustomerMessages.Prompt next = messageTracker.currentPrompt(now, CustomerMessages.currentLocalHour(),
                CustomerMessageStore.load(this), deliveryLocation.current(this));
        if (!java.util.Objects.equals(messagePrompt, next)) {
            messagePrompt = next;
            syncOverlay();
        }
        scheduleMessageCadence(now);
    };
    /**
     * On the main thread: puts the touch watch up or down as the scanner last asked, whatever order these runs come
     * in, and publishes whether a touch would now be noticed.
     */
    private final Runnable syncWatch = new Runnable() {
        @Override public void run() {
            boolean wanted = !stopped && (decliningOffer != null || peekWatched || autoAcceptWatched
                    || SystemClock.uptimeMillis() < lateCompletionUntil || gearWatched || declineWaitWatched
                    || messageSendWatched || heldWatched || arrivalTouchedOff || strandedAt >= 0);
            if (wanted) touchWatch.start();
            else touchWatch.stop();
            boolean up = touchWatch.isWatching();
            if (up && watchState != WATCH_UP) watchReadyAt = SystemClock.uptimeMillis();
            watchState = up ? WATCH_UP : wanted ? WATCH_REFUSED : WATCH_DOWN;
            // Android would not add it: the scanner asks again at its next read (a count, not a message, so a read
            // first in the queue sees it all the same).
            if (wanted && !up) watchRefusals++;
            if (stopped) return;
            if (up) scanner.postAtFrontOfQueue(watchCameUp);
        }
    };
    /** Takes every event noted since the last hand-off: its clicks, then one read for all of them. */
    private final Runnable queuedEvents = new Runnable() {
        @Override public void run() {
            // Before the hand-off is marked taken: the main thread sets the time only when it queues the next one.
            long at = eventsQueuedAt;
            int state = queued.getAndSet(QUEUED_NONE);
            boolean change = changeNoted.getAndSet(false);
            boolean hint = eventHint.getAndSet(false);
            List<Click> taken = new ArrayList<>();
            for (Click click = clicks.poll(); click != null; click = clicks.poll()) taken.add(click);
            onEvents(change, taken, at, hint);
            // Read after read at the front, nothing else would ever run (Android's news of Dasher's ring, the
            // timers): when events came during a read taken from the front, the next read waits for what is due
            // behind it. What waits there and can wait (the window watch, settling, clicks) sees that read queued
            // and steps aside.
            if (state == QUEUED_FRONT && queued.compareAndSet(QUEUED_FRONT, QUEUED_BACK)) {
                scanner.removeCallbacks(this);
                scanner.post(this);
            }
        }
    };
    private final Runnable syncAutomation = this::syncAutomation;
    /** A peek's deadlines, and its looks while Dasher opens. */
    private final Runnable peekTick = this::peekTick;
    /**
     * What came after an offer left alone: an unrecognised screen settling, or the minute running out. It can wait:
     * while an offer or confirmation is up, a decline is under way, or a read Dasher's events asked for is queued, it
     * comes back a moment later.
     */
    private final Runnable aftermathTick = new Runnable() {
        @Override public void run() {
            if (stopped) return;
            long now = SystemClock.uptimeMillis();
            // Timeout proves only that nothing was counted; a new offer's urgent reads must not postpone it forever.
            if (acceptedTracker.expire(now)) {
                applyNotes();
                return;
            }
            if (busy(now) || queued.get() != QUEUED_NONE) {
                scanner.postAtTime(this, now + BUSY_RETRY_MS);
                return;
            }
            noteNotificationDecline();
            acceptedTracker.tick(now, screen.dasherReadable);
            applyNotes();
        }
    };

    /**
     * Dasher can replace a partial post-offer frame without emitting another accessibility event. The window watch
     * deliberately avoids content reads while numeric remnants look like an offer, so observe that one existing
     * outcome watch at most once a second. Queued offer reads always win; every read uses the normal fresh authority
     * checks. No new acceptance evidence, tap authority or deadline is created by this timer.
     */
    private final Runnable acceptanceObservation = new Runnable() {
        @Override public void run() {
            if (stopped || scannerFaulted || !acceptanceObservationEligible || !Consent.accepted(OfferFilterService.this)) {
                return;
            }
            if (!phoneReadable()) { suspendScreenReading(); return; }
            long now = SystemClock.uptimeMillis();
            if (acceptedTracker.outcomeObservationDeadline() <= now) return;
            if (queued.get() != QUEUED_NONE || recheckPending || declineUnderWay(now) || peekReturning
                    || now - lastScanEndAt < ACCEPTANCE_OBSERVATION_MS || budget.yielding(now)) {
                scheduleAcceptanceObservation();
                return;
            }
            // A newly readable offer hands back to the usual guarded scanner/recheck path.
            routineRead = true;
            try {
                scanNow(now, "acceptance observation");
            } finally {
                routineRead = false;
            }
        }
    };

    private void scheduleAcceptanceObservation() {
        scanner.removeCallbacks(acceptanceObservation);
        if (stopped || scannerFaulted || !acceptanceObservationEligible) return;
        long now = SystemClock.uptimeMillis();
        long due = Math.max(now + ACCEPTANCE_OBSERVATION_MS, lastScanEndAt + ACCEPTANCE_OBSERVATION_MS);
        if (due < acceptedTracker.outcomeObservationDeadline()) scanner.postAtTime(acceptanceObservation, due);
    }

    // ---- Autopilot's bar (scanner thread) ----

    /**
     * Autopilot's tick, every {@link Autopilot#TICK_MS} while screen reading runs: a plan is asked for (Autopilot plans
     * on its tick only with the notice accepted, Autopilot and auto-decline on and a dash under way, not paused), and a
     * commit Autopilot wants, or one no safe point has come for yet, is tried. Nothing of Dasher's is read for it.
     */
    private final Runnable autopilotTick = new Runnable() {
        @Override public void run() {
            if (stopped || scannerFaulted) return;
            AutopilotRuntime.requestPlan(OfferFilterService.this, AutopilotRuntime.Trigger.TICK);
            if (autopilotCommitPending || AutopilotRuntime.commitWanted(OfferFilterService.this)) {
                postAutopilotCommit();
            }
            scanner.postDelayed(this, Autopilot.TICK_MS);
        }
    };
    /** Autopilot's commit is in the scanner's queue: asking again adds nothing. */
    private final AtomicBoolean autopilotCommitQueued = new AtomicBoolean();
    /** Autopilot asked for a commit that no safe point has come for yet: the next tick tries it again. */
    private volatile boolean autopilotCommitPending;
    /**
     * Autopilot's commit ({@link AutopilotRuntime#commitIfDue}), made only at a safe point ({@link #safeForBarChange}):
     * otherwise it waits for the next tick, and "commit deferred" is logged at most once a minute. Between reads, on
     * the thread that reads, declines and taps, so a commit never lands inside a decision.
     */
    private final Runnable autopilotCommit = new Runnable() {
        @Override public void run() {
            autopilotCommitQueued.set(false);
            if (stopped || scannerFaulted) return;
            if (!safeForBarChange(SystemClock.uptimeMillis())) {
                autopilotCommitPending = true;
                AutopilotRuntime.commitDeferred(OfferFilterService.this);
                return;
            }
            // Whatever it did (moved the bar, held it, found its plan stale): done for now. A plan still wanting a move
            // asks again.
            autopilotCommitPending = false;
            AutopilotRuntime.commitIfDue(OfferFilterService.this);
        }
    };

    /**
     * Autopilot's commit requester ({@link AutopilotRuntime#setCommitRequester}), called on Autopilot's own thread: the
     * commit is queued on the scanner thread of the screen reader running now, which makes it at a safe point.
     */
    static void requestAutopilotCommit() {
        OfferFilterService service = active;
        if (service == null || service.stopped || service.scannerFaulted) return;
        service.autopilotCommitPending = true;
        service.postAutopilotCommit();
    }

    private void postAutopilotCommit() {
        if (stopped || scanner == null) return;
        if (autopilotCommitQueued.compareAndSet(false, true)) scanner.post(autopilotCommit);
    }

    /**
     * Whether Autopilot may move the bar now (finalSpec updateTiming): screen reading running with the notice accepted;
     * Dasher's own screen read since it connected, and since a pause that began over an offer
     * ({@link #dasherScreenKnown}: until then an offer decided before may still be up); nothing of an offer up, nor
     * seen in the last {@link #BAR_CHANGE_QUIET_MS}; no decline under way, no question of one awaited or held for the
     * touch watch, no decline-error recovery; no read or settling queued; no takeover still holding, nor a restart
     * record of one; no automatic acceptance waiting, watched or requested in the last {@link AutoAccept#SUPPRESS_MS};
     * no peek; no offer's notification tracked; no late completion watched. Scanner thread. A user's own change of the
     * bar (turning Autopilot off) never waits for this: it hands an offer under way back ({@link #minimumScaleChanged}).
     *
     * <p>Off a dash ({@link Dashing#on}: nothing of one seen for half an hour, or it ended, and no route under way;
     * 0.6.20) no offer is up, nor was one decided at the old bar: the bar moves without waiting for a read of Dasher's
     * screen or for reads to settle, so right after an update's notice it shows where Autopilot put it at once (the
     * owner, 14 October 2026: "why is it auto 52 when offer was 67?").
     */
    private boolean safeForBarChange(long now) {
        if (stopped || scannerFaulted || !Consent.accepted(this)) return false;
        boolean offDash = !Dashing.on(this);
        return (dasherScreenKnown || offDash)
                && !busy(now) && !hot(now) && now - offerSeenAt >= BAR_CHANGE_QUIET_MS
                && !declineUnderWay(now) && !episode.active(now) && !declineState.hasPendingConfirmation(now)
                && heldConfirmation == null && !declineError.pending()
                && ((!recheckPending && queued.get() == QUEUED_NONE) || offDash)
                && (takeover == Takeover.NONE || now - takeover.at >= TAKEOVER_MS)
                && RestartSuppression.load(this) == null
                && autoAccept.candidate() == null && !autoAcceptWatched
                && (autoRequestedAt == 0 || now - autoRequestedAt > AutoAccept.SUPPRESS_MS)
                && !peek.active() && !OfferNotificationService.hasActiveOffer()
                && now >= lateCompletionUntil;
    }

    static boolean isConnected() {
        return active != null && !active.scannerFaulted;
    }

    /**
     * Whether an acceptance was seen within {@link OfferPairing#OFFER_MS} (the user's Accept tap, one recorded after an
     * offer closed, or the app's own automatic Accept) of an offer these facts could belong to (any offer, when the one
     * accepted was not read): the notification path never sends Dasher's Decline for such a post, nor hides it. Any
     * thread; reads only the published snapshot.
     */
    static boolean acceptedLately(OfferSnapshot facts) {
        OfferFilterService service = active;
        AcceptSeen seen = service == null ? null : service.acceptSeen;
        if (seen == null) return false;
        long age = Peek.now() - seen.at;
        return age >= 0 && age < OfferPairing.OFFER_MS && (seen.offer == null || !facts.contradicts(seen.offer));
    }

    /** Whether the user took over an offer these facts could belong to, so the notification path leaves it alone. */
    static boolean userHasOffer(OfferSnapshot facts) {
        OfferFilterService service = active;
        if (service == null) return false;
        // In this order, the reverse of the scanner's (takeover, then the decline ended, then the touch taken): a
        // touch the scanner has not taken yet still finds the offer under way, or else the takeover is already there.
        long taken = service.userActionsTaken;
        OfferSnapshot declining = service.decliningOffer;
        // Touched or tapped a moment ago, and the scanner has not handed the offer back yet: it is the user's already.
        // So is a touch in split screen still being judged (Offer Filter's half, or Dasher's).
        boolean acted = service.userActions.get() != taken || service.touchesHeld > 0;
        if (acted && declining != null && !facts.contradicts(declining)) return true;
        long now = SystemClock.uptimeMillis();
        return service.takeover.covers(facts, now) || service.declineWaitTaken.covers(facts, now);
    }

    /** When Dasher last showed a pickup, delivery or its own turn-by-turn screen (uptime); 0 after the wait shows. */
    private static volatile long deliveryScreenAt;
    /** How long such a screen counts as Dasher still being on a delivery. */
    static final long DELIVERY_SCREEN_MS = 10 * 60_000L;

    /**
     * Whether Dasher is on a delivery: a route is stored, or Dasher's pickup, delivery or turn-by-turn screen was read
     * within {@link #DELIVERY_SCREEN_MS} with no wait for offers since (the Directions watch and the reads' labels line
     * go by it).
     */
    static boolean dasherOnDelivery(Context context) {
        if (ActiveRouteStore.load(context) != null) return true;
        long at = deliveryScreenAt;
        return at != 0 && SystemClock.uptimeMillis() - at < DELIVERY_SCREEN_MS;
    }

    /** For tests. */
    static void deliveryScreenSeen(long uptime) { deliveryScreenAt = uptime; }

    /**
     * Fresh card placement only (no app roots, no cached UI grace), for the card tap's log word: Dasher already in one
     * half ("in its own half") or anything else ("launcher"). A card's tap always starts Dasher's plain launcher.
     */
    static SplitWindows.CardPlacement cardSplitPlacementNow() {
        OfferFilterService service = active;
        if (service == null || service.stopped || service.scannerFaulted || !Consent.accepted(service)) {
            return SplitWindows.CardPlacement.UNKNOWN;
        }
        try {
            if (!service.phoneReadable()) return SplitWindows.CardPlacement.UNKNOWN;
            PowerManager power = service.getSystemService(PowerManager.class);
            if (power != null && !power.isInteractive()) return SplitWindows.CardPlacement.UNKNOWN;
            List<AccessibilityWindowInfo> windows = service.windowSource.get();
            return SplitWindows.cardPlacement(windows, window -> {
                int id = window.getId();
                if (!realWindowId(id)) return null;
                if (service.dasherWindowIds.contains(id)) return SplitWindows.Owner.DASHER;
                if (service.ownWindows.contains(id)) return SplitWindows.Owner.OURS;
                if (service.otherWindows.contains(id)) return SplitWindows.Owner.OTHER;
                return null;
            });
        } catch (RuntimeException unavailable) {
            return SplitWindows.CardPlacement.UNKNOWN;
        }
    }

    /**
     * On the main thread, as a finger lands on Offer Filter's own screen ({@link MainActivity}): in split screen, that
     * touch was not on Dasher's half, so it hands no offer back. The touch watch may report the same touch before or
     * after this.
     *
     * @param at the touch's own time (uptime), as Android stamped it
     */
    static void ownScreenTouched(long at) {
        ownScreenTouchAt = at;
        OfferFilterService service = active;
        if (service != null) service.ownTouchArrived(at);
    }

    /**
     * Offer Filter's screen came back, or went into or out of split screen: the windows are looked at now, not at
     * Dasher's next event (switching apps sends none of Dasher's), so the tab over Dasher goes with Dasher; then
     * {@code then} runs on the main thread. Not while an offer or confirmation is up or a decline is under way, or a
     * read is queued: reads look then anyway. Nothing before the first-run notice is accepted.
     */
    static void lookSoon(Runnable then) {
        OfferFilterService service = active;
        if (service == null || service.stopped) return;
        service.scanner.post(() -> {
            if (!service.stopped && Consent.accepted(service) && service.queued.get() == QUEUED_NONE
                    && !service.busy(SystemClock.uptimeMillis())) {
                service.lookAndPlace(true);
                service.watchWindows();
            }
            if (then != null) service.onMain(then);
        });
    }

    /**
     * Where Dasher is, for an alert's log line: the window field ({@link SplitWindows#field}) from Android's list of
     * windows now (Dasher's and Offer Filter's windows known by their IDs from earlier reads; nothing is asked of any
     * app), and whether the screen is on and locked: "win=hidden/-/system/0 screen=off locked=yes".
     */
    static String windowsNow(Context context) {
        OfferFilterService service = active;
        List<AccessibilityWindowInfo> listed = null;
        if (service != null) {
            try {
                listed = service.windowSource.get();
                if (listed == null) listed = Collections.emptyList();
            } catch (RuntimeException unavailable) {
                listed = null;
            }
        }
        return windowsLine(context, listed);
    }

    /**
     * {@link #windowsNow} from a list of windows already taken (null when Android would not give one): the window
     * field, and whether the screen is on and locked.
     */
    private static String windowsLine(Context context, List<AccessibilityWindowInfo> listed) {
        String win = "win=unknown";
        OfferFilterService service = active;
        if (service != null && listed != null) {
            try {
                win = SplitWindows.field(listed, service::knownOwner, service.display());
            } catch (RuntimeException unavailable) {
                win = "win=unknown";
            }
        }
        String on = "?";
        String locked = "?";
        try {
            PowerManager power = context.getSystemService(PowerManager.class);
            if (power != null) on = power.isInteractive() ? "on" : "off";
            KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
            if (keyguard != null) locked = keyguard.isKeyguardLocked() ? "yes" : "no";
        } catch (RuntimeException unavailable) {
            // Said as unknown.
        }
        return win + " screen=" + on + " locked=" + locked;
    }

    /**
     * Whether Dasher is on screen (the active window, or its half of a split screen), as the scanner thread last saw
     * it: on every read, and every {@link #WINDOW_WATCH_MS} while Dasher is on screen. Asks Android nothing, so any
     * thread may call it at any time; it may be up to {@link #WINDOW_WATCH_MS} late in seeing Dasher go, which the
     * updater (which waits anyway) does not mind. The notification path asks {@link #isDasherOnScreenNow}.
     */
    /** Dasher's last screen read was its wait for offers, with nothing of an order or an offer on it (0.7.53). */
    private volatile boolean offersWait;

    /** Whether you are between orders, with nothing of the app's own under way: an update may install then. */
    static boolean betweenOrders() {
        OfferFilterService service = active;
        return service != null && !service.stopped && service.offersWait && service.messageSend == null
                && service.thanksDue == null;
    }

    /** A wait for offers that stands a few seconds: a held update installs, or the server is asked for one. */
    private final Runnable betweenOrdersTick = () -> {
        if (!stopped && betweenOrders()) Updater.betweenOrders(this);
    };

    private void noteOffersWait(boolean waits) {
        if (offersWait == waits) return;
        offersWait = waits;
        scanner.removeCallbacks(betweenOrdersTick);
        if (waits) scanner.postDelayed(betweenOrdersTick, 4_000);
    }

    static boolean isDasherForeground() {
        OfferFilterService service = active;
        return service != null && service.screen.dasherReadable;
    }

    /**
     * Whether Dasher is on screen now, for the notification path, which rings only while it is not. When the scanner
     * last saw Dasher gone, that holds (and rings at once). When it last saw Dasher on screen, that is confirmed on the
     * calling thread by the same look at the windows, which writes nothing: leaving Dasher sends no event of Dasher's,
     * so the last look may be up to {@link #WINDOW_WATCH_MS} old. It can only turn "on screen" into "not": a look that
     * fails counts as not on screen. When it disagrees, the scanner is asked to look too.
     */
    static boolean isDasherOnScreenNow() {
        OfferFilterService service = active;
        if (service == null || !service.screen.dasherReadable) return false;
        boolean onScreen;
        try {
            onScreen = service.knownDasherVisible(-1);
        } catch (RuntimeException unreadable) {
            onScreen = false;
        }
        if (!onScreen && !service.stopped && service.lookQueued.compareAndSet(false, true)) {
            service.scanner.post(service.lookAgain);
        }
        return onScreen;
    }

    /**
     * At the user's tap on the homepage's "Recent apps" while Dasher seemed stuck on its launch screen: opens recent
     * apps, where the user picks Dasher's own card. Never called otherwise.
     *
     * @return whether Android took the request
     */
    static boolean openRecents() {
        return globalAction(GLOBAL_ACTION_RECENTS);
    }

    private static boolean globalAction(int action) {
        OfferFilterService service = active;
        if (service == null) return false;
        try {
            return service.performGlobalAction(action);
        } catch (RuntimeException refused) {
            return false;
        }
    }

    /**
     * Asks for a fresh screen read after one of Dasher's notifications (perhaps an offer's). Never opens Dasher. The
     * read goes ahead of anything else queued.
     */
    static void requestCheckFromNotification() {
        OfferFilterService service = active;
        if (service == null) return;
        long at = SystemClock.uptimeMillis();
        // Before it is queued: a read under way of a screen with nothing of an offer stops for it at its next node.
        service.offerChecks.incrementAndGet();
        service.scanner.postAtFrontOfQueue(() -> {
            if (service.stopped) return;
            // Perhaps an offer: for the next moments nothing is held back on the read budget, and Dasher's slowness
            // is judged afresh.
            service.freshUntil = at + HOT_MS;
            service.budget.fresh();
            service.scanNow(at, "check");
        });
    }

    /**
     * Asks for a screen read after the rules changed, or auto-decline was paused or resumed from the tab:
     * the offer on screen is judged under them (one already left to the user stays theirs; 0.6.1). A drag on the minimums scale saves at every step, so these come in
     * floods: one read is queued at a time, {@link #QUIET_SCAN_GAP_MS} after the last one at the soonest, and none of
     * them resets the read budget or Dasher's judged slowness (an offer's notification does).
     */
    static void requestCheckForRules() {
        OfferFilterService service = active;
        if (service == null || !service.rulesCheckQueued.compareAndSet(false, true)) return;
        service.scanner.post(service.rulesCheck);
    }

    /** The read a rules change asked for ({@link #requestCheckForRules}). */
    private final Runnable rulesCheck = new Runnable() {
        @Override public void run() {
            if (stopped) {
                rulesCheckQueued.set(false);
                return;
            }
            long now = SystemClock.uptimeMillis();
            long due = rulesCheckAt + QUIET_SCAN_GAP_MS;
            if (now < due) {
                scanner.postAtTime(this, due);
                return;
            }
            // Taken before the read: a change saved during it asks for one more read after it.
            rulesCheckQueued.set(false);
            rulesCheckAt = now;
            // After a read that showed nothing of an offer, Dasher may break off this one's prefetch too.
            routineRead = !readEvidence;
            try {
                scanNow(now, "check");
            } finally {
                routineRead = false;
            }
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        // A screen reader just started has seen none of Dasher's screens yet (a stored route still counts).
        deliveryScreenAt = 0;
        Looper looper = scanLooperForTests;
        if (looper == null) {
            // Above background work, as Android's own UI threads are: a read and a decline are what the user waits on.
            scannerThread = new HandlerThread("offer-scanner", android.os.Process.THREAD_PRIORITY_FOREGROUND);
            scannerThread.start();
            looper = scannerThread.getLooper();
        }
        scanner = new Handler(looper) {
            @Override public void dispatchMessage(android.os.Message message) {
                try { super.dispatchMessage(message); }
                catch (RuntimeException error) { scannerFailed(error); }
            }
        };
        touchWatch = new TouchWatch(this, this::touched);
        overlay = new DasherOverlay(this);
        helloCover = new HelloCover(this, () -> scanner.post(this::skipHello));
        overlay.setBackToMap(this::backToMapTapped);
        overlay.setOpenOurs(this::ourScreenFromTab);
        overlay.setMessageListener(new MessagePromptCard.Listener() {
            @Override public void sendApproved(CustomerMessages.Prompt prompt) {
                onMessageSendApproved(prompt);
            }
            @Override public void cycleStage() {
                onMessageStageCycleRequested();
            }
            @Override public void skipPrompt(CustomerMessages.Prompt prompt) {
                onMessageSkipRequested(prompt);
            }
        });
        overlay.setOpenMessagePrompt(this::onMessageManualOpenRequested);
        silencer = new OfferSilencer(this, scanner, this::mayQuiet);
        // Puts back any sound left turned down if the app died during a decline.
        OfferSilencer.restore(this);
        // What an older version kept of Dasher's screens is cleaned up once, off the main thread.
        DiagnosticLog.cleanUpSoon(this);
        // A crash notes where it happened (never what was on screen), for the next start's summary; and how the last
        // process ended, whatever the reason, goes in the log once.
        StopReports.install(this);
        StopReports.checkSoon(this);
        watchBlockedStarts();
    }

    /**
     * From Android 16: Android says when it blocked one of this app's activity starts from the background, so a peek
     * whose Dasher never came up can be told from a slow one in a report.
     */
    private void watchBlockedStarts() {
        if (Build.VERSION.SDK_INT < 36) return;
        Context app = getApplicationContext();
        try {
            StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder(StrictMode.getVmPolicy())
                    .detectBlockedBackgroundActivityLaunch()
                    .penaltyListener(Runnable::run, violation -> Peek.log(app, "Android blocked the start"))
                    .build());
        } catch (RuntimeException unavailable) {
            // Only a report's detail.
        }
    }

    /** Main thread: which cameras an app has open, so a peek never comes over a camera in use. */
    private void watchCameras() {
        if (cameraWatch != null) return;
        try {
            CameraManager cameras = getSystemService(CameraManager.class);
            if (cameras == null) return;
            cameraWatch = new CameraManager.AvailabilityCallback() {
                @Override public void onCameraAvailable(String id) {
                    camerasInUse.remove(id);
                }

                @Override public void onCameraUnavailable(String id) {
                    camerasInUse.add(id);
                }
            };
            cameras.registerAvailabilityCallback(cameraWatch, main);
        } catch (RuntimeException unavailable) {
            cameraWatch = null;
        }
    }

    @Override protected void onServiceConnected() {
        ChatControlMemory.load(this);
        scannerFaulted = false;
        loadTickPending = false;
        restartStateLoaded = false;
        // The launch-screen line belongs to this screen reader's own watch of a start: a new connection has none.
        launchHold.set(0);
        active = this;
        ReadingStopped.cancel(this);
        ReadingStopped.cancelFault(this);
        main.removeCallbacks(scannerRestart);
        // During an active dash the screen is not let time out, whatever app is in front (the owner: "Don't let it lock
        // mid-dash"), so Peek can still bring Dasher up; it never wakes or unlocks the phone, and the power button wins.
        // Only on fresh signs of the dash, or Dasher in front (window metadata only) showing a screen of it now.
        if (screenAwake == null) screenAwake = new ScreenAwake(this, () -> !stopped && !scannerFaulted,
                () -> !stopped && dashOnScreen && screen.dasherReadable && knownDasherVisible(-1));
        screenAwake.start();
        watchScreenState();
        watchCameras();
        // Nothing is scheduled before the current notice is accepted (Updater.schedule says no then).
        Updater.schedule(this);
        // What the retired GitHub connection and its report queues left goes once, off this thread.
        LegacyReportingCleanup.cleanUpSoon(this);
        // How the last process ended, and a dash that went quiet meanwhile, are looked at off this thread.
        StopReports.checkSoon(this);
        DashSummary.checkSoon(this);
        // Feedback still waiting (its job lost to a crash, a reboot or a stop) goes now, off this thread.
        FeedbackOutbox.resume(this);
        // Today's anonymous count, if due (never before the notice is accepted), goes off this thread.
        DailyCount.trigger(this);
        DiagnosticLog.log(this, "accessibility", "connected; opens Dasher by itself only to peek at a background offer"
                + " (Peek " + (FilterStore.peek(this) ? "on" : "off") + ")");
        // Turned on from setup's page a moment ago: Offer Filter comes back to the front for the next step.
        SetupFlow.connected(this, RestrictedSettingsGuide.Access.ACCESSIBILITY);
        // Autopilot moves the bar only through this screen reader, at a safe point between offers: its commits are
        // asked of it, a plan is asked for now, and its tick runs from now on (Autopilot itself does nothing before the
        // notice is accepted or while it is off). Nothing of Dasher's screen is known to this connection yet: no commit
        // before a read of it says what it shows. Autopilot's thread starts here, on the main thread, so the decline
        // question's hand-over later only queues its parse (never starts a thread between finding it and the tap).
        dasherScreenKnown = false;
        autopilotCommitQueued.set(false);
        autopilotCommitPending = false;
        AutopilotRuntime.setCommitRequester(OfferFilterService::requestAutopilotCommit);
        AutopilotRuntime.warm();
        AutopilotRuntime.requestPlan(this, AutopilotRuntime.Trigger.CONNECT);
        scanner.removeCallbacks(autopilotTick);
        scanner.postDelayed(autopilotTick, Autopilot.TICK_MS);
        onScanner(() -> {
            if (stopped) return;
            if (!Consent.accepted(this)) {
                // Until the first-run notice is accepted nothing of Dasher's is read. Only when an update is waiting to
                // reopen the app is it asked which app is in front (no content read), so it never opens over Dasher.
                status("Waiting for the notice in the app to be accepted; nothing is read or declined until then.");
                // The one thing posted meanwhile, once per notice version: the app is paused until it is opened.
                ConsentReminder.postIfPaused(this, "accessibility connected");
                relaunchIfFront();
                return;
            }
            restoreRestartState();
            lookSafely();
            status("Accessibility connected. Only visible offer screens can be fully evaluated.");
            // Offer Filter was on screen when an update began: open it again, only over its own window or the home
            // screen.
            relaunchIfFront();
            watchWindows();
        });
        Updater.check(this, UpdateCadence.Trigger.CONNECTED, null);
    }

    /**
     * After an update installed while Offer Filter's screen was up ({@link Updater#relaunchPending}), from the update's
     * broadcast (any thread): Offer Filter opens again only once the screen reader has asked which app is in front
     * ({@link #relaunchIfFront}). With screen reading on but not connected yet (as after every update, Android binds it
     * again), it waits for that connection; with screen reading off, nothing can say which app is in front, nothing of
     * Dasher's is read or tapped either, and the screen opens again as it always did.
     */
    static void relaunchAfterUpdate(Context context) {
        OfferFilterService service = active;
        if (service != null && !service.stopped) {
            service.scanner.post(service::relaunchIfFront);
            return;
        }
        if (enabledInSettings(context)) {
            DiagnosticLog.log(context, "update", "reopen after update: waiting for screen reading to say which app is "
                    + "in front");
            return;
        }
        Updater.relaunchAfterUpdate(context);
    }

    /** Whether this screen reader is switched on in Android's Accessibility settings (connected or not). */
    static boolean enabledInSettings(Context context) {
        try {
            String enabled = android.provider.Settings.Secure.getString(context.getContentResolver(),
                    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null) return false;
            ComponentName ours = new ComponentName(context, OfferFilterService.class);
            for (String component : enabled.split(":")) {
                if (ours.equals(ComponentName.unflattenFromString(component))) return true;
            }
        } catch (RuntimeException unreadable) {
            // Not known: taken as on, so the reopen waits for the screen reader.
            return true;
        }
        return false;
    }

    /**
     * Scanner thread: after an update installed while Offer Filter's screen was up, Offer Filter opens again only over
     * its own window or the home screen, never over Dasher, a navigation app or any other app (Android's list of
     * windows and the package of the app in front, nothing of it read; the same look a peek takes before the notice is
     * accepted too). Over another app, the user went on with the phone: the reopen is dropped. Unknown (the shade, a
     * locked phone) opens nothing now. "[update] reopen after update: …" says which.
     */
    private void relaunchIfFront() {
        if (stopped || scannerFaulted || !Updater.relaunchPending(this)) return;
        // Over Dasher or another app the reopen is dropped; while it cannot be told, it waits (nothing opens now).
        String dropped = null;
        String notNow = null;
        if (!phoneReadable()) {
            notNow = "the phone is locked";
        } else {
            Look look;
            try {
                look = see(true, null);
            } catch (RuntimeException unreadable) {
                look = null;
            }
            if (look == null) {
                notNow = "the windows could not be read";
            } else if (look.dasherActive || look.dasherRoot != null || look.dasherBeside) {
                dropped = "Dasher is on screen";
            } else {
                Peek.Front front;
                try {
                    front = front(look);
                } catch (RuntimeException unreadable) {
                    front = null;
                }
                if (front == null) notNow = "the app in front is unknown";
                else if (front.back == Peek.Back.APP) dropped = "not over " + front.kind();
            }
        }
        if (dropped != null) {
            Updater.relaunched(this);
            DiagnosticLog.log(this, "update", "reopen after update: dropped (" + dropped + ")");
            return;
        }
        if (notNow != null) {
            DiagnosticLog.log(this, "update", "reopen after update: not now (" + notNow + ")");
            return;
        }
        onMain(() -> Updater.relaunchAfterUpdate(this));
    }

    /** Consent may be accepted after connection; the first permitted read restores suppression before any tap. */
    private void restoreRestartState() {
        if (restartStateLoaded) return;
        restartStateLoaded = true;
        String failure = ScannerFailure.take(this);
        if (!failure.isEmpty()) DiagnosticLog.log(this, "accessibility",
                "screen reading reconnected after a scanner failure (" + failure + "); old taps were discarded");
        RestartSuppression.Saved saved = RestartSuppression.load(this);
        if (saved != null) {
            long at = SystemClock.uptimeMillis() - saved.ageMs;
            takeover = new Takeover(saved.offer, at);
            takeoverGeneration = OfferNotificationService.generation();
            previousCountdown = saved.countdown;
            previousCountdownAt = at;
            DiagnosticLog.log(this, "takeover", "earlier offer left to you after screen reading restarted; no tap authority restored");
        }
        // The messages that went before the restart (0.7.31): none goes twice because the app was updated.
        if (CustomerMessageStore.tracking(this)
                && messageTracker.restore(MessageLedgerStore.load(this), SystemClock.uptimeMillis())) {
            // Whom a holiday wish went to was in memory only: until known again, only a chat's first message has one (0.7.58).
            wishedChats.put("", SystemClock.uptimeMillis());
            loggedPickupLeg = messageTracker.pickupLeg();
            DiagnosticLog.log(this, "messages", "the app restarted during a delivery: which messages went is known");
        }
    }

    /**
     * Called on the main thread for each of Dasher's events: only notes it and hands it to the scanner thread. A
     * click's facts are read here, since Android recycles the event when this returns.
     */
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        // Until the first-run notice is accepted, nothing is read, decided or tapped.
        if (!Consent.accepted(this) || scannerFaulted) return;
        if (!phoneReadable()) {
            scanner.postAtFrontOfQueue(this::suspendScreenReading);
            return;
        }
        // Follow clock/system changes on existing events, without a separate timer or wakeup.
        LauncherAppearance.syncIfDue(this);
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
            // Toasts have no source node. Classify while Android owns the event; keep no raw message or event.
            ErrorAttempt attempt = errorAttempt;
            if (attempt != null && isDasherPackage(event.getPackageName())
                    && "android.widget.Toast".contentEquals(nonNull(event.getClassName()))
                    && event.getParcelableData() == null && event.getText().size() == 1
                    && isDeclineErrorToast(event.getText().get(0))) {
                long eventAt = event.getEventTime();
                long receivedAt = SystemClock.uptimeMillis();
                // Publish before queuing: an already-running read must see the error before it can replace this
                // request or interpret an idle screen as its successful completion. A fast toast can arrive while
                // performAction is still in flight; accepted is checked later, on the scanner.
                if (eventAt >= attempt.at && eventAt <= receivedAt
                        && receivedAt - eventAt <= DeclineErrorRecovery.ERROR_FRESH_MS
                        && attempt.errorAt.compareAndSet(-1, eventAt)) {
                    scanner.postAtFrontOfQueue(this::consumeDeclineError);
                }
            }
            return; // A toast is not a window transition, notification offer, or user click.
        }
        boolean windowsChanged = type == AccessibilityEvent.TYPE_WINDOWS_CHANGED;
        if (windowsChanged && ownOverlayChange(event)) return;
        if (!windowsChanged && !isDasherPackage(event.getPackageName())) return;
        if (windowsChanged || type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            overlayTransition.incrementAndGet();
            boolean dasherWindow = !windowsChanged;
            onMain(() -> {
                if (overlay != null) overlay.suspend();
                // Another of Dasher's screens is coming up (its chat): the button is not under the cover any more.
                if (dasherWindow && helloCover != null) helloCover.hide();
            });
        }
        if (screenAwake != null) screenAwake.start();
        long at = SystemClock.uptimeMillis();
        // While Dasher opens for a peek, its window appears no earlier than the first event since the launch, by that
        // event's own time (the clock a touch's own time is on, not when this thread got to it): a touch before then
        // was not on Dasher. An event with no usable time bounds nothing, and no later event's time may stand in.
        if (peekPhase == Peek.Phase.OPENING && dasherAppearedAt == NEVER) {
            long stamped = event.getEventTime();
            dasherAppearedAt = stamped > 0 && stamped <= at ? stamped : APPEARED_UNKNOWN;
        }
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && isDasherPackage(event.getPackageName())) {
            dasherWindowEvents.incrementAndGet();
            noteDasherWindow(event, at);
        }
        boolean clicked = type == AccessibilityEvent.TYPE_VIEW_CLICKED;
        // Dasher's own events name its windows (as Android delivered them: nothing is asked of Dasher).
        boolean newWindow = !windowsChanged && learnDasherWindow(event.getWindowId());
        // Not reading (no rule set), nothing of Dasher's is read: not even a click's node.
        boolean unread = passive;
        Click click = clicked && !unread ? Click.of(event, at) : null;
        // The user's tap on Dasher (not the echo of one of the app's own taps) may take them to another app: the tab,
        // guide and chip go away until it settles. Not reading, it is told by its own time alone, as a click with no
        // node is.
        if (clicked && usersClick(click, event, at)) {
            dasherClicks.incrementAndGet();
            if (isDasherPackage(event.getPackageName())) {
                userTapAt = at;
                if (tappedArrived(event)) arrivedTapAt = at;
                // Your first tap in a chat you opened yourself.
                if (userChatAt >= 0 && userChatTapAt < userChatAt && at > userChatAt
                        && ChatControlMemory.chatWindow(dasherFront)) {
                    userChatTapAt = at;
                }
            }
            putAwayAfterUserTap(at);
            armDirectionsWatch(event, at);
            if (click != null && dasherOnDelivery(this)) {
                ChatControlMemory.INSTANCE.noteTap(click.source, at);
                armNameTrail(event, click.source, at);
                noteStepTap(event, click.source, at);
                noteItemCheck(event, click.source, at);
            }
            // Also a tap Android gives no control for (0.7.73): none was noted in the first reports.
            if (dropOverAt >= 0 && !unread && isDasherPackage(event.getPackageName())) {
                noteAfterDrop(event, click == null ? null : click.source, at);
            }
        }
        // A click of the user's during a decline hands it back at once, like a touch (before any further tap); one
        // during a peek leaves Dasher up.
        if (click != null) {
            if (autoAcceptWatched && click.at >= autoAcceptBeganAt
                    && ownTaps.clickEcho(click.source, click.at, OfferFilterService::sameNodes) == null) {
                autoAcceptActions.incrementAndGet();
                scanner.postAtFrontOfQueue(() -> cancelAutoAccept(true, "user_action"));
            }
            if (lateCompletionUntil != 0) lateCompletionUntil = 0;
            clickDuringDecline(click);
            clickDuringPeek(click);
        }
        boolean content = type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
        boolean change = !clicked && !content;
        // First: work that is not essential, under way on the scanner, stops at its next step.
        if (change) windowChanges.incrementAndGet();
        dasherEvents.incrementAndGet();
        // Whatever Dasher changed may be an offer drawing under the Back to map chip: it takes no touches until a read
        // after this change finds the wait for offers still there.
        if (!clicked && overlay != null) overlay.dasherChanged();
        // Not reading (no rule set): a content change or a click asks the scanner nothing, unless it names a window of
        // Dasher's not known yet; a window change still moves the tab (Android's list of windows only).
        boolean look = change || (unread && newWindow);
        if (unread && !look) {
            // Dasher changed its screen, unread: the scene the last read made no longer stands, and the tab takes no
            // touches from now on (an offer may be up unseen).
            if (pausedSceneStands) {
                pausedSceneStands = false;
                scanner.post(pausedSceneGone);
            }
            return;
        }
        // A new window of Dasher's, or a sign of an offer in the event's own words: read at once, never on the budget.
        boolean hint = !unread && (newWindow || (!change && eventShowsOffer(event, click)));
        if (onScannerThread()) {
            onEvents(look, click == null ? Collections.<Click>emptyList() : Collections.singletonList(click), at,
                    hint);
            return;
        }
        // Noted before the hand-off is queued, so the scanner taking the hand-off always sees it.
        if (click != null) clicks.add(click);
        else if (look) changeNoted.set(true);
        if (hint) eventHint.set(true);
        // A window change may be an offer or its confirmation, and so may anything while an offer is (or lately was)
        // up, a decline is under way, or a user-approved customer message send is in flight: read ahead of queued work.
        handOff(look || hint || busyPublished || messageSendWatched || at < hotUntil, at);
    }

    /**
     * Main thread: an event of Dasher's names one of its windows. The first from a window not known yet is news of a
     * new window of Dasher's.
     */
    private boolean learnDasherWindow(int windowId) {
        if (!realWindowId(windowId) || dasherWindowIds.contains(windowId)) return false;
        rememberDasher(windowId);
        return true;
    }

    /**
     * Main thread: whether an event's own words, as Android delivered them (nothing is asked of Dasher), show a sign of
     * an offer ({@link MapNodes#showsOffer}). A content change usually carries none.
     */
    private static boolean eventShowsOffer(AccessibilityEvent event, Click click) {
        if (click != null) {
            List<String> words = new ArrayList<>(click.text);
            if (!click.description.isEmpty()) words.add(click.description);
            return MapNodes.showsOffer(words);
        }
        List<CharSequence> text = event.getText();
        CharSequence description = event.getContentDescription();
        if ((text == null || text.isEmpty()) && (description == null || description.length() == 0)) return false;
        return MapNodes.showsOffer(MapNodes.words(text, description));
    }

    /**
     * Main thread: whether a click on Dasher is the user's, not the echo of one of the app's own taps
     * ({@link OwnTaps#clickEcho}). With no rule set its node is not asked for (nothing of Dasher's is read): it is
     * judged by its own time alone, as a click Android gave no node is.
     */
    private boolean usersClick(Click click, AccessibilityEvent event, long at) {
        if (click != null) return ownTaps.clickEcho(click.source, click.at, OfferFilterService::sameNodes) == null;
        long when = event.getEventTime();
        return ownTaps.clickEcho(null, when > 0 && when <= at ? when : at, OfferFilterService::sameNodes) == null;
    }

    /**
     * Main thread: the user tapped Dasher, or the Back to map chip. The tap may take them to another app (Navigate, or the
     * chip, opens a map), and Android tells this screen reader nothing of that app coming in front: the tab, guide and
     * chip are put away now, so none lingers over that app taking its touches, and only a read begun
     * {@link #TAP_SETTLE_MS} after the tap, finding Dasher still in front, brings them back.
     */
    private void putAwayAfterUserTap(long at) {
        long settle = at + TAP_SETTLE_MS;
        userTapSettleAt = settle;
        overlayTransition.incrementAndGet();
        if (overlay != null) overlay.suspend();
        if (helloCover != null) helloCover.hide();
        scanner.removeCallbacks(afterUserTap);
        scanner.postAtTime(afterUserTap, settle);
    }

    /**
     * {@link #TAP_SETTLE_MS} after the user's last tap on Dasher: a read, which brings the tab back over Dasher. Not
     * when a read is due anyway (Dasher's events asked for one, or a recheck or the quiet gap's read is pending: begun
     * after the tap settled, it brings the tab back), nor while an offer or confirmation is up or a decline is under
     * way (offer reads first; the tab is only a slim bar there, and Dasher's next event's read brings it back), nor once
     * a read begun since brought it back. A timer's read after one that showed nothing of an offer: it waits on the read
     * budget ({@link #timerBudgeted}; the tap may be Navigate, Dasher busy handing over to the map), and Dasher may
     * break off its prefetch.
     */
    private final Runnable afterUserTap = new Runnable() {
        @Override public void run() {
            if (stopped || scannerFaulted || !phoneReadable() || !Consent.accepted(OfferFilterService.this)) return;
            long now = SystemClock.uptimeMillis();
            if (queued.get() != QUEUED_NONE || recheckPending || quietScanPending || busy(now)
                    || overlayApprovedTransition == overlayTransition.get()) {
                return;
            }
            if (timerBudgeted(now)) {
                long due = budget.dueAt(now, calmReads(now));
                if (now < due) {
                    scanner.postAtTime(this, due);
                    return;
                }
                budget.take(now, calmReads(now));
            }
            routineRead = true;
            try {
                scanNow(now, "after your tap");
            } finally {
                routineRead = false;
            }
        }
    };

    // ---- The launch watch: every start of Dasher this app makes (main thread notes, scanner looks) ----

    /** What started Dasher, as the [launch] lines name it: Offer Filter's tab (until 0.6.34, Open Dasher). */
    static final String LAUNCH_OPEN_DASHER = "open dasher";
    /** A tap on one of our cards (Dasher's launcher, or Dasher's own notification intent the card carried). */
    static final String LAUNCH_CARD = "card";
    /** Dasher's launcher after a card's own-intent-first start brought nothing of Dasher's up. */
    static final String LAUNCH_CARD_FALLBACK = "card fallback";
    /** A peek's start of Dasher's launcher. */
    static final String LAUNCH_PEEK = "peek";
    /** Dasher's own notification tap, sent by the screen reader (after a peek's or a card's launch, or on screen). */
    static final String LAUNCH_OWN_TAP = "own tap";
    /** Dasher's gear on its Finding offers, tapped by the screen reader for an offer Dasher did not draw (0.6.14). */
    static final String LAUNCH_GEAR = "gear tap";
    /** Automate dash steps' arrival bringing Dasher back over a navigation app (0.6.87). */
    static final String LAUNCH_DASH_FLOW = "dash flow";
    /** After each start of Dasher, Android's list of windows is logged this long after it ("[launch] split + 5 s"). */
    static final long[] LAUNCH_LOOKS_MS = {5_000, 10_000};
    /**
     * Dasher named only by its launcher activity this long after a start of this app's, with no screen of Dasher's
     * recognised since: the homepage asks whether Dasher is stuck on its launch screen ({@link #launchLook}).
     */
    static final long LAUNCH_VERDICT_MS = 10_000;
    /**
     * The homepage's launch-screen line goes after this long at most, by the clock that counts the phone's deep sleep
     * ({@link SystemClock#elapsedRealtime}), so a night with the screen off never keeps it for the morning.
     */
    static final long LAUNCH_HOLD_MS = 30 * 60_000L;
    /** What a read recognised none of Dasher's screens in, for the [launch] lines. */
    private static final String UNRECOGNISED = "unrecognised";
    /** Dasher's activities described in the log at most, per connection ({@link #describeDasherActivity}). */
    private static final int DESCRIBED_CLASSES = 16;
    /** One of Dasher's activities is described again (on the describer's thread) at most this often. */
    private static final long DESCRIBE_AGAIN_MS = 60 * 60_000L;
    /** Starts of Dasher watched at once at most, each judged on its own ({@link #launches}). */
    private static final int LAUNCHES_KEPT = 8;
    /**
     * Dasher's activities are described for a report on a thread of their own, at the lowest priority: the package
     * manager's answer (Dasher's whole list of activities) never holds up the scanner, whose next read may be an offer's.
     */
    private static final java.util.concurrent.ExecutorService DESCRIBER =
            java.util.concurrent.Executors.newSingleThreadExecutor(work -> {
                Thread thread = new Thread(work, "dasher-describe");
                thread.setDaemon(true);
                thread.setPriority(Thread.MIN_PRIORITY);
                return thread;
            });
    /** Dasher's versions and activities already described ("version|class"; the describer's thread only). */
    private static final Set<String> DESCRIBED = new java.util.HashSet<>();
    /**
     * Where Dasher's activities are described instead of {@link #DESCRIBER}; null on a phone. Tests run it on the
     * calling thread (ConsentedTestApp), so no test leaves that work running into the next one, or hold it back to see
     * that nothing of it ran on the scanner.
     */
    static volatile java.util.concurrent.Executor describerForTests;

    /**
     * One start of Dasher this app made: what started it, when, Dasher's launcher activity, Dasher's window IDs known
     * before it, and what Dasher's own window changes and reads showed since. Written on the main thread (window
     * changes) and the scanner (reads); nothing of it is kept.
     */
    private static final class LaunchWatch {
        final String path;
        /** The log's source for the window-class lines: "launch" for Open Dasher's starts, else "peek". */
        final String tag;
        final long at;
        /** The full class name of Dasher's launcher activity as last resolved, or null. */
        final String launcher;
        final Set<Integer> knownBefore;
        /** A window change of Dasher's named its launcher activity. */
        volatile boolean launcherSeen;
        /** Dasher is past its launcher: one of its own other classes was named, or a read recognised its screen. */
        volatile boolean past;
        /** The last class Dasher's window changes named (short), and whether its window was new since the start. */
        volatile String lastClass;
        volatile boolean lastNew;
        /** What the last read since the start made of Dasher's screen ({@link #readWord}), or null for none. */
        volatile String lastRead;
        /** The verdict was logged for this start (scanner). */
        boolean verdict;

        LaunchWatch(String path, long at, String launcher, Set<Integer> knownBefore) {
            this.path = path;
            this.tag = LAUNCH_OPEN_DASHER.equals(path) ? "launch" : "peek";
            this.at = at;
            this.launcher = launcher;
            this.knownBefore = knownBefore;
        }
    }

    /** The newest start of Dasher this app made, watched; null before the first. */
    private volatile LaunchWatch launch;
    /**
     * Every start of Dasher this app made whose verdict may still come ({@link #LAUNCH_VERDICT_MS}), oldest first, a
     * few at most: Dasher's window changes and reads tell each of them, and each is judged on its own, so a later start
     * (Dasher's own notification tap a card's or a peek's watch sent, about 2.5 s after it) never drops an earlier one's
     * verdict. Changed under its own lock; read from any thread.
     */
    private final java.util.concurrent.CopyOnWriteArrayList<LaunchWatch> launches =
            new java.util.concurrent.CopyOnWriteArrayList<>();
    /**
     * When (elapsed real time, which counts deep sleep) Dasher was judged still on its launch screen after a start of
     * this app's, 0 for none: the homepage's launch-screen line shows while it holds ({@link #launchScreenHeldSince}).
     * Memory only.
     */
    private static final AtomicLong launchHold = new AtomicLong();
    /** The same moment by the wall clock, so a dash begun since lifts the hold. */
    private static volatile long launchHoldWall;
    /**
     * When (uptime) each of Dasher's activities was last handed to the describer ({@link #describeDasherActivity}), by
     * full class name: a sighting within {@link #DESCRIBE_AGAIN_MS} costs a map lookup, nothing more.
     */
    private final ConcurrentHashMap<String, Long> describedAt = new ConcurrentHashMap<>();

    /**
     * Main thread, for each of Dasher's window changes: within {@link #LAUNCH_WATCH_MS} of the newest start of Dasher
     * this app made (a peek's, a card's, Open Dasher's, or Dasher's own notification tap), each is
     * named in the log by its class alone, a few at most, with whether its window was new since that start: whether
     * Dasher resumed its screen or stacked its start screen on it. Within {@link #LAUNCH_VERDICT_MS} of each start
     * watched it also tells that start's watch whether Dasher showed its launcher activity or went past it; and a class
     * of Dasher's own other than its launcher lifts the launch-screen line. A framework class (a dialog, a view's pane
     * title) says neither. Never any app but Dasher, never any words; nothing asked of the package manager here (its
     * description goes to its own thread).
     */
    private void noteDasherWindow(AccessibilityEvent event, long at) {
        CharSequence named = event.getClassName();
        if (named != null && named.length() > 0) directionsWindow(named.toString(), event.getWindowId(), at);
        // "CameraReceiptVerificationActivityV2" too (0.7.37): unseen until then, so steps acted behind the camera.
        if (named != null && DASHER_ACTIVITY.matcher(shortClass(named.toString())).matches()
                && !frameworkClass(named.toString())) {
            String before = dasherFront;
            dasherFront = shortClass(named.toString());
            dasherFrontAt = at;
            if (dropOverAt >= 0 && !dasherFront.equals(before)) afterDrop("on " + dasherFront, at);
            // Your own look into the chat, left within 8 s with nothing tapped in it but its way out (0.7.20; the
            // owner: "here it just never sent"): you wrote nothing, so the message is still the app's to send.
            if (ChatControlMemory.chatWindow(before) && !ChatControlMemory.chatWindow(dasherFront) && userChatAt >= 0
                    && at - userChatAt < CHAT_LOOK_MS
                    && (userChatTapAt < userChatAt || at - userChatTapAt < CHAT_WAY_OUT_MS)) {
                userChatAt = -1;
                DiagnosticLog.log(this, "dashflow", "you looked into the chat and wrote nothing: its message still goes");
            }
            if (cameraWindow(before) && !cameraWindow(dasherFront)) {
                scanner.post(() -> stepTrailFrom(at, true));
                scanner.post(() -> cameraClosed(before));
            }
            boolean directions = dasherFront.endsWith(DIRECTIONS_ACTIVITY);
            boolean opened = directions && !directionsFront && messageSend == null;
            directionsFront = directions;
            if (opened) scanner.post(this::directionsOpened);
        }
        boolean watching = false;
        for (LaunchWatch watch : launches) {
            if (at - watch.at < LAUNCH_VERDICT_MS) watching = true;
        }
        boolean held = launchHold.get() != 0;
        if (!watching && !held) return;
        CharSequence name = event.getClassName();
        if (name == null || name.length() == 0) return;
        String full = name.toString();
        String shortName = shortClass(full);
        boolean framework = frameworkClass(full);
        int id = event.getWindowId();
        for (LaunchWatch watch : launches) {
            if (at - watch.at >= LAUNCH_VERDICT_MS) continue;
            String launcher = watch.launcher != null ? watch.launcher : DasherLaunch.launcherClass();
            // Dasher's launcher not known: no class can say Dasher is past it, nor that it is only on it.
            boolean launcherClass = launcher != null && full.equals(launcher);
            watch.lastClass = shortName;
            watch.lastNew = !realWindowId(id) || !watch.knownBefore.contains(id);
            if (launcherClass) watch.launcherSeen = true;
            else if (launcher != null && !framework) watch.past = true;
        }
        LaunchWatch newest = launch;
        if (newest != null && at - newest.at < LAUNCH_VERDICT_MS && launchWatchUntil != NEVER
                && at < launchWatchUntil && launchWindowLines < LAUNCH_WINDOW_LINES) {
            launchWindowLines++;
            boolean fresh = !realWindowId(id) || !newest.knownBefore.contains(id);
            DiagnosticLog.log(this, newest.tag, "Dasher window: " + shortName
                    + (fresh ? " (new window)" : " (known window)"));
            if (!framework) describeDasherActivity(full);
        }
        String launcher = newest != null && newest.launcher != null ? newest.launcher : DasherLaunch.launcherClass();
        boolean drawn = launcher != null && !full.equals(launcher) && !framework;
        if (held && drawn) liftLaunchHold(this, shortName, "Dasher drew");
    }

    /**
     * Main thread: one of Dasher's window changes, by its event alone, for the Directions watch ({@link
     * DirectionsWatch}): its class line while a watch is under way, each class it names described once an hour at most.
     */
    private void directionsWindow(String full, int windowId, long at) {
        boolean framework = frameworkClass(full);
        String shortName = shortClass(full);
        if (!framework) {
            // Nothing is learned from a chat the app's own tap opened (0.7.21), whatever you tapped meanwhile.
            boolean ownChat = ownChatTapAt >= 0 && at >= ownChatTapAt && at - ownChatTapAt < 5_000L;
            String learned = ownChat ? null : ChatControlMemory.INSTANCE.noteWindow(this, shortName, at);
            if (learned != null) DiagnosticLog.log(this, "messages", learned);
            // A customer's chat opened by your own tap, no send of the app's under way (0.7.5): its automatic
            // message is left to its card for a while.
            if (ChatControlMemory.chatWindow(shortName) && messageSend == null && userTapAt >= 0 && at >= userTapAt
                    && at - userTapAt < 3_000L
                    // Not one the app's own tap was opening as your touch came (0.7.17).
                    && !(ownChatTapAt >= 0 && at >= ownChatTapAt && at - ownChatTapAt < 5_000L)) {
                userChatAt = at;
            }
        }
        if (directionsWatch.watching(at)) {
            for (String line : directionsWatch.window(at, shortName, realWindowId(windowId) ? windowId : -1,
                    framework)) {
                DiagnosticLog.log(this, DirectionsWatch.SOURCE, line);
            }
            if (!framework) describeDasherActivity(full);
        }
        if (!framework) lastDasherClass = shortName;
    }

    /**
     * What Dasher shows, and what you tap, once its item verification closes and at the drop-off (0.7.36; the owner:
     * "after i pass item verification i feel like there's a tap or two that i need to manually do"): Dasher's own words
     * only ({@link NameTrail#steps}), so a later version can tell which of those taps only move its screens on. It
     * notes; it taps nothing.
     */
    private long stepTrailUntil = -1;
    private int stepTrailLines;
    private boolean stepTrailVerified;
    private String stepTrailLast = "";
    private static final long STEP_TRAIL_MS = 40_000L;
    private static final int STEP_TRAIL_LINES = 14;

    private static boolean cameraWindow(String name) {
        return name != null && (name.contains("Verification") || name.contains("CameraActivity"));
    }

    private void stepTrailFrom(long at, boolean verified) {
        if (stopped || !messageTracker.isActive() || !DashSummary.collecting(this)) return;
        if (!verified && at <= stepTrailUntil) return;
        stepTrailUntil = at + STEP_TRAIL_MS;
        stepTrailLines = 0;
        stepTrailLast = "";
        stepTrailVerified = verified;
        DashSummary.dashStep(this, verified ? "screens after item verification noted"
                : "screens at the drop-off noted", false);
    }

    /** When the last drop-off was over (0.7.72), or -1; what you tapped in the 2 minutes after it, at most 8 lines. */
    private volatile long dropOverAt = -1;
    private int afterDropLines;
    private static final long AFTER_DROP_MS = 2 * 60_000L;

    /**
     * Main thread: how you reach a finished customer's chat yourself (0.7.72; the report of 26 December 2026 showed you in
     * it, and not by what): the control's class, view id and place, and Dasher's own words only.
     */
    private void noteAfterDrop(AccessibilityEvent event, AccessibilityNodeInfo source, long at) {
        String shape;
        try {
            Rect where = new Rect();
            if (source != null) source.getBoundsInScreen(where);
            CharSequence words = event.getContentDescription();
            if (words == null && !event.getText().isEmpty()) words = event.getText().get(0);
            shape = (source == null ? "a control" : controlShape(source)) + " x" + where.left + " y" + where.top + " h"
                    + where.height() + (words == null ? "" : " \"" + NameTrail.shape(words.toString()) + "\"");
        } catch (RuntimeException gone) {
            shape = "a control";
        }
        afterDrop("you tapped " + shape, at);
    }

    private void afterDrop(String what, long at) {
        if (dropOverAt < 0 || at - dropOverAt > AFTER_DROP_MS || afterDropLines >= 8
                || !DashSummary.collecting(this)) return;
        afterDropLines++;
        DashTrace.outcome(System.currentTimeMillis(), "after the drop-off: " + what);
    }

    /** Main thread: your tap; its control's class, view id and Dasher's own words only. */
    private void noteStepTap(AccessibilityEvent event, AccessibilityNodeInfo source, long at) {
        if (!DashSummary.collecting(this)) return;
        String id = "";
        try {
            CharSequence own = source == null ? null : source.getViewIdResourceName();
            if (own != null) id = ChatControlMemory.entry(own.toString()).replaceAll("[0-9]", "#");
        } catch (RuntimeException gone) {
            id = "";
        }
        CharSequence words = event.getContentDescription();
        if (words == null && !event.getText().isEmpty()) words = event.getText().get(0);
        String tap = (id.isEmpty() ? "(no id)" : "#" + id)
                + (words == null ? "" : " \"" + NameTrail.step(words.toString()) + "\"");
        scanner.post(() -> {
            if (stopped || !messageTracker.isActive()) return;
            if (at > stepTrailUntil && messageTracker.hasLeftPickup() && !directionsFront) stepTrailFrom(at, false);
            if (at > stepTrailUntil || stepTrailLines >= STEP_TRAIL_LINES) return;
            stepTrailLines++;
            DiagnosticLog.log(this, "dashflow", stepTrailWhere() + ": you tapped " + tap);
            // Also kept with the decisions (0.7.38): the log's own lines were gone before the report was made.
            DashTrace.outcome(System.currentTimeMillis(), stepTrailWhere() + ": you tapped " + tap);
        });
    }

    private void noteStepTrail(List<String> labels, long now) {
        if (now > stepTrailUntil || stepTrailLines >= STEP_TRAIL_LINES || labels == null || labels.isEmpty()
                || !messageTracker.isActive() || offerOnScreen || CustomerMessageSender.isChatOrInboxScreen(labels)
                || chatInFront(now) || DasherScene.showsNavigation(labels) || PersonalText.hardAccountScreen(labels)) {
            return;
        }
        String shape = NameTrail.steps(labels);
        if (shape.equals(stepTrailLast)) return;
        stepTrailLast = shape;
        stepTrailLines++;
        DiagnosticLog.log(this, "dashflow", stepTrailWhere() + ", on " + (dasherFront.isEmpty() ? "?" : dasherFront)
                + ": " + shape);
    }

    /**
     * Confirm pickup after the receipt photo ({@link PickupConfirm}), by {@link CustomerMessages.Tracker#legKey}: the leg
     * whose receipt photo Dasher asked for, whose photo was taken, which offered the button before that (its being
     * offered then proves nothing of the photo), and which was tapped or given up; since when the button shows.
     */
    private String receiptAskedLeg = "";
    private String receiptTakenLeg = "";
    private String confirmEarlyLeg = "";
    private String confirmDoneLeg = "";
    private long confirmShownAt = -1;
    private static final long CONFIRM_SETTLE_MS = 700L;
    /** The app's own Confirm pickup: its leg and when, and how long the Continue behind it is looked for. */
    private String confirmTappedLeg = "";
    private long confirmTappedAt = -1;
    private static final long CONFIRM_NEXT_MS = 15_000L;

    /**
     * Your own tap that ended Dasher's item check (0.7.56), -1 for none; and, before it, when Dasher's list of pickup
     * steps was last read and whether Confirm pickup stood on it already (then its standing there proves nothing).
     */
    private long itemCheckAt = -1;
    private long stepsSeenAt = -1;
    private boolean stepsOffered;
    /** When Dasher's camera last closed at a store (0.7.62), and how long an item check's Confirm pickup is awaited. */
    private long pickupCameraAt = -1;
    /** Your own taps on an item check's Verify items and on Start pickup. */
    private long itemsOpenedAt = -1;
    private long startTapAt = -1;
    private static final long ITEMS_NEXT_MS = 30_000L;

    /** Main thread: see {@link PickupConfirm#endsItemCheck}. */
    private void noteItemCheck(AccessibilityEvent event, AccessibilityNodeInfo source, long at) {
        String id;
        try {
            id = source == null ? null : source.getViewIdResourceName();
        } catch (RuntimeException gone) {
            id = null;
        }
        CharSequence words = event.getContentDescription();
        if (words == null && !event.getText().isEmpty()) words = event.getText().get(0);
        boolean ends = PickupConfirm.endsItemCheck(id, words);
        boolean verifies = SealBag.verifyId(id);
        boolean starts = SealBag.startsPickup(words);
        String step = id;
        boolean confirms = PickupConfirm.isLabel(words);
        scanner.post(() -> {
            // You were first (0.7.63): why the app had not tapped it by then.
            if (itemCheckAt >= 0 && confirms) {
                DashSummary.dashStep(this, "confirm pickup after your item check: yours after "
                        + (at - itemCheckAt) / 100 / 10.0 + " s; the app saw " + confirmSaw, true);
            }
            itemCheckAt = -1;
            if (starts || ends || verifies) messageTracker.noteHandover();
            if (confirms) messageTracker.notePickupConfirmed();
            // You opened this item check yourself: it stays yours.
            if (verifies) {
                sealTries.put(step, SEAL_TRIES);
                itemsOpenedAt = at;
            }
            if (starts) startTapAt = at;
            if (!ends || stopped || !messageTracker.isActive() || !DashAutomationStore.enabled(this)) return;
            boolean listed = stepsSeenAt >= 0 && at - stepsSeenAt < 15 * 60_000L;
            // Whatever the list showed before (0.7.62; the owner, 25 December 2026: "after varifying items there is a
            // superfluous 'confirm pickup' tap step"): a Confirm pickup drawn early, or a list never read, left it to you.
            // Still only behind an item check: its list was read, or you opened it.
            if (!listed && (itemsOpenedAt < 0 || at - itemsOpenedAt > 15 * 60_000L)) return;
            itemCheckAt = at;
            DashSummary.dashStep(this, "your item check ended: Confirm pickup looked for" + (!listed
                    ? ", list not read before" : stepsOffered ? ", it stood there already" : ""), false);
        });
    }

    /**
     * Automate dash steps, behind your own finished item check and no tap of yours since: the Confirm pickup Dasher then
     * offers on its list of steps, where it had not. Tapped once, on any order: the check was this one's.
     *
     * @return true when it looks again by itself soon
     */
    private boolean confirmItems(List<String> labels, long now) {
        if (itemCheckAt < 0) return false;
        long confirmFrom = itemCheckAt;
        boolean onward = false;
        if (labels != null) for (String label : labels) if (label != null && label.trim().equalsIgnoreCase("Directions")) onward = true;
        if (onward || now - itemCheckAt > ITEMS_NEXT_MS || userTapAt > itemCheckAt + 100L) {
            itemCheckAt = -1;
            confirmShownAt = -1;
            DashSummary.dashStep(this, "confirm pickup after your item check: not tapped, " + (onward
                    ? "Dasher was on to the customer" : now - confirmFrom <= ITEMS_NEXT_MS
                    ? "you tapped first" : "not offered in time; on " + (dasherFront.isEmpty() ? "?" : dasherFront) + ": "
                    + NameTrail.steps(labels == null ? new ArrayList<>() : labels)), false);
            return false;
        }
        AccessibilityNodeInfo control = null;
        boolean photo = pickupCameraAt >= 0 && now - pickupCameraAt < 15 * 60_000L;
        // The read may still hold the page as it was before the app's own taps (0.7.63): Dasher is asked afresh.
        if (!PickupConfirm.afterItemCheck(labels, photo) && !(photo && confirmListNow())) {
            confirmShownAt = -1;
            confirmSaw = "no such list: " + NameTrail.steps(labels == null ? new ArrayList<>() : labels);
        } else {
            confirmSaw = "it, not settled yet";
            if (confirmShownAt < 0) confirmShownAt = now;
            if (now - confirmShownAt >= CONFIRM_SETTLE_MS) {
                control = confirmControl(false);
                if (control == null) confirmSaw = "the list, its button " + pickupControlWhy;
            }
        }
        if (control != null) {
            itemCheckAt = -1;
            stepsSeenAt = -1;
            confirmShownAt = -1;
            String leg = messageTracker.legKey();
            confirmDoneLeg = leg;
            if (tapPickupMove(control, "confirm pickup after the item check", now)) {
                confirmTappedLeg = leg;
                confirmTappedAt = now;
            }
        }
        dashFlowSoon(now);
        return true;
    }

    /** What the last look for that Confirm pickup came to, in fixed words. */
    private String confirmSaw = "nothing";
    private String pickupControlWhy = "";

    /** Whether Dasher's list of pickup steps with Confirm pickup is up, asked of Dasher itself, not of the last read. */
    private boolean confirmListNow() {
        return shownNow("Pickup steps", label -> label.toString().trim().equalsIgnoreCase("pickup steps"))
                && shownNow("Confirm pick", PickupConfirm::isLabel)
                && !shownNow("Submit", SealBag::isSubmit) && !shownNow("verify", SealBag::isCant)
                && !shownNow("Continue", PickupConfirm::isContinue);
    }

    private boolean shownNow(String query, java.util.function.Predicate<CharSequence> says) {
        try {
            Look look = look();
            if (look == null || look.split || !look.dasherActive || look.dasherRoot == null) return false;
            List<AccessibilityNodeInfo> found = look.dasherRoot.findAccessibilityNodeInfosByText(query);
            if (found != null) for (AccessibilityNodeInfo node : found) {
                if (node == null || !node.refresh() || !node.isVisibleToUser()) continue;
                if ((node.getText() != null && says.test(node.getText())) || (node.getContentDescription() != null
                        && says.test(node.getContentDescription()))) return true;
            }
        } catch (RuntimeException gone) {
            return false;
        }
        return false;
    }

    /**
     * Seal bag by social contract ({@link SealBag}, 0.7.62): which of its taps was last made (0: none under way), when,
     * when it began, since when the page to act on shows, and on which item check. {@link #sealTries}: how often each
     * item check was begun, by Dasher's own id for it, in memory only; one you opened or took over counts as used up.
     */
    private int sealStep;
    private long sealAt;
    private long sealBegan;
    private SealBag.Page sealPage = SealBag.Page.OTHER;
    private long sealPageAt;
    private String sealId = "";
    private final java.util.LinkedHashMap<String, Integer> sealTries = new java.util.LinkedHashMap<>();
    private static final int SEAL_TRIES = 2;
    private static final long SEAL_SETTLE_MS = 400L;
    private static final long SEAL_PAGE_MS = 8_000L;
    /** After your tap that opened the list: long enough to see whether you go on yourself. */
    private static final long SEAL_AFTER_TAP_MS = 1_200L;
    private boolean listShown;
    private String listYoursLeg = "";
    private String sealSaidLeg = "";

    private void sealEnds(String why, boolean yours) {
        if (yours) sealTries.put(sealId, SEAL_TRIES);
        sealStep = 0;
        sealPage = SealBag.Page.OTHER;
        DashSummary.dashStep(this, "seal bag: " + why, !yours);
    }

    /**
     * Automate dash steps with its Seal bag switch on: Dasher's Verify items, Can't verify items, Bag is sealed, Submit,
     * one tap a page, each page known before its tap. It begins only on a list of pickup steps your own Start
     * pickup or photo brought up, and any tap of yours ends it.
     *
     * @return true while it is under way or about to begin: it looks again by itself soon
     */
    private boolean sealBag(List<String> labels, long now) {
        if (!DashAutomationStore.sealsBag(this) || !messageTracker.isActive()) {
            sealStep = 0;
            return false;
        }
        SealBag.Page page = SealBag.page(labels);
        if (page != sealPage) {
            sealPage = page;
            sealPageAt = now;
        }
        if (sealStep > 0) {
            if (userTapAt > sealBegan) {
                sealEnds("you took over", true);
                return false;
            }
            if (now - sealAt > SEAL_PAGE_MS) {
                sealEnds("stopped at step " + (sealStep + 1) + ", its page or button never came", false);
                DiagnosticLog.log(this, "dashflow", "seal bag stopped on: "
                        + NameTrail.steps(labels == null ? new ArrayList<>() : labels));
                return false;
            }
            SealBag.Page wanted = sealStep == 1 ? SealBag.Page.ITEMS : SealBag.Page.REASONS;
            if (page == wanted && now - Math.max(sealPageAt, sealAt) >= SEAL_SETTLE_MS) {
                AccessibilityNodeInfo control = sealStep == 1 ? pickupControl("verify", SealBag::isCant, SealBag::cantId, true)
                        : sealStep == 2 ? pickupControl("sealed", SealBag::isSealed, id -> true, false)
                        : pickupControl("Submit", SealBag::isSubmit, SealBag::submitId, true);
                if (control != null) {
                    String what = sealStep == 1 ? "seal bag 2: Can't verify items" : sealStep == 2
                            ? "seal bag 3: Bag is sealed" : "seal bag 4: Submit";
                    if (!tapPickupMove(control, what, now)) {
                        sealEnds("a tap was refused", false);
                        return false;
                    }
                    sealAt = now;
                    if (++sealStep > 3) {
                        sealStep = 0;
                        sealTries.put(sealId, SEAL_TRIES);
                        // The Confirm pickup behind it, as behind your own finished check.
                        itemCheckAt = now;
                        confirmShownAt = -1;
                    }
                }
            }
            dashFlowSoon(now);
            return true;
        }
        if (page != SealBag.Page.LIST || itemCheckAt >= 0 || messageTracker.hasLeftPickup()) return false;
        String leg = messageTracker.legKey();
        AccessibilityNodeInfo control = pickupControl("verify", SealBag::isVerify, SealBag::verifyId, true);
        if (control == null) return false;
        String id = String.valueOf(control.getViewIdResourceName());
        Integer tries = sealTries.get(id);
        if (tries != null && tries >= SEAL_TRIES) return false;
        if (!leg.equals(listYoursLeg)) {
            if (!leg.equals(sealSaidLeg)) {
                sealSaidLeg = leg;
                DashSummary.dashStep(this, "seal bag: not begun, your Start pickup was not seen", false);
            }
            return false;
        }
        if (now - sealPageAt < SEAL_SETTLE_MS || now - userTapAt < SEAL_AFTER_TAP_MS) {
            dashFlowSoon(now);
            return true;
        }
        while (sealTries.size() > 40) sealTries.remove(sealTries.keySet().iterator().next());
        sealTries.put(id, tries == null ? 1 : tries + 1);
        sealId = id;
        sealBegan = now;
        sealAt = now;
        if (!tapPickupMove(control, "seal bag 1: Verify items", now)) return false;
        sealStep = 1;
        dashFlowSoon(now);
        return true;
    }

    private boolean atPickupAlone() {
        return messageTracker.isActive() && !messageTracker.isStacked() && !messageTracker.headingToStore()
                && !messageTracker.hasLeftPickup() && DashAutomationStore.enabled(this);
    }

    /** Scanner thread: Dasher's camera closed. */
    private void cameraClosed(String window) {
        if (stopped) return;
        if (messageTracker.isActive() && !messageTracker.hasLeftPickup()) {
            pickupCameraAt = SystemClock.uptimeMillis();
            messageTracker.noteHandover();
        }
        if (!atPickupAlone()) return;
        String leg = messageTracker.legKey();
        if (window.contains("Receipt") || leg.equals(receiptAskedLeg)) receiptTakenLeg = leg;
    }

    /** Scanner thread, each read: whether Dasher asked for the receipt's photo, and offered the button before it. */
    private void notePickupConfirm(List<String> labels) {
        boolean list = PickupConfirm.stepsList(labels);
        if (list) {
            messageTracker.noteHandover();
            long at = SystemClock.uptimeMillis();
            // Your Start pickup brought the list up, or the photo you took: your sign that you have the order.
            if (!listShown && (startTapAt >= 0 && at - startTapAt < 30_000L
                    || pickupCameraAt >= 0 && at - pickupCameraAt < 30_000L)) {
                listYoursLeg = messageTracker.legKey();
            }
        }
        listShown = list;
        if (itemCheckAt < 0 && list) {
            stepsSeenAt = SystemClock.uptimeMillis();
            stepsOffered = PickupConfirm.offers(labels);
        }
        boolean asks = PickupConfirm.asksReceiptPhoto(labels);
        boolean offers = PickupConfirm.offers(labels);
        if ((!asks && !offers) || !atPickupAlone()) return;
        String leg = messageTracker.legKey();
        if (asks) receiptAskedLeg = leg;
        if (offers && !leg.equals(receiptTakenLeg) && !leg.equals(confirmEarlyLeg) && PickupConfirm.screen(labels)
                && confirmControl(false) != null) confirmEarlyLeg = leg;
    }

    /**
     * Dasher's one enabled Confirm pickup (or, {@code next}, its order screen's own main button saying Continue), or null:
     * never where its own control is off, or there are two.
     */
    private AccessibilityNodeInfo confirmControl(boolean next) {
        return next ? pickupControl("Continue", PickupConfirm::isContinue, id -> id.endsWith("primary_action_button"), false)
                : pickupControl("Confirm pick", PickupConfirm::isLabel, id -> true, false);
    }

    /** Dasher's one enabled control whose words and view id pass, or null: never where it is off, or there are two. */
    private AccessibilityNodeInfo pickupControl(String query, java.util.function.Predicate<CharSequence> says,
                                                java.util.function.Predicate<String> named, boolean skipOthers) {
        try {
            Look look = look();
            if (look == null || look.split || !look.dasherActive || look.dasherRoot == null) return null;
            AccessibilityNodeInfo only = null;
            boolean direct = false;
            pickupControlWhy = "not found";
            List<AccessibilityNodeInfo> found = look.dasherRoot.findAccessibilityNodeInfosByText(query);
            if (found == null) return null;
            for (AccessibilityNodeInfo node : found) {
                // As Dasher has it now, not as last remembered (0.7.63): a button just switched on read as off.
                if (node == null) continue;
                node.refresh();
                if (!node.isVisibleToUser()) continue;
                if (!says.test(node.getText()) && !says.test(node.getContentDescription())) continue;
                boolean its = named.test(String.valueOf(node.getViewIdResourceName()));
                AccessibilityNodeInfo control = node;
                for (int up = 0; up < 4 && control != null && !hasClickAction(control); up++) control = control.getParent();
                if (control == null || !hasClickAction(control)) {
                    pickupControlWhy = "takes no tap";
                    continue;
                }
                control.refresh();
                its |= named.test(String.valueOf(control.getViewIdResourceName()));
                // The step's title beside its button says the same words.
                if (!its && skipOthers) continue;
                // The words are the button's own: a row around the same words beside it is not the button.
                boolean own = control.equals(node);
                if (only != null && direct && !own) continue;
                if (only != null && !direct && own) only = null;
                if (!node.isEnabled() || !control.isEnabled() || !control.isVisibleToUser()) {
                    pickupControlWhy = "is off";
                    return null;
                }
                if (only != null && !only.equals(control)) {
                    pickupControlWhy = "is there twice";
                    return null;
                }
                if (!its) return null;
                direct |= own;
                only = control;
            }
            return only;
        } catch (RuntimeException gone) {
            return null;
        }
    }

    /**
     * Automate dash steps, with nothing else due: the receipt photo was taken for this order, Dasher then offers Confirm
     * pickup where it had not, and nothing else is asked. Tapped once.
     *
     * @return true when it looks again by itself soon
     */
    private boolean confirmPickup(List<String> labels, long now) {
        String leg = messageTracker.legKey();
        // The Continue Dasher shows next (0.7.51): once, and only behind the app's own Confirm pickup a moment ago.
        if (atPickupAlone() && leg.equals(confirmTappedLeg) && now - confirmTappedAt < CONFIRM_NEXT_MS) {
            if (!PickupConfirm.movesOn(labels)) {
                confirmShownAt = -1;
                dashFlowSoon(now);
                return true;
            }
            if (confirmShownAt < 0) confirmShownAt = now;
            AccessibilityNodeInfo next = now - confirmShownAt < CONFIRM_SETTLE_MS ? null : confirmControl(true);
            if (next != null) {
                confirmTappedLeg = "";
                confirmShownAt = -1;
                tapPickupMove(next, "continue after confirm pickup", now);
            }
            dashFlowSoon(now);
            return true;
        }
        if (!atPickupAlone() || !leg.equals(receiptTakenLeg) || leg.equals(confirmDoneLeg)
                || !PickupConfirm.screen(labels)) {
            confirmShownAt = -1;
            return false;
        }
        if (leg.equals(confirmEarlyLeg)) {
            confirmDoneLeg = leg;
            DashSummary.dashStep(this, "confirm pickup: yours, it was offered before the receipt photo", false);
            return false;
        }
        if (confirmShownAt < 0) confirmShownAt = now;
        AccessibilityNodeInfo control = now - confirmShownAt < CONFIRM_SETTLE_MS ? null : confirmControl(false);
        if (control == null) {
            if (now - confirmShownAt > 8_000L) return false;
            dashFlowSoon(now);
            return true;
        }
        confirmDoneLeg = leg;
        confirmShownAt = -1;
        if (tapPickupMove(control, "confirm pickup after the receipt photo", now)) {
            confirmTappedLeg = leg;
            confirmTappedAt = now;
        }
        dashFlowSoon(now);
        return true;
    }

    private boolean tapPickupMove(AccessibilityNodeInfo control, String what, long now) {
        boolean tapped = false;
        ownTaps.began(control, now);
        try {
            tapped = control.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        } catch (RuntimeException refused) {
            tapped = false;
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), tapped);
        }
        DiagnosticLog.log(this, "dashflow", what + ": " + (tapped ? "tapped" : "the tap was refused"));
        DashSummary.dashStep(this, what + ": " + (tapped ? "tapped" : "refused"), !tapped);
        if (tapped && what.startsWith("confirm pickup")) messageTracker.notePickupConfirmed();
        return tapped;
    }

    /** The app's taps on the note after Arrived at store, for this leg, and since when it shows (0.7.63). */
    private String gotItLeg = "";
    private int gotIts;
    private long gotItSince = -1;
    private static final long GOT_IT_SETTLE_MS = 500L;
    private final Runnable gotItTick = () -> {
        if (!stopped && messageSend == null) scanNow(SystemClock.uptimeMillis(), "note after Arrived at store");
    };

    /**
     * Dasher's note over its at-store screen after Arrived at store ({@link ArrivedSheet}), closed by its Got it: twice a
     * pickup at most, never while an offer or a question is up, or within a second of your own tap.
     *
     * @return true while the note is up and being closed
     */
    private boolean closeArrivedNote(List<String> labels, long now) {
        if (arrivedTapAt < 0 || now - arrivedTapAt > 90_000L || !messageTracker.isActive() || !dashFlowReady()
                || messageTracker.hasLeftPickup() || !ArrivedSheet.shows(labels) || offerOnScreen || readShowsQuestion
                || decliningOffer != null || !phoneReadable()) {
            gotItSince = -1;
            return false;
        }
        String leg = messageTracker.legKey();
        if (!leg.equals(gotItLeg)) {
            gotItLeg = leg;
            gotIts = 0;
        }
        if (gotIts >= 2) return false;
        if (gotItSince < 0) gotItSince = now;
        // Its button is not to be had: every other step goes on as if the note were not there.
        if (now - gotItSince > 5_000L) {
            gotIts = 2;
            DashSummary.dashStep(this, "note after Arrived at store: left, its Got it " + pickupControlWhy, true);
            return false;
        }
        long wait = Math.max(gotItSince + GOT_IT_SETTLE_MS, userTapAt < 0 ? 0 : userTapAt + 1_000L) - now;
        AccessibilityNodeInfo control = wait > 0 ? null : pickupControl("Got it", ArrivedSheet::isGotIt, id -> true, false);
        if (control != null) {
            gotIts++;
            gotItSince = -1;
            tapPickupMove(control, "note after Arrived at store: Got it", now);
        }
        if (messageSend == null) {
            scanner.removeCallbacks(gotItTick);
            scanner.postDelayed(gotItTick, Math.max(150L, wait));
        }
        return true;
    }

    private String stepTrailWhere() {
        return stepTrailVerified ? "after item verification" : "at the drop-off";
    }

    /** Your tap before the store, Dasher naming no customer: what it was on, and until when its screens are noted. */
    private String trailTap = "";
    private long trailUntil = -1;
    private String trailLast = "";
    private int trailLines;
    private boolean trailNamed;
    private String trailLeg = "";
    private int trailTaps;
    static final long TRAIL_MS = 12_000L;

    /** Whether your tap was on Dasher's Arrived at store, by the words Android tells of it (kept nowhere). */
    private static boolean tappedArrived(AccessibilityEvent event) {
        List<String> words = new ArrayList<>();
        if (event.getContentDescription() != null) words.add(event.getContentDescription().toString());
        for (CharSequence word : event.getText()) if (word != null) words.add(word.toString());
        return CustomerMessages.showsArriveControl(words);
    }

    /** Main thread: see {@link NameTrail}; the control's class, view id and Dasher's own words only. */
    private void armNameTrail(AccessibilityEvent event, AccessibilityNodeInfo source, long at) {
        if (!DashSummary.collecting(this)) return;
        String id = "";
        try {
            CharSequence own = source == null ? null : source.getViewIdResourceName();
            if (own != null) id = ChatControlMemory.entry(own.toString()).replaceAll("[0-9]", "#");
        } catch (RuntimeException gone) {
            id = "";
        }
        CharSequence kind = event.getClassName();
        CharSequence words = event.getContentDescription();
        if (words == null && !event.getText().isEmpty()) words = event.getText().get(0);
        String tap = (kind == null ? "a control" : kind.toString().substring(kind.toString().lastIndexOf('.') + 1))
                + (id.isEmpty() ? " (no id)" : "#" + id)
                + (words == null ? "" : " \"" + NameTrail.shape(words.toString()) + "\"");
        scanner.post(() -> {
            if (stopped || !messageTracker.isActive() || !messageTracker.headingToStore()
                    || !messageTracker.customerFirstName().isEmpty()) return;
            String leg = messageTracker.legKey();
            if (!leg.equals(trailLeg)) {
                trailLeg = leg;
                trailTaps = 0;
            }
            if (++trailTaps > 6) return;
            trailTap = tap;
            trailUntil = at + TRAIL_MS;
            trailLast = "";
            trailLines = 0;
            trailNamed = false;
            DiagnosticLog.log(this, "dashflow", "before the store, no customer named: you tapped " + tap);
        });
    }

    /** Scanner thread: a Dasher screen read, noted by its shape while {@link #armNameTrail} has it watched. */
    private void noteNameTrail(List<String> labels, long now) {
        if (trailUntil < 0) return;
        if (now > trailUntil || trailLines >= 5 || !messageTracker.isActive()) {
            trailUntil = -1;
            return;
        }
        if (labels == null || labels.isEmpty() || offerOnScreen || CustomerMessageSender.isChatOrInboxScreen(labels)
                || chatInFront(now)) return;
        String shape = PersonalText.hardAccountScreen(labels) ? "an account screen" : NameTrail.shape(labels);
        if (shape.equals(trailLast)) return;
        trailLast = shape;
        trailLines++;
        boolean named = !CustomerMessages.customerNamesOn(labels).isEmpty();
        DiagnosticLog.log(this, "dashflow", "after that tap, on " + (dasherFront.isEmpty() ? "?" : dasherFront)
                + ", customer named: " + (named ? "yes" : "no") + ": " + shape);
        if (trailLines == 1 || (named && !trailNamed)) {
            DashSummary.dashStep(this, named ? "a screen you opened before the store names the customer"
                    : "a screen you opened before the store", false);
        }
        trailNamed |= named;
    }

    /**
     * Main thread: the user's click on Dasher. On its "Directions" (the event's own words; no node is read), or on
     * anything of Dasher's during a delivery, the Directions watch begins (once a minute at most), and Android's list of
     * windows is logged {@link DirectionsWatch#LOOKS_MS} after it. Diagnostics only (0.6.11).
     */
    private void armDirectionsWatch(AccessibilityEvent event, long at) {
        boolean directions = DirectionsWatch.isDirections(event.getContentDescription());
        for (CharSequence text : event.getText()) directions |= DirectionsWatch.isDirections(text);
        if (!directions && !dasherOnDelivery(this)) return;
        String line = directionsWatch.arm(at, lastDasherClass, new java.util.HashSet<>(dasherWindowIds), directions);
        if (line == null) return;
        DiagnosticLog.log(this, DirectionsWatch.SOURCE, line);
        long armed = directionsWatch.armedAt();
        for (long after : DirectionsWatch.LOOKS_MS) {
            scanner.postDelayed(() -> directionsLook(armed, after), Math.max(0, armed + after - SystemClock.uptimeMillis()));
        }
    }

    /**
     * Scanner thread: a look of the Directions watch begun at {@code armed}, {@code after} ms in: Android's list of
     * windows (nothing asked of any app) and what is in front, in fixed words; at its last, the verdict if none yet.
     */
    private void directionsLook(long armed, long after) {
        if (stopped) return;
        List<AccessibilityWindowInfo> listed;
        try {
            listed = windowSource.get();
        } catch (RuntimeException unavailable) {
            listed = null;
        }
        String windows = windowsLine(this, listed);
        String front = "unknown";
        boolean dasher = false;
        if (listed != null) {
            AccessibilityWindowInfo active = null;
            for (AccessibilityWindowInfo window : listed) if (window.isActive()) active = window;
            if (active != null) {
                if (active.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) {
                    front = "system";
                } else if (realWindowId(active.getId()) && dasherWindowIds.contains(active.getId())) {
                    dasher = true;
                } else {
                    AccessibilityNodeInfo root;
                    try {
                        root = windowRoot(active, true);
                    } catch (RuntimeException gone) {
                        root = null;
                    }
                    CharSequence name = root == null ? null : root.getPackageName();
                    String pkg = name == null ? "" : name.toString();
                    if (isDasherPackage(pkg)) dasher = true;
                    else if (pkg.equals(getPackageName())) front = AppName.NAME;
                    else if (Peek.NAVIGATION.contains(pkg)) front = "a navigation app";
                    else if (!pkg.isEmpty() && pkg.equals(homePackage())) front = "home";
                    else if (!pkg.isEmpty()) front = "another app";
                }
            }
        }
        if (dasher) {
            String shown = lastDasherClass;
            front = "Dasher" + (shown == null ? "" : " " + shown);
        }
        for (String line : directionsWatch.look(armed, after, windows, front, dasher)) {
            DiagnosticLog.log(this, DirectionsWatch.SOURCE, line);
        }
    }

    /** The phone's home screen app's package, asked once; "" when none is known. */
    private String homePackage() {
        String home = homePackage;
        if (home != null) return home;
        try {
            android.content.pm.ResolveInfo found = getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
            home = found == null || found.activityInfo == null ? "" : found.activityInfo.packageName;
        } catch (RuntimeException unknown) {
            home = "";
        }
        homePackage = home;
        return home;
    }

    private volatile String homePackage;

    /** A class name's last part: "Home" for "com.doordash.driverapp.Home". */
    private static String shortClass(String full) {
        return full == null ? "none" : full.substring(full.lastIndexOf('.') + 1);
    }

    /** Android's own classes (a dialog, a view announcing a pane): they say nothing of which screen of Dasher's is up. */
    private static boolean frameworkClass(String full) {
        return full.startsWith("android.") || full.startsWith("androidx.")
                || full.startsWith("com.google.android.material.");
    }

    /**
     * A start of Dasher this app just made, from any thread (Open Dasher, a card's tap, a peek): its
     * window changes are named in the log, Android's list of windows is logged {@link #LAUNCH_LOOKS_MS} after it, and
     * Dasher named only by its launcher {@link #LAUNCH_VERDICT_MS} after it shows the homepage's launch-screen line.
     *
     * @param path what started it ({@link #LAUNCH_OPEN_DASHER}, {@link #LAUNCH_CARD}, …)
     */
    static void launchWatch(String path) {
        OfferFilterService service = active;
        if (service == null || service.stopped) return;
        service.watchLaunch(path);
    }

    /**
     * Any thread: Dasher was just launched (or sent its own notification tap): its window changes are named again, and
     * this start is watched beside any earlier one whose verdict is still to come.
     */
    private void watchLaunch(String path) {
        long now = SystemClock.uptimeMillis();
        // Dasher's launcher activity, so its window change is told from Dasher past it: resolved once per process.
        if (DasherLaunch.launcherClass() == null) DasherLaunch.launcher(this);
        LaunchWatch watch = new LaunchWatch(path, now, DasherLaunch.launcherClass(),
                new java.util.HashSet<>(dasherWindowIds));
        synchronized (launches) {
            for (LaunchWatch old : launches) {
                if (now - old.at > LAUNCH_VERDICT_MS + 250) launches.remove(old);
            }
            while (launches.size() >= LAUNCHES_KEPT) launches.remove(0);
            launches.add(watch);
        }
        launch = watch;
        long until = now + LAUNCH_WATCH_MS;
        onMainFirst(() -> {
            launchWindowLines = 0;
            launchWatchUntil = until;
        });
        for (long after : LAUNCH_LOOKS_MS) scanner.postDelayed(() -> launchLook(watch, after), after);
    }

    /**
     * Scanner thread, {@link #LAUNCH_LOOKS_MS} after a start of Dasher: Android's list of windows (nothing asked of any
     * app), how many of Dasher's windows it lists and how many are new since the start, the last class Dasher named
     * and what the last read since the start made of its screen. At {@link #LAUNCH_VERDICT_MS}, for each start on its
     * own (a later start, such as Dasher's own notification tap after a card's, drops no earlier one's verdict, unless
     * Dasher went past its launcher for it): Dasher named only by its launcher, with no screen of its recognised, is
     * logged once as still on its launch screen, and the homepage's line asks the user ({@link
     * #launchScreenHeldSince}). Nothing is done to Dasher for it: no start, no Back, no task moved.
     */
    private void launchLook(LaunchWatch watch, long after) {
        if (stopped) return;
        List<AccessibilityWindowInfo> listed;
        try {
            listed = windowSource.get();
        } catch (RuntimeException unavailable) {
            listed = null;
        }
        if (listed == null) listed = Collections.emptyList();
        int dasher = 0;
        int fresh = 0;
        for (AccessibilityWindowInfo window : listed) {
            int id = window.getId();
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || !realWindowId(id)
                    || !dasherWindowIds.contains(id)) {
                continue;
            }
            dasher++;
            if (!watch.knownBefore.contains(id)) fresh++;
        }
        String lastClass = watch.lastClass;
        String lastRead = watch.lastRead;
        DiagnosticLog.log(this, "launch", watch.path + " + " + after / 1000 + " s: " + windowsLine(this, listed)
                + "; Dasher windows listed " + dasher + " (new " + fresh + "); last Dasher class "
                + (lastClass == null ? "none" : lastClass) + "; last read " + (lastRead == null ? "none" : lastRead));
        if (after < LAUNCH_VERDICT_MS) return;
        // Its last look: nothing more of Dasher's is told to it.
        launches.remove(watch);
        if (watch.verdict || !watch.launcherSeen || watch.past) return;
        // A newer start Dasher went past its launcher for speaks for this one too.
        LaunchWatch newest = launch;
        if (newest != null && newest != watch && newest.at > watch.at && newest.past) return;
        watch.verdict = true;
        launchHoldWall = System.currentTimeMillis();
        launchHold.set(Math.max(1, SystemClock.elapsedRealtime()));
        DiagnosticLog.log(this, "launch", "Dasher still on its launch screen " + after / 1000 + " s after "
                + watch.path + " (only " + shortClass(watch.launcher) + " named; no Dasher screen recognised)");
    }

    /**
     * After a read (scanner thread): what it recognised of Dasher's screen, for the launch watch and the launch-screen
     * line. From the read just made: no word kept, no new call into Dasher; nothing
     * at all while none of them is under way.
     *
     * @param started when the read began (uptime): only a read begun after a start speaks for it
     */
    private void noteLaunchRead(long started) {
        long now = SystemClock.uptimeMillis();
        boolean watching = false;
        for (LaunchWatch watch : launches) {
            if (now - watch.at <= LAUNCH_VERDICT_MS && started >= watch.at) watching = true;
        }
        boolean held = launchHold.get() != 0;
        if (!watching && !held) return;
        String word = readWord();
        if (word != null) {
            boolean recognised = !UNRECOGNISED.equals(word);
            for (LaunchWatch watch : launches) {
                if (now - watch.at > LAUNCH_VERDICT_MS || started < watch.at) continue;
                watch.lastRead = word;
                if (recognised) watch.past = true;
            }
            if (held && recognised) liftLaunchHold(this, word, "Dasher drew");
        }
    }

    /**
     * What the read just made recognised of Dasher's screen, in fixed words: offer, question, paused, over,
     * navigation, delivery, home, waiting, or {@link #UNRECOGNISED}; null for a read that read nothing of Dasher (a
     * skipped read, or one too big to read).
     */
    private String readWord() {
        if (readSkipped || sceneLabels == null) return null;
        if (offerOnScreen || offerEvidence) return "offer";
        if (readShowsQuestion) return "question";
        Scan primary = readPrimary;
        List<String> labels = primary != null ? withParts(primary) : sceneLabels;
        if (OfferEvidence.isPaused(labels)) return "paused";
        if (OfferEvidence.isDashOver(labels)) return "over";
        if (DasherScene.showsNavigation(labels)) return "navigation";
        if (DasherScene.showsRoute(labels) || AcceptedOfferTracker.isDeliveryScreen(labels)) return "delivery";
        if (OfferEvidence.isPreDashHome(labels)) return "home";
        if (DasherScene.showsWaiting(labels) || OfferEvidence.isIdle(labels)) return "waiting";
        return UNRECOGNISED;
    }

    /**
     * When (elapsed real time) the homepage's "Dasher stuck on its launch screen?" line began to hold, 0 while it does
     * not (any thread; the homepage asks once a second). It lifts when a read recognises a screen of Dasher's, when
     * Dasher names one of its own classes other than its launcher, when a dash begins after it, after {@link
     * #LAUNCH_HOLD_MS} (deep sleep counted), or at the user's tap on its Recent apps; each but the last is logged
     * ("[split] launch-screen line gone: …").
     */
    static long launchScreenHeldSince(Context context) {
        long at = launchHold.get();
        if (at == 0) return 0;
        long now = SystemClock.elapsedRealtime();
        if (now < at || now - at >= LAUNCH_HOLD_MS) {
            liftLaunchHold(context, null, "30 minutes");
            return 0;
        }
        long wall = launchHoldWall;
        long dash = Dashing.currentStart(context);
        if (wall != 0 && dash > wall) {
            liftLaunchHold(context, null, "a new dash");
            return 0;
        }
        return at;
    }

    /** The user tapped the launch-screen line's Recent apps (main thread): the line goes. */
    static void launchScreenAnswered() {
        launchHold.set(0);
    }

    /** For tests: Dasher judged still on its launch screen at {@code uptime} (0 for not). */
    static void holdLaunchScreen(long uptime) {
        launchHoldWall = uptime == 0 ? 0 : System.currentTimeMillis();
        launchHold.set(uptime == 0 ? 0
                : Math.max(1, SystemClock.elapsedRealtime() - (SystemClock.uptimeMillis() - uptime)));
    }

    /** For tests: no launch-screen line. */
    static void forgetLaunchScreen() {
        holdLaunchScreen(0);
    }

    /**
     * The launch-screen line lifts, once: logged as Dasher past its launch screen ({@code what}: the screen a read
     * recognised, or the class Dasher named), then why the line went.
     */
    private static void liftLaunchHold(Context context, String what, String why) {
        long at = launchHold.getAndSet(0);
        if (at == 0) return;
        if (what != null) {
            DiagnosticLog.log(context, "launch", "Dasher past its launch screen "
                    + Math.max(0, SystemClock.elapsedRealtime() - at) / 1000 + " s after the verdict (" + what + ")");
        }
        DiagnosticLog.log(context, "launch", "launch-screen line gone: " + why);
    }

    /**
     * Any thread: how one of Dasher's activities starts (its launcher, or one a launch watch named), from Dasher's own
     * manifest as Android reports it, for a report, on the describer's own thread ({@link #DESCRIBER}): never on the
     * scanner, whose next read may be an offer's, and never asked of Dasher. Here only a map lookup: an activity handed
     * over within {@link #DESCRIBE_AGAIN_MS} (a few at most per connection) costs nothing more. There the package
     * manager is asked once, and its line logged once per Dasher version (the launcher's as a state: logged again only
     * when it changes).
     */
    private void describeDasherActivity(String className) {
        describeDasherActivity(className, className != null && className.equals(DasherLaunch.launcherClass()));
    }

    /**
     * {@link #describeDasherActivity(String)} for an activity known to be (or not to be) Dasher's launcher: at a peek's
     * start, and when a launch watch names it.
     */
    private void describeDasherActivity(String className, boolean launcher) {
        if (className == null || className.isEmpty()) return;
        long now = SystemClock.uptimeMillis();
        Long last = describedAt.get(className);
        if (last != null && now >= last && now - last < DESCRIBE_AGAIN_MS) return;
        if (last == null && describedAt.size() >= DESCRIBED_CLASSES) return;
        describedAt.put(className, now);
        Context context = getApplicationContext();
        java.util.concurrent.Executor describer = describerForTests;
        try {
            (describer != null ? describer : DESCRIBER).execute(() -> describeNow(context, className, launcher));
        } catch (RuntimeException refused) {
            // Only a report's detail.
        }
    }

    /** The describer's thread: one of Dasher's activities described, once per Dasher version. */
    @SuppressWarnings("deprecation")
    private static void describeNow(Context context, String className, boolean launcher) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(DASHER_PACKAGE,
                    PackageManager.GET_ACTIVITIES);
            if (launcher) {
                DiagnosticLog.logOnChange(context, "launch", "dasher-launcher",
                        describeActivity(info, className, "launcher"));
            } else if (DESCRIBED.add(info.versionName + "|" + className)) {
                DiagnosticLog.log(context, "launch", describeActivity(info, className, "activity"));
            }
        } catch (PackageManager.NameNotFoundException | RuntimeException unknown) {
            // Only a report's detail.
        }
    }

    /**
     * "Dasher 8.100.12 activity Home: launchMode=2 taskAffinity=same clearTaskOnLaunch=false finishOnTaskLaunch=false
     * noHistory=false excludeFromRecents=false": its task affinity is said only as the package's own ("same"),
     * another ("other") or none, never by name.
     */
    private static String describeActivity(PackageInfo info, String className, String word) {
        String head = "Dasher " + info.versionName + " " + word + " " + shortClass(className);
        ActivityInfo found = null;
        if (info.activities != null) {
            for (ActivityInfo activity : info.activities) {
                if (className.equals(activity.name)) found = activity;
            }
        }
        if (found == null) return head + " (not listed)";
        String own = info.applicationInfo != null && info.applicationInfo.taskAffinity != null
                ? info.applicationInfo.taskAffinity : info.packageName;
        String affinity = found.taskAffinity == null || found.taskAffinity.isEmpty() ? "none"
                : found.taskAffinity.equals(own) ? "same" : "other";
        return head + ": launchMode=" + found.launchMode + " taskAffinity=" + affinity
                + " clearTaskOnLaunch=" + ((found.flags & ActivityInfo.FLAG_CLEAR_TASK_ON_LAUNCH) != 0)
                + " finishOnTaskLaunch=" + ((found.flags & ActivityInfo.FLAG_FINISH_ON_TASK_LAUNCH) != 0)
                + " noHistory=" + ((found.flags & ActivityInfo.FLAG_NO_HISTORY) != 0)
                + " excludeFromRecents=" + ((found.flags & ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS) != 0)
                // 0.6.11, for the Directions watch: a minimum height above Dasher's half would explain a page that
                // can't stay in a split.
                + " documentLaunchMode=" + found.documentLaunchMode + " screenOrientation=" + found.screenOrientation
                + " allowTaskReparenting=" + ((found.flags & ActivityInfo.FLAG_ALLOW_TASK_REPARENTING) != 0)
                + " alwaysRetainTaskState=" + ((found.flags & ActivityInfo.FLAG_ALWAYS_RETAIN_TASK_STATE) != 0)
                + (found.windowLayout == null ? "" : " windowLayout=minWidth " + found.windowLayout.minWidth
                        + " minHeight " + found.windowLayout.minHeight + " gravity " + found.windowLayout.gravity);
    }

    /** Our touch watch, tab and guide never change which Dasher screen is being read. */
    private boolean ownOverlayChange(AccessibilityEvent event) {
        int id = event.getWindowId();
        if (realWindowId(id) && overlayWindows.contains(id)) return true;
        try {
            List<AccessibilityWindowInfo> windows = windowSource.get();
            if (windows != null) for (AccessibilityWindowInfo window : windows) {
                if (window.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY && realWindowId(window.getId())
                        && (isOwnWindow(window.getId()) || (window.getId() == id
                        && getPackageName().contentEquals(nonNull(event.getPackageName()))))) {
                    if (overlayWindows.size() >= MAX_OWN_WINDOWS) overlayWindows.clear();
                    overlayWindows.add(window.getId());
                    if (window.getId() == id) return true;
                }
            }
        } catch (RuntimeException ignored) { /* An unknown change still gets a read. */ }
        return false;
    }

    /**
     * Queues the scanner's hand-off of Dasher's events: once for any number of them (it reads the newest screen
     * anyway), at the back of its queue, or at the front when {@code urgent} (moved there if it was queued behind).
     */
    private void handOff(boolean urgent, long at) {
        while (true) {
            int state = queued.get();
            if (state == QUEUED_FRONT || (state == QUEUED_BACK && !urgent)) return;
            if (!queued.compareAndSet(state, urgent ? QUEUED_FRONT : QUEUED_BACK)) continue;
            if (state == QUEUED_NONE) eventsQueuedAt = at;
            if (urgent) {
                scanner.removeCallbacks(queuedEvents);
                scanner.postAtFrontOfQueue(queuedEvents);
            } else {
                scanner.post(queuedEvents);
            }
            return;
        }
    }

    @Override public void onInterrupt() {
        autoAcceptActions.incrementAndGet();
        errorAttempt = null; // Revoke Back immediately, even while the scanner is inside a slow read.
        if (screenAwake != null) screenAwake.stop();
        onScanner(() -> {
            stopWaitEstimate();
            cancelAutoAccept(true, "service_interrupted");
            scanner.removeCallbacks(recheck);
            recheckPending = false;
            endAuthority("accessibility interrupted", true);
            acceptedTracker.reset();
            scanner.removeCallbacks(aftermathTick);
            scanner.removeCallbacks(acceptanceObservation);
            acceptanceObservationEligible = false;
            syncAutomation();
            status("Accessibility interrupted; waiting for a new readable offer.");
        });
    }

    @Override public boolean onUnbind(Intent intent) {
        ReadingStopped.unbound(this);
        stop();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        stop();
        super.onDestroy();
    }

    /** For tests: no touch on Offer Filter's own screen, no delivery screen seen, and no launch-screen line. */
    static void forgetScreenState() {
        ownScreenTouchAt = NEVER;
        deliveryScreenAt = 0;
        forgetLaunchScreen();
    }

    /** For tests: the filter tab over Dasher. */
    DasherOverlay overlay() {
        return overlay;
    }

    /** For tests: the looper reads run on. */
    Looper scanLooper() {
        return scanner.getLooper();
    }

    /** On the main thread: the screen turning off and on, and the unlock, from here. */
    private void watchScreenState() {
        if (screenStateWatched) return;
        IntentFilter turns = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        turns.addAction(Intent.ACTION_SCREEN_ON);
        turns.addAction(Intent.ACTION_USER_PRESENT);
        try {
            registerReceiver(screenState, turns, Context.RECEIVER_NOT_EXPORTED);
            screenStateWatched = true;
        } catch (RuntimeException refused) {
            DiagnosticLog.log(this, "accessibility", "screen on/off not watched: " + refused.getClass().getSimpleName());
        }
    }

    /** On the main thread: everything of ours leaves the screen, the sound comes back, and the scanner ends. */
    private void stop() {
        stopWaitEstimate();
        boolean first = !stopped;
        stopped = true;
        listenForFixes(false);
        main.removeCallbacks(scannerRestart);
        if (screenAwake != null) screenAwake.stop();
        if (active == this) {
            active = null;
            // No commit of Autopilot's is asked of a stopped screen reader (Autopilot then waits for the next one); its
            // tick and any commit queued go with the scanner's callbacks below.
            AutopilotRuntime.setCommitRequester(null);
        }
        if (screenStateWatched) {
            screenStateWatched = false;
            try {
                unregisterReceiver(screenState);
            } catch (RuntimeException alreadyGone) {
                // Gone with the service.
            }
        }
        if (overlay != null) overlay.hide();
        if (touchWatch != null) touchWatch.stop();
        if (helloCover != null) helloCover.hide();
        messageSendWatched = false;
        messageSend = null;
        messagePrompt = null;
        heldSend = null;
        heldDirections = null;
        heldAutomatic = false;
        heldWatched = false;
        messageTracker.clear();
        deliveryLocation.clear();
        if (cameraWatch != null) {
            try {
                getSystemService(CameraManager.class).unregisterAvailabilityCallback(cameraWatch);
            } catch (RuntimeException alreadyGone) {
                // Gone with the service.
            }
            cameraWatch = null;
        }
        main.removeCallbacks(judgeTouches);
        heldTouches.clear();
        touchesHeld = 0;
        watchState = WATCH_DOWN;
        // Put back at once, whatever the scanner is doing; it puts back again as it finishes, and turns nothing down
        // again (the silencer checks the stop under its lock).
        OfferSilencer.restore(this);
        if (!first || scanner == null) return;
        scanner.removeCallbacksAndMessages(null);
        onScanner(() -> {
            noteAutoAcceptNotSent("service_stopped");
            endAuthority("service stopped", true);
            acceptedTracker.reset();
            peekOver("ended because screen reading stopped", Peek.Outcome.INTERRUPTED);
            lockedPost = null;
            cardOpen = null;
            onScreenWait = null;
            forgetGear();
            laterVisiblePost = null;
            ownFirstTag = null;
            unlockRetryUntil = NEVER;
            forgetBackCheck();
            forgetBackToMap("screen reading stopped");
            syncAutomation();
        });
        if (scannerThread != null) scannerThread.quitSafely();
    }

    private boolean onScannerThread() {
        return Looper.myLooper() == scanner.getLooper();
    }

    /** Runs on the scanner thread: at once when already there, else queued in order. */
    private void onScanner(Runnable work) {
        if (onScannerThread()) {
            try { work.run(); } catch (RuntimeException error) { scannerFailed(error); }
        }
        else scanner.post(work);
    }

    /** Fail closed if a callback outside the normal read guard throws; the looper remains alive for a reconnect. */
    private void scannerFailed(RuntimeException error) {
        if (scannerFaulted) return;
        scannerFaulted = true;
        stopWaitEstimate();
        OfferSnapshot waitingAccept = autoAccept.candidate();
        try { noteAutoAcceptNotSent("scanner_fault"); }
        catch (RuntimeException unavailable) { /* Diagnostics must not prevent fail-closed cleanup. */ }
        autoAcceptWatched = false;
        autoAccept.block(SystemClock.uptimeMillis());
        watchState = WATCH_DOWN;
        touchWatchOn = false;
        watchReadyAt = 0;
        if (waitingAccept != null) {
            try { RestartSuppression.remember(this, waitingAccept, Math.max(-1, previousCountdown)); }
            catch (RuntimeException unavailable) { /* Local authority is already gone; finish all cleanup. */ }
        }
        errorAttempt = null;
        declineError.end();
        scanner.removeCallbacksAndMessages(null);
        queued.set(QUEUED_NONE);
        clicks.clear();
        declineState.reset();
        episode.end();
        acceptedTracker.reset();
        heldConfirmation = null;
        decliningOffer = null;
        declinedOfferShowing = false;
        busyPublished = false;
        peekWatched = false;
        recheckPending = false;
        watchPending = false;
        quietScanPending = false;
        confirmRetryPending = false;
        confirmPollPending = false;
        confirmPollUntil = NEVER;
        peekReturning = false;
        lockedPost = null;
        cardOpen = null;
        onScreenWait = null;
        forgetGear();
        laterVisiblePost = null;
        ownFirstTag = null;
        unlockRetryUntil = NEVER;
        backToMap = null;
        try {
            peek.end(Peek.Outcome.INTERRUPTED, false, Peek.now(), 0);
            peek.forgetFront();
        } catch (RuntimeException ignored) { }
        peekPhase = Peek.Phase.NONE;
        screen = Screen.NOT_SHOWN;
        try { ScannerFailure.remember(this, error); } catch (RuntimeException ignored) { /* Still stop every tap. */ }
        try { DiagnosticLog.log(this, "accessibility", "scanner stopped: " + error.getClass().getSimpleName()); }
        catch (RuntimeException ignored) { /* Failure reporting cannot restart automation. */ }
        // 0.6.18 (Q6): one automatic restart about 5 s later; a second fault in the same dash stays off. Either way a
        // notification stays up while reading is off, until it resumes.
        long dash;
        try { dash = Math.max(0, Dashing.currentStart(this)); } catch (RuntimeException unknown) { dash = 0; }
        boolean restart = scannerRestartedDash != dash;
        if (restart) scannerRestartedDash = dash;
        try {
            DiagnosticLog.log(this, "accessibility", restart
                    ? "screen reading restarts in " + SCANNER_RESTART_MS / 1000 + " s (once a dash)"
                    : "screen reading stays off: a second fault this dash; turn screen reading off and on to reconnect");
        } catch (RuntimeException ignored) { }
        main.removeCallbacks(scannerRestart);
        if (restart) main.postDelayed(scannerRestart, SCANNER_RESTART_MS);
        try { silencer.stop(); } catch (RuntimeException ignored) { /* Restore again on main. */ }
        onMain(() -> {
            try { OfferSilencer.restore(this); } catch (RuntimeException ignored) { }
            try { if (screenAwake != null) screenAwake.stop(); } catch (RuntimeException ignored) { }
            try { if (touchWatch != null) touchWatch.stop(); } catch (RuntimeException ignored) { }
            try { if (overlay != null) overlay.hide(); } catch (RuntimeException ignored) { }
            try {
                FilterStore.setLastStatus(this, "Screen reading stopped after an error. Turn screen reading off and on to reconnect.");
                Toast.makeText(this, "Screen reading stopped; reconnect it in " + AppName.NAME, Toast.LENGTH_LONG).show();
            } catch (RuntimeException ignored) { }
            try { ReadingStopped.faulted(this); } catch (RuntimeException ignored) { }
        });
    }

    /**
     * The one restart after a fault (0.6.18, Q6): reading resumes as a connection would begin it, the notification
     * goes, and the log says so. Nothing when the reader stopped meanwhile or a new connection already took over.
     */
    private void restartAfterFault() {
        if (stopped || !scannerFaulted || active != this) return;
        scannerFaulted = false;
        try { ReadingStopped.cancelFault(this); } catch (RuntimeException ignored) { }
        // The marker is answered here, as a reconnect would answer it (its kind only, never a message).
        String kind = "";
        try { kind = ScannerFailure.take(this); } catch (RuntimeException ignored) { }
        DiagnosticLog.log(this, "accessibility", "screen reading restarted after a fault"
                + (kind.isEmpty() ? "" : " (" + kind + ")"));
        FilterStore.setLastStatus(this, "Screen reading restarted after an error.");
        if (screenAwake != null) screenAwake.start();
        scanner.removeCallbacks(autopilotTick);
        scanner.postDelayed(autopilotTick, Autopilot.TICK_MS);
        onScanner(() -> {
            if (stopped || scannerFaulted || !Consent.accepted(this)) return;
            lookSafely();
            watchWindows();
        });
    }

    /** Power/keyguard metadata only; no windows or app roots while the display is off or locked. */
    private boolean phoneReadable() {
        try {
            PowerManager power = getSystemService(PowerManager.class);
            KeyguardManager keyguard = getSystemService(KeyguardManager.class);
            return (power == null || power.isInteractive()) && (keyguard == null || !keyguard.isKeyguardLocked());
        } catch (RuntimeException unavailable) { return false; }
    }

    private void suspendScreenReading() {
        stopWaitEstimate();
        cancelAutoAccept(true, "screen_off_or_locked");
        forgetBackToMap("the phone locked or the screen went off");
        long now = SystemClock.uptimeMillis();
        if (declineState.hasPendingConfirmation(now) || episode.active(now)) {
            handBack(HandBack.SCREEN_OFF, "screen off or locked", now);
        }
        // A decline's wait starts again once the phone is back (the user was not looking), unless it is theirs.
        endDeclineWait(!declineWaitYours);
        scanner.removeCallbacks(windowWatch);
        watchPending = false;
        scanner.removeCallbacks(recheck);
        recheckPending = false;
        scanner.removeCallbacks(quietScan);
        quietScanPending = false;
        scanner.removeCallbacks(confirmRetry);
        confirmRetryPending = false;
        scanner.removeCallbacks(watchHoldOver);
        scanner.removeCallbacks(episodeCheck);
        scanner.removeCallbacks(aftermathTick);
        scanner.removeCallbacks(acceptanceObservation);
        acceptanceObservationEligible = false;
        heldConfirmation = null;
        endAuthority("screen off", true);
        episode.end();
        endConfirmationPoll(SystemClock.uptimeMillis());
        // A peek is held (memory only) for an unlock in time; one still arming is no peek, its post kept for it.
        peekSuspend();
        cardOpen = null;
        onScreenWait = null;
        forgetGear();
        laterVisiblePost = null;
        scanner.removeCallbacks(forgetLaterVisiblePost);
        scanner.removeCallbacks(onScreenCheck);
        ownFirstTag = null;
        scanner.removeCallbacks(ownFirstCheck);
        holdForScreenOff(SystemClock.uptimeMillis());
        screen = Screen.NOT_SHOWN;
        syncAutomation();
        syncOverlay();
    }

    /** Runs on the main thread: at once when already there, else queued in order. */
    private void onMain(Runnable work) {
        if (Looper.myLooper() == Looper.getMainLooper()) work.run();
        else main.post(work);
    }

    /** Runs on the main thread: at once when already there, else ahead of everything queued there. */
    private void onMainFirst(Runnable work) {
        if (Looper.myLooper() == Looper.getMainLooper()) work.run();
        else main.postAtFrontOfQueue(work);
    }

    // ---- Scheduling (scanner thread) ----

    /**
     * Dasher's events, handed over as one: the clicks among them, then one read. A click while an offer or
     * confirmation is up or a decline is under way is named at once by what its event says and by the last offer
     * read's controls (no reading around it); any other click is read around after the read. The read is at once,
     * except a content change while nothing is up (or an unchanged decided offer is) that comes within
     * {@link #QUIET_SCAN_GAP_MS} of the last such read: it waits for one read at the end of that gap, which takes in
     * every change until then. That gap is the only wait before a read that can find a readable offer, with one
     * exception the owner chose: during a delivery, a change after a read that showed nothing of an offer waits for one
     * read a second. After such a read, and after a read of a screen too big to read in full that showed nothing of an
     * offer, a content change and a click are read on the read budget instead ({@link #eventBudgeted}); with no rule
     * set, nothing is read at all ({@link #notReading}).
     *
     * @param change whether a window change is among them
     * @param hint whether their own words showed a sign of an offer, or one came from a new window of Dasher's: read
     *     at once, as always
     */
    private void onEvents(boolean change, List<Click> taken, long at, boolean hint) {
        if (stopped) return;
        long now = SystemClock.uptimeMillis();
        if (readsNothing(this)) {
            lateClicks.clear();
            notReading(now, change);
            return;
        }
        readingAgain();
        for (Click click : taken) {
            if (busy(now)) observeClick(click, false);
            else lateClicks.addLast(new LateClick(click));
        }
        boolean content = !change && taken.isEmpty();
        if (!change && !hint && eventBudgeted(now)) {
            budgetedRead(at, content ? "content" : "click");
            return;
        }
        if (content && !hint && quiet(now)) {
            long due = quietReadEndAt + QUIET_SCAN_GAP_MS;
            if (quietScanPending && quietScanDue <= due) return;
            if (now < due) {
                deferRead(at, due);
                return;
            }
            // The first change after a quiet spell: read at once, an offer drawn by it included.
            quietRead(at, "content");
            return;
        }
        scanNow(at, change ? "change" : !taken.isEmpty() ? "click" : "content");
        readLateClicks();
    }

    /**
     * A read on the quiet gap's cadence (nothing up, or an unchanged decided offer): at once, as always, but Dasher's
     * UI thread may break off the prefetch of its nodes ({@link #ROOT_ROUTINE}).
     */
    private void quietRead(long at, String trigger) {
        routineRead = true;
        try {
            scanNow(at, trigger);
        } finally {
            routineRead = false;
        }
        quietReadEndAt = lastScanEndAt;
    }

    /**
     * A content change or a click after a read that showed nothing of an offer, of a screen too big to read or during a
     * delivery ({@link #eventBudgeted}): read now when the read budget allows ({@link #eventDue}; for a screen too big to
     * read, {@link ReadBudget}: four reads a second, one a second during a delivery, a quarter of Dasher's time at most,
     * none while Dasher is slow to answer; for a delivery screen read in full, one a second), else once it does, one
     * read for every change until then.
     */
    private void budgetedRead(long at, String trigger) {
        long now = SystemClock.uptimeMillis();
        long due = eventDue();
        if (now < due) {
            if (!quietScanPending || quietScanDue > due) deferRead(at, due);
            return;
        }
        budgetedReadNow(at, trigger);
    }

    /** A budgeted read, now: it takes its token, and its root comes without uninterruptible prefetch. */
    private void budgetedReadNow(long at, String trigger) {
        long now = SystemClock.uptimeMillis();
        budget.take(now, calmReads(now));
        routineRead = true;
        try {
            scanNow(at, trigger);
        } finally {
            routineRead = false;
        }
        quietReadEndAt = lastScanEndAt;
        readLateClicks();
    }

    /** One read owed at {@code due} (uptime) for every change until then: an earlier due replaces a later one. */
    private void deferRead(long at, long due) {
        if (quietScanPending) {
            scanner.removeCallbacks(quietScan);
        } else {
            quietScanEventAt = at;
        }
        quietScanPending = true;
        quietScanDue = due;
        scanner.postAtTime(quietScan, due);
    }

    /**
     * Whether a timer's read (settling) waits on the read budget: the last read showed nothing of an offer (figures the
     * screen explains itself aside, {@link #schedulingEvidence}), no decline of the app's is under way or awaiting its
     * question, no automatic acceptance or decline-error recovery is waiting, no peek is under way, and no offer's
     * notification asked for a fresh read in the last {@link #HOT_MS}.
     */
    private boolean timerBudgeted(long now) {
        return !readEvidence && !quietTakenOver && now >= freshUntil && !declineUnderWay(now)
                && !autoAcceptWatched && !declineError.pending() && !polling(now) && !peek.active();
    }

    /**
     * Whether Dasher's next content change or click is read on the read budget: as {@link #timerBudgeted}, and either
     * the last read was of a screen too big to read in full ({@link #tooBigToRead}), so no offer on it could be judged
     * anyway, or a delivery is under way ({@link #deliveryCalm}: the owner's decision, 6 October 2026, one read a second
     * during deliveries, {@link #eventDue}). After a read of any other screen that could be read in full, the quiet gap
     * is the only wait ({@link #quiet}).
     */
    private boolean eventBudgeted(long now) {
        return (readCut || deliveryCalm) && timerBudgeted(now);
    }

    /**
     * When a budgeted read of Dasher's events is due ({@link #eventBudgeted}): the whole read budget for a screen too
     * big to read; for a delivery screen read in full, one read a second and nothing more ({@link ReadBudget#calmDueAt}),
     * so an add-on drawn there by a change alone waits a second at most.
     */
    private long eventDue() {
        long quietDue = quietReadEndAt + QUIET_SCAN_GAP_MS;
        boolean calm = calmReads(SystemClock.uptimeMillis());
        if (readCut) return budget.dueAt(quietDue, calm);
        // While a step is changing: as soon as the last read's cost allows, and never later than a delivery's one a
        // second.
        return calm ? budget.calmDueAt(quietDue)
                : Math.min(budget.dueAt(quietDue, false), quietReadEndAt + ReadBudget.CALM_MS);
    }

    /** How long after your tap, an offer or a change of the order Dasher is watched closely (0.7.34). */
    private static final long STEP_WATCH_MS = 6_000L;

    /**
     * Whether a delivery's reads keep to one a second (the owner's decision of 6 October 2026): not while Automate
     * dash steps has a change to catch, but always with Dasher's directions up, which that decision was for.
     */
    private boolean calmReads(long now) {
        if (!deliveryCalm) return false;
        if (directionsFront || !dashFlowReady()) return true;
        long since = Math.max(Math.max(userTapAt, progressAt), offerSeenAt);
        return messageSend == null && (since < 0 || now - since > STEP_WATCH_MS);
    }

    /**
     * Nothing is up: the last read showed no sign of an offer or confirmation (figures the screen explains itself are
     * none, {@link #schedulingEvidence}), or an unchanged decided offer (under takeover, or left to the user), and no
     * decline or settling screen is pending.
     */
    private boolean quiet(long now) {
        return (!readEvidence || quietTakenOver || quietDecided) && !recheckPending
                && !declineState.hasPendingConfirmation(now);
    }

    /**
     * An offer or confirmation is up (the last read showed one, or any of an offer's facts or controls, less the
     * figures a screen explains itself), or a decline is under way.
     */
    private boolean busy(long now) {
        return (!quietTakenOver && readEvidence) || declineState.hasPendingConfirmation(now);
    }

    /** {@link #busy}, a user-approved customer message send is in flight, or an offer/confirmation was seen within {@link #HOT_MS}. */
    private boolean hot(long now) {
        return busy(now) || messageSend != null || now - offerSeenAt < HOT_MS;
    }

    /** Reads now, and keeps reading while the screen settles. */
    private void scanNow(long eventAt, String trigger) {
        scanner.removeCallbacks(quietScan);
        quietScanPending = false;
        scanner.removeCallbacks(recheck);
        recheckPending = false;
        recheckUntil = SystemClock.uptimeMillis() + RECHECK_WINDOW_MS;
        if (checkOffer(trigger, eventAt, MAX_SCAN_NODES)) scheduleRecheck();
        watchWindows();
    }

    /**
     * Reads again {@link #RECHECK_INTERVAL_MS} from now. Not while Dasher's question is polled for after the first
     * Decline tap: the poll reads instead, and only what changed. Once that poll is over with the question still not
     * found, a read that showed neither an offer nor a question is followed by one bounded read a second
     * ({@link #CONFIRM_QUIET_READ_MS}), in case Dasher draws the question without an event: Dasher's events and window
     * changes are still read at once, and the decline's authority and its end are as before.
     */
    private void scheduleRecheck() {
        long now = SystemClock.uptimeMillis();
        if (recheckPending || polling(now)) return;
        recheckPending = true;
        scanner.postDelayed(recheck, quietQuestionWait(now) ? CONFIRM_QUIET_READ_MS : RECHECK_INTERVAL_MS);
    }

    /**
     * Dasher's question is still awaited after its poll ended, and the last read showed neither an offer (nor any sign
     * of one, figures a screen explains itself aside) nor a question: the screen is quiet as far as the decline goes
     * (Dasher's own map, say), and is read at most once a second unless Dasher says it changed.
     */
    private boolean quietQuestionWait(long now) {
        return awaitingConfirmation(now) && !readEvidence && !offerOnScreen && !readShowsQuestion;
    }

    /** Keeps looking at the windows while Dasher is on screen: {@link #WINDOW_WATCH_MS} after the last look. */
    private void watchWindows() {
        watchWindows(SystemClock.uptimeMillis());
    }

    /** As {@link #watchWindows()}, not before {@code notBefore} (uptime). */
    private void watchWindows(long notBefore) {
        if (watchPending || stopped || scannerFaulted || !phoneReadable() || active != this || screen.area == null) return;
        watchPending = true;
        scanner.postAtTime(windowWatch, Math.max(lastLookAt + WINDOW_WATCH_MS, notBefore));
    }

    /**
     * A look at the windows, then the tab and guide placed by it: from Android's list of windows and the windows known
     * by their IDs ({@link #knownLook}), a full look ({@link #look}) only when Android lists no active application
     * window. When {@code yielding}, a full look is cut short at Dasher's next event (whose read looks anyway), and
     * then places nothing.
     */
    private void lookAndPlace(boolean yielding) {
        // With no rule set, Android's list of windows alone places the tab: nothing of Dasher's is asked, not even its
        // root.
        if (readsNothing(this)) {
            notReading(SystemClock.uptimeMillis(), true);
            return;
        }
        readingAgain();
        BooleanSupplier stop = null;
        if (yielding) {
            long events = dasherEvents.get();
            stop = () -> dasherEvents.get() != events;
        }
        // Android's list of windows and the windows known by their IDs: Dasher's root is not asked for (a call into
        // Dasher's UI thread, busy drawing its map).
        if (knownLook(SystemClock.uptimeMillis(), false, stop)) {
            syncWaitHeartbeat();
            syncOverlay();
            return;
        }
        if (stop != null && stop.getAsBoolean()) { syncWaitHeartbeat(); return; }
        try {
            if (look(stop) == null) { syncWaitHeartbeat(); return; }
        } catch (RuntimeException unreadable) {
            if (!Screen.NOT_SHOWN.equals(screen)) screen = Screen.NOT_SHOWN;
        }
        syncWaitHeartbeat();
        syncOverlay();
    }

    /**
     * Whether Android's list of windows differs from what the last look found (another app in front, the shade, a
     * dialog of Dasher's). It asks Android only, never Dasher; a list that cannot be had counts as changed.
     */
    private boolean windowsChangedSinceLastLook() {
        try {
            List<AccessibilityWindowInfo> listed = windowSource.get();
            return windowsSignature(listed == null ? Collections.<AccessibilityWindowInfo>emptyList() : listed)
                    != lastLookWindows;
        } catch (RuntimeException unreadable) {
            return true;
        }
    }

    /**
     * A fingerprint of the windows that matter to a read (apps' windows, the split divider, system surfaces), from
     * what Android listed: their kinds, IDs, layers, which is active and where they are. Offer Filter's own are left
     * out, and so are overlays (ours, the touch watch).
     */
    private long windowsSignature(List<AccessibilityWindowInfo> listed) {
        long signature = 17;
        Rect bounds = new Rect();
        for (AccessibilityWindowInfo window : listed) {
            int type = window.getType();
            if (type != AccessibilityWindowInfo.TYPE_APPLICATION && type != AccessibilityWindowInfo.TYPE_SYSTEM
                    && type != AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) {
                continue;
            }
            if (isOwnWindow(window.getId())) continue;
            window.getBoundsInScreen(bounds);
            signature = signature * 31 + java.util.Objects.hash(type, window.getId(), window.getLayer(),
                    window.isActive(), bounds.left, bounds.top, bounds.right, bounds.bottom);
        }
        return signature;
    }

    // ---- Dasher's question after the first Decline tap (scanner thread) ----

    /** A decline of ours is under way and its question has not been tapped yet. */
    private boolean awaitingConfirmation(long now) {
        return declineState.hasPendingConfirmation(now) && !declineState.confirmationTapped();
    }

    /** Whether the question is being polled for. */
    private boolean polling(long now) {
        return confirmPollUntil != NEVER && now < confirmPollUntil && awaitingConfirmation(now);
    }

    /** From a Decline tap: the question is looked for every {@link #CONFIRM_POLL_MS}, instead of a full re-read. */
    private void startConfirmationPoll(long tappedAt) {
        confirmPollUntil = tappedAt + CONFIRM_POLL_WINDOW_MS;
        scanner.removeCallbacks(recheck);
        recheckPending = false;
        schedulePoll();
    }

    private void schedulePoll() {
        if (confirmPollPending || stopped || confirmPollUntil == NEVER) return;
        confirmPollPending = true;
        long now = SystemClock.uptimeMillis();
        scanner.postAtTime(confirmPoll, Math.min(now + CONFIRM_POLL_MS, Math.max(now, confirmPollUntil)));
    }

    /** The poll is over: a decline still waiting for its question goes back to being read again every moment. */
    private void endConfirmationPoll(long now) {
        confirmPollUntil = NEVER;
        scanner.removeCallbacks(confirmPoll);
        confirmPollPending = false;
        if (awaitingConfirmation(now)) scheduleRecheck();
    }

    /** A confirmation held back for the touch watch: tapped now, its authority checked again. */
    private void tapHeldConfirmation(String why) {
        Scan held = heldConfirmation;
        if (held == null) return;
        heldConfirmation = null;
        scanner.removeCallbacks(watchHoldOver);
        readTrigger = why;
        boolean more = handleConfirmation(held, FilterStore.load(this), SystemClock.uptimeMillis());
        syncAutomation();
        if (more) scheduleRecheck();
    }

    /**
     * {@link #look}, where no read is under way to report a failure: a look that fails counts as Dasher not on screen
     * (as it did before reads had a thread of their own), so nothing of ours stays over it.
     */
    private void lookSafely() {
        if (readsNothing(this)) {
            notReading(SystemClock.uptimeMillis(), true);
            return;
        }
        try {
            look();
        } catch (RuntimeException unreadable) {
            if (!Screen.NOT_SHOWN.equals(screen)) screen = Screen.NOT_SHOWN;
        }
    }

    /**
     * The filter tab over Dasher follows Dasher on and off the screen, and into its half of a split screen. The tab
     * and guide are views, so the main thread places them; they are given a new state when it changes, and at least
     * every {@link #OVERLAY_CHECK_MS} so the tab and guide stay current.
     */
    private void syncOverlay() {
        long transition = overlayTransition.get();
        Screen seen = screen;
        Rect area = active == this ? seen.area : null;
        // While GPS directions open (dash flow automation), Dasher giving way to a navigation app is the point.
        if (messageSend != null && !messageSend.navigating && !messageSend.arriving) {
            long checkNow = SystemClock.uptimeMillis();
            if (area == null) {
                if (messageSend.dasherAbsentSince < 0) {
                    messageSend.dasherAbsentSince = checkNow;
                } else if (checkNow - messageSend.dasherAbsentSince >= CustomerMessageSender.LEFT_DASHER_GRACE_MS) {
                    if (!phoneReadable()) holdForScreenOff(checkNow);
                    else if (messageSend.tappedSend) completeMessageSend("return_left_dasher");
                    else cancelMessageSend("left_dasher", true);
                }
            } else {
                messageSend.dasherAbsentSince = -1;
            }
        }
        // Positive window metadata is enough to remove a gone overlay; showing controls requires fresh labels.
        if (area != null && overlayApprovedTransition != transition) return;
        // The slim bar over an offer takes its verdict's tint (presentation only): pass green, review amber; the tag
        // beside it, the offer's score.
        OfferRule.Result verdict = scene == DasherScene.OFFER ? offerVerdict : null;
        int score = scene == DasherScene.OFFER ? offerScore : -1;
        boolean chip = area != null && backToMapShows(seen);
        CustomerMessages.Prompt prompt = (area != null && isRouteForMessages() && messageSend == null
                && !messageCardHeldForDriving() && CustomerMessageStore.tracking(this) && Consent.accepted(this))
                ? messagePrompt : null;
        // The store Dasher's own directions head to on the way to a pickup, beside the tab (0.6.88).
        String pickupStore = area != null && scene != DasherScene.OFFER ? pickupNavStore() : "";
        // The chip and prompt card take touches only while the read that produced them began after Dasher's last event.
        OverlayState next = new OverlayState(area, area != null && seen.split, seen.oursBeside, scene, verdict, score,
                score >= 0 && offerDeclining, chip, chip ? lastReadEvents : -1,
                prompt, prompt != null ? lastReadEvents : -1, pickupStore);
        long now = SystemClock.uptimeMillis();
        if (next.equals(overlayGiven) && now - overlayGivenAt < OVERLAY_CHECK_MS) return;
        overlayGiven = next;
        overlayGivenAt = now;
        onMain(() -> {
            if (!stopped && !scannerFaulted && overlay != null && overlayTransition.get() == transition) {
                long events = dasherEvents.get();
                overlay.setPickupStore(next.pickupStore);
                overlay.sync(next.area, next.split, next.oursBeside, next.scene, next.verdict, next.score,
                        next.declining, next.backToMap, next.backToMap && next.chipEvents == events,
                        next.messagePrompt, next.messagePrompt != null && next.promptEvents == events);
            }
        });
    }

    /**
     * The store Dasher's own turn-by-turn directions head to on the way to a pickup, for the tab (0.6.88; the owner:
     * "floating tab should say restaurant name when in gps view going to restaurant"), else "": as the pickup screen
     * named it when the delivery is on its way there, else as the directions name it. Never over an offer or a
     * question.
     */
    private String pickupNavStore() {
        List<String> labels = sceneLabels;
        if (labels == null || offerOnScreen || readShowsQuestion) return "";
        String known = CustomerMessageStore.tracking(this) && messageTracker.headingToStore()
                ? messageTracker.storeName() : "";
        return CustomerMessages.pickupNavStore(labels, known);
    }

    // ---- Customer delivery lifecycle messages (opt-in, zero-LLM, user-approved per send) ----

    /**
     * Whether Dasher shows turn-by-turn navigation (0.6.85; the owner: "message situational timing needs work"): you are
     * driving, so no message card shows over it. A card due meanwhile waits for the next delivery screen, a stop.
     */
    private boolean messageCardHeldForDriving() {
        List<String> labels = sceneLabels;
        if (labels != null && (DasherScene.showsNavigation(labels)
                || CustomerMessageSender.isInAppNavScreen(labels))) {
            return true;
        }
        // Their window is in front and no delivery screen was read since (0.7.11): before they show a speed or a turn.
        return directionsFront && (dasherFrontAt > deliveryReadAt || labels == null
                || !DasherScene.showsRoute(labels));
    }

    /** The end of the class name of Dasher's turn-by-turn directions window (GoToLocationInAppNavigationActivity). */
    private static final String DIRECTIONS_ACTIVITY = "InAppNavigationActivity";
    /** Whether Dasher's last window in front was its directions, by the window's own class (0.7.11). */
    private volatile boolean directionsFront;

    /**
     * Whether a screen just read during a step is Dasher's directions: by its words, or, before they show a speed or
     * a turn, by the window in front, never on a delivery screen or a chat (0.7.11).
     */
    private boolean directionsShown(List<String> read) {
        if (CustomerMessageSender.isInAppNavScreen(read)) return true;
        return directionsFront && read != null && !DasherScene.showsRoute(read)
                && !CustomerMessageSender.isChatOrInboxScreen(read);
    }

    /**
     * Scanner thread: Dasher's directions window opened, not by the app (0.7.11; the owner: "missed the omw message
     * too": his directions to the customer were known only by their speed, once he drove, 26 s and more after they
     * opened). On a single order at the store it is the pickup, seen while he is still parked.
     */
    private void directionsOpened() {
        if (stopped || messageSend != null || !dashFlowReady() || !CustomerMessageStore.tracking(this)) return;
        long now = SystemClock.uptimeMillis();
        // Your Directions tap came before the acknowledgement (0.7.21; the owner: "i by habit am beating it to gps on
        // accept"): it is due over them while you are parked, also one that tap had stopped or that had not begun.
        messageTracker.acceptedIntoDirections(now);
        if (messageTracker.headingToStore() && messageTracker.dueOverDirections(now)) {
            if (heldAutomatic) endHeld();
            parkedForMessage(now);
            DiagnosticLog.log(this, "dashflow", "directions opened before the acknowledgement: it goes once you are "
                    + "parked, then the directions again");
            dashFlowSoon(now);
            return;
        }
        if (!messageTracker.directionsOpenedAtStore(now)) return;
        String orders = messageTracker.takeOrdersLine();
        if (orders != null) DiagnosticLog.log(this, "dashflow", orders);
        dashFlowSoon(now);
    }

    /**
     * Whether Dasher is currently on a delivery screen safe for customer lifecycle messages.
     * Allows route screens that display their own figures (e.g. "$9.30 this offer" or "12 min"), while strictly
     * excluding offers, confirmations, active declines, and financial/account screens.
     */
    private boolean isRouteForMessages() {
        if (offerOnScreen || readShowsQuestion || offerDeclining || decliningOffer != null) return false;
        if (scene == DasherScene.ROUTE) return true;
        List<String> labels = sceneLabels;
        return labels != null && DasherScene.showsRoute(labels)
                && !DasherScene.showsNewOffer(labels)
                && !DeclineConfirmation.isSurface(labels)
                && !PersonalText.hardAccountScreen(labels);
    }

    private void scheduleMessageCadence(long now) {
        // Every change of what went, was skipped or was started passes here (0.7.31).
        saveMessageLedger();
        scanner.removeCallbacks(messageCadenceTick);
        if (stopped || messageSend != null || !messageTracker.isActive()
                || !CustomerMessageStore.tracking(this) || !Consent.accepted(this)) {
            return;
        }
        long delay = messagePrompt == null
                ? messageTracker.nextTimerDelayMs(now, CustomerMessageStore.load(this))
                : -1L;
        // While a prompt is visible over Dasher and GPS is allowed, refresh relative distance every 15 s.
        if (messagePrompt != null && screen.area != null && isRouteForMessages()
                && DeliveryLocation.hasAnyPermission(this)) {
            delay = delay < 0 ? 15_000L : Math.min(delay, 15_000L);
        }
        if (delay >= 0) {
            scanner.postDelayed(messageCadenceTick, Math.max(250L, delay));
        }
    }

    static void customerMessagesConfigChanged() {
        OfferFilterService service = active;
        if (service == null) return;
        service.scanner.post(() -> {
            if (service.stopped) return;
            long now = SystemClock.uptimeMillis();
            if (!CustomerMessageStore.tracking(service)) {
                service.cancelMessageSend("disabled", false);
                service.endHeld();
                service.earlierCustomers.clear();
                MessageLedgerStore.clear(service);
                service.scanner.removeCallbacks(service.messageCadenceTick);
                service.messageTracker.clear();
                service.deliveryLocation.clear();
                service.messagePrompt = null;
            } else if (service.messageTracker.isActive()) {
                service.messageTracker.setAutomating(DashAutomationStore.enabled(service));
                service.messagePrompt = service.messageTracker.currentPrompt(now,
                        CustomerMessages.currentLocalHour(), CustomerMessageStore.load(service),
                        service.deliveryLocation.current(service));
                service.scheduleMessageCadence(now);
                service.scheduleDashFlow(now);
            }
            service.syncOverlay();
        });
    }

    static void clearCustomerMessages() {
        OfferFilterService service = active;
        if (service == null) return;
        service.scanner.post(() -> {
            if (service.stopped) return;
            service.cancelMessageSend("cleared", false);
            service.endHeld();
            service.earlierCustomers.clear();
            service.thanked.clear();
            service.dropThanks("");
            MessageLedgerStore.clear(service);
            service.namelessOffUntil = -1;
            service.scanner.removeCallbacks(service.messageCadenceTick);
            service.scanner.removeCallbacks(service.dashFlowTick);
            service.dashFlowScheduled = false;
            service.messageTracker.clear();
            service.deliveryLocation.clear();
            service.messagePrompt = null;
            service.syncOverlay();
        });
    }

    /** When an offer last showed with no delivery under way (0.7.33): what follows it begins where you are. */
    private long freshOfferAt = -1;
    /** When Arrived at store was last tapped, by you or the app. */
    private volatile long arrivedTapAt = -1;
    /** The delivery whose at-store screen was not believed, and why as last logged. */
    private long atStoreDoubtSeed = -1;
    private String atStoreDoubtLogged = "";

    /** As {@link #freshOfferAt}, -1 once that offer is declined (0.7.34). */
    private long acceptExpectedAt = -1;
    /** When the read that last found the order further along began, and where it stood. */
    private long progressAt = -1;
    private String progressSeen = "";

    private boolean freshOffer(long now) {
        return freshOfferAt >= 0 && now >= freshOfferAt && now - freshOfferAt < DashDecision.FRESH_OFFER_MS;
    }

    private String offerAddressKnown() {
        return lastOfferAddressOf.equals(lastOfferStore) ? lastOfferAddress : "";
    }

    private boolean arrivedTapped(long now) {
        return arrivedTapAt >= 0 && arrivedTapAt > freshOfferAt && now - arrivedTapAt < 3 * 60_000L;
    }

    /** How far GPS places you from the store's address, its accuracy aside; NaN when either is not known. */
    private double metersFromStore() {
        DeliveryLocation.Proximity here = deliveryLocation.current(this);
        if (here == null || !here.hasFix || !here.preciseFix || !here.pickupKnown || here.fixAgeMs > 60_000L
                || !Double.isFinite(here.metersFromPickup)) return Double.NaN;
        return Math.max(0, here.metersFromPickup - here.fixAccuracyMeters);
    }

    private String atStoreDoubt(long now) {
        return DashDecision.atStoreDoubt(arrivedTapped(now), metersFromStore(),
                freshOfferAt < 0 ? -1 : now - freshOfferAt,
                messageTracker.isActive() && atStoreDoubtSeed == messageTracker.deliverySeed());
    }

    private String atStoreProof(long now) {
        double meters = metersFromStore();
        return (arrivedTapped(now) ? "Arrived at store tapped" : "no tap on Arrived at store seen") + ", GPS "
                + (Double.isNaN(meters) ? "or the store's address not known" : Math.round(meters / 10) * 10 + " m away");
    }

    private void noteAtStoreDoubt(List<String> labels, String doubt) {
        String line = doubt + " (\"" + CustomerMessages.atStoreMarker(labels) + "\")";
        if (line.equals(atStoreDoubtLogged) && messageTracker.isActive()
                && atStoreDoubtSeed == messageTracker.deliverySeed()) return;
        atStoreDoubtLogged = line;
        DiagnosticLog.log(this, "dashflow", "an at-store screen not believed: " + line + "; "
                + atStoreProof(SystemClock.uptimeMillis()) + "; shows " + NameTrail.shape(labels));
        DashSummary.dashStep(this, "at-store screen not believed", true);
    }

    /** Since when a screen read as the at-store one while GPS placed you away from the store (0.7.14), or -1. */
    private long awayFromStoreSince = -1;
    private long awayFromStoreSeenAt = -1;
    /** How long such a screen must stand, with you not driving, before Dasher is believed over the store's pin. */
    private static final long AWAY_FROM_STORE_MS = 10_000L;

    /**
     * Whether GPS contradicts a screen that reads as Dasher's at-store one, on the way to the store (0.7.14; the
     * owner's dash of 21 December 2026: a chat the hello had left open read as the at-store screen 250 m from the
     * store, and the arrived message went to the customer): a fresh precise fix outside the store's radius. While you
     * are moving, always; parked, for {@link #AWAY_FROM_STORE_MS}, since a store's pin can be wrong. Nothing of the
     * screen is taken in then, neither the arrival nor the store's place; it is read again once that has passed.
     */
    private boolean arrivalContradicted(long now) {
        DeliveryLocation.Proximity here = deliveryLocation.current(this);
        boolean away = here != null && here.hasFix && here.preciseFix && here.pickupKnown
                && here.fixAgeMs <= DeliveryLocation.ARRIVAL_FIX_MS && Double.isFinite(here.metersFromPickup)
                && here.metersFromPickup - here.fixAccuracyMeters > 150.0;
        if (!away) {
            awayFromStoreSince = -1;
            return false;
        }
        boolean moving = !Float.isNaN(here.speedMps) && here.speedMps > 1.5f;
        if (awayFromStoreSince < 0 || now - awayFromStoreSeenAt > 60_000L) {
            awayFromStoreSince = now;
            DiagnosticLog.log(this, "dashflow", "a screen reads as at the store, but GPS places you "
                    + Math.round(here.metersFromPickup / 10) * 10 + " m from it: not taken as arrived");
            DashSummary.dashStep(this, "arrival: an at-store screen not believed, GPS away from the store", false);
        }
        awayFromStoreSeenAt = now;
        // Its time counts from when you stopped.
        if (moving) awayFromStoreSince = now;
        if (!moving && now - awayFromStoreSince >= AWAY_FROM_STORE_MS) return false;
        scanner.removeCallbacks(awayFromStoreTick);
        scanner.postDelayed(awayFromStoreTick, moving ? 5_000L : AWAY_FROM_STORE_MS + 100 - (now - awayFromStoreSince));
        return true;
    }

    private final Runnable awayFromStoreTick = () -> {
        if (!stopped && messageSend == null && messageTracker.headingToStore()) {
            scanNow(SystemClock.uptimeMillis(), "at-store check");
        }
    };

    /** Updates in-memory pickup/destination GPS anchors and derives the factually grounded customer message prompt. */
    private void updateMessagePromptFromRoute(List<String> labels, long now) {
        // Dasher's chat or Messages inbox is no delivery screen: an earlier customer's name there must never become
        // the conversation's customer (0.6.84), so nothing is read from it; the card stays as it was.
        if (CustomerMessageSender.isChatOrInboxScreen(labels) || chatInFront(now)) return;
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        String prevCustomer = messageTracker.customerFirstName();
        String nextCustomer = DasherScene.showsRoute(labels)
                ? CustomerMessages.soleCustomerFirstName(labels, config.dasherName) : "";
        // Dasher's delivery screen can come before the accept is counted: the offer's store address is known already.
        if ((!messageTracker.isActive() || messageTracker.completedDropOff()) && freshOffer(now)
                && !offerAddressKnown().isEmpty() && !deliveryLocation.isFrom(offerAddressKnown())) {
            deliveryLocation.clear();
            deliveryLocation.acceptedFrom(offerAddressKnown());
        }
        boolean atStore = CustomerMessages.isAtStoreScreen(labels);
        if (atStore && !(messageTracker.atStoreSettled() && !messageTracker.completedDropOff())) {
            String doubt = atStoreDoubt(now);
            messageTracker.doubtAtStore(!doubt.isEmpty());
            if (!doubt.isEmpty()) {
                noteAtStoreDoubt(labels, doubt);
                atStore = false;
                // Looked at again without waiting for Dasher to change: the address found, a tap, the drive done.
                scanner.removeCallbacks(awayFromStoreTick);
                scanner.postDelayed(awayFromStoreTick, 2_000L);
            } else {
                if (arrivalContradicted(now)) return;
                DiagnosticLog.log(this, "dashflow", "at the store by Dasher's screen (\""
                        + CustomerMessages.atStoreMarker(labels) + "\"), " + atStoreProof(now));
                atStoreDoubtSeed = -1;
            }
        } else {
            messageTracker.doubtAtStore(false);
        }
        boolean pickup = atStore || CustomerMessages.isPickupScreen(labels);
        boolean dropoffCtx = !pickup
                && (messageTracker.hasLeftPickup() || CustomerMessages.isActiveDropoffLeg(labels));
        if (pickup && messageTracker.completedDropOff()) {
            deliveryLocation.clear();
        } else if (!prevCustomer.isEmpty() && !nextCustomer.isEmpty() && !prevCustomer.equalsIgnoreCase(nextCustomer)) {
            deliveryLocation.clearDestination(pickup);
        }
        // Before this read pins the store by where you stand.
        String pinBefore = deliveryLocation.pickupPin();
        DeliveryLocation.Proximity prox = deliveryLocation.observe(this, labels, pickup, atStore, dropoffCtx,
                () -> scanner.post(this::refreshMessagePromptForGps));
        messageTracker.setAutomating(DashAutomationStore.enabled(this));
        boolean wasHeading = messageTracker.headingToStore();
        messageTracker.expectAccepted(acceptExpectedAt >= 0 && now - acceptExpectedAt < DashDecision.FRESH_OFFER_MS);
        messagePrompt = messageTracker.onRouteScreen(labels, now, CustomerMessages.currentLocalHour(),
                config, prox);
        String progress = messageTracker.progressKey();
        if (!progress.equals(progressSeen)) {
            progressSeen = progress;
            progressAt = readBeganAt >= 0 && readBeganAt <= now ? readBeganAt : now;
        }
        if (!atStore && CustomerMessages.isAtStoreScreen(labels)) atStoreDoubtSeed = messageTracker.deliverySeed();
        if (!dasherFront.isEmpty() && !yourOwnPage(dasherFront)) {
            deliveryActivity = dasherFront;
            // When the read began (0.7.12): a window that opened during it is newer than what it read.
            deliveryReadAt = readBeganAt >= 0 && readBeganAt <= now ? readBeganAt : now;
        }
        // At the store before the GPS arrival step ran (0.6.96): kept as a problem, with the arrival watch's lines
        // before it, in the next report.
        // Not when the app's own step tapped it just now (0.7.73).
        if (wasHeading && atStore && messageSend == null && dashFlowReady() && !messageTracker.arrivalAttempted()
                && (ownArrivedAt < 0 || now - ownArrivedAt > 30_000L)
                && !messageTracker.headingToStore()) {
            DiagnosticLog.log(this, "dashflow", "arrival by GPS had not started: store pin " + pinBefore
                    + "; last look " + (arrivalWaitLoggedAt < 0 ? "never" : (now - arrivalWaitLoggedAt) / 1000
                    + " s before: " + arrivalWaitWhy) + "; last wait: " + (gateLogged.isEmpty() ? "none" : gateLogged)
                    + "; precise location " + DeliveryLocation.hasPrecisePermission(this) + ", all the time "
                    + DeliveryLocation.hasReadyLocation(this));
            DashSummary.dashStep(this, "arrival: yours, before GPS; store pin " + pinBefore, true);
        }
        noteCustomer(now);
        notePickupLeg();
        // The delivery's orders and their phases, in fixed words, when they changed (0.7.2).
        String orders = messageTracker.takeOrdersLine();
        if (orders != null) DiagnosticLog.log(this, "dashflow", orders);
        scheduleMessageCadence(now);
        maybeAutoStep(labels, now);
        saveMessageLedger();
        // A step whose stage is still settling runs the moment it has (0.6.93), not at the next 3 s tick.
        long settle = messageTracker.nextStepInMs(now);
        if (messageSend == null && settle > 0 && dashFlowReady()) {
            scanner.removeCallbacks(dashFlowTick);
            dashFlowScheduled = true;
            scanner.postDelayed(dashFlowTick, settle + 60);
        }
    }

    /** The tracker's pickup legs as last logged: a stacked delivery's next pickup is logged once (0.6.88). */
    private int loggedPickupLeg;

    private void saveMessageLedger() {
        if (stopped || !messageTracker.isActive() || !CustomerMessageStore.tracking(this)
                || !Consent.accepted(this)) return;
        MessageLedgerStore.save(this, messageTracker.save());
    }

    private void notePickupLeg() {
        int leg = messageTracker.pickupLeg();
        if (leg == loggedPickupLeg) return;
        loggedPickupLeg = leg;
        if (leg == 0) return;
        String which = messageTracker.pickupLegSameStore() ? "the same store's next order" : "another store";
        DiagnosticLog.log(this, "dashflow", "a stacked delivery's next pickup (" + which + ", pickup " + (leg + 1)
                + "): its arrival is watched again" + (messageTracker.pickupLegSameStore() ? "" : ", directions next"));
        DashSummary.dashStep(this, "next pickup: " + which, false);
    }

    /**
     * After a delivery screen: the customer Dasher names is noted among the dash's customers, and a hello sent while
     * Dasher hid the name is checked against them (0.6.88): when its chat named someone else, no hello goes without a
     * name again for the rest of the dash, and the summary after the dash says so.
     */
    private void noteCustomer(long now) {
        String customer = messageTracker.customerFirstName();
        if (customer.isEmpty()) return;
        if (messageTracker.takeNamelessChatMismatch()) {
            namelessOffUntil = now + EARLIER_CUSTOMER_MS;
            DiagnosticLog.log(this, "dashflow", "the hello sent while Dasher hid the name went into a chat naming "
                    + "someone else than the customer Dasher names now; no hello goes without a name for the rest of "
                    + "the dash");
            DashSummary.dashStep(this, "hello without a name: its chat named someone else", true);
        }
        String key = customer.toLowerCase(Locale.US);
        earlierCustomers.remove(key);
        earlierCustomers.put(key, now);
        while (earlierCustomers.size() > EARLIER_CUSTOMERS_MOST) {
            earlierCustomers.remove(earlierCustomers.keySet().iterator().next());
        }
    }

    /** The dash's earlier customers, those named within {@link #EARLIER_CUSTOMER_MS}, for a nameless hello's check. */
    private Set<String> earlierCustomers(long now) {
        Set<String> out = new java.util.HashSet<>();
        for (java.util.Iterator<java.util.Map.Entry<String, Long>> it = earlierCustomers.entrySet().iterator();
                it.hasNext(); ) {
            java.util.Map.Entry<String, Long> one = it.next();
            if (now - one.getValue() > EARLIER_CUSTOMER_MS) it.remove();
            else out.add(one.getKey());
        }
        return out;
    }

    /**
     * Whether the hello may go with no name to check (0.6.88): Dasher shows "Customer" for this delivery's customer
     * (none named yet), the delivery is not stacked, and no earlier nameless hello of the dash went astray.
     */
    private boolean namelessHelloAllowed(CustomerMessages.Stage stage, long now) {
        return stage == CustomerMessages.Stage.GREETING && !messageTracker.isStacked() && now >= namelessOffUntil
                && (messageTracker.namesHidden() || messageTracker.noneNamedHeadingToStore());
    }

    /**
     * Dasher's last activity in front, by its short class name, and when it came; and the activity its last delivery
     * screen was read in (0.7.4). Another of Dasher's activities opened since that read (its photo step after Arrived at
     * store, say) is a screen of yours: no step acts over it.
     */
    private volatile String dasherFront = "";
    private static final java.util.regex.Pattern DASHER_ACTIVITY =
            java.util.regex.Pattern.compile("\\w*Activity(?:V?\\d+)?");
    private volatile long dasherFrontAt = -1;
    private String deliveryActivity = "";
    private long deliveryReadAt = -1;
    /** When the read under way, or the last one, began (0.7.12). */
    private long readBeganAt = -1;
    /** How long another Dasher activity holds the steps at most, if Dasher never names the next one. */
    private static final long OTHER_ACTIVITY_HOLD_MS = 5 * 60_000L;
    private long otherActivityNotedAt = -1;

    /**
     * Dasher's help, its support photo and its unassign page (0.7.71): they name the order, so they read as the delivery
     * screen, and the arrived message was tried over the owner's talk with support five times. Yours alone.
     */
    private static boolean yourOwnPage(String activity) {
        return activity.startsWith("SelfHelp") || activity.startsWith("OrderSelfUnassign")
                || activity.startsWith("DRSCPhotoCapture");
    }

    /**
     * Whether Dasher opened another activity of its own since its delivery screen was last read, and is on it now
     * (not its turn-by-turn directions).
     */
    private boolean dasherOtherActivity(long now) {
        String front = dasherFront;
        long at = dasherFrontAt;
        if (front.isEmpty() || deliveryActivity.isEmpty() || at < 0 || at <= deliveryReadAt) return false;
        // Support can take longer than that: held while you are still tapping there (0.7.71).
        long since = yourOwnPage(front) ? Math.max(at, userTapAt) : at;
        if (now - since > OTHER_ACTIVITY_HOLD_MS || front.equals(deliveryActivity)) return false;
        if (directionsFront) return false;
        List<String> labels = sceneLabels;
        return labels == null || !DasherScene.showsNavigation(labels);
    }

    /**
     * Whether Dasher's chat is the activity in front (0.7.17), whatever its words read as: a chat's text read as the
     * at-store screen more than once. For {@link #OTHER_ACTIVITY_HOLD_MS} at most, if Dasher never names the next.
     */
    private boolean chatInFront(long now) {
        long at = dasherFrontAt;
        return at >= 0 && now - at <= OTHER_ACTIVITY_HOLD_MS && ChatControlMemory.chatWindow(dasherFront);
    }

    /** When the app itself last tapped Dasher's chat control (0.7.17), or -1. */
    private volatile long ownChatTapAt = -1;
    /** Backs left for a chat the app opened and your touch then stopped it in (0.7.17). */

    /** Refreshes the prompt card on the scanner thread once an async in-memory destination geocode resolves. */
    private void refreshMessagePromptForGps() {
        if (stopped || messageSend != null || !CustomerMessageStore.tracking(this) || !Consent.accepted(this)
                || !messageTracker.isActive() || !isRouteForMessages()) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        messagePrompt = messageTracker.currentPrompt(now, CustomerMessages.currentLocalHour(),
                CustomerMessageStore.load(this), deliveryLocation.current(this));
        scheduleMessageCadence(now);
        syncOverlay();
    }

    private void onMessageSendApproved(CustomerMessages.Prompt prompt) {
        if (stopped || prompt == null || prompt.message == null || prompt.message.isEmpty()) return;
        if (!Consent.accepted(this) || !CustomerMessageStore.tracking(this)) return;
        scanner.postAtFrontOfQueue(() -> {
            if (stopped || !Consent.accepted(this) || !CustomerMessageStore.tracking(this)) return;
            // Your tap now replaces a send held while the screen was off (0.6.88).
            if (hasHeld()) endHeld();
            // A second tap of one card while its send is under way is the same approval, never a second send. A send
            // already made, still stepping back or opening directions, gives way to the new one.
            if (messageSend != null) {
                if (!messageSend.tappedSend) return;
                completeMessageSend("superseded");
            }
            if (offerOnScreen || readShowsQuestion || decliningOffer != null
                    || (sceneLabels != null && DasherScene.showsNewOffer(sceneLabels))) {
                cancelMessageSend("offer_active", false);
                onMain(() -> Toast.makeText(this, "Offer on screen — tap Send again after.", Toast.LENGTH_SHORT).show());
                messageCardReady();
                syncOverlay();
                return;
            }
            long now = SystemClock.uptimeMillis();
            CustomerMessageStore.Config config = CustomerMessageStore.load(this);
            // The message goes only to the customer it was written for (0.6.84; the owner: "it just sent the message
            // to the wrong person"). A card written before Dasher moved on to another customer is never sent.
            String current = messageTracker.customerFirstName();
            String recipient = prompt.recipient.isEmpty() ? current : prompt.recipient;
            boolean stale = !prompt.recipient.isEmpty() && !current.isEmpty()
                    && !prompt.recipient.equalsIgnoreCase(current);
            List<String> shown = sceneLabels;
            if (!stale && !recipient.isEmpty() && shown != null && DasherScene.showsRoute(shown)
                    && !CustomerMessageSender.isChatOrInboxScreen(shown)) {
                String onScreen = CustomerMessages.soleCustomerFirstName(shown, config.dasherName);
                stale = !onScreen.isEmpty() && !onScreen.equalsIgnoreCase(recipient);
            }
            if (stale) {
                DiagnosticLog.log(this, "messages", "customer message not sent: stage=" + prompt.stage.name()
                        + " (the customer changed since it was written)");
                messagePrompt = isRouteForMessages() ? messageTracker.currentPrompt(now,
                        CustomerMessages.currentLocalHour(), config, deliveryLocation.current(this)) : null;
                onMain(() -> Toast.makeText(this, "Customer changed — check the message, then Send.",
                        Toast.LENGTH_SHORT).show());
                messageCardReady();
                syncOverlay();
                return;
            }
            boolean routeShown = shown != null && DasherScene.showsRoute(shown)
                    && !CustomerMessageSender.isChatOrInboxScreen(shown);
            // A card written with no customer name (Dasher showed none yet): the delivery screen in front names its one
            // customer, on a delivery that is not stacked; never a chat, an inbox or a list of tasks.
            if (recipient.isEmpty() && routeShown && !messageTracker.isStacked()) {
                recipient = CustomerMessages.soleCustomerFirstName(shown, config.dasherName);
            }
            // Dasher hiding the name on the way to the store ("Delivery for Customer"): the hello goes by the delivery's
            // own Customer row and a chat titled Customer or one new person (0.6.88).
            if (recipient.isEmpty() && routeShown && namelessHelloAllowed(prompt.stage, now)) {
                boolean helloDirections = DashAutomationStore.enabled(this) && messageTracker.headingToStore();
                startSend(prompt, "", "", config, now, false, helloDirections);
                messageSend.nameless = true;
                messageSend.earlier = earlierCustomers(now);
                scanNow(now, "customer message send");
                if (messageSend != null && !messageSendTickScheduled) {
                    scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
                }
                return;
            }
            // With no customer name, no chat can be told to be this customer's (0.6.85): nothing is opened or pasted.
            if (recipient.isEmpty()) {
                DiagnosticLog.log(this, "messages", "customer message not sent: stage=" + prompt.stage.name()
                        + " (no customer name shown to check the chat against)");
                onMain(() -> Toast.makeText(this, "Not sent: Dasher shows no customer name to check the chat "
                        + "against.", Toast.LENGTH_SHORT).show());
                messageCardReady();
                syncOverlay();
                return;
            }
            // Automate dash steps' stages open directions after their message (0.6.87: the hello and on-my-way).
            boolean directions = DashAutomationStore.enabled(this)
                    && (prompt.stage == CustomerMessages.Stage.ON_THE_WAY
                            || (prompt.stage == CustomerMessages.Stage.GREETING && messageTracker.headingToStore()));
            startSend(prompt, recipient, routeShown ? CustomerMessages.initialFor(shown, recipient) : "", config,
                    now, false, directions);
            scanNow(now, "customer message send");
            if (messageSend != null && !messageSendTickScheduled) {
                scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
            }
        });
    }

    /**
     * A send begins: approved on its card, or by Automate dash steps itself ({@code automatic}, 0.6.87). Bound to
     * {@code recipient}; the reads that follow open the chat, check its title, paste and tap Send.
     */
    private void startSend(CustomerMessages.Prompt prompt, String recipient, String initial,
                           CustomerMessageStore.Config config, long now, boolean automatic, boolean directions) {
        messageSend = new CustomerMessageSender.Session(
                prompt.stage, prompt.message, recipient, config.dasherName, now);
        messageSend.recipientInitial = initial;
        messageSend.stacked = messageTracker.isStacked();
        if (!messageSend.recipient.isEmpty()) {
            Set<String> others = earlierCustomers(now);
            others.addAll(messageTracker.customers());
            others.remove(messageSend.recipientKey());
            if (!messageSend.self.isEmpty()) others.remove(messageSend.self);
            messageSend.others = others;
        }
        messageSend.automatic = automatic;
        messageSend.wantsDirections = directions;
        messageSendBeganAt = now;
        messageSendWatched = true;
        messagePrompt = null;
        scanner.removeCallbacks(messageCadenceTick);
        main.post(syncWatch);
        DiagnosticLog.log(this, automatic ? "dashflow" : "messages", (automatic
                ? "sending the " + prompt.stage.name() + " message by itself" : "customer message approved: stage="
                        + prompt.stage.name())
                + (messageSend.recipientInitial.isEmpty() ? "" : " (last initial shown)")
                + (messageSend.stacked ? " (stacked)" : "")
                + (messageSend.wantsDirections ? " (then GPS directions)" : ""));
        syncOverlay();
        scanner.removeCallbacks(messageSendTick);
        messageSendTickScheduled = false;
        // Said at once (0.7.17; the owner: "it hesitated to do its steps so I forgot and tried to hit directions out of
        // habit"): the seconds before Dasher's chat comes up look like nothing is happening.
        if (automatic) {
            String doing = "Sending " + (dropDue != null && prompt == dropDue.prompt ? "\u201cdelivered\u201d"
                    : prompt.stage == CustomerMessages.Stage.DROP_OFF ? "\u201cyou're welcome\u201d"
                    : prompt.stage == CustomerMessages.Stage.GREETING ? "hello"
                    : prompt.stage == CustomerMessages.Stage.ARRIVED ? "\u201cI'm here\u201d" : "pickup message")
                    + (directions ? ", then directions" : "") + "\u2026";
            onMain(() -> Toast.makeText(this, doing, Toast.LENGTH_LONG).show());
        }
    }

    // ---- Automate dash steps, end to end (0.6.87) ----

    /**
     * Whether Automate dash steps may act: its switch and Customer delivery messages on, the current notice accepted
     * (the owner, 17 December 2026: "let's just go ahead and assume some default messages will be sent if auto steps
     * is toggled on. so it should be gps aware").
     */
    private boolean dashFlowReady() {
        // Its own switch alone (0.6.92): the steps run with or without Customer delivery messages' cards.
        return !stopped && !scannerFaulted && Consent.accepted(this) && DashAutomationStore.enabled(this);
    }

    /**
     * After a delivery screen is read: the automation's next step, when one is due ({@link
     * CustomerMessages.Tracker#autoStep}): a message sent by itself (the hello, the arrived message, on-my-way),
     * directions after it, or directions alone. Never over an offer, its question, a decline, a chat or inbox, or
     * with the phone locked; one step at a time.
     */
    /** When you last tapped Dasher yourself, and opened a customer's chat yourself (uptime; -1: not yet) (0.7.5). */
    private volatile long userTapAt = -1;
    private volatile long userChatAt = -1;
    private volatile long userChatTapAt = -1;
    private static final long CHAT_LOOK_MS = 8_000L;
    private static final long CHAT_WAY_OUT_MS = 1_500L;
    /** The gate's last reason for waiting, as logged ({@link #noteGate}). */
    private String gateLogged = "";

    /** Everything {@link DashDecision} looks at, read now (0.7.5). */
    /** Whether the hello of this delivery is due or on its way, so Dasher's Directions waits for it (0.7.32). */
    private boolean helloCoverWanted(long now) {
        CustomerMessageSender.Session session = messageSend;
        if (!dashFlowReady() || offerOnScreen || readShowsQuestion || decliningOffer != null) return false;
        if (session != null && (!session.automatic || session.newOrder || session.tappedSend || session.arriving
                || session.navigating || session.returning
                || session.stage != CustomerMessages.Stage.GREETING)) return false;
        DashDecision.Delivery d = messageTracker.delivery(now, CustomerMessageStore.load(this));
        return DashDecision.helloHoldsDirections(d, session != null);
    }

    /** Puts the cover over this read's Directions button, or takes it down. */
    private void syncHelloCover(Scan scan, long now) {
        AccessibilityNodeInfo label = scan == null ? null : scan.directionsLabel;
        if (label == null || !helloCoverWanted(now) || DasherScene.showsNavigation(scan.text)
                || !DasherScene.showsRoute(scan.text) || CustomerMessageSender.isChatOrInboxScreen(scan.text)) {
            hideHelloCover();
            return;
        }
        AccessibilityNodeInfo button = scan.chatClickTarget(label);
        Rect bounds = new Rect();
        if (button != null) button.getBoundsInScreen(bounds);
        Rect whole = display();
        // Its button alone: never most of the screen, nor a sliver.
        if (bounds.isEmpty() || !whole.contains(bounds) || bounds.height() > whole.height() / 6
                || bounds.width() < whole.width() / 8) {
            hideHelloCover();
            return;
        }
        boolean fresh = helloCoverSeed != messageTracker.deliverySeed();
        helloCoverSeed = messageTracker.deliverySeed();
        helloCoverAsked = true;
        onMain(() -> {
            if (stopped || scannerFaulted) return;
            if (fresh) helloCover.newDelivery();
            helloCover.show(bounds);
        });
    }

    private void hideHelloCover() {
        // Asked for on this thread, so a cover still on its way up is taken down too.
        if (!helloCoverAsked) return;
        helloCoverAsked = false;
        onMain(helloCover::hide);
    }

    /** Your second tap on the cover: no hello for this customer, directions now. */
    private void skipHello() {
        if (stopped || !dashFlowReady() || !messageTracker.headingToStore()) return;
        long now = SystemClock.uptimeMillis();
        CustomerMessageSender.Session session = messageSend;
        if (session != null && (session.tappedSend || session.stage != CustomerMessages.Stage.GREETING)) return;
        DiagnosticLog.log(this, "dashflow", "your second tap on Directions: the hello is left out");
        if (session != null) cancelMessageSend("superseded (your second tap on Directions)", false);
        endHeld();
        messageTracker.markAutoHandled(CustomerMessages.Stage.GREETING);
        messageTracker.dismiss(CustomerMessages.Stage.GREETING);
        messagePrompt = null;
        saveMessageLedger();
        startDirections(CustomerMessages.Stage.GREETING, now, "you tapped Directions twice", true);
    }

    private DashDecision.Situation dashSituation(List<String> labels, long now) {
        boolean onDirections = messageCardHeldForDriving();
        boolean due = messageTracker.dueOverDirections(now);
        boolean held = hasHeld();
        return new DashDecision.Situation(now, dashFlowReady(), messageSend != null, offerOnScreen,
                readShowsQuestion, decliningOffer != null, phoneReadable(), dasherOtherActivity(now)
                        // Its wait for offers is another activity than the delivery that ended (0.7.63).
                        && !(!messageTracker.isActive() && labels != null && OfferEvidence.isIdle(labels)), held,
                held && heldSince >= 0 && now - heldSince > HELD_SEND_MS, isRouteForMessages(), onDirections, due,
                onDirections && due && parkedForMessage(now),
                labels != null && (CustomerMessageSender.isChatOrInboxScreen(labels)
                        || DasherScene.showsNewOffer(labels) || DeclineConfirmation.isSurface(labels)),
                tapStillYours(now));
    }

    /** How long after your tap on Directions opened them a due message may start (0.7.12): the tap has its answer. */
    private static final long DIRECTIONS_TAP_QUIET_MS = 1_000L;

    /**
     * Your last tap on Dasher as {@link DashDecision} waits after it, or -1 (0.7.12): the tap that opened Dasher's
     * directions is answered once they are up {@link #DIRECTIONS_TAP_QUIET_MS}, since you drive off soon after it.
     */
    private long tapStillYours(long now) {
        long tap = userTapAt;
        long opened = dasherFrontAt;
        // Your tap was Accept, Arrived or the pickup's last one, and Dasher has shown its result (0.7.34).
        if (tap >= 0 && progressAt >= tap) return -1;
        boolean openedThem = directionsFront && tap >= 0 && opened >= tap - 300 && opened - tap < 2_000L;
        return openedThem && now - Math.max(opened, tap) >= DIRECTIONS_TAP_QUIET_MS ? -1 : tap;
    }

    /** The automatic message whose chat control refused the tap, and how often in a row (0.7.12). */
    private CustomerMessages.Stage refusedStage;
    private int refusedTaps;
    private long chatRefusedAt = -1;
    private static final int REFUSED_TAPS_MOST = 3;

    /**
     * Whether an automatic message whose chat control refused the tap is decided again (0.7.12; the owner: "dash I
     * just ended didn't send omw": the control was of the delivery screen his directions were just covering): nothing
     * was opened or entered. At most {@link #REFUSED_TAPS_MOST} times for a stage within a minute.
     */
    private boolean retryRefused(CustomerMessageSender.Session session, String reason, long now) {
        if (!session.automatic || session.arriving || session.newOrder || session.delivered
                || !reason.startsWith("chat_open_refused")
                || session.filledText || session.chatReached() || session.navDepth > 0 || session.helloRows > 1) {
            return false;
        }
        if (session.stage != refusedStage || now - chatRefusedAt > 60_000L) {
            refusedStage = session.stage;
            refusedTaps = 0;
        }
        chatRefusedAt = now;
        if (++refusedTaps > REFUSED_TAPS_MOST) return false;
        messageTracker.unmarkAutoHandled(session.stage);
        DiagnosticLog.log(this, "dashflow", "Dasher's chat control refused the tap: the " + session.stage.name()
                + " message is decided again (" + refusedTaps + " of " + REFUSED_TAPS_MOST + ")");
        return true;
    }

    /** Whether the arrival step may start now ({@link DashDecision#arrivalGate}); why not is logged. */
    private boolean arrivalMayStart(long now) {
        DashDecision.Situation situation = dashSituation(sceneLabels, now);
        DashDecision.Gate gate = DashDecision.arrivalGate(situation);
        if (situation.ready && DashSummary.collecting(this)) {
            DashTrace.keep(System.currentTimeMillis(), DashTrace.arrival(DasherScreen.read(sceneLabels).kind, situation));
        }
        if (gate.goes()) return true;
        noteGate("arrival: " + gate.why);
        return false;
    }

    /** Logs why the automation waits, once each time the reason changes (0.7.5: a step not run says why). */
    private void noteGate(String why) {
        if (why == null || why.equals(gateLogged)) return;
        gateLogged = why;
        if (!why.isEmpty()) DiagnosticLog.log(this, "dashflow", "waiting: " + why);
    }

    /** Keeps what a decision looked at and chose, for the report's replay (0.7.13): flags and ages, never a name. */
    private void traceFlow(List<String> labels, DashDecision.Situation situation, DashDecision.Delivery delivery,
                           DashDecision.RouteFacts route) {
        if (!DashSummary.collecting(this)) return;
        DashTrace.keep(System.currentTimeMillis(),
                DashTrace.flow(DasherScreen.read(labels).kind, situation, delivery, route));
    }

    /** The leg Dasher's directions were last up in, and the one Arrived at store was last tapped in (0.7.18). */
    private String directionsLeg = "";
    private String arrivedTapLeg = "";
    /** When the last step ended (0.7.18). */
    private long stepEndedAt = -1;
    /** The leg {@link #moveOn} last tried, its tries, when, and whether its last word was said. */
    private String moveLeg = "";
    private int moveTries;
    private long movedAt = -1;
    private boolean moveSaid;
    /** The leg whose hello failed and may go once more, and the one it did. */
    private String helloAgainLeg = "";
    private String helloAgainUsed = "";
    private int helloAgains;
    private static final int HELLO_AGAINS_MOST = 2;

    /** The message that failed and is still owed (0.7.41): for which leg, its tries, when, and on which screen. */
    private CustomerMessages.Stage againStage;
    private String againLeg = "";
    private int againTries;
    private long againAt = -1;
    private String againScreen = "";
    private boolean againOnlyChanged;

    /** The step whose chat was someone else's, and how often: the same way leads to the same chat (0.7.63). */
    private String wrongChatStep = "";
    private int wrongChats;

    private boolean wrongAgain(CustomerMessages.Stage stage) {
        String step = stage + messageTracker.legKey();
        wrongChats = step.equals(wrongChatStep) ? wrongChats + 1 : 1;
        wrongChatStep = step;
        if (wrongChats < 2) return false;
        if (stage == againStage) againStage = null;
        DashSummary.dashStep(this, stepWord(stage) + ": not tried again, the same wrong chat twice", false);
        return true;
    }

    private void owed(CustomerMessages.Stage stage, boolean onlyChanged, long now) {
        String leg = messageTracker.legKey();
        if (stage != againStage || !leg.equals(againLeg)) againTries = 0;
        againStage = stage;
        againLeg = leg;
        againAt = now;
        againOnlyChanged = onlyChanged;
        againScreen = sceneLabels == null ? "" : screenNavSignature(sceneLabels);
    }

    /** Whether a message still owed is tried again now, or holds the directions back for it. */
    private boolean tryAgain(DashDecision.Delivery delivery, long now) {
        if (againStage == null) return false;
        if (!messageTracker.legKey().equals(againLeg)) {
            againStage = null;
            return false;
        }
        boolean changed = sceneLabels != null && !screenNavSignature(sceneLabels).equals(againScreen);
        DashDecision.Again again = DashDecision.again(delivery, againStage, againTries,
                now - Math.max(againAt, userTapAt), changed, againOnlyChanged);
        if (again == DashDecision.Again.OVER) {
            againStage = null;
            return false;
        }
        if (again != DashDecision.Again.NOW) return again == DashDecision.Again.WAIT_HOLDING_DIRECTIONS;
        againTries++;
        againAt = now;
        DashSummary.dashStep(this, "recovery: " + stepWord(againStage) + " again, try " + againTries
                + (changed ? ", screen changed" : ""), false);
        DiagnosticLog.log(this, "dashflow", "the " + againStage.name() + " message is still owed: try " + againTries
                + (changed ? ", on a screen that changed" : ""));
        messageTracker.unmarkAutoHandled(againStage);
        dashFlowSoon(now);
        return true;
    }

    /** No step is due: whether the delivery stands still all the same, and what moves it on (0.7.18). */
    private void moveOn(long now) {
        if (messageSend != null || hasHeld()) return;
        String leg = messageTracker.legKey();
        if (!leg.equals(moveLeg)) {
            moveLeg = leg;
            moveTries = 0;
            movedAt = -1;
            moveSaid = false;
        }
        DashDecision.Delivery delivery = messageTracker.lastDelivery();
        if (delivery == null) return;
        if (tryAgain(delivery, now)) return;
        long since = Math.max(stepEndedAt, userTapAt);
        DashDecision.Move move = DashDecision.move(delivery, since < 0 ? Long.MAX_VALUE : now - since,
                leg.equals(directionsLeg), againStage == null && leg.equals(helloAgainLeg)
                        // The same wrong chat twice (0.7.66): twice more held the directions back another 20 s.
                        && !(wrongChats >= 2 && wrongChatStep.equals(CustomerMessages.Stage.GREETING + leg))
                        && (!leg.equals(helloAgainUsed) || helloAgains < HELLO_AGAINS_MOST), moveTries,
                movedAt < 0 ? -1 : now - movedAt);
        switch (move) {
            case HELLO_AGAIN:
                helloAgains = leg.equals(helloAgainUsed) ? helloAgains + 1 : 1;
                helloAgainUsed = leg;
                DashSummary.dashStep(this, "stall: the hello again", false);
                DiagnosticLog.log(this, "dashflow", "standing still: the hello is tried again ("
                        + helloAgains + " of " + HELLO_AGAINS_MOST + ")");
                messageTracker.unmarkAutoHandled(CustomerMessages.Stage.GREETING);
                dashFlowSoon(now);
                return;
            case DIRECTIONS:
                moveTries++;
                movedAt = now;
                DashSummary.dashStep(this, "stall: directions, try " + moveTries, false);
                startDirections(delivery.leftPickup ? CustomerMessages.Stage.ON_THE_WAY
                        : CustomerMessages.Stage.GREETING, now, "standing still with no directions, try " + moveTries
                        + " of " + DashDecision.STALL_TRIES, false);
                return;
            case STUCK:
                if (moveSaid) return;
                moveSaid = true;
                DashSummary.dashStep(this, "stall: directions never came up", true);
                say("Couldn't open directions. Tap Directions yourself.");
                return;
            case YOURS:
                if (moveSaid) return;
                moveSaid = true;
                say(delivery.atStore && !delivery.leftPickup ? "Your turn: confirm the pickup in Dasher."
                        : "Your turn: finish the drop-off in Dasher.");
                return;
            default:
                // At the store by GPS, every arrival step used: the tap is yours.
                if (!moveSaid && delivery.gpsAtStore && messageTracker.headingToStore()
                        && messageTracker.arrivalAttempted() && now - since >= 10_000L) {
                    moveSaid = true;
                    DashSummary.dashStep(this, "stall: at the store, Arrived at store not taken", true);
                    say("Your turn: tap Arrived at store in Dasher.");
                }
        }
    }

    /** Since when Dasher's directions are up without a break. */
    private long directionsUpSince = -1;

    /**
     * Directions count for this part of the delivery once they stayed up 3 s (0.7.21): Dasher drops them back to its
     * delivery screen within 2 s of opening them, which had counted as opened, so they were not opened again.
     */
    private void noteDirectionsStayed(long now) {
        if (!messageCardHeldForDriving()) {
            directionsUpSince = -1;
            return;
        }
        if (directionsUpSince < 0) directionsUpSince = now;
        if (now - directionsUpSince >= 3_000L) directionsLeg = messageTracker.legKey();
    }

    private long ownChatBackAt = -1;
    private int ownChatBacks;

    /**
     * A chat the app opened and nothing uses any more (0.7.21; the owner: "screens where it just sat"): left again,
     * 3 s after the step ended, twice at most. Never one you opened, tapped in, or have the keyboard up in.
     */
    private boolean leaveOwnChat(long now) {
        if (!chatInFront(now)) {
            ownChatBacks = 0;
            return false;
        }
        long opened = dasherFrontAt;
        if (ownChatTapAt < 0 || opened < ownChatTapAt - 300 || opened - ownChatTapAt > 5_000L || hasHeld()
                || userTapAt > ownChatTapAt || offerOnScreen || readShowsQuestion || decliningOffer != null
                || !phoneReadable() || screen.area == null || ownChatBacks >= 2
                || now - Math.max(stepEndedAt, opened) < 3_000L
                || (ownChatBackAt >= 0 && now - ownChatBackAt < 2_000L) || keyboardListed()) {
            return false;
        }
        ownChatBacks++;
        ownChatBackAt = now;
        boolean left = performGlobalBackForChat(now);
        DiagnosticLog.log(this, "dashflow", "the chat the app opened was still up: " + (left ? "left" : "Back refused"));
        DashSummary.dashStep(this, "chat left open by a step: " + (left ? "left" : "Back refused"), false);
        return left;
    }

    private void say(String words) {
        onMain(() -> Toast.makeText(this, words, Toast.LENGTH_LONG).show());
    }

    private void maybeAutoStep(List<String> labels, long now) {
        // Dasher's Current dash (0.7.27) is a list you are reading: every step waits for the delivery screen.
        if (messageSend == null && CustomerMessages.isCurrentDashScreen(labels)) {
            noteGate("Dasher's Current dash is open");
            scheduleDashFlow(now);
            return;
        }
        // One decision (0.7.5, phase 3): whether a step may run now, or why not.
        DashDecision.Situation situation = dashSituation(labels, now);
        DashDecision.Gate gate = DashDecision.gate(situation);
        if (gate.verdict == DashDecision.Verdict.DROP_HELD) {
            endHeld();
            situation = dashSituation(labels, now);
            gate = DashDecision.gate(situation);
        }
        if (gate.verdict == DashDecision.Verdict.OFF) return;
        if (!gate.goes()) {
            traceFlow(labels, situation, messageTracker.delivery(now, CustomerMessageStore.load(this)), null);
            // A step the screen going off stopped picks up first, once you leave the unlocked screen alone (0.6.88);
            // a phone readable again with no wait started starts it (an unlock missed).
            if (gate.verdict == DashDecision.Verdict.HELD && phoneReadable() && heldReadableSince < 0) {
                heldPhoneBack(now);
            }
            if (gate.helloBlockedByDirections) {
                messageTracker.setAutomating(true);
                messageTracker.noteHelloBlockedByDirections();
                for (String skipped : messageTracker.takeStepNotes()) {
                    DiagnosticLog.log(this, "dashflow", skipped);
                    DashSummary.dashStep(this, skipped, false);
                }
            }
            noteGate(gate.why);
            if (gate.verdict == DashDecision.Verdict.WAIT && situation.userActive()) {
                // Your tap is the finished item check itself (0.7.56): what follows it does not wait for it.
                if (gate.userOnly && (sealBag(labels, now) || confirmItems(labels, now))) return;
                // The moment the wait after your tap ends, not at the next timed look (0.7.34).
                scanner.removeCallbacks(dashFlowTick);
                dashFlowScheduled = true;
                scanner.postDelayed(dashFlowTick,
                        Math.max(20L, situation.userTapAt + DashDecision.USER_QUIET_MS + 20L - now));
                return;
            }
            scheduleDashFlow(now);
            return;
        }
        noteGate("");
        // Under way, its next page comes before any message.
        if (sealStep > 0 && sealBag(labels, now)) return;
        if (messageTracker.arrivalDone(labels, messageTracker.legKey().equals(arrivedTapLeg),
                deliveryLocation.current(this), now)) {
            DiagnosticLog.log(this, "dashflow", "at the store: Dasher no longer offers Arrived at store, GPS at the store");
            DashSummary.dashStep(this, "arrival: taken as done by GPS", false);
        }
        if (messageTracker.pickupDone(labels, now)) {
            DiagnosticLog.log(this, "dashflow", "picked up: Dasher shows the delivery to the customer, with Directions");
            DashSummary.dashStep(this, "picked up: Dasher's delivery screen to the customer", false);
        }
        if (gate.verdict == DashDecision.Verdict.GO_OVER_DIRECTIONS) {
            DiagnosticLog.log(this, "dashflow", "parked by GPS with Dasher's directions up: the step's message goes, "
                    + "then the directions again");
        }
        // The customer just delivered to comes before the next one's message and directions (0.7.63).
        if (dropDue != null && gate.verdict == DashDecision.Verdict.GO && startDropMessage(labels, false, now)) return;
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        messageTracker.setAutomating(true);
        CustomerMessages.AutoStep step = messageTracker.autoStep(now, CustomerMessages.currentLocalHour(), config,
                deliveryLocation.current(this));
        for (String skipped : messageTracker.takeStepNotes()) {
            DiagnosticLog.log(this, "dashflow", skipped);
            DashSummary.dashStep(this, skipped, false);
        }
        // A message's line is kept once its route is known, below.
        if (step == null || step.newOrder || step.prompt == null) {
            traceFlow(labels, situation, messageTracker.lastDelivery(), null);
        }
        if (step == null) {
            nameWaitStage = null;
            if (sealBag(labels, now) || confirmItems(labels, now) || confirmPickup(labels, now)) return;
            moveOn(now);
            scheduleDashFlow(now);
            return;
        }
        if (step.newOrder) {
            startNewOrderAck(step, now);
            return;
        }
        if (step.prompt == null) {
            messageTracker.markAutoHandled(step.stage);
            startDirections(step.stage, now, "the " + step.stage.name() + " step, no message", false);
            return;
        }
        if (step.stage == CustomerMessages.Stage.GREETING && offerSeenAt >= 0 && now - offerSeenAt < 120_000L) {
            DiagnosticLog.log(this, "dashflow", "hello due " + (now - offerSeenAt) / 100 / 10.0 + " s after the offer "
                    + "was last read; this read has taken " + (SystemClock.uptimeMillis() - readBeganAt) + " ms");
        }
        String recipient = step.prompt.recipient;
        List<String> shown = sceneLabels;
        String hereLeg = messageTracker.legKey();
        if (step.stage == CustomerMessages.Stage.ARRIVED && !recipient.isEmpty() && hereLeg.equals(hereToldLeg)
                && hereTold.contains(recipient.toLowerCase(Locale.US))) {
            messageTracker.markAutoHandled(step.stage);
            scheduleDashFlow(now);
            return;
        }
        // The store's list of the orders to pick up (0.7.44): each is here, so "I'm at the store" goes to each customer it
        // names, by Current dash. It waited for an order's own screen, which came 11 minutes later.
        boolean pickupList = shown != null && CustomerMessages.isPickupList(shown)
                && step.stage == CustomerMessages.Stage.ARRIVED;
        Set<String> listNames = pickupList ? CustomerMessages.customerNamesOn(shown) : java.util.Collections.emptySet();
        boolean listed = pickupList && !recipient.isEmpty() && (listNames.isEmpty()
                || listNames.contains(recipient.toLowerCase(Locale.US)));
        boolean listRound = pickupList && recipient.isEmpty() && (!listNames.isEmpty() || messageTracker.oneStoreForAll());
        if (pickupList && !listed && !listRound) {
            scheduleDashFlow(now);
            return;
        }
        boolean routeShown = shown != null && DasherScene.showsRoute(shown)
                && !CustomerMessageSender.isChatOrInboxScreen(shown);
        if (recipient.isEmpty() && routeShown && !messageTracker.isStacked()) {
            recipient = CustomerMessages.soleCustomerFirstName(shown, config.dasherName);
        }
        String onScreen = routeShown ? CustomerMessages.soleCustomerFirstName(shown, config.dasherName) : "";
        // On a stacked delivery (0.6.88) a message goes by itself only while Dasher's screen names its customer alone:
        // the screen of another customer's stop, or of several, leaves it to its card.
        boolean stacked = messageTracker.isStacked();
        // "Still waiting" (0.7.62) is in no hurry: it waits for a screen that shows whose order it is.
        if (step.stage == CustomerMessages.Stage.WAITING_UPDATE && (recipient.isEmpty() || !routeShown
                || !onScreen.equalsIgnoreCase(recipient) && (stacked || !onScreen.isEmpty()))) {
            scheduleDashFlow(now);
            return;
        }
        // An add-on at the store you are at (0.6.96): its customer named on the at-store screen beside the others.
        boolean addOn = step.stage == CustomerMessages.Stage.ARRIVED && messageTracker.addOnAtStore() && routeShown
                && !recipient.isEmpty() && CustomerMessages.customerNamesOn(shown)
                        .contains(recipient.toLowerCase(java.util.Locale.US));
        int rows = routeShown ? CustomerMessages.hiddenNameRows(shown) : 0;
        // Known from Current dash, which you opened, while the delivery screen and its chat still say "Customer"
        // (0.7.27): the hello goes by the Customer row as one with no name does, and greets by it.
        String hiddenAs = "";
        if (step.stage == CustomerMessages.Stage.GREETING && !stacked && rows == 1 && onScreen.isEmpty()
                && !recipient.isEmpty() && now >= namelessOffUntil) {
            hiddenAs = recipient;
            recipient = "";
        }
        // Two customers of one accepted offer, one store (0.7.37): its pickup screen names neither, and "on my way" and
        // "at the store" are true for both. Only from that screen; the chat's title must still name the recipient.
        boolean oneStore = stacked && !recipient.isEmpty() && onScreen.isEmpty() && rows == 0
                && messageTracker.oneStoreForAll() && (step.stage == CustomerMessages.Stage.GREETING
                        || step.stage == CustomerMessages.Stage.ARRIVED);
        if (oneStore && !(routeShown && CustomerMessages.isPickupScreen(shown)
                && (CustomerMessages.customerNamesOn(shown).isEmpty() || CustomerMessages.customerNamesOn(shown)
                        .contains(recipient.toLowerCase(java.util.Locale.US))))) {
            if (!routeShown || CustomerMessages.customerNamesOn(shown).isEmpty()) {
                scheduleDashFlow(now);
                return;
            }
            oneStore = false;
        }
        // The hello of such an order while no one is named (0.7.39): by the pickup screen's one chat button, and the
        // chat's title says whose it is.
        boolean legChat = listRound || (stacked && recipient.isEmpty() && onScreen.isEmpty() && rows <= 1
                && (step.stage == CustomerMessages.Stage.GREETING || step.stage == CustomerMessages.Stage.ARRIVED)
                && !messageTracker.oneStoreForAll());
        // Each customer of this delivery had the hello at the accept (0.7.43): the next store's drive needs no other.
        if (legChat && step.stage == CustomerMessages.Stage.GREETING && helloRoundSeed == messageTracker.deliverySeed()
                && messageTracker.lastDelivery() != null && messageTracker.lastDelivery().acceptedDuring == 0) {
            messageTracker.markAutoHandled(step.stage);
            DashSummary.dashStep(this, "hello: went to every customer already", false);
            if (step.directions) startDirections(step.stage, now, "the next store, its customer greeted already", false);
            return;
        }
        boolean storeHello = legChat || (stacked && recipient.isEmpty() && onScreen.isEmpty() && rows == 0
                && (step.stage == CustomerMessages.Stage.GREETING || step.stage == CustomerMessages.Stage.ARRIVED)
                && messageTracker.oneStoreForAll()
                && now >= namelessOffUntil);
        if (storeHello && !(routeShown && CustomerMessages.isPickupScreen(shown))) {
            scheduleDashFlow(now);
            return;
        }
        boolean stackHello = stacked && rows >= 2 && step.stage == CustomerMessages.Stage.GREETING
                && messageTracker.namesHidden() && now >= namelessOffUntil;
        // How the message goes, or why its card shows instead (0.7.5: one decision, with your own chat use first).
        long chatAt = userChatAt;
        // Your chat from before this step was due says nothing of it (0.7.38): a chat opened at the store kept "on my
        // way" back.
        DashDecision.Delivery due = messageTracker.lastDelivery();
        if (chatAt >= 0 && due != null && due.stageAge >= 0
                && now - chatAt > due.stageAge + DashDecision.CHAT_BEFORE_STEP_MS) chatAt = -1;
        DashDecision.RouteFacts facts = new DashDecision.RouteFacts(chatAt < 0 || now < chatAt ? -1 : now - chatAt,
                !recipient.isEmpty(), onScreen.isEmpty() ? DashDecision.OnScreen.NONE
                        : onScreen.equalsIgnoreCase(recipient) ? DashDecision.OnScreen.SAME : DashDecision.OnScreen.OTHER,
                stacked, addOn, rows, namelessHelloAllowed(step.stage, now) || !hiddenAs.isEmpty()
                        || storeHello, stackHello, MAX_STACK_HELLOS,
                DashDecision.awaitsName(step.stage, step.stage == nameWaitStage ? now - nameWaitSince : 0));
        facts.oneStore = oneStore || listed;
        DashDecision.Route route = DashDecision.route(facts);
        traceFlow(labels, situation, messageTracker.lastDelivery(), facts);
        if (route.kind == DashDecision.RouteKind.WAIT_NAME && step.stage == CustomerMessages.Stage.ARRIVED
                && step.stage == nameWaitStage && now - nameWaitSince >= ARRIVED_LOOK_AFTER_MS && routeShown
                && rows <= 1 && CustomerMessages.customerNamesOn(shown).isEmpty() && CustomerMessages.isPickupScreen(shown)
                && messageTracker.lastDelivery() != null && messageTracker.lastDelivery().acceptedDuring == 0
                && !messageTracker.legKey().equals(arrivedLookLeg)) {
            // Dasher names no customer at the store (0.7.29; an order accepted there waited for a name for good): the
            // name comes from Current dash, and the chat's title must agree. Once a pickup; no name, no message.
            arrivedLookLeg = messageTracker.legKey();
            nameWaitStage = null;
            messageTracker.markAutoHandled(step.stage);
            startSend(step.prompt, "", "", config, now, true, step.directions);
            messageSend.nameless = true;
            messageSend.earlier = earlierCustomers(now);
            DiagnosticLog.log(this, "dashflow", "at the store with no customer named: the name is looked for on Current "
                    + "dash");
            scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
            return;
        }
        if (route.kind == DashDecision.RouteKind.WAIT_NAME) {
            waitForName(step.stage, now, config);
            return;
        }
        nameWaitStage = null;
        messageTracker.markAutoHandled(step.stage);
        if (route.kind == DashDecision.RouteKind.NAMELESS) {
            int count = route.rows;
            startSend(step.prompt, "", "", config, now, true, step.directions && count <= 1);
            messageSend.nameless = true;
            messageSend.dashName = hiddenAs;
            // "I'm at" a store is true only for whose order it is: never for each customer a pop-up lists.
            messageSend.oneStore = storeHello && (!legChat || step.stage == CustomerMessages.Stage.GREETING);
            messageSend.legChat = legChat;
            messageSend.hereFor = listNames;
            messageSend.hereForAll = listRound && listNames.isEmpty();
            messageSend.storePrompt = storeHello ? step.prompt : null;
            if (legChat && step.stage == CustomerMessages.Stage.GREETING) {
                if (helloedSeed != messageTracker.deliverySeed()) helloed.clear();
                helloedSeed = messageTracker.deliverySeed();
                messageSend.greeted.addAll(helloed);
            }
            messageSend.earlier = earlierCustomers(now);
            // This pickup's one customer is known from its hello (0.7.63): their chat was refused 7 times as one "from
            // earlier in the dash". Its title must now name them, and no one else will do.
            if (legChat && step.stage == CustomerMessages.Stage.ARRIVED && legHelloTo.size() == 1
                    && messageTracker.legKey().equals(legHelloKey)) {
                messageSend.dashName = legHelloTo.iterator().next();
            }
            messageSend.helloRows = count;
            if (count > 1) {
                stackHelloPrompt = step.prompt;
                stackHelloDirections = step.directions;
                DiagnosticLog.log(this, "dashflow", "a stacked delivery hides its " + count + " customers' names: the "
                        + "hello goes into each Customer row's chat, one after another");
            }
            DiagnosticLog.log(this, "dashflow", "Dasher hides the customer's name: the hello goes by the delivery's "
                    + "own Customer row and a chat titled Customer or one new person");
            scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
            return;
        }
        if (route.kind == DashDecision.RouteKind.CARD) {
            // Your own chat, no name to check the chat against, or another customer's screen: nothing is sent; the
            // card waits.
            messageTracker.markAutoGaveUp(step.stage);
            // Another screen may name the customer (0.7.41); your own chat stays yours.
            if (facts.userChatAge < 0 || facts.userChatAge >= DashDecision.USER_CHAT_MS) owed(step.stage, true, now);
            DiagnosticLog.log(this, "dashflow", "the " + step.stage.name() + " message was not sent by itself ("
                    + route.why + "); its card shows");
            DashSummary.dashStep(this, stepWord(step.stage) + ": card, " + route.why, false);
            if (step.directions) {
                startDirections(step.stage, now, "the " + step.stage.name() + " step, its message left to you", false);
            } else {
                messagePrompt = messageTracker.currentPrompt(now, CustomerMessages.currentLocalHour(), config,
                        deliveryLocation.current(this));
                syncOverlay();
                scheduleDashFlow(now);
            }
            return;
        }
        startSend(step.prompt, recipient, routeShown ? CustomerMessages.initialFor(shown, recipient) : "", config,
                now, true, step.directions);
        if (addOn && messageSend != null) {
            messageSend.addOn = true;
            DiagnosticLog.log(this, "dashflow", "an add-on at the store: its pickup greeting goes to the customer the "
                    + "at-store screen newly names, by a chat titled with that name");
        }
        // Inside a read: the send's first read comes from its tick.
        scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
    }

    /** The message waiting for Dasher to name its customer, and since when (0.7.11); null for none. */
    private CustomerMessages.Stage nameWaitStage;
    private long nameWaitSince;
    /** How long Dasher's at-store screen may take to draw the name before it is looked for (0.7.29). */
    private static final long ARRIVED_LOOK_AFTER_MS = 1_500L;

    /**
     * A message is due and Dasher's screen names no customer yet (0.7.11; the owner: "it just missed sending the
     * arrived message": the at-store screen was read before it drew the name, and the message was left to its card for
     * good). It is not started: every later look decides it again, and it goes once the name shows. The arrived
     * message's card shows meanwhile after {@link DashDecision#ARRIVED_NAME_CARD_MS}.
     */
    private void waitForName(CustomerMessages.Stage stage, long now, CustomerMessageStore.Config config) {
        if (stage != nameWaitStage) {
            nameWaitStage = stage;
            nameWaitSince = now;
            DiagnosticLog.log(this, "dashflow", "the " + stage.name() + " message waits: Dasher's screen shows no "
                    + "customer name yet");
            DashSummary.dashStep(this, stepWord(stage) + ": waiting for the customer's name", false);
        } else if (stage == CustomerMessages.Stage.ARRIVED
                && now - nameWaitSince >= DashDecision.ARRIVED_NAME_CARD_MS) {
            messageTracker.markAutoGaveUp(stage);
            messagePrompt = messageTracker.currentPrompt(now, CustomerMessages.currentLocalHour(), config,
                    deliveryLocation.current(this));
            syncOverlay();
        }
        scheduleDashFlow(now);
    }

    /**
     * The acknowledgement of an order accepted during this delivery (0.6.98), to the customer Dasher newly names: by a
     * chat whose title names them (never Customer alone, never anyone else), with no directions after it. Not while
     * the screen does not name them.
     */
    private void startNewOrderAck(CustomerMessages.AutoStep step, long now) {
        String recipient = step.prompt.recipient;
        List<String> shown = sceneLabels;
        boolean named = shown != null && !CustomerMessageSender.isChatOrInboxScreen(shown)
                && CustomerMessages.customerNamesOn(shown).contains(recipient.toLowerCase(java.util.Locale.US));
        if (recipient.isEmpty() || !named) {
            DiagnosticLog.log(this, "dashflow", "a new order's acknowledgement was not sent: its customer is not named "
                    + "on Dasher's screen now");
            DashSummary.dashStep(this, "new order's hello: not sent, its customer not on screen", false);
            scheduleDashFlow(now);
            return;
        }
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        startSend(step.prompt, recipient, CustomerMessages.initialFor(shown, recipient), config, now, true, false);
        if (messageSend != null) {
            messageSend.newOrder = true;
            messageSend.addOn = true;
        }
        DiagnosticLog.log(this, "dashflow", "an order accepted during this delivery: its acknowledgement goes to the "
                + "customer Dasher newly names, by a chat titled with that name");
        scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
    }

    // ---- The reply to a customer's thank-you (0.7.45) ----

    /** How long a thank-you waits for a moment to answer it, and how long one customer gets no second reply. */
    private static final long THANKS_WITHIN_MS = 15 * 60_000L;
    private static final long THANKED_FOR_MS = 3 * 3_600_000L;
    private static final long THANKS_LOOK_MS = 1_500L;
    private static final int THANKS_TRIES = 2;

    /** A customer said thanks and no reply went yet: their first name as Dasher writes it ("" hidden), and the way in. */
    private static final class Thanks {
        final String name;
        final PendingIntent open;
        /** The notification itself named them: the chat it opens is theirs, though titled "Customer" before the store. */
        final boolean named;
        final long at;
        /** The holiday they wished, and whether that was all they said (0.7.53). */
        final Holiday wished;
        final boolean wishOnly;
        int tries;
        String waits = "";

        Thanks(String name, PendingIntent open, boolean named, long at, Holiday wished, boolean wishOnly) {
            this.wished = wished;
            this.wishOnly = wishOnly;
            this.named = named;
            this.name = name;
            this.open = open;
            this.at = at;
        }
    }

    private Thanks thanksDue;
    private final Set<String> noticeKinds = new java.util.HashSet<>();
    /** Whom a reply went to (lower case, in memory only), and when. */
    private final java.util.Map<String, Long> thanked = new java.util.HashMap<>();
    private final Runnable thanksTick = this::replyToThanks;

    /** From the notification service: one of Dasher's notifications that is no offer. Its words stay in memory. */
    static void customerMessagePosted(String title, String text, boolean chat, PendingIntent open,
                                      android.app.Notification.Action reply) {
        OfferFilterService service = active;
        if (service == null) return;
        service.scanner.post(() -> {
            if (!service.stopped) service.customerMessage(title, text, chat, open, reply);
        });
    }

    private boolean thanksOn() {
        return dashFlowReady() && DashAutomationStore.autoSends(this) && CustomerMessageStore.replyToThanks(this);
    }

    private void customerMessage(String title, String text, boolean chat, PendingIntent open,
                                 android.app.Notification.Action reply) {
        long now = SystemClock.uptimeMillis();
        Set<String> customers = earlierCustomers(now);
        String current = messageTracker.isActive() ? messageTracker.customerFirstName() : "";
        if (!current.isEmpty()) customers.add(current.toLowerCase(Locale.US));
        // The way into their chat once the delivery is over (0.7.63); kept in memory only.
        String whose = open == null ? "" : ThankYou.nameIn(title, customers);
        if (!whose.isEmpty() && (chat || ThankYou.saysMessage(title))) {
            if (chatOpens.size() > 12) chatOpens.clear();
            chatOpens.put(whose.toLowerCase(Locale.US), open);
        }
        if (!thanksOn() || (customers.isEmpty() && !messageTracker.isActive())) return;
        String named = ThankYou.nameIn(title, customers);
        if (named.isEmpty()) named = ThankYou.nameIn(text.substring(0, Math.max(0, text.indexOf(':'))), customers);
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        boolean customer = chat || !named.isEmpty() || ThankYou.saysMessage(title);
        String said = ThankYou.said(text, customers);
        boolean wishOnly = config.wishes && ThankYou.isWish(said, config.dasherName);
        boolean thanks = wishOnly || ThankYou.isThanks(said, config.dasherName);
        Holiday wished = Holiday.wishedIn(said);
        // What Dasher's chat notification is like, for the next report: never the customer's words.
        String kind = "a notification, titled \"" + NameTrail.shape(title) + "\", "
                + (chat ? "a message" : customer ? "about a customer" : "not a customer's") + ", customer "
                + (named.isEmpty() ? "not named" : "named") + ", " + (wishOnly ? "a holiday wish" : thanks ? "a thank-you" : "no thank-you")
                + ", reply action " + (reply != null) + ", opens a screen " + (open != null);
        // A customer's each time; any other kind once (0.7.46): Dasher's directions post one each second, and those
        // lines pushed the dash's own steps out of its reports.
        if (customer || (noticeKinds.size() < 12 && noticeKinds.add(kind))) {
            DiagnosticLog.log(this, "messages", kind);
            if (DashSummary.collecting(this)) DashTrace.outcome(System.currentTimeMillis(), kind);
        }
        if (!customer || !thanks) {
            // They wrote again, something to read: no "you're welcome" under it.
            if (customer && thanksDue != null && (named.isEmpty() || thanksDue.name.isEmpty()
                    || named.equalsIgnoreCase(thanksDue.name))) dropThanks("they wrote again");
            return;
        }
        // Not named by the notification: the delivery's customer, or the last one. The chat's own title decides.
        String name = named;
        if (name.isEmpty() && messageTracker.isActive()) {
            if (messageTracker.isStacked() && open == null && reply == null) return;
            name = current;
        } else if (name.isEmpty()) {
            for (String last : earlierCustomers.keySet()) name = last;
        }
        String key = name.toLowerCase(Locale.US);
        Long before = thanked.get(key);
        if (before != null && now - before < (key.isEmpty() ? 20 * 60_000L : THANKED_FOR_MS)) return;
        String answer = ThankYou.reply(config, !messageTracker.isActive(), CustomerMessages.currentLocalHour(), wished,
                wishOnly);
        if (wished(key, false, now)) answer = Holiday.without(answer);
        // The notification's own Reply only when the notification names them (0.7.61); else their chat must.
        if (reply != null && !named.isEmpty() && sendThanksReply(reply, answer)) {
            if (Holiday.saidIn(answer)) wishedChats.put(key, now);
            thanked.put(key, now);
            dropThanks("");
            DashSummary.dashStep(this, "reply to a thank-you: sent by the notification's Reply", false);
            say("Replied to their thank-you.");
            return;
        }
        thanksDue = new Thanks(name, open, !named.isEmpty(), now, wished, wishOnly);
        scanner.removeCallbacks(thanksTick);
        scanner.postDelayed(thanksTick, THANKS_LOOK_MS);
    }

    /** Dasher's own Reply on its notification: that customer's chat, with nothing opened. */
    private boolean sendThanksReply(android.app.Notification.Action action, String words) {
        try {
            android.app.RemoteInput[] inputs = action.getRemoteInputs();
            android.os.Bundle typed = new android.os.Bundle();
            for (android.app.RemoteInput input : inputs) {
                if (input.getAllowFreeFormInput()) typed.putCharSequence(input.getResultKey(), words);
            }
            android.content.Intent fill = new android.content.Intent();
            android.app.RemoteInput.addResultsToIntent(inputs, fill, typed);
            action.actionIntent.send(this, 0, fill);
            return true;
        } catch (PendingIntent.CanceledException | RuntimeException refused) {
            DiagnosticLog.log(this, "messages", "the notification's Reply was refused ("
                    + refused.getClass().getSimpleName() + ")");
            return false;
        }
    }

    private void dropThanks(String why) {
        if (thanksDue == null) return;
        thanksDue = null;
        scanner.removeCallbacks(thanksTick);
        if (!why.isEmpty()) DashSummary.dashStep(this, "reply to a thank-you: not sent, " + why, false);
    }

    /** Looks each {@link #THANKS_LOOK_MS} for a moment to answer: never over directions, an offer, a step or your use. */
    private void replyToThanks() {
        scanner.removeCallbacks(thanksTick);
        Thanks due = thanksDue;
        if (stopped || due == null) return;
        long now = SystemClock.uptimeMillis();
        if (!thanksOn()) {
            dropThanks("");
            return;
        }
        if (now - due.at > THANKS_WITHIN_MS) {
            dropThanks("no quiet moment in 15 minutes (" + due.waits + ")");
            return;
        }
        // You are in the chat yourself: their thanks is yours to answer.
        if (messageSend == null && chatInFront(now) && userTapAt > due.at) {
            dropThanks("you opened a chat yourself" + (due.waits.isEmpty() ? "" : "; it waited: " + due.waits));
            return;
        }
        scanner.postDelayed(thanksTick, THANKS_LOOK_MS);
        if (messageSend != null) return;
        List<String> shown = sceneLabels;
        boolean idle = shown != null && OfferEvidence.isIdle(shown);
        DashDecision.Gate gate = DashDecision.thanksGate(dashSituation(shown, now), idle);
        DasherPlace place = gate.goes() ? placeNow() : null;
        boolean route = shown != null && DasherScene.showsRoute(shown);
        String waits = !gate.goes() ? gate.why : place == null || !place.dasherActive ? "Dasher is not in front"
                : stepEndedAt >= 0 && now - stepEndedAt < THANKS_LOOK_MS ? "a step just ended"
                : !idle && DashDecision.helloHoldsDirections(messageTracker.delivery(now, CustomerMessageStore.load(this)),
                        false) ? "the hello goes first"
                : due.open == null && !(route && !due.name.isEmpty() && CustomerMessages.customerNamesOn(shown)
                        .contains(due.name.toLowerCase(Locale.US))) ? "no way into their chat here" : "";
        due.waits = waits;
        if (!waits.isEmpty()) return;
        startThanksReply(due, shown, idle, now);
    }

    /** The reply, by the chat its notification opens (else the delivery screen's own): its title must name them. */
    private void startThanksReply(Thanks due, List<String> shown, boolean idle, long now) {
        due.tries++;
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        String text = ThankYou.reply(config, idle, CustomerMessages.currentLocalHour(), due.wished,
                due.wishOnly);
        CustomerMessages.Prompt prompt = new CustomerMessages.Prompt(CustomerMessages.Stage.DROP_OFF, "", "", text, 0, 1,
                false, due.name);
        startSend(prompt, due.name, idle || due.name.isEmpty() ? "" : CustomerMessages.initialFor(shown, due.name), config,
                now, true, false);
        CustomerMessageSender.Session session = messageSend;
        if (session == null) return;
        session.thanks = true;
        session.newOrder = true;
        session.nameless = due.name.isEmpty();
        if (session.nameless) session.earlier = earlierCustomers(now);
        if (due.open != null) {
            try {
                ownChatTapAt = now;
                ownTapSender.send(due.open, DasherOwnIntent.options(false));
                session.openedChatNav = true;
                session.threadNamed = due.named;
                session.navDepth = 1;
                session.navTaps = 1;
                session.lastNavTapAt = now;
                session.tapEndedAt = SystemClock.uptimeMillis();
                session.chatTapScreen = screenNavSignature(shown);
                session.chatTapControl = "its notification";
                // From the wait for offers there is no other way in.
                if (idle) session.chatRetaps = 1;
            } catch (PendingIntent.CanceledException | RuntimeException refused) {
                DiagnosticLog.log(this, "messages", "Dasher's message notification did not open ("
                        + refused.getClass().getSimpleName() + ")");
                if (idle || session.nameless) {
                    cancelMessageSend("no_chat_button (its notification was refused)", false);
                    return;
                }
            }
        }
        scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
    }

    /** The reply went, or stopped before Send: once more at most, never after its words were in a box. */
    private void thanksEnded(CustomerMessageSender.Session session, boolean sent, String reason) {
        Thanks due = thanksDue;
        if (sent) {
            thanked.put(session.recipientKey(), SystemClock.uptimeMillis());
            if (!session.chatPerson.isEmpty()) thanked.put(session.chatPerson, SystemClock.uptimeMillis());
            dropThanks("");
        } else if (due != null && (due.tries >= THANKS_TRIES || session.filledText || reason.startsWith("wrong_chat"))) {
            dropThanks("");
        }
    }

    // ---- The message after a drop-off (0.7.63) ----

    /** A drop-off Dasher's last page of was read, or one that is over with its message still to go. In memory only. */
    private static final class Dropped {
        final String name;
        final CustomerMessages.Prompt prompt;
        long at;
        int tries;

        Dropped(String name, CustomerMessages.Prompt prompt, long at) {
            this.name = name;
            this.prompt = prompt;
            this.at = at;
        }
    }

    private Dropped dropSeen;
    private Dropped dropDue;
    /** Who has had it (lower case), and when: once each. */
    private final java.util.Map<String, Long> dropDone = new java.util.HashMap<>();
    private final java.util.Map<String, PendingIntent> chatOpens = new java.util.HashMap<>();
    private final Runnable dropTick = this::dropLook;
    /** Times Dasher's own list held no chat of a customer already delivered to; then it is not opened for it again. */
    private int dropNoWay;
    private int dropBacks;
    private static final long DROP_LOOK_MS = 700L;
    private static final long DROP_SEEN_MS = 3 * 60_000L;
    /** Later than this it is no news. */
    private static final long DROP_WITHIN_MS = 3 * 60_000L;
    private static final int DROP_TRIES = 2;
    private static final int DROP_NO_WAY_MOST = 2;

    private boolean dropsOn() {
        return dashFlowReady() && DashAutomationStore.autoSends(this)
                && CustomerMessageStore.load(this).stageEnabled(CustomerMessages.Stage.DROP_OFF);
    }

    /** Scanner thread, each read: Dasher's last page of a drop-off, then whatever says that it is over. */
    private void noteDropOff(List<String> labels, long now) {
        if (DropOff.finishing(labels)) {
            if (!messageTracker.isActive() || !messageTracker.hasLeftPickup() || !dropsOn()) return;
            String name = messageTracker.customerFirstName();
            if (dropSeen != null && dropSeen.name.equalsIgnoreCase(name)) {
                dropSeen.at = now;
                return;
            }
            Long done = dropDone.get(name.toLowerCase(Locale.US));
            if (name.isEmpty() || (done != null && now - done < 60 * 60_000L)) return;
            CustomerMessages.Prompt prompt = messageTracker.delivered(now, CustomerMessages.currentLocalHour(),
                    CustomerMessageStore.load(this));
            if (prompt != null && !prompt.message.isEmpty()) {
                dropSeen = new Dropped(name, prompt, now);
                noteLastPage();
            }
            return;
        }
        if (dropSeen == null) return;
        if (now - dropSeen.at > DROP_SEEN_MS) {
            DashSummary.dashStep(this, "drop-off message: not sent, nothing said the drop-off was over", false);
            dropSeen = null;
            return;
        }
        if (!DropOff.over(labels, dropSeen.name)) return;
        dropDue = dropSeen;
        dropSeen = null;
        dropDue.at = now;
        afterDropLines = 0;
        dropOverAt = now;
        DashSummary.dashStep(this, "drop-off over: " + (OfferEvidence.isIdle(labels) ? "waiting for offers"
                : "the next stop shows"), false);
        scanner.removeCallbacks(dropTick);
        scanner.postDelayed(dropTick, DROP_LOOK_MS);
    }

    /** What can be tapped on Dasher's last page of a drop-off (0.7.66), by class and view id: whether a chat is among it. */
    private void noteLastPage() {
        if (!DashSummary.collecting(this)) return;
        StringBuilder out = new StringBuilder();
        try {
            Look look = look();
            if (look == null || look.dasherRoot == null) return;
            java.util.ArrayDeque<AccessibilityNodeInfo> next = new java.util.ArrayDeque<>();
            next.add(look.dasherRoot);
            for (int seen = 0; !next.isEmpty() && seen < 400 && out.length() < 700; seen++) {
                AccessibilityNodeInfo node = next.poll();
                if (node.isVisibleToUser() && hasClickAction(node)) {
                    out.append(out.length() == 0 ? "" : "; ").append(controlShape(node));
                }
                for (int i = 0; i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) next.add(child);
                }
            }
        } catch (RuntimeException gone) {
            return;
        }
        DashTrace.outcome(System.currentTimeMillis(), "drop-off's last page, controls: " + out);
    }

    private void dropGiveUp(String why) {
        dropDue = null;
        scanner.removeCallbacks(dropTick);
        DashSummary.dashStep(this, "drop-off message: not sent, " + why, false);
    }

    /** Each {@link #DROP_LOOK_MS}: from Dasher's wait for offers; on a delivery {@link #maybeAutoStep} starts it. */
    private void dropLook() {
        scanner.removeCallbacks(dropTick);
        Dropped due = dropDue;
        if (stopped || due == null) return;
        long now = SystemClock.uptimeMillis();
        if (!dropsOn()) {
            dropGiveUp("switched off");
            return;
        }
        if (messageSend == null && now - due.at > DROP_WITHIN_MS) {
            dropGiveUp("no quiet moment in 3 minutes (" + gateLogged + ")");
            return;
        }
        scanner.postDelayed(dropTick, DROP_LOOK_MS);
        List<String> shown = sceneLabels;
        if (messageSend != null || shown == null || messageTracker.isActive() || !OfferEvidence.isIdle(shown)) return;
        if (!DashDecision.thanksGate(dashSituation(shown, now), true).goes()) return;
        DasherPlace place = placeNow();
        if (place != null && place.dasherActive) startDropMessage(shown, true, now);
    }

    /**
     * By their last message's notification, else by Current dash's chat list from the next delivery, else by whatever
     * chat control Dasher's wait for offers has. Their name in the chat's title decides, as for every message.
     */
    private boolean startDropMessage(List<String> shown, boolean idle, long now) {
        Dropped due = dropDue;
        if (due == null || messageSend != null) return false;
        PendingIntent open = chatOpens.get(due.name.toLowerCase(Locale.US));
        if (open == null && dropNoWay >= DROP_NO_WAY_MOST) {
            dropGiveUp("Dasher lists no chat of a finished delivery");
            return false;
        }
        // On to another order with no notification of theirs (0.7.71): Dasher's list holds only the chats of the orders
        // under way, and looking there held the next customer's hello back 6 s.
        if (open == null && !idle) {
            dropGiveUp("no way to their chat from the next order");
            return false;
        }
        due.tries++;
        dropBacks = 0;
        startSend(due.prompt, due.name, "", CustomerMessageStore.load(this), now, true, false);
        CustomerMessageSender.Session session = messageSend;
        if (session == null) return false;
        session.delivered = true;
        session.dashForced = true;
        DashSummary.dashStep(this, "drop-off message: starts " + (open != null ? "by their message's notification"
                : idle ? "from the wait for offers" : "from the next stop"), false);
        if (open != null) {
            try {
                ownChatTapAt = now;
                ownTapSender.send(open, DasherOwnIntent.options(false));
                session.openedChatNav = true;
                session.threadNamed = true;
                session.navDepth = 1;
                session.navTaps = 1;
                session.lastNavTapAt = now;
                session.tapEndedAt = SystemClock.uptimeMillis();
                session.chatTapScreen = screenNavSignature(shown);
                session.chatTapControl = "its notification";
                session.chatRetaps = 1;
            } catch (PendingIntent.CanceledException | RuntimeException refused) {
                chatOpens.remove(due.name.toLowerCase(Locale.US));
                DiagnosticLog.log(this, "messages", "Dasher's message notification did not open ("
                        + refused.getClass().getSimpleName() + ")");
            }
        }
        scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
        return true;
    }

    /** It went, or stopped: again only when you or an offer came between and nothing was entered. */
    private void dropEnded(CustomerMessageSender.Session session, boolean sent, String reason, long now) {
        Dropped due = dropDue;
        if (sent) {
            if (due != null) dropDone.put(due.name.toLowerCase(Locale.US), now);
            dropNoWay = 0;
            dropDue = null;
            scanner.removeCallbacks(dropTick);
            return;
        }
        if (due == null) return;
        boolean between = reason.startsWith("user") || reason.startsWith("offer") || reason.startsWith("left_dasher")
                || reason.startsWith("screen_off");
        boolean byNotice = session.chatTapControl.equals("its notification");
        if (byNotice && !between) chatOpens.remove(due.name.toLowerCase(Locale.US));
        if (session.filledText || due.tries >= DROP_TRIES || !(between || byNotice) || reason.startsWith("wrong_chat")) {
            if (reason.startsWith("no_chat_button")) dropNoWay++;
            dropDue = null;
            scanner.removeCallbacks(dropTick);
        }
        // Left on a page the app opened, with no delivery under way whose steps would leave it.
        if (!between && !messageTracker.isActive()) scanner.postDelayed(this::dropLeave, 700L);
    }

    private void dropLeave() {
        long now = SystemClock.uptimeMillis();
        List<String> shown = sceneLabels;
        if (stopped || messageSend != null || messageTracker.isActive() || dropBacks >= 2 || shown == null
                || userTapAt > ownChatTapAt || offerOnScreen || !phoneReadable() || OfferEvidence.isIdle(shown)
                || !(chatInFront(now) || CustomerMessageSender.isChatOrInboxScreen(shown)
                        || CustomerMessages.isCurrentDashScreen(shown))) return;
        dropBacks++;
        performGlobalBackForChat(now);
        scanner.postDelayed(this::dropLeave, 1_200L);
    }

    /** Since when GPS has shown the phone not moving (0.7.1), or -1. */
    private long parkedSince = -1;
    /** How long the phone must stay still by GPS before a message goes over Dasher's directions (0.7.1). */
    private static final long PARKED_MS = 2_000L;

    /**
     * Whether GPS shows you parked: a fix at most 10 s old with a speed under 0.8 m/s (under 2 mph), held
     * {@link #PARKED_MS}. No fix or no speed is never parked.
     */
    private boolean parkedForMessage(long now) {
        DeliveryLocation.Proximity here = deliveryLocation.current(this);
        if (here == null || !here.hasFix || here.fixAgeMs > 10_000L || Float.isNaN(here.speedMps)
                || here.speedMps > 0.8f) {
            parkedSince = -1;
            return false;
        }
        if (parkedSince < 0) parkedSince = now;
        return now - parkedSince >= PARKED_MS;
    }

    /**
     * The automation's next look right after a step ended (0.7.8; the owner: "in general it's step automation is too
     * slow. maybe base it on signals than a guessed delay"): the next step is decided once Dasher's screen has had a
     * moment to redraw, not at the next timed look.
     */
    private void dashFlowSoon(long now) {
        if (stopped || !dashFlowReady() || !messageTracker.isActive()) {
            scheduleDashFlow(now);
            return;
        }
        scanner.removeCallbacks(dashFlowTick);
        dashFlowScheduled = true;
        scanner.postDelayed(dashFlowTick, CustomerMessageSender.NAV_SETTLE_MS);
    }

    /**
     * Every location fix the phone gets, as it gets it (0.7.8): Android's passive provider tells of fixes other apps
     * (Dasher's directions) already asked for, so the arrival is decided on each fix, not on a timed look at the last
     * one. Nothing more is asked of the GPS; the fix is used as {@link DeliveryLocation#currentFix} already used it.
     */
    private android.location.LocationListener fixListener;
    private long fixLookAt = -1;

    private void listenForFixes(boolean on) {
        android.location.LocationManager manager = getSystemService(android.location.LocationManager.class);
        if (manager == null) return;
        if (on && fixListener == null && DeliveryLocation.hasPrecisePermission(this)) {
            android.location.LocationListener listener = fix -> {
                long now = SystemClock.uptimeMillis();
                if (stopped || messageSend != null || (fixLookAt >= 0 && now - fixLookAt < 500L)) return;
                fixLookAt = now;
                scanner.removeCallbacks(dashFlowTick);
                dashFlowScheduled = true;
                scanner.post(dashFlowTick);
            };
            try {
                manager.requestLocationUpdates(android.location.LocationManager.PASSIVE_PROVIDER, 0L, 0f, listener,
                        scanner.getLooper());
                fixListener = listener;
            } catch (SecurityException | IllegalArgumentException refused) {
                fixListener = null;
            }
        } else if (!on && fixListener != null) {
            try {
                manager.removeUpdates(fixListener);
            } catch (RuntimeException ignored) {
                // Already gone with the service.
            }
            fixListener = null;
        }
    }

    /** The automation's watch again in {@link #ARRIVAL_CHECK_MS}, while it may have something to do on this delivery. */
    private void scheduleDashFlow(long now) {
        if (stopped || !dashFlowReady() || !messageTracker.isActive()) {
            listenForFixes(false);
            if (dashFlowScheduled) {
                scanner.removeCallbacks(dashFlowTick);
                dashFlowScheduled = false;
            }
            arrivalSeenSince = -1;
            arrivalSeenMeters = Double.NaN;
            return;
        }
        listenForFixes(true);
        if (dashFlowScheduled) return;
        dashFlowScheduled = true;
        scanner.postDelayed(dashFlowTick, ARRIVAL_CHECK_MS);
    }

    private long arrivalWaitLoggedAt = -1;
    private String arrivalWaitWhy = "";

    /**
     * Why GPS has not started the arrival step yet, every 20 s while it watches (0.6.96; the owner: "it's not auto
     * arriving at store via gps"): fixed words and rounded distances to the store's pin, never a coordinate.
     */
    private void noteArrivalWait(DeliveryLocation.Proximity here, long now) {
        if (arrivalWaitLoggedAt >= 0 && now - arrivalWaitLoggedAt < 20_000L) return;
        String why;
        if (here == null || !here.hasFix) {
            why = "no location fix";
        } else if (!here.pickupKnown) {
            why = "no store pin (its street address not read, or not found)";
        } else if (!here.preciseFix) {
            why = "the fix is not precise";
        } else if (here.arrivedAtPickup()) {
            why = "at the store; waiting to be parked " + (ARRIVAL_DWELL_MS / 1000) + " s"
                    + (phoneReadable() ? "" : " with the screen on and unlocked");
        } else {
            why = Math.round(here.metersFromPickup) + " m from the store's pin, fix ±"
                    + Math.round(here.fixAccuracyMeters) + " m, " + here.fixAgeMs / 1000 + " s old"
                    + (Float.isNaN(here.speedMps) ? "" : ", " + Math.round(here.speedMps * 10) / 10.0 + " m/s");
        }
        arrivalWaitLoggedAt = now;
        arrivalWaitWhy = why;
        if (here != null && !here.pickupKnown) {
            why = "no store pin (" + deliveryLocation.pickupPin() + ")";
            arrivalWaitWhy = why;
            deliveryLocation.lookUpPickupAgain(this, () -> scanner.post(this::refreshMessagePromptForGps));
        }
        DiagnosticLog.log(this, "dashflow", "arrival watch: " + why);
    }

    private String customerExitLeg = "";
    private long customerHereSince = -1;
    private double customerHereMeters = Double.NaN;
    private static final long CUSTOMER_DWELL_MS = 4_000L;
    private static final long CUSTOMER_DOOR_DWELL_MS = 1_500L;
    /** The delivery whose directions showed near the customer's, and whether your leaving them first was noted. */
    private String customerNavLeg = "";

    /**
     * Parked at the customer's (0.7.39; the owner: "it didn't arrive automatically on the last one, at customer
     * house"): Dasher's directions are left, once a customer, so its drop-off screen is what shows. By GPS at the
     * address, or by the directions being at their end with the phone standing still. Nothing on the drop-off screen is
     * tapped: its steps are the owner's.
     */
    private boolean leaveAtCustomer(long now) {
        List<String> shown = screen.area != null ? sceneLabels : null;
        String leg = messageTracker.legKey();
        if (!messageTracker.hasLeftPickup() || leg.equals(customerExitLeg) || shown == null || !directionsShown(shown)) {
            customerHereSince = -1;
            if (shown != null && leg.equals(customerNavLeg) && !leg.equals(customerExitLeg) && DasherScene.showsRoute(shown)) {
                // You were first (0.7.67): how far off and how fast, so the report says what the app was waiting for.
                customerNavLeg = "";
                DeliveryLocation.Proximity at = deliveryLocation.current(this);
                DashSummary.dashStep(this, "at the customer: directions left before the app did", true);
                // Its figures (0.7.71): a step's own line has none.
                DashTrace.outcome(System.currentTimeMillis(), "directions left before the app did"
                        + (at == null || !at.hasFix || !at.destinationKnown ? ", address not placed" : ", "
                        + Math.round(at.metersToDestination / 10) * 10 + " m away, "
                        + (Float.isNaN(at.speedMps) ? "?" : Math.round(at.speedMps * 10) / 10.0) + " m/s"));
            }
            return false;
        }
        DeliveryLocation.Proximity here = deliveryLocation.current(this);
        if (here != null && here.isNearDestination()) customerNavLeg = leg;
        boolean door = here != null && here.atCustomerDoor();
        Double miles = CustomerMessages.extractRemainingMiles(shown);
        boolean still = here != null && here.hasFix && here.fixAgeMs <= DeliveryLocation.ARRIVAL_FIX_MS
                && !Float.isNaN(here.speedMps) && here.speedMps <= DeliveryLocation.ARRIVAL_SPEED_MPS;
        boolean ended = still && !here.isFarFromDestination()
                && (CustomerMessages.navSaysArrived(shown, ARRIVAL_NAV_HERE_MILES)
                        || CustomerMessages.navAtEnd(shown, ARRIVAL_NAV_HERE_MILES));
        boolean there = here != null && (door || here.parkedAtDestination())
                && (miles == null || miles < ARRIVAL_NAV_MILES);
        if (!there && !ended) {
            customerHereSince = -1;
            return false;
        }
        boolean moved = Double.isFinite(customerHereMeters) && Double.isFinite(here.metersToDestination)
                && Math.abs(here.metersToDestination - customerHereMeters) > ARRIVAL_DRIFT_METERS;
        if (customerHereSince < 0 || moved) {
            customerHereSince = now;
            customerHereMeters = here.metersToDestination;
            return false;
        }
        if (now - customerHereSince < (door ? CUSTOMER_DOOR_DWELL_MS : CUSTOMER_DWELL_MS) || !arrivalMayStart(now)) return false;
        customerHereSince = -1;
        customerExitLeg = leg;
        // By their own exit, as at the store (0.7.64): Back made Dasher ask "Are you sure you want to leave this page?" on
        // two of the owner's drop-offs, and the app sat there until they answered. Back only where there is no exit.
        boolean byExit = tapChatControl(directionsExit(), now);
        boolean left = byExit || performGlobalBackForChat(now);
        if (left) directionsFront = false;
        String how = byExit ? "their exit control" : left ? "Back" : "refused";
        DiagnosticLog.log(this, "dashflow", "parked at the customer's (" + (there ? "GPS" : "the directions' end")
                + "): leaving directions, " + how);
        DashSummary.dashStep(this, "at the customer: " + (left ? "directions left, " + how : "directions could not be left"),
                !left);
        return true;
    }

    /** The exit control of Dasher's directions as they stand now, or null; one that says exit before a mere close. */
    private AccessibilityNodeInfo directionsExit() {
        AccessibilityNodeInfo close = null;
        try {
            Look look = look();
            if (look == null || look.split || !look.dasherActive || look.dasherRoot == null) return null;
            java.util.ArrayDeque<AccessibilityNodeInfo> next = new java.util.ArrayDeque<>();
            next.add(look.dasherRoot);
            for (int seen = 0; !next.isEmpty() && seen < 400; seen++) {
                AccessibilityNodeInfo node = next.poll();
                if (CustomerMessageSender.isNavExitButton(node)) {
                    AccessibilityNodeInfo control = hasClickAction(node) ? node : clickTarget(node);
                    if (control != null) {
                        String words = ((node.getText() == null ? "" : node.getText()) + " "
                                + (node.getContentDescription() == null ? "" : node.getContentDescription()) + " "
                                + (node.getViewIdResourceName() == null ? "" : node.getViewIdResourceName()))
                                .toLowerCase(Locale.US);
                        if (words.contains("exit") || words.contains("nav")) return control;
                        if (close == null) close = control;
                    }
                }
                for (int i = 0; i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) next.add(child);
                }
            }
        } catch (RuntimeException gone) {
            return null;
        }
        return close;
    }

    /** Whether the drive to the store is watched by GPS for the arrival step. */
    private boolean arrivalWatchWanted(long now) {
        return dashFlowReady() && messageTracker.isActive() && messageTracker.headingToStore()
                && !messageTracker.arrivalAttempted() && !messageTracker.arrivalWaiting(now)
                && DeliveryLocation.hasPrecisePermission(this);
    }

    /**
     * Every {@link #ARRIVAL_CHECK_MS} on a delivery with the automation on: a step whose stage was still settling, and
     * on the way to the store, the phone's latest fix (nothing of Dasher read): at the store by a fresh precise fix,
     * parked ({@link DeliveryLocation.Proximity#arrivedAtPickup}), in one place ({@link #ARRIVAL_DRIFT_METERS}) for
     * {@link #ARRIVAL_DWELL_MS}, and Dasher's own directions, when they are what shows, not still counting a distance
     * to go ({@link #ARRIVAL_NAV_MILES}): the arrival step starts.
     */
    private void dashFlowCheck() {
        dashFlowScheduled = false;
        if (stopped) return;
        long now = SystemClock.uptimeMillis();
        noteDirectionsStayed(now);
        // Parked is known from before directions open (0.7.21), so a message over them does not start counting then.
        if (dashFlowReady() && messageTracker.dueOverDirections(now)) parkedForMessage(now);
        if (messageSend == null && dashFlowReady() && messageTracker.isActive()
                && strandedAt < 0 && (leaveOwnChat(now) || leaveOwnDash(now))) {
            scheduleDashFlow(now);
            return;
        }
        if (!dashFlowReady() || !messageTracker.isActive()) {
            arrivalSeenSince = -1;
            arrivalSeenMeters = Double.NaN;
            return;
        }
        if (messageSend == null && screen.area != null && (isRouteForMessages()
                || (messageCardHeldForDriving() && messageTracker.dueOverDirections(now)))) {
            maybeAutoStep(sceneLabels, now);
            if (messageSend != null) return;
        }
        // The same store's next order, Dasher asking for Arrived at store again while you stand at its counter
        // (0.6.96): no drive and no GPS to wait for.
        if (messageSend == null && dashFlowReady() && messageTracker.isActive() && messageTracker.headingToStore()
                && messageTracker.pickupLegSameStore() && !messageTracker.arrivalAttempted()
                && !messageTracker.arrivalWaiting(now) && screen.area != null && sceneLabels != null
                && CustomerMessages.showsArriveControl(sceneLabels) && !DasherScene.showsNavigation(sceneLabels)
                && arrivalMayStart(now)) {
            DiagnosticLog.log(this, "dashflow", "the same store's next order asks for Arrived at store again: "
                    + "tapping it now");
            startArrival(deliveryLocation.current(this), now);
            return;
        }
        if (messageSend == null && leaveAtCustomer(now)) {
            scheduleDashFlow(now);
            return;
        }
        if (messageSend == null && arrivalWatchWanted(now)) {
            DeliveryLocation.Proximity here = deliveryLocation.current(this);
            noteArrivalWait(here, now);
            List<String> shown = screen.area != null ? sceneLabels : null;
            Double navMiles = shown == null || !DasherScene.showsNavigation(shown)
                    ? null : CustomerMessages.extractRemainingMiles(shown);
            boolean stillDriving = navMiles != null && navMiles >= ARRIVAL_NAV_MILES;
            // Dasher's own directions say you are there, and the phone is not moving (0.6.98: no arrival step ran in
            // the owner's dash of 18 December 2026, three pickups): the store's pin is not needed.
            boolean navHere = shown != null && (CustomerMessages.navSaysArrived(shown, ARRIVAL_NAV_HERE_MILES)
                    || (directionsShown(shown) && CustomerMessages.navAtEnd(shown, ARRIVAL_NAV_HERE_MILES)))
                    && here != null && here.hasFix
                    && here.fixAgeMs <= DeliveryLocation.ARRIVAL_FIX_MS
                    && (Float.isNaN(here.speedMps) || here.speedMps <= DeliveryLocation.ARRIVAL_SPEED_MPS)
                    && !here.drivenFromPickup();
            // Not while the store's pin, when there is one, is clearly farther: a light down the road from it.
            if (navHere && here.pickupKnown && here.metersFromPickup > ARRIVAL_NAV_PIN_METERS) navHere = false;
            if (navHere && !here.arrivedAtPickup()) {
                if (navHereSince < 0) navHereSince = now;
                if (now - navHereSince >= ARRIVAL_NAV_DWELL_MS && arrivalMayStart(now)) {
                    navHereSince = -1;
                    DiagnosticLog.log(this, "dashflow", "Dasher's directions put you at the store, stopped: "
                            + "the arrival step starts");
                    startArrival(here, now);
                    return;
                }
            } else {
                navHereSince = -1;
            }
            // At the store by GPS 45 s with no arrival step (0.7.8; the owner: "it did not reliably arrive at store
            // automatically"): kept as a problem with why it waits, so the report comes while the dash goes on.
            if (here.arrivedAtPickup()) {
                if (gpsAtStoreSince < 0) gpsAtStoreSince = now;
                if (!gpsAtStoreNoted && now - gpsAtStoreSince >= 45_000L) {
                    gpsAtStoreNoted = true;
                    DashSummary.dashStep(this, "arrival: at the store by GPS 45 s, no arrival step ("
                            + (gateLogged.isEmpty() ? "waiting to be parked" : gateLogged) + ")", true);
                }
            } else if (gpsAtStoreSince >= 0 && !here.arrivedAtPickup()) {
                gpsAtStoreSince = -1;
                gpsAtStoreNoted = false;
            }
            // Dasher behind another app: its step waits there, and goes on at once when you come back to it, walking
            // in or standing, while GPS still has you at the store.
            if (!arrivalAwayLeg.isEmpty() && (!arrivalAwayLeg.equals(messageTracker.legKey())
                    || now - arrivalAwayAt > 10 * 60_000L)) arrivalAwayLeg = "";
            if (!arrivalAwayLeg.isEmpty()) {
                boolean still = here != null && here.hasFix && (here.pickupKnown ? here.isAtPickup()
                        : Float.isNaN(here.speedMps) || here.speedMps <= DeliveryLocation.ARRIVAL_SPEED_MPS);
                if (here != null && here.hasFix && here.pickupKnown && !here.isAtPickup()) arrivalAwayLeg = "";
                else if (still && screen.area != null && !stillDriving && now - arrivalAwayAt >= 1_500L
                        && arrivalMayStart(now)) {
                    startArrival(here, now);
                    return;
                }
                scheduleDashFlow(now);
                return;
            }
            if (arrivalTouchedOff && !here.arrivedAtPickup()) endArrivalTouch();
            if (arrivalTouchedOff) {
                if (!stillDriving && now - arrivalTouchAt >= CustomerMessages.ARRIVAL_TOUCH_RETRY_MS
                        && arrivalMayStart(now)) {
                    startArrival(here, now);
                    return;
                }
                scheduleDashFlow(now);
                return;
            }
            if (here.arrivedAtPickup() && !stillDriving) {
                boolean moved = !Double.isFinite(arrivalSeenMeters)
                        || Math.abs(here.metersFromPickup - arrivalSeenMeters) > ARRIVAL_DRIFT_METERS;
                if (arrivalSeenSince < 0 || moved) {
                    arrivalSeenSince = now;
                    arrivalSeenMeters = here.metersFromPickup;
                } else if (now - arrivalSeenSince >= ARRIVAL_DWELL_MS && arrivalMayStart(now)) {
                    startArrival(here, now);
                    return;
                }
            } else {
                arrivalSeenSince = -1;
                arrivalSeenMeters = Double.NaN;
            }
        }
        scheduleDashFlow(now);
    }

    /**
     * GPS places you at the store: leave the directions and tap Dasher's Arrived at store ({@link #stepArrive}, {@link
     * #arriveAway}); once Dasher shows you at the store, the arrived message follows as a send of its own. Once per
     * pickup.
     */
    /** Since when GPS has placed you at the store on this pickup (-1: not), and whether that wait was kept (0.7.8). */
    private long gpsAtStoreSince = -1;
    private boolean gpsAtStoreNoted;

    /** Your touch stopped this pickup's arrival step, the wait to be parked already done (0.7.27). */
    private volatile boolean arrivalTouchedOff;
    /** The leg whose arrival step another app's window ended, when, and how often (0.7.30). */
    private String arrivalAwayLeg = "";
    private long arrivalAwayAt = -1;
    private int arrivalAways;
    private String arrivalAwaysOf = "";
    /** Your last touch since then; each one starts the {@link CustomerMessages#ARRIVAL_TOUCH_RETRY_MS} again. */
    private volatile long arrivalTouchAt = -1;
    private final Runnable arrivalTouchOver = this::endArrivalTouch;

    private void endArrivalTouch() {
        scanner.removeCallbacks(arrivalTouchOver);
        if (!arrivalTouchedOff) return;
        arrivalTouchedOff = false;
        main.post(syncWatch);
    }

    private void startArrival(DeliveryLocation.Proximity here, long now) {
        endArrivalTouch();
        if (!messageTracker.legKey().equals(arrivalAwaysOf)) {
            arrivalAwaysOf = messageTracker.legKey();
            arrivalAways = 0;
        }
        arrivalAwayLeg = "";
        gpsAtStoreSince = -1;
        gpsAtStoreNoted = false;
        messageTracker.markArrivalAttempted();
        long parked = arrivalSeenSince < 0 ? 0 : now - arrivalSeenSince;
        arrivalSeenSince = -1;
        arrivalSeenMeters = Double.NaN;
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        CustomerMessageSender.Session session = new CustomerMessageSender.Session(CustomerMessages.Stage.ARRIVED, "",
                messageTracker.customerFirstName(), config.dasherName, now);
        session.automatic = true;
        session.startArrive(now);
        messageSend = session;
        messageSendBeganAt = now;
        messageSendWatched = true;
        scanner.removeCallbacks(messageCadenceTick);
        main.post(syncWatch);
        DiagnosticLog.log(this, "dashflow", "at the store by GPS ("
                + Math.round(here.metersFromPickup) + " m, fix ±" + Math.round(here.fixAccuracyMeters)
                + " m, parked " + Math.round(parked / 1000.0) + " s"
                + (Float.isNaN(here.speedMps) ? "" : ", " + Math.round(here.speedMps * 10) / 10.0 + " m/s")
                + "): leaving directions, then Arrived at store");
        syncOverlay();
        scanner.removeCallbacks(messageSendTick);
        messageSendTickScheduled = false;
        scanNow(now, "dash flow arrival");
        if (messageSend != null && !messageSendTickScheduled) {
            scheduleMessageSendTick(CustomerMessageSender.NAV_RECHECK_MS);
        }
    }

    /**
     * The arrival step, Dasher read: its at-store screen ends it (the arrived message comes next); its own
     * turn-by-turn directions are left by their exit control, else Back with Dasher full screen in front ({@link
     * CustomerMessageSender#MAX_ARRIVE_EXITS} at most); its pickup screen gets a tap on Arrived at store ({@link
     * CustomerMessageSender#MAX_ARRIVED_TAPS} at most). Any question Dasher asks after the tap is left to you.
     */
    /** How long the arrival step watches an unknown map screen before taking it for Dasher's directions (0.6.93). */
    private static final long ARRIVE_UNKNOWN_MAP_MS = 3_000L;

    /**
     * What an arrival step that did not end at the store saw, for the next report (0.6.93 at its deadline; from 0.7.8
     * at every such end): fixed words, Dasher's activity, and its controls' view ids, never a label.
     */
    private void logArrivalSaw(Scan scan) {
        DiagnosticLog.log(this, "dashflow", "the step saw: in front "
                + (lastDasherClass == null ? "unknown" : lastDasherClass)
                + "; directions " + CustomerMessageSender.isInAppNavScreen(withParts(scan))
                + ", map " + (scan.prunedMaps > 0) + ", pickup " + CustomerMessages.isPickupScreen(scan.text)
                + ", at store " + CustomerMessages.isAtStoreScreen(scan.text)
                + ", route " + DasherScene.showsRoute(scan.text)
                + ", Arrived control " + (scan.arrivedButton != null)
                + ", Arrived words " + CustomerMessages.showsArriveControl(scan.text)
                + ", exit control " + (scan.navExitButton != null)
                + "; controls " + chatControlShapes(scan));
    }

    private void stepArrive(Scan scan, Look look, long now) {
        CustomerMessageSender.Session session = messageSend;
        if (session == null || !session.arriving) return;
        if (!stopped && !scannerFaulted && !phoneReadable()) {
            holdForScreenOff(now);
            return;
        }
        if (stopped || scannerFaulted || !dashFlowReady()) {
            completeMessageSend("arrive_unavailable");
            return;
        }
        if (session.expired(now)) {
            // What the step saw, for the next report (0.6.93; the owner: "gps didn't exit when I arrived at the
            // restaurant"): fixed words, Dasher's activity, and its controls' view ids, never a label.
            logArrivalSaw(scan);
            completeMessageSend("arrive_deadline");
            return;
        }
        if (PersonalText.hardAccountScreen(scan.text) || OfferEvidence.isIdle(scan.text)
                || OfferEvidence.isDashOver(scan.text) || OfferEvidence.isPreDashHome(scan.text)
                || DasherScene.showsEndDashQuestion(scan.text)) {
            completeMessageSend("arrive_stopped_screen");
            return;
        }
        if (session.arrivedTaps > 0 && closeArrivedNote(scan.text, now)) {
            session.arriveBlankSince = -1;
            scheduleMessageSendTick(300L);
            return;
        }
        // Dasher's order sheet may be a window of its own, the main one showing next to nothing (0.7.37).
        if (scan.arrivedButton == null && !CustomerMessages.isPickupScreen(scan.text)
                && !directionsShown(withParts(scan))) {
            boolean found = false;
            for (Scan other : dasherElsewhere(look)) {
                if (other.arrivedButton == null && !CustomerMessages.isPickupScreen(other.text)) continue;
                scan = other;
                found = true;
                break;
            }
            if (found) {
                if (!session.arriveElsewhere) DiagnosticLog.log(this, "dashflow", "the pickup is in another of "
                        + "Dasher's windows: read there");
                session.arriveElsewhere = true;
            } else if (session.arriveBlankSince < 0) {
                session.arriveBlankSince = now;
            } else if (!session.arriveBlankNoted && now - session.arriveBlankSince >= 4_000L) {
                session.arriveBlankNoted = true;
                logArrivalSaw(scan);
                DiagnosticLog.log(this, "dashflow", "the arrival step finds nothing to tap; " + dasherShows(scan, look));
                DashSummary.dashStep(this, "arrival: nothing to tap found", true);
            } else if (now - session.arriveBlankSince >= 8_000L) {
                // Not sat out to its 40 s (0.7.41): it runs again while GPS has you at the store.
                completeMessageSend("arrive_nothing_to_tap");
                return;
            }
        } else {
            session.arriveBlankSince = -1;
        }
        if (CustomerMessages.isAtStoreScreen(scan.text)) {
            DiagnosticLog.log(this, "dashflow", "Dasher shows you at the store (" + session.arrivedTaps
                    + " tap(s) on Arrived at store, " + session.arriveExits + " way(s) out of directions)");
            completeMessageSend("arrived");
            // The step's reads were its own: the delivery's messages learn of the at-store screen now, so the
            // arrived message follows without waiting for Dasher to change the screen again.
            if (CustomerMessageStore.tracking(this) && Consent.accepted(this) && !offerOnScreen && !readShowsQuestion
                    && !DasherScene.showsNewOffer(scan.text) && !DeclineConfirmation.isSurface(scan.text)) {
                updateMessagePromptFromRoute(scan.text, now);
            }
            return;
        }
        boolean navUp = scan.chatInput == null && directionsShown(withParts(scan));
        // Dasher's directions in a form not recognised by their words (0.6.93: the owner's 0.6.89 arrival read 40 s of
        // screens, none known, and ended with directions still up): a map on Dasher's screen, no pickup screen, no
        // Arrived at store and no message box, for 3 s of the step, counts as its directions.
        if (!navUp && scan.chatInput == null && scan.prunedMaps > 0 && scan.arrivedButton == null
                && !CustomerMessages.isPickupScreen(scan.text) && !CustomerMessages.showsArriveControl(scan.text)
                && !CustomerMessageSender.isChatOrInboxScreen(scan.text)
                && now - session.beganAt >= ARRIVE_UNKNOWN_MAP_MS) {
            if (!session.arriveMapNoted) {
                session.arriveMapNoted = true;
                DiagnosticLog.log(this, "dashflow", "a map screen not known as directions: leaving it as directions");
            }
            navUp = true;
        }
        if (navUp) {
            if (session.arriveExitAt >= 0 && now - session.arriveExitAt < CustomerMessageSender.NAV_SETTLE_MS) {
                scheduleMessageSendTick(CustomerMessageSender.NAV_SETTLE_MS);
                return;
            }
            if (session.arriveExits >= CustomerMessageSender.MAX_ARRIVE_EXITS) {
                logArrivalSaw(scan);
                completeMessageSend("arrive_directions_stayed");
                return;
            }
            String how = null;
            AccessibilityNodeInfo exit = scan.navExitButton;
            if (exit != null && exit.isVisibleToUser() && exit.isEnabled() && hasClickAction(exit)
                    && tapChatControl(exit, now)) {
                how = "its exit control";
            } else if (look != null && !look.split && look.dasherActive && performGlobalBackForChat(now)) {
                how = "Back";
            }
            if (how == null) {
                logArrivalSaw(scan);
                completeMessageSend("arrive_no_way_out");
                return;
            }
            session.arriveExits++;
            session.arriveExitAt = now;
            directionsFront = false;
            DiagnosticLog.log(this, "dashflow", "left Dasher's directions (" + how + ")");
            scheduleMessageSendTick(CustomerMessageSender.NAV_SETTLE_MS);
            return;
        }
        boolean settled = session.arrivedTappedAt < 0
                || now - session.arrivedTappedAt >= CustomerMessageSender.ARRIVED_TAP_SETTLE_MS;
        AccessibilityNodeInfo arrived = scan.arrivedButton;
        boolean pickupShown = CustomerMessages.isPickupScreen(scan.text)
                && !CustomerMessageSender.isChatOrInboxScreen(scan.text);
        boolean offered = arrived != null && arrived.isVisibleToUser() && arrived.isEnabled() && hasClickAction(arrived);
        boolean present = arrived != null || CustomerMessages.showsArriveControl(scan.text);
        // Dasher's own Arrived at store below the fold: brought into view once, so it can be tapped (0.6.88).
        if (pickupShown && arrived != null && !arrived.isVisibleToUser() && !session.arriveRevealTried && settled) {
            session.arriveRevealTried = true;
            if (revealChatControl(arrived, now)) {
                DiagnosticLog.log(this, "dashflow", "brought Arrived at store into view");
                scheduleMessageSendTick(CustomerMessageSender.SCROLL_SETTLE_MS);
                return;
            }
        }
        // Dasher's pickup screen with no Arrived at store at all, out of its directions: Dasher does not place you at
        // the store yet (0.6.88; the owner: "ended gps before I arrived at restaurant"). The step ends, and the
        // directions it left come back.
        if (pickupShown && !present && session.arrivedTaps == 0) {
            boolean exitSettled = session.arriveExitAt < 0
                    || now - session.arriveExitAt >= CustomerMessageSender.NAV_SETTLE_MS;
            if (exitSettled && session.arrivePickupSince < 0) session.arrivePickupSince = now;
            if (session.arrivePickupSince >= 0
                    && now - session.arrivePickupSince >= CustomerMessageSender.ARRIVED_LOOK_MS) {
                logArrivalSaw(scan);
                completeMessageSend("arrive_not_offered (Dasher shows no Arrived at store)");
                return;
            }
        } else {
            session.arrivePickupSince = -1;
        }
        if (offered && settled && session.arrivedTaps < CustomerMessageSender.MAX_ARRIVED_TAPS && pickupShown) {
            if (!tapChatControl(arrived, now)) {
                completeMessageSend("arrive_tap_refused");
                return;
            }
            session.arrivedTaps++;
            arrivedTapLeg = messageTracker.legKey();
            arrivedTapAt = now;
            session.arrivedTappedAt = now;
            DiagnosticLog.log(this, "dashflow", "tapped Arrived at store (" + session.arrivedTaps + " of "
                    + CustomerMessageSender.MAX_ARRIVED_TAPS + ")");
            scheduleMessageSendTick(CustomerMessageSender.ARRIVED_TAP_SETTLE_MS);
            return;
        }
        if (session.arrivedTaps > 0 && settled && !session.arriveMapNoted) {
            session.arriveMapNoted = true;
            logArrivalSaw(scan);
        }
        if (settled && session.arrivedTaps >= CustomerMessageSender.MAX_ARRIVED_TAPS) {
            logArrivalSaw(scan);
            completeMessageSend("arrive_gave_up (Dasher still shows Arrived at store)");
            return;
        }
        scheduleMessageSendTick(CustomerMessageSender.NAV_RECHECK_MS);
    }

    /**
     * The arrival step, Dasher not readable in front: a navigation app (Google Maps, Waze) in front gives way to
     * Dasher's launcher, as its icon opens it, once; any other app in front ends the step, so Dasher is never pulled
     * over it. Only the app's package is asked, never its words, and it is never logged.
     */
    private void arriveAway(Look look, long now) {
        CustomerMessageSender.Session session = messageSend;
        if (session == null || !session.arriving) return;
        if (session.expired(now)) {
            completeMessageSend("arrive_deadline");
            return;
        }
        AccessibilityWindowInfo active = look == null ? null : look.activeApp;
        if (!session.arriveAwayNoted && now - session.beganAt >= 4_000L) {
            session.arriveAwayNoted = true;
            DiagnosticLog.log(this, "dashflow", "the arrival step cannot read Dasher: "
                    + (coverNoted.isEmpty() ? active == null ? "no app is active" : isOwnWindow(active.getId())
                            ? "Offer Filter's own window is active" : "another window is active" : coverNoted)
                    + " (" + readWin + ")");
            DashSummary.dashStep(this, "arrival: Dasher not readable", true);
        }
        if (active == null || isOwnWindow(active.getId())) return;
        AccessibilityNodeInfo root;
        try {
            root = look.roots.containsKey(active) ? look.roots.get(active) : windowRoot(active, true);
        } catch (RuntimeException gone) {
            root = null;
        }
        CharSequence named = root == null ? null : root.getPackageName();
        if (named == null) return;
        String pkg = named.toString();
        if (DasherLaunch.DASHER_PACKAGE.equals(pkg) || getPackageName().equals(pkg)) return;
        if (!Peek.NAVIGATION.contains(pkg)) {
            completeMessageSend("arrive_other_app");
            return;
        }
        if (session.dasherOpened || !phoneReadable()) return;
        Intent dasher = DasherLaunch.launcher(this);
        if (dasher == null) {
            completeMessageSend("arrive_no_dasher");
            return;
        }
        dasher.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        session.dasherOpened = true;
        watchLaunch(LAUNCH_DASH_FLOW);
        try {
            startActivity(dasher);
            DiagnosticLog.log(this, "dashflow", "brought Dasher back over a navigation app");
        } catch (RuntimeException refused) {
            DiagnosticLog.log(this, "dashflow", "Android would not bring Dasher back ("
                    + refused.getClass().getSimpleName() + ")");
            completeMessageSend("arrive_launch_refused");
        }
    }

    // ---- A send or step the screen going off stopped (0.6.88) ----

    private boolean hasHeld() {
        return heldSend != null || heldDirections != null || heldAutomatic;
    }

    /**
     * The screen went off, or the phone locked, with a send or a dash step under way (0.6.88; the owner: "it waited for
     * me to manually hit send when arrived at restaurant and failed to send successfully. i think I turned off the
     * screen. can it work like that?"). Nothing of Dasher can be read or tapped with the screen off, and the app never
     * wakes or unlocks the phone, so it stops here, quietly, and is held: a send you approved is made as approved once
     * the phone is back, an automatic step is due again (its card is not shown for it), and directions a step was about
     * to open open then. A message already sent stays sent. An arrival step stops; the next may run later.
     */
    private void holdForScreenOff(long now) {
        CustomerMessageSender.Session session = messageSend;
        if (session == null) return;
        // A new order's acknowledgement is not held: it stops (0.6.98).
        if ((session.newOrder || session.delivered) && !session.tappedSend) {
            cancelMessageSend("screen_off", false);
            return;
        }
        if (session.arriving) {
            boolean acted = session.arriveExits > 0 || session.arrivedTaps > 0 || session.dasherOpened;
            completeMessageSend(acted ? "arrive_screen_off" : "arrive_paused (the screen went off)");
            return;
        }
        if (session.navigating) {
            boolean up = session.navFirstSeenAt >= 0;
            completeMessageSend(up ? "nav_open (the screen went off)" : "nav_paused (the screen went off)");
            if (!up && session.wantsDirections) holdDirections(session.stage, now);
            return;
        }
        if (session.tappedSend) {
            completeMessageSend("return_screen_off");
            if (session.wantsDirections) holdDirections(session.stage, now);
            return;
        }
        clearTransientClipboard(session);
        messageSend = null;
        messageSendWatched = false;
        messageSendTickScheduled = false;
        scanner.removeCallbacks(messageSendTick);
        main.post(syncWatch);
        if (session.automatic) {
            messageTracker.unmarkAutoHandled(session.stage);
            forgetCutLook(session);
            heldAutomatic = true;
        } else {
            CustomerMessages.Prompt prompt = new CustomerMessages.Prompt(session.stage, "", "", session.text, 0, 1,
                    false, session.recipient);
            heldSend = new HeldSend(prompt, session.recipient, session.recipientInitial, session.nameless,
                    session.wantsDirections);
        }
        heldSince = now;
        heldReadableSince = -1;
        DiagnosticLog.log(this, session.automatic ? "dashflow" : "messages", "paused: the screen went off before "
                + "Send (stage=" + session.stage.name() + "); it goes once the phone is unlocked");
        DashSummary.dashStep(this, dashStepName(session) + ": held (the screen went off)", false);
    }

    /** A stopped send's look on Current dash may be made again by its next try, unless it was finished (0.7.29). */
    private void forgetCutLook(CustomerMessageSender.Session session) {
        if (session.stage == CustomerMessages.Stage.ARRIVED) arrivedLookLeg = "";
        if (session.dashDoneAt < 0) dashLookLeg = "";
    }

    /**
     * Your touch stopped a step (0.6.98; the owner's 0.6.95 dash: the hello's way back, directions twice and the
     * arrived message each ended by a touch, and nothing picked them up again). It is held as for a screen-off and
     * picks up once you leave the phone alone {@link #TOUCH_QUIET_MS} with Dasher's delivery screen in front:
     * directions still due open (not when you opened them, or any navigation is up); an automatic message not yet
     * sent is decided again from what Dasher then shows, once per stage and customer (a second touch leaves its card).
     */
    private void holdForTouch(CustomerMessageSender.Session session, boolean directions, long now) {
        if (session == null || !dashFlowReady() || hasHeld()) return;
        // Per delivery too (0.7.17): with no names shown, one order's held hello used up the next one's.
        String who = messageTracker.deliverySeed() + ":"
                + messageTracker.customerFirstName().toLowerCase(java.util.Locale.US);
        if (!who.equals(touchHeldFor)) {
            touchHeld.clear();
            touchHeldFor = who;
        }
        if (directions) {
            heldDirections = session.stage;
        } else {
            // Three times for a stage from 0.7.20 (once before): a second touch at the counter left it for good.
            if (!session.automatic || java.util.Collections.frequency(touchHeld, session.stage) >= 3) return;
            touchHeld.add(session.stage);
            messageTracker.unmarkAutoHandled(session.stage);
            forgetCutLook(session);
            heldAutomatic = true;
        }
        heldSince = now;
        heldQuietMs = TOUCH_QUIET_MS;
        heldReadableSince = now;
        heldLastTouchAt = now;
        DiagnosticLog.log(this, "dashflow", "your touch stopped the " + (directions ? "directions" : session.stage.name()
                + " message") + ": it picks up once the phone is left alone " + TOUCH_QUIET_MS / 1000.0 + " s");
        heldPhoneBack(now);
    }

    private void holdDirections(CustomerMessages.Stage stage, long now) {
        heldDirections = stage;
        heldSince = now;
        heldReadableSince = -1;
        DiagnosticLog.log(this, "dashflow", "paused: the screen went off before directions opened; they open once "
                + "the phone is unlocked");
    }

    /** The phone is unlocked again: a held step waits for {@link #HELD_QUIET_MS} without a touch of yours. */
    private void heldPhoneBack(long now) {
        if (!hasHeld()) return;
        if (heldReadableSince < 0) heldReadableSince = now;
        if (heldQuietMs == HELD_QUIET_MS) heldLastTouchAt = -1;
        if (!heldWatched) {
            heldWatched = true;
            main.post(syncWatch);
        }
        scanner.removeCallbacks(heldTick);
        scanner.postDelayed(heldTick, heldQuietMs);
    }

    /**
     * One of Dasher's chat, chat list or Current dash that the app opened and did not leave (0.7.47; the owner: "it
     * sent message and then just sat at the chat screen"): a touch, or the way back's own limits, ended the step there.
     * What followed knew only a chat left before its message was sent. Left again here, whichever of them it is and
     * whatever ended the step, once the phone is alone {@link #TOUCH_QUIET_MS}: since when (uptime, or -1), your last
     * touch, the Backs it may still press, and whether the message had gone.
     */
    private volatile long strandedAt = -1;
    private volatile long strandedTouchAt = -1;
    private int strandedBacks;
    private boolean strandedSent;
    private final Runnable strandedTick = this::leaveStranded;

    private void strand(CustomerMessageSender.Session session, boolean sent, long now) {
        if (session.arriving || session.text.isEmpty() || !dashFlowReady()
                || !(session.openedChatNav || session.viaDash || (sent && session.wantsDirections))) return;
        strandedAt = now;
        strandedTouchAt = now;
        strandedBacks = 4;
        strandedSent = sent;
        main.post(syncWatch);
        scanner.removeCallbacks(strandedTick);
        scanner.postDelayed(strandedTick, TOUCH_QUIET_MS);
    }

    private void endStranded(String word) {
        if (strandedAt < 0) return;
        strandedAt = -1;
        scanner.removeCallbacks(strandedTick);
        main.post(syncWatch);
        if (word.isEmpty()) return;
        DiagnosticLog.log(this, "dashflow", "left open by a step: " + word);
        DashSummary.dashStep(this, "left open by a step: " + word, false);
    }

    private void leaveStranded() {
        if (strandedAt < 0) return;
        long now = SystemClock.uptimeMillis();
        if (stopped || scannerFaulted || !dashFlowReady() || messageSend != null) {
            endStranded("");
            return;
        }
        // After the message, a tap of your own on Dasher later than the touch that stopped it: you are using it.
        if (strandedSent && userTapAt > strandedAt + 1_000L) {
            endStranded("yours, you tapped Dasher");
            return;
        }
        if (now - strandedAt > TOUCH_HELD_MS) {
            endStranded("no delivery screen in " + TOUCH_HELD_MS / 1000 + " s");
            return;
        }
        scanner.removeCallbacks(strandedTick);
        long quiet = now - strandedTouchAt;
        if (quiet < TOUCH_QUIET_MS) {
            scanner.postDelayed(strandedTick, TOUCH_QUIET_MS - quiet);
            return;
        }
        // Read now, never Back on what an older read showed.
        if (phoneReadable()) scanNow(now, "a screen left open by a step");
        if (strandedAt < 0 || messageSend != null) {
            endStranded("");
            return;
        }
        List<String> shown = sceneLabels;
        if (phoneReadable() && screen.area != null && !offerOnScreen && !readShowsQuestion && decliningOffer == null
                && shown != null && !keyboardListed()) {
            boolean chat = chatInFront(now) || CustomerMessageSender.isChatOrInboxScreen(shown)
                    || CustomerMessageSender.isChatOverlayOrInbox(shown);
            if (!chat && !CustomerMessages.isCurrentDashScreen(shown)) {
                if (DasherScene.showsRoute(shown) || messageCardHeldForDriving()) {
                    endStranded(strandedBacks < 4 ? "left, back to the delivery" : "");
                    return;
                }
            } else if (strandedBacks <= 0) {
                endStranded("still up after 4 Backs");
                return;
            } else {
                strandedBacks--;
                performGlobalBackForChat(now);
            }
        }
        scanner.postDelayed(strandedTick, 1_000L);
    }

    /** Ends the wait for a held step, whatever it held. */
    private void endHeld() {
        heldQuietMs = HELD_QUIET_MS;
        heldSend = null;
        heldDirections = null;
        heldAutomatic = false;
        heldSince = -1;
        heldReadableSince = -1;
        scanner.removeCallbacks(heldTick);
        if (heldWatched) {
            heldWatched = false;
            main.post(syncWatch);
        }
    }

    /**
     * The held step picks up (scanner thread): the phone unlocked {@link #HELD_QUIET_MS} with no touch of yours since,
     * Dasher's delivery screen in front with no offer, question or decline. A send you approved goes first, as
     * approved, while it is still current; directions next; an automatic step is decided again from what Dasher now
     * shows ({@link CustomerMessages.Tracker#autoStep}).
     */
    private void resumeHeld() {
        if (stopped || scannerFaulted || !hasHeld()) {
            endHeld();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (heldQuietMs == TOUCH_QUIET_MS && heldSince >= 0 && now - heldSince > TOUCH_HELD_MS) {
            DiagnosticLog.log(this, "dashflow", "the step your touch stopped is left to you: "
                    + TOUCH_HELD_MS / 1000 + " s without Dasher's delivery screen quiet in front");
            endHeld();
            return;
        }
        if (heldSince >= 0 && now - heldSince > HELD_SEND_MS) {
            DiagnosticLog.log(this, "messages", "held step not resumed: the phone stayed off "
                    + HELD_SEND_MS / 60_000 + " min");
            endHeld();
            return;
        }
        if (!phoneReadable() || heldReadableSince < 0) {
            heldReadableSince = -1;
            if (heldWatched) {
                heldWatched = false;
                main.post(syncWatch);
            }
            return;
        }
        // Directions up (0.7.21): the message is decided again over them, not only once the delivery screen is back.
        if (heldAutomatic && messageSend == null && messageCardHeldForDriving()
                && messageTracker.dueOverDirections(now)) {
            endHeld();
            dashFlowSoon(now);
            return;
        }
        long quietSince = Math.max(heldReadableSince, heldLastTouchAt);
        if (now - quietSince < heldQuietMs) {
            scanner.removeCallbacks(heldTick);
            scanner.postDelayed(heldTick, heldQuietMs - (now - quietSince));
            return;
        }
        if (messageSend != null || !CustomerMessageStore.tracking(this) || !Consent.accepted(this)) {
            endHeld();
            return;
        }
        List<String> shown = sceneLabels;
        // The chat the app had opened when your touch stopped it (0.7.17; the owner: "it went to the dash chat screen but
        // just sat there"): left again once you leave the phone alone, never with the keyboard up (you may be writing),
        // so the step is decided again from the delivery screen. Since 0.7.47 leaveStranded does it.
        if (heldAutomatic && chatInFront(now)) {
            scanner.removeCallbacks(heldTick);
            scanner.postDelayed(heldTick, 1_000L);
            return;
        }
        if (screen.area == null || !isRouteForMessages() || offerOnScreen || readShowsQuestion
                || decliningOffer != null || shown == null || CustomerMessageSender.isChatOrInboxScreen(shown)
                || DasherScene.showsNewOffer(shown) || DeclineConfirmation.isSurface(shown)) {
            noteGate("the held step: Dasher's delivery screen is not in front, or something is over it");
            scanner.removeCallbacks(heldTick);
            scanner.postDelayed(heldTick, 1_000L);
            return;
        }
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        HeldSend held = heldSend;
        CustomerMessages.Stage directions = heldDirections;
        boolean automatic = heldAutomatic;
        long since = heldSince;
        endHeld();
        if (held != null) {
            String current = messageTracker.customerFirstName();
            boolean stale = !held.recipient.isEmpty() && !current.isEmpty()
                    && !held.recipient.equalsIgnoreCase(current);
            if (stale || messageTracker.sentStage(held.prompt.stage) || !messageTracker.stillCurrent(held.prompt.stage)) {
                DiagnosticLog.log(this, "messages", "held message not sent: stage=" + held.prompt.stage.name()
                        + (stale ? " (the customer changed)" : " (the delivery moved on)"));
                return;
            }
            startSend(held.prompt, held.recipient, held.initial, config, now, false, held.directions);
            if (messageSend != null && held.nameless) {
                messageSend.nameless = true;
                messageSend.earlier = earlierCustomers(now);
            }
            DiagnosticLog.log(this, "messages", "held message resumed: the phone is back (stage="
                    + held.prompt.stage.name() + ")");
            scanNow(now, "customer message send");
            if (messageSend != null && !messageSendTickScheduled) {
                scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
            }
            return;
        }
        if (directions != null) {
            if (dashFlowReady() && !messageCardHeldForDriving() && since >= 0 && now - since <= HELD_DIRECTIONS_MS) {
                startDirections(directions, now, "held while the screen was off", true);
            }
            return;
        }
        if (automatic) maybeAutoStep(shown, now);
    }

    private void onMessageStageCycleRequested() {
        if (stopped) return;
        scanner.post(() -> {
            if (stopped || !CustomerMessageStore.enabled(this)) return;
            messagePrompt = messageTracker.cycleStage(SystemClock.uptimeMillis(),
                    CustomerMessages.currentLocalHour(), CustomerMessageStore.load(this));
            syncOverlay();
        });
    }

    /**
     * Skip on the card: the stage's message is not sent (as the card's ✕ did before 0.6.84). Skipping the picked-up
     * message with dash flow automation on still opens Dasher's GPS directions, as sending it would.
     */
    private void onMessageSkipRequested(CustomerMessages.Prompt prompt) {
        if (stopped) return;
        scanner.post(() -> {
            if (stopped) return;
            long now = SystemClock.uptimeMillis();
            messageTracker.dismiss(prompt == null ? null : prompt.stage);
            messagePrompt = null;
            if (prompt != null) {
                DiagnosticLog.log(this, "messages", "customer message skipped: stage=" + prompt.stage.name());
            }
            boolean stepStage = prompt != null && (prompt.stage == CustomerMessages.Stage.ON_THE_WAY
                    || (prompt.stage == CustomerMessages.Stage.GREETING && messageTracker.headingToStore()));
            if (stepStage && messageSend == null
                    && DashAutomationStore.enabled(this) && CustomerMessageStore.tracking(this)
                    && Consent.accepted(this) && isRouteForMessages()
                    && !offerOnScreen && !readShowsQuestion && decliningOffer == null
                    && (sceneLabels == null || !DasherScene.showsNewOffer(sceneLabels))) {
                if (prompt.stage == CustomerMessages.Stage.GREETING) {
                    startDirections(CustomerMessages.Stage.GREETING, now, "the hello was skipped", true);
                } else {
                    startDirectionsOnly(now);
                }
            }
            scheduleMessageCadence(now);
            syncOverlay();
        });
    }

    /** The card's Send and Skip back on after a tap that sent nothing, while the same suggestion stays shown. */
    private void messageCardReady() {
        onMain(() -> {
            DasherOverlay shown = overlay;
            MessagePromptCard card = shown == null ? null : shown.messageCard();
            if (card != null) card.ready();
        });
    }

    private void onMessageManualOpenRequested() {
        if (stopped) return;
        scanner.post(() -> {
            if (stopped || !CustomerMessageStore.enabled(this) || !Consent.accepted(this)) return;
            if (!isRouteForMessages() || messageSend != null) return;
            messagePrompt = messageTracker.openManual(SystemClock.uptimeMillis(),
                    CustomerMessages.currentLocalHour(), CustomerMessageStore.load(this));
            syncOverlay();
        });
    }

    private void scheduleMessageSendTick(long delayMs) {
        if (stopped || messageSend == null) return;
        scanner.removeCallbacks(messageSendTick);
        messageSendTickScheduled = true;
        scanner.postDelayed(messageSendTick, Math.max(100L, delayMs));
    }

    /**
     * When the soft keyboard (IME) is open over Dasher's chat screen on Android 15/16, the IME window can briefly
     * hold active focus so {@link #see} returns a null Dasher root. For an in-flight customer message send only
     * (never for offer reading or declining), recover Dasher's front-most application window when an IME window is
     * present and no system surface or other app is active.
     */
    private AccessibilityNodeInfo dasherRootUnderIme(Look look) {
        if (look == null || look.windows == null || look.split) return null;
        boolean imePresent = false;
        AccessibilityWindowInfo topApp = null;
        for (AccessibilityWindowInfo window : look.windows) {
            int type = window.getType();
            if (type == AccessibilityWindowInfo.TYPE_SYSTEM && window.isActive()) return null;
            if (type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) imePresent = true;
            if (type == AccessibilityWindowInfo.TYPE_APPLICATION && !isOwnWindow(window.getId())) {
                if (window.isActive() && !dasherWindowIds.contains(window.getId())) {
                    AccessibilityNodeInfo activeOther = look.roots.containsKey(window) ? look.roots.get(window)
                            : windowRoot(window, true);
                    if (activeOther != null && !isDasher(activeOther)) return null;
                }
                if (topApp == null || window.getLayer() > topApp.getLayer()) topApp = window;
            }
        }
        if (!imePresent || topApp == null) return null;
        AccessibilityNodeInfo root = look.roots.containsKey(topApp) ? look.roots.get(topApp)
                : windowRoot(topApp, true);
        return isDasher(root) ? root : null;
    }

    /**
     * Dasher's other windows (its sheets and dialogs), front-most first, two at most: never an offer, its question or
     * an account screen.
     */
    private List<Scan> dasherElsewhere(Look look) {
        List<Scan> found = new ArrayList<>();
        if (look == null || look.windows == null) return found;
        List<AccessibilityWindowInfo> others = new ArrayList<>();
        for (AccessibilityWindowInfo window : look.windows) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || isOwnWindow(window.getId())
                    || window == look.dasherWindow
                    || (look.dasherWindow == null && look.dasherActive && window.isActive())) continue;
            others.add(window);
        }
        others.sort((a, b) -> Integer.compare(b.getLayer(), a.getLayer()));
        for (AccessibilityWindowInfo window : others) {
            if (found.size() >= MAX_CONFIRM_WINDOWS) break;
            AccessibilityNodeInfo root = look.roots.containsKey(window) ? look.roots.get(window)
                    : windowRoot(window, true);
            if (root == null || !isDasher(root)) continue;
            Scan one = read(root, MAX_SCAN_NODES, null);
            if (PersonalText.hardAccountScreen(one.text) || one.accept != null || one.decline != null
                    || one.acceptLabel || one.declineLabel || DasherScene.showsNewOffer(one.text)
                    || DeclineConfirmation.isSurface(one.text)) continue;
            found.add(one);
        }
        return found;
    }

    /** What Dasher shows, window by window, in its own words only ({@link NameTrail#steps}). */
    private String dasherShows(Scan scan, Look look) {
        StringBuilder out = new StringBuilder("in front ").append(dasherFront.isEmpty() ? "?" : dasherFront)
                .append(": ").append(NameTrail.steps(scan.text));
        for (Scan other : dasherElsewhere(look)) {
            out.append(" || another window: ").append(NameTrail.steps(other.text)).append(" [")
                    .append(chatControlShapes(other)).append(']');
        }
        return out.toString();
    }

    /**
     * The app tapped Dasher's chat control and no chat came (0.7.37; the owner's dash of 23 December 2026: three
     * hellos each sat on an unchanged screen to the 18 s deadline): tapped once more, then given up in seconds, with
     * what Dasher showed. True when this read is done.
     */
    /**
     * The screen a message failed on, kept with the decisions (0.7.40; the owner: "i thought you said you were logging
     * properly so you could learn the interface of the app"): every control of each of Dasher's windows, by class, view
     * id, its words from the fixed list, and whether it takes a tap. No name, address or message is ever in it.
     */
    private void noteChatScreen(Scan scan, Look look, String why) {
        if (!DashSummary.collecting(this)) return;
        StringBuilder out = new StringBuilder("chat screen, ").append(why).append(": ")
                .append(dasherFront.isEmpty() ? "?" : dasherFront).append(" [").append(chatControlMap(scan)).append(']');
        for (Scan other : dasherElsewhere(look)) {
            out.append(" || window [").append(chatControlMap(other)).append(']');
        }
        String text = out.length() > 2_000 ? out.substring(0, 2_000) : out.toString();
        DashTrace.outcome(System.currentTimeMillis(), text);
        DiagnosticLog.log(this, "messages", text);
    }

    private static String chatControlMap(Scan scan) {
        StringBuilder out = new StringBuilder();
        int height = 1;
        java.util.LinkedHashSet<AccessibilityNodeInfo> nodes = new java.util.LinkedHashSet<>();
        for (Scan.NavCandidate c : scan.chatButtons) nodes.add(c.node);
        if (scan.chatNotReady != null) nodes.add(scan.chatNotReady);
        if (scan.chatClickables != null) nodes.addAll(scan.chatClickables);
        for (AccessibilityNodeInfo node : nodes) {
            if (out.length() > 1_100) return out + "; …";
            try {
                Rect at = new Rect();
                node.getBoundsInScreen(at);
                CharSequence words = node.getText() != null ? node.getText() : node.getContentDescription();
                if (out.length() > 0) out.append("; ");
                out.append(controlShape(node));
                if (words != null) out.append(" \"").append(NameTrail.step(words.toString())).append('"');
                out.append(" y").append(at.top).append(" h").append(at.height());
                if (!hasClickAction(node)) out.append(" no-tap");
                if (!node.isEnabled()) out.append(" off");
                if (!node.isVisibleToUser()) out.append(" hidden");
                if (CustomerMessageSender.isYourStep(node)) out.append(" yours");
            } catch (RuntimeException gone) {
                out.append("; gone");
            }
        }
        return out + "; chat " + scan.chatButtons.size() + ", names " + CustomerMessages.customerNamesOn(scan.text).size();
    }

    private static final long CHOOSER_AFTER_MS = 300L;
    private static final long DASH_FORCED_AFTER_MS = 2_500L;
    private String legDashNoUse = "";

    /**
     * Whom a message goes to by Current dash on an order of several customers (0.7.43): the hello, true for each, to one
     * after another; "I'm at the store" only when it lists one customer, since it does not say whose order is here.
     */
    private String nextListed(CustomerMessageSender.Session session, List<String> listed) {
        boolean here = session.stage == CustomerMessages.Stage.ARRIVED && (session.hereForAll || !session.hereFor.isEmpty());
        if (!here && session.stage != CustomerMessages.Stage.GREETING) return listed.size() == 1 ? listed.get(0) : "";
        List<String> due = new ArrayList<>();
        for (String name : listed) {
            if (here && !session.hereForAll && !session.hereFor.contains(name.toLowerCase(Locale.US))) continue;
            if (!session.greeted.contains(name.toLowerCase(Locale.US))) due.add(name);
        }
        if (due.isEmpty()) return "";
        if (!session.dashRound) {
            session.dashRound = true;
            session.helloRows = Math.min(due.size(), MAX_STACK_HELLOS);
            if (session.helloRows > 1) {
                stackHelloPrompt = session.storePrompt;
                stackHelloDirections = session.wantsDirections;
                session.wantsDirections = false;
            }
        }
        return due.get(0);
    }

    /**
     * On an order of several customers Dasher's chat button opens a pop-up over the delivery screen instead of a chat
     * (0.7.39: two more windows right after the tap in the owner's report of 23 December 2026; the send went on reading
     * the screen under it until its deadline). The customer the message is for is tapped there, or, with no one named,
     * the first who is none of this dash's earlier ones. Only in a pop-up about messaging; the chat's title is still
     * checked before anything is written.
     */
    private boolean customerChosen(CustomerMessageSender.Session session, Scan scan, Look look, String screenKey,
                                   long now) {
        if (!session.openedChatNav || session.chooserTapped || session.filledText || session.viaDash
                || scan.chatInput != null || session.lastNavTapAt < 0
                || now - session.lastNavTapAt < CHOOSER_AFTER_MS) return false;
        List<Scan> popups = new ArrayList<>();
        if (screenKey.equals(session.chatTapScreen)) popups.addAll(dasherElsewhere(look));
        else if (POPUP_WINDOW.matcher(dasherFront).find()) popups.add(scan);
        for (Scan popup : popups) {
            Scan.NameNode choice = customerChoice(session, popup);
            if (choice == null || !tapChatControl(choice.node, now)) continue;
            ownChatTapAt = now;
            session.forgetChatTitle();
            session.navTaps++;
            session.navDepth++;
            session.lastNavTapAt = now;
            session.tapEndedAt = SystemClock.uptimeMillis();
            session.lastTapScreenKey = "";
            session.lastTapIncrementedDepth = false;
            session.lastNavWasBridge = false;
            session.loneTap = false;
            session.chooserTapped = true;
            session.chooserPerson = choice.name;
            // Each customer it lists gets the message, one chat after another, then directions.
            int customers = customersIn(session, popup);
            if (session.oneStore && session.helloRows <= 1 && session.storePrompt != null && customers > 1) {
                session.helloRows = Math.min(customers, MAX_STACK_HELLOS);
                stackHelloPrompt = session.storePrompt;
                stackHelloDirections = session.wantsDirections;
                session.wantsDirections = false;
            }
            DiagnosticLog.log(this, "messages", "Dasher's chat button asked which customer: "
                    + (choice.name.isEmpty() ? "its only customer" : session.recipient.isEmpty() ? "the first named"
                            : "the one named") + " tapped; it showed " + NameTrail.steps(popup.text));
            scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
            return true;
        }
        return false;
    }

    private static final java.util.regex.Pattern POPUP_WINDOW =
            java.util.regex.Pattern.compile("(?i)modal|dialog|sheet|popup");
    private static final java.util.regex.Pattern MESSAGING_WORDS =
            java.util.regex.Pattern.compile("(?i)\\b(?:message|chat|text|contact)\\b");

    private static int customersIn(CustomerMessageSender.Session session, Scan popup) {
        Set<String> names = new java.util.HashSet<>();
        for (Scan.NavCandidate c : popup.chatButtons) names.add(c.person);
        for (Scan.NameNode one : popup.nameNodes) names.add(one.name);
        names.remove("");
        names.remove(session.self);
        names.removeAll(session.earlier);
        names.removeAll(session.greeted);
        return names.size();
    }

    /** Whom to tap in such a pop-up; null when it is about something else, or does not say. */
    private static Scan.NameNode customerChoice(CustomerMessageSender.Session session, Scan popup) {
        if (popup.chatInput != null) return null;
        boolean messaging = false;
        for (String label : popup.text) messaging |= MESSAGING_WORDS.matcher(label).find();
        if (!messaging) return null;
        List<Scan.NameNode> choices = new ArrayList<>();
        for (Scan.NavCandidate c : popup.chatButtons) {
            if (!c.person.isEmpty()) choices.add(new Scan.NameNode(c.node, c.person));
        }
        for (Scan.NameNode one : popup.nameNodes) {
            AccessibilityNodeInfo target = popup.chatClickTarget(one.node);
            if (target != null) choices.add(new Scan.NameNode(target, one.name));
        }
        String want = (session.recipient.isEmpty() ? session.dashName : session.recipient).toLowerCase(Locale.US);
        Scan.NameNode unnamed = null;
        int unnamedCount = 0;
        for (Scan.NameNode one : choices) {
            if (CustomerMessageSender.isYourStep(one.node) || CustomerMessageSender.isCustomerCallAnchorNode(one.node)
                    || (popup.callAnchor != null && popup.callAnchor.equals(one.node))) continue;
            if (one.name.isEmpty()) {
                if (unnamed == null || !unnamed.node.equals(one.node)) unnamedCount++;
                unnamed = one;
            } else if (want.isEmpty() ? !one.name.equals(session.self) && !session.earlier.contains(one.name)
                    && !session.greeted.contains(one.name) : one.name.equals(want)) {
                return one;
            }
        }
        return want.isEmpty() && unnamedCount == 1 ? unnamed : null;
    }

    private boolean chatNotOpened(CustomerMessageSender.Session session, Scan scan, Look look, String screenKey,
                                  long now) {
        if (!session.openedChatNav || session.filledText || session.titleVerified || session.lastNavTapAt < 0
                || scan.chatInput != null || session.viaDash) return false;
        long since = now - session.lastNavTapAt;
        boolean unchanged = screenKey.equals(session.chatTapScreen) && !ChatControlMemory.chatWindow(dasherFront);
        if (since < (unchanged ? CHAT_TAP_UNANSWERED_MS : CHAT_BOX_LATEST_MS)) return false;
        if (!unchanged && !session.automatic) return false;
        DiagnosticLog.log(this, "messages", (unchanged ? "the tap on Dasher's chat control (" + session.chatTapControl
                + ") changed nothing in " : "Dasher's chat control opened no message box in ") + since + " ms; "
                + dasherShows(scan, look));
        noteChatScreen(scan, look, "the chat did not open");
        // A pop-up beside the unchanged screen is what the tap opened: never tapped again under it.
        boolean popup = unchanged && !dasherElsewhere(look).isEmpty();
        if (unchanged && !popup && session.chatRetaps < 1 && !session.chooserTapped) {
            session.chatRetaps++;
            session.openedChatNav = false;
            session.tappedScreenNavKeys.remove(session.chatTapKey);
            return false;
        }
        // Nothing of Dasher's was opened, so nothing is left to step back out of.
        if (unchanged && !popup) session.openedChatNav = false;
        // The app's own tap opened that pop-up, and nothing in it is the customer's: closed again (0.7.39).
        if (popup && session.automatic && performGlobalBackForChat(now)) session.openedChatNav = false;
        cancelMessageSend(unchanged && !popup ? "chat_did_not_open" : "no_message_box", true);
        return true;
    }

    /** Dasher's chat came up 1.3 s after a tap at the slowest reports showed. */
    private static final long CHAT_TAP_UNANSWERED_MS = 1_800L;
    /** How long a chat control that takes no tap yet is waited for before another way is tried (0.7.38). */
    private static final long CHAT_READY_WITHIN_MS = 2_500L;
    private static final long CHAT_BOX_LATEST_MS = 8_000L;

    /** Whether a control shows less than 16 dp of its height. */
    private boolean cutOff(AccessibilityNodeInfo node) {
        Rect shown = new Rect();
        node.getBoundsInScreen(shown);
        return shown.height() < 16 * getResources().getDisplayMetrics().density;
    }

    private static String controlShape(AccessibilityNodeInfo node) {
        try {
            CharSequence id = node.getViewIdResourceName();
            CharSequence kind = node.getClassName();
            return (kind == null ? "?" : shortClass(kind.toString()))
                    + (id == null ? "" : "#" + ChatControlMemory.entry(id.toString()).replaceAll("[0-9]", "#"));
        } catch (RuntimeException gone) {
            return "?";
        }
    }

    /**
     * Checks up to {@link #MAX_CONFIRM_WINDOWS} other Dasher windows (front-most first) for chat controls when
     * Dasher opens a Contact sheet, Messages dialog, or chat overlay in a separate window layer.
     */
    private Scan chatElsewhere(Look look, Scan primary) {
        if (look == null || look.windows == null) return null;
        List<AccessibilityWindowInfo> others = new ArrayList<>();
        for (AccessibilityWindowInfo window : look.windows) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || isOwnWindow(window.getId())) continue;
            if (window == look.dasherWindow
                    || (look.dasherWindow == null && look.dasherActive && window.isActive())) {
                continue;
            }
            others.add(window);
        }
        Collections.sort(others, (a, b) -> Integer.compare(b.getLayer(), a.getLayer()));
        int checked = 0;
        Scan bestFallback = null;
        for (AccessibilityWindowInfo window : others) {
            if (checked >= MAX_CONFIRM_WINDOWS) break;
            AccessibilityNodeInfo root = look.roots.containsKey(window) ? look.roots.get(window)
                    : windowRoot(window, true);
            if (root == null || !isDasher(root)) continue;
            checked++;
            Scan candidate = read(root, MAX_SCAN_NODES, null);
            if (PersonalText.hardAccountScreen(candidate.text)
                    || candidate.accept != null || candidate.decline != null
                    || candidate.acceptLabel || candidate.declineLabel
                    || DasherScene.showsNewOffer(candidate.text)
                    || DeclineConfirmation.isSurface(candidate.text)) {
                continue;
            }
            // Immediate win: another Dasher window has the chat input or Send button that the primary window lacks.
            if ((primary.chatInput == null && candidate.chatInput != null)
                    || (primary.chatSend == null && candidate.chatSend != null)
                    || (primary.chatAdjacentSend == null && candidate.chatAdjacentSend != null)) {
                return candidate;
            }
            // Also prefer a modal/sheet window with a stronger chat button, higher-priority bridge, customer thread,
            // nav exit, directions (for post-send nav resume), or back control.
            boolean strongerButton = candidate.chatButton != null && candidate.chatButtonRank > primary.chatButtonRank;
            boolean strongerBridge = candidate.chatBridge != null
                    && candidate.chatBridgePriority > primary.chatBridgePriority;
            boolean primaryEmpty = primary.chatButton == null && primary.chatAdjacentToCall == null
                    && primary.chatThread == null;
            if (bestFallback == null && (strongerButton
                    || (primaryEmpty && (candidate.chatButton != null || candidate.chatAdjacentToCall != null
                            || candidate.chatButtonOffScreen != null || candidate.chatThread != null
                            || candidate.chatExpandable != null || candidate.chatBridge != null
                            || candidate.chatScrollable != null || strongerBridge))
                    || (primary.navExitButton == null && candidate.navExitButton != null)
                    || (primary.directionsButton == null && candidate.directionsButton != null)
                    || (primary.chatBackButton == null && candidate.chatBackButton != null))) {
                bestFallback = candidate;
            }
        }
        return bestFallback;
    }

    private boolean pasteChatInput(CustomerMessageSender.Session session, AccessibilityNodeInfo input, long now) {
        if (session == null || input == null || session.text == null || session.text.isEmpty()) return false;
        if (!CustomerMessageSender.copyToClipboard(this, session.text)) return false;
        session.touchedClipboard = true;
        ownTaps.began(input, now);
        boolean pasted = false;
        try {
            if (!input.isFocused()) {
                input.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            }
            pasted = input.performAction(AccessibilityNodeInfo.ACTION_PASTE);
        } catch (RuntimeException refused) {
            pasted = false;
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), pasted);
        }
        return pasted;
    }

    private void clearTransientClipboard(CustomerMessageSender.Session session) {
        if (session != null && session.touchedClipboard) {
            session.touchedClipboard = false;
            CustomerMessageSender.clearClipboard(this);
        }
    }

    /** Focuses a Compose or View chat input via ACTION_FOCUS and/or ACTION_CLICK on the input or its wrapper. */
    private boolean focusChatInput(AccessibilityNodeInfo input, long now) {
        if (input == null || !input.isVisibleToUser() || !input.isEnabled()) return false;
        boolean focused = false;
        ownTaps.began(input, now);
        try {
            focused = input.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        } catch (RuntimeException refused) {
            focused = false;
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), focused);
        }
        AccessibilityNodeInfo clickTarget = hasClickAction(input) ? input : clickTarget(input);
        if (clickTarget != null && tapChatControl(clickTarget, SystemClock.uptimeMillis())) {
            return true;
        }
        return focused;
    }

    private boolean tapChatControl(AccessibilityNodeInfo target, long now) {
        if (target == null || !target.isVisibleToUser() || !target.isEnabled() || !hasClickAction(target)) {
            return false;
        }
        if (CustomerMessageSender.isYourStep(target)) {
            DiagnosticLog.log(this, "dashflow", "a tap not made: the control (" + controlShape(target)
                    + ") is one of Dasher's pickup or drop-off steps, which are yours");
            DashSummary.dashStep(this, "a tap on Dasher's own steps not made", false);
            return false;
        }
        ownTaps.began(target, now);
        boolean tapped = false;
        try {
            tapped = target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        } catch (RuntimeException refused) {
            tapped = false;
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), tapped);
        }
        return tapped;
    }

    /** Brings an off-screen chat button already present in Dasher's tree into view, falling back to its scrollable parent. */
    private boolean revealChatControl(AccessibilityNodeInfo target, long now) {
        if (target == null || !target.isEnabled()) return false;
        ownTaps.began(target, now);
        boolean shown = false;
        try {
            shown = target.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.getId());
        } catch (RuntimeException refused) {
            shown = false;
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), shown);
        }
        if (shown) return true;
        AccessibilityNodeInfo parent = target.getParent();
        for (int depth = 0; depth < 12 && parent != null; depth++, parent = parent.getParent()) {
            if (CustomerMessageSender.isScrollableSheetCandidate(parent)) {
                return scrollChatSheet(parent, true, now);
            }
        }
        return false;
    }

    /** Expands a collapsed Material/Compose delivery bottom sheet via Android's native ACTION_EXPAND. */
    private boolean expandChatSheet(AccessibilityNodeInfo expandable, long now) {
        if (expandable == null || !expandable.isVisibleToUser() || !expandable.isEnabled()) return false;
        ownTaps.began(expandable, now);
        boolean expanded = false;
        try {
            expanded = expandable.performAction(AccessibilityNodeInfo.ACTION_EXPAND);
        } catch (RuntimeException refused) {
            expanded = false;
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), expanded);
        }
        return expanded;
    }

    /**
     * Scrolls a visible non-map Dasher delivery sheet vertically (downward when {@code forward} is true, upward when
     * false) to reveal off-screen Message/Chat controls. Prefers explicit vertical actions over generic forward/back.
     */
    private boolean scrollChatSheet(AccessibilityNodeInfo scrollable, boolean forward, long now) {
        if (scrollable == null || !scrollable.isVisibleToUser() || !scrollable.isEnabled()) return false;
        List<AccessibilityNodeInfo.AccessibilityAction> actions = scrollable.getActionList();
        int primaryAction = forward
                ? (actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN)
                        ? AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId()
                        : AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                : (actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP)
                        ? AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId()
                        : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        int fallbackAction = forward
                ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        ownTaps.began(scrollable, now);
        boolean scrolled = false;
        try {
            scrolled = scrollable.performAction(primaryAction);
            if (!scrolled && primaryAction != fallbackAction) {
                scrolled = scrollable.performAction(fallbackAction);
            }
        } catch (RuntimeException refused) {
            scrolled = false;
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), scrolled);
        }
        return scrolled;
    }

    /** Issues GLOBAL_ACTION_BACK while recording an own-action echo window so it never triggers user-touch cancel. */
    private boolean performGlobalBackForChat(long now) {
        ownTaps.began(null, now);
        boolean backed = false;
        try {
            backed = globalActionHere(GLOBAL_ACTION_BACK);
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), backed);
        }
        return backed;
    }

    /** Steps back one screen inside Dasher: prefers Dasher's top-bar Back/Close button, falling back to Back key. */
    private boolean stepBackFromChat(Scan scan, Look look, long now) {
        if (scan != null && scan.chatBackButton != null && tapChatControl(scan.chatBackButton, now)) {
            return true;
        }
        boolean dasherFront = look != null && !look.split
                && (look.dasherActive || dasherRootUnderIme(look) != null);
        if (dasherFront) {
            return performGlobalBackForChat(now);
        }
        return false;
    }

    /**
     * Compact screen signature for scoping tried nav keys and detecting no-op taps or scrolls. Normalizes digits to
     * '#' so live ticking ETAs, speeds, or distances on the same screen do not masquerade as a screen transition.
     */
    private static String screenNavSignature(List<String> text) {
        if (text == null || text.isEmpty()) return "empty";
        StringBuilder sb = new StringBuilder(128);
        int count = Math.min(text.size(), 48);
        for (int i = 0; i < count; i++) {
            String raw = text.get(i);
            if (raw == null || raw.isEmpty()) continue;
            if (sb.length() > 0) sb.append('|');
            for (int j = 0; j < raw.length() && sb.length() < 1024; j++) {
                char c = raw.charAt(j);
                if (c >= '0' && c <= '9') {
                    if (sb.length() == 0 || sb.charAt(sb.length() - 1) != '#') sb.append('#');
                } else {
                    sb.append(Character.toLowerCase(c));
                }
            }
        }
        return Integer.toHexString(sb.toString().hashCode());
    }

    /** Picks the highest-priority visible, enabled, clickable untried nav candidate on {@code screenKey}. */
    private static Scan.NavCandidate pickNavCandidate(List<Scan.NavCandidate> candidates, String screenKey,
                                                      Set<String> tapped, boolean globalCapLowPriority,
                                                      java.util.function.Predicate<Scan.NavCandidate> allowed) {
        if (candidates == null || candidates.isEmpty()) return null;
        Scan.NavCandidate best = null;
        for (Scan.NavCandidate c : candidates) {
            if (c == null || c.node == null || c.key.isEmpty()) continue;
            if (allowed != null && !allowed.test(c)) continue;
            if (tapped != null) {
                if (tapped.contains(screenKey + "|" + c.key)) continue;
                if (globalCapLowPriority && c.priority <= 2 && tapped.contains("global|" + c.key)) continue;
            }
            if (!c.node.isVisibleToUser() || !c.node.isEnabled() || !hasClickAction(c.node)) continue;
            if (best == null || c.priority > best.priority) {
                best = c;
            }
        }
        return best;
    }

    /** The customers a screen names (lower case), the Dasher's own sign-off name left out. In memory only. */
    private static Set<String> screenCustomerNames(Scan scan, CustomerMessageSender.Session session) {
        Set<String> names = CustomerMessages.customerNamesOn(scan.text);
        if (!session.self.isEmpty()) names.remove(session.self);
        return names;
    }

    /**
     * Whether a chat-opening control naming {@code person} ("" for none), on a screen naming {@code screenNames},
     * may be tapped for this send: -1 never (it names someone else, or the screen names another customer it could
     * belong to), 0 or 1 it may. Whatever chat it opens is then checked by its own title (0.6.85) before anything is
     * pasted: a tap is never what makes a chat the recipient's.
     */
    private static int chatOpenTie(CustomerMessageSender.Session session, String person, Set<String> screenNames) {
        String r = session.recipientKey();
        String named = person == null ? "" : person;
        if (!r.isEmpty()) {
            if (!named.isEmpty()) return named.equals(r) ? 1 : -1;
            // An add-on's greeting (0.6.96): the screen names it beside the others; the chat's title decides.
            if (session.addOn && screenNames.contains(r)) return 0;
            if (screenNames.contains(r)) {
                // A two-customer order's screens list both (0.7.40: every chat control there was turned down). The chat's
                // title still has to name the recipient.
                return screenNames.size() == 1 ? 1 : 0;
            }
            if (!screenNames.isEmpty()) return -1;
            return session.stacked ? 0 : 1;
        }
        // No customer name known: a screen naming more than one customer, or a control naming another than the one
        // the screen names, could reach the wrong person; a stacked delivery could too.
        if (screenNames.size() > 1) return session.oneStore ? 0 : -1;
        if (!named.isEmpty() && !screenNames.isEmpty() && !screenNames.contains(named)) return -1;
        return session.stacked ? 0 : 1;
    }

    /** What one read of a chat says of whose it is (0.6.85): fixed words and counts for the log, never a name. */
    private static final class ChatTitle {
        static final int OK = 0;
        /** Nothing settles it yet: no name in its title, no message box of its own. Wait, then give up at the deadline. */
        static final int WAIT = 1;
        static final int SOMEONE_ELSE = 2;
        static final int NO_RECIPIENT = 3;
        final int verdict;
        final String why;
        final String counts;
        /** Whether the message box was found in a part of the window of its own (the chat's). */
        final boolean partFound;
        /** A nameless chat's one person (0.6.88), lower case, "" for none: in memory only, never logged. */
        final String person;

        ChatTitle(int verdict, String why, String counts) {
            this(verdict, why, counts, "");
        }

        ChatTitle(int verdict, String why, String counts, String person) {
            this.verdict = verdict;
            this.why = why;
            this.counts = counts;
            this.partFound = !counts.isEmpty() && !counts.startsWith("part=none");
            this.person = person == null ? "" : person;
        }
    }

    /**
     * Whose chat this is, from the chat's own part of the screen alone (0.6.85; the owner, of 0.6.84: "the message just
     * tried to send to the wrong person"): never the delivery card behind it, which names the recipient whatever chat
     * is open. Its title, the topmost name above the message box and near the top of the chat's part, must name the
     * recipient (with the delivery screen's last initial when both show one), and nothing in the chat's part may name
     * anyone else. With no customer name to check against, no chat is ever the recipient's.
     */
    private static ChatTitle chatTitle(CustomerMessageSender.Session session, Scan scan) {
        String r = session.recipientKey();
        if (session.nameless && r.isEmpty()) return namelessChatTitle(session, scan);
        if (r.isEmpty()) return new ChatTitle(ChatTitle.NO_RECIPIENT, "has no customer name to check it against", "");
        Scan.Frame part = scan.chatPart();
        if (part == null || scan.chatInputBounds == null) {
            return new ChatTitle(ChatTitle.WAIT, "shows no message box of its own", "part=none");
        }
        List<CustomerMessageSender.ChatName> names = scan.chatNamesIn(part);
        String counts = "names=" + names.size() + ",part=" + scan.chatPartKind(part);
        if (scan.chatNamesOverflow) {
            return new ChatTitle(ChatTitle.WAIT, "names too many people to check", counts + ",overflow");
        }
        String self = session.self.equals(r) ? "" : session.self;
        String initial = session.recipientInitial;
        int inputTop = scan.chatInputBounds.top;
        CustomerMessageSender.ChatName title = null;
        for (CustomerMessageSender.ChatName name : names) {
            if (name.placeholder) continue;
            if (!self.isEmpty() && name.name.equals(self)) continue;
            if (name.bare && !name.name.equals(r)) {
                // Another customer's name, loosely written (0.7.60): it heads the chat, or is a word in a message.
                if (name.top - part.top > Math.max(1, inputTop - part.top) / 3) continue;
                return new ChatTitle(ChatTitle.SOMEONE_ELSE, "names another customer of yours", counts);
            }
            if (!name.name.equals(r)) return new ChatTitle(ChatTitle.SOMEONE_ELSE, "names someone else", counts);
            if (!name.initial.isEmpty() && !initial.isEmpty() && !name.initial.equals(initial)) {
                return new ChatTitle(ChatTitle.SOMEONE_ELSE, "names someone else with the same first name", counts);
            }
            if (name.bottom <= inputTop && (title == null || name.top < title.top)) title = name;
        }
        // Dasher's "Customer" or "Your Customer" alone confirms no one (0.7.61; the owner: "if it can't confirm the name it
        // shouldn't send the message"; it passed from 0.7.28 and 0.7.48 in a chat opened from the customer's own row).
        if (title == null) return new ChatTitle(ChatTitle.WAIT, "shows no customer name in its title yet", counts);
        // A title heads the chat: a name only far down among its messages is no title.
        int span = Math.max(1, inputTop - part.top);
        if (title.top - part.top > span / 3) {
            return new ChatTitle(ChatTitle.WAIT, "shows the customer's name only among its messages", counts);
        }
        return new ChatTitle(ChatTitle.OK, "names the customer in its title", counts);
    }

    /**
     * Whose chat this is for a hello sent while Dasher hides the customer's name (0.6.88: "Delivery for Customer" on the
     * way to the store), from the chat's own part alone: its title, the topmost name above the message box near the
     * top of that part, must be Dasher's word "Customer", or one person who is none of this dash's earlier customers;
     * a part naming two people, or an earlier customer anywhere, is someone else's. The chat was opened only from the
     * delivery screen's own "Customer" row ({@link Scan#inCustomerRow}).
     */
    private static ChatTitle namelessChatTitle(CustomerMessageSender.Session session, Scan scan) {
        Scan.Frame part = scan.chatPart();
        if (part == null || scan.chatInputBounds == null) {
            return new ChatTitle(ChatTitle.WAIT, "shows no message box of its own", "part=none");
        }
        List<CustomerMessageSender.ChatName> names = scan.chatNamesIn(part);
        String counts = "names=" + names.size() + ",part=" + scan.chatPartKind(part) + ",nameless";
        if (scan.chatNamesOverflow) {
            return new ChatTitle(ChatTitle.WAIT, "names too many people to check", counts + ",overflow");
        }
        int inputTop = scan.chatInputBounds.top;
        CustomerMessageSender.ChatName title = null;
        String person = "";
        // The name in the chat's heading, under Dasher's "Your Customer" (0.7.30).
        boolean headed = false;
        boolean says = false;
        for (CustomerMessageSender.ChatName name : names) {
            if (!name.placeholder) {
                if (!session.self.isEmpty() && name.name.equals(session.self)) continue;
                String known = (session.dashName.isEmpty() ? session.chooserPerson : session.dashName)
                        .toLowerCase(Locale.US);
                if (!known.isEmpty() && !known.equals(name.name)) {
                    return new ChatTitle(ChatTitle.SOMEONE_ELSE, "names someone else than Current dash does", counts);
                }
                if (known.isEmpty() && session.earlier.contains(name.name)) {
                    return new ChatTitle(ChatTitle.SOMEONE_ELSE, "names a customer from earlier in the dash", counts);
                }
                if (session.greeted.contains(name.name)) {
                    return new ChatTitle(ChatTitle.SOMEONE_ELSE, "names a customer this hello already went to", counts);
                }
                // Once checked, the chat must go on naming the same person (0.7.14).
                if ((!person.isEmpty() && !person.equals(name.name)) || (session.titleVerified
                        && !session.chatPerson.isEmpty() && !session.chatPerson.equals(name.name))) {
                    return new ChatTitle(ChatTitle.SOMEONE_ELSE, "names more than one person", counts);
                }
                person = name.name;
                headed |= name.bottom <= inputTop && name.top - part.top <= Math.max(1, inputTop - part.top) / 4;
            } else {
                says = true;
            }
            if (name.bottom <= inputTop && (title == null || name.top < title.top)) title = name;
        }
        if (title == null) return new ChatTitle(ChatTitle.WAIT, "shows no name or Customer in its title yet", counts);
        int span = Math.max(1, inputTop - part.top);
        if (title.top - part.top > span / 3) {
            return new ChatTitle(ChatTitle.WAIT, "shows no title at its top", counts);
        }
        if (session.loneTap && !says && session.dashName.isEmpty()) {
            return new ChatTitle(ChatTitle.WAIT, "does not say it is the customer's", counts);
        }
        // "Customer" alone names no one: no message (0.7.61). The name under it is waited for.
        if (title.placeholder && !headed) {
            return new ChatTitle(ChatTitle.WAIT, "says only Customer, no name", counts + ",placeholder");
        }
        return title.placeholder
                ? new ChatTitle(ChatTitle.OK, "names one person under Dasher's word Customer", counts
                        + ",placeholder,person", person)
                : new ChatTitle(ChatTitle.OK, "names one person, no one from earlier in the dash", counts + ",person",
                        person);
    }

    /**
     * The tappable controls a send's read found, for the log when no chat was found (0.6.89): each one's class and
     * Dasher's view id (its code name, never a label or anything of the customer's), at most 16, in screen order.
     */
    private static String chatControlShapes(Scan scan) {
        if (scan.chatClickables == null || scan.chatClickables.isEmpty()) return "none read";
        java.util.LinkedHashSet<String> shapes = new java.util.LinkedHashSet<>();
        int noId = 0;
        for (AccessibilityNodeInfo node : scan.chatClickables) {
            String id;
            String kind;
            try {
                CharSequence name = node.getViewIdResourceName();
                id = name == null ? "" : ChatControlMemory.entry(name.toString());
                CharSequence cls = node.getClassName();
                kind = cls == null ? "?" : cls.toString().substring(cls.toString().lastIndexOf('.') + 1);
            } catch (RuntimeException gone) {
                continue;
            }
            if (id.isEmpty()) {
                noId++;
                continue;
            }
            if (shapes.size() < 16) shapes.add(kind + "#" + id.replaceAll("[0-9]", "#"));
        }
        return scan.chatClickables.size() + " (" + noId + " without an id)"
                + (shapes.isEmpty() ? "" : ": " + String.join(", ", shapes));
    }

    /** The leg whose Current dash was looked at for the name already, and when the app last opened that screen. */
    private String dashLookLeg = "";
    /**
     * The name Current dash gave, for the leg it was read on (0.7.29; memory only): a hello a touch stopped forgot it,
     * and its second try refused the one chat button on the screen.
     */
    private String dashNameLeg = "";
    private String dashNameKnown = "";
    /** The leg whose arrived message, with no name on Dasher's screen, looked for it on Current dash already. */
    private String arrivedLookLeg = "";
    private long ownDashAt = -1;
    private int ownDashBacks;
    private static final long DASH_LOOK_MS = 3_000L;

    /**
     * The customer's name for a hello Dasher's delivery screen gives none for (0.7.27; the owner: "one area is in the
     * cog wheel button"): its cog, labelled Current dash, is tapped, the name read from the tasks there, and Back.
     * Once a pickup, on one order, from the pickup screen only. When that screen offers no way into the chat at all
     * (0.7.28: a shop's or liquor store's has no Customer row), any automatic send goes on from Current dash's own chat
     * button instead of Back; its task rows are never tapped. Without a name after
     * {@link #DASH_LOOK_MS} the hello goes as before. Whether this read was the look's.
     */
    private boolean lookUpDashName(CustomerMessageSender.Session session, Scan scan, Look look, long now) {
        // The delivery screen seemed to offer a way, or was not known for a pickup, and 2.5 s later no control was taken
        // (0.7.42; a shop order's hello ran out twice, 6 s each, with Current dash never opened).
        if (!session.dashForced) {
            if (scan.dashControl == null || directionsShown(withParts(scan))) session.dashClearSince = -1;
            else if (session.dashClearSince < 0) session.dashClearSince = now;
        }
        if (session.automatic && !session.dashForced && !session.viaDash && session.dashLookAt < 0 && session.navTaps == 0
                && !session.openedChatNav && !session.filledText && scan.chatInput == null
                && session.dashClearSince >= 0 && now - session.dashClearSince >= DASH_FORCED_AFTER_MS
                && session.helloRows <= 1 && (!session.stacked || session.legChat || !session.recipient.isEmpty()
                        || (session.oneStore && session.nameless && session.stage == CustomerMessages.Stage.GREETING))
                && !session.newOrder) {
            // One store's offer for several customers, none named and no chat button that takes a tap (0.7.63; the
            // owner's dash of 25 December 2026: three hellos in a row never went): Current dash lists them all.
            if (session.stacked && !session.legChat && session.recipient.isEmpty()) {
                if (helloedSeed != messageTracker.deliverySeed()) helloed.clear();
                helloedSeed = messageTracker.deliverySeed();
                session.greeted.addAll(helloed);
                session.legChat = true;
            }
            session.dashForced = true;
            session.dashLookOver = false;
            noteChatScreen(scan, look, "no control taken in 2.5 s, on to Current dash");
        }
        if (session.legChat && session.dashLookAt < 0
                && legDashNoUse.equals(session.stage + messageTracker.legKey())) session.dashLookOver = true;
        if (session.dashLookOver) return false;
        if (session.nameless && session.dashName.isEmpty() && session.helloRows <= 1 && !session.stacked
                && !dashNameKnown.isEmpty() && dashNameLeg.equals(messageTracker.legKey())) {
            session.dashName = dashNameKnown;
        }
        boolean tasks = CustomerMessages.isCurrentDashScreen(scan.text);
        // The hello Dasher shows no name for (0.7.72): 16 of the last 17 went by Current dash, after 2.5 s spent on a chat
        // control out of view that never came, or after a first try given up on.
        boolean hello = session.nameless && session.recipient.isEmpty() && scan.dashControl != null
                && session.stage == CustomerMessages.Stage.GREETING;
        boolean pickup = !tasks && scan.chatInput == null && (CustomerMessages.isPickupScreen(scan.text)
                || ((session.dashForced || hello) && scan.dashControl != null));
        if (session.dashLookAt < 0) {
            if (!session.automatic || (session.helloRows > 1 && !session.dashRound)
                    || (session.stacked && !session.legChat && session.recipient.isEmpty()) || session.newOrder
                    || session.openedChatNav || session.filledText || scan.chatInput != null) {
                session.dashLookOver = true;
                return false;
            }
            // Over directions the send leaves them first; the pickup screen under them decides.
            if (!pickup || directionsShown(withParts(scan))) return false;
            boolean way = !session.dashForced && (hello ? hasReadyChat(session, scan) : hasChatWay(session, scan));
            // Its chat control is there and only not ready: that comes first (0.7.38).
            // Unless only its top edge shows (0.7.71): cut off by the screen's end, it never took a tap in any report.
            // Not for the hello Dasher names nobody for (0.7.73): it seldom comes ready, and gets the 0.7 s below.
            if (!way && !hello && !session.dashForced && scan.chatNotReady != null && !cutOff(scan.chatNotReady)
                    && now - session.beganAt < CHAT_READY_WITHIN_MS) return false;
            // Never for the name alone (0.7.30; the owner: "took too many steps to learn customer name when sending
            // acknowledgement. it's on the message screen"): the chat's own heading has it.
            if (way) {
                session.dashLookOver = true;
                return false;
            }
            if (!way) {
                // A screen still drawing may show its Customer row in a moment.
                if (session.noWaySince < 0) session.noWaySince = now;
                if (!session.dashForced && now - session.noWaySince < 700L) {
                    scheduleMessageSendTick(300L);
                    return true;
                }
            }
            AccessibilityNodeInfo control = scan.dashControl == null || hasClickAction(scan.dashControl)
                    ? scan.dashControl : clickTarget(scan.dashControl);
            if (control == null || look == null || look.split || !tapChatControl(control, now)) {
                session.dashLookOver = true;
                DiagnosticLog.log(this, "dashflow", "no Current dash control to tap; chat on the pickup screen: "
                        + "no; controls " + chatControlShapes(scan));
                return false;
            }
            session.viaDash = true;
            dashLookLeg = session.stage + messageTracker.legKey();
            session.dashLookAt = now;
            ownDashAt = now;
            ownDashBacks = 0;
            session.deadlineAt += DASH_LOOK_MS + 5_000L;
            DiagnosticLog.log(this, "dashflow", "the pickup screen shows no way into the chat: opened Dasher's Current dash for it");
            scheduleMessageSendTick(300L);
            return true;
        }
        if (session.dashBackAt < 0) {
            if (tasks) {
                if (session.delivered) {
                    // No task of Dasher's any more: their chat is looked for in its list all the same.
                    session.dashName = session.recipient;
                } else if (session.legChat) {
                    // Its list is read twice alike before anyone is written to.
                    List<String> listed = CustomerMessages.currentDashCustomers(scan.text, session.self);
                    if (listed.isEmpty() || listed.size() != session.dashListed) {
                        session.dashListed = listed.size();
                        if (now - session.dashLookAt < DASH_LOOK_MS) {
                            scheduleMessageSendTick(300L);
                            return true;
                        }
                    }
                    session.dashName = nextListed(session, listed);
                    if (session.dashName.isEmpty()) {
                        // It cannot say whose order this is: back at once, and not looked at again for this step.
                        legDashNoUse = session.stage + messageTracker.legKey();
                        session.dashLookAt = Math.min(session.dashLookAt, now - DASH_LOOK_MS);
                    }
                } else if (session.stacked) {
                    // Known by name already: only that they are on its list.
                    session.dashName = "";
                    for (String name : CustomerMessages.currentDashCustomers(scan.text, session.self)) {
                        if (name.equalsIgnoreCase(session.recipient)) session.dashName = session.recipient;
                    }
                } else {
                    session.dashName = CustomerMessages.currentDashCustomer(scan.text, session.self);
                }
                if (!session.dashName.isEmpty() && !session.legChat) {
                    session.dashReadAt = now;
                    dashNameKnown = session.dashName;
                    dashNameLeg = messageTracker.legKey();
                }
                if (session.viaDash && !session.dashName.isEmpty() && (session.recipient.isEmpty()
                        || session.recipient.equalsIgnoreCase(session.dashName))) {
                    // On from here as a send with a name: this screen's chat button, the one row naming them, and a
                    // chat checked by its title.
                    session.recipient = session.dashName;
                    session.recipientInitial = CustomerMessages.initialFor(scan.text, session.recipient);
                    session.nameless = false;
                    session.dashLookOver = true;
                    session.navTaps++;
                    session.navDepth = 1;
                    session.lastNavTapAt = now - CustomerMessageSender.NAV_SETTLE_MS;
                    session.lastTapScreenKey = "";
                    session.resetScreenExploration();
                    DiagnosticLog.log(this, "dashflow", "Current dash names the customer: on to its chat button");
                    scheduleMessageSendTick(100L);
                    return true;
                }
                if (session.viaDash) session.dashName = "";
            }
            boolean late = now - session.dashLookAt >= DASH_LOOK_MS;
            if (session.dashName.isEmpty() && !late) {
                scheduleMessageSendTick(300L);
                return true;
            }
            if (!pickup) {
                if (look != null && !look.split && look.dasherActive && performGlobalBackForChat(now)) {
                    session.dashBackAt = now;
                }
                scheduleMessageSendTick(400L);
                return true;
            }
        } else if (!pickup) {
            // Back once more only while that very screen still shows.
            if (tasks && now - session.dashBackAt >= 1_500L && ownDashBacks++ < 1 && look != null && !look.split
                    && look.dasherActive && performGlobalBackForChat(now)) {
                session.dashBackAt = now;
            }
            scheduleMessageSendTick(300L);
            return true;
        }
        session.dashLookOver = true;
        session.dashDoneAt = now;
        String word = session.dashName.isEmpty() ? "no name found" : "name found";
        DiagnosticLog.log(this, "dashflow", "the hello's name: " + word + " in "
                + Math.round((now - session.dashLookAt) / 100.0) / 10.0 + " s, back on the delivery"
                + (session.dashReadAt < 0 ? "" : " (read after " + (session.dashReadAt - session.dashLookAt) + " ms)"));
        DashSummary.dashStep(this, "the hello's name, Current dash: " + word, false);
        if (session.viaDash) {
            cancelMessageSend("no_chat_button (nor a customer on Current dash)", true);
            return true;
        }
        return false;
    }

    /**
     * The one chat control of a single order's pickup screen that names no one (0.7.29): it may open the chat
     * though no "Customer" row shows round it (the hello scrolled 10 s beside the button). The chat's title still
     * decides: with no name known it must say "Your Customer", and one naming anyone else, or a store, is never written
     * in. Null when there is none, or more than one.
     */
    private static AccessibilityNodeInfo loneChatControl(CustomerMessageSender.Session session, Scan scan,
                                                         Set<String> names) {
        if ((session.helloRows > 1 && !session.oneStore) || (session.stacked && !session.oneStore && !session.legChat) || session.newOrder || session.addOn
                || !names.isEmpty()
                || scan.customerRows.size() > 1 || !CustomerMessages.isPickupScreen(scan.text)
                || CustomerMessages.isCurrentDashScreen(scan.text)) return null;
        AccessibilityNodeInfo only = null;
        for (Scan.NavCandidate c : scan.chatButtons) {
            if (!c.person.isEmpty() || (only != null && !only.equals(c.node))) return null;
            only = c.node;
        }
        return only;
    }

    /** Whether the delivery screen itself offers a control this send may open the customer's chat by. */
    private boolean hasChatWay(CustomerMessageSender.Session session, Scan scan) {
        return scan.chatButtonOffScreen != null || scan.customerRow != null || hasReadyChat(session, scan);
    }

    /** As {@link #hasChatWay}, by a control that can be tapped where it is. */
    private boolean hasReadyChat(CustomerMessageSender.Session session, Scan scan) {
        boolean nameless = session.nameless && session.recipient.isEmpty();
        Set<String> names = screenCustomerNames(scan, session);
        for (Scan.NavCandidate c : scan.chatButtons) {
            if (chatOpenTie(session, c.person, names) >= 0 && (!nameless
                    || scan.inCustomerRow(c.node, session.helloRow) || c.priority == Scan.LEARNED_CHAT_RANK)) return true;
        }
        if (scan.chatAdjacentToCall != null && (!nameless
                || scan.inCustomerRow(scan.chatAdjacentToCall, session.helloRow))) return true;
        return nameless && loneChatControl(session, scan, names) != null;
    }

    /**
     * Of several rows with the recipient's name in Dasher's chat list, the one to open (0.7.44): two orders for one
     * customer are two chats, both marked Current task, and either is theirs. An earlier customer of the same name has
     * no such mark; without any mark, the one chat not begun yet. Null when they may be two people.
     */
    private static AccessibilityNodeInfo currentTaskRow(CustomerMessageSender.Session session, Scan scan) {
        List<AccessibilityNodeInfo> current = new ArrayList<>();
        List<AccessibilityNodeInfo> unbegun = new ArrayList<>();
        List<AccessibilityNodeInfo> past = new ArrayList<>();
        Set<String> people = new java.util.HashSet<>();
        for (AccessibilityNodeInfo row : scan.chatThreadRows) {
            List<String> words = new ArrayList<>();
            rowWords(row, 0, words);
            boolean marked = false;
            boolean start = false;
            String person = "";
            for (String word : words) {
                String lower = word.trim().toLowerCase(Locale.US);
                marked |= lower.equals("current task");
                start |= lower.startsWith("start ");
                if (person.isEmpty() && CustomerMessageSender.isCustomerThreadLabel(word, session.recipient)) person = lower;
            }
            if (marked) {
                current.add(row);
                people.add(person);
            }
            if (start) unbegun.add(row);
            if (!marked) past.add(row);
        }
        // Delivered: never the row of someone of the same name still to come.
        if (session.delivered) return past.size() == 1 ? past.get(0) : null;
        if (!current.isEmpty()) return people.size() == 1 ? current.get(0) : null;
        return unbegun.size() == 1 ? unbegun.get(0) : null;
    }

    /** What each such row says, in the log's fixed words, for the report: never a name. */
    private void noteChatRows(Scan scan, String what) {
        if (!DashSummary.collecting(this)) return;
        StringBuilder out = new StringBuilder("chat rows with that name, ").append(what).append(':');
        for (AccessibilityNodeInfo row : scan.chatThreadRows) {
            List<String> words = new ArrayList<>();
            rowWords(row, 0, words);
            String shape = NameTrail.steps(words);
            out.append(" [").append(shape.length() > 200 ? shape.substring(0, 200) : shape).append(']');
            if (out.length() > 900) break;
        }
        DashTrace.outcome(System.currentTimeMillis(), out.toString());
    }

    private static void rowWords(AccessibilityNodeInfo node, int depth, List<String> out) {
        if (node == null || depth > 6 || out.size() > 24) return;
        try {
            if (node.getText() != null) out.add(node.getText().toString());
            if (node.getContentDescription() != null) out.add(node.getContentDescription().toString());
            for (int i = 0; i < node.getChildCount(); i++) rowWords(node.getChild(i), depth + 1, out);
        } catch (RuntimeException gone) {
            // The list changed under the read: it is read again.
        }
    }

    /**
     * A send on its way by Current dash (0.7.28), no message box up yet: what its chat button opened is noted once, by
     * its shape, and a screen that leads no further is given up in seconds, not at the deadline.
     */
    private boolean viaDashStuck(CustomerMessageSender.Session session, Scan scan, long now) {
        if (!session.viaDash || session.filledText || scan.chatInput != null || session.nameless) return false;
        boolean tasks = CustomerMessages.isCurrentDashScreen(scan.text);
        long since = now - session.lastNavTapAt;
        if (session.openedChatNav && !tasks && !session.dashListNoted && since >= 600L && !scan.text.isEmpty()) {
            session.dashListNoted = true;
            DiagnosticLog.log(this, "dashflow", "Current dash's chat button opened "
                    + (dasherFront.isEmpty() ? "?" : dasherFront) + ": " + NameTrail.shape(scan.text));
        }
        List<AccessibilityNodeInfo> rows = scan.chatThreadRows;
        // Two rows with that first name: which is this delivery's is not known.
        boolean two = !tasks && !session.threadNamed && rows.size() > 1 && currentTaskRow(session, scan) == null;
        if (since < (two ? 1_000L : session.delivered ? 2_500L : 5_000L)) return false;
        DiagnosticLog.log(this, "dashflow", "by Current dash, stuck on " + (tasks ? "its own screen" : dasherFront)
                + ", rows naming the customer " + rows.size() + ": " + NameTrail.shape(scan.text) + "; controls "
                + chatControlShapes(scan));
        noteChatRows(scan, two ? "none chosen" : "stuck");
        cancelMessageSend("no_chat_button (by Current dash)", true);
        return true;
    }

    /**
     * Dasher's Current dash, opened by the app and left up by a step your touch or an offer stopped: left again once
     * you leave Dasher alone, twice at most. Never one you opened.
     */
    private boolean leaveOwnDash(long now) {
        if (ownDashAt < 0) return false;
        if (now - ownDashAt > 60_000L || userTapAt > ownDashAt || ownDashBacks >= 3) {
            ownDashAt = -1;
            return false;
        }
        // Its own screen, or the list its chat button opened; never Dasher's delivery screen.
        boolean list = ownChatTapAt > ownDashAt && !dasherFront.isEmpty() && !dasherFront.equals("OnADashActivity")
                && sceneLabels != null && !chatInFront(now) && !DasherScene.showsRoute(sceneLabels) && !keyboardListed();
        if ((!CustomerMessages.isCurrentDashScreen(sceneLabels) && !list) || screen.area == null || offerOnScreen
                || readShowsQuestion || decliningOffer != null || !phoneReadable()
                || now - Math.max(stepEndedAt, heldLastTouchAt) < 2_500L) return false;
        ownDashBacks++;
        boolean left = performGlobalBackForChat(now);
        DiagnosticLog.log(this, "dashflow", "Dasher's Current dash, opened by the app, was still up: "
                + (left ? "left" : "Back refused"));
        return left;
    }

    private void stepMessageSend(Scan primaryScan, Look look, long now) {
        CustomerMessageSender.Session session = messageSend;
        if (session == null) return;
        session.dasherAbsentSince = -1;
        syncHelloCover(primaryScan, now);
        if (session.arriving) {
            stepArrive(primaryScan, look, now);
            return;
        }
        if (session.navigating) {
            stepMessageNav(primaryScan, look, now);
            return;
        }
        if (session.returning) {
            stepMessageReturn(primaryScan, look, now);
            return;
        }
        if (!stopped && !scannerFaulted && !phoneReadable()) {
            holdForScreenOff(now);
            return;
        }
        if (stopped || scannerFaulted || !Consent.accepted(this) || !CustomerMessageStore.tracking(this)) {
            cancelMessageSend("unavailable", true);
            return;
        }
        if (session.expired(now)) {
            if (!session.titleWaitWhy.isEmpty() && !session.filledText) {
                cancelMessageSend("wrong_chat (title unconfirmed: " + session.titleWaitWhy + ")", true);
                return;
            }
            DiagnosticLog.log(this, "messages", "customer message: no chat found; in front: "
                    + (lastDasherClass == null ? "unknown" : lastDasherClass) + "; learned chat control: "
                    + (ChatControlMemory.learnedId().isEmpty() ? "none"
                            : ChatControlMemory.entry(ChatControlMemory.learnedId()))
                    + "; controls: " + chatControlShapes(primaryScan));
            cancelMessageSend("deadline (chatBtn=" + (primaryScan.chatButton != null)
                    + ",offBtn=" + (primaryScan.chatButtonOffScreen != null)
                    + ",exp=" + (primaryScan.chatExpandable != null)
                    + ",bridge=" + (primaryScan.chatBridge != null)
                    + ",bridgePrio=" + primaryScan.chatBridgePriority
                    + ",navExit=" + (primaryScan.navExitButton != null)
                    + ",exitedNav=" + session.exitedNavigation
                    + ",scroll=" + (primaryScan.chatScrollable != null)
                    + ",callAnc=" + (primaryScan.callAnchor != null)
                    + ",callAdj=" + (primaryScan.chatAdjacentToCall != null)
                    + ",input=" + (primaryScan.chatInput != null)
                    + ",send=" + (primaryScan.chatSend != null)
                    + ",adjSend=" + (primaryScan.chatAdjacentSend != null)
                    + ",trunc=" + primaryScan.truncated + ")", true);
            return;
        }
        if (PersonalText.hardAccountScreen(primaryScan.text)) {
            cancelMessageSend("account_screen", true);
            return;
        }
        // It came up once the arrived message had begun (0.7.63): it hid the chat button.
        if (session.automatic && session.stage == CustomerMessages.Stage.ARRIVED && !session.openedChatNav
                && closeArrivedNote(primaryScan.text, now)) {
            scheduleMessageSendTick(300L);
            return;
        }
        if (lookUpDashName(session, primaryScan, look, now) || viaDashStuck(session, primaryScan, now)) return;
        Scan scan = primaryScan;
        boolean needElse = (!session.filledText && scan.chatInput == null)
                || (session.filledText && scan.chatSend == null && scan.chatAdjacentSend == null);
        if (needElse) {
            Scan elsewhere = chatElsewhere(look, primaryScan);
            if (elsewhere != null) scan = elsewhere;
        }

        // Only populate an input box when the screen positively confirms a chat composer (Send button present,
        // chat-like composer node/placeholder, positive chat screen cues, or explicit chat-button navigation).
        boolean chatComposerReady = scan.chatInput != null
                && (scan.chatSend != null || scan.chatAdjacentSend != null
                        || scan.chatInputLooksLikeComposer
                        || session.openedChatNav
                        || ChatControlMemory.chatWindow(lastDasherClass)
                        || CustomerMessageSender.screenLooksLikeChat(scan.text, session.recipient));

        // Whose chat this is, before anything is pasted or sent (0.6.85; the owner, of 0.6.84: "the message just
        // tried to send to the wrong person"). Only the chat's own part of the screen counts, never the delivery card
        // behind it: its title must name the recipient on two reads TITLE_SETTLE_MS apart, the first at least
        // CHAT_OPEN_SETTLE_MS after the last tap (a chat still loading may show the last chat's name for a moment),
        // and it must name no one else. A chat whose title stays someone else's is backed out of (twice at most); one
        // showing no name waits, and is given up at the deadline; text already pasted into a chat that no longer
        // checks out is never sent.
        if (chatComposerReady && !session.tappedSend) {
            ChatTitle title = chatTitle(session, scan);
            long settledAt = session.lastNavTapAt < 0 ? 0 : session.lastNavTapAt + CustomerMessageSender.CHAT_OPEN_SETTLE_MS;
            // Quicker where the title must show the customer's own name (0.7.35).
            boolean nameDecides = session.nameDecides();
            long okSettledAt = nameDecides && session.lastNavTapAt >= 0
                    ? Math.max(session.lastNavTapAt, session.tapEndedAt) + CustomerMessageSender.NAMED_CHAT_OPEN_SETTLE_MS
                    : settledAt;
            // A hidden name's chat now showing one person: the tap's own wait stays, the second read may come sooner.
            boolean personShown = session.nameless && !session.stacked && !session.viaDash && session.helloRows <= 1
                    && title.counts.endsWith(",person");
            long titleGap = nameDecides || personShown ? CustomerMessageSender.NAMED_TITLE_SETTLE_MS
                    : CustomerMessageSender.TITLE_SETTLE_MS;
            // A tap since the title was read (another chat, or the same one moved on), or a message box in another
            // window, means the chat is read afresh.
            if (session.titleOkSince >= 0 && session.titleOkSince < okSettledAt) session.titleOkSince = -1;
            if (session.titleBadSince >= 0 && session.titleBadSince < settledAt) session.titleBadSince = -1;
            if (session.titleVerified && (session.titleVerifiedAt < okSettledAt
                    || scan.chatInput.getWindowId() != session.titleWindowId)) {
                session.titleVerified = false;
                session.titleVerifiedAt = -1;
                session.titleOkSince = -1;
            }
            // Once checked, a read that shows no name (the keyboard may push the title out of view) changes nothing.
            boolean stillChecked = session.titleVerified && title.verdict == ChatTitle.WAIT && title.partFound;
            if (title.verdict == ChatTitle.OK || stillChecked) {
                session.titleBadSince = -1;
                if (title.verdict == ChatTitle.OK) session.titleWaitWhy = "";
                if (!session.titleVerified) {
                    if (session.filledText) {
                        // Pasted into a chat not checked twice: never sent (only a checked chat is pasted into).
                        cancelMessageSend("wrong_chat_after_paste (pasted before its title was checked)", true);
                        return;
                    }
                    if (now < okSettledAt) {
                        scheduleMessageSendTick(okSettledAt - now);
                        return;
                    }
                    if (session.titleOkSince < 0) {
                        session.titleOkSince = now;
                        scheduleMessageSendTick(titleGap);
                        return;
                    }
                    if (now - session.titleOkSince < titleGap) {
                        scheduleMessageSendTick(session.titleOkSince + titleGap - now);
                        return;
                    }
                    session.titleVerified = true;
                    session.titleVerifiedAt = now;
                    session.titleWindowId = scan.chatInput.getWindowId();
                    // One of several customers (0.7.39): Dasher naming the other first is no mistaken chat.
                    if (session.nameless && session.helloRows <= 1 && !session.oneStore) messageTracker.noteNamelessChat(title.person);
                    session.chatPerson = session.nameless ? title.person : "";
                    // The first message greets by name (0.7.26, the owner: "we can use name in first message if
                    // necessary, to combine greeting with name"): the one this chat's checked title shows, so it is
                    // the person's own whatever Dasher's delivery screen hid. Never one read elsewhere in the chat.
                    if (!session.thanks && (session.stage == CustomerMessages.Stage.GREETING
                            || (session.automatic && session.nameless))) {
                        session.text = CustomerMessages.greetByName(session.written, !session.nameless
                                ? session.recipient : !session.dashName.isEmpty() ? session.dashName : title.counts.endsWith(",person") ? title.person
                                        : session.chooserPerson);
                    }
                    session.wishKey = (!session.recipient.isEmpty() ? session.recipient : !session.dashName.isEmpty()
                            ? session.dashName : title.counts.endsWith(",person") ? title.person
                            : session.chooserPerson).toLowerCase(Locale.US);
                    if (Holiday.saidIn(session.text) && wished(session.wishKey, session.stage == CustomerMessages.Stage.GREETING, now)) {
                        session.text = Holiday.without(session.text);
                        DiagnosticLog.log(this, "messages", "the holiday wish is left out: this chat has it");
                    }
                    DiagnosticLog.log(this, "messages", "customer message: chat checked: its title " + title.why
                            + " (" + title.counts + ")");
                }
            } else {
                session.titleOkSince = -1;
                if (title.verdict != ChatTitle.WAIT) {
                    session.titleVerified = false;
                    session.titleVerifiedAt = -1;
                }
                if (session.filledText) {
                    cancelMessageSend("wrong_chat_after_paste (" + title.why + ")", true);
                    return;
                }
                if (title.verdict == ChatTitle.NO_RECIPIENT) {
                    cancelMessageSend("no_recipient (" + title.why + ")", true);
                    return;
                }
                if (title.verdict == ChatTitle.WAIT) {
                    session.titleVerified = false;
                    session.titleVerifiedAt = -1;
                    session.titleBadSince = -1;
                    session.titleWaitWhy = title.why + "; " + title.counts;
                    if (!session.titleWaitLogged) {
                        session.titleWaitLogged = true;
                        DiagnosticLog.log(this, "messages", "customer message: waiting for the chat's title ("
                                + session.titleWaitWhy + ")");
                    }
                    // Every message going by itself gives up as soon (0.7.48): one sat 15 s in the chat.
                    if ((session.viaDash || (session.automatic && session.openedChatNav && !title.counts.isEmpty()
                            && title.partFound)) && now - session.lastNavTapAt >= 5_000L) {
                        strand(session, false, now);
                        DiagnosticLog.log(this, "messages", "the chat's first labels, as written: "
                                + NameTrail.heading(scan.text));
                        cancelMessageSend("wrong_chat (title unconfirmed: " + session.titleWaitWhy + ")", true);
                        return;
                    }
                    scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
                    return;
                }
                // Someone else's: only once it has read so on two reads apart, after the chat settled.
                if (now < settledAt) {
                    scheduleMessageSendTick(settledAt - now);
                    return;
                }
                if (session.titleBadSince < 0) {
                    session.titleBadSince = now;
                    scheduleMessageSendTick(CustomerMessageSender.TITLE_SETTLE_MS);
                    return;
                }
                if (now - session.titleBadSince < CustomerMessageSender.TITLE_SETTLE_MS) {
                    scheduleMessageSendTick(session.titleBadSince + CustomerMessageSender.TITLE_SETTLE_MS - now);
                    return;
                }
                // Never Back out of the delivery screen itself: only out of a chat.
                // A chat the send opened, with a back arrow and no Directions, is one whatever its words (0.7.14).
                boolean openedChat = session.openedChatNav && scan.directionsButton == null
                        && scan.chatBackButton != null;
                boolean deliveryScreen = !openedChat && DasherScene.showsRoute(scan.text)
                        && !CustomerMessageSender.isChatOrInboxScreen(scan.text);
                if (!deliveryScreen && session.verifyBackouts < CustomerMessageSender.MAX_VERIFY_BACKOUTS
                        && stepBackFromChat(scan, look, now)) {
                    session.verifyBackouts++;
                    session.navDepth = Math.max(0, session.navDepth - 1);
                    session.openedChatNav = false;
                    session.forgetChatTitle();
                    session.focusedInput = false;
                    session.fillRetries = 0;
                    session.lastNavWasBridge = false;
                    session.lastNavTapAt = now;
                    session.lastTapScreenKey = "";
                    session.lastTapIncrementedDepth = false;
                    session.resetScreenExploration();
                    DiagnosticLog.log(this, "messages", "customer message: left a chat whose title " + title.why
                            + " (" + title.counts + ")");
                    scheduleMessageSendTick(CustomerMessageSender.BACK_SETTLE_MS);
                    return;
                }
                cancelMessageSend("wrong_chat (" + title.why + "; " + title.counts + ")", true);
                return;
            }
        }

        if (session.titleVerified && !session.tappedSend) session.beforeSend = beforeSend(session, scan);

        // Step 1: Chat input visible -> focus if needed, then enter exact user-approved text via ACTION_PASTE
        // (transient clipboard is cleared immediately on Send or cancel, never left behind as a fallback).
        if (chatComposerReady && !session.filledText && session.titleVerified) {
            if (CustomerMessageSender.hasExpectedText(scan.chatInput, session.text)) {
                session.filledText = true;
                scheduleMessageSendTick(CustomerMessageSender.SIGNAL_MS);
                return;
            }
            if (!scan.chatInput.isFocused() && !session.focusedInput) {
                session.focusedInput = true;
                focusChatInput(scan.chatInput, now);
                session.focusedAt = SystemClock.uptimeMillis();
                scheduleMessageSendTick(CustomerMessageSender.SIGNAL_MS);
                return;
            }
            // Focused by the app: pasted once Dasher shows it so, or the old wait is over.
            if (!scan.chatInput.isFocused() && session.focusedAt >= 0
                    && now - session.focusedAt < CustomerMessageSender.FOCUS_WAIT_MS) {
                scheduleMessageSendTick(CustomerMessageSender.SIGNAL_MS);
                return;
            }
            boolean pasted = pasteChatInput(session, scan.chatInput, now);
            session.fillRetries++;
            if (pasted) {
                session.filledText = true;
                session.pastedAt = SystemClock.uptimeMillis();
                scheduleMessageSendTick(CustomerMessageSender.SIGNAL_MS);
                return;
            }
            if (!session.focusedInput) {
                session.focusedInput = true;
                focusChatInput(scan.chatInput, now);
                scheduleMessageSendTick(320L);
                return;
            }
            if (session.fillRetries >= CustomerMessageSender.MAX_FILL_RETRIES) {
                cancelMessageSend("paste_refused", true);
                return;
            }
            scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
            return;
        }

        // Step 2: Text pasted -> verify it took (if empty on Compose, focus then retry), then tap Send.
        if (session.filledText && !session.tappedSend) {
            boolean textConfirmed = scan.chatInput != null
                    && CustomerMessageSender.hasExpectedText(scan.chatInput, session.text);
            // Never pasted again while the first may still be on its way in: that would double the message.
            if (scan.chatInput != null && !textConfirmed && session.pastedAt >= 0
                    && now - session.pastedAt < CustomerMessageSender.PASTE_WAIT_MS) {
                scheduleMessageSendTick(CustomerMessageSender.SIGNAL_MS);
                return;
            }
            if (scan.chatInput != null && !textConfirmed) {
                if (!scan.chatInput.isFocused() && !session.focusedInput) {
                    session.focusedInput = true;
                    session.filledText = false;
                    focusChatInput(scan.chatInput, now);
                    scheduleMessageSendTick(320L);
                    return;
                }
                if (session.fillRetries < CustomerMessageSender.MAX_FILL_RETRIES) {
                    session.fillRetries++;
                    if (!scan.chatInput.isFocused()) {
                        focusChatInput(scan.chatInput, now);
                    }
                    pasteChatInput(session, scan.chatInput, now);
                    session.pastedAt = SystemClock.uptimeMillis();
                    scheduleMessageSendTick(CustomerMessageSender.SIGNAL_MS);
                    return;
                }
            }
            AccessibilityNodeInfo sendTarget = scan.chatSend;
            if (sendTarget == null && textConfirmed) {
                sendTarget = scan.chatAdjacentSend;
            }
            if (sendTarget != null && sendTarget.isVisibleToUser() && sendTarget.isEnabled()
                    && hasClickAction(sendTarget)) {
                // Checked again right before Send, from this very read (0.6.85): the chat checked twice before the
                // paste, its message box in the same window, and nothing in the chat's part naming anyone else.
                ChatTitle title = chatTitle(session, scan);
                if (scan.chatInput == null || !title.partFound) {
                    scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
                    return;
                }
                boolean sameChat = session.titleVerified
                        && scan.chatInput.getWindowId() == session.titleWindowId;
                if (!sameChat || (title.verdict != ChatTitle.OK && title.verdict != ChatTitle.WAIT)) {
                    cancelMessageSend("wrong_chat_after_paste (" + (!sameChat
                            ? "not the chat checked before the paste" : title.why) + ")", true);
                    return;
                }
                // The name must be there as Send is tapped (0.7.61; the owner: "if it can't confirm the name it shouldn't
                // send the message"). A read may miss it while the keyboard comes up: looked at again for a moment.
                if (title.verdict != ChatTitle.OK) {
                    if (session.nameGoneAt < 0) session.nameGoneAt = now;
                    if (now - session.nameGoneAt < CustomerMessageSender.NAME_BACK_MS) {
                        scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
                        return;
                    }
                    DashSummary.dashStep(this, "not sent: at Send the chat " + title.why, false);
                    cancelMessageSend("wrong_chat_after_paste (no name at Send: " + title.why + ")", true);
                    return;
                }
                session.nameGoneAt = -1;
                // What the title said as Send was tapped (0.7.60), in fixed words.
                DashSummary.dashStep(this, "at Send the chat " + title.why + (session.others.isEmpty() ? ""
                        : "; other customers known " + session.others.size()), false);
                session.sentOnDeliveryScreen = DasherScene.showsRoute(scan.text)
                        && !CustomerMessageSender.isChatOrInboxScreen(scan.text);
                if (tapChatControl(sendTarget, now)) {
                    onMessageSentTapped(session, now);
                } else {
                    cancelMessageSend("send_click_refused", true);
                }
                return;
            }
            scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
            return;
        }

        String screenKey = screenNavSignature(scan.text);
        boolean inAppNav = directionsShown(withParts(scan));
        boolean inChatOverlay = CustomerMessageSender.isChatOverlayOrInbox(scan.text);

        boolean navSettled = session.navTaps == 0
                || (session.lastNavTapAt >= 0 && now - session.lastNavTapAt >= CustomerMessageSender.NAV_SETTLE_MS);
        boolean scrollSettled = session.totalScrolls == 0
                || (session.lastScrollAt >= 0 && now - session.lastScrollAt >= CustomerMessageSender.SCROLL_SETTLE_MS);

        // Reconcile no-op nav taps and no-op scrolls once settled so depth never inflates and scrolls don't stall.
        if (navSettled && !session.lastTapScreenKey.isEmpty()) {
            if (screenKey.equals(session.lastTapScreenKey) && session.lastTapIncrementedDepth) {
                session.navDepth = Math.max(0, session.navDepth - 1);
                session.lastNavWasBridge = false;
            }
            session.lastTapScreenKey = "";
            session.lastTapIncrementedDepth = false;
        }
        if (scrollSettled && !session.lastScrollScreenKey.isEmpty()) {
            if (screenKey.equals(session.lastScrollScreenKey)) {
                if (session.lastScrollForward) session.scrollDownExhausted = true;
                else session.scrollUpExhausted = true;
            }
            session.lastScrollScreenKey = "";
        }
        if (customerChosen(session, scan, look, screenKey, now)) return;
        if (chatNotOpened(session, scan, look, screenKey, now)) return;
        if (scan.chatNotReady != null && !session.chatNotReadyNoted) {
            session.chatNotReadyNoted = true;
            DiagnosticLog.log(this, "messages", "Dasher's chat control (" + controlShape(scan.chatNotReady)
                    + ") takes no tap yet; the card around it (" + controlShape(scan.chatNotReadyWithin)
                    + ") is not tapped for it");
        }

        // Step 3a: Direct visible chat button -> Call-adjacent chat icon -> customer row inside Messages/Contact sheet.
        // Only controls that can reach the recipient: one naming someone else is never tapped, nor an unnamed one on a
        // screen naming another customer (a stacked pickup, a list), where it could be that customer's (0.6.84).
        Set<String> screenNames = screenCustomerNames(scan, session);
        // A hello with no name to check (0.6.88) opens its chat only by an unnamed control in the delivery screen's
        // own "Customer" row: never an inbox row, a thread, another screen's control, or one naming anyone.
        boolean nameless = session.nameless && session.recipient.isEmpty();
        // Current dash's own rows are Dasher's tasks, never tapped (0.7.28); by it, only a lone row with the name is.
        boolean onCurrentDash = CustomerMessages.isCurrentDashScreen(scan.text);
        AccessibilityNodeInfo taskRow = nameless || onCurrentDash || scan.chatInput != null
                || scan.chatThreadRows.size() < 2 ? null : currentTaskRow(session, scan);
        boolean twoRows = session.viaDash && scan.chatThreadRows.size() > 1;
        // The app's tap is still opening the chat (0.7.40): a second tap then was refused, and the chat that had just
        // come up was closed again.
        boolean chatOpening = session.openedChatNav && !inChatOverlay && !session.viaDash
                && (ChatControlMemory.chatWindow(dasherFront) || screenKey.equals(session.chatTapScreen));
        if (session.navTaps < CustomerMessageSender.MAX_NAV_TAPS && navSettled && !chatOpening) {
            AccessibilityNodeInfo directTarget = null;
            String directKey = "";
            boolean threadTap = false;
            Scan rowScan = scan;
            AccessibilityNodeInfo lone = nameless ? loneChatControl(session, scan, screenNames) : null;
            Scan.NavCandidate bestDirect = pickNavCandidate(
                    scan.chatButtons, screenKey, session.tappedScreenNavKeys, false,
                    c -> chatOpenTie(session, c.person, screenNames) >= 0
                            && (!nameless || (c.person.isEmpty() && screenNames.isEmpty()
                                    && (rowScan.inCustomerRow(c.node, session.helloRow) || c.node.equals(lone)
                                            || (session.helloRows <= 1
                                                    && c.priority == Scan.LEARNED_CHAT_RANK)))));
            if (taskRow != null && !session.tappedScreenNavKeys.contains(screenKey + "|task-row")) {
                directTarget = taskRow;
                directKey = "task-row";
                noteChatRows(scan, "one opened");
                threadTap = true;
            } else if (bestDirect != null) {
                directTarget = bestDirect.node;
                directKey = bestDirect.key;
            } else if (scan.chatAdjacentToCall != null
                    && !session.tappedScreenNavKeys.contains(screenKey + "|adj:call")
                    && scan.chatAdjacentToCall.isVisibleToUser() && scan.chatAdjacentToCall.isEnabled()
                    && hasClickAction(scan.chatAdjacentToCall)
                    && chatOpenTie(session, scan.callAnchorPerson, screenNames) >= 0
                    && (!nameless || ((scan.callAnchorPerson == null || scan.callAnchorPerson.isEmpty())
                            && screenNames.isEmpty() && scan.inCustomerRow(scan.chatAdjacentToCall, session.helloRow)))) {
                directTarget = scan.chatAdjacentToCall;
                directKey = "adj:call";
            } else if (inChatOverlay && !nameless && !onCurrentDash && !twoRows) {
                Scan.NavCandidate inboxThread = pickNavCandidate(
                        scan.chatThreads, screenKey, session.tappedScreenNavKeys, false,
                        c -> chatOpenTie(session, c.person, screenNames) >= 0);
                if (inboxThread != null) {
                    directTarget = inboxThread.node;
                    directKey = inboxThread.key;
                    threadTap = true;
                }
            }
            if (nameless && directTarget == null && !session.namelessNoted && !inChatOverlay) {
                // Once a send: what the delivery screen offered the hello with no name, in fixed words and counts.
                session.namelessNoted = true;
                int inRow = 0;
                for (Scan.NavCandidate c : scan.chatButtons) if (scan.inCustomerRow(c.node)) inRow++;
                DiagnosticLog.log(this, "dashflow", "hello without a name: Customer row "
                        + (scan.customerRow == null ? "not shown" : "shown") + ", chat controls "
                        + scan.chatButtons.size() + " (" + inRow + " in that row), call-adjacent "
                        + (scan.chatAdjacentToCall == null ? "none" : "one")
                        + (session.dashName.isEmpty() ? ", name not known" : ", name known"));
            }
            if (directTarget != null) {
                ownChatTapAt = now;
                if (tapChatControl(directTarget, now)) {
                    session.forgetChatTitle();
                    session.navTaps++;
                    session.navDepth++;
                    session.openedChatNav = true;
                    session.tapEndedAt = SystemClock.uptimeMillis();
                    session.threadNamed |= threadTap;
                    session.loneTap = lone != null && directTarget.equals(lone)
                            && !scan.inCustomerRow(directTarget, session.helloRow);
                    session.lastNavWasBridge = threadTap && !inChatOverlay;
                    session.lastNavTapAt = now;
                    session.lastTapScreenKey = screenKey;
                    session.lastTapIncrementedDepth = true;
                    session.tappedScreenNavKeys.add(screenKey + "|" + directKey);
                    session.chatTapScreen = screenKey;
                    session.chatTapKey = screenKey + "|" + directKey;
                    session.chatTapControl = controlShape(directTarget);
                    session.chatTapMap = chatControlMap(scan);
                    session.resetScreenExploration();
                    scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
                } else if (session.openedChatNav && session.automatic) {
                    // The screen is changing to the chat already: looked at again, not given up.
                    scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
                } else {
                    noteChatScreen(scan, look, "refused " + controlShape(directTarget));
                    cancelMessageSend("chat_open_refused", true);
                }
                return;
            }
        }

        // Step 3b: Off-screen chat reveal (once) -> native bottom-sheet expand (once) -> vertical scroll DOWN -> UP.
        // On turn-by-turn nav screens, skip blind map scrolling until nav exit has been attempted.
        if (scrollSettled && session.totalScrolls < CustomerMessageSender.MAX_TOTAL_SCROLLS) {
            if (scan.chatButtonOffScreen != null && !session.offScreenRevealTried) {
                session.offScreenRevealTried = true;
                session.lastScrollAt = now;
                if (revealChatControl(scan.chatButtonOffScreen, now)) {
                    session.totalScrolls++;
                    scheduleMessageSendTick(CustomerMessageSender.SCROLL_SETTLE_MS);
                    return;
                }
            }
            // A message going by itself opens no sheet and never scrolls Dasher's order down (0.7.21): that is you
            // going through the pickup.
            if (scan.chatExpandable != null && !session.expandedOnScreen && !session.automatic) {
                session.expandedOnScreen = true;
                session.lastScrollAt = now;
                if (expandChatSheet(scan.chatExpandable, now)) {
                    session.totalScrolls++;
                    scheduleMessageSendTick(CustomerMessageSender.SCROLL_SETTLE_MS);
                    return;
                }
            }
            if (!inAppNav || session.navExitAttempts >= 2) {
                if (!session.scrollDownExhausted && !session.automatic
                        && session.scrollsDownOnScreen < CustomerMessageSender.MAX_SCROLLS_PER_DIR
                        && scan.chatScrollable != null) {
                    session.lastScrollAt = now;
                    if (scrollChatSheet(scan.chatScrollable, true, now)) {
                        session.totalScrolls++;
                        session.scrollsDownOnScreen++;
                        session.lastScrollScreenKey = screenKey;
                        session.lastScrollForward = true;
                        scheduleMessageSendTick(CustomerMessageSender.SCROLL_SETTLE_MS);
                        return;
                    } else {
                        session.scrollDownExhausted = true;
                    }
                }
                if (!session.scrollUpExhausted
                        && session.scrollsUpOnScreen < CustomerMessageSender.MAX_SCROLLS_PER_DIR
                        && scan.chatScrollable != null) {
                    session.lastScrollAt = now;
                    if (scrollChatSheet(scan.chatScrollable, false, now)) {
                        session.totalScrolls++;
                        session.scrollsUpOnScreen++;
                        session.lastScrollScreenKey = screenKey;
                        session.lastScrollForward = false;
                        scheduleMessageSendTick(CustomerMessageSender.SCROLL_SETTLE_MS);
                        return;
                    } else {
                        session.scrollUpExhausted = true;
                    }
                }
            }
        }

        // Step 3c: In-app nav exit & prioritized multi-screen bridges.
        // On Dasher's turn-by-turn navigation screen, exit nav cleanly to reach the delivery card before trying
        // lower-priority overflow/menu buttons (which often open map audio/route settings instead of delivery chat).
        // Nor does it look for the chat behind Dasher's other controls (details, tasks, more options) (0.7.21).
        Scan.NavCandidate bestBridge = nameless || session.automatic ? null : pickNavCandidate(
                scan.chatBridges, screenKey, session.tappedScreenNavKeys, true, null);
        Scan.NavCandidate bestThread = nameless || onCurrentDash || twoRows ? null : pickNavCandidate(
                scan.chatThreads, screenKey, session.tappedScreenNavKeys, false,
                c -> chatOpenTie(session, c.person, screenNames) >= 0);
        if (session.navTaps < CustomerMessageSender.MAX_NAV_TAPS && navSettled) {
            boolean preferNavExit = inAppNav && session.navExitAttempts < 2
                    && (bestBridge == null || bestBridge.priority < 4);
            if (preferNavExit) {
                boolean exited = false;
                String exitKey = scan.navExitKey.isEmpty() ? "nav:exit" : scan.navExitKey;
                boolean canTapExitBtn = scan.navExitButton != null
                        && !session.tappedScreenNavKeys.contains(screenKey + "|" + exitKey)
                        && scan.navExitButton.isVisibleToUser() && scan.navExitButton.isEnabled()
                        && hasClickAction(scan.navExitButton);
                if (canTapExitBtn && tapChatControl(scan.navExitButton, now)) {
                    session.tappedScreenNavKeys.add(screenKey + "|" + exitKey);
                    exited = true;
                } else {
                    boolean dasherFront = look != null && !look.split
                            && (look.dasherActive || dasherRootUnderIme(look) != null);
                    if (dasherFront && performGlobalBackForChat(now)) {
                        exited = true;
                    }
                }
                if (exited) {
                    session.exitedNavigation = true;
                    directionsFront = false;
                    session.navExitAttempts++;
                    session.navTaps++;
                    session.lastNavWasBridge = false;
                    session.lastNavTapAt = now;
                    session.lastTapScreenKey = screenKey;
                    session.lastTapIncrementedDepth = false;
                    session.resetScreenExploration();
                    scheduleMessageSendTick(CustomerMessageSender.NAV_SETTLE_MS);
                    return;
                }
            }
            Scan.NavCandidate chosen = null;
            boolean chosenIsLowBridge = false;
            if (bestBridge != null && bestBridge.priority >= 4) {
                chosen = bestBridge;
            } else if (bestThread != null) {
                chosen = bestThread;
            } else if (bestBridge != null) {
                chosen = bestBridge;
                chosenIsLowBridge = bestBridge.priority <= 2;
            }
            if (chosen != null) {
                // A thread row names the recipient (only such rows are kept); the chat it opens is still checked by its
                // own title before anything is pasted.
                if (tapChatControl(chosen.node, now)) {
                    if (chosen == bestThread) {
                        ownChatTapAt = now;
                        session.openedChatNav = true;
                        session.tapEndedAt = SystemClock.uptimeMillis();
                        session.threadNamed = true;
                    }
                    session.forgetChatTitle();
                    session.navTaps++;
                    session.navDepth++;
                    session.lastNavWasBridge = true;
                    session.lastNavTapAt = now;
                    session.lastTapScreenKey = screenKey;
                    session.lastTapIncrementedDepth = true;
                    session.tappedScreenNavKeys.add(screenKey + "|" + chosen.key);
                    if (chosenIsLowBridge) {
                        session.tappedScreenNavKeys.add("global|" + chosen.key);
                    }
                    session.resetScreenExploration();
                    scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
                } else {
                    cancelMessageSend("chat_open_refused", true);
                }
                return;
            }
        }

        // Step 3d: Dead-end bridge backtrack — if a bridge opened a screen with no chat controls after settling and
        // exhausting expand/scroll, step back so remaining higher/other controls on the prior screen can be tried.
        boolean screenScrollDone = scan.chatScrollable == null
                || (inAppNav && session.navExitAttempts < 2)
                || session.totalScrolls >= CustomerMessageSender.MAX_TOTAL_SCROLLS
                || ((session.scrollDownExhausted || session.automatic
                        || session.scrollsDownOnScreen >= CustomerMessageSender.MAX_SCROLLS_PER_DIR)
                    && (session.scrollUpExhausted
                        || session.scrollsUpOnScreen >= CustomerMessageSender.MAX_SCROLLS_PER_DIR));
        boolean screenExpandDone = scan.chatExpandable == null || session.expandedOnScreen || session.automatic;
        if (session.lastNavWasBridge && session.navDepth > 0
                && session.backtracks < CustomerMessageSender.MAX_BACKTRACKS
                && navSettled && scrollSettled && screenExpandDone && screenScrollDone
                && !OfferEvidence.isIdle(scan.text) && !OfferEvidence.isDashOver(scan.text)
                && !OfferEvidence.isPreDashHome(scan.text) && !DasherScene.showsEndDashQuestion(scan.text)) {
            if (stepBackFromChat(scan, look, now)) {
                session.navDepth = Math.max(0, session.navDepth - 1);
                session.lastNavWasBridge = false;
                session.backtracks++;
                session.lastNavTapAt = now;
                session.lastTapScreenKey = "";
                session.lastTapIncrementedDepth = false;
                session.resetScreenExploration();
                scheduleMessageSendTick(CustomerMessageSender.BACK_SETTLE_MS);
                return;
            }
        }

        // A message going by itself gives up as soon, whatever it scrolled or left (0.7.29): it sat to its deadline.
        boolean noChatYet = session.automatic ? !session.openedChatNav && !session.viaDash
                : session.navTaps == 0 && session.totalScrolls == 0;
        if (noChatYet && now - Math.max(session.beganAt, Math.max(session.dashDoneAt, session.lastNavTapAt))
                >= CustomerMessageSender.NO_CHAT_TIMEOUT_MS) {
            noteChatScreen(scan, look, "no chat control taken");
            cancelMessageSend("no_chat_button (inNav=" + inAppNav
                    + ",navExit=" + (scan.navExitButton != null)
                    + ",chatBtn=" + (scan.chatButton != null)
                    + ",offBtn=" + (scan.chatButtonOffScreen != null)
                    + ",exp=" + (scan.chatExpandable != null)
                    + ",bridge=" + (scan.chatBridge != null)
                    + ",bridgePrio=" + scan.chatBridgePriority
                    + ",scroll=" + (scan.chatScrollable != null)
                    + ",callAnc=" + (scan.callAnchor != null)
                    + ",callAdj=" + (scan.chatAdjacentToCall != null)
                    + ",input=" + (scan.chatInput != null)
                    + ",clicks=" + scan.clickable
                    + ",trunc=" + scan.truncated + "; " + chatControlShapes(scan) + ")", true);
            return;
        }
        scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
    }

    /**
     * Post-send un-navigation: after Dasher's Send button was tapped and the message settled, cleanly steps back out
     * of chat/inbox/contact/details screens until Dasher's delivery/route screen is back in view — and if we exited
     * in-app navigation to reach chat, taps Dasher's Directions control to resume navigation. Never presses Back over
     * offers, confirmations, idle/end-dash screens, or other apps.
     */
    private void stepMessageReturn(Scan primaryScan, Look look, long now) {
        CustomerMessageSender.Session session = messageSend;
        if (session == null || !session.returning) return;
        if (!stopped && !scannerFaulted && !phoneReadable()) {
            holdForScreenOff(now);
            return;
        }
        if (stopped || scannerFaulted || !Consent.accepted(this) || !CustomerMessageStore.tracking(this)) {
            completeMessageSend("return_unavailable");
            return;
        }
        if (session.expired(now)) {
            completeMessageSend("return_deadline");
            return;
        }
        if (PersonalText.hardAccountScreen(primaryScan.text)
                || OfferEvidence.isIdle(primaryScan.text)
                || OfferEvidence.isDashOver(primaryScan.text)
                || OfferEvidence.isPreDashHome(primaryScan.text)
                || DasherScene.showsEndDashQuestion(primaryScan.text)) {
            completeMessageSend("return_stopped_screen");
            return;
        }
        Scan scan = primaryScan;
        if (scan.chatInput == null
                && (scan.chatBackButton == null || (session.exitedNavigation && scan.directionsButton == null))) {
            Scan elsewhere = chatElsewhere(look, primaryScan);
            if (elsewhere != null) scan = elsewhere;
        }

        // Wait briefly after Send so Dasher dispatches the message cleanly before closing chat.
        // Its box empty again says it did (0.7.35).
        boolean took = scan.chatInput != null && !CustomerMessageSender.hasExpectedText(scan.chatInput, session.text)
                && now - session.sentAt >= CustomerMessageSender.SENT_SHOWN_MS;
        long postSendWait = CustomerMessageSender.POST_SEND_SETTLE_MS - (now - session.sentAt);
        if (postSendWait > 0 && !took) {
            scheduleMessageSendTick(Math.min(postSendWait, CustomerMessageSender.SIGNAL_MS));
            return;
        }
        // Count a real screen exit as soon as the chat composer disappears (keyboard-only Back keeps chatInput visible).
        // Only once Back has had its time: a half-drawn screen shows no box either (0.7.35).
        if (session.sawInputBeforeLastBack && scan.chatInput == null
                && now - session.lastBackAt >= CustomerMessageSender.BACK_SETTLE_MS) {
            session.screenExits++;
            session.sawInputBeforeLastBack = false;
        }

        boolean inAppNav = directionsShown(withParts(scan));
        boolean inChatOverlay = CustomerMessageSender.isChatOverlayOrInbox(scan.text);

        if (scan.chatInput == null && !inChatOverlay && inAppNav) {
            // Back on directions already: with dash flow automation they are watched for a while all the same, so a
            // drop back to the delivery screen is answered with Directions again.
            if (session.wantsDirections) {
                beginNav(session, now, "back on directions after the message");
                stepMessageNav(scan, look, now);
            } else {
                completeMessageSend("returned_to_nav");
            }
            return;
        }

        // Current dash (0.7.28) is a screen the send went through, not the delivery's.
        boolean backOnDelivery = scan.chatInput == null && !inChatOverlay && DasherScene.showsRoute(scan.text)
                && !CustomerMessages.isCurrentDashScreen(scan.text);
        if (backOnDelivery) {
            boolean mainDeliveryAction = scan.directionsButton != null
                    || CustomerMessages.isPickupScreen(scan.text)
                    || CustomerMessages.isActiveDropoffLeg(scan.text);
            // Dasher's delivery screen itself (its main action, no back arrow of its own, or as many screens left as
            // the send opened): never Back from here, which would back out of the delivery (the owner: "the app wants
            // to back out and I have to fight it").
            if (mainDeliveryAction || session.screenExits >= session.navDepth || scan.chatBackButton == null) {
                if (session.exitedNavigation || session.wantsDirections) {
                    // Directions next: resumed when the send left them (since 0.6.83), opened after the picked-up
                    // message with dash flow automation on (0.6.84), and tapped again if Dasher drops back.
                    beginNav(session, now, session.exitedNavigation
                            ? "resuming directions the send left" : "after the picked-up message");
                    stepMessageNav(scan, look, now);
                } else {
                    completeMessageSend("returned_to_route");
                }
                return;
            }
        }
        if (session.lastBackAt >= 0) {
            long backWait = CustomerMessageSender.BACK_SETTLE_MS - (now - session.lastBackAt);
            if (backWait > 0) {
                scheduleMessageSendTick(Math.min(backWait, CustomerMessageSender.RECHECK_MS));
                return;
            }
        }

        boolean enoughExits = scan.chatInput == null && !inChatOverlay
                && session.screenExits >= Math.max(1, session.navDepth);
        if (enoughExits) {
            // Out of every screen the send opened: no more Back, even on a screen not read as the delivery's (0.6.83
            // kept pressing Back here until it saw Directions). Directions, when next, wait for the delivery screen.
            if (session.exitedNavigation || session.wantsDirections) {
                beginNav(session, now, session.exitedNavigation
                        ? "resuming directions the send left" : "after the picked-up message");
                stepMessageNav(scan, look, now);
            } else {
                completeMessageSend("returned_to_route");
            }
            return;
        }
        if (session.backSteps >= session.maxBackSteps) {
            completeMessageSend("return_max_steps");
            return;
        }

        boolean hadInput = scan.chatInput != null;
        if (stepBackFromChat(scan, look, now)) {
            session.backSteps++;
            session.lastBackAt = now;
            session.sawInputBeforeLastBack = hadInput;
            if (!hadInput) session.screenExits++;
            // Looked at sooner; another Back still waits its full time.
            scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
        } else {
            completeMessageSend("return_back_unavailable");
        }
    }

    /** Chats with a holiday wish of the app's (0.7.55): the customer, lower case, "" for one unnamed; in memory only. */
    private final java.util.Map<String, Long> wishedChats = new java.util.HashMap<>();

    /**
     * Whether {@code who}'s chat already has the wish. Unsure, it is left out: said once too few is better than twice. So
     * after one in a chat that named no one, only a hello, a chat's first message, says it.
     */
    private boolean wished(String who, boolean hello, long now) {
        Long named = who.isEmpty() ? null : wishedChats.get(who);
        Long unnamed = wishedChats.get("");
        return (named != null && now - named < THANKED_FOR_MS) || (!hello && (who.isEmpty() || (unnamed != null
                && now - unnamed < THANKED_FOR_MS)));
    }

    /** Records a successful Send tap immediately and either finishes in place or un-navigates back to the route. */
    private void onMessageSentTapped(CustomerMessageSender.Session session, long now) {
        clearTransientClipboard(session);
        if (session.delivered) dropEnded(session, true, "", now);
        else if (!session.newOrder) messageTracker.markSent(session.stage, session.text, now);
        else if (!session.thanks) messageTracker.newOrderHelloSent(session.recipient, session.text);
        if (Holiday.saidIn(session.text)) wishedChats.put(session.wishKey, now);
        if (session.thanks) thanksEnded(session, true, "");
        if (session.nameless && !session.chatPerson.isEmpty()) session.greeted.add(session.chatPerson);
        if (session.nameless && !session.chooserPerson.isEmpty()) session.greeted.add(session.chooserPerson);
        if (session.legChat && !session.recipient.isEmpty()) {
            session.greeted.add(session.recipient.toLowerCase(Locale.US));
        }
        if (session.stage == CustomerMessages.Stage.GREETING) messageTracker.helloWentTo(session.greeted);
        String helloedNow = !session.recipient.isEmpty() ? session.recipient
                : !session.chatPerson.isEmpty() ? session.chatPerson : session.chooserPerson;
        if (session.stage == CustomerMessages.Stage.GREETING && !session.newOrder && !helloedNow.isEmpty()) {
            if (!messageTracker.legKey().equals(legHelloKey)) legHelloTo.clear();
            legHelloKey = messageTracker.legKey();
            legHelloTo.add(helloedNow.toLowerCase(Locale.US));
        }
        if (session.legChat && session.stage == CustomerMessages.Stage.ARRIVED) {
            if (!messageTracker.legKey().equals(hereToldLeg)) hereTold.clear();
            hereToldLeg = messageTracker.legKey();
            hereTold.addAll(session.greeted);
        }
        if (session.legChat && session.stage == CustomerMessages.Stage.GREETING) {
            helloed.addAll(session.greeted);
            if (session.dashRound && session.helloRow + 1 >= session.helloRows) helloRoundSeed = helloedSeed;
        }
        messagePrompt = null;
        scheduleMessageCadence(now);
        // What worked, to hold a failure against (0.7.40): only "sent" was kept, never by which control or screen.
        if (DashSummary.collecting(this)) {
            String worked = "sent " + (session.thanks ? "REPLY" : session.stage.name()) + " in " + (now - session.beganAt) / 100 / 10.0 + " s by "
                    + (session.chatTapControl.isEmpty() ? "a chat already open" : session.chatTapControl) + " on ["
                    + session.chatTapMap + "]";
            DashTrace.outcome(System.currentTimeMillis(), worked.length() > 1_400 ? worked.substring(0, 1_400) : worked);
        }
        DiagnosticLog.log(this, "messages", "customer message sent " + (now - session.beganAt) / 100 / 10.0
                + " s after it began (chat opened at "
                + (session.lastNavTapAt < 0 ? "-" : String.valueOf((session.lastNavTapAt - session.beganAt) / 100 / 10.0))
                + ", checked at " + (session.titleVerifiedAt - session.beganAt) / 100 / 10.0 + "): stage="
                + session.stage.name()
                + " (navDepth=" + session.navDepth + ",exitedNav=" + session.exitedNavigation
                + ",scrolls=" + session.totalScrolls + ")");
        onMain(() -> Toast.makeText(this, "Message sent.", Toast.LENGTH_SHORT).show());
        if (session.wantsDirections && session.navDepth == 0 && !session.exitedNavigation
                && session.sentOnDeliveryScreen) {
            // Sent from the delivery screen itself: nothing to step back out of before Directions.
            session.tappedSend = true;
            session.sentAt = now;
            beginNav(session, now, "after the picked-up message");
            scheduleMessageSendTick(CustomerMessageSender.POST_SEND_SETTLE_MS);
            syncOverlay();
        } else if (session.navDepth > 0 || session.exitedNavigation || session.wantsDirections) {
            session.startReturn(SystemClock.uptimeMillis());
            scheduleMessageSendTick(CustomerMessageSender.SENT_SHOWN_MS);
            syncOverlay();
        } else {
            completeMessageSend("sent_in_place");
        }
    }

    /**
     * Dash flow automation (0.6.84; the owner: "when the 'picked up' message is sent ... continue to automate the
     * dash app process by clicking onto the gps nav ... it should be robust"): opens Dasher's GPS directions from the
     * delivery screen and keeps them open, tapping Directions again (a few times at most) when Dasher drops back to
     * the delivery screen. It never presses Back; the user's touch, an offer or the phase's deadline ends it.
     */
    private void beginNav(CustomerMessageSender.Session session, long now, String why) {
        session.startNav(now);
        DiagnosticLog.log(this, "dashflow", "opening GPS directions: " + why);
    }

    /** Skip on the picked-up message with dash flow automation on: GPS directions open without a message. */
    private void startDirectionsOnly(long now) {
        startDirections(CustomerMessages.Stage.ON_THE_WAY, now, "the picked-up message was skipped", true);
    }

    /**
     * GPS directions open without a message: a skipped card's, or Automate dash steps' when a stage's message is off,
     * already sent or cannot be sent (0.6.87). {@code readNow} reads Dasher at once (not from inside a read).
     */
    private void startDirections(CustomerMessages.Stage stage, long now, String why, boolean readNow) {
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        CustomerMessageSender.Session session = new CustomerMessageSender.Session(
                stage, "", messageTracker.customerFirstName(), config.dasherName, now);
        session.wantsDirections = true;
        session.automatic = !readNow;
        session.tappedSend = true;
        session.sentAt = now;
        messageSend = session;
        messageSendBeganAt = now;
        messageSendWatched = true;
        scanner.removeCallbacks(messageCadenceTick);
        main.post(syncWatch);
        beginNav(session, now, why);
        scanner.removeCallbacks(messageSendTick);
        messageSendTickScheduled = false;
        if (readNow) scanNow(now, "dash flow directions");
        if (messageSend != null && !messageSendTickScheduled) {
            scheduleMessageSendTick(readNow ? CustomerMessageSender.NAV_RECHECK_MS : CustomerMessageSender.RECHECK_MS);
        }
    }

    /**
     * Dash flow automation, Dasher read: directions up (Dasher's own turn-by-turn screen) are held until they have
     * stayed up {@link CustomerMessageSender#NAV_HOLD_MS}; Dasher's delivery screen with its Directions control gets
     * a tap, again after Dasher drops back, {@link CustomerMessageSender#MAX_DIRECTIONS_TAPS} taps at most. Never Back.
     */
    private void stepMessageNav(Scan scan, Look look, long now) {
        CustomerMessageSender.Session session = messageSend;
        if (session == null || !session.navigating) return;
        if (!stopped && !scannerFaulted && !phoneReadable()) {
            holdForScreenOff(now);
            return;
        }
        if (stopped || scannerFaulted || !Consent.accepted(this) || !CustomerMessageStore.tracking(this)) {
            completeMessageSend("nav_unavailable");
            return;
        }
        if (session.expired(now)) {
            completeMessageSend(session.navFirstSeenAt >= 0 ? "nav_open" : "nav_deadline");
            return;
        }
        // Opening directions after the picked-up message is the switch's; turned off meanwhile, it stops here.
        if (session.wantsDirections && !session.exitedNavigation && !DashAutomationStore.enabled(this)) {
            completeMessageSend("nav_turned_off");
            return;
        }
        if (PersonalText.hardAccountScreen(scan.text) || OfferEvidence.isIdle(scan.text)
                || OfferEvidence.isDashOver(scan.text) || OfferEvidence.isPreDashHome(scan.text)
                || DasherScene.showsEndDashQuestion(scan.text)) {
            completeMessageSend("nav_stopped_screen");
            return;
        }
        boolean navUp = scan.chatInput == null && directionsShown(withParts(scan));
        if (navUp) {
            noteNavUp(session, now, "Dasher's directions");
            if (now - session.navUpSince >= CustomerMessageSender.NAV_HOLD_MS) {
                completeMessageSend("nav_open");
                return;
            }
            scheduleMessageSendTick(CustomerMessageSender.NAV_RECHECK_MS);
            return;
        }
        noteNavDown(session, now);
        // Dasher's delivery screen, which carries Directions: not a chat or inbox (a message box of its own on the
        // delivery screen, as after a send made there, does not make it one).
        boolean onDelivery = !CustomerMessageSender.isChatOverlayOrInbox(scan.text)
                && !CustomerMessageSender.isChatOrInboxScreen(scan.text)
                && DasherScene.showsRoute(scan.text);
        boolean settled = session.directionsTappedAt < 0
                || now - session.directionsTappedAt >= CustomerMessageSender.DIRECTIONS_SETTLE_MS
                || (session.navLostAt >= 0 && now - session.navLostAt >= CustomerMessageSender.NAV_SETTLE_MS
                        && now - session.directionsTappedAt >= CustomerMessageSender.NAV_SETTLE_MS);
        AccessibilityNodeInfo directions = scan.directionsButton;
        if (onDelivery && settled && directions != null
                && session.directionsTaps < CustomerMessageSender.MAX_DIRECTIONS_TAPS
                && directions.isVisibleToUser() && directions.isEnabled() && hasClickAction(directions)) {
            if (tapChatControl(directions, now)) {
                session.directionsTaps++;
                session.directionsTappedAt = now;
                session.navLostAt = -1;
                DiagnosticLog.log(this, "dashflow", "tapped Directions (" + session.directionsTaps + " of "
                        + CustomerMessageSender.MAX_DIRECTIONS_TAPS
                        + (session.navDropBacks > 0 ? ", Dasher dropped back " + session.navDropBacks + "×" : "")
                        + ")");
                scheduleMessageSendTick(CustomerMessageSender.DIRECTIONS_SETTLE_MS);
            } else {
                completeMessageSend("nav_tap_refused");
            }
            return;
        }
        if (session.directionsTaps >= CustomerMessageSender.MAX_DIRECTIONS_TAPS && settled && onDelivery) {
            completeMessageSend("nav_gave_up (dropped back " + session.navDropBacks + "×)");
            return;
        }
        // A delivery screen with no Directions to tap (another layout, or scrolled away): not read for the whole
        // phase, and nothing is scrolled or searched for it.
        if (onDelivery && directions == null && session.directionsTaps == 0 && session.navFirstSeenAt < 0
                && now - session.navStartedAt >= CustomerMessageSender.NAV_NO_DIRECTIONS_MS) {
            logArrivalSaw(scan);
            completeMessageSend("nav_no_directions");
            return;
        }
        scheduleMessageSendTick(CustomerMessageSender.NAV_RECHECK_MS);
    }

    /**
     * Dash flow automation, Dasher not readable in front: a navigation app (Google Maps, Waze) in front counts as
     * directions up, as Dasher's Directions may open one; any other app in front ends the step, so nothing is tapped
     * when Dasher comes back. Only the app's package is asked, never its words, and it is never logged.
     */
    private void noteNavAway(Look look, long now) {
        CustomerMessageSender.Session session = messageSend;
        if (session == null || !session.navigating) return;
        if (session.expired(now)) {
            completeMessageSend(session.navFirstSeenAt >= 0 ? "nav_open" : "nav_deadline");
            return;
        }
        AccessibilityWindowInfo active = look == null ? null : look.activeApp;
        if (active == null || isOwnWindow(active.getId())) return;
        AccessibilityNodeInfo root;
        try {
            root = look.roots.containsKey(active) ? look.roots.get(active) : windowRoot(active, true);
        } catch (RuntimeException gone) {
            root = null;
        }
        CharSequence named = root == null ? null : root.getPackageName();
        if (named == null) return;
        String pkg = named.toString();
        if (DasherLaunch.DASHER_PACKAGE.equals(pkg) || getPackageName().equals(pkg)) return;
        if (!Peek.NAVIGATION.contains(pkg)) {
            completeMessageSend(session.navFirstSeenAt >= 0 ? "nav_open" : "nav_left_dasher");
            return;
        }
        noteNavUp(session, now, "a navigation app");
        if (now - session.navUpSince >= CustomerMessageSender.NAV_HOLD_MS) completeMessageSend("nav_open_app");
    }

    private void noteNavUp(CustomerMessageSender.Session session, long now, String where) {
        if (session.navFirstSeenAt < 0) {
            session.navFirstSeenAt = now;
            DiagnosticLog.log(this, "dashflow", "directions up (" + where + ") "
                    + Math.round((now - session.navStartedAt) / 100.0) / 10.0 + " s after the step began, "
                    + session.directionsTaps + " tap(s)");
        }
        if (session.navUpSince < 0) session.navUpSince = now;
        session.navLostAt = -1;
    }

    private void noteNavDown(CustomerMessageSender.Session session, long now) {
        if (session.navUpSince < 0) return;
        session.navDropBacks++;
        session.navUpSince = -1;
        session.navLostAt = now;
        DiagnosticLog.log(this, "dashflow", "Dasher dropped back from directions ("
                + session.navDropBacks + "×)");
    }

    /** Ends an already-sent customer message session after un-navigation finishes or stops cleanly. */
    /** At most this many Customer rows get a stacked delivery's hello (0.6.95). */
    private static final int MAX_STACK_HELLOS = 4;
    /** The stacked hello under way: its prompt and whether its step opens directions after the last row. */
    private CustomerMessages.Prompt stackHelloPrompt;
    /** Whom this delivery's hello went to (lower case, memory only), and the delivery whose every customer had it. */
    private final Set<String> helloed = new java.util.HashSet<>();
    /** Whom this pickup's own hello went to (0.7.63; lower case, memory only), and which pickup that was. */
    private final Set<String> legHelloTo = new java.util.HashSet<>();
    private String legHelloKey = "";
    private long helloedSeed = -1;
    private long helloRoundSeed = -1;
    /** Whom "I'm at the store" went to from the store's list, and at which pickup. */
    private final Set<String> hereTold = new java.util.HashSet<>();
    private String hereToldLeg = "";
    private boolean stackHelloDirections;

    /**
     * After a stacked hello went into row {@code done.helloRow}'s chat: the next row's send, or directions after the
     * last. A row that cannot be sent ends the round (its directions still open: the hello went to the others).
     */
    private boolean nextStackHello(CustomerMessageSender.Session done, String outcome, long now) {
        CustomerMessages.Prompt prompt = stackHelloPrompt;
        // Your touch or an offer during the return ends the round: nothing more opens by itself.
        boolean yours = outcome.startsWith("return_user") || outcome.startsWith("return_offer")
                || outcome.startsWith("return_left_dasher") || outcome.startsWith("return_disabled")
                || outcome.startsWith("return_cleared") || outcome.startsWith("return_route_ended")
                || outcome.startsWith("return_superseded");
        if (prompt == null || yours || !dashFlowReady() || !phoneReadable() || !isRouteForMessages()) {
            stackHelloPrompt = null;
            return false;
        }
        int next = done.helloRow + 1;
        boolean onDelivery = outcome.equals("sent_in_place") || outcome.equals("returned_to_route");
        if (next >= done.helloRows || !onDelivery) {
            stackHelloPrompt = null;
            if (stackHelloDirections) {
                startDirections(CustomerMessages.Stage.GREETING, now, "the stacked hello went to each customer",
                        false);
                return true;
            }
            return false;
        }
        CustomerMessageStore.Config config = CustomerMessageStore.load(this);
        // Every row's send leaves directions to this chain, which opens them once, after the last.
        startSend(prompt, "", "", config, now, true, false);
        messageSend.nameless = true;
        messageSend.earlier = done.earlier;
        messageSend.greeted = done.greeted;
        messageSend.helloRows = done.helloRows;
        messageSend.helloRow = next;
        messageSend.oneStore = done.oneStore;
        messageSend.legChat = done.legChat;
        messageSend.hereFor = done.hereFor;
        messageSend.hereForAll = done.hereForAll;
        messageSend.dashRound = done.dashRound;
        messageSend.dashForced = done.dashRound;
        messageSend.storePrompt = done.storePrompt;
        DiagnosticLog.log(this, "dashflow", "stacked hello: Customer row " + (next + 1) + " of " + done.helloRows);
        scheduleMessageSendTick(CustomerMessageSender.RECHECK_MS);
        return true;
    }

    /** When the app's own arrival step, with its tap on Arrived at store, last ended (scanner thread), or -1. */
    private long ownArrivedAt = -1;

    private void completeMessageSend(String outcome) {
        if (messageSend != null && messageSend.arriving && messageSend.arrivedTaps > 0 && !outcome.equals("arrived")
                && sceneLabels != null) {
            // Dasher's sheet after Arrived at store, not known as its at-store screen (0.7.30): in its button words.
            DiagnosticLog.log(this, "dashflow", "after Arrived at store, on " + (dasherFront.isEmpty() ? "?"
                    : dasherFront) + ": " + NameTrail.shape(sceneLabels));
        }
        CustomerMessageSender.Session session = messageSend;
        if (session == null) return;
        stepEndedAt = SystemClock.uptimeMillis();
        clearTransientClipboard(session);
        long now = SystemClock.uptimeMillis();
        if (session.arriving && session.arrivedTaps > 0) ownArrivedAt = now;
        messageSend = null;
        messageSendWatched = false;
        messageSendTickScheduled = false;
        scanner.removeCallbacks(messageSendTick);
        main.post(syncWatch);
        DiagnosticLog.log(this, session.arriving ? "dashflow" : "messages", (session.arriving
                ? "arrival step done: " : "customer message done: ") + outcome
                + " (backSteps=" + session.backSteps + ",exits=" + session.screenExits + ")");
        // An arrival step Dasher did not take: a second may run later (0.6.88), and when it left Dasher's directions,
        // or brought Dasher over a navigation app, on a pickup screen that does not place you at the store, the
        // directions come back at once, so you are never left without them on the road.
        boolean restoreDirections = false;
        if (session.arriving && !"arrived".equals(outcome)) {
            // Another app in front: nothing of Dasher could be tapped, so it is no try (0.7.30; the owner: "failed to
            // leave gps automatically on store arrival": he left Dasher a second after its directions were left, all
            // three tries went in 46 s behind the other app, and none was left when he came back).
            boolean away = outcome.startsWith("arrive_other_app") && arrivalAways < 10;
            if (away) {
                arrivalAways++;
                arrivalAwayLeg = messageTracker.legKey();
                arrivalAwayAt = now;
                DiagnosticLog.log(this, "dashflow", "another app is in front: the arrival step goes on once Dasher is "
                        + "back, still at the store");
            }
            messageTracker.arrivalMissed(now, away || outcome.startsWith("arrive_paused"));
            if (outcome.startsWith("return_user") && session.arrivedTaps == 0) {
                // The owner, 22 December 2026: "it also didn't arrive at restaurant automatically": a touch 4 s into
                // the step, Dasher still drawing, ended it, and its next try was 20 s off. Your touch still stops it.
                messageTracker.arrivalTouched(now);
                arrivalTouchAt = now;
                arrivalTouchedOff = true;
                main.post(syncWatch);
                scanner.removeCallbacks(arrivalTouchOver);
                scanner.postDelayed(arrivalTouchOver, 60_000L);
                DiagnosticLog.log(this, "dashflow", "your touch stopped the arrival step: it goes on once the phone "
                        + "is left alone 2.5 s, still at the store");
            }
            restoreDirections = (session.arriveExits > 0 || session.dasherOpened) && session.arrivedTaps == 0
                    ? outcome.startsWith("arrive_not_offered")
                    : (session.arriveExits > 0 || session.dasherOpened) && outcome.startsWith("arrive_gave_up");
        }
        DashSummary.dashStep(this, dashStepWord(session, outcome), dashStepProblem(session, outcome));
        // Your touch stopped the way back or the directions with directions still due (0.6.98): held, as for a
        // screen-off, they open once you leave the phone alone; not when they were up already.
        boolean touchedOff = outcome.startsWith("return_user");
        if (touchedOff || outcome.startsWith("return_deadline") || outcome.startsWith("return_max_steps")
                || outcome.startsWith("return_back_unavailable")) strand(session, true, now);
        if (touchedOff && !session.arriving && session.wantsDirections && session.navFirstSeenAt < 0
                && !((session.nameless || session.dashRound) && session.helloRows > 1 && stackHelloPrompt != null)) {
            holdForTouch(session, true, now);
            scheduleMessageCadence(now);
            dashFlowSoon(now);
            syncOverlay();
            return;
        }
        // A stacked delivery's hello goes on to the next Customer row's chat, then directions after the last (0.6.95).
        if ((session.nameless || session.dashRound) && session.helloRows > 1 && session.tappedSend
                && nextStackHello(session, outcome, now)) {
            return;
        }
        scheduleMessageCadence(now);
        dashFlowSoon(now);
        if (restoreDirections && dashFlowReady() && phoneReadable() && isRouteForMessages()) {
            DiagnosticLog.log(this, "dashflow", "not at the store by Dasher's screen: directions again");
            startDirections(CustomerMessages.Stage.GREETING, now, "the arrival step, Dasher did not place you at "
                    + "the store", false);
            return;
        }
        syncOverlay();
    }

    /** A checked chat before Send (0.7.68): its box, whether it took the text, and Send, never any words of it. */
    private static String beforeSend(CustomerMessageSender.Session session, Scan scan) {
        AccessibilityNodeInfo send = scan.chatSend != null ? scan.chatSend : scan.chatAdjacentSend;
        return "message box " + (scan.chatInput == null ? "gone" : (scan.chatInput.isEnabled() ? "on" : "off")
                + (scan.chatInput.isFocused() ? ", in use" : ", not in use")
                + (CustomerMessageSender.hasExpectedText(scan.chatInput, session.text) ? ", has the text" : ", not the text"))
                + "; entered " + (session.filledText ? "yes" : "no") + ", tries " + session.fillRetries
                + "; Send " + (send == null ? "not found" : send.isEnabled() && hasClickAction(send) ? "on" : "off");
    }

    private void cancelMessageSend(String reason, boolean notify) {
        CustomerMessageSender.Session session = messageSend;
        if (session == null) return;
        // Once Send has already succeeded, any stop (user touch, offer, etc.) only ends un-navigation quietly.
        if (session.tappedSend) {
            completeMessageSend("return_" + reason);
            return;
        }
        stepEndedAt = SystemClock.uptimeMillis();
        clearTransientClipboard(session);
        long now = SystemClock.uptimeMillis();
        messageSend = null;
        messageSendWatched = false;
        messageSendTickScheduled = false;
        scanner.removeCallbacks(messageSendTick);
        main.post(syncWatch);
        if (session.thanks) thanksEnded(session, false, reason);
        if (session.delivered) dropEnded(session, false, reason, now);
        if (!session.beforeSend.isEmpty()) {
            DashSummary.dashStep(this, "stopped in the checked chat", false);
            // A step's own line is cut at 80 characters.
            DashTrace.outcome(System.currentTimeMillis(), "stopped in the checked chat: " + session.beforeSend);
        }
        DiagnosticLog.log(this, "messages", "customer message stopped: " + reason
                + " (navTaps=" + session.navTaps + ",navDepth=" + session.navDepth
                + ",scrolls=" + session.totalScrolls + ",filled=" + session.filledText
                + ",openedChat=" + session.openedChatNav + ")" + (session.automatic ? " (automatic)" : ""));
        String stoppedWhy = reason.replace('_', ' ');
        int cut = stoppedWhy.indexOf(" (");
        boolean benign = reason.startsWith("user") || reason.startsWith("offer") || reason.startsWith("disabled")
                || reason.startsWith("cleared") || reason.startsWith("route_ended") || reason.startsWith("superseded");
        DashSummary.dashStep(this, dashStepName(session) + ": not sent, "
                + (cut > 0 && !reason.startsWith("wrong_chat") ? stoppedWhy.substring(0, cut) : stoppedWhy), !benign);
        // Automate dash steps' message, not sent: its card waits to send by hand (0.6.87), and when its step opens
        // directions, they still open from the delivery screen, unless you, an offer or another screen stopped it.
        boolean thenDirections = false;
        // Your touch before a chat was in front or anything entered (0.6.98; from 0.7.10 also after the app tapped
        // Dasher's chat control and before the chat came up, the owner: "it just missed an acknowledgement message
        // (offer accepted)": his habit's tap on Directions landed in that second): the message is decided again once
        // you leave the phone alone, once per stage and customer; a chat already in front is left to you.
        if (session.automatic && !session.arriving && !session.newOrder && !session.delivered && reason.startsWith("user")
                && !session.filledText && (!session.chatReached() || session.openedChatNav)
                && session.helloRows <= 1) {
            strand(session, false, now);
            holdForTouch(session, false, now);
            if (heldAutomatic) {
                scheduleMessageCadence(now);
                syncOverlay();
                return;
            }
        }
        if (retryRefused(session, reason, now)) {
            scheduleMessageCadence(now);
            dashFlowSoon(now);
            syncOverlay();
            return;
        }
        if (session.automatic && !session.newOrder && !session.delivered) {
            messageTracker.markAutoGaveUp(session.stage);
            boolean yours = reason.startsWith("user") || reason.startsWith("offer") || reason.startsWith("left_dasher")
                    || reason.startsWith("disabled") || reason.startsWith("cleared") || reason.startsWith("route_ended")
                    || reason.startsWith("unavailable") || reason.startsWith("account") || reason.startsWith("superseded");
            // The hello before the store (the order acknowledgement) comes before the directions, always (0.6.91; the
            // owner: "it just pulled up gps nav before sending the acknowledgement message"): one not sent leaves its
            // card, and its Send or Skip opens the directions.
            thenDirections = session.wantsDirections && !yours && !session.openedChatNav && session.navDepth == 0
                    && !session.filledText && session.stage != CustomerMessages.Stage.GREETING;
            // Still owed (0.7.41): also after an offer or your touch came between. Never with its text already in the
            // box, or a chat that proved to be someone else's after the paste.
            // Nor a round of hellos past its first customer (that one would hear it twice), nor a chat of your own.
            if (!session.arriving && !session.filledText && session.helloRow == 0
                    && !(reason.startsWith("user") && session.chatReached() && !session.openedChatNav)
                    && (!yours || reason.startsWith("user")
                    || reason.startsWith("offer") || reason.startsWith("left_dasher"))
                    && !(reason.startsWith("wrong_chat") && wrongAgain(session.stage))) {
                owed(session.stage, reason.startsWith("wrong_chat"), now);
                if (session.stage == CustomerMessages.Stage.ON_THE_WAY && !reason.startsWith("wrong_chat")
                        && againTries < DashDecision.AGAIN_BEFORE_DIRECTIONS) thenDirections = false;
            }
            // A stacked hello that stops: no card could send it to a stack, so its directions open (0.6.95).
            if ((session.nameless || session.dashRound) && session.helloRows > 1) {
                boolean opens = stackHelloDirections && !yours;
                stackHelloPrompt = null;
                if (opens && !session.openedChatNav && session.navDepth == 0 && !session.filledText) {
                    thenDirections = true;
                }
            }
            if (session.stage == CustomerMessages.Stage.GREETING && session.wantsDirections) {
                // Nothing of it entered, and not stopped by you: it may go once more (0.7.18).
                if (!yours && !session.filledText && session.helloRows <= 1) helloAgainLeg = messageTracker.legKey();
                DiagnosticLog.log(this, "dashflow", "the hello was not sent: its card waits; directions open after "
                        + "its Send or Skip, or once Dasher's screen stands still");
            }
        }
        // Never leave clipboard text behind or mark sent on Send failure; keep prompt available on route screens.
        if (isRouteForMessages() && CustomerMessageStore.tracking(this) && Consent.accepted(this)) {
            messagePrompt = messageTracker.currentPrompt(now, CustomerMessages.currentLocalHour(),
                    CustomerMessageStore.load(this), deliveryLocation.current(this));
        }
        scheduleMessageCadence(now);
        dashFlowSoon(now);
        if (notify) {
            String toastText = reason.startsWith("no_chat_button")
                    ? "Couldn't find Dasher's chat button."
                    : reason.startsWith("deadline")
                    ? (session.filledText
                            ? "Entered message, couldn't find Send in chat."
                            : session.openedChatNav
                                    ? "Opened chat, couldn't reach the message box."
                                    : "Couldn't reach Dasher's chat box.")
                    : reason.startsWith("left_dasher")
                    ? "Dasher closed before sending."
                    : reason.startsWith("paste_refused")
                    ? "Couldn't enter message in chat."
                    : reason.startsWith("send_click_refused")
                    ? "Couldn't tap Send in chat."
                    : reason.startsWith("chat_did_not_open") || reason.startsWith("no_message_box")
                    ? "Dasher's chat didn't open."
                    : reason.startsWith("chat_open_refused")
                    ? "Couldn't open Dasher's chat."
                    : reason.startsWith("account_screen")
                    ? "Stopped on an account screen."
                    : reason.startsWith("no_recipient")
                    ? "Not sent: Dasher shows no customer name to check the chat against."
                    : reason.startsWith("wrong_chat_after_paste")
                    ? "Not sent: couldn't confirm " + whose(session) + " chat. Check the message box."
                    : reason.startsWith("wrong_chat")
                    ? "Not sent: couldn't confirm " + whose(session) + " chat."
                    : "Couldn't finish sending in chat.";
            onMain(() -> Toast.makeText(this, toastText, Toast.LENGTH_SHORT).show());
        }
        if (thenDirections && dashFlowReady() && phoneReadable() && isRouteForMessages()) {
            startDirections(session.stage, now, "the " + session.stage.name() + " step, its message not sent", false);
        }
        syncOverlay();
    }

    /** A step's name in the after-dash summary, in fixed words (0.6.88): never a name, a message or a place. */
    /** A stage's message in the summary's words. */
    private static String stepWord(CustomerMessages.Stage stage) {
        if (stage == null) return "message";
        switch (stage) {
            case GREETING: return "hello";
            case ARRIVED: return "arrived message";
            case WAITING_UPDATE: return "store wait message";
            case ON_THE_WAY: return "on my way";
            case DROP_OFF: return "drop-off message";
            default: return "message";
        }
    }

    private static String dashStepName(CustomerMessageSender.Session session) {
        if (session.arriving) return "arrival";
        if (session.text.isEmpty()) return "directions";
        if (session.thanks) return "reply to a thank-you";
        if (session.newOrder) return "new order's hello";
        String automatic = session.automatic ? "" : " (by hand)";
        switch (session.stage) {
            case GREETING: return (session.nameless ? "hello, no name shown" : "hello") + automatic;
            case ARRIVED: return "arrived message" + automatic;
            case WAITING_UPDATE: return "store wait message" + automatic;
            case ON_THE_WAY: return "on my way" + automatic;
            case DROP_OFF: return "drop-off message" + automatic;
            default: return "message" + automatic;
        }
    }

    /**
     * A finished step for the summary: its name, then what became of it ("hello: sent, back to the delivery"), from
     * the outcome's fixed words (the counts in its parentheses dropped).
     */
    private static String dashStepWord(CustomerMessageSender.Session session, String outcome) {
        String word = outcome == null ? "" : outcome;
        if (session.arriving) {
            if (word.startsWith("arrive_")) word = word.substring("arrive_".length());
        } else if (!session.text.isEmpty() && session.tappedSend) {
            word = "sent, " + word;
        }
        return dashStepName(session) + ": " + word.replace('_', ' ');
    }

    /**
     * Whether a finished step was a problem worth its log lines in the summary: an arrival Dasher did not take, or
     * directions that never stayed up. A step you ended, an offer, the screen going off or Dasher not offering the
     * Arrived button by your stop is no problem; a message sent is never one, however its way back ended.
     */
    private static boolean dashStepProblem(CustomerMessageSender.Session session, String outcome) {
        if (outcome == null) return false;
        if (session.arriving) {
            return !outcome.equals("arrived") && !outcome.startsWith("arrive_paused")
                    && !outcome.startsWith("arrive_screen_off") && !outcome.startsWith("arrive_other_app")
                    && !outcome.startsWith("arrive_unavailable");
        }
        return outcome.startsWith("nav_gave_up") || outcome.startsWith("nav_no_directions")
                || outcome.startsWith("nav_tap_refused") || outcome.startsWith("nav_deadline");
    }

    /** "Sam's" or "the customer's", for a toast only (never logged). */
    private static String whose(CustomerMessageSender.Session session) {
        return session == null || session.recipient.isEmpty() ? "the customer's" : session.recipient + "'s";
    }

    // ---- Back to map (scanner thread) ----

    /** The chip shows this long at most, once. */
    static final long CHIP_SHOW_MS = 12_000;
    /** Armed, the chip waits this long at most for the offer to end (an offer's lifetime, as notifications count it). */
    static final long CHIP_ARMED_MS = OfferAlertState.LIFETIME_MS;

    /**
     * The Back to map chip (the owner's approval, A1): a peek left Dasher up, or a card opened it, while the user was in a
     * navigation app. Memory only: that app's launcher (never logged, never kept: the log names its kind only), until
     * the chip has shown {@link #CHIP_SHOW_MS}, the offer did not end within {@link #CHIP_ARMED_MS}, or an acceptance,
     * a delivery, the lock or screen off, another app in front, its tap, or the screen reader stopping ends it.
     */
    private BackToMap backToMap;

    private static final class BackToMap {
        final Peek.Front front;
        /** When it was armed (Peek's clock). */
        final long armedAt;
        /** {@link #lastAcceptAt} as it was armed: any later acceptance ends it. */
        final long acceptAt;
        /** Dasher was seen in front since it was armed: another app in front after that means the user left it. */
        boolean dasherSeen;
        /**
         * The offer was shown (any of its figures read, or Dasher's question about it): only then can Dasher's wait for
         * offers mean it ended. Before that, the wait is what Dasher shows before it draws the offer (the 0.4.72
         * report: the wait first, the offer 3.6 s later).
         */
        boolean offerSeen;
        /** When it first showed (Peek's clock); {@link #NEVER} before. */
        long shownAt = NEVER;

        BackToMap(Peek.Front front, long armedAt, long acceptAt) {
            this.front = front;
            this.armedAt = armedAt;
            this.acceptAt = acceptAt;
        }
    }

    /** The chip's time ran out (shown long enough, or armed too long without the offer ending): it goes. */
    private final Runnable backToMapExpiry = () -> {
        expireBackToMap();
        syncOverlay();
    };

    /** @return whether the chip is gone: never armed, or its time just ran out */
    private boolean expireBackToMap() {
        BackToMap chip = backToMap;
        if (chip == null) return true;
        long now = Peek.now();
        if (chip.shownAt != NEVER && now - chip.shownAt >= CHIP_SHOW_MS) {
            forgetBackToMap("shown " + CHIP_SHOW_MS / 1000 + " s");
            return true;
        }
        if (chip.shownAt == NEVER && now - chip.armedAt >= CHIP_ARMED_MS) {
            forgetBackToMap("the offer did not end in time");
            return true;
        }
        return false;
    }

    /**
     * Armed for a navigation app the user was in (only one with a launcher): the chip waits for the offer to show and
     * then end without an acceptance, over Dasher's wait for offers.
     *
     * @param dasherUp whether Dasher is up already (a peek's): another app in front from now on means the user left it
     * @param offerSeen whether the offer was shown already (the peek read its figures)
     * @param how what left Dasher up, for the log
     */
    private void armBackToMap(Peek.Front front, boolean dasherUp, boolean offerSeen, String how) {
        if (front == null || !front.navigation() || front.launcher == null) return;
        backToMap = new BackToMap(front, Peek.now(), lastAcceptAt);
        backToMap.dasherSeen = dasherUp;
        backToMap.offerSeen = offerSeen;
        scanner.removeCallbacks(backToMapExpiry);
        scanner.postDelayed(backToMapExpiry, CHIP_ARMED_MS);
        Peek.log(this, "back to map: armed (" + how + "; was in front: " + front.kind() + ")");
    }

    /** The chip goes, said once with why. */
    private void forgetBackToMap(String why) {
        if (backToMap == null) return;
        backToMap = null;
        scanner.removeCallbacks(backToMapExpiry);
        Peek.log(this, "back to map: gone (" + why + ")");
    }

    /**
     * Whether the chip shows now: armed, the offer shown since (never the wait Dasher shows before it draws the offer),
     * never over an offer, its confirmation or a delivery, only over Dasher's wait for offers while Dasher fills the
     * screen (not split: the map is beside it then), and no acceptance since it was armed. Its {@link #CHIP_SHOW_MS}
     * start the first time it shows.
     */
    private boolean backToMapShows(Screen seen) {
        if (expireBackToMap()) return false;
        BackToMap chip = backToMap;
        long now = Peek.now();
        if (lastAcceptAt != chip.acceptAt) {
            forgetBackToMap("an offer was accepted");
            return false;
        }
        if (scene == DasherScene.ROUTE) {
            forgetBackToMap("a delivery is under way");
            return false;
        }
        if (!chip.offerSeen || !seen.dasherReadable || seen.split || scene != DasherScene.WAITING) return false;
        if (chip.shownAt == NEVER) {
            chip.shownAt = now;
            scanner.removeCallbacks(backToMapExpiry);
            scanner.postDelayed(backToMapExpiry, CHIP_SHOW_MS);
            Peek.log(this, "back to map: offered over Dasher's wait for offers (" + chip.front.kind() + ")");
        }
        return true;
    }

    /**
     * A look found Dasher in front, or another app (the user left Dasher: the chip goes, and after the user's End dash
     * the dash is over). Scanner thread.
     */
    private void noteBackToMapLook(Look seen) {
        if ((backToMap == null && endTapAt == NEVER) || seen.activeApp == null) return;
        SplitWindows.Owner activeOwner = seen.dasherActive ? SplitWindows.Owner.DASHER : ownerOf(seen.activeApp, seen);
        noteBackToMapFront(seen.dasherActive, seen.split, activeOwner);
        noteEndDashFront(seen.dasherActive, seen.split, activeOwner);
    }

    /**
     * As {@link #noteBackToMapLook}, from what a look found of the active application window (a full look's roots, or
     * {@link #knownLook}'s windows known by their IDs): Dasher in front, or another app (the user left Dasher).
     */
    private void noteBackToMapFront(boolean dasherActive, boolean split, SplitWindows.Owner activeOwner) {
        BackToMap chip = backToMap;
        if (chip == null) return;
        if (dasherActive) {
            chip.dasherSeen = true;
            return;
        }
        if (!chip.dasherSeen || split) return;
        if (activeOwner == SplitWindows.Owner.OTHER) forgetBackToMap("another app came in front");
    }

    /**
     * After each read (scanner thread), while the chip is armed: an acceptance or a delivery ends it at once (whether
     * or not the tab may show yet), and the offer shown (its figures, or Dasher's question about it) lets its end bring
     * the chip up.
     */
    private void noteBackToMapRead() {
        BackToMap chip = backToMap;
        if (chip == null) return;
        if (lastAcceptAt != chip.acceptAt) {
            forgetBackToMap("an offer was accepted");
        } else if (scene == DasherScene.ROUTE) {
            forgetBackToMap("a delivery is under way");
        } else if (!chip.offerSeen && (readFigures || readShowsQuestion)) {
            chip.offerSeen = true;
        }
    }

    /**
     * The user tapped the chip (main thread): that navigation app, as its launcher opens it, only once a fresh read
     * still finds Dasher's wait for offers in front. An offer Dasher drew since the last read (by a change not read yet,
     * or one held for the quiet gap) may be under the chip: the tap then opens nothing, and the offer is read as any.
     */
    void backToMapTapped() {
        // The map it opens comes in front of Dasher, of which this screen reader hears nothing: the tab goes with it.
        putAwayAfterUserTap(SystemClock.uptimeMillis());
        scanner.postAtFrontOfQueue(() -> {
            BackToMap chip = backToMap;
            backToMap = null;
            scanner.removeCallbacks(backToMapExpiry);
            if (chip == null || stopped || scannerFaulted || !phoneReadable() || !Consent.accepted(this)
                    || peekReturning) {
                syncOverlay();
                return;
            }
            // One fresh read: it takes in every change Dasher made since the last (and hides the chip).
            scanNow(SystemClock.uptimeMillis(), "back to map tapped");
            if (stopped || scannerFaulted) return;
            String not = !phoneReadable() ? "the phone locked"
                    : passive ? "Dasher's screen isn't read with no rule set"
                    : lastAcceptAt != chip.acceptAt ? "an offer was accepted"
                    : readSkipped || !screen.dasherReadable || screen.split || offerOnScreen || offerEvidence
                            || scene != DasherScene.WAITING ? "Dasher no longer shows its wait for offers" : null;
            if (not != null) {
                Peek.log(this, "back to map: you tapped it; not opened (" + not + ")");
                return;
            }
            boolean opened = startHere(launcherIntent(chip.front.launcher));
            Peek.log(this, "back to map: you tapped it; " + (opened ? "opened " : "could not open ") + chip.front.kind());
        });
    }

    /**
     * A card's tap (main thread, from {@link #cardTapped}): the app the user was in as they tapped, from the windows
     * Android listed then (metadata only here). On the scanner, the first app's window that is neither Offer Filter's
     * nor Dasher's is asked for its package alone (never its words): a navigation app with a launcher arms the chip.
     */
    private void noteCardFront(List<AccessibilityWindowInfo> listed) {
        if (listed == null || stopped || scannerFaulted || !Consent.accepted(this)) return;
        List<AccessibilityWindowInfo> apps = new ArrayList<>();
        for (AccessibilityWindowInfo window : listed) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || window.isInPictureInPictureMode()) {
                continue;
            }
            if (isOwnWindow(window.getId()) || (realWindowId(window.getId())
                    && dasherWindowIds.contains(window.getId()))) {
                continue;
            }
            apps.add(window);
        }
        // The active one first, then the one in front.
        apps.sort((a, b) -> a.isActive() != b.isActive() ? (a.isActive() ? -1 : 1)
                : Integer.compare(b.getLayer(), a.getLayer()));
        for (AccessibilityWindowInfo window : apps) {
            AccessibilityNodeInfo root;
            try {
                root = windowRoot(window, true);
            } catch (RuntimeException gone) {
                root = null;
            }
            CharSequence name = root == null ? null : root.getPackageName();
            if (name == null || name.length() == 0) return;
            String pkg = name.toString();
            if (pkg.equals(getPackageName()) || isDasherPackage(pkg)) continue;
            if (!Peek.NAVIGATION.contains(pkg)) return;
            armBackToMap(new Peek.Front(Peek.Back.APP, pkg, launcher(pkg), window.getId()), false, false,
                    "you opened Dasher from an offer's card");
            return;
        }
    }

    // ---- What the user does (click facts arrive as values; touches as a flag) ----

    /**
     * A click Dasher reported: the user's Accept or Decline, Offer Filter's own tap coming back, or something else.
     * Each near an offer goes in the screens log with its shape only, so a report shows whether Dasher reports
     * the user's taps at all. A click may expose a card code without its page heading; none of its raw labels is kept.
     *
     * @param walk whether the nodes around the click may be read (nothing is up); without it, only what the event
     *     and its node say, and whether the node is the last offer's control
     * @return false when that reading was cut short by Dasher's next event: nothing was done, try again later
     */
    private boolean observeClick(Click click, boolean walk) {
        long now = click.at;
        ClickEvidence tap = readClick(click, now, walk);
        if (tap == null) return false;
        boolean near = now - offerTargetsAt <= MANUAL_DECLINE_OFFER_AGE_MS;
        if (tap.own || near || tap.directions()) {
            // Shape only: a tap can expose a payment field without the page marker needed to identify it.
            DiagnosticLog.logScreen(this, () -> "tap ("
                    + (tap.own ? AppName.NAME + "'s own" : "not " + AppName.NAME + "'s")
                    + ") " + tap.describe(false));
        } else if (now - bareTapLoggedAt >= BARE_TAP_LOG_MS) {
            bareTapLoggedAt = now;
            DiagnosticLog.logScreen(this, () -> "tap (not " + AppName.NAME + "'s) " + tap.describe(false));
        }
        // A tap within a second of Dasher appearing in a peek may have been meant for the app the user was in: it
        // counts nothing (it still blocks peeks for a minute, as any Accept does).
        boolean early = (tap.accept() || tap.decline()) && peek.earlyTap(elapsedOf(now));
        if (tap.accept()) lastAcceptAt = Peek.now();
        // The offer accepted, as far as it was read: the notification path never declines a post of it.
        OfferSnapshot accepting = null;
        if (early) {
            Peek.log(this, "your " + (tap.accept() ? "Accept" : "Decline") + " tap within "
                    + Peek.EARLY_TAP_MS / 1000 + " s of Dasher appearing counts nothing");
        } else if (tap.accept()) {
            accepting = acceptedTracker.acceptClicked(now);
            // Each step toward counting an accepted offer goes in the log, so a report shows where it stops.
            DiagnosticLog.log(this, "accept", accepting != null
                    ? "Accept tap seen on " + accepting.summary() + "; waiting up to 15 s for a delivery screen"
                    : "Accept tap seen, but no offer with readable pay was on screen in the last 90 s: nothing to count");
        } else if (tap.decline()) {
            // The user's own Decline: held until Dasher moves on (the wait for offers, or another offer), then it counts
            // as their Decline; going back to the offer or accepting it counts nothing.
            acceptedTracker.declineTapped(now);
            acceptExpectedAt = -1;
        } else if (tap.endDash()) {
            // The user's "End dash" on Dasher's "End your current dash?": the dash ends once its screen goes away.
            acceptedTracker.endDashTapped(now);
            endDashTapped(now);
        } else if (!tap.own && near && (offerTargetsEndedAt == NEVER || now < offerTargetsEndedAt)) {
            acceptedTracker.tapNotRecognized(now);
        }
        if (tap.accept()) acceptSeen = new AcceptSeen(lastAcceptAt, accepting);
        if (!tap.own && progressTap(tap)) ActiveRouteStore.invalidateTravel(this);
        applyNotes();
        return true;
    }

    /**
     * Reads around the clicks left for after their read, oldest first, while no read of Dasher's events is waiting
     * and nothing is up. A reading cut short by Dasher's next event is tried again after that event's read, a few
     * times within {@link #CLICK_READ_WAIT_MS}; after that, or once an offer is up, the click is named without it.
     */
    private void readLateClicks() {
        while (!lateClicks.isEmpty() && !stopped) {
            long now = SystemClock.uptimeMillis();
            LateClick late = lateClicks.peekFirst();
            boolean mayWalk = late.tries < CLICK_READ_TRIES && now - late.click.at < CLICK_READ_WAIT_MS;
            if (mayWalk && queued.get() != QUEUED_NONE) {
                postLateClicks();
                return;
            }
            lateClicks.pollFirst();
            boolean walk = mayWalk && !busy(now);
            late.tries++;
            if (!observeClick(late.click, walk)) {
                lateClicks.addFirst(late);
                postLateClicks();
                return;
            }
        }
    }

    /** At the back of the scanner's queue: after the reads Dasher's events asked for. */
    private void postLateClicks() {
        if (lateClicksPending || stopped) return;
        lateClicksPending = true;
        scanner.post(lateClicksRun);
    }

    /** A tap on a pickup or delivery step: the stored route's travel is stale. */
    private static boolean progressTap(ClickEvidence tap) {
        List<String> labels = new ArrayList<>(tap.eventText);
        if (!tap.above.isEmpty()) labels.add(tap.above.get(0));
        labels.addAll(tap.below);
        for (String label : labels) {
            if (PROGRESS_TAPS.contains(OfferEvidence.normalize(label).toLowerCase(Locale.US))) return true;
        }
        return false;
    }

    /**
     * What a click says, read on the scanner thread from the facts taken as it came: the labels on its node, on up to
     * three nodes above it (where an Android View's button text is) and on a few below it (where Jetpack Compose puts
     * a button's label), and whether the node is the Accept or Decline control the last offer read found. A click on
     * the node Offer Filter tapped moments ago is that tap's echo; nothing around it is read then. Without {@code walk}
     * (an offer is up) nothing around it is read either: each node is a call into Dasher, whose UI thread is drawing
     * the offer.
     *
     * @return null when reading around it was cut short by Dasher's next event
     */
    private ClickEvidence readClick(Click click, long now, boolean walk) {
        AccessibilityNodeInfo source = click.source;
        // The node the app tapped, or (with no node) a time in one of its taps' windows; an echo comes after the tap,
        // so a click from before it (read around later than the tap) is not its echo.
        boolean own = ownTaps.clickEcho(source, now, OfferFilterService::sameNodes) != null;
        // The last offer's controls name a click only until a read found that offer gone: a later click on a node
        // with the same identity (Dasher may reuse it on its next screen) is not on that offer.
        boolean fresh = now - offerTargetsAt <= MANUAL_DECLINE_OFFER_AGE_MS
                && (offerTargetsEndedAt == NEVER || now < offerTargetsEndedAt);
        boolean isAccept = fresh && source != null && offerAcceptTarget != null && sameNode(source, offerAcceptTarget);
        boolean isDecline = fresh && source != null && offerDeclineTarget != null
                && sameNode(source, offerDeclineTarget);
        List<String> above = new ArrayList<>();
        List<String> below = new ArrayList<>();
        String sourceClass = "";
        try {
            if (source != null) {
                CharSequence name = source.getClassName();
                if (name != null) {
                    String full = name.toString();
                    sourceClass = full.substring(full.lastIndexOf('.') + 1);
                }
            }
            // Offer Filter's own tap coming back costs no further calls into Dasher, and nor does a click while an
            // offer is up: the node's own labels are already here.
            AccessibilityNodeInfo node = own ? null : source;
            long events = dasherEvents.get();
            BooleanSupplier stop = () -> dasherEvents.get() != events;
            for (int depth = 0; depth < MAX_ACCEPT_LABEL_ANCESTORS && node != null; depth++) {
                addTapLabel(above, node.getText());
                addTapLabel(above, node.getContentDescription());
                if (!walk || depth + 1 >= MAX_ACCEPT_LABEL_ANCESTORS) break;
                if (stop.getAsBoolean()) return null;
                beforeNodeFetch();
                node = node.getParent();
            }
            if (source != null && !own && walk && !readBelow(source, below, stop)) return null;
        } catch (RuntimeException unreadable) {
            // What was read before the node went away is kept.
        }
        return new ClickEvidence(click.text, click.description, source != null, sourceClass, isAccept, isDecline,
                own, ownTapTarget == null ? -1 : Math.max(0, now - ownTapAt), above, below);
    }

    /**
     * The labels of the visible nodes below {@code source}, breadth first, a few levels and nodes at most.
     *
     * @return false when {@code stop} said to stop before a node was fetched
     */
    private static boolean readBelow(AccessibilityNodeInfo source, List<String> labels, BooleanSupplier stop) {
        List<AccessibilityNodeInfo> level = Collections.singletonList(source);
        int visited = 0;
        for (int depth = 0; depth < MAX_TAP_SUBTREE_DEPTH && !level.isEmpty(); depth++) {
            List<AccessibilityNodeInfo> next = new ArrayList<>();
            for (AccessibilityNodeInfo parent : level) {
                for (int i = 0; i < parent.getChildCount() && visited < MAX_TAP_SUBTREE_NODES; i++) {
                    if (stop.getAsBoolean()) return false;
                    beforeNodeFetch();
                    AccessibilityNodeInfo child = parent.getChild(i);
                    if (child == null) continue;
                    visited++;
                    if (!child.isVisibleToUser()) continue;
                    addTapLabel(labels, child.getText());
                    addTapLabel(labels, child.getContentDescription());
                    next.add(child);
                }
            }
            level = next;
        }
        return true;
    }

    private static void addTapLabel(List<String> labels, CharSequence value) {
        if (value == null) return;
        String label = OfferEvidence.normalize(value.toString());
        if (!label.isEmpty() && !labels.contains(label)) labels.add(label);
    }

    private static void beforeNodeFetch() {
        Runnable hook = nodeFetchForTests;
        if (hook != null) hook.run();
    }

    /** {@link #sameNode} for {@link OwnTaps}, which holds the nodes as opaque values. */
    private static boolean sameNodes(Object a, Object b) {
        return a instanceof AccessibilityNodeInfo && b instanceof AccessibilityNodeInfo
                && sameNode((AccessibilityNodeInfo) a, (AccessibilityNodeInfo) b);
    }

    /** Whether two nodes are the same node of the same window, as Android identifies them. */
    private static boolean sameNode(AccessibilityNodeInfo a, AccessibilityNodeInfo b) {
        try {
            return a == b || a.equals(b);
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    /**
     * On the main thread, as the touch watch reports a touch: a decline's ({@link #touchedDuringDecline}), a peek's
     * ({@link #touchedDuringPeek}), or both.
     *
     * @param touchAt when the touch landed (uptime), as Android stamped it
     * @param madeUp Android made it up for an accessibility click ({@link TouchWatch#madeUp}): never a finger, and
     *     stamped when this main thread got to it, so one of the app's own taps' echo even long after its window
     */
    private void touched(long touchAt, boolean madeUp) {
        // A finger on the hello's cover comes here too, as a touch outside the watch (0.7.32): which it was is known
        // once the cover got it. Never held back while an offer, a decline or a peek listens.
        if (!madeUp && helloCover != null && helloCover.up() && !autoAcceptWatched && !gearWatched
                && !declineWaitWatched && !peekWatched && decliningOffer == null) {
            main.postDelayed(() -> {
                if (!stopped && !helloCover.took(touchAt)) judgeTouch(touchAt, false);
            }, COVER_TOUCH_MS);
            return;
        }
        judgeTouch(touchAt, madeUp);
    }

    /** How long a touch waits for the cover to say it was its own. */
    private static final long COVER_TOUCH_MS = 60L;

    private void judgeTouch(long touchAt, boolean madeUp) {
        // Judged once for all who look at it: the app's own tap coming back, or null for the user's.
        OwnTaps.Tap echo = ownTaps.touchEcho(touchAt, madeUp);
        if (autoAcceptWatched && touchAt >= autoAcceptBeganAt && echo == null) {
            autoAcceptActions.incrementAndGet();
            scanner.postAtFrontOfQueue(() -> cancelAutoAccept(true, "user_action"));
        }
        // Any touch of the user's, anywhere, and Dasher's gear waits for the next quiet or is not tapped.
        if (gearWatched && touchAt >= gearWatchBeganAt && echo == null) gearTouches.incrementAndGet();
        // Auto-decline's wait: a touch of the user's during the wait leaves the offer theirs, as the read it asks
        // for at once finds.
        if (declineWaitWatched && touchAt >= declineWaitBeganAt && echo == null) {
            declineWaitTouched.incrementAndGet();
            scanner.postAtFrontOfQueue(declineWaitRead);
        }
        // Any touch of the user's (after a brief grace for releasing our own Send button) stops an in-flight send at once.
        if (messageSendWatched && touchAt >= messageSendBeganAt + CustomerMessageSender.TOUCH_GRACE_MS && echo == null) {
            scanner.postAtFrontOfQueue(() -> cancelMessageSend("user_touch", false));
        }
        // A step held while the screen was off waits for the user to leave the screen alone (0.6.88).
        if (heldWatched && echo == null) heldLastTouchAt = Math.max(heldLastTouchAt, touchAt);
        if (strandedAt >= 0 && echo == null) strandedTouchAt = Math.max(strandedTouchAt, touchAt);
        if (arrivalTouchedOff && echo == null) arrivalTouchAt = Math.max(arrivalTouchAt, touchAt);
        boolean peeking = peekWatched;
        // Up for Dasher's gear, a decline's wait, a customer message send or a held step alone: nothing of a decline's
        // to judge.
        if ((gearWatched || declineWaitWatched || messageSendWatched || heldWatched || arrivalTouchedOff
                || strandedAt >= 0) && !peeking
                && decliningOffer == null && !autoAcceptWatched && SystemClock.uptimeMillis() >= lateCompletionUntil) {
            return;
        }
        // Without a peek, every touch the watch reports is a decline's, as it always was.
        if (!peeking || decliningOffer != null) touchedDuringDecline(touchAt, echo, madeUp);
        if (peeking) touchedDuringPeek(touchAt, echo);
    }

    /**
     * On the main thread: a touch during a peek, anywhere (the app the user was in, Dasher, a notification), that is not
     * the echo of one of the app's own taps. Dasher stays up: the peek never goes back after anything of the user's.
     * Counted first, so a peek about to go back on the scanner thread sees it.
     */
    private void touchedDuringPeek(long touchAt, OwnTaps.Tap echo) {
        if (stopped) return;
        Peek.Phase phase = peekPhase;
        if (phase == Peek.Phase.ARMING) {
            // Dasher is not open yet: the user is using the phone, and the quiet starts again.
            long at = elapsedOf(touchAt);
            quietTouchAt = at;
            scanner.post(() -> peek.touchedWhileArming(at));
            return;
        }
        if (touchAt < peekBeganAt || echo != null) return;
        peekActions.incrementAndGet();
        // While Dasher opens, it is judged once Dasher is up (and not at all if Dasher never comes up): before
        // Dasher's window appeared, the touch was meant for the app the user was in.
        if (phase == Peek.Phase.OPENING) {
            openingTouchAt = Math.max(openingTouchAt, touchAt);
            return;
        }
        scanner.postAtFrontOfQueue(() -> peekOver("left Dasher up because you touched the screen",
                Peek.Outcome.INTERRUPTED));
    }

    /**
     * On the main thread, as Dasher reports a click during a peek: one that is not the echo of one of the app's own
     * taps is the user's, and Dasher stays up. Only what the event already holds is looked at.
     */
    private void clickDuringPeek(Click click) {
        Peek.Phase phase = peekPhase;
        if (stopped || !peekWatched || phase == Peek.Phase.ARMING || click.at < peekBeganAt) return;
        if (ownTaps.clickEcho(click.source, click.at, OfferFilterService::sameNodes) != null) return;
        peekActions.incrementAndGet();
        // A click is on Dasher: Dasher was up, whatever Peek had seen of it yet.
        if (phase == Peek.Phase.OPENING) {
            openingClicked = true;
            return;
        }
        scanner.postAtFrontOfQueue(() -> peekOver("left Dasher up because you tapped Dasher",
                Peek.Outcome.INTERRUPTED));
    }

    /** An uptime (a touch's or a click's own time) on Peek's elapsed clock. */
    private static long elapsedOf(long uptime) {
        return Peek.now() - Math.max(0, SystemClock.uptimeMillis() - uptime);
    }

    /**
     * On the main thread, at the touch itself: the offer is the user's from this moment. The scanner hands it back
     * before any further tap, even in the middle of a read; the watch is removed after this touch is delivered. A touch
     * during one of the app's own taps, or within {@link #OWN_ACTION_ECHO_MS} after that tap returned, is its echo
     * (Android can report the app's own action as a touch outside the watch): it is logged and changes nothing. Each
     * tap has a window of its own, and a later tap never stretches an earlier one's.
     *
     * <p>In split screen with the bounds of Dasher's half known (the user's decision), only a touch on Dasher's half
     * hands the offer back: one that Offer Filter's own screen reported at the same time was on Offer Filter's half, and
     * changes nothing. The watch and Offer Filter's screen are told of a touch in either order, so a touch Offer
     * Filter's screen has not reported yet is held: no tap of the app's goes to the declined offer until it is judged,
     * at that report (Offer Filter's half) or {@link #OWN_HALF_WAIT_MS} after it landed (the user's). With Dasher full
     * screen, or the bounds of its half unknown, every touch is the user's, as before.
     *
     * @param touchAt when the touch landed (uptime), as Android stamped it
     */
    private void touchedDuringDecline(long touchAt, OwnTaps.Tap echo, boolean madeUp) {
        if (echo != null) {
            DiagnosticLog.log(this, "accessibility", "touch ignored: own-action echo, " + (touchAt - echo.began)
                    + " ms after " + AppName.NAME + "'s tap" + (madeUp ? " (Android's report of its click)" : ""));
            return;
        }
        Screen seen = screen;
        if (seen.split && seen.bounded) {
            if (sameTouch(ownScreenTouchAt, touchAt)) {
                touchOnOwnHalf(touchAt);
                return;
            }
            long due = SystemClock.uptimeMillis() + OWN_HALF_WAIT_MS;
            heldTouches.addLast(new long[] {touchAt, due});
            touchesHeld = heldTouches.size();
            if (heldTouches.size() == 1) main.postAtTime(judgeTouches, due);
            return;
        }
        usersTouch(touchAt, "");
    }

    /** The touch is the user's: the scanner hands the offer back before any further tap (main thread). */
    private void usersTouch(long touchAt, String where) {
        lateCompletionUntil = 0;
        OwnTaps.Tap last = ownTaps.last();
        long since = last != null && touchAt >= last.began ? touchAt - last.began : -1;
        touchSinceOwnAction = since;
        DiagnosticLog.log(this, "accessibility", "touch during decline: the user's" + where
                + (since >= 0 ? ", " + since + " ms after " + AppName.NAME + "'s last tap" : ""));
        userActionWasClick = false;
        userActionWhat = "";
        userActions.incrementAndGet();
        scanner.postAtFrontOfQueue(this::takeOverIfTouched);
    }

    /** Whether two reports of a touch (the watch's and Offer Filter's screen's) are of the same touch. */
    private static boolean sameTouch(long a, long b) {
        return a != NEVER && b != NEVER && Math.abs(a - b) <= SAME_TOUCH_MS;
    }

    /** A touch in split screen on Offer Filter's own half: not on Dasher, so the decline goes on (main thread). */
    private void touchOnOwnHalf(long touchAt) {
        OwnTaps.Tap last = ownTaps.last();
        long since = last != null && touchAt >= last.began ? touchAt - last.began : -1;
        DiagnosticLog.log(this, "accessibility", "touch on " + AppName.NAME + "'s half of the split screen, not "
                + "Dasher's: the decline goes on" + (since >= 0 ? " (" + since + " ms after " + AppName.NAME
                + "'s last tap)" : ""));
    }

    /** Offer Filter's own screen had a finger land: a touch held for it was on Offer Filter's half (main thread). */
    private void ownTouchArrived(long at) {
        if (autoAcceptWatched && at >= autoAcceptBeganAt && ownTaps.touchEcho(at) == null) {
            autoAcceptActions.incrementAndGet();
            scanner.postAtFrontOfQueue(() -> cancelAutoAccept(true, "user_action"));
        }
        boolean released = false;
        java.util.Iterator<long[]> held = heldTouches.iterator();
        while (held.hasNext()) {
            long[] touch = held.next();
            if (!sameTouch(touch[0], at)) continue;
            held.remove();
            touchOnOwnHalf(touch[0]);
            released = true;
        }
        if (!released) return;
        touchesHeld = heldTouches.size();
        main.removeCallbacks(judgeTouches);
        if (!heldTouches.isEmpty()) main.postAtTime(judgeTouches, heldTouches.peekFirst()[1]);
        if (!stopped) scanner.postAtFrontOfQueue(this::touchesJudged);
    }

    /**
     * {@link #OWN_HALF_WAIT_MS} after a touch in split screen that Offer Filter's screen never reported: the user's, on
     * Dasher's half (main thread). Counted before it stops being held, so no tap of the app's slips in between.
     */
    private void judgeHeldTouches() {
        long now = SystemClock.uptimeMillis();
        boolean released = false;
        while (!heldTouches.isEmpty() && heldTouches.peekFirst()[1] <= now) {
            long[] touch = heldTouches.pollFirst();
            if (sameTouch(ownScreenTouchAt, touch[0])) {
                touchOnOwnHalf(touch[0]);
                released = true;
            } else {
                usersTouch(touch[0], " (split screen, not on " + AppName.NAME + "'s half)");
            }
        }
        touchesHeld = heldTouches.size();
        if (!heldTouches.isEmpty()) main.postAtTime(judgeTouches, heldTouches.peekFirst()[1]);
        if (released && !stopped) scanner.postAtFrontOfQueue(this::touchesJudged);
    }

    /**
     * Scanner thread: a touch that held back the app's taps was on Offer Filter's half. A confirmation held for it is
     * tapped now, its authority checked again; otherwise the declined offer is read again.
     */
    private void touchesJudged() {
        if (stopped || touchesHeld > 0) return;
        if (heldConfirmation != null) {
            tapHeldConfirmation("touch judged on " + AppName.NAME + "'s half");
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (!declineUnderWay(now)) return;
        if (checkOffer("touch judged", now, MAX_SCAN_NODES)) scheduleRecheck();
        watchWindows();
    }

    /**
     * On the main thread, as Dasher reports a click: during a decline, a click that is not the echo of one of the
     * app's own taps is the user's ("View offer details", "Go back", "Cancel", the offer card, any control), and
     * hands the offer back at once, as a touch does. It is judged by the click's node (any node the app did not tap is
     * the user's, however soon after a tap of the app's) and, without a node, by its time against each of the app's
     * taps. Only what the event already holds is looked at: nothing is asked of Dasher here.
     */
    private void clickDuringDecline(Click click) {
        if (stopped || decliningOffer == null || click.at < declineBeganAt) return;
        if (ownTaps.clickEcho(click.source, click.at, OfferFilterService::sameNodes) != null) return;
        userActionWhat = click.shape();
        userActionWasClick = true;
        OwnTaps.Tap last = ownTaps.last();
        touchSinceOwnAction = last != null && click.at >= last.began ? click.at - last.began : -1;
        userActions.incrementAndGet();
        scanner.postAtFrontOfQueue(this::takeOverIfTouched);
    }

    private void takeOverIfTouched() {
        long seen = userActions.get();
        if (seen == userActionsTaken) return;
        userTookOver();
        // Only now that the takeover is published: until then the notification path goes by the touch itself.
        userActionsTaken = seen;
    }

    /** A decline of the app's is under way: its confirmation authority, or the wait over a closed question. */
    private boolean declineUnderWay(long now) {
        return declineState.hasPendingConfirmation(now) || episode.holding(now);
    }

    private long declineWaitMs() {
        return FilterStore.declineWaitSeconds(this) * 1_000L;
    }

    /** What an offer's first Decline on Dasher's screen does now, with Auto-decline's wait. */
    private enum DeclineWait { GO, WAIT, YOURS }

    /**
     * Auto-decline's wait (scanner thread): GO with the setting off, and once the offer has shown
     * the slider's seconds (or its countdown has {@link #DECLINE_WAIT_LAST_S} seconds or less left); WAIT until
     * then, with a read due at its end and the touch watch up; YOURS from a touch of the user's or a tap of theirs on
     * Dasher during it, until another offer shows. A positively different offer, or a new showing of the same figures
     * (its countdown starting again after the offer was away), starts a wait of its own.
     */
    private DeclineWait declineWait(OfferSnapshot offer, int secondsLeft, boolean fresh, long now) {
        boolean same = declineWaitOffer != null && !offer.contradicts(declineWaitOffer) && !fresh;
        if (!FilterStore.declineAfterWait(this)) {
            // Turned off while an offer it made the user's still shows: that offer stays theirs.
            if (declineWaitYours && same) return DeclineWait.YOURS;
            if (declineWaitWatched || declineWaitOffer != null) endDeclineWait(true);
            return DeclineWait.GO;
        }
        // A new showing of the same figures waits afresh only after its offer was away: one that never left goes on
        // with its wait, whatever its countdown read.
        if (declineWaitOffer == null || offer.contradicts(declineWaitOffer) || (fresh && !declineWaitWatched)) {
            declineWaitOffer = offer;
            declineWaitSince = now;
            declineWaitYours = false;
            declineWaitTaken = Takeover.NONE;
            declineWaitClicks = dasherClicks.get();
            declineWaitTouches = declineWaitTouched.get();
            declineWaitBeganAt = now;
            declineWaitWatched = true;
            DiagnosticLog.log(this, "accessibility", "Decline after " + declineWaitMs() / 1000 + " s: waiting for " + offer.summary());
        }
        if (!declineWaitYours && (dasherClicks.get() != declineWaitClicks
                || declineWaitTouched.get() != declineWaitTouches)) {
            declineWaitYours = true;
            declineWaitTaken = new Takeover(declineWaitOffer, now);
            DiagnosticLog.log(this, "accessibility", "Decline after a wait: you touched the screen or tapped "
                    + "Dasher " + (now - declineWaitSince) + " ms into the wait; left to you");
        }
        scanner.removeCallbacks(declineWaitRead);
        if (declineWaitYours) {
            declineWaitWatched = false;
            return DeclineWait.YOURS;
        }
        long due = declineWaitSince + declineWaitMs();
        if (now >= due || (secondsLeft >= 0 && secondsLeft <= DECLINE_WAIT_LAST_S)) {
            // The decline's own touch watch takes over from its tap.
            declineWaitWatched = false;
            return DeclineWait.GO;
        }
        // Watching again after its offer was away a moment: from now on.
        if (!declineWaitWatched) {
            declineWaitBeganAt = now;
            declineWaitWatched = true;
        }
        scanner.postAtTime(declineWaitRead, due);
        return DeclineWait.WAIT;
    }

    /**
     * A decline's wait stops watching: its offer went, or the screen went off. {@code restart}: the next showing of
     * any offer waits afresh; else the same offer back again goes on from where its wait was (and stays the user's
     * once it is).
     */
    private void endDeclineWait(boolean restart) {
        declineWaitWatched = false;
        declineWaitBeganAt = Long.MAX_VALUE;
        scanner.removeCallbacks(declineWaitRead);
        if (restart) {
            declineWaitOffer = null;
            declineWaitYours = false;
            declineWaitTaken = Takeover.NONE;
        }
    }

    /**
     * Any touch or click of the user's while a decline is in progress hands the offer back to the user: its
     * confirmation is not tapped, the offer is not declined again, and the sound comes back. A confirmation already
     * tapped cannot be undone.
     */
    private void userTookOver() {
        Runnable hook = takeoverBeginsForTests;
        if (hook != null) hook.run();
        long now = SystemClock.uptimeMillis();
        if (!declineUnderWay(now)) {
            syncAutomation();
            return;
        }
        handBack(userActionWasClick ? HandBack.CLICK : HandBack.TOUCH, userActionWhat, now);
    }

    /** Why a decline is handed back to the user. */
    private enum HandBack {
        /** A touch on the screen that was not the echo of a tap of the app's. */
        TOUCH,
        /** A click Dasher reported on a node the app did not tap. */
        CLICK,
        /** The declined offer showing again after its screen gave way to its question, with no confirmation taken. */
        BACK_TO_OFFER,
        /** Dasher's question could not be tapped, or Dasher did not act on it: the app gives up. */
        NOT_TAPPED,
        /**
         * The bar the decline was made at changed (only the user does that while a decline is under way: turning
         * Autopilot off; Autopilot moves it only at a safe point): it no longer authorizes this decline.
         */
        MINIMUMS_CHANGED,
        /** A screen-off or lock boundary invalidated the visible offer and its pending taps. */
        SCREEN_OFF,
        /** Dasher explicitly reported a failed request; no later idle frame can upgrade it optimistically. */
        DASHER_ERROR,
        /** Dasher's question said another decline ends the dash (Earn by Time, {@link TimeModeGuard}): never confirmed. */
        DASH_WOULD_END,
        /**
         * Dasher's question is not one whose wording the owner's reports have shown (0.6.18,
         * {@link DeclineConfirmation#knownPrompt}): never confirmed, and auto-decline paused.
         */
        UNKNOWN_QUESTION
    }

    /**
     * The offer is the user's from now on: nothing more is tapped on it (a takeover, which ends as any does), the touch
     * watch goes down and the sound comes back. The history says the user took over (unless the decline was confirmed
     * before they acted), or, when the app gave up, that Dasher's question was not confirmed and the offer is theirs.
     *
     * @param detail what happened, for the log
     */
    private void handBack(HandBack why, String detail, long now) {
        boolean alreadyConfirmed = declineState.confirmationTapped();
        boolean givenUp = why == HandBack.NOT_TAPPED || why == HandBack.DASHER_ERROR || why == HandBack.DASH_WOULD_END
                || why == HandBack.UNKNOWN_QUESTION;
        takeover = new Takeover(declinedOffer, now, givenUp
                ? DecisionLog.Action.CONFIRMATION_NOT_TAPPED : DecisionLog.Action.USER_TOOK_OVER);
        RestartSuppression.remember(this, declinedOffer, previousCountdown);
        takeoverGeneration = OfferNotificationService.generation();
        takeoverDisplayEligible = why != HandBack.NOT_TAPPED && why != HandBack.MINIMUMS_CHANGED
                && why != HandBack.SCREEN_OFF && why != HandBack.DASHER_ERROR && why != HandBack.DASH_WOULD_END
                && why != HandBack.UNKNOWN_QUESTION && declinedEntry != null
                && !declinedEntry.addOn && !declinedDuringRoute;
        takeoverDisplayUntil = now + 60_000;
        takeoverTeaches = takeoverDisplayEligible && !alreadyConfirmed && acceptedTracker.waitedFor(declinedOffer);
        if (why == HandBack.NOT_TAPPED && alreadyConfirmed) {
            lateCompletionUntil = now + 5_000;
            lateCompletionUserActions = userActions.get();
            lateCompletionTries = declineState.confirmationTries();
        } else lateCompletionUntil = 0;
        episode.end();
        endAuthority("left to user: " + why.name().toLowerCase(java.util.Locale.US), true);
        scanner.removeCallbacks(recheck);
        recheckPending = false;
        heldConfirmation = null;
        scanner.removeCallbacks(watchHoldOver);
        scanner.removeCallbacks(confirmRetry);
        confirmRetryPending = false;
        scanner.removeCallbacks(episodeCheck);
        endConfirmationPoll(now);
        syncAutomation();
        if (lateCompletionUntil > now) scanner.postAtTime(syncAutomation, lateCompletionUntil);
        // The user's own, unless the decline was confirmed before they acted. Given up, the decline did not go through
        // (Dasher still asks, or still shows the offer), whether or not its confirmation was tapped: left to the user.
        if (declinedEntry != null && (givenUp || !alreadyConfirmed)) {
            recordRead(declinedLine(givenUp ? DecisionLog.Action.CONFIRMATION_NOT_TAPPED
                    : DecisionLog.Action.USER_TOOK_OVER), -1, false);
        }
        long since = touchSinceOwnAction;
        String after = since >= 0 ? " (" + since + " ms after " + AppName.NAME + "'s last tap)" : "";
        String halted = "; automatic decline stopped" + (alreadyConfirmed ? " after its confirmation was tapped" : "");
        String toast = alreadyConfirmed ? "Decline was already confirmed"
                : AppName.NAME + " stopped tapping this offer";
        switch (why) {
            case TOUCH:
                DiagnosticLog.log(this, "accessibility", "screen touched" + after + halted);
                status(alreadyConfirmed
                        ? "You touched the screen after the decline was confirmed; nothing more will be tapped."
                        : "You touched the screen, so auto-decline stopped for this offer.");
                break;
            case CLICK:
                DiagnosticLog.log(this, "accessibility", "your tap on Dasher" + after + " (" + detail + ")" + halted);
                status(alreadyConfirmed
                        ? "You tapped Dasher after the decline was confirmed; nothing more will be tapped."
                        : "You tapped Dasher, so auto-decline stopped for this offer.");
                break;
            case BACK_TO_OFFER:
                DiagnosticLog.log(this, "accessibility", "you went back to the offer from Dasher's question ("
                        + detail + ")" + halted);
                status("You went back to the offer, so auto-decline stopped for it.");
                toast = AppName.NAME + " stopped tapping this offer";
                break;
            case MINIMUMS_CHANGED: {
                DiagnosticLog.log(this, "rules", "bar changed " + detail + halted);
                String change = barChange();
                status(alreadyConfirmed
                        ? change + " after a confirmation was requested; nothing more will be tapped."
                        : change + "; this earlier decline is left to you.");
                toast = change + "; automatic taps stopped for this offer";
                break;
            }
            case DASHER_ERROR:
                DiagnosticLog.log(this, "confirm", "Dasher reported a decline error; completion is unconfirmed");
                status("Dasher reported an error; this decline is unconfirmed and left to you.");
                toast = "Dasher reported a decline error; offer left to you";
                break;
            case DASH_WOULD_END:
                DiagnosticLog.log(this, "confirm", "confirmation not tapped: Dasher's question says another decline "
                        + "ends the dash (" + detail + "); the offer is left to you, auto-decline paused");
                status("Dasher said another decline would end this dash, so this offer is yours and auto-decline is "
                        + "paused.");
                toast = "Dasher said another decline would end this dash. Offer left to you; auto-decline paused";
                TimeModeGuard.pause(this, TimeModeGuard.WOULD_END_LINE);
                break;
            case UNKNOWN_QUESTION:
                // The words are masked: the first report from a time-mode dash then shows the real wording to add.
                DiagnosticLog.log(this, "decline", "unknown question: " + PersonalText.mask(detail));
                DiagnosticLog.log(this, "confirm", "confirmation not tapped: Dasher's question is not one seen in "
                        + "your reports; the offer is left to you, auto-decline paused");
                status("Dasher asked something new before a decline, so this offer is yours and auto-decline is "
                        + "paused.");
                toast = "Dasher asked something new before a decline. Offer left to you; auto-decline paused";
                TimeModeGuard.pause(this, TimeModeGuard.UNKNOWN_QUESTION_LINE);
                break;
            case SCREEN_OFF:
                DiagnosticLog.log(this, "accessibility", "screen off or locked" + halted);
                status("Screen off or locked; this earlier offer is left to you.");
                toast = "Screen off or locked; automatic taps stopped";
                break;
            default:
                DiagnosticLog.log(this, "confirm", "confirmation not tapped: " + detail + "; the offer is left to you");
                status("Dasher's question could not be confirmed, so this offer is left to you.");
                toast = AppName.NAME + " couldn't confirm this decline";
                break;
        }
        String shown = toast;
        onMain(() -> Toast.makeText(this, shown, Toast.LENGTH_SHORT).show());
        // The screen off or locked holds a peek for the unlock instead (suspendScreenReading, which called this).
        if (why == HandBack.SCREEN_OFF) return;
        // A peek never goes back over a decline handed back or given up: Dasher stays up with the offer.
        peekOver("left Dasher up because " + (why == HandBack.TOUCH ? "you touched the screen during the decline"
                : why == HandBack.CLICK ? "you tapped Dasher during the decline"
                : why == HandBack.BACK_TO_OFFER ? "you went back to the offer from Dasher's question"
                : why == HandBack.MINIMUMS_CHANGED ? "the bar changed"
                : why == HandBack.DASHER_ERROR ? "Dasher reported a decline error"
                : why == HandBack.DASH_WOULD_END ? "Dasher said another decline would end the dash"
                : why == HandBack.UNKNOWN_QUESTION ? "Dasher asked something new before a decline"
                : "Dasher's question was not confirmed"), Peek.Outcome.LEFT_WITH_USER);
    }

    /**
     * A new bar never inherits the old bar's in-flight decline authority: the decline under way is handed back
     * ("bar changed from 103% to 100%"). Autopilot never moves the bar while a decline is under way
     * ({@link #safeForBarChange}), so only the user's own change (turning Autopilot off) does this.
     */
    private boolean minimumScaleChanged(int currentScale, long now) {
        if (currentScale == declineMinimumScale
                || (!declineState.hasPendingConfirmation(now) && !episode.active(now))) return false;
        handBack(HandBack.MINIMUMS_CHANGED, "from " + declineMinimumScale + "% to " + currentScale + "%", now);
        return true;
    }

    /**
     * Whether the rules that authorized the decline under way changed so it must be handed back: the bar is what a
     * decline is pinned to (its first Decline tap's), compared alone ({@link #minimumScaleChanged}).
     */
    private boolean minimumRulesChanged(FilterSettings current, long now) {
        return minimumScaleChanged(current.minimumScalePercent, now);
    }

    /**
     * The declined offer's line recorded again with {@code action}, as it was decided: its score, the bar it was
     * decided at (and whether Autopilot set it), and whether a peek read it, kept.
     */
    private DecisionLog.Entry declinedLine(DecisionLog.Action action) {
        return declinedEntry.withAction(action, true);
    }

    /**
     * No request was made under stale rules ({@link #ownTap}'s recheck); the offer is judged again under the rules now
     * saved. A changed bar hands a decline under way back first. Then the rules' own read ({@link #rulesCheck}: one at a
     * time, the quiet gap after the last), so a knob stepped over an offer never floods Dasher with reads, and no
     * disagreement between this recheck and the hand-back could ever make reads back to back: a pause turns that read
     * into none ({@link #notReading}, which ends what was under way), new rules or a new bar judge the offer afresh.
     *
     * @param decidedBar the bar the untapped request was decided at
     * @param what "first-step Decline" or "confirmation", for the log
     */
    private void staleRulesRead(int decidedBar, String what) {
        long now = SystemClock.uptimeMillis();
        FilterSettings current = FilterStore.load(this);
        if (current.minimumScalePercent != decidedBar) {
            if (!minimumRulesChanged(current, now)) status(barChange() + " while reading; checking the offer again.");
        } else {
            boolean paused = !current.enabled || !current.hasAnyRule();
            confirmLog(what + " skipped: " + (paused ? "auto-decline was paused" : "your rules changed")
                    + " while reading");
            status(paused ? "Auto-decline paused while reading; " + ("confirmation".equals(what)
                    ? "Dasher's question was not confirmed." : "nothing was tapped.")
                    : "Your rules changed while reading; checking the offer again.");
        }
        if (rulesCheckQueued.compareAndSet(false, true)) scanner.post(rulesCheck);
    }

    /**
     * What moved the bar under a decision, in the user's words: only the user's own change does that while a decision
     * is under way (Autopilot moves it only at a safe point, {@link #safeForBarChange}). Turning Autopilot off puts it
     * back at exactly the minimums ("Autopilot turned off (bar back to 100%)"); with Autopilot still on, it was put back
     * at the minimums with typical minimums chosen ("Autopilot's bar changed to 100%"). Never "minimums changed": the
     * minimums alone never change the bar.
     */
    private String barChange() {
        FilterSettings now = FilterStore.load(this);
        return now.autopilot ? "Autopilot's bar changed to " + now.minimumScalePercent + "%"
                : "Autopilot turned off (bar back to " + now.minimumScalePercent + "%)";
    }

    /**
     * Whether these facts could be the offer the user took over. Anything that does not contradict it counts, so a
     * partly drawn frame of that offer (pay without the route line, or the reverse) is never declined.
     */
    private boolean isTakenOver(OfferSnapshot offer, long now) {
        return takeover.covers(offer, now);
    }

    private void forgetTakeover(String reason) {
        if (takeover != Takeover.NONE) {
            DiagnosticLog.log(this, "takeover", "ended: " + reason);
            takeover = Takeover.NONE;
            RestartSuppression.clear(this);
        }
    }

    // ---- Peek (scanner thread) ----

    /**
     * A background ding may be followed by manual icon/recents entry after Peek was refused or cancelled. Keep
     * one bounded, text-free correlation for the normal scanner's later read. This neither starts a read nor
     * rearms Peek, CardOpen, an on-screen recovery, or any action after user takeover.
     */
    static void observeLaterVisibleOffer(Peek.Request request) {
        OfferFilterService service = active;
        if (service == null || service.stopped || request == null || request.replay || !request.fresh) return;
        long age = System.currentTimeMillis() - request.postTime;
        if (age < 0 || age >= Peek.UNLOCK_POST_MS) return;
        long until = Peek.now() + Peek.UNLOCK_POST_MS - age;
        long generation = OfferNotificationService.generation();
        service.scanner.post(() -> {
            if (service.stopped || service.scannerFaulted || !Consent.accepted(service) || service.pausedNow()
                    || Peek.now() >= until) return;
            service.laterVisiblePost = new Peek.Request(request.key, request.postTime, "", false, true, request.alertTag);
            service.laterVisibleGeneration = generation;
            service.laterVisibleUntil = until;
            service.laterVisibleUnknown = false;
            service.scanner.removeCallbacks(service.forgetLaterVisiblePost);
            service.scanner.postDelayed(service.forgetLaterVisiblePost, until - Peek.now());
        });
    }

    private void noteLaterVisibleRead() {
        Peek.Request post = laterVisiblePost;
        if (post == null || peek.active() || readSkipped || !screen.dasherReadable) return;
        // A normal fresh read supplied the evidence. Unknown/withdrawn/replaced posts cannot be attributed.
        if (!Consent.accepted(this) || pausedNow() || !phoneReadable()
                || Peek.now() >= laterVisibleUntil
                || OfferNotificationService.generation() != laterVisibleGeneration
                || OfferNotificationService.postStillUp(post) != OfferNotificationService.Posted.POSTED) {
            laterVisiblePost = null;
            scanner.removeCallbacks(forgetLaterVisiblePost);
            return;
        }
        // readTooBig blocks recovery actions because unseen nodes may contain an offer; it is not evidence that
        // an offer was seen. tooBigToRead records only the bounded part's actual signs in offerEvidence.
        boolean observedOffer = readTooBig ? offerEvidence : readShowsOffer();
        String observed = observedOffer ? "offer evidence" : scene == DasherScene.WAITING ? "waiting"
                : scene == DasherScene.ROUTE ? "route screen" : "unknown screen";
        // A splash/loading read is not an empty offer. Keep watching only normal reads within the same deadline,
        // with at most one unknown line followed by one recognized observation, never extra node fetches.
        if ("unknown screen".equals(observed)) {
            if (laterVisibleUnknown) return;
            laterVisibleUnknown = true;
        } else {
            laterVisiblePost = null;
            scanner.removeCallbacks(forgetLaterVisiblePost);
        }
        DiagnosticLog.log(this, "alert", "later visible: " + observed + "; observation only");
    }

    /**
     * Why the notification path's conditions do not allow a peek of this post, or null when they do (main thread, before
     * its card is posted: silently when a peek will be tried). Screen reading must be running too.
     *
     * @param screenReadAgo how long ago a screen offer that pairs with this post was read (ms), or -1 for none
     */
    static String peekRefusal(Context context, Peek.Request request, FilterSettings settings, boolean foreground,
                              long screenReadAgo) {
        String why = Peek.refusal(context, request, settings, foreground, screenReadAgo);
        OfferFilterService service = active;
        if (why == null && (service == null || service.stopped)) why = "screen reading is off";
        return why;
    }

    /**
     * Peek, from the notification path (main thread), once {@link #peekRefusal} allowed it and its card (when one is
     * due) was posted silently: the scanner looks at the rest and, the phone quiet, opens Dasher ({@link #startPeek}).
     * When it does not, one "[peek] skipped" line says why and the offer is announced as it would have been: its card,
     * when one is due under the no-payless-card rule ({@link OfferNotificationService#peekNotTaken}), rings once.
     */
    static void peekAt(Context context, Peek.Request request) {
        OfferFilterService service = active;
        if (service == null || service.stopped) {
            Peek.skipped(context, "screen reading is off");
            OfferNotificationService.peekNotTaken(request.alertTag);
            return;
        }
        service.scanner.post(() -> service.startPeek(request));
    }

    /**
     * A tap on one of Offer Filter's cards opened Dasher (main thread): a peek under way never goes back, and a post
     * kept for the unlock is never looked at after it (whichever of this and Android's word that the user is present
     * the scanner takes first): the user opened the offer themselves.
     */
    static void cardTapped() {
        OfferFilterService service = active;
        if (service == null || service.stopped) return;
        service.peekActions.incrementAndGet();
        service.cardTapAt = Peek.now();
        // The windows as the user tapped, before Dasher comes up over them (Android's metadata only, no app asked).
        List<AccessibilityWindowInfo> windows;
        try {
            windows = Consent.accepted(service) ? service.windowSource.get() : null;
        } catch (RuntimeException unavailable) {
            windows = null;
        }
        List<AccessibilityWindowInfo> atTap = windows;
        service.scanner.postAtFrontOfQueue(() -> {
            if (service.lockedPost != null) {
                service.lockedPost = null;
                Peek.log(service, cardBeforeLookAgain(service.lockedPostForFront));
            }
            service.peekOver("left Dasher up because you tapped the offer's card", Peek.Outcome.INTERRUPTED);
            // Tapped from a navigation app: the Back to map chip waits for the offer to end.
            service.noteCardFront(atTap);
        });
    }

    /**
     * A card's tap started Dasher's launcher (main thread, from {@link OpenDasherActivity}). Dasher's launcher resumes
     * its task: once Dasher is up in front and shows none of the offer's figures {@link Peek#PRESENT_MS} later, with no
     * click of the user's on Dasher since and the offer's notification still posted, Dasher's own notification tap is
     * sent once ({@code own} is the card's copy of it), and never when it was sent for that offer already. "[alert]
     * card: …" lines say what was done. The start itself is watched as every start of Dasher is ({@link #launchWatch},
     * from {@link OpenDasherActivity}).
     */
    static void cardOpened(String tag, PendingIntent own) {
        OfferFilterService service = active;
        if (service == null || service.stopped || tag == null) return;
        long clicks = service.dasherClicks.get();
        service.scanner.post(() -> service.watchCardOpen(tag, own, clicks));
    }

    private void watchCardOpen(String tag, PendingIntent own, long clicks) {
        if (stopped || scannerFaulted || !Consent.accepted(this)) return;
        cardOpen = new CardOpen(tag, own, Peek.now(), clicks);
        scanner.removeCallbacks(cardOpenCheck);
        // Dasher has as long to come up in front as its window changes are watched; a read then starts the wait.
        scanner.postDelayed(cardOpenCheck, LAUNCH_WATCH_MS);
    }

    private final Runnable cardOpenCheck = this::cardOpenCheck;

    /** Whether the last read showed the offer, or what may be it: its figures, Dasher's question, or a screen too big. */
    private boolean readShowsOffer() {
        return readFigures || readShowsQuestion || readTooBig;
    }

    /**
     * After a read: a card's Dasher came up in front (the wait for the offer starts), or showed the offer's figures
     * (or what may be them). Its controls or headline alone are not the offer shown: the wait goes on.
     */
    private void noteCardOpenRead() {
        CardOpen open = cardOpen;
        if (open == null) return;
        if (readShowsOffer()) {
            // The offer is drawn: nothing of Dasher's own is needed.
            cardOpen = null;
            scanner.removeCallbacks(cardOpenCheck);
            return;
        }
        Screen seen = screen;
        if (open.upAt == NEVER && seen.dasherReadable && !seen.split) {
            open.upAt = Peek.now();
            scanner.removeCallbacks(cardOpenCheck);
            scanner.postDelayed(cardOpenCheck, Peek.PRESENT_MS);
        }
    }

    /**
     * {@link Peek#PRESENT_MS} after a card's Dasher came up with none of the offer's figures: Dasher's own notification
     * tap, once for that offer by any path, while nothing of the user's on Dasher came, Dasher is in front, not split,
     * and the offer's notification is still posted (its very post: never a tap of a replaced or gone notification).
     * A read Dasher's events asked for, still to come, goes first.
     */
    private void cardOpenCheck() {
        CardOpen open = cardOpen;
        if (open == null || stopped || scannerFaulted) return;
        long now = Peek.now();
        if (open.upAt == NEVER) {
            if (now - open.openedAt >= LAUNCH_WATCH_MS - 50) {
                cardOpen = null;
                DiagnosticLog.log(this, "alert", "card: Dasher's own notification tap: skipped (not in front)");
            }
            return;
        }
        if (now - open.upAt < Peek.PRESENT_MS) {
            scanner.postDelayed(cardOpenCheck, Math.max(50, open.upAt + Peek.PRESENT_MS - now));
            return;
        }
        if ((queued.get() != QUEUED_NONE || quietScanPending) && !gearMayRead()) {
            // Dasher's latest change is not read yet: the offer may be drawing in it. This comes back after that read.
            // Over Finding offers with its gear, the gear's own fresh read goes first instead (gearMayRead).
            scanner.postDelayed(cardOpenCheck, CONFIRM_POLL_MS);
            return;
        }
        cardOpen = null;
        String skip = null;
        OfferNotificationService.DasherTap tap = null;
        if (!Consent.accepted(this)) skip = "the notice isn't accepted";
        else if (!phoneReadable()) skip = "the phone locked";
        // Paused, nothing is tapped: no gear, and no own tap of Dasher's notification (0.6.35: with a rule set
        // Dasher is still read, and the offer judged on screen when the user opens it).
        else if (pausedNow()) skip = "auto-decline is paused";
        else if (dasherClicks.get() != open.clicks) skip = "you tapped Dasher";
        else if (readShowsOffer()) skip = "offer showing";
        if (skip == null && gearShown()) {
            // Dasher's Finding offers without the offer: its gear, once the phone is quiet, in place of its own tap.
            startGear("card", open.tag, open.own, open.clicks,
                    SystemClock.uptimeMillis() - Math.max(0, Peek.now() - open.openedAt), "");
            return;
        }
        if (skip == null) {
            tap = OfferNotificationService.cardTap(open.tag, open.own);
            skip = tap.skip;
        }
        if (skip == null) {
            DasherPlace place = placeNow();
            if (place == null || !place.dasherActive) skip = "not in front";
            else if (place.split) skip = "split";
            else if (dasherClicks.get() != open.clicks) skip = "you tapped Dasher";
        }
        // Once for the offer, whichever path asks: never after a peek's own tap for it, or a card's first.
        if (skip == null && !OfferNotificationService.claimOwnTap(open.tag)) skip = "sent for this offer already";
        if (skip != null) {
            DiagnosticLog.log(this, "alert", "card: Dasher's own notification tap: skipped (" + skip + ")");
            return;
        }
        watchLaunch(LAUNCH_OWN_TAP);
        try {
            ownTapSender.send(tap.intent, DasherOwnIntent.options(false));
            DiagnosticLog.log(this, "alert", "card: Dasher's own notification tap: requested");
        } catch (PendingIntent.CanceledException | RuntimeException refused) {
            DiagnosticLog.log(this, "alert", "card: Dasher's own notification tap: refused ("
                    + refused.getClass().getSimpleName() + ")");
        }
    }

    /**
     * An offer's notification came while Dasher was on screen (main thread, from the notification path, only where a
     * peek would be allowed were Dasher elsewhere): Dasher draws the offer itself, and the screen reader takes it from
     * there. Dasher sometimes never does: its notification rings and its screen goes on showing "Finding offers" (the
     * owner, 7 October 2026, in split screen: "an offer just dinged in split screen mode but the dd app never showed
     * the offer"), as a peek's Dasher sometimes didn't until something made it lay out again. So when
     * {@link #ON_SCREEN_DRAW_MS} after the post a fresh read still shows Dasher's wait for offers and none of the
     * offer, with no click of the user's on Dasher since, nothing of the app's under way and the offer's notification
     * still posted (its very post), Dasher's own notification tap is sent once for that offer by any path, as a
     * peek's is: in its half of a split screen too, where it stays. "[alert] on screen: …" lines say what was done.
     */
    static void offerPostedOnScreen(String tag, PendingIntent own) {
        OfferFilterService service = active;
        if (service == null || service.stopped || tag == null) return;
        long clicks = service.dasherClicks.get();
        service.scanner.post(() -> service.watchOnScreen(tag, own, clicks));
    }

    private void watchOnScreen(String tag, PendingIntent own, long clicks) {
        if (stopped || scannerFaulted || !Consent.accepted(this)) return;
        onScreenWait = new OnScreenWait(tag, own, Peek.now(), SystemClock.uptimeMillis(), clicks);
        scanner.removeCallbacks(onScreenCheck);
        scanner.postDelayed(onScreenCheck, ON_SCREEN_DRAW_MS);
    }

    private final Runnable onScreenCheck = this::onScreenCheck;

    /** After a read: the offer, or what may be it, drawn on Dasher's screen ends the wait (nothing of Dasher's needed). */
    private void noteOnScreenRead() {
        if (onScreenWait == null || !readShowsOffer()) return;
        onScreenWait = null;
        scanner.removeCallbacks(onScreenCheck);
    }

    /** {@link #ON_SCREEN_DRAW_MS} after an offer's notification with Dasher on screen ({@link #offerPostedOnScreen}). */
    private void onScreenCheck() {
        OnScreenWait wait = onScreenWait;
        if (wait == null || stopped || scannerFaulted) return;
        if ((queued.get() != QUEUED_NONE || quietScanPending) && !gearMayRead()) {
            // Dasher's latest change is not read yet: the offer may be drawing in it. This comes back after that read.
            // Over Finding offers with its gear, the gear's own fresh read goes first instead (gearMayRead).
            scanner.postDelayed(onScreenCheck, CONFIRM_POLL_MS);
            return;
        }
        String skip = null;
        if (!Consent.accepted(this)) skip = "the notice isn't accepted";
        else if (!phoneReadable()) skip = "the phone locked";
        // Paused, nothing is tapped: no read for a gear that would not be tapped.
        else if (pausedNow()) skip = "auto-decline is paused";
        if (skip == null) {
            // What Dasher shows now, whatever its last event: one read (an offer drawn by now is read, and judged, as
            // any is).
            scanNow(SystemClock.uptimeMillis(), "check for an offer not drawn");
            if (onScreenWait != wait) return;
        }
        onScreenWait = null;
        long now = SystemClock.uptimeMillis();
        OfferNotificationService.DasherTap tap = null;
        if (skip == null) {
            if (dasherClicks.get() != wait.clicks) skip = "you tapped Dasher";
            else if (readShowsOffer()) skip = "offer showing";
            // An offer read since its notification came is this one, judged as any is.
            else if (offerReadAt != NEVER && offerReadAt >= wait.postedUptime) skip = "an offer was read since";
            else if (peek.active() || declineUnderWay(now) || declineState.hasPendingConfirmation(now)) {
                skip = "a peek or a decline is under way";
            } else if (scene != DasherScene.WAITING) skip = "Dasher isn't showing its wait for offers";
        }
        if (skip == null && gearShown()) {
            // Dasher's Finding offers without the offer: its gear, once the phone is quiet, in place of its own tap.
            startGear("on screen", wait.tag, wait.own, wait.clicks, wait.postedUptime, "Dasher showed none of the offer "
                    + Peek.seconds(Peek.now() - wait.postedAt) + " after its notification; ");
            return;
        }
        if (skip == null) {
            tap = OfferNotificationService.cardTap(wait.tag, wait.own);
            skip = tap.skip;
        }
        if (skip == null) {
            DasherPlace place = placeNow();
            if (place == null || !place.dasherShown) skip = "Dasher isn't on screen";
            else if (dasherClicks.get() != wait.clicks) skip = "you tapped Dasher";
        }
        // Once for the offer, whichever path asks: never after a peek's or a card's own tap for it.
        if (skip == null && !OfferNotificationService.claimOwnTap(wait.tag)) skip = "sent for this offer already";
        String after = "Dasher showed none of the offer " + Peek.seconds(Peek.now() - wait.postedAt)
                + " after its notification";
        if (skip != null) {
            DiagnosticLog.log(this, "alert", "on screen: " + after + "; Dasher's own notification tap: skipped ("
                    + skip + ")");
            return;
        }
        watchLaunch(LAUNCH_OWN_TAP);
        try {
            ownTapSender.send(tap.intent, DasherOwnIntent.options(false));
            DiagnosticLog.log(this, "alert", "on screen: " + after + "; Dasher's own notification tap: requested"
                    + (screen.split ? " (split screen)" : ""));
        } catch (PendingIntent.CanceledException | RuntimeException refused) {
            DiagnosticLog.log(this, "alert", "on screen: " + after + "; Dasher's own notification tap: refused ("
                    + refused.getClass().getSimpleName() + ")");
        }
    }

    // ---- Dasher's gear, for an offer Dasher announced and did not draw (0.6.14; scanner thread) ----

    /**
     * What {@link #tapGear} returns when a window change, or an event of Dasher's showing a sign of an offer, is still to
     * be read: it goes first, and the tap comes back after it.
     */
    private static final String GEAR_LATER = "a change of Dasher's to read first";
    /** What {@link #tapGear} returns when its fresh read found Dasher on another screen: the gear does not apply. */
    private static final String GEAR_ELSEWHERE = "Dasher isn't on Finding offers";

    /**
     * Whether the last read read Dasher's Finding offers whole, its gear on it and nothing of an offer: the one screen
     * Dasher's gear is tapped on for an offer Dasher announced and did not draw. Dasher's own notification tap never
     * brought such an offer up (five tries, 8 to 13 October 2026); the owner's own tap on the gear did, within about a
     * second, as Dasher made its main screen again (13 October 2026, 6:10 PM).
     */
    private boolean gearShown() {
        return readGear != null && !readSkipped && sceneLabels != null && scene == DasherScene.WAITING
                && DasherScene.showsFindingOffers(sceneLabels) && !readShowsOffer() && !offerEvidence;
    }

    /**
     * Whether a check due now may go ahead of Dasher's latest change still to be read: over Finding offers with its
     * gear ({@link #gearShown}) the gear's own fresh read goes first, unless that change is a window's or showed a sign
     * of an offer (read at the front of the queue). Finding offers' dots keep changing it: on 13 October 2026, with
     * reads of 2 to 5 s, a card's check never found the queue empty.
     */
    private boolean gearMayRead() {
        return gearShown() && queued.get() != QUEUED_FRONT && !changeNoted.get();
    }

    /**
     * A card's or the on-screen check's Dasher shows its Finding offers without the offer ({@link #gearShown}): the
     * touch watch comes up, and Dasher's gear is tapped once it has seen no touch {@link #GEAR_QUIET_MS}
     * ({@link #gearCheck}), in place of Dasher's own notification tap.
     *
     * @param offerSince an offer read since then (uptime) is drawn: nothing is tapped
     * @param before what the [alert] line says first
     */
    private void startGear(String path, String tag, PendingIntent own, long clicks, long offerSince, String before) {
        long now = SystemClock.uptimeMillis();
        gearWatchBeganAt = now;
        gearWait = new GearWait(path, tag, own, clicks, gearTouches.get(), now, offerSince, before);
        gearWatched = true;
        syncAutomation();
        scanner.removeCallbacks(gearCheck);
        scanner.postDelayed(gearCheck, GEAR_QUIET_MS);
    }

    private final Runnable gearCheck = this::gearCheck;

    /**
     * A card's or the on-screen check's wait for Dasher's gear: tapped ({@link #tapGear}) once the touch watch is up and
     * has seen no touch {@link #GEAR_QUIET_MS}, with no click of the user's on Dasher; given up at any touch or click of
     * theirs, and {@link #GEAR_WAIT_MS} after it began. "[alert] card: …" and "[alert] on screen: …" lines say what was
     * done, and what came of a tap ({@link #noteGearRead}).
     */
    private void gearCheck() {
        GearWait wait = gearWait;
        if (wait == null || stopped || scannerFaulted) return;
        long now = SystemClock.uptimeMillis();
        BooleanSupplier still = () -> gearWait == wait && gearTouches.get() == wait.touches
                && dasherClicks.get() == wait.clicks;
        long quietAt = Math.max(wait.beganAt, watchReadyAt) + GEAR_QUIET_MS;
        boolean late = now - wait.beganAt >= GEAR_WAIT_MS;
        String result;
        if (gearTouches.get() != wait.touches) {
            result = "you touched the screen";
        } else if (dasherClicks.get() != wait.clicks) {
            result = "you tapped Dasher";
        } else if (watchState != WATCH_UP || now < quietAt) {
            if (!late) {
                scanner.postDelayed(gearCheck, watchState == WATCH_UP ? Math.max(50, quietAt - now) : CONFIRM_POLL_MS);
                return;
            }
            result = "the touch watch wasn't ready";
        } else {
            result = tapGear(wait.tag, null, wait.own, "card".equals(wait.path), wait.beganAt, wait.offerSince, still,
                    () -> { });
            if (result == GEAR_LATER) {
                if (!late && gearWait == wait) {
                    scanner.postDelayed(gearCheck, CONFIRM_POLL_MS);
                    return;
                }
                result = "Dasher's screen kept changing";
            }
        }
        if (gearWait == wait) endGear();
        DiagnosticLog.log(this, "alert", wait.path + ": " + wait.before + "Dasher's gear: "
                + (result == null ? "tapped" : "skipped (" + result + ")"));
        if (result != null) return;
        gearTappedFor = wait.path;
        gearTappedAt = Peek.now();
        scanner.removeCallbacks(gearOutcome);
        scanner.postDelayed(gearOutcome, GEAR_OUTCOME_MS);
    }

    /** A gear wait is over: the touch watch goes down unless something else wants it. */
    private void endGear() {
        gearWait = null;
        scanner.removeCallbacks(gearCheck);
        gearWatched = false;
        gearWatchBeganAt = Long.MAX_VALUE;
        syncAutomation();
    }

    /** Forgets a gear wait and what came of a gear's tap, as screen reading stops or the phone locks. */
    private void forgetGear() {
        gearWait = null;
        gearTappedFor = null;
        if (scanner != null) {
            scanner.removeCallbacks(gearCheck);
            scanner.removeCallbacks(gearOutcome);
        }
        gearWatched = false;
        gearWatchBeganAt = Long.MAX_VALUE;
    }

    /** After a read: a card's or the on-screen check's gear tap, followed by an offer's figures read. */
    private void noteGearRead() {
        if (gearTappedFor == null || !readFigures) return;
        DiagnosticLog.log(this, "alert", gearTappedFor + ": offer facts read " + Peek.seconds(Peek.now() - gearTappedAt)
                + " after Dasher's gear");
        gearTappedFor = null;
        scanner.removeCallbacks(gearOutcome);
    }

    /** {@link #GEAR_OUTCOME_MS} after a card's or the on-screen check's gear tap, with no offer's figures read since. */
    private final Runnable gearOutcome = () -> {
        if (gearTappedFor == null || stopped) return;
        DiagnosticLog.log(this, "alert", gearTappedFor + ": no offer facts read "
                + Peek.seconds(Peek.now() - gearTappedAt) + " after Dasher's gear");
        gearTappedFor = null;
    };

    /**
     * A peek's Dasher on its Finding offers without the offer ({@link #gearShown}), {@link Peek#PRESENT_MS} after it
     * came up: Dasher's gear ({@link #tapGear}), in place of Dasher's own notification tap. The wait for the offer to
     * show follows it as it follows that tap, and that tap is never sent after it. Every touch since the peek began
     * would have ended the peek.
     *
     * @return false when the gear does not apply after all (its fresh read found Dasher on another screen): Dasher's own
     *     notification tap follows as before
     */
    private boolean peekGear(Peek.Request request) {
        long actions = peek.actions();
        long generation = peek.generation();
        BooleanSupplier still = () -> peek.active() && !peekReturning && peek.request() == request
                && peekActions.get() == actions && OfferNotificationService.generation() == generation;
        String gear = tapGear(request.alertTag, request, null, true, peekBeganAt, Long.MAX_VALUE, still,
                () -> peek.gearTapSent(Peek.now()));
        if (gear == null) {
            Peek.log(this, "Dasher's gear: tapped");
            return true;
        }
        // Its fresh read may have ended the peek or read the offer (or what may be it): the peek goes by that.
        if (gear == GEAR_LATER || !still.getAsBoolean() || !peek.presentationDue(Peek.now())) return true;
        if (gear == GEAR_ELSEWHERE) return false;
        // Never Dasher's own tap instead: it never brought such an offer up. The offer's card follows as for a tap that
        // could not be sent (peekUnshown).
        peek.ownTapSkipped(Peek.now(), OfferNotificationService.offerPosted(request)
                == OfferNotificationService.Posted.POSTED);
        Peek.log(this, "Dasher's gear: skipped (" + gear + ")");
        return true;
    }

    /**
     * Dasher's gear on its Finding offers, tapped once for the stuck offer of the card with {@code tag}, in place of
     * Dasher's own notification tap (the owner's choice, 14 October 2026, "Tap it": his one exception to the app's taps
     * being only on the declined offer's own controls). One fresh read of Dasher's screen first; then only while that
     * read found Finding offers whole with its gear and nothing of an offer, no offer was read since {@code
     * offerSince}, the offer's very notification is still posted, nothing of the user's came ({@code still}), the touch
     * watch has been up {@link #GEAR_QUIET_MS} since {@code quietFrom} with no touch, Dasher is in view (in front and
     * not split when {@code inFront}), no keyboard is up and no call, and no decline, question, automatic acceptance,
     * decline-error recovery or (for a card's or the on-screen check's) peek is under way. Never Back, never retried:
     * once for the offer whatever Android answers, and Dasher's own notification tap is never sent after it. Its echo
     * is the app's own, as every tap's.
     *
     * @param request a peek's offer, else null (then {@code tag} and {@code own} name the card's)
     * @param beforeTap run right before the tap
     * @return null when tapped, {@link #GEAR_LATER} when a change of Dasher's is to be read first, {@link
     *     #GEAR_ELSEWHERE} when the fresh read found Dasher on another screen, else why not, in fixed words
     */
    private String tapGear(String tag, Peek.Request request, PendingIntent own, boolean inFront, long quietFrom,
                           long offerSince, BooleanSupplier still, Runnable beforeTap) {
        String why = gearRefusal(offerSince, still);
        if (why != null) return why;
        if (queued.get() == QUEUED_FRONT || changeNoted.get()) return GEAR_LATER;
        // What Dasher shows now, whatever its last event: one read (an offer drawn by now is read, and judged, as any
        // is).
        long began = SystemClock.uptimeMillis();
        scanNow(began, "check before Dasher's gear");
        if (stopped || scannerFaulted) return "screen reading stopped";
        why = gearRefusal(offerSince, still);
        if (why != null) return why;
        if (judgedReadAt == NEVER || judgedReadAt < began) return "Dasher's screen wasn't read whole";
        if (!gearShown()) return GEAR_ELSEWHERE;
        long now = SystemClock.uptimeMillis();
        if (declineUnderWay(now) || declineState.hasPendingConfirmation(now) || autoAcceptWatched
                || declineError.pending()) {
            return "a decline or an automatic accept is under way";
        }
        if (request == null && peek.active()) return "a peek is under way";
        // Its very notification still up (or Dasher's update of the same offer): never for a gone or replaced one.
        OfferNotificationService.DasherTap post = request != null ? OfferNotificationService.dasherTap(request)
                : OfferNotificationService.cardTap(tag, own);
        if (post.skip != null && !post.postedWithoutTap) return post.skip;
        DasherPlace place = placeNow();
        if (place == null || !place.dasherShown) return "Dasher isn't on screen";
        if (inFront && place.split) return "split";
        if (inFront && !place.dasherActive) return "not in front";
        if (keyboardListed()) return "a keyboard is up";
        if (inCall()) return "a call";
        AccessibilityNodeInfo target;
        try {
            target = readGear.refresh() ? clickTarget(readGear) : null;
        } catch (RuntimeException gone) {
            target = null;
        }
        String refusal = clickRefusal(target);
        if (refusal != null) return "the gear can't be tapped (" + refusal + ")";
        now = SystemClock.uptimeMillis();
        if (watchState != WATCH_UP || now - Math.max(quietFrom, watchReadyAt) < GEAR_QUIET_MS) {
            return "the touch watch wasn't ready";
        }
        if (!still.getAsBoolean()) return "you touched";
        if (!phoneReadable()) return "the phone locked";
        // Once for the offer, whichever path asks, and Dasher's own notification tap never after it.
        if (!OfferNotificationService.claimGearTap(tag)) return "tapped for this offer already";
        OfferNotificationService.claimOwnTap(tag);
        beforeTap.run();
        watchLaunch(LAUNCH_GEAR);
        // A touch from here until the echo window after the call returns is this tap's echo, and so is a click on this
        // node (OwnTaps): never the user's.
        ownTaps.began(target, now);
        boolean tapped = false;
        try {
            tapped = target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), tapped);
        }
        return tapped ? null : refusedClick(target);
    }

    /** Why Dasher's gear is not tapped for an offer, by what is known without a read, or null. */
    private String gearRefusal(long offerSince, BooleanSupplier still) {
        if (!Consent.accepted(this)) return "the notice isn't accepted";
        if (!phoneReadable()) return "the phone locked";
        // Paused, nothing is tapped.
        if (pausedNow()) return "auto-decline is paused";
        if (!still.getAsBoolean()) return "you touched";
        if (readShowsOffer() || offerEvidence) return "offer showing";
        // An offer read since its notification came (or its card was tapped) is drawn: it is judged as any is.
        if (offerReadAt != NEVER && offerReadAt >= offerSince) return "an offer was read since";
        return null;
    }

    /**
     * A card that says Dasher did not show its offer sent Dasher's own notification intent first (main thread, from
     * {@link OpenDasherActivity}). Android may block that start without a word (a send it refuses still returns), so
     * with none of Dasher's windows come up {@link #OWN_FIRST_WAIT_MS} later, Dasher's launcher follows once, as any
     * card's tap starts it. Never a second own tap.
     */
    static void cardOpenedOwnFirst(String tag) {
        OfferFilterService service = active;
        if (service == null || service.stopped || tag == null) return;
        service.watchLaunch(LAUNCH_CARD);
        long windows = service.dasherWindowEvents.get();
        service.scanner.post(() -> service.watchOwnFirst(tag, windows));
    }

    private void watchOwnFirst(String tag, long windows) {
        if (stopped || scannerFaulted || !Consent.accepted(this)) return;
        ownFirstTag = tag;
        ownFirstAt = Peek.now();
        ownFirstWindows = windows;
        scanner.removeCallbacks(ownFirstCheck);
        scanner.postDelayed(ownFirstCheck, OWN_FIRST_WAIT_MS);
    }

    private final Runnable ownFirstCheck = this::ownFirstCheck;

    /**
     * {@link #OWN_FIRST_WAIT_MS} after a card's first send of Dasher's own intent: Dasher's launcher, unless a window of
     * Dasher's came up (its own window change since, or Dasher on screen, in front or beside), the phone locked, or the
     * notice is not accepted. "[alert] card: …" lines say which.
     */
    private void ownFirstCheck() {
        String tag = ownFirstTag;
        if (tag == null || stopped || scannerFaulted) return;
        ownFirstTag = null;
        String skip = null;
        if (!Consent.accepted(this)) skip = "the notice isn't accepted";
        else if (!phoneReadable()) skip = "the phone locked";
        else if (dasherWindowEvents.get() != ownFirstWindows) skip = "Dasher came up";
        if (skip == null) {
            DasherPlace place = placeNow();
            if (place == null) skip = "the windows could not be read";
            else if (place.dasherActive || place.dasherShown || place.dasherBeside) skip = "Dasher came up";
        }
        Intent launch = skip == null ? DasherLaunch.launcher(this) : null;
        if (skip == null && launch == null) skip = "Dasher has no launch intent";
        if (skip != null) {
            DiagnosticLog.log(this, "alert", "card: Dasher's launcher after its own notification's screen: not sent ("
                    + skip + ")");
            return;
        }
        watchLaunch(LAUNCH_CARD_FALLBACK);
        try {
            peekStarter.accept(launch);
            DiagnosticLog.log(this, "alert", "card: nothing of Dasher's came up " + Peek.seconds(Peek.now() - ownFirstAt)
                    + " after its own notification's screen was asked for; Dasher's launcher: requested");
        } catch (RuntimeException refused) {
            DiagnosticLog.log(this, "alert", "card: Dasher's launcher after its own notification's screen: refused ("
                    + refused.getClass().getSimpleName() + ")");
        }
    }

    /**
     * Arms a peek when everything else allows it ({@link Peek}): no peek under way, the last one ended
     * {@link Peek#GAP_MS} ago and fewer than {@link Peek#CAP} lately, this post never peeked at, the phone on,
     * unlocked, not on a call, the microphone, camera and screen pinning free, no split being set up, no update
     * installing, no takeover in force and no acceptance lately; one full-screen app in front that is not Dasher, can
     * be gone back to, and is not a system screen standing in for a moment. Then the touch watch goes up, and Dasher
     * opens once the phone is quiet ({@link #peekTick}). A post refused only for the lock or the screen off is kept
     * (memory only) for the unlock; one refused only because no app was in front (the shade or another system surface
     * active), for an app in front.
     */
    private void startPeek(Peek.Request request) {
        startPeek(request, false, Peek.POST_AGE_MS);
    }

    /**
     * @param catchUp a post kept for later (for the unlock, or for an app in front), looked at again: up to its own
     *     age limit
     * @param maxAge the oldest its post may be: {@link Peek#UNLOCK_POST_MS} once the lock kept it back, else
     *     {@link Peek#POST_AGE_MS}, as for any fresh post
     */
    private void startPeek(Peek.Request request, boolean catchUp, long maxAge) {
        try {
            if (stopped || scannerFaulted) {
                peekNotTaken(request, "screen reading stopped");
                return;
            }
            long now = Peek.now();
            String why = Peek.refusal(this, request, FilterStore.load(this), screen.dasherReadable, -1, maxAge);
            // A post kept for the unlock (or for an app in front): Dasher's update of the same offer meanwhile revokes
            // nothing (only what would revoke any peek does).
            if (why == null && !(catchUp ? OfferNotificationService.renewForUnlock(request)
                    : OfferNotificationService.peekCurrent(request))) {
                why = "the offer notification was removed or replaced";
            }
            // The lock or the screen, when it is why (all before it allowed the peek): the post waits for the unlock.
            String phone = null;
            if (why == null && peek.suspended()) {
                // A peek is held for the unlock: a new post while the phone is still locked waits for it too.
                phone = phoneRefusal();
                why = phone != null ? phone : "a peek is under way";
            }
            if (why == null) why = peek.refusal(request, now);
            if (why == null) {
                phone = phoneRefusal();
                why = phone;
            }
            if (why == null) why = busyRefusal(now);
            if (why == null && screen.dasherReadable) why = "Dasher is on screen";
            // The user opened Dasher from one of our cards (its launch may still be coming): never a peek over that.
            if (why == null && (cardOpen != null || ownFirstTag != null
                    || (cardTapAt != NEVER && now - cardTapAt < Peek.OPEN_MS))) {
                why = "you opened Dasher from an offer's card";
            }
            Peek.Front front = null;
            boolean noAppInFront = false;
            if (why == null) {
                Look look;
                try {
                    look = look();
                } catch (RuntimeException unreadable) {
                    look = null;
                }
                syncOverlay();
                why = look == null ? "the windows could not be read" : screenRefusal(look);
                if (why == null) {
                    front = front(look);
                    why = frontRefusal(front, look);
                    // No application window active: the shade or another system surface is in front (the owner's
                    // 23 October 2026 report, "bug, misread": the shade up as the offer came, Offer Filter in front
                    // again 3.5 s later, and no second look).
                    noAppInFront = look.activeApp == null;
                }
            }
            ComponentName dasher = why == null ? launcher(DASHER_PACKAGE) : null;
            if (why == null && dasher == null) why = "Dasher has no launch intent";
            if (why != null) {
                peekNotTaken(request, why);
                if (why.equals(phone) && isLockRefusal(phone)) keepForUnlock(request);
                else if (noAppInFront) keepForFront(request, maxAge);
                return;
            }
            describeDasherActivity(dasher.getClassName(), true);
            // For a post kept for later, Dasher's own window changing since it was kept means the user is opening
            // Dasher (its notification on the lock screen or in the shade, its icon): the quiet wait then ends with no
            // peek.
            catchUpArming = catchUp;
            armedDasherWindows = catchUp ? lockedPostDasherWindows : dasherWindowEvents.get();
            // Armed from now, after the lookups above (another app's root, the package manager): a slow one must not
            // count toward the quiet the touch watch has to see. A post looked at again after the unlock keeps its
            // own age limit while the quiet is waited for.
            peek.arm(request, front, dasher, Peek.now(), maxAge);
            // The lock came between the offer and this look at it: its offer gone by then is never an empty peek.
            if (catchUp && maxAge > Peek.POST_AGE_MS) peek.lockDelayed();
            // The touch watch goes up now, before Dasher is opened: the phone must be quiet first.
            syncAutomation();
            schedulePeekTick();
        } catch (RuntimeException error) {
            peekFailed("starting", error);
            if (!peek.active()) OfferNotificationService.peekNotTaken(request.alertTag);
        }
    }

    /**
     * No peek for this post: one counted "[peek] skipped" line, and the offer is announced as it would have been (its
     * card, when one is due under the no-payless-card rule, rings once).
     */
    private void peekNotTaken(Peek.Request request, String why) {
        Peek.skipped(this, why);
        OfferNotificationService.peekNotTaken(request.alertTag);
    }

    /**
     * A fresh post refused only because the screen was off or the phone locked: the latest is kept in memory, and
     * looked at again when the phone is unlocked ({@link #unlocked}).
     */
    private void keepForUnlock(Peek.Request request) {
        keep(request, false, Peek.UNLOCK_POST_MS);
        Peek.note(this, "offer arrived while locked; waiting for unlock");
    }

    /**
     * A fresh post refused only because no app was in front (the shade or another system surface active): the latest
     * is kept in memory, as for the unlock, and looked at again right after the read that finds an app in front
     * ({@link #unlocked}), its post no older than {@code maxAge} then.
     */
    private void keepForFront(Peek.Request request, long maxAge) {
        keep(request, true, maxAge);
        Peek.note(this, "offer arrived with no app in front (a system screen up); waiting for an app in front");
    }

    private void keep(Peek.Request request, boolean forFront, long maxAge) {
        lockedPost = request;
        lockedPostKeptAt = Peek.now();
        lockedPostAgeWhenKept = Math.max(0, System.currentTimeMillis() - request.postTime);
        lockedPostDasherWindows = dasherWindowEvents.get();
        lockedPostForFront = forFront;
        lockedPostMaxAge = maxAge;
    }

    /**
     * A step of a peek failed: logged, the peek ends with Dasher left as it is, and Peek pauses itself until the next
     * dash starts or the user taps Resume ({@link Peek#pauseUntilNextDash}: a failure would only come again); the
     * Settings switch is not touched.
     */
    private void peekFailed(String step, RuntimeException error) {
        Peek.log(this, "failed while " + step + ": " + error.getClass().getSimpleName());
        boolean arming = peek.phase() == Peek.Phase.ARMING;
        Peek.Request request = peek.request();
        try {
            finishPeek(Peek.Outcome.INTERRUPTED, false);
        } catch (RuntimeException again) {
            // Logged above; nothing more to do.
        }
        pausePeek("it hit an error", true);
        if (arming && request != null) OfferNotificationService.peekNotTaken(request.alertTag);
    }

    /**
     * Peek pauses itself (memory only; the homepage says so and can resume it): for {@link Peek#PAUSE_MS} or until the
     * next dash starts, or, {@code untilDash}, until the next dash starts or the user taps Resume. The Settings switch
     * stays the user's own choice.
     */
    private void pausePeek(String why, boolean untilDash) {
        if (untilDash) {
            Peek.pauseUntilNextDash(this, why);
            Peek.log(this, "paused: " + why + "; Peek works again at your next dash, or when you tap Resume");
        } else {
            Peek.pause(this, why);
            Peek.log(this, "paused: " + why + "; Peek works again at your next dash or in " + Peek.PAUSE_MS / 60_000
                    + " minutes");
        }
        status("Peek paused: " + why + ".");
    }

    private static final String SCREEN_OFF_REFUSAL = "the screen is off";
    private static final String LOCKED_REFUSAL = "the phone is locked";

    /** Whether a phone refusal is the screen off or the lock: a peek is held, a post kept, for the unlock. */
    private static boolean isLockRefusal(String why) {
        return SCREEN_OFF_REFUSAL.equals(why) || LOCKED_REFUSAL.equals(why);
    }

    /** Why the phone is not as a peek needs it (the screen on and unlocked, no call), or null when it is. */
    private String phoneRefusal() {
        try {
            PowerManager power = getSystemService(PowerManager.class);
            if (power != null && !power.isInteractive()) return SCREEN_OFF_REFUSAL;
            KeyguardManager keyguard = getSystemService(KeyguardManager.class);
            if (keyguard != null && keyguard.isKeyguardLocked()) return LOCKED_REFUSAL;
        } catch (RuntimeException unknown) {
            return "the screen's state could not be read";
        }
        return inCall() ? "a call is under way" : null;
    }

    /**
     * Whether a call rings or is under way: the audio mode is not normal, as the sound guard reads it
     * ({@link OfferSilencer}).
     */
    private boolean inCall() {
        try {
            AudioManager audio = getSystemService(AudioManager.class);
            return audio != null && audio.getMode() != AudioManager.MODE_NORMAL;
        } catch (RuntimeException unknown) {
            return true;
        }
    }

    /**
     * Why the user is busy with the phone in a way a peek must not interrupt, or null: the microphone or the camera in
     * use (neither needs a permission to know), the screen pinned, an update installing, a takeover in force, or an
     * acceptance (or Accept tap) seen lately.
     */
    private String busyRefusal(long now) {
        String device = deviceRefusal();
        if (device != null) return device;
        if (Updater.installing(this)) return "an update is installing";
        long uptime = SystemClock.uptimeMillis();
        if (takeover != Takeover.NONE && uptime - takeover.at < TAKEOVER_MS) {
            return "you took over an offer " + Peek.seconds(uptime - takeover.at) + " ago";
        }
        if (lastAcceptAt != NEVER && now - lastAcceptAt < Peek.AFTER_ACCEPT_MS) {
            return "you accepted an offer " + Peek.seconds(now - lastAcceptAt) + " ago";
        }
        return null;
    }

    /** The microphone or the camera in use, or the screen pinned (none needs a permission to know), or null. */
    private String deviceRefusal() {
        try {
            AudioManager audio = getSystemService(AudioManager.class);
            if (audio != null && !audio.getActiveRecordingConfigurations().isEmpty()) return "the microphone is in use";
            if (!camerasInUse.isEmpty()) return "the camera is in use";
            ActivityManager activities = getSystemService(ActivityManager.class);
            if (activities != null && activities.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE) {
                return "the screen is pinned";
            }
        } catch (RuntimeException unknown) {
            return "the phone's state could not be read";
        }
        return null;
    }

    /**
     * Why the screen is not one full-screen app a peek may stand in front of for a moment, or null: split (the divider,
     * or the active application window covering less than {@link Peek#FILLS} of the display), Dasher on screen or in a
     * picture-in-picture or floating window, a keyboard, a picture-in-picture window active, or another app's pop-up
     * or floating window.
     */
    private String screenRefusal(Look look) {
        if (look.split || look.dasherBeside) return "the screen is split";
        if (look.dasherRoot != null) return "Dasher is on screen";
        Rect display = display();
        Rect bounds = new Rect();
        for (AccessibilityWindowInfo window : look.windows) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) {
                window.getBoundsInScreen(bounds);
                if (!bounds.isEmpty()) display.union(bounds);
            }
        }
        for (AccessibilityWindowInfo window : look.windows) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) return "the keyboard is up";
        }
        if (look.activeApp != null) {
            look.activeApp.getBoundsInScreen(bounds);
            if (!fills(bounds, display)) return "the app in front does not fill the screen";
        }
        for (AccessibilityWindowInfo window : look.windows) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || isOwnWindow(window.getId())) continue;
            boolean pip = window.isInPictureInPictureMode();
            AccessibilityNodeInfo root = look.roots.containsKey(window) ? look.roots.get(window) : null;
            if (pip) {
                if (window.isActive()) return "a picture-in-picture window is active";
                if (root == null) root = windowRoot(window, true);
                if (isDasher(root)) return "Dasher is in a picture-in-picture window";
                continue;
            }
            window.getBoundsInScreen(bounds);
            if (fills(bounds, display)) continue;
            if (window.isActive()) return "the app in front does not fill the screen";
            if (root == null) root = windowRoot(window, true);
            if (root != null && getPackageName().contentEquals(nonNull(root.getPackageName()))) continue;
            return isDasher(root) ? "Dasher is in a floating window" : "a pop-up or floating window is on screen";
        }
        return null;
    }

    /** Whether a window covers at least {@link Peek#FILLS} of the display. */
    private static boolean fills(Rect bounds, Rect display) {
        Rect covered = new Rect(bounds);
        if (!covered.intersect(display)) return false;
        double area = (double) display.width() * display.height();
        return area > 0 && (double) covered.width() * covered.height() >= Peek.FILLS * area;
    }

    /**
     * The app in front, for a peek to go back to: the active application window's (Offer Filter's own, the default home
     * screen, or another app), or null when Android does not say (no application window is active, as under the shade).
     */
    private Peek.Front front(Look look) {
        AccessibilityWindowInfo app = look.activeApp;
        if (app == null) return null;
        String own = getPackageName();
        if (isOwnWindow(app.getId())) return new Peek.Front(Peek.Back.OURS, own, null, app.getId());
        AccessibilityNodeInfo root = look.roots.get(app);
        // Ordinary navigation scans cache non-Dasher windows without fetching their roots. Peek needs only this
        // one app's package, once, to remember how to return; it never traverses the other app's content.
        if (root == null) root = windowRoot(app, true);
        CharSequence name = root == null ? null : root.getPackageName();
        if (name == null || name.length() == 0) return null;
        String pkg = name.toString();
        if (pkg.equals(own)) return new Peek.Front(Peek.Back.OURS, own, null, app.getId());
        if (pkg.equals(defaultHome())) return new Peek.Front(Peek.Back.HOME, pkg, null, app.getId());
        return new Peek.Front(Peek.Back.APP, pkg, launcher(pkg), app.getId());
    }

    /** Why a peek cannot go back to the app in front, or null when it can. */
    private String frontRefusal(Peek.Front front, Look look) {
        if (front == null) return "the app in front is unknown";
        if (isDasherPackage(front.pkg)) return "Dasher is on screen";
        if (Peek.GUESTS.contains(front.pkg)) return "a system screen is in front (a chooser, a permission or a picker)";
        if (front.back == Peek.Back.APP && front.launcher == null) {
            return "the app in front has no launcher entry to go back to";
        }
        return null;
    }

    /**
     * The default home screen's package, as Android resolves its home entry; null when none is the default (Android
     * would ask). AOSP's Settings has a home entry of its own (its FallbackHome), never the default.
     */
    private String defaultHome() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo resolved = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            return resolved == null || resolved.activityInfo == null ? null : resolved.activityInfo.packageName;
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    /** An app's launcher activity, as its launch intent names it; null when it has none. */
    private ComponentName launcher(String pkg) {
        Intent launch = DasherLaunch.launcher(this, pkg);
        return launch == null ? null : launch.getComponent();
    }

    /**
     * An app's launcher activity started as a launcher starts it: by its component, with no package (on Android 8-10 a
     * package-bearing intent can stack a fresh start screen on top), in its own task as it was (nothing cleared or
     * reset), and as no user action of the app in front (so it does not drop into picture-in-picture over it).
     */
    static Intent launcherIntent(ComponentName activity) {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(activity)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    }

    /** While Dasher shows no offer and its notification is still posted, whether it was withdrawn is asked this often. */
    private static final long POST_CHECK_MS = 1_000;
    /** Not before then (Peek's clock) is the offer's notification asked about again for want of an offer. */
    private long postCheckAfter = NEVER;

    /**
     * The peek's next tick: while arming every 100 ms, while Dasher opens every 250 ms, then at its deadlines (Dasher's
     * own notification tap, the wait for the offer after it, an empty screen's wait, the whole peek's), and while held
     * for the unlock, at its expiry.
     */
    private void schedulePeekTick() {
        scanner.removeCallbacks(peekTick);
        if (stopped || !peek.active()) return;
        long now = Peek.now();
        long due;
        if (peek.suspended()) {
            due = peek.suspendedAt() + Peek.RESUME_MS;
        } else switch (peek.phase()) {
            case ARMING:
                due = now + 100;
                break;
            case OPENING:
                due = Math.min(now + 250, peek.openedAt() + Peek.OPEN_MS);
                break;
            default:
                due = peek.openedAt() + Peek.MAX_MS;
                if (peek.phase() == Peek.Phase.UP && !peek.sawOffer() && peek.lastRecognised()
                        && peek.recognisedAt() != NEVER) {
                    due = Math.min(due, Math.max(peek.recognisedAt() + Peek.NO_OFFER_MS, postCheckAfter));
                }
                long present = peek.presentationDueAt();
                if (present != NEVER) due = Math.min(due, present);
                long unshown = peek.unshownAt();
                if (unshown != NEVER) due = Math.min(due, unshown);
                if (peek.returnWaiting()) {
                    long quiet = returnQuietAt(now);
                    due = Math.min(due, quiet == NEVER ? now : quiet);
                }
                break;
        }
        scanner.postDelayed(peekTick, Math.max(100, due - now));
    }

    /** A peek's tick, its every step guarded: a failure is logged and ends the peek with Dasher left as it is. */
    private void peekTick() {
        if (stopped || !peek.active() || peekReturning) return;
        try {
            peekStep();
        } catch (RuntimeException error) {
            peekFailed("ticking", error);
        }
    }

    /** What the 4 s return says: the offer's notification is gone and Dasher shows it waiting for offers. */
    private static final String WITHDRAWN = "offer withdrawn: no offer showed within " + Peek.NO_OFFER_MS / 1000
            + " s of Dasher's screen, and its notification is gone";

    private void peekStep() {
        long now = Peek.now();
        // Held for the unlock: nothing of it runs while the phone is locked, and it ends once that took too long.
        if (peek.suspended()) {
            if (now - peek.suspendedAt() >= Peek.RESUME_MS) {
                endHeld("ended: not unlocked within " + Peek.RESUME_MS / 1000 + " s");
            } else {
                schedulePeekTick();
            }
            return;
        }
        switch (peek.phase()) {
            case ARMING:
                arming(now);
                return;
            case OPENING:
                opening(now);
                return;
            default:
                break;
        }
        if (peek.pastDeadline(now)) {
            peekTimedOut();
            return;
        }
        String interrupted = peekInterrupted();
        if (interrupted != null) {
            if (isLockRefusal(phoneRefusal())) peekSuspend();
            else peekOver(interrupted, Peek.Outcome.INTERRUPTED);
            return;
        }
        if (peek.returnWaiting()) {
            // A return waited for the touch watch to see the phone quiet after the unlock.
            if (returnQuietAt(now) != NEVER) {
                if (watchState != WATCH_UP && now - peek.resumedAt() >= Peek.QUIET_WAIT_MS) {
                    peekOver("left Dasher up: the touch watch was not ready after the unlock",
                            Peek.Outcome.INTERRUPTED);
                    return;
                }
                schedulePeekTick();
                return;
            }
            if (queued.get() != QUEUED_NONE) {
                // A read Dasher's events asked for is waiting: it reads first, and this comes back after it.
                scanner.postDelayed(peekTick, CONFIRM_POLL_MS);
                return;
            }
            peek.returnWaiting(false);
            // A fresh read decides again whether to go back (the offer's decline proven, a passing offer, none).
            if (checkOffer("peek: quiet after the unlock", SystemClock.uptimeMillis(), MAX_SCAN_NODES)) {
                scheduleRecheck();
            }
            watchWindows();
            if (!peek.active() || peekReturning || peek.returnWaiting()) return;
            now = Peek.now();
        }
        boolean unread = queued.get() != QUEUED_NONE || quietScanPending;
        if (unread && (peek.unshown(now) || (peek.presentationDue(now) && !gearMayRead()))) {
            // Dasher's latest change is not read yet (queued, or held for the quiet gap): the offer may be drawing in
            // it. Neither Dasher's own tap nor "never shown" goes over that: this comes back after the read. Over
            // Finding offers with its gear, the gear's own fresh read goes first instead (gearMayRead).
            scanner.postDelayed(peekTick, CONFIRM_POLL_MS);
            return;
        }
        if (peek.unshown(now)) {
            if (OfferNotificationService.offerPosted(peek.request()) != OfferNotificationService.Posted.GONE) {
                peekUnshown();
                return;
            }
            // Withdrawn meanwhile: an offer gone is not one Dasher never showed.
            peek.offerGone();
        }
        if (peek.presentationDue(now)) {
            peekDasherOwnTap(now);
            if (!peek.active() || peekReturning) return;
        }
        if (peek.noOfferWaited(now) && now >= postCheckAfter) {
            OfferNotificationService.Posted posted = OfferNotificationService.offerPosted(peek.request());
            noteNoOffer(now, posted);
            if (posted != OfferNotificationService.Posted.GONE) {
                // The offer's notification is still posted (or not known gone): never back for want of an offer.
                postCheckAfter = now + POST_CHECK_MS;
            } else {
                if (queued.get() != QUEUED_NONE) {
                    // A read Dasher's events asked for is waiting: it reads first, and this comes back after it.
                    scanner.postDelayed(peekTick, CONFIRM_POLL_MS);
                    return;
                }
                if (checkOffer("peek", SystemClock.uptimeMillis(), MAX_SCAN_NODES)) scheduleRecheck();
                watchWindows();
                // The fresh read can restart the empty-screen interval or follow a new offer. Only that
                // post-read state can authorize returning; the deadline checked before the read is stale.
                if (peek.active() && !peekReturning && peek.noOfferWaited(Peek.now())
                        && OfferNotificationService.offerPosted(peek.request())
                        == OfferNotificationService.Posted.GONE) {
                    peekBack(WITHDRAWN, false, Peek.Outcome.WITHDRAWN, null);
                    return;
                }
            }
        }
        schedulePeekTick();
    }

    /**
     * The whole peek's time ran out: Dasher stays as it is. Only an offer withdrawn (its notification gone, Dasher's
     * empty screen read, nothing of an offer seen, and Dasher up the whole time: never a peek the lock held, or one for
     * a post the lock kept back) counts as empty; with the offer's notification still posted and none of its figures
     * read, its card says Dasher did not show it, or, over a screen too big to read or Dasher's question, that it could
     * not be read (none when the screen read the offer: the card path refuses then). No return after the deadline.
     */
    private void peekTimedOut() {
        Peek.Request request = peek.request();
        OfferNotificationService.Posted posted = OfferNotificationService.offerPosted(request);
        boolean unread = !peek.sawOffer() && !peek.factsRead();
        boolean withdrawn = posted == OfferNotificationService.Posted.GONE && unread && peek.recognisedSeen()
                && !peek.lockCameBetween();
        noteNoOffer(Peek.now(), posted);
        boolean noFigures = !peek.factsRead();
        boolean unreadOffer = peek.offerUnread();
        peekOver("ended because " + Peek.MAX_MS / 1000 + " s passed",
                withdrawn ? Peek.Outcome.WITHDRAWN : Peek.Outcome.TIMEOUT);
        // The offer's notification still up and none of its figures read (nothing of it, or only signs of it drawing,
        // as controls without figures): never a stale, silent card. Over a screen too big to read, or Dasher's
        // question, the offer may have been there: its card says it couldn't be read, not that it never showed.
        if (posted == OfferNotificationService.Posted.POSTED && noFigures && request != null) {
            OfferNotificationService.peekUnshown(request.alertTag, unreadOffer,
                    card -> Peek.log(this, "the offer's card after " + Peek.MAX_MS / 1000 + " s"
                            + (unreadOffer ? " (unread)" : "") + ": " + card));
        }
    }

    /**
     * Once per peek with Dasher up and none of the offer's figures read: "[peek] no offer N s after Dasher came up:
     * screen=…; offer notification=posted|gone", in fixed words (the screen may show signs of it drawing, as
     * "partial:controls").
     */
    private void noteNoOffer(long now, OfferNotificationService.Posted posted) {
        if (peek.upAt() == NEVER || peek.factsRead() || peek.noOfferLogged()) return;
        Peek.log(this, "no offer " + Peek.seconds(now - peek.upAt()) + " after Dasher came up: screen=" + peekScreen
                + "; offer notification=" + (posted == OfferNotificationService.Posted.POSTED ? "posted"
                : posted == OfferNotificationService.Posted.GONE ? "gone" : "unknown"));
    }

    /**
     * Dasher up {@link Peek#PRESENT_MS} with none of the offer's figures while its notification is still posted (an
     * empty or unrecognised screen, or only the offer's controls or headline: the 0.4.72 report's offer without its
     * details): Dasher's own notification tap, once for the offer by any path (never retried), only while nothing of
     * the user's came, no newer offer's notification, within the peek's time, never over the offer's figures, a screen
     * too big to read or Dasher's question, the very post still up with Dasher's own activity intent on it, and a fresh
     * look finding Dasher in front, not split.
     */
    private void peekDasherOwnTap(long now) {
        Peek.Request request = peek.request();
        noteNoOffer(now, OfferNotificationService.offerPosted(request));
        String skip = null;
        boolean waitForOffer = false;
        OfferNotificationService.DasherTap tap = null;
        if (peekActions.get() != peek.actions()) skip = "you touched";
        else if (OfferNotificationService.generation() != peek.generation()) skip = "newer offer";
        else if (peek.pastDeadline(now)) skip = "deadline";
        else if (peek.factsRead() || peek.offerUnread() || readShowsOffer()) skip = "offer showing";
        if (skip == null && gearShown()) {
            // Dasher's Finding offers without the offer: its gear, in place of Dasher's own notification tap.
            if (peekGear(request)) return;
            // Its fresh read found Dasher on another screen: Dasher's own notification tap, as before.
            now = Peek.now();
            if (peek.factsRead() || peek.offerUnread() || readShowsOffer()) skip = "offer showing";
        }
        if (skip == null) {
            tap = OfferNotificationService.dasherTap(request);
            skip = tap.skip;
            waitForOffer = tap.postedWithoutTap;
        }
        if (skip == null) {
            DasherPlace place = placeNow();
            if (place == null || !place.dasherActive) skip = "not in front";
            else if (place.split) skip = "split";
            else if (peekActions.get() != peek.actions()) skip = "you touched";
        }
        // Once for the offer, whichever path asks: never after a card's tap sent it.
        if (skip == null && !OfferNotificationService.claimOwnTap(request.alertTag)) skip = "sent for this offer already";
        if (skip != null) {
            peek.ownTapSkipped(now, waitForOffer);
            Peek.log(this, "Dasher's own notification tap: skipped (" + skip + ")");
            return;
        }
        // Published before the call: Dasher's reaction may be read before it even returns.
        peek.ownTapSent(Peek.now());
        watchLaunch(LAUNCH_OWN_TAP);
        try {
            ownTapSender.send(tap.intent, DasherOwnIntent.options(false));
            Peek.log(this, "Dasher's own notification tap: requested");
        } catch (PendingIntent.CanceledException | RuntimeException refused) {
            Peek.log(this, "Dasher's own notification tap: refused (" + refused.getClass().getSimpleName() + ")");
        }
    }

    /**
     * The offer never showed: its notification still posted, nothing of it read {@link Peek#OWN_TAP_WAIT_MS} after
     * Dasher's own notification tap (or once that tap could not be sent). Never silent: while navigating the peek goes
     * back to the map, else Dasher stays up; either way the offer's card says Dasher did not show it, in one line with
     * what was done. Never counted as an empty peek.
     */
    private void peekUnshown() {
        Peek.Request request = peek.request();
        String tag = request == null ? null : request.alertTag;
        String launch = !peek.ownTapRequested() ? "launcher"
                : peek.gearTapped() ? "launcher, Dasher's gear" : "launcher, Dasher's notification tap";
        Peek.Front front = peek.front();
        String kind = front == null ? "the app you were in" : front.kind();
        if (navigating()) {
            peekBack("the offer never showed", false, Peek.Outcome.UNSHOWN, how ->
                    OfferNotificationService.peekUnshown(tag, card -> Peek.log(this, "offer never showed (" + launch
                            + "); " + (how == Returned.RETURNED ? "returned to " + kind : "left Dasher up")
                            + "; card " + card)));
            return;
        }
        finishPeek(Peek.Outcome.UNSHOWN, false);
        OfferNotificationService.peekUnshown(tag, card -> Peek.log(this, "offer never showed (" + launch
                + "); left Dasher up; card " + card));
    }

    /**
     * Arming: Dasher opens once the touch watch is up and has seen the phone quiet {@link Peek#QUIET_MS} (no touch, no
     * keyboard listed), counted from when the watch came up; never when Android refused the watch, and not when that
     * quiet does not come within {@link Peek#QUIET_WAIT_MS} of arming: the user was using the phone, or the watch was
     * not ready.
     */
    private void arming(long now) {
        Peek.Request request = peek.request();
        peek.touchedWhileArming(quietTouchAt);
        if (watchState == WATCH_REFUSED) {
            abandonArming(request, "the touch watch could not be put up");
            return;
        }
        String why = Peek.refusal(this, request, FilterStore.load(this), false, -1, peek.maxPostAge());
        if (why == null && !stillCurrent(request)) why = "the offer notification was removed or replaced";
        if (why == null) why = phoneRefusal();
        if (why == null) why = busyRefusal(now);
        if (why != null) {
            abandonArming(request, why);
            if (isLockRefusal(why)) keepForUnlock(request);
            return;
        }
        if (openedByUser()) {
            abandonArming(request, OPENED_BY_USER);
            return;
        }
        boolean keyboard = keyboardListed();
        if (keyboard) peek.keyboardWhileArming(now);
        boolean watchReady = watchState == WATCH_UP;
        if (watchReady) {
            // The quiet counts from when the watch could see a touch, never from before it was up.
            long after = peek.watchUp(elapsedOf(watchReadyAt));
            if (after > 100) Peek.log(this, "touch watch up after " + after + " ms");
        }
        // Not quiet, or no watch to have seen it, by the end of the wait: no peek.
        if (peek.quietTimedOut(now) && (!peek.quiet(now) || !watchReady)) {
            abandonArming(request, peek.touchedWhileArming() || keyboard ? "you were using the phone"
                    : "the touch watch was not ready");
            return;
        }
        if (!peek.quiet(now) || !watchReady || keyboard) {
            schedulePeekTick();
            return;
        }
        // The user may have switched apps, entered a split or opened a system surface during the quiet wait.
        Look current = look();
        String screenWhy = screenRefusal(current);
        Peek.Front currentFront = screenWhy == null ? front(current) : null;
        if (screenWhy == null) screenWhy = frontRefusal(currentFront, current);
        if (screenWhy == null && !peek.front().pkg.equals(currentFront.pkg)) {
            screenWhy = "the app in front changed during the quiet wait";
        }
        if (screenWhy != null) {
            abandonArming(request, screenWhy);
            return;
        }
        // A window lookup may take time. Honour a touch delivered while it was in progress too.
        long openingAt = Peek.now();
        peek.touchedWhileArming(quietTouchAt);
        if (!peek.quiet(openingAt)) {
            schedulePeekTick();
            return;
        }
        String finalPhone = phoneRefusal();
        if (!Consent.accepted(this) || !FilterStore.peek(this) || pausedNow()
                || finalPhone != null || watchState != WATCH_UP || keyboardListed()
                || !stillCurrent(request)) {
            abandonArming(request, "the phone or Peek settings changed before opening");
            return;
        }
        if (openedByUser()) {
            abandonArming(request, OPENED_BY_USER);
            return;
        }
        // As Dasher's icon opens it: never a new start screen stacked over its navigation (DasherLaunch.asItsIconOpensIt).
        Intent dasher = DasherLaunch.asItsIconOpensIt(this, launcherIntent(peek.dasher()));
        // Publish authority before the Binder call: it can block while touches or new posts arrive on the main
        // thread. Nothing that happens during that call may be swallowed by taking a new baseline afterwards.
        peek.opened(Peek.now(), OfferNotificationService.generation(), peekActions.get());
        peekBeganAt = SystemClock.uptimeMillis();
        // Before the phase is published: what the main thread notes while Dasher opens starts afresh.
        dasherAppearedAt = NEVER;
        openingTouchAt = NEVER;
        openingClicked = false;
        openingClearAt = NEVER;
        peekReads = 0;
        peekNodes = 0;
        peekFetches = 0;
        peekSlowest = 0;
        peekEventsAtOpen = dasherEvents.get();
        peekScreen = "unreadable";
        syncAutomation();
        watchLaunch(LAUNCH_PEEK);
        try {
            peekStarter.accept(dasher);
        } catch (RuntimeException refused) {
            Peek.log(this, "Android would not open Dasher (" + refused.getClass().getSimpleName() + ")");
            finishPeek(Peek.Outcome.OPEN_FAILED, false);
            OfferNotificationService.peekNotTaken(request.alertTag);
            return;
        }
        // A peeked offer counts only what is read during the peek, and no decline held by hand goes on through it. The
        // wait for offers read before it stands only when no other offer came since (AcceptedOfferTracker.peekBegan).
        boolean waited = acceptedTracker.peekBegan();
        // A delivery under way says so: a peek then is for another store's offer (the order's own re-posts are held).
        Peek.log(this, "opening Dasher for " + request.what() + " (was in front: " + peek.front().kind() + ")"
                + (ActiveRouteStore.load(this) != null ? "; a delivery under way"
                : waited ? "; it came while you waited for offers" : ""));
        schedulePeekTick();
    }

    /**
     * No peek after all, before Dasher was opened: one skip line, the offer announced as usual (its card, when one is
     * due, rings once), the watch goes down.
     */
    private void abandonArming(Peek.Request request, String why) {
        finishPeek(Peek.Outcome.INTERRUPTED, false);
        peekNotTaken(request, why);
    }

    private static final String OPENED_BY_USER = "you are opening Dasher";

    /**
     * Whether the post armed now may still open Dasher: its incarnation still current for a peek; for a post kept for
     * the unlock (the catch-up), Dasher's update of the same offer since revokes nothing (the owner: "if the user has
     * locked their phone and then it dings and they unlock it it should automatically pull it up if unlocked in time"),
     * only what would revoke any peek does.
     */
    private boolean stillCurrent(Peek.Request request) {
        return catchUpArming ? OfferNotificationService.renewForUnlock(request)
                : OfferNotificationService.peekCurrent(request);
    }

    /**
     * A post kept for the unlock, waiting for the quiet: whether Dasher's own window changed since it was kept. The
     * user opened Dasher (its notification on the lock screen, its icon) before the touch watch could see them: the
     * catch-up gives way. An ordinary peek's quiet wait goes by the touch watch, which saw the user's touch.
     */
    private boolean openedByUser() {
        return catchUpArming && dasherWindowEvents.get() != armedDasherWindows;
    }

    /** Whether a keyboard window is listed now (Android's list only). */
    private boolean keyboardListed() {
        try {
            List<AccessibilityWindowInfo> listed = windowSource.get();
            if (listed == null) return true;
            for (AccessibilityWindowInfo window : listed) {
                if (window.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) return true;
            }
        } catch (RuntimeException unreadable) {
            return true;
        }
        return false;
    }

    /**
     * While Dasher opens: only Android's list of windows is looked at, never an app's content. A new application
     * window in front of the one the user was in is read (Dasher's, or not); with none {@link Peek#OPEN_MS} after the
     * launch, the peek ends: the phone may block apps opening from the background. The offer is announced as usual then
     * (its card, when one is due under the no-payless-card rule, rings once), no key is held, and nothing the user
     * touched meanwhile is taken for a choice about Dasher.
     */
    private void opening(long now) {
        String interrupted = !Consent.accepted(this) ? "the notice isn't accepted yet"
                : !FilterStore.peek(this) ? "Peek was turned off"
                : pausedNow() ? "auto-decline was paused" : phoneRefusal();
        if (interrupted != null) {
            if (isLockRefusal(interrupted)) {
                // Held for the unlock: Dasher may be up by then.
                peekSuspend();
                return;
            }
            Peek.Request request = peek.request();
            peekOver("ended because " + interrupted, Peek.Outcome.INTERRUPTED);
            if (request != null) OfferNotificationService.peekNotTaken(request.alertTag);
            return;
        }
        if (now - peek.openedAt() >= Peek.OPEN_MS) {
            Peek.Request request = peek.request();
            boolean afterUnlock = peek.resumedAt() != NEVER;
            Peek.log(this, "ended: Dasher did not come up within " + Peek.OPEN_MS / 1000 + " s" + (afterUnlock
                    ? " of opening, the locked time aside" : " (the phone may block apps opening from the background)")
                    + peek.timing(now));
            // A launch the lock came between is not one the phone blocked.
            finishPeek(afterUnlock ? Peek.Outcome.INTERRUPTED : Peek.Outcome.OPEN_FAILED, false);
            if (request != null) OfferNotificationService.peekNotTaken(request.alertTag);
            return;
        }
        // Asked before Android's list: when it lists no application window but the one the user was in, Dasher's
        // window appeared after this time, and a touch before it was not on Dasher.
        long asked = SystemClock.uptimeMillis();
        List<AccessibilityWindowInfo> listed;
        try {
            listed = windowSource.get();
        } catch (RuntimeException unreadable) {
            listed = null;
        }
        if (listed != null && onlyTheFrontApp(listed)) openingClearAt = asked;
        if (newWindowInFront(listed) && queued.get() == QUEUED_NONE) {
            if (checkOffer("peek: a new window in front", SystemClock.uptimeMillis(), MAX_SCAN_NODES)) {
                scheduleRecheck();
            }
            watchWindows();
        }
        schedulePeekTick();
    }

    /** Whether Android lists an active application window other than the one the user was in (no app is asked). */
    private boolean newWindowInFront(List<AccessibilityWindowInfo> listed) {
        if (listed == null) return false;
        for (AccessibilityWindowInfo window : listed) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && window.isActive()) {
                return realWindowId(window.getId()) && window.getId() != peek.front().windowId;
            }
        }
        return false;
    }

    /** Whether Android lists no application window but the one the user was in (Offer Filter's own aside). */
    private boolean onlyTheFrontApp(List<AccessibilityWindowInfo> listed) {
        Peek.Front front = peek.front();
        if (front == null) return false;
        for (AccessibilityWindowInfo window : listed) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || isOwnWindow(window.getId())) continue;
            if (!realWindowId(window.getId()) || window.getId() != front.windowId) return false;
        }
        return true;
    }

    /**
     * While Dasher opened: the latest time its window is known not to have appeared yet, for the touch the user made
     * meanwhile ({@link #peekSaw}): the first event's own time since the launch, or the last look at Android's list
     * that found only the app the user was in, whichever is later; {@link #NEVER} when neither is known.
     */
    private long appearedNotBefore() {
        long event = dasherAppearedAt;
        long bound = event == NEVER || event == APPEARED_UNKNOWN ? NEVER : event;
        return Math.max(bound, openingClearAt);
    }

    /**
     * What ended a peek before it could go back, as its log line; null while nothing has: anything of the user's, Peek
     * or auto-decline turned off, the screen off or locked, a call.
     */
    private String peekInterrupted() {
        if (peekActions.get() != peek.actions()) {
            return "left Dasher up because you touched the screen or tapped Dasher";
        }
        if (!Consent.accepted(this)) return "ended because the notice isn't accepted yet";
        if (!FilterStore.peek(this)) return "left Dasher up because Peek was turned off";
        // Paused (auto-decline off, or no rule): nothing is tapped, so nothing of a peek can go on.
        if (pausedNow()) return "left Dasher up because auto-decline was paused";
        String phone = phoneRefusal();
        return phone == null ? null : "ended because " + phone;
    }

    /**
     * What a read's look means for a peek: Dasher up, Dasher gone from the screen after it came up (the user went
     * elsewhere; a moment without it as Dasher's own notification tap changes its screen is not that), or the screen
     * split (the user's own way to see Dasher: never an empty peek). Dasher up after a touch while it opened: a touch
     * after Dasher's window first appeared, or a click on Dasher, leaves it up; one only before then was meant for the
     * app the user was in, and only the automatic decline may still go back (the user's approval, A5). "Before" only on
     * proof ({@link #appearedNotBefore}): a touch when that is not known is taken as on Dasher.
     */
    private void peekSaw(Look look, long now) {
        if (peekReturning) return;
        if (!peek.active() || peek.phase() == Peek.Phase.ARMING || peek.suspended()) return;
        if (look.split) {
            peekOver("ended because the screen was split", Peek.Outcome.INTERRUPTED);
        } else if (look.dasherRoot == null) {
            if (peek.phase() == Peek.Phase.OPENING) return;
            if (peek.ownTapRequested() && Peek.now() - peek.ownTapAt() < OWN_TAP_SETTLE_MS) {
                schedulePeekTick();
                return;
            }
            peekOver("ended because Dasher left the screen", Peek.Outcome.INTERRUPTED);
        } else if (peek.up(Peek.now())) {
            long actions = peekActions.get();
            if (actions != peek.actions()) {
                long appeared = appearedNotBefore();
                if (openingClicked || openingTouchAt == NEVER || appeared == NEVER || openingTouchAt >= appeared) {
                    peekOver("left Dasher up because you touched the screen as it opened", Peek.Outcome.INTERRUPTED);
                    return;
                }
                peek.openingTouched(actions);
                peekLineAfterRead("a touch before Dasher appeared was meant for " + peek.front().kind()
                        + ": only the automatic decline may still go back");
            }
            logDasherUp(look);
            schedulePeekTick();
        }
    }

    /**
     * Peek's lines of a read (Dasher up, the offer's facts read), said once the read's decision and tap are done
     * (scanner thread): writing a line asks Android about the phone, and nothing may delay a first Decline tap.
     */
    private final List<String> peekLinesAfterRead = new ArrayList<>();

    private void peekLineAfterRead(String line) {
        peekLinesAfterRead.add(line);
    }

    /** The read's Peek lines, now: after its tap, or as the peek ends (so they come before its end's lines). */
    private void flushPeekLines() {
        if (peekLinesAfterRead.isEmpty()) return;
        List<String> lines = new ArrayList<>(peekLinesAfterRead);
        peekLinesAfterRead.clear();
        for (String line : lines) Peek.log(this, line);
    }

    /**
     * "[peek] Dasher up 2.6 s after it was opened (win=full/-/dasher/100; Dasher windows 1; top window active yes)":
     * where Dasher came up, how many of its windows Android listed (by the IDs reads found, or this look's roots), and
     * whether the front-most application window is the active one; said after the read's decision and tap.
     */
    private void logDasherUp(Look look) {
        int dasherWindows = 0;
        AccessibilityWindowInfo top = null;
        for (AccessibilityWindowInfo window : look.windows) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = look.roots.get(window);
            boolean dasher = root != null ? isDasher(root)
                    : realWindowId(window.getId()) && dasherWindowIds.contains(window.getId());
            if (dasher) dasherWindows++;
            if (top == null || window.getLayer() > top.getLayer()) top = window;
        }
        peekLineAfterRead("Dasher up " + Peek.seconds(peek.upAt() - peek.openedAt()) + " after it was opened ("
                + readWin + "; Dasher windows " + dasherWindows + "; top window active "
                + (top != null && top.isActive() ? "yes" : "no") + ")");
    }

    /**
     * Whether an offer read now is the peek's own (the first offer read, the one it declined showing still, or a next
     * one it follows): its history line says "(peeked)". A newer offer's notification, or another offer on screen after
     * the peeked one was declined, is followed while nothing of the user's was seen and within {@link Peek#CAP};
     * beyond that, the peek ends with Dasher up.
     */
    private boolean peekReads(OfferSnapshot offer) {
        if (peekReturning) return false;
        if (!peek.active() || peek.phase() == Peek.Phase.ARMING || peek.suspended()) return false;
        long now = Peek.now();
        long generation = OfferNotificationService.generation();
        if (generation != peek.generation()) peek.generation(generation);
        if (peek.owns(offer)) return true;
        if (peekActions.get() == peek.actions() && peek.mayFollow(now)) {
            peek.follow(now);
            Peek.log(this, "another offer came: following it");
            schedulePeekTick();
            return true;
        }
        peekOver("left Dasher up because another offer appeared", Peek.Outcome.LEFT_WITH_USER);
        return false;
    }

    /**
     * Whether the user is navigating (the user's decision): a route stored, a navigation app in front when the peek
     * began, or the phone in car mode. A passing or unclear offer then goes back to the map at once with its card.
     */
    private boolean navigating() {
        if (ActiveRouteStore.load(this) != null) return true;
        Peek.Front front = peek.front();
        if (front != null && front.navigation()) return true;
        try {
            UiModeManager modes = getSystemService(UiModeManager.class);
            return modes != null && Peek.carMode(modes);
        } catch (RuntimeException unknown) {
            return false;
        }
    }

    /**
     * A passing or unclear offer the peek read: while navigating, back to the map at once and the offer's card carries
     * what was read and rings once (the user's decision), or pops up without a sound of its own when Dasher's alert
     * already rang; otherwise Dasher stays up for the user. An offer that passes only because Autopilot's bar is below
     * 100 ({@link OfferRule.Decision#belowMinimums}) is the user's to accept: its card is a review card (never the
     * pass chime) that says so ({@link AutopilotText#belowMinimumsCard}).
     *
     * @param addOn the add-on read, whose own figures its card carries; null for a standalone offer
     * @param endsAt when the offer's countdown runs out (wall clock), as read; 0 when none was read
     * @param folded the notification incarnation the reading folded in: the card goes on that offer's card
     */
    private void peekLeavesOffer(OfferRule.Decision decision, OfferSnapshot read, AddOnOffer addOn, boolean paused,
                                 long endsAt, FoldedTag folded) {
        peek.leftWithUser();
        OfferRule.Result result = OfferNotificationService.announced(decision);
        String reason = decision.reason;
        String why = paused ? "auto-decline is paused"
                : decision.belowMinimums ? "the offer passes only Autopilot's bar, below "
                        + OfferRule.hundred(decision.scoringRules)
                : result == OfferRule.Result.KEEP ? "the offer passes your rules" : "the offer needs your review";
        if (!paused && navigating()) {
            // Below the minimums, the card says so with the figures Peek's other cards give (an add-on's own: what it
            // adds), never "unclear": every figure was read.
            String text = decision.belowMinimums
                    ? AutopilotText.belowMinimumsCard(addOn != null ? Peek.addOnFacts(addOn.incremental)
                            : Peek.cardFacts(read), decision)
                    : addOn != null ? Peek.addOnCardText(result, addOn.incremental, reason)
                    : Peek.cardText(result, read, reason);
            OfferSnapshot facts = addOn != null ? addOn.incremental : read;
            // The peeked post's own card, when the reading folded none in (and the peek follows no newer offer).
            Peek.Request request = peek.request();
            String own = request != null && peek.followingSince() == peek.openedAt() ? request.alertTag : null;
            peekBack(why + "; you are navigating, so its card carries it", true, Peek.Outcome.LEFT_WITH_USER, how -> {
                // A cancelled or refused return leaves the user in Dasher with the offer showing: no card for it then
                // (never one popping up, or ringing, over the offer Dasher shows).
                if (how != Returned.RETURNED) return;
                // Asked on the main thread, after the history took the reading (and so knows what it folded in).
                OfferNotificationService.peekCard(this, () -> folded != null && folded.tag != null ? folded.tag : own,
                        facts, result, text, endsAt);
            });
            return;
        }
        peekOver("left Dasher up because " + why, Peek.Outcome.LEFT_WITH_USER);
    }

    /**
     * Whether a read of Dasher without an offer's controls proves the peeked offer's decline complete: the app's own
     * decline went all the way (its question confirmed, or an add-on's Decline), Dasher's question is not up and its
     * decline is not waiting to see whether Dasher closed it for good, none of an offer's facts show, and the screen
     * is one Dasher's own words explain: the wait for offers, the dash over, or the route the declined offer came
     * during. An empty, partly drawn or unrecognised screen proves nothing.
     */
    private boolean declineProven(List<String> labels, boolean facts, long now) {
        if (!peek.declineComplete() || readShowsQuestion || facts || labels.isEmpty() || episode.holding(now)) {
            return false;
        }
        if (DasherScene.showsNewOffer(labels) || DasherScene.showsEndDashQuestion(labels)) return false;
        if (DasherScene.showsWaiting(labels) || OfferEvidence.isDashOver(labels)) return true;
        return peek.routeAfter() && (DasherScene.showsRoute(labels) || AcceptedOfferTracker.isDeliveryScreen(labels));
    }

    /**
     * Whether a read is a delivery, pickup or route screen whose figures are its own ({@link #explainedFigures}: its one
     * amount, its time and distance, with no offer control or label, new offer's headline, question about declining,
     * countdown, stops, items or "+$" on it). Only for a peek's return to the route a declined offer came during
     * ({@link Peek#routeAfter}); decisions and outcomes keep every figure as always.
     */
    private static boolean routeOwnFigures(Scan scan) {
        List<String> labels = withParts(scan);
        return (DasherScene.showsRoute(labels) || AcceptedOfferTracker.isDeliveryScreen(labels))
                && explainedFigures(scan);
    }

    /** Whether a screen without an offer is one Dasher's words explain: waiting, idle, the dash over, a delivery. */
    private static boolean explained(List<String> labels, boolean facts) {
        if (facts || labels.isEmpty() || DasherScene.showsNewOffer(labels)
                || DasherScene.showsEndDashQuestion(labels)) {
            return false;
        }
        return DasherScene.showsWaiting(labels) || OfferEvidence.isDashOver(labels) || DasherScene.showsRoute(labels)
                || AcceptedOfferTracker.isDeliveryScreen(labels);
    }

    /**
     * Takes the user back to where they were when the peek began, unless something of theirs, Peek or auto-decline
     * turned off, the screen, the lock or a call came first, or Dasher is no longer in front. A newer offer's
     * notification means one more offer is coming: the peek follows it instead. Before going back, everything of the
     * decline is put away (the sound, its confirmation and episode, the touch watch, the tab), so a touch in the app
     * the user goes back to is theirs alone. Another app goes back by its launcher activity, as a launcher starts it;
     * the home screen by Android's Home action; Offer Filter by bringing its own task to the front.
     *
     * @param because why it goes back, for the log
     * @param dasherInFront whether the read under way found Dasher in front just now; otherwise it is looked at
     * @param outcome what the peek's end counts as once it went back (or could not)
     * @param after told how it went (the card of an offer left with the user, or of one never shown), or null; not
     *     when a newer offer is followed instead, or the return waits for the quiet after an unlock
     */
    private void peekBack(String because, boolean dasherInFront, Peek.Outcome outcome, AfterReturn after) {
        BackStep step;
        try {
            step = peekBackNow(because, dasherInFront, outcome, after);
        } catch (RuntimeException error) {
            peekFailed("returning", error);
            step = BackStep.ENDED;
        }
        if (step == BackStep.ENDED && after != null) after.done(Returned.CANCELLED);
    }

    /** How a return the peek asked for went, for what follows it (a card). */
    private enum Returned { RETURNED, NOT_RETURNED, CANCELLED }

    /** What follows a return (or its cancellation). */
    private interface AfterReturn {
        void done(Returned how);
    }

    /** Where asking to go back left the peek. */
    private enum BackStep {
        /** The return is queued for the main thread, which tells {@link AfterReturn} how it went. */
        QUEUED,
        /** It waits: for the quiet after an unlock, or for the unlock itself. */
        WAITING,
        /** A newer offer's notification came: the peek follows it. */
        FOLLOWING,
        /** The peek ended with Dasher left up. */
        ENDED
    }

    private BackStep peekBackNow(String because, boolean dasherInFront, Peek.Outcome outcome, AfterReturn after) {
        if (peekReturning) return BackStep.QUEUED;
        long now = Peek.now();
        if (peek.pastDeadline(now)) {
            peekOver("ended because " + Peek.MAX_MS / 1000 + " s passed", Peek.Outcome.TIMEOUT);
            return BackStep.ENDED;
        }
        String interrupted = peekInterrupted();
        if (interrupted != null) {
            if (isLockRefusal(phoneRefusal())) {
                peekSuspend();
                return BackStep.WAITING;
            }
            peekOver(interrupted, Peek.Outcome.INTERRUPTED);
            return BackStep.ENDED;
        }
        long generation = OfferNotificationService.generation();
        if (generation != peek.generation()) {
            peek.generation(generation);
            if (peekActions.get() == peek.actions() && peek.mayFollow(now)) {
                peek.follow(now);
                Peek.log(this, "another offer came: following it");
                schedulePeekTick();
                return BackStep.FOLLOWING;
            }
            peekOver("left Dasher up because another offer came", Peek.Outcome.LEFT_WITH_USER);
            return BackStep.ENDED;
        }
        // A touch only before Dasher's window first appeared was meant for the app the user was in: it holds back every
        // return but the one after the app's own completed decline (the user's approval, A5).
        if (peek.openingTouched() && outcome != Peek.Outcome.DECLINED_BACK) {
            peekOver("left Dasher up because you touched the screen as it opened",
                    outcome == Peek.Outcome.LEFT_WITH_USER ? Peek.Outcome.LEFT_WITH_USER : Peek.Outcome.INTERRUPTED);
            return BackStep.ENDED;
        }
        // Resumed after an unlock: not back before the touch watch has seen the phone quiet (the user may be at it).
        if (returnQuietAt(now) != NEVER) {
            if (watchState != WATCH_UP && now - peek.resumedAt() >= Peek.QUIET_WAIT_MS) {
                peekOver("left Dasher up: the touch watch was not ready after the unlock", Peek.Outcome.INTERRUPTED);
                return BackStep.ENDED;
            }
            peek.returnWaiting(true);
            schedulePeekTick();
            return BackStep.WAITING;
        }
        if (!dasherInFront) {
            DasherPlace place = placeNow();
            if (place == null || !place.dasherActive || place.split) {
                peekOver("ended because Dasher is no longer in front", Peek.Outcome.INTERRUPTED);
                return BackStep.ENDED;
            }
        }
        // Looking up an app root can take seconds. Fresh window metadata and the touch counter must still agree. The
        // windows a return goes by changed (a window over Dasher, another app's): one fresh look decides.
        List<AccessibilityWindowInfo> fresh = windowSource.get();
        if (fresh == null || returnSignature(fresh) != lastReturnSignature) {
            DasherPlace again = placeNow();
            if (again == null || !dasherFront(again) || peekActions.get() != peek.actions()
                    || OfferNotificationService.generation() != peek.generation() || peek.pastDeadline(Peek.now())) {
                peekOver("ended because the foreground windows changed before returning", Peek.Outcome.INTERRUPTED);
                return BackStep.ENDED;
            }
        }
        interrupted = peekInterrupted();
        if (interrupted != null) {
            if (isLockRefusal(phoneRefusal())) {
                peekSuspend();
                return BackStep.WAITING;
            }
            peekOver(interrupted, Peek.Outcome.INTERRUPTED);
            return BackStep.ENDED;
        }
        long returningActions = peek.actions();
        long returningGeneration = OfferNotificationService.generation();
        long returningDeadline = peek.openedAt() + Peek.MAX_MS;
        Peek.Front front = peek.front();
        // Everything of the decline put away first: nothing of it is left over the app the user goes back to.
        endAuthority("peek return", false);
        episode.end();
        lateCompletionUntil = 0;
        readIdentity = null;
        declinedOfferShowing = false;
        heldConfirmation = null;
        scanner.removeCallbacks(recheck);
        recheckPending = false;
        scanner.removeCallbacks(confirmRetry);
        confirmRetryPending = false;
        endConfirmationPoll(SystemClock.uptimeMillis());
        silencer.stop();
        if (!Screen.NOT_SHOWN.equals(screen)) screen = Screen.NOT_SHOWN;
        syncOverlay();
        long returningWindows = lastReturnSignature;
        peekReturning = true;
        // Main is where Android delivers touches. Keeping the watch until this single task performs its final
        // checks means neither a slow scanner cleanup nor a window lookup can make a user's touch disappear.
        // No other main-loop callback can run between removing the watch and requesting the return.
        onMainFirst(() -> returnPeekOnMain(front, because, outcome, after, returningActions, returningGeneration,
                returningWindows, returningDeadline));
        return BackStep.QUEUED;
    }

    private void returnPeekOnMain(Peek.Front front, String because, Peek.Outcome outcome, AfterReturn after,
                                  long actions, long generation, long windows, long deadline) {
        if (!peekReturning) return;
        boolean done = false;
        String cancelled = null;
        boolean locked = false;
        try {
            List<AccessibilityWindowInfo> fresh = windowSource.get();
            String phone = phoneRefusal();
            locked = isLockRefusal(phone);
            // Recheck current layout even with an unchanged signature: display geometry and PiP can change without
            // changing it. A changed signature still gets the existing fresh metadata look; no app is asked anything.
            if (fresh == null || returnSignature(fresh) != windows) fresh = windowSource.get();
            boolean moved = fresh == null || !dasherFrontNow(fresh);
            if (stopped || peekActions.get() != actions || OfferNotificationService.generation() != generation
                    || !Consent.accepted(this) || !FilterStore.peek(this) || pausedNow()
                    || phone != null || moved || Peek.now() >= deadline) {
                cancelled = "the user, phone, settings, windows or offer changed, or the peek deadline passed";
            } else {
                touchWatch.stop();
                watchState = WATCH_DOWN;
                peekWatched = false;
                // Removing the overlay can also block: the original budget still governs dispatch itself.
                if (Peek.now() >= deadline) {
                    cancelled = "the peek deadline passed";
                } else switch (front.back) {
                    case HOME:
                        done = globalActionHere(GLOBAL_ACTION_HOME);
                        break;
                    case OURS:
                        done = ourTaskToFront(false);
                        break;
                    default:
                        done = startHere(launcherIntent(front.launcher));
                        break;
                }
            }
        } catch (RuntimeException error) {
            cancelled = "Android refused the return (" + error.getClass().getSimpleName() + ")";
        }
        boolean returned = done;
        String cancellation = cancelled;
        boolean heldForUnlock = locked && cancelled != null;
        onScanner(() -> {
            if (!peekReturning) return;
            peekReturning = false;
            if (heldForUnlock && peek.active()) {
                // The phone locked as it went back: held for the unlock, which decides again from a fresh read.
                peekSuspend();
                return;
            }
            if (cancellation != null) {
                finishPeek(Peek.Outcome.INTERRUPTED, false);
                Peek.log(this, "return cancelled: " + cancellation);
                lookAfterNoReturn();
                if (after != null) after.done(Returned.CANCELLED);
                return;
            }
            if (!returned) {
                finishPeek(outcome, false);
                Peek.log(this, "could not go back to " + front.kind() + ": Dasher stays up" + peekTimingAfter(Peek.now()));
                lookAfterNoReturn();
                if (after != null) after.done(Returned.NOT_RETURNED);
                return;
            }
            finishPeek(outcome, true);
            syncOverlay();
            Peek.log(this, "returned to " + front.kind() + ": " + because + peekTimingAfter(Peek.now()));
            if (after != null) after.done(Returned.RETURNED);
            backCheckFrom = Peek.now();
            backCheckFront = front;
            scanner.removeCallbacks(peekBackCheck);
            scanner.postDelayed(peekBackCheck, Peek.BACK_CHECK_EVERY_MS);
        });
    }

    /**
     * Dasher stays up after all (a return cancelled or refused): it was taken as not shown while the return was queued,
     * so it is looked at again now, and the tab, the screen-on lease and the window watch follow it at once rather than
     * at Dasher's next event.
     */
    private void lookAfterNoReturn() {
        // With no rule set, nothing of Dasher's is read ({@link #lookSafely}); else Android's list and the windows
        // known by their IDs ({@link #placeNow}).
        if (readsNothing(this)) lookSafely();
        else placeNow();
        syncOverlay();
        watchWindows();
    }

    /**
     * A fingerprint of the windows a return goes by: apps' windows (not Offer Filter's own), the split divider, and only
     * those system windows that are active or cover half of Dasher's window or more (the shade, a system dialog), never
     * one at its edge (another app's heads-up bar, a volume panel), whose change alone must not cancel a return.
     */
    private long returnSignature(List<AccessibilityWindowInfo> listed) {
        Rect dasher = null;
        Rect bounds = new Rect();
        for (AccessibilityWindowInfo window : listed) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && window.isActive()) {
                window.getBoundsInScreen(bounds);
                dasher = bounds.isEmpty() ? display() : new Rect(bounds);
                break;
            }
        }
        long signature = 17;
        for (AccessibilityWindowInfo window : listed) {
            int type = window.getType();
            if (type == AccessibilityWindowInfo.TYPE_SYSTEM) {
                if (!window.isActive() && !coversHalf(window, dasher)) continue;
            } else if (type != AccessibilityWindowInfo.TYPE_APPLICATION
                    && type != AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) {
                continue;
            }
            if (isOwnWindow(window.getId())) continue;
            window.getBoundsInScreen(bounds);
            signature = signature * 31 + java.util.Objects.hash(type, window.getId(), window.getLayer(),
                    window.isActive(), bounds.left, bounds.top, bounds.right, bounds.bottom);
        }
        return signature;
    }

    /** Whether a system window covers {@link SplitWindows#SYSTEM_COVER_SHARE} of Dasher's window or more. */
    private static boolean coversHalf(AccessibilityWindowInfo window, Rect dasher) {
        if (dasher == null || dasher.isEmpty()) return true;
        Rect bounds = new Rect();
        window.getBoundsInScreen(bounds);
        if (!bounds.intersect(dasher)) return false;
        return (long) bounds.width() * bounds.height()
                >= (long) dasher.width() * dasher.height() * SplitWindows.SYSTEM_COVER_SHARE;
    }

    /** A look's Dasher: the active window, positively full screen, with no competing application or PiP window. */
    private boolean dasherFront(DasherPlace place) {
        if (!place.dasherActive || place.split || place.activeApp == null) return false;
        return fullScreenReturnWindow(place.windows, place.activeApp);
    }

    /**
     * Android's list alone (any thread, no app asked): Dasher's window, known by the IDs reads found, is the active
     * one, positively full screen and alone, with no PiP, keyboard or system window over it.
     */
    private boolean dasherFrontNow(List<AccessibilityWindowInfo> windows) {
        AccessibilityWindowInfo active = null;
        for (AccessibilityWindowInfo window : windows) {
            int type = window.getType();
            if (type == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) return false;
            if (type == AccessibilityWindowInfo.TYPE_SYSTEM && window.isActive()) return false;
            if (active == null && type == AccessibilityWindowInfo.TYPE_APPLICATION && window.isActive()) active = window;
        }
        if (active == null) return false;
        boolean known = realWindowId(active.getId()) ? dasherWindowIds.contains(active.getId())
                : active == lastReadableWindow;
        if (!known) return false;
        return fullScreenReturnWindow(windows, active);
    }

    /** Missing divider metadata or stale bounds must not authorize a launcher over another task's pane. */
    private boolean fullScreenReturnWindow(List<AccessibilityWindowInfo> windows, AccessibilityWindowInfo active) {
        for (AccessibilityWindowInfo window : windows) {
            if (window.isInPictureInPictureMode()) return false;
            if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && window != active) return false;
        }
        Rect bounds = new Rect();
        active.getBoundsInScreen(bounds);
        return !bounds.isEmpty() && fills(bounds, display()) && activeWindowUncovered(windows, active);
    }

    /**
     * After an unlock resumed the peek: when a return may go, once the touch watch has been up and seen the phone quiet
     * {@link Peek#QUIET_MS} (any touch meanwhile leaves Dasher up); {@link #NEVER} when it may go now, or the peek was
     * never held for the lock.
     */
    private long returnQuietAt(long now) {
        long resumed = peek.resumedAt();
        if (resumed == NEVER) return NEVER;
        if (watchState != WATCH_UP) return now + 100;
        long due = Math.max(resumed, elapsedOf(watchReadyAt)) + Peek.QUIET_MS;
        return now >= due ? NEVER : due;
    }

    /** The timing kept from the peek that just ended, for its "returned" line. */
    private String peekTimingAfter(long now) {
        String timing = lastPeekTiming;
        return timing == null ? "" : timing;
    }

    /**
     * The user's tap on the tab over Dasher (main thread): Offer Filter's own screen in front, its task as it was
     * (0.6.33, with split screen retired: the owner, 22 October 2026, "instead can we have an easy way to swap back to
     * the offerfilter app?"). Only at that tap; one line in the log.
     *
     * @return whether Android took it
     */
    private boolean ourScreenFromTab() {
        boolean opened = ourTaskToFront(true);
        DiagnosticLog.log(this, "tab", opened ? "tapped: " + AppName.NAME + "'s screen brought to the front"
                : "tapped: Android would not bring " + AppName.NAME + "'s screen to the front");
        return opened;
    }

    /**
     * Offer Filter's own task brought to the front, as it was; its launcher intent when Android lists none. A peek's
     * return starts that as no action of the user's ({@link Intent#FLAG_ACTIVITY_NO_USER_ACTION}); the tab's tap is one.
     */
    private boolean ourTaskToFront(boolean userTap) {
        try {
            ActivityManager activities = getSystemService(ActivityManager.class);
            if (activities != null) {
                for (ActivityManager.AppTask task : activities.getAppTasks()) {
                    ActivityManager.RecentTaskInfo info = task.getTaskInfo();
                    ComponentName base = info == null ? null : info.baseActivity;
                    if (base == null || LauncherAppearance.ourHome(this, base)) {
                        task.moveToFront();
                        return true;
                    }
                }
            }
        } catch (RuntimeException refused) {
            // Started as a launcher would, below.
        }
        Intent launch = DasherLaunch.launcher(this, getPackageName());
        if (launch == null) return false;
        return startHere(userTap ? launch : launch.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION));
    }

    /**
     * After going back, every {@link Peek#BACK_CHECK_EVERY_MS} for {@link Peek#BACK_CHECK_MS}: whether the app the user
     * was in is in front again (one look at Android's windows and the active window's app), said once by its kind.
     */
    private final Runnable peekBackCheck = new Runnable() {
        @Override public void run() {
            Peek.Front front = backCheckFront;
            if (stopped || front == null) return;
            long after = Peek.now() - backCheckFrom;
            try {
                if (backInFront(front)) {
                    Peek.log(OfferFilterService.this, "back in " + front.kind() + " after " + after + " ms");
                    forgetBackCheck();
                    return;
                }
            } catch (RuntimeException unreadable) {
                // Looked at again, or said below.
            }
            if (after >= Peek.BACK_CHECK_MS) {
                Peek.log(OfferFilterService.this, "returned, but another app is in front");
                forgetBackCheck();
                return;
            }
            scanner.postDelayed(this, Peek.BACK_CHECK_EVERY_MS);
        }
    };

    private void forgetBackCheck() {
        backCheckFront = null;
        peek.forgetFront();
    }

    /** Whether the active application window is the app a peek went back to. */
    private boolean backInFront(Peek.Front front) {
        List<AccessibilityWindowInfo> listed = windowSource.get();
        if (listed == null) return false;
        for (AccessibilityWindowInfo window : listed) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || !window.isActive()) continue;
            if (front.back == Peek.Back.OURS && isOwnWindow(window.getId())) return true;
            // The very window that was in front (Android never reuses a window's ID): its app, asked nothing.
            if (realWindowId(window.getId()) && window.getId() == front.windowId) return true;
            AccessibilityNodeInfo root = windowRoot(window, true);
            CharSequence name = root == null ? null : root.getPackageName();
            return name != null && front.pkg.contentEquals(name);
        }
        return false;
    }

    /**
     * The peek is over without going back: Dasher stays as it is. One line with its timing; nothing when none. Before
     * Dasher was opened it is no peek at all: the skip line says why and the offer is announced as usual (its card,
     * when one is due under the no-payless-card rule, rings once).
     *
     * @param outcome what it counts as ({@link Peek#end}): only a withdrawn offer, or Dasher never coming up, counts
     *     toward pausing Peek
     */
    private void peekOver(String line, Peek.Outcome outcome) {
        if (!peek.active()) return;
        if (peek.phase() == Peek.Phase.ARMING) {
            String why = line.replaceFirst("^(ended|left Dasher up) because ", "");
            abandonArming(peek.request(), why);
            return;
        }
        flushPeekLines();
        Peek.log(this, line + peek.timing(Peek.now()));
        finishPeek(outcome, false);
    }

    /**
     * Ends the peek: the watch and its timers go, what it cost Dasher is logged, and Peek pauses itself for a while
     * when withdrawn offers or launches Dasher never came up for keep coming in a row ({@link Peek#end}).
     */
    private void finishPeek(Peek.Outcome outcome, boolean wentBack) {
        flushPeekLines();
        long now = Peek.now();
        peekReturning = false;
        lastPeekTiming = peek.timing(now);
        boolean opened = peek.active() && peek.phase() != Peek.Phase.ARMING;
        if (opened) {
            Peek.log(this, "cost: " + peekReads + " reads, " + peekNodes + " nodes, " + peekFetches
                    + " remote fetches ≥2 ms, slowest " + peekSlowest + " ms, " + (dasherEvents.get() - peekEventsAtOpen)
                    + " Dasher events");
        }
        // Left up over Dasher while the user was in a navigation app: the Back to map chip waits for the offer to show
        // (unless the peek read it) and end (memory only; never while the phone is locked, the screen off or a call
        // under way).
        Peek.Front leftFrom = opened && !wentBack && outcome != Peek.Outcome.OPEN_FAILED && peek.upAt() != NEVER
                ? peek.front() : null;
        boolean offerShown = peek.factsRead();
        String pause = peek.end(outcome, wentBack, now, Dashing.currentStart(this));
        if (!wentBack) peek.forgetFront();
        if (leftFrom != null && leftFrom.navigation() && phoneRefusal() == null) {
            armBackToMap(leftFrom, true, offerShown, "a peek left Dasher up");
        }
        peekBeganAt = Long.MAX_VALUE;
        postCheckAfter = NEVER;
        scanner.removeCallbacks(peekTick);
        syncAutomation();
        if (pause != null) pausePeek(pause, false);
    }

    /**
     * The screen turned off or the phone locked: an opened peek is held (memory only) for {@link Peek#RESUME_MS},
     * nothing of it running meanwhile (its touch watch and timers go); an unlock in time resumes it
     * ({@link #resumeAfterUnlock}). One still arming is no peek: its post is kept for the unlock instead. A return
     * already queued for the main thread decides there, and holds the peek from there.
     */
    private void peekSuspend() {
        if (!peek.active() || peek.suspended() || peekReturning) return;
        if (peek.phase() == Peek.Phase.ARMING) {
            Peek.Request request = peek.request();
            String why = phoneRefusal();
            abandonArming(request, why != null ? why : SCREEN_OFF_REFUSAL);
            if (request != null) keepForUnlock(request);
            return;
        }
        long now = Peek.now();
        heldClicks = dasherClicks.get();
        heldUptime = SystemClock.uptimeMillis();
        peek.suspend(now);
        Peek.log(this, "held for the unlock: the screen went off or the phone locked (kept "
                + Peek.RESUME_MS / 1000 + " s)" + peek.timing(now));
        syncAutomation();
        schedulePeekTick();
    }

    /**
     * Scanner thread, as the phone is unlocked (Android's word that the user is present, the screen on with no
     * keyguard, or a read finding the phone unlocked): a peek held for the lock resumes ({@link #resumeAfterUnlock});
     * else the latest fresh post refused only for the lock is looked at again, its notification still posted (that very
     * post, or Dasher's update of the same offer, never another post on its key), at most {@link Peek#UNLOCK_POST_MS}
     * after it was posted, and only when the user did not open
     * Dasher themselves since it was kept (one of our cards, Dasher's own window). Every other refusal applies to it as
     * to any post, and it counts toward the gap and the cap; the quiet starts after the unlock. Android's word that
     * the user is present can come while the keyguard still says locked: the unlock is looked at again then, every
     * {@link #UNLOCK_RETRY_MS} for {@link #UNLOCK_RETRY_WINDOW_MS}. A post kept for an app in front (the shade or
     * another system surface was in front) is looked at the same way, right after the read that finds an app in front,
     * its post no older than it could have been when it was kept ({@link Peek#POST_AGE_MS} for a fresh post).
     *
     * @param read whether a held peek reads at once as it resumes (not when a read follows anyway)
     * @param userPresent whether this is Android's word that the user is present
     */
    private void unlocked(boolean read, boolean userPresent) {
        if (stopped || scannerFaulted) return;
        if (!phoneReadable()) {
            if (userPresent && (lockedPost != null || peek.suspended()) && unlockRetryUntil == NEVER) {
                unlockRetryUntil = SystemClock.uptimeMillis() + UNLOCK_RETRY_WINDOW_MS;
                scanner.postDelayed(unlockRetry, UNLOCK_RETRY_MS);
            }
            return;
        }
        if (!Consent.accepted(this)) return;
        unlockRetryUntil = NEVER;
        scanner.removeCallbacks(unlockRetry);
        heldPhoneBack(SystemClock.uptimeMillis());
        if (peek.suspended() && resumeAfterUnlock(read)) {
            lockedPost = null;
            return;
        }
        Peek.Request kept = lockedPost;
        lockedPost = null;
        if (kept == null) return;
        long maxAge = lockedPostMaxAge;
        String when = lockedPostForFront ? IN_FRONT_AGAIN : "unlocked";
        if (cardTapAt != NEVER && cardTapAt >= lockedPostKeptAt) {
            Peek.log(this, cardBeforeLookAgain(lockedPostForFront));
            return;
        }
        if (dasherWindowEvents.get() != lockedPostDasherWindows) {
            Peek.log(this, when + ": you are opening Dasher; not checked");
            return;
        }
        // As old as it was when kept, plus the time since on Peek's clock (which runs in deep sleep and never jumps),
        // or older when the wall clock says so.
        long age = Math.max(System.currentTimeMillis() - kept.postTime,
                lockedPostAgeWhenKept + Math.max(0, Peek.now() - lockedPostKeptAt));
        // Dasher's update of the same offer is that offer still posted; another post on its key replaced it.
        OfferNotificationService.Posted posted = OfferNotificationService.postStillUp(kept);
        if (posted == OfferNotificationService.Posted.REPLACED) {
            Peek.log(this, when + ": offer notification replaced since; left to Dasher's notification");
            return;
        }
        if (posted == OfferNotificationService.Posted.UNKNOWN) {
            Peek.log(this, when + ": offer notification not known; left as it is");
            return;
        }
        if (posted != OfferNotificationService.Posted.POSTED) {
            Peek.log(this, when + " too late: offer notification gone");
            return;
        }
        if (age > maxAge) {
            Peek.log(this, when + " too late: " + Peek.seconds(age) + " after the post");
            return;
        }
        Peek.log(this, when + " in time: checking it (" + Peek.seconds(Math.max(0, age)) + " after the post)");
        startPeek(kept, true, maxAge);
    }

    /** How the lines of a post kept for an app in front begin, as "unlocked" begins those of one kept for the lock. */
    private static final String IN_FRONT_AGAIN = "an app in front again";

    /**
     * The user tapped one of our cards (on the lock screen or in the shade, say) after a post was kept for the unlock
     * or for an app in front.
     */
    private static String cardBeforeLookAgain(boolean forFront) {
        return (forFront ? IN_FRONT_AGAIN : "unlocked") + ": you opened Dasher from an offer's card; not checked";
    }

    /**
     * A read found the phone unlocked with a post still kept for the unlock, or an app in front with one kept for an
     * app in front: it is looked at after that read.
     */
    private final Runnable unlockedByRead = () -> unlocked(true, false);

    /**
     * A peek held for the lock, the phone unlocked: within {@link Peek#RESUME_MS}, with the notice, Peek and
     * auto-decline on and the phone free (no call, microphone, camera, pinning, split setup or install), it resumes,
     * the locked time not counted. The touch watch comes up again, and a fresh read decides as before: the offer still
     * up is handled as any; the peeked offer's own decline already complete goes back, once the watch has seen the
     * phone quiet, and anything of the user's leaves Dasher up. Else it ends, Dasher as it is.
     *
     * @param read whether to read now (not when this is a read already under way)
     * @return whether it resumed
     */
    private boolean resumeAfterUnlock(boolean read) {
        if (!peek.suspended()) return false;
        // A click of the user's on Dasher since it was held came after the unlock (none reaches Dasher behind the
        // keyguard), perhaps the very event whose read resumes it now: never a resume over it, and no card either (the
        // user is in Dasher).
        if (dasherClicks.get() != heldClicks) {
            peekOver("left Dasher up because you tapped Dasher at the unlock", Peek.Outcome.INTERRUPTED);
            return false;
        }
        long now = Peek.now();
        String why = null;
        if (now - peek.suspendedAt() >= Peek.RESUME_MS) why = "not unlocked within " + Peek.RESUME_MS / 1000 + " s";
        else if (!Consent.accepted(this)) why = "the notice isn't accepted yet";
        else if (!FilterStore.peek(this)) why = "Peek was turned off";
        else if (pausedNow()) why = "auto-decline was paused";
        if (why == null) why = phoneRefusal();
        if (why == null) why = deviceRefusal();
        if (why == null && Updater.installing(this)) why = "an update is installing";
        // A touch while Dasher opened, before the lock, not judged yet (Dasher was not seen up): never forgiven.
        if (why == null && peek.phase() == Peek.Phase.OPENING && peekActions.get() != peek.actions()) {
            why = "you touched the screen as Dasher opened";
        }
        if (why != null) {
            endHeld("ended at the unlock: " + why);
            return false;
        }
        peek.resume(now);
        // Nothing of the user's could be seen while locked (the watch was down): what they do is counted from now, and
        // so is a click Dasher reports later with its own time after the hold began (none reaches Dasher behind the
        // keyguard: it came after the unlock).
        peek.rebase(peekActions.get());
        peekBeganAt = heldUptime != NEVER ? heldUptime : SystemClock.uptimeMillis();
        postCheckAfter = NEVER;
        syncAutomation();
        // A click counted after the look above but before the peek was watched again: Dasher stays up for it too. Any
        // later one is the watch's (a click of the user's during a peek).
        if (dasherClicks.get() != heldClicks) {
            peekOver("left Dasher up because you tapped Dasher at the unlock", Peek.Outcome.INTERRUPTED);
            return false;
        }
        Peek.log(this, "resumed after unlock");
        schedulePeekTick();
        if (read) {
            if (checkOffer("peek: resumed after unlock", SystemClock.uptimeMillis(), MAX_SCAN_NODES)) {
                scheduleRecheck();
            }
            watchWindows();
        }
        return true;
    }

    /**
     * A peek held for the unlock ends (not unlocked in time, or something at the unlock refused it): Dasher stays as
     * it is. One that never saw Dasher come up announces the offer as a launch Dasher never came up for does (its card,
     * when one is due under the no-payless-card rule, rings once).
     */
    private void endHeld(String line) {
        Peek.Request request = peek.request();
        boolean neverUp = peek.phase() == Peek.Phase.OPENING;
        peekOver(line, Peek.Outcome.INTERRUPTED);
        if (neverUp && request != null) OfferNotificationService.peekNotTaken(request.alertTag);
    }

    private boolean startHere(Intent intent) {
        if (intent == null) return false;
        try {
            peekStarter.accept(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException refused) {
            return false;
        }
    }

    private boolean globalActionHere(int action) {
        try {
            return performGlobalAction(action);
        } catch (RuntimeException refused) {
            return false;
        }
    }

    // ---- Reading (scanner thread) ----

    /**
     * @param maxNodes how many nodes of the window Dasher can be read in are read at most; below
     *     {@link #MAX_SCAN_NODES} (a poll for Dasher's question), a window with more is left unread, not judged
     * @return true when another check should follow shortly
     */
    private boolean checkOffer(String trigger, long eventAt, int maxNodes) {
        acceptanceObservationEligible = false;
        scanner.removeCallbacks(acceptanceObservation);
        if (scannerFaulted) return false;
        if (!phoneReadable()) { suspendScreenReading(); return false; }
        // A guarded return is already queued on main; no new read/tap may cross that boundary.
        if (peekReturning) return false;
        // Every read starts here (a notification's, a rules change's, a recheck's): none before the notice is accepted.
        if (!Consent.accepted(this)) { stopWaitEstimate(); cancelAutoAccept(true, "notice_required"); return false; }
        restoreRestartState();
        // No rule set: nothing of Dasher's is read, not one node, until one is. Paused with a rule, it is read and
        // scored, and nothing is tapped (0.6.35).
        if (readsNothing(this)) {
            notReading(SystemClock.uptimeMillis(), true);
            return false;
        }
        readingAgain();
        long started = SystemClock.uptimeMillis();
        readBeganAt = started;
        long overlayAtStart = overlayTransition.get();
        long startedNanos = System.nanoTime();
        currentReadStartedAt = started;
        boolean hotAtStart = hot(started);
        scanNodes = 0;
        scanWindows = 0;
        remoteFetches = 0;
        readWindowsNanos = 0;
        readRootNanos = 0;
        readTraversalNanos = 0;
        lastReadEvents = dasherEvents.get();
        readClicks = dasherClicks.get();
        readOfferChecks = offerChecks.get();
        readWindowChanges = windowChanges.get();
        readTrigger = trigger;
        readWaitedMs = Math.max(0, started - eventAt);
        readCap = maxNodes;
        DasherScene before = scene;
        waitReadOffer = null;
        waitReadExcluded = false;
        waitReadNewInstance = false;
        sceneLabels = null;
        readGear = null;
        readSkipped = false;
        readShowsQuestion = false;
        questionDrawing = false;
        readFigures = false;
        readTooBig = false;
        questionLookIncomplete = false;
        otherWindowsListed = 0;
        otherWindowsRead = 0;
        startReadAccounting();
        declineWaitReached = false;
        // The bar's tint is this read's verdict alone (a skipped read keeps the last): a new offer's first frames are
        // never tinted with the one before.
        OfferRule.Result verdictBefore = offerVerdict;
        int scoreBefore = offerScore;
        boolean decliningBefore = offerDeclining;
        offerVerdict = null;
        offerScore = -1;
        offerDeclining = false;
        // Whether this read went through Dasher's own screen whole and judged it (not skipped, cut short, too big or
        // failed): from then on what is up there is known (for Autopilot's bar, dasherScreenKnown).
        boolean judged = false;
        try {
            boolean more = checkReadableOffer();
            if (readSkipped) {
                offerVerdict = verdictBefore;
                offerScore = scoreBefore;
                offerDeclining = decliningBefore;
            }
            judged = !readSkipped && sceneLabels != null;
            return more;
        } catch (RuntimeException error) {
            acceptanceObservationEligible = false;
            // A failed read cannot keep an earlier empty screen's authority to return from Peek.
            if (peek.active()) peek.screen(false, Peek.now());
            cancelAutoAccept(true, "read_failed");
            endAuthority("screen read failed: " + error.getClass().getSimpleName(), true);
            DiagnosticLog.log(this, "accessibility",
                    "scan rejected; no further action: " + error.getClass().getSimpleName());
            DashSummary.error(this, "scan", error);
            status("Screen read failed. No automatic action until a new readable screen.");
            return false;
        } finally {
            lastScanEndAt = SystemClock.uptimeMillis();
            readEvidence = schedulingEvidence();
            if (judged) {
                dasherScreenKnown = true;
                judgedReadAt = started;
                // Dasher's Ratings page, as numbers, for Reach Platinum (0.6.60); any other screen returns at once.
                AutopilotRuntime.screenRead(this, sceneLabels);
            }
            // The read's decision and tap are done: Peek's lines of it now.
            flushPeekLines();
            if (readEvidence && readWaitedMs > 0 && lastReadDurationMs > 0) {
                DiagnosticLog.log(this, "scan", "offer read waited " + ReadLoad.ms(readWaitedMs) + " behind a "
                        + lastCompletedTrigger + " read of " + ReadLoad.ms(lastReadDurationMs));
            }
            lastReadDurationMs = lastScanEndAt - started;
            lastCompletedTrigger = trigger;
            declineState.readDuration(lastReadDurationMs);
            episode.readDuration(lastReadDurationMs);
            if (peek.active() && peek.phase() != Peek.Phase.ARMING && !peek.suspended()) {
                // What the peek costs Dasher's UI thread, for its "[peek] cost" line.
                peekReads++;
                peekNodes += scanNodes;
                peekFetches += remoteFetches;
                peekSlowest = Math.max(peekSlowest, lastReadDurationMs);
            }
            // After the read's decision and tap: what the tab and guide make of the screen, and the slow-read line.
            scene = sceneOfRead(before);
            if (scene != DasherScene.OFFER && scene != DasherScene.ROUTE) LabelMemo.clearAll();
            noteDashOnScreen();
            noteLaunchRead(started);
            noteBackToMapRead();
            noteResized();
            noteCardOpenRead();
            noteOnScreenRead();
            noteGearRead();
            noteLaterVisibleRead();
            syncWaitRead();
            // Shown again only by a read begun after the last window change, and after the user's last tap on Dasher
            // settled (that tap may have taken them to another app).
            if (sceneLabels != null && !readSkipped && overlayTransition.get() == overlayAtStart
                    && started >= userTapSettleAt) {
                if (overlayApprovedTransition != overlayAtStart) overlayGiven = null;
                overlayApprovedTransition = overlayAtStart;
            }
            if (!quietTakenOver && readEvidence) offerSeenAt = lastScanEndAt;
            // A decline's wait whose offer is gone (a whole read with no sign of one): its touch watch goes, and the
            // same offer back again goes on from where its wait was.
            if (declineWaitWatched && judged && !readEvidence && !declineWaitReached) endDeclineWait(false);
            syncAutomation();
            syncOverlay();
            scheduleAcceptanceObservation();
            noteSlowScan((System.nanoTime() - startedNanos) / 1_000_000L, trigger, started - eventAt,
                    hotAtStart || busy(lastScanEndAt));
            afterRead(started, lastScanEndAt);
        }
    }

    // ---- Read budget, map subtrees and the paused safe mode (scanner thread) ----

    /** A read begins: what it will learn for the budget, and how its known Dasher window's root is asked for. */
    private void startReadAccounting() {
        readPrimary = null;
        readContent = false;
        readCut = false;
        readSlowestFetchMs = 0;
        readMaps = 0;
        readMapChildren = 0;
        // An offer's read asks for Dasher's nodes with its root, all at once, as always; a routine one (after a read
        // that showed nothing of an offer, or of an unchanged decided offer) lets Dasher's UI thread break off.
        rootPrefetch = routineRead ? ROOT_ROUTINE : ROOT_FOR_OFFER;
    }

    /**
     * Whether this read showed a sign of an offer for scheduling the next one: {@link #offerEvidence}, less the figures
     * a screen explains itself ({@link #explainedFigures}). An offer's controls, a question about declining or a new
     * offer's headline always are one.
     */
    private boolean schedulingEvidence() {
        if (!offerOnScreen && !offerEvidence) return false;
        Scan primary = readPrimary;
        if (primary == null || offerOnScreen) return true;
        return !explainedFigures(primary);
    }

    /**
     * Whether the figures a read found are the screen's own, for scheduling only (decisions and outcomes go by
     * {@link #offerEvidence} as always): a screen Dasher's own words name ({@link #namedScreen}) that shows no offer
     * control or label, no new offer's headline, no question about declining and no countdown, and among whose figures
     * are no stops, no items and no "+$" bound. Its one amount (the dash's earnings, "This dash $0.00"; a pickup's "$9.30
     * this offer"; a dash's "Total earned"), and its time and distance (a route's, navigation's, the wait for offers'),
     * are then its own. Such a screen gets the quiet gap instead of a read at every change; an offer drawn on it shows
     * controls, a countdown or stops within that gap.
     */
    private static boolean explainedFigures(Scan scan) {
        if (scan.accept != null || scan.decline != null || scan.acceptLabel || scan.declineLabel) return false;
        List<String> labels = withParts(scan);
        if (DasherScene.showsNewOffer(labels) || DeclineConfirmation.isSurface(scan.text)
                || OfferEvidence.secondsLeft(scan.text) >= 0 || !namedScreen(labels)) {
            return false;
        }
        OfferSnapshot facts = OfferParser.parse(scan.text, scan.metricParts);
        return facts.stops == null && facts.payAtMostCents == null
                && !AcceptedOfferTracker.itemOfferEvidence(facts, labels);
    }

    /**
     * A screen Dasher's own words name: the wait for offers or the dash's own screen and its summary, the End-dash
     * question, the dash's end or Dasher's home, a delivery, pickup or route, or turn-by-turn navigation.
     */
    private static boolean namedScreen(List<String> labels) {
        return DasherScene.showsWaiting(labels) || DasherScene.showsDashSummary(labels)
                || DasherScene.showsEndDashQuestion(labels) || OfferEvidence.isDashOver(labels)
                || OfferEvidence.isPreDashHome(labels) || DasherScene.showsRoute(labels)
                || AcceptedOfferTracker.isDeliveryScreen(labels) || DasherScene.showsNavigation(labels);
    }

    /**
     * A screen too big to read in full (more nodes or labels than a read takes). No offer on it can be judged. It is a
     * possible offer when the part read shows a sign of one (less figures the screen explains itself): its changes are
     * then read at once, as always. Otherwise its changes are read on the read budget. Either way the tab over it is
     * the slim peek that takes no touches and the guide stays off ({@link #sceneOfRead}), and a peek neither goes back
     * over it for want of an offer nor counts it as a peek that found none ({@link Peek#offerSign}), nor sends Dasher's
     * own notification tap over it ({@link Peek#unreadOffer}, {@link #readTooBig}); it ends at its own deadline as
     * always.
     */
    private boolean tooBigToRead(Scan scan) {
        readCut = true;
        readTooBig = true;
        cancelAutoAccept(true, "read_incomplete");
        declineError.notBlank();
        declinedOfferShowing = false;
        OfferSnapshot part = OfferParser.parse(scan.text, scan.metricParts);
        boolean sign = scan.accept != null || scan.decline != null || scan.acceptLabel || scan.declineLabel
                || DeclineConfirmation.isSurface(scan.text) || DasherScene.showsNewOffer(scan.text)
                || (AcceptedOfferTracker.offerFacts(part, scan.text) && !explainedFigures(scan));
        offerOnScreen = sign;
        offerEvidence = sign;
        // Perhaps an offer, in the part not read: a peek does not go back over it for want of one, nor sends Dasher's
        // own tap over it.
        peek.offerSign();
        peek.unreadOffer();
        status(sign ? "Offer screen exceeded safe read limits; no automatic action."
                : "Dasher's screen is too big to read in full; no automatic action.");
        return false;
    }

    /**
     * After every read: the read budget learns what it cost and whether it showed anything of an offer, the watchdog
     * how long Dasher's slowest answer took, and the minute's load line counts it.
     */
    private void afterRead(long started, long ended) {
        rootPrefetch = ROOT_IDENTITY;
        Scan primary = readPrimary;
        boolean routeStored = ActiveRouteStore.load(this) != null;
        if (primary != null) {
            List<String> labels = withParts(primary);
            deliveryCalm = routeStored || DasherScene.showsRoute(labels) || AcceptedOfferTracker.isDeliveryScreen(labels)
                    || DasherScene.showsNavigation(labels);
        } else if (routeStored) {
            deliveryCalm = true;
        }
        if (readEvidence) {
            budget.evidence();
        } else {
            budget.factFree(started, ended);
        }
        if (!readContent) return;
        contentReads++;
        load.read(!readEvidence, scanNodes, ended - started, readCut, readMaps, !routineRead);
        long median = budget.fetched(readSlowestFetchMs, !readEvidence, ended);
        if (median >= 0) yielded(median, ended);
        noteMapSkip();
        scheduleLoadTick();
    }

    /**
     * Dasher answers slowly with nothing of an offer up: the reads the budget holds back pause ({@link ReadBudget}); one
     * line a minute.
     */
    private void yielded(long median, long now) {
        load.yielded();
        if (yieldLoggedAt != NEVER && now - yieldLoggedAt < ReadLoad.EVERY_MS) return;
        yieldLoggedAt = now;
        DiagnosticLog.log(this, "screen", "yielding to Dasher: median fetch " + ReadLoad.ms(median));
    }

    /** Once per kind of screen: a map's subtree was counted and left unread (fixed words and a count only). */
    private void noteMapSkip() {
        Scan primary = readPrimary;
        if (readMaps == 0 || primary == null) return;
        List<String> labels = withParts(primary);
        String kind = readEvidence ? "offer" : DasherScene.showsNavigation(labels) ? "navigation"
                : ActiveRouteStore.load(this) != null || DasherScene.showsRoute(labels)
                        || AcceptedOfferTracker.isDeliveryScreen(labels) ? "delivery"
                : DasherScene.showsWaiting(labels) ? "waiting" : "unrecognised";
        if (!mapsLogged.add(kind)) return;
        DiagnosticLog.log(this, "screen", "map subtree skipped (" + readMapChildren + " children) on Dasher's " + kind
                + " screen");
    }

    private void scheduleLoadTick() {
        if (loadTickPending || stopped) return;
        loadTickPending = true;
        scanner.postDelayed(loadTick, ReadLoad.EVERY_MS);
    }

    /** Once a minute while Dasher is read: what reading it cost, in counts and milliseconds only. */
    private void logReadLoad() {
        loadTickPending = false;
        if (stopped || !load.any()) return;
        lastLoadLine = load.take(budget.median());
        DiagnosticLog.log(this, "screen", lastLoadLine);
    }

    /**
     * Paused: auto-decline off, or no rule set (the homepage calls both paused). Nothing is tapped then: no Decline, no
     * question, no gear, no Accept, no peek. With a rule set, Dasher is still read and each offer scored and shown
     * beside the tab (0.6.35, the owner: "we still show what we would recommend and it's score even if the user
     * toggles off actual decline").
     */
    private boolean pausedNow() {
        FilterSettings settings = FilterStore.load(this);
        return !settings.enabled || !settings.hasAnyRule();
    }

    /**
     * Any thread, by the rules as saved: no rule set, so nothing judges an offer and nothing of Dasher's is read.
     * Before 0.6.35 a pause (auto-decline off) read nothing either (the owner, 6 October 2026: "Read nothing").
     */
    static boolean readsNothing(Context context) {
        FilterSettings rules = FilterStore.load(context);
        // With Learn on, an offer you accept sets your minimums, so offers are read (nothing tapped: no rule means
        // paused) even before any is set (0.6.57, the owner: "when I accept an order it should raise my mins to that if
        // I have no mins set, right?").
        return !rules.hasAnyRule() && !rules.acceptanceLearning;
    }

    /**
     * No rule set: nothing of Dasher's is read, not one node and not even a root, until a rule is. Only Android's list
     * of windows is looked at ({@link #passiveLook}), so the tab still follows Dasher and the notification path still
     * knows whether Dasher is on screen. Once Dasher changed its screen unread, an offer may be up unseen: the tab is
     * the slim peek that takes no touches ({@link DasherScene#OFFER}), and the guide stays off. What was under way
     * ends; the decision history then records nothing read from Dasher's screen.
     *
     * @param look whether to look at the windows now (a window change, or a read was asked for)
     */
    private void notReading(long now, boolean look) {
        if (!passive) {
            passive = true;
            FilterSettings settings = FilterStore.load(this);
            if (rulesEnabled == null || rulesEnabled != settings.enabled) {
                DiagnosticLog.log(this, "rules", "auto-decline " + (settings.enabled ? "resumed" : "paused")
                        + " (settings)");
                rulesEnabled = settings.enabled;
            }
            DiagnosticLog.log(this, "screen", "not reading Dasher: no rule is set");
            endAuthority("no rule is set", true);
            cancelAutoAccept(true, "offer_or_phone_ineligible");
            stopWaitEstimate();
            episode.end();
            endConfirmationPoll(now);
            heldConfirmation = null;
            acceptedTracker.reset();
            scanner.removeCallbacks(aftermathTick);
            scanner.removeCallbacks(acceptanceObservation);
            acceptanceObservationEligible = false;
            scanner.removeCallbacks(recheck);
            recheckPending = false;
            scanner.removeCallbacks(quietScan);
            quietScanPending = false;
            scanner.removeCallbacks(confirmRetry);
            confirmRetryPending = false;
            scanner.removeCallbacks(declineRetry);
            scanner.removeCallbacks(episodeCheck);
            scanner.removeCallbacks(lateClicksRun);
            lateClicksPending = false;
            lateClicks.clear();
            offerOnScreen = false;
            // The offer the last read showed (decided at the bar it was shown under) may still be up when reading
            // resumes, and nothing read says otherwise meanwhile: Autopilot's bar waits for the first read after it.
            if (readEvidence) dasherScreenKnown = false;
            offerEvidence = false;
            readEvidence = false;
            quietTakenOver = false;
            quietDecided = false;
            decidedKey = "";
            waitingKey = "";
            readCut = false;
            declinedOfferShowing = false;
            readIdentity = null;
            offerAcceptTarget = null;
            offerDeclineTarget = null;
            // Nothing read decides the slim bar's tint while nothing is read, and the Back to map chip (which opens a
            // map only on a fresh read of Dasher's wait for offers) goes. A peek goes too: nothing of it could be read.
            // One whose Dasher never came up announces the offer as a launch Dasher never came up for does (one still
            // arming, as a peek not taken).
            offerVerdict = null;
            offerScore = -1;
            offerDeclining = false;
            forgetBackToMap("no rule is set");
            Peek.Request opening = peek.active() && peek.phase() == Peek.Phase.OPENING ? peek.request() : null;
            peekOver("left Dasher up because auto-decline was paused", Peek.Outcome.INTERRUPTED);
            if (opening != null) OfferNotificationService.peekNotTaken(opening.alertTag);
            // What the last read made of the screen stands until the next event (set before the events are compared
            // below, so an event the main thread notes meanwhile is caught there or by the main thread).
            pausedSceneStands = true;
            syncAutomation();
        }
        // Once an event came since the last read began (Dasher changed its screen unread, or Android's list of windows
        // changed), an offer may be up unseen: the tab is the slim peek that takes no touches, and no guide. An event
        // the main thread took for a read just as the pause began is caught here.
        if (dasherEvents.get() != lastReadEvents) pausedSceneStands = false;
        if (!pausedSceneStands) scene = DasherScene.OFFER;
        syncOverlay();
        status("No rule set: " + AppName.NAME + " is not reading Dasher");
        if (look) passiveLook(now);
        watchWindows();
    }

    /** A rule set again: Dasher is read again, its budget and slowness judged afresh. */
    private void readingAgain() {
        if (!passive) return;
        passive = false;
        pausedSceneStands = false;
        readEvidence = false;
        budget.fresh();
        DiagnosticLog.log(this, "screen", "reading Dasher again");
    }

    /**
     * No rule set: where Dasher is, from Android's list of windows alone ({@link #knownLook}). Nothing of Dasher's is
     * read:
     * once Dasher changed its screen (or its windows) since the last read, the tab over it is placed as over a possible
     * offer ({@link DasherScene#OFFER}): the slim peek that takes no touches, and no guide. That peek may be placed after
     * a window change without a read; a tab that takes touches never is (with no event since the last read, no window
     * changed either).
     */
    private void passiveLook(long now) {
        knownLook(now, true, null);
        if (dasherEvents.get() != lastReadEvents) pausedSceneStands = false;
        if (!pausedSceneStands) scene = DasherScene.OFFER;
        // Not before the user's last tap on Dasher settled: it may have taken them to another app (Navigate's map).
        if (now >= userTapSettleAt) overlayApprovedTransition = overlayTransition.get();
        syncWaitHeartbeat();
        syncOverlay();
    }

    /**
     * Where Dasher is, from Android's list of windows alone and the IDs of the windows already known: Dasher's (its own
     * events and earlier reads named them), Offer Filter's and other apps'. Nothing of Dasher's is asked, not even its
     * root; a window none named yet is asked once whose it is, by its root alone (then known by its ID), and a window
     * Android gave no ID (a stand-in in tests) is Dasher's only as the window last found. Publishes what it found as
     * {@link #look} does (where Dasher is, a sighting beside, the window field, why its half is left unread); the scene
     * stays as the last read made it.
     *
     * @param decideAlone whether to decide even when Android lists no active application window, or would not give an
     *     unknown window's root (paused: not even then is Dasher asked); otherwise that is left to a full look
     * @param stop asked before each step, as by {@link #see}; null when nothing stops it
     * @return false when it left the look to {@link #look}, or {@code stop} stopped it, having published nothing
     */
    private boolean knownLook(long now, boolean decideAlone, BooleanSupplier stop) {
        List<AccessibilityWindowInfo> given;
        try {
            given = windowSource.get();
        } catch (RuntimeException unavailable) {
            given = null;
        }
        if (given == null) given = Collections.emptyList();
        // Taken once, a window at a time, so Dasher's next event stops it at its next step (a phone may be slow to
        // say): what follows only goes over this copy.
        List<AccessibilityWindowInfo> listed = new ArrayList<>(given.size());
        for (int i = 0, n = given.size(); i < n; i++) {
            if (stop != null && stop.getAsBoolean()) return false;
            listed.add(given.get(i));
        }
        boolean split = false;
        boolean system = false;
        AccessibilityWindowInfo activeApp = null;
        for (AccessibilityWindowInfo window : listed) {
            int type = window.getType();
            if (type == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) split = true;
            if (window.isActive() && type == AccessibilityWindowInfo.TYPE_SYSTEM) system = true;
            if (activeApp == null && type == AccessibilityWindowInfo.TYPE_APPLICATION && window.isActive()) {
                activeApp = window;
            }
        }
        // No active application window listed: a full look asks for the active window's root instead.
        if (!system && activeApp == null && !decideAlone) return false;
        unidentified = false;
        lookedRoots.clear();
        if (stop != null && stop.getAsBoolean()) return false;
        AccessibilityWindowInfo dasher = null;
        boolean dasherActive = !system && activeApp != null && knownDasherWindow(activeApp);
        boolean dasherListed = dasherActive;
        String covered = system ? "a system surface is active" : null;
        if (dasherActive) {
            dasher = activeApp;
        } else if (!system && split && activeApp != null) {
            for (AccessibilityWindowInfo window : listed) {
                if (stop != null && stop.getAsBoolean()) return false;
                if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || window == activeApp
                        || !knownDasherWindow(window)) {
                    continue;
                }
                dasherListed = true;
                if (dasher == null || window.getLayer() > dasher.getLayer()) dasher = window;
            }
            if (dasher != null) covered = SplitWindows.covered(listed, dasher, activeApp);
            if (covered != null) dasher = null;
        }
        if (dasherActive && split) {
            // Dasher's half is the active one: whose the other half is (Offer Filter's own: no tab over Dasher), by its
            // ID, or asked once by its root alone. It matters to the tab only: one Android would not give never sends
            // the look to a full one (which would ask Dasher's root).
            boolean unidentifiedBefore = unidentified;
            for (AccessibilityWindowInfo window : listed) {
                if (stop != null && stop.getAsBoolean()) return false;
                if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && window != activeApp) {
                    knownDasherWindow(window);
                }
            }
            unidentified = unidentifiedBefore;
        }
        // A window whose root Android would not give is not known: a full look decides (it asks the active window).
        if (unidentified && !decideAlone) return false;
        if (stop != null && stop.getAsBoolean()) return false;
        lastLookAt = now;
        lastLookWindows = windowsSignature(listed);
        lastReturnSignature = returnSignature(listed);
        Rect area = null;
        if (dasher != null) {
            Rect bounds = new Rect();
            dasher.getBoundsInScreen(bounds);
            if (!bounds.isEmpty()) area = bounds;
        }
        boolean bounded = area != null;
        if (area == null && dasherActive) area = display();
        AccessibilityWindowInfo dasherWindow = dasher;
        AccessibilityWindowInfo dasherFront = dasherActive ? activeApp : null;
        java.util.function.Function<AccessibilityWindowInfo, SplitWindows.Owner> owner =
                window -> window == dasherWindow || window == dasherFront ? SplitWindows.Owner.DASHER
                        : lookedOwner(window);
        lastReadableWindow = dasher;
        // Split: whether the other half is Offer Filter's own (its mascot is there: no tab over Dasher's half).
        boolean oursBeside = false;
        if (split) {
            for (AccessibilityWindowInfo window : listed) {
                if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && window != dasher
                        && owner.apply(window) == SplitWindows.Owner.OURS) {
                    oursBeside = true;
                }
            }
        }
        Screen next = new Screen(true, dasher != null, area, split, bounded, oursBeside);
        if (!next.equals(screen)) screen = next;
        readWin = SplitWindows.field(listed, owner::apply, display());
        DashSummary.window(this, readWin);
        noteCover(covered == null ? "" : covered);
        if (!system && activeApp != null) {
            SplitWindows.Owner activeOwner = owner.apply(activeApp);
            noteBackToMapFront(dasherActive, split, activeOwner);
            noteEndDashFront(dasherActive, split, activeOwner);
        }
        knownPlace = new DasherPlace(listed, activeApp, split, dasherActive, dasher != null, split && dasherListed);
        return true;
    }

    /** What the last {@link #knownLook} that decided found (scanner thread). */
    private DasherPlace knownPlace;

    /**
     * A look outside a read where Dasher should be in front (a peek's return, Dasher's own notification tap, a card's
     * watch), as the window watch looks ({@link #lookAndPlace}): Android's list of windows and the windows known by
     * their IDs ({@link #knownLook}: Dasher's root is never asked, an unknown window's root alone once), a full look only
     * when Android lists no active application window or would not give an unknown one's root. Publishes what it found,
     * as any look; null when the windows could not be read.
     */
    private DasherPlace placeNow() {
        try {
            if (knownLook(SystemClock.uptimeMillis(), false, null)) return knownPlace;
            Look look = look();
            return look == null ? null : new DasherPlace(look.windows, look.activeApp, look.split, look.dasherActive,
                    look.dasherRoot != null, look.dasherBeside);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** Where a look outside a read found Dasher ({@link #placeNow}). */
    private static final class DasherPlace {
        final List<AccessibilityWindowInfo> windows;
        /** The active application window Android listed; null for none. */
        final AccessibilityWindowInfo activeApp;
        final boolean split;
        /** Dasher's window is the active one. */
        final boolean dasherActive;
        /** Dasher's window is in view to be read: the active one, or its half beside the active app, uncovered. */
        final boolean dasherShown;
        /** Split, with a window of Dasher's listed (in view or not). */
        final boolean dasherBeside;

        DasherPlace(List<AccessibilityWindowInfo> windows, AccessibilityWindowInfo activeApp, boolean split,
                    boolean dasherActive, boolean dasherShown, boolean dasherBeside) {
            this.windows = windows;
            this.activeApp = activeApp;
            this.split = split;
            this.dasherActive = dasherActive;
            this.dasherShown = dasherShown;
            this.dasherBeside = dasherBeside;
        }
    }

    /**
     * Whose a window {@link #knownLook} looked at is: by the root it asked for, for a window not known before (a window
     * Android gave no ID, a stand-in in tests, is known no other way), else by its ID ({@link #knownOwner}).
     */
    private SplitWindows.Owner lookedOwner(AccessibilityWindowInfo window) {
        AccessibilityNodeInfo root = lookedRoots.get(window);
        if (root == null) return knownOwner(window);
        if (isDasher(root)) return SplitWindows.Owner.DASHER;
        return getPackageName().contentEquals(nonNull(root.getPackageName())) ? SplitWindows.Owner.OURS
                : SplitWindows.Owner.OTHER;
    }

    /**
     * Whether a listed window is Dasher's: by its ID, as Dasher's events, reads or an earlier look named it. A window
     * none of them named yet is asked once whose it is (its root alone, nothing below it, never its content), then
     * known by its ID.
     */
    private boolean knownDasherWindow(AccessibilityWindowInfo window) {
        int id = window.getId();
        if (realWindowId(id)) {
            if (dasherWindowIds.contains(id)) return true;
            if (isOwnWindow(id) || otherWindows.contains(id)) return false;
        } else if (window == lastReadableWindow) {
            return true;
        }
        AccessibilityNodeInfo root = windowRoot(window, true);
        if (root == null) unidentified = true;
        else lookedRoots.put(window, root);
        return isDasher(root);
    }

    /** Whether the look under way ({@link #knownLook}) met a window whose root Android would not give. */
    private boolean unidentified;
    /** The roots the look under way ({@link #knownLook}) asked for, of windows not known before (scanner thread). */
    private final java.util.Map<AccessibilityWindowInfo, AccessibilityNodeInfo> lookedRoots =
            new java.util.IdentityHashMap<>();

    /** Display-only timing: failure cannot alter automation, capture extra words or delay its first tap. */
    private boolean waitCoverageEligible() {
        return !stopped && !scannerFaulted && Consent.accepted(this) && phoneReadable()
                && screen.dasherReadable && FilterStore.load(this).enabled && Dashing.on(this)
                && !Dashing.isPaused(this) && !inCall() && ActiveRouteStore.load(this) == null;
    }

    private void stopWaitEstimate() {
        try { QualifyingWaitStore.stop(this); }
        catch (RuntimeException unavailable) { /* Optional display-only estimate. */ }
    }

    private void syncWaitRead() {
        try {
            QualifyingWaitStore.screen(this, waitCoverageEligible() && !readSkipped, scene,
                    waitReadOffer, waitReadExcluded, waitReadNewInstance);
        } catch (RuntimeException unavailable) {
            // The estimate is optional. Never turn a timing/storage failure into an offer action or scanner fault.
        }
    }

    private void syncWaitHeartbeat() {
        try { QualifyingWaitStore.heartbeat(this, waitCoverageEligible()); }
        catch (RuntimeException unavailable) { /* Optional display-only estimate. */ }
    }

    /**
     * After a read (scanner thread), for the screen hold ({@link ScreenAwake}): whether it read a screen of the dash
     * whole: an offer (its Accept or Decline, its question, or Dasher's "New Delivery!" headline; figures alone may be an
     * earnings page), Dasher's wait for offers, or a pickup or delivery screen by its own words; never a stored route
     * alone, a screen too big to read, a skipped read, Dasher's home before a dash, the dash paused or its end. Such a
     * screen is a sign of the dash seen now ({@link Dashing#sawDash}).
     */
    private void noteDashOnScreen() {
        List<String> labels = sceneLabels;
        boolean dash = false;
        if (!readSkipped && labels != null) {
            boolean notOn = OfferEvidence.isDashOver(labels) || OfferEvidence.isPaused(labels)
                    || OfferEvidence.isPreDashHome(labels);
            dash = offerOnScreen || DasherScene.showsNewOffer(labels) || AcceptedOfferTracker.isDeliveryScreen(labels)
                    || DasherScene.showsRoute(labels) || (!notOn && DasherScene.showsWaiting(labels));
        }
        if (dash) Dashing.sawDash();
        if (dashOnScreen != dash) dashOnScreen = dash;
    }

    /**
     * What this read made of the screen. Any sign of an offer is an offer, and so is a screen too big to read in full
     * (an offer may be in the part not read). A skipped read knows nothing new: an offer seen before still counts as up,
     * anything else becomes unknown. After the read was handled, so an idle screen has already cleared the route it
     * ends.
     */
    private DasherScene sceneOfRead(DasherScene before) {
        if (offerOnScreen || offerEvidence || readCut) return DasherScene.OFFER;
        if (readSkipped) return before == DasherScene.OFFER ? DasherScene.OFFER : DasherScene.UNKNOWN;
        if (sceneLabels == null) return DasherScene.UNKNOWN;
        return DasherScene.of(sceneLabels, ActiveRouteStore.load(this) != null);
    }

    /**
     * One compact line for a slow read, with where its time went (listing the windows, fetching roots, walking the
     * nodes): what the phone really costs, for the next report. Every one while an offer or confirmation is (or was
     * just) up or a decline is under way; while nothing is up, once a minute at most.
     */
    private void noteSlowScan(long tookMs, String trigger, long waitedMs, boolean offerUp) {
        if (tookMs < SLOW_SCAN_MS) return;
        long now = SystemClock.uptimeMillis();
        if (!offerUp) {
            if (now - slowLoggedAt < SLOW_SCAN_LOG_EVERY_MS) return;
            slowLoggedAt = now;
        }
        DiagnosticLog.log(this, "scan", "slow read: " + ReadLoad.ms(tookMs) + ", " + scanNodes + " nodes, "
                + scanWindows + " windows, after " + trigger + " (waited " + ReadLoad.ms(Math.max(0, waitedMs))
                + "); windows " + ReadLoad.ms(readWindowsNanos / 1_000_000L) + ", root "
                + ReadLoad.ms(readRootNanos / 1_000_000L) + ", traversal " + ReadLoad.ms(readTraversalNanos / 1_000_000L)
                + ", the app's own " + ReadLoad.ms(Math.max(0, tookMs
                        - (readWindowsNanos + readRootNanos + readTraversalNanos) / 1_000_000L))
                + "; remote fetches " + remoteFetches + " (≥2 ms)" + (offerUp ? "; offer up" : ""));
    }

    /**
     * The touch watch runs exactly while a decline this service requested is in progress (from the Decline tap until
     * its confirmation closes, the offer is taken over, or the authority lapses) or a peek is under way. The silencer
     * runs within a decline, and only while the declined offer or its confirmation is what the screen shows.
     */
    private void syncAutomation() {
        if (silencer == null) return;
        long now = SystemClock.uptimeMillis();
        if (declineState.confirmationLapsed(now) && authorityEndReason.isEmpty()) {
            authorityEndReason = "offer countdown expired";
            confirmLog("authority ended: " + authorityEndReason);
            if (episode.questionWasSeen() && !episode.wasConfirmed() && declinedEntry != null) {
                DecisionLog.Entry expired = declinedLine(DecisionLog.Action.CONFIRMATION_NOT_TAPPED);
                onMain(() -> DecisionLog.record(this, expired));
            }
        }
        boolean declining = !stopped && declineUnderWay(now);
        OfferSnapshot under = declining ? declinedOffer : null;
        // Before the offer is published: the main thread's look at a click goes by both.
        declineBeganAt = declining ? firstTapAt : Long.MAX_VALUE;
        if (decliningOffer != under) decliningOffer = under;
        // For the main thread, which puts Dasher's events at the front of the scanner's queue while these hold.
        boolean busy = busy(now);
        if (busy) offerSeenAt = now;
        busyPublished = busy;
        hotUntil = offerSeenAt + HOT_MS;
        // A peek watches for the user's touches from its start to its end: any leaves Dasher up. One held for the
        // unlock watches nothing (nothing of it runs while locked): the watch comes up again as it resumes.
        boolean held = peek.suspended();
        boolean peeking = !stopped && peek.active() && !held && (!peekReturning || peekWatched);
        Peek.Phase phase = stopped || held ? Peek.Phase.NONE : peek.phase();
        if (peekPhase != phase) peekPhase = phase;
        if (peekWatched != peeking) peekWatched = peeking;
        boolean watch = declining || peeking || autoAcceptWatched || now < lateCompletionUntil || gearWatched
                || declineWaitWatched || messageSendWatched;
        int refusals = watchRefusals;
        if (refusals != watchRefusalsSeen) {
            // Android would not add the watch: it is not on, and is asked for again now while declining or peeking.
            watchRefusalsSeen = refusals;
            touchWatchOn = false;
        }
        if (watch != touchWatchOn) {
            touchWatchOn = watch;
            if (watch) watchAskedAt = now;
            // Ahead of whatever the main thread has queued (the history line, the tab): a touch from the decline tap
            // on must be noticed. Each run puts the watch as last asked, so the order of these runs does not matter.
            onMainFirst(syncWatch);
        }
        boolean quiet = declining && mayQuiet() && FilterStore.silenceWhileDeclining(this);
        // During a peek, a delivery or turn-by-turn navigation only Dasher's ring is turned down (the alarm stream):
        // the app the user was in, and spoken directions (Dasher's own or a map's), play on media.
        if (quiet) silencer.start(peeking || deliveryCalm, firstTapAt);
        else silencer.stop();
    }

    /**
     * Whether the declined offer's ring may be turned down: quiet only while that offer itself (or its confirmation)
     * is on screen, never over a next offer, even an unreadable one, and never after the service stopped. On the
     * scanner thread; the silencer asks again under its lock right before each stream goes down, so a next offer's
     * notification in between (handled on the main thread) leaves every stream up.
     */
    private boolean mayQuiet() {
        return !stopped && declinedOfferShowing && declineGeneration == OfferNotificationService.generation()
                && declineState.hasPendingConfirmation(SystemClock.uptimeMillis());
    }

    private boolean checkReadableOffer() {
        takeOverIfTouched();
        // A peek held for the lock, read with the phone unlocked: the unlock came (Android's word of it may come later,
        // or came while the keyguard still said locked), and this read is the fresh one it resumes from. A post kept
        // for the unlock is looked at right after this read; one kept for an app in front, after the read that finds
        // one (below).
        if (peek.suspended()) {
            resumeAfterUnlock(false);
        } else if (lockedPost != null && !lockedPostForFront) {
            scanner.removeCallbacks(unlockedByRead);
            scanner.postAtFrontOfQueue(unlockedByRead);
        }
        long now = SystemClock.uptimeMillis();
        // A notification from here on may be a newer offer: it revokes the confirmation of a decline tapped below.
        long generation = OfferNotificationService.generation();
        FilterSettings settings = FilterStore.load(this);
        minimumRulesChanged(settings, now);
        if (rulesEnabled == null || rulesEnabled != settings.enabled) {
            DiagnosticLog.log(this, "rules", "auto-decline " + (settings.enabled ? "resumed" : "paused") + " (settings)");
            rulesEnabled = settings.enabled;
        }
        if (!settings.enabled) endAuthority("auto-decline paused", true);
        offerOnScreen = false;
        offerEvidence = false;
        quietTakenOver = false;
        quietDecided = false;
        decidedBefore = decidedKey;
        decidedKey = "";
        waitingBefore = waitingKey;
        waitingKey = "";
        Look look = look();
        // A post kept for an app in front (the shade or another system surface was): looked at right after this read
        // once it finds one, as a post kept for the unlock is ({@link #unlocked}).
        if (lockedPost != null && lockedPostForFront && look.activeApp != null) {
            scanner.removeCallbacks(unlockedByRead);
            scanner.postAtFrontOfQueue(unlockedByRead);
        }
        if (consumeDeclineError()) return declineError.pending();
        if (!look.activeKnown) {
            if (peek.active()) {
                peek.screen(false, Peek.now());
                peekScreen = "unreadable";
            }
            cancelAutoAccept(true, "foreground_unknown");
            declineError.notBlank();
            readSkipped = true;
            // Dasher's question's own window, just opened, may give no root yet: a [confirm] line, which a full report
            // keeps (it drops the [scan] lines first).
            if (awaitingConfirmation(now)) noteLook("question not read: Android gave no root for the active window");
            return settings.enabled;
        }
        peekSaw(look, now);
        AccessibilityNodeInfo root = look.dasherRoot;
        if (root == null) {
            if (messageSend != null && !look.split) {
                AccessibilityNodeInfo imeDasher = dasherRootUnderIme(look);
                if (imeDasher != null) {
                    Scan imeScan = read(imeDasher, MAX_SCAN_NODES, null);
                    if (imeScan.accept != null || imeScan.decline != null
                            || imeScan.acceptLabel || imeScan.declineLabel
                            || DeclineConfirmation.isSurface(imeScan.text)
                            || DasherScene.showsNewOffer(imeScan.text)) {
                        cancelMessageSend("offer_appeared", false);
                    } else if (!PersonalText.hardAccountScreen(imeScan.text)) {
                        stepMessageSend(imeScan, look, now);
                    } else {
                        cancelMessageSend("account_screen", true);
                    }
                    return false;
                }
            }
            // Dash flow automation: Dasher's Directions may have opened a navigation app in front.
            if (messageSend != null && messageSend.navigating) noteNavAway(look, now);
            else if (messageSend != null && messageSend.arriving) arriveAway(look, now);
            cancelAutoAccept(true, "target_window_unreadable");
            if (declineError.pending()) handBack(HandBack.NOT_TAPPED, "Dasher left the foreground during error recovery", now);
            if (declineState.hasPendingConfirmation(now)) noteLook("question not read: Dasher's window is unavailable");
            // Dasher off screen for a moment (the shade, recent apps, our own screen): an Accept tap waiting for its
            // delivery screen, and what came after an offer left, are kept; only what was on screen is forgotten.
            acceptedTracker.forgetVisible();
            offerAcceptTarget = null;
            offerDeclineTarget = null;
            return declineState.hasPendingConfirmation(now);
        }
        // Waiting for Dasher's question, a read of the window it is not in yet stops at a window change (the question's
        // own window, perhaps): the read for that change, first in the queue, reads the new window at once. A few in a
        // row at most, so a stream of window changes cannot keep every read from finishing.
        BooleanSupplier stop = null;
        long checks = readOfferChecks;
        if ("acceptance observation".equals(readTrigger)) {
            long events = lastReadEvents;
            long changes = readWindowChanges;
            stop = () -> dasherEvents.get() != events || windowChanges.get() != changes || offerChecks.get() != checks;
        } else if (awaitingConfirmation(now) && cutReads < MAX_CUT_READS) {
            long changes = readWindowChanges;
            stop = () -> windowChanges.get() != changes;
        } else if (!busyPublished && messageSend == null && cutReads < MAX_CUT_READS) {
            // Nothing of an offer up (and no customer message send in flight): yield to a newer Dasher event or offer
            // notification (MAX_CUT_READS in a row at most).
            long events = lastReadEvents;
            stop = () -> (dasherEvents.get() != events && queued.get() == QUEUED_FRONT) || offerChecks.get() != checks;
        }
        Scan scan = read(root, readCap, stop);
        if ("acceptance observation".equals(readTrigger) && (stopped || !Consent.accepted(this)
                || dasherEvents.get() != lastReadEvents || windowChanges.get() != readWindowChanges
                || !knownDasherVisible(root.getWindowId()))) {
            // A change during the final child fetch has no next loop iteration at which the stop supplier runs.
            // Do not classify that stale snapshot or learn after visibility/consent was lost during a slow read.
            scan.abandoned = true;
            scan.truncated = true;
        }
        if (consumeDeclineError()) return declineError.pending();
        scan.where = look.split ? "Dasher's half of the split screen" : "the active window";
        if (peek.active()) peekScreen = scan.truncated ? scan.abandoned ? "unreadable" : "too big" : peekScreen;
        if (scan.abandoned) {
            if (peek.active()) peek.screen(false, Peek.now());
            cancelAutoAccept(true, "read_interrupted");
            declineError.notBlank();
            cutReads++;
            readSkipped = true;
            String why = offerChecks.get() != readOfferChecks ? "for an offer's notification"
                    : awaitingConfirmation(now) ? "by a window change while the question is awaited"
                    : "by a newer event of Dasher's";
            DiagnosticLog.log(this, "scan", "read cut short " + why + ", after " + scan.visited + " nodes, "
                    + (SystemClock.uptimeMillis() - now) + " ms");
            // A [confirm] line too, which a full report keeps (it drops the [scan] lines first).
            if (awaitingConfirmation(now)) noteLook("question not read: the read was cut short " + why);
            return true;
        }
        cutReads = 0;
        boolean pending = declineState.hasPendingConfirmation(now);
        // Dasher's question is looked for in its other windows only while a decline of the app's is under way (its
        // authority, or the wait over a question it confirmed), not for the rest of the episode's two minutes: every
        // such look is up to two more windows of Dasher's read.
        boolean lookForQuestion = declineUnderWay(now);
        if (scan.truncated && readCap < MAX_SCAN_NODES) {
            if (peek.active()) peek.screen(false, Peek.now());
            cancelAutoAccept(true, "read_incomplete");
            declineError.notBlank();
            // A poll for Dasher's question reads a window only so far: a bigger one is left to the full reads. The
            // question may be in a window of its own beside it, though (0.4.42 looked nowhere else): look there.
            Scan elsewhere = lookForQuestion ? questionElsewhere(look) : null;
            if (elsewhere != null && pending) {
                if (ownsConfirmation(elsewhere)) {
                    offerOnScreen = true;
                    offerEvidence = true;
                    readShowsQuestion = DeclineConfirmation.hasPrompt(elsewhere.text);
                    return handleConfirmation(elsewhere, settings, now);
                }
                confirmLog(notTheDeclinedOffers(elsewhere));
            }
            if (awaitingConfirmation(now)) {
                noteQuestionMissing(scan.where + " is over " + readCap + " nodes, left to a full read; " + othersRead());
            }
            readSkipped = true;
            return true;
        }
        if (scan.truncated) {
            if (messageSend != null) {
                if (scan.accept != null || scan.decline != null || scan.acceptLabel || scan.declineLabel
                        || DeclineConfirmation.isSurface(scan.text) || DasherScene.showsNewOffer(scan.text)) {
                    cancelMessageSend("offer_appeared", false);
                } else if (PersonalText.hardAccountScreen(scan.text)) {
                    cancelMessageSend("account_screen", true);
                } else {
                    stepMessageSend(scan, look, now);
                }
            }
            return tooBigToRead(scan);
        }
        sceneLabels = scan.text;
        // Dasher is back in front with a thank-you to answer (0.7.58): looked at now, not at the next tick.
        if (thanksDue != null && thanksDue.waits.equals("Dasher is not in front") && messageSend == null) {
            thanksDue.waits = "Dasher just came back";
            scanner.removeCallbacks(thanksTick);
            scanner.postDelayed(thanksTick, 150L);
        }
        noteNameTrail(scan.text, now);
        noteStepTrail(scan.text, now);
        notePickupConfirm(scan.text);
        noteDropOff(scan.text, now);
        readGear = scan.gear;
        episode.readDuration(SystemClock.uptimeMillis() - currentReadStartedAt);
        noteEndDashRead(scan, now);

        OfferSnapshot offer = OfferParser.parse(scan.text, scan.metricParts);
        Scan confirmation = confirmationScan(scan, lookForQuestion, look);
        if (consumeDeclineError()) return declineError.pending();
        readShowsQuestion = confirmation != null && DeclineConfirmation.hasPrompt(confirmation.text);
        offerOnScreen = confirmation != null || scan.accept != null || scan.decline != null;
        if (handleDeclineError(scan, look, confirmation, offer, now)) return declineError.pending();
        // Anything of an offer, even partly drawn, and Dasher's next changes are read at once: they may complete it.
        if (offerOnScreen || scan.acceptLabel || scan.declineLabel) noteOffersWait(false);
        offerEvidence = offerOnScreen || scan.acceptLabel || scan.declineLabel
                || DasherScene.showsNewOffer(scan.text)
                || AcceptedOfferTracker.offerFacts(offer, scan.text);
        // An offer's Accept or Decline, or a question: a peek no longer goes back for want of an offer. Figures alone
        // (a dash's earnings, navigation's distances) are not one.
        if (offerOnScreen || scan.acceptLabel || scan.declineLabel) {
            peek.offerSign();
            if (messageSend != null) cancelMessageSend("offer_appeared", false);
            scanner.removeCallbacks(messageCadenceTick);
            messagePrompt = null;
        } else if (messageSend != null && (DasherScene.showsNewOffer(scan.text)
                || DeclineConfirmation.isSurface(scan.text))) {
            cancelMessageSend("offer_appeared", false);
        }
        boolean bothControls = scan.accept != null && scan.decline != null;
        if (scan.accept != null || scan.decline != null) hideHelloCover();
        if (bothControls) {
            if (!messageTracker.isActive() || messageTracker.completedDropOff()) {
                freshOfferAt = now;
                acceptExpectedAt = now;
            }
            String offerStore = StoreName.read(scan.text);
            if (!offerStore.isEmpty()) lastOfferStore = offerStore;
            // An offer still drawing has no address yet: the last one is only dropped with the store.
            String offerAddress = offerStore.isEmpty() ? "" : DeliveryLocation.extractStreetAddress(scan.text);
            if (!offerAddress.isEmpty()) {
                lastOfferAddress = offerAddress;
                lastOfferAddressOf = offerStore;
            }
        }
        List<String> withParts = withParts(scan);
        // Any of the offer's figures (pay, its bound, miles, minutes, stops, items): the offer is drawn.
        readFigures = AcceptedOfferTracker.offerFacts(offer, withParts);
        if (peek.active() && peek.phase() != Peek.Phase.ARMING) {
            peekScreen = peekScreenOf(scan, offer, withParts);
            if (readFigures) {
                // Dasher's own tap is not needed.
                notePeekFacts();
            } else if (readShowsQuestion) {
                // Dasher's question: never Dasher's own tap over it.
                peek.unreadOffer();
            } else if (offerOnScreen || scan.acceptLabel || scan.declineLabel || DasherScene.showsNewOffer(scan.text)) {
                // Its controls or headline without its figures (the 0.4.72 report's offer without its details): it
                // may still be drawing, so Dasher's own tap waits a moment more; it is not the offer shown.
                peek.drawing(Peek.now());
            }
        }
        if (bothControls) notePayNotFound(scan, offer);
        // The declined offer's screen gave way (to its question, say): neither its Accept nor its facts show. The same
        // offer showing again from here on is the user going back to it, or Dasher closing a question we confirmed.
        if (episode.active(now) && scan.accept == null && !scan.acceptLabel && !offer.agreesWith(episode.offer())) {
            episode.screenLeft(now, readWindowChanges != firstTapWindows);
        } else if (scan.accept != null) {
            episode.offerPresent();
        }
        if (confirmation == null) {
            if (awaitingConfirmation(now)) {
                noteQuestionMissing(scan.where + " shows " + (scan.accept != null ? "the offer" : "no offer") + "; "
                        + othersRead());
            }
            // Our confirmation closed: no later dialog inherits the authority, even inside the window.
            if (declineState.confirmationSettled(now)) {
                confirmLog("Dasher closed the question " + (now - declineState.lastConfirmationAt())
                        + " ms after try " + declineState.confirmationTries());
                endAuthority("confirmed question closed", false);
            }
        } else if (!pending) {
            // Nothing to confirm. An offer that merely has a Back or Cancel button is still an offer to judge.
            if (isOfferScreen(confirmation)) confirmation = null;
        } else if (!ownsConfirmation(confirmation)) {
            confirmLog(notTheDeclinedOffers(confirmation));
            endAuthority("different offer", false);
            status("A different offer is showing; the earlier decline cannot confirm it. Judging it on its own.");
            confirmation = null;
        }
        if (confirmation != null) {
            cancelAutoAccept(true, "decline_question");
            return handleConfirmation(confirmation, settings, now);
        }

        if (scan.accept == null || scan.decline == null) {
            cancelAutoAccept(true, "offer_controls_incomplete");
            if (offerEvidence) noteEvidenceWithoutControls(offer);
            return handleOtherScreen(scan, look, offer, settings, now);
        }
        Dashing.seen(this);
        // The standalone parser deliberately ignores +$ / added-distance labels. A visible increment is still
        // offer evidence; parse without a stored route so it cannot supply figures missing from the screen.
        boolean incrementalFacts = AddOnOffer.isLikely(scan.text)
                && actionFact(AddOnOffer.parse(null, scan.text).incremental);
        if (!actionFact(offer) && !incrementalFacts) {
            noteLook("offer controls visible but figures are still being drawn; waiting");
            return settings.enabled;
        }
        if (scan.accept.equals(scan.decline)) {
            cancelAutoAccept(true, "ambiguous_controls");
            status("Ambiguous shared button target; no action.");
            return false;
        }
        offerReadAt = now;
        readIdentity = new ReadIdentity(offer, scan.text, SystemClock.uptimeMillis());
        generation = OfferNotificationService.generationForRead(generation, offer, scan.text, currentReadStartedAt);
        return handleOffer(scan, offer, settings, now, generation);
    }

    /** Only observed exact toast wording; generic failures elsewhere do not authorize recovery. */
    private static boolean isDeclineErrorToast(CharSequence label) {
        return isErrorWord(label) || label != null && label.length() <= 64
                && "something went wrong. please try again".equals(
                        OfferEvidence.normalize(label.toString()).toLowerCase(Locale.US)
                                .replaceAll("[.!…]+$", ""));
    }

    private static boolean isErrorWord(CharSequence label) {
        return label != null && label.length() <= 32
                && "error".equals(OfferEvidence.normalize(label.toString()).toLowerCase(Locale.US)
                        .replaceAll("[.!…]+$", ""));
    }

    /** Consume the request-bound main-thread latch before a slow read can act on its earlier view of the world. */
    private boolean consumeDeclineError() {
        ErrorAttempt attempt = errorAttempt;
        if (attempt == null || !attempt.accepted || attempt.errorConsumed) return false;
        long eventAt = attempt.errorAt.get();
        if (eventAt < 0) return false;
        attempt.errorConsumed = true; // Scanner-owned; handBack can safely end this authority below.
        long now = SystemClock.uptimeMillis();
        // The event was fresh and bound to this successful request when received. A slow read crossing its
        // deadline (or a changed tap guard) removes recovery authority, not the evidence that it failed.
        // An ended/replaced request, however, must never apply its evidence to a subsequent offer.
        if (attempt != errorAttempt) return false;
        if (attempt.confirmation || !recoveryAuthority(attempt, now)
                || now - eventAt > DeclineErrorRecovery.ERROR_FRESH_MS) {
            handBack(HandBack.DASHER_ERROR, "Dasher reported an error after a decline request", now);
            return true;
        }
        if (!declineError.error(attempt, eventAt, now)) return false;
        DiagnosticLog.logOnChange(this, "confirm", "decline-error", "Dasher reported an error after a Decline request");
        // A read under way may have started before the error. Make a fresh complete observation next.
        declineError.notBlank();
        scheduleErrorRecovery();
        return true;
    }

    /** Still this automatic first step, never a manual decline, add-on or already seen confirmation. */
    private boolean recoveryAuthority(ErrorAttempt attempt, long now) {
        return errorRequestCurrent(attempt, now) && !attempt.confirmation
                && declineState.confirmationTries() == 0 && episode.active(now)
                && !episode.questionWasSeen() && !episode.wasConfirmed();
    }

    private boolean errorRequestCurrent(ErrorAttempt attempt, long now) {
        if (attempt == null || attempt != errorAttempt || !attempt.accepted || stopped || scannerFaulted
                || !Consent.accepted(this) || !phoneReadable() || takeover != Takeover.NONE
                || userActions.get() != attempt.actions || touchesHeld > 0
                || OfferNotificationService.generation() != attempt.generation
                || !declineState.hasPendingConfirmation(now)) return false;
        FilterSettings current = FilterStore.load(this);
        return current.enabled && current.minimumScalePercent == attempt.scale;
    }

    /**
     * An error signal blocks terminal-map interpretation. Only an empty/map-labelled, control-free full read can
     * authorize Back; an ambiguous idle/delivery map is left to the user after the short evidence window.
     */
    private boolean handleDeclineError(Scan scan, Look look, Scan confirmation, OfferSnapshot offer, long now) {
        if (!declineError.pending()) return false;
        ErrorAttempt attempt = errorAttempt;
        if (!recoveryAuthority(attempt, now) || declineError.expired(now)) {
            handBack(HandBack.NOT_TAPPED, "decline error recovery stopped; the offer could not be revalidated", now);
            return true;
        }
        if (confirmation != null) {
            // A question is handled by the normal confirmation path; never dismiss it with Back.
            declineError.clearSignal();
            return false;
        }
        if (questionLookIncomplete) {
            declineError.notBlank();
            scheduleErrorRecovery();
            return true;
        }
        if (scan.accept != null && scan.decline != null) return false; // handleOffer revalidates a return.
        boolean safeBlank = !scan.actionable && !scan.acceptLabel && !scan.declineLabel && !anyFact(offer)
                && !scan.truncated && look.dasherActive && !look.split && blankMapLabels(scan.text);
        if (!safeBlank) declineError.notBlank();
        if (declineError.returning()) {
            scheduleErrorRecovery();
            return true;
        }
        if (declineError.exhausted()) {
            handBack(HandBack.NOT_TAPPED, "Dasher's decline error repeated after two recovery attempts", now);
            return true;
        }
        if (!safeBlank || !declineError.blankReady(now)) {
            scheduleErrorRecovery();
            return true;
        }
        // Global Back acts on the focused app, unlike a node click in an inactive split half.
        if (lastReadEvents != dasherEvents.get() || readWindowChanges != windowChanges.get()
                || windowsChangedSinceLastLook() || !foregroundDasherForBack(look.dasherWindow)
                || !recoveryAuthority(attempt, SystemClock.uptimeMillis())
                || declineError.expired(SystemClock.uptimeMillis())
                || lastReadEvents != dasherEvents.get() || readWindowChanges != windowChanges.get()) {
            handBack(HandBack.NOT_TAPPED, "the screen changed before decline error recovery", now);
            return true;
        }
        declineError.backRequested(SystemClock.uptimeMillis()); // Consume first, even if Android refuses.
        boolean requested = globalActionHere(GLOBAL_ACTION_BACK);
        DiagnosticLog.log(this, "confirm", "decline error recovery Back " + (requested ? "requested" : "refused")
                + "; no decline completion inferred");
        DashSummary.recovery(this, requested ? "Back requested" : "Back refused");
        if (!requested) {
            handBack(HandBack.NOT_TAPPED, "Android refused Back for the failed decline", SystemClock.uptimeMillis());
        } else {
            status("Dasher reported a decline error; checking the offer again after Back.");
            scheduleErrorRecovery();
        }
        return true;
    }

    private void scheduleErrorRecovery() {
        scanner.removeCallbacks(errorRecoveryCheck);
        scanner.postDelayed(errorRecoveryCheck, 150);
    }

    private static boolean blankMapLabels(List<String> labels) {
        for (String label : labels) {
            String word = OfferEvidence.normalize(label).toLowerCase(Locale.US);
            if (!word.isEmpty() && !word.equals("map") && !word.equals("map view")
                    && !word.equals("google map") && !isErrorWord(word)) return false;
        }
        return true;
    }

    private boolean foregroundDasherForBack(AccessibilityWindowInfo readWindow) {
        if (readWindow == null || !phoneReadable()) return false;
        List<AccessibilityWindowInfo> windows;
        try { windows = windowSource.get(); } catch (RuntimeException unavailable) { return false; }
        if (windows == null) return false;
        AccessibilityWindowInfo activeApp = null;
        int apps = 0;
        for (AccessibilityWindowInfo window : windows) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER
                    || window.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD
                    || (window.getType() == AccessibilityWindowInfo.TYPE_SYSTEM && window.isActive())) return false;
            if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) {
                apps++;
                if (window.isActive()) activeApp = window;
            }
        }
        return apps == 1 && activeApp != null && activeApp.isFocused() && activeApp.getId() == readWindow.getId()
                && knownDasherVisible(readWindow.getId()) && activeWindowUncovered(windows, activeApp);
    }

    /**
     * Second step of a decline this service requested. Pausing or a newer offer revokes the authority. Every look that
     * finds it, and every try at its Decline, goes in the log. Its Decline is tried
     * {@link DeclineState#MAX_CONFIRMATION_TRIES} times at most (refused by Android, or taken and not acted on by
     * Dasher), 300 ms after refusals or 2–3 seconds after taken requests; then the offer is left to the user.
     */
    private boolean handleConfirmation(Scan confirmation, FilterSettings settings, long now) {
        if (consumeDeclineError()) return declineError.pending();
        if (minimumRulesChanged(FilterStore.load(this), SystemClock.uptimeMillis())) return false;
        // The phase DashSummary knows the question by (its rate masked there), never a literal of its own.
        diagnostic(DiagnosticLog.QUESTION_PHASE, confirmation, null, null);
        // Dasher's question shows the acceptance rate (and whether declining this offer lowers it): Autopilot keeps
        // that one number, and the offer's mark, from a copy of the labels this read already has, parsed on its own
        // thread. Nothing more is read for it, and nothing here waits for it (the tap below included).
        AutopilotRuntime.confirmationSeen(this, confirmation.text, questionOffer(confirmation, now));
        declinedOfferShowing = true;
        // Over the question of the app's own Decline, the tag keeps the declined offer's score (0.6.21).
        if (settings.enabled && declineUnderWay(now) && declinedScore >= 0) {
            offerScore = declinedScore;
            offerDeclining = true;
        }
        if (!declineState.hasPendingConfirmation(now)) {
            if (episode.active(now) && !OfferParser.parse(confirmation.text, confirmation.metricParts)
                    .contradicts(episode.offer())) {
                // The question of the app's own decline, its authority over: never the user's decline. One the app
                // never managed to tap before its time ran out is left to the user, and the log says so.
                logIfStuck(confirmation, now);
                if (authorityEndReason.isEmpty()) {
                    authorityEndReason = "offer countdown expired";
                    confirmLog("authority ended: " + authorityEndReason);
                }
                noteLook("declined offer's question seen " + (now - firstTapAt)
                        + " ms after the first Decline, after its authority ended (" + authorityEndReason + "); not tapped");
                if (settings.enabled && !episode.wasConfirmed() && declineState.confirmationLapsed(now)) {
                    handBack(HandBack.NOT_TAPPED, "its question remained after the offer countdown expired", now);
                }
                return false;
            }
            // Dasher asks about declining with no decline of ours under way: the user tapped Decline on an offer we
            // left alone (never an echo of a tap of ours, or of a decline the notification path requested). Nothing
            // is tapped here.
            if (DeclineConfirmation.hasPrompt(confirmation.text) && now - ownTapAt > OWN_TARGET_ECHO_MS
                    && !OfferNotificationService.declineActionWithin(NOTIFICATION_DECLINE_MS)) {
                acceptedTracker.declineQuestion(now);
                applyNotes();
            }
            return false;
        }
        if (!settings.enabled) {
            confirmLog("confirmation skipped: auto-decline is paused");
            return false;
        }
        if (declineGeneration != OfferNotificationService.generation()) {
            endAuthority("newer offer notification", true);
            confirmLog("confirmation skipped: a newer offer's notification came");
            status("A new notification arrived; old decline confirmation authority revoked.");
            return false;
        }
        questionLooks++;
        // A real owned question resumes its ordinary confirmation lifecycle. Back recovery has ended, but keep
        // the request's error latch until the confirmation request replaces it; a late error can still arrive.
        declineError.end();
        if (episode.active(now)) episode.questionSeen(now);
        if (countdown(confirmation.text) == 0 && !episode.wasConfirmed()) {
            handBack(HandBack.NOT_TAPPED, "its question ran out to 0:00 without a confirmation", now);
            return false;
        }
        if (TimeModeGuard.endsDash(confirmation.text) && !episode.wasConfirmed()) {
            // Earn by Time: another decline would end the dash. Never confirmed (TimeModeGuard; wording guessed).
            handBack(HandBack.DASH_WOULD_END, "found in " + confirmation.where, now);
            return false;
        }
        if (!DeclineConfirmation.knownPrompt(confirmation.text) && !episode.wasConfirmed()) {
            // 0.6.18: only a question worded as the owner's reports have shown it is confirmed; any other is handed
            // back and pauses auto-decline (the worst case an extra pause, never an ended dash).
            handBack(HandBack.UNKNOWN_QUESTION, DeclineConfirmation.unknownPrompt(confirmation.text), now);
            return false;
        }
        int selected = DeclineConfirmation.select(confirmation.text, confirmation.declineLabels);
        logIfStuck(confirmation, now);
        long at = SystemClock.uptimeMillis();
        int tries = declineState.confirmationTries();
        if (declineState.confirmationExhausted(at)) {
            handBack(HandBack.NOT_TAPPED, tries + " tries at its Decline in " + confirmation.where
                    + ", and Dasher still asks " + (at - declineState.lastTryAt()) + " ms after the last", now);
            return false;
        }
        String found = "found in " + confirmation.where;
        if (selected < 0) {
            // Its sheet is still sliding up ("win=split/bottom/dasher/26" while Dasher's half is 48): its Decline is
            // below the edge, not visible to the user, never tapped. The poll looks again at its next tick.
            questionDrawing = true;
            noteLook("question " + found + ", but no Decline in it can be tapped (" + confirmation.declineLabels.size()
                    + " tappable" + (confirmation.declineOffScreen ? "; its Decline is not on screen yet" : "") + ")");
            return true;
        }
        if (!declineState.mayConfirm(at)) {
            noteLook("question " + found + (tries < DeclineState.MAX_CONFIRMATION_TRIES
                    ? "; try " + (tries + 1) + " is due " + declineState.retryDelay() + " ms after try " + tries
                    : "; waiting to see whether Dasher acts on try " + tries));
            scheduleConfirmRetry();
            return true;
        }
        boolean first = !declineState.confirmationTapped();
        if (first && confirmationFoundAt == NEVER) confirmationFoundAt = at;
        if (watchState == WATCH_DOWN && at - watchAskedAt < WATCH_HOLD_MS) {
            // The touch watch is not up yet (the main thread is busy): a touch now would go unnoticed and the user's
            // finger could land after our tap. Tapped the moment the watch is up, but never held longer than
            // WATCH_HOLD_MS after it was asked for: the touch is still checked right before the tap.
            noteLook("question " + found + "; held for the touch watch, asked " + (at - watchAskedAt) + " ms ago");
            heldConfirmation = confirmation;
            scanner.removeCallbacks(watchHoldOver);
            scanner.postAtTime(watchHoldOver, watchAskedAt + WATCH_HOLD_MS);
            return true;
        }
        heldConfirmation = null;
        scanner.removeCallbacks(watchHoldOver);
        AccessibilityNodeInfo target = confirmation.declineTargets.get(selected);
        boolean readable = dasherStillReadable(target);
        if (consumeDeclineError()) return declineError.pending();
        ErrorAttempt confirmationRequest = new ErrorAttempt(declineGeneration, userActions.get(), declineMinimumScale,
                SystemClock.uptimeMillis(), true);
        errorAttempt = confirmationRequest;
        Tap tap = readable ? ownTap(target, declinedOffer, declineMinimumScale, null) : Tap.REFUSED;
        if (tap == Tap.TAPPED) confirmationRequest.accepted = true;
        else if (errorAttempt == confirmationRequest) errorAttempt = null;
        if (tap == Tap.RULES_CHANGED) { staleRulesRead(declineMinimumScale, "confirmation"); return false; }
        if (tap == Tap.HELD) {
            // A touch in split screen is being judged: tapped once it is found to be on Offer Filter's half (the
            // offer is handed back if it was on Dasher's), its authority checked again then.
            noteLook("question " + found + "; held while a touch in split screen is judged");
            heldConfirmation = confirmation;
            return true;
        }
        if (tap == Tap.TAKEN_OVER) confirmLog("confirmation skipped: the offer is the user's");
        if (tap == Tap.TAKEN_OVER || stopped) return false;
        long tappedAt = SystemClock.uptimeMillis();
        String attempt = "confirmation try " + (tries + 1) + "/" + DeclineState.MAX_CONFIRMATION_TRIES + " (read after "
                + readTrigger + ", look " + questionLooks + "): " + found;
        if (tap == Tap.TAPPED) {
            declineState.readDuration(tappedAt - currentReadStartedAt);
            declineState.confirmationSent(tappedAt);
            lastConfirmedAt = tappedAt;
            episode.confirmed();
            // The peeked offer's decline is fully requested: the next read without it takes the user back.
            if (peek.phase() == Peek.Phase.DECLINING && peek.owns(declinedOffer)) peek.confirmed();
            confirmLog(attempt + "; requested");
            if (first && firstTapAt != NEVER) {
                DiagnosticLog.log(this, "accessibility", "confirmation found " + (confirmationFoundAt - firstTapAt)
                        + " ms and tapped " + (tappedAt - firstTapAt) + " ms after the first Decline tap (read after "
                        + readTrigger + (watchState == WATCH_UP ? "" : "; touch watch not up") + ")");
            }
            if (declinedEntry != null) {
                recordRead(declinedLine(DecisionLog.Action.CONFIRMATION_TAPPED), -1, false);
            }
            status("Decline confirmation requested; waiting for Dasher to close the offer.");
        } else {
            declineState.confirmationRefused(tappedAt);
            confirmLog(attempt + "; refused: " + lastRefusal);
            if (declineState.confirmationExhausted(tappedAt)) {
                handBack(HandBack.NOT_TAPPED, DeclineState.MAX_CONFIRMATION_TRIES + " tries at its Decline in "
                        + confirmation.where + "; last refused (" + lastRefusal + ")"
                        + (declineState.confirmationTapped() ? "; an earlier try was taken" : "; all refused"), now);
                return false;
            }
        }
        // Read again when a retry is due, whether or not Dasher sends an event: closed, retried, or given up.
        scheduleConfirmRetry();
        return true;
    }

    /**
     * The offer Dasher's decline question is about, for the acceptance-rate reading and its mark on the offer's line:
     * the offer the app is declining while its decline is under way (its authority, or the episode's wait over a
     * question it confirmed); the offer it handed back to the user while that takeover holds and the question shows
     * nothing against it (the question its own Decline tap brought up comes after the user's touch or click, its line
     * now "you took over"); otherwise, only when the question is the user's as their decline by hand is counted (no tap
     * of the app's within its echo window, no decline sent through Dasher's notification in the last minute), the offer
     * it left alone that the user is declining, by the acceptance tracker's own rule (on screen, or read at most
     * {@link AcceptedOfferTracker#QUESTION_AGE_MS} before). Null when none: the reading is kept without an offer.
     */
    private OfferSnapshot questionOffer(Scan confirmation, long now) {
        if (declineState.hasPendingConfirmation(now) || episode.active(now)) return declinedOffer;
        Takeover held = takeover;
        if (held != Takeover.NONE
                && held.covers(OfferParser.parse(confirmation.text, confirmation.metricParts), now)) {
            return held.offer;
        }
        if (now - ownTapAt <= OWN_TARGET_ECHO_MS
                || OfferNotificationService.declineActionWithin(NOTIFICATION_DECLINE_MS)) {
            return null;
        }
        return acceptedTracker.watchedLine(now);
    }

    /** A fresh read when the last try's refusal/closing interval ends, whatever else reads before it. */
    private void scheduleConfirmRetry() {
        long last = declineState.lastTryAt();
        if (stopped || last < 0) return;
        scanner.removeCallbacks(confirmRetry);
        confirmRetryPending = true;
        scanner.postAtTime(confirmRetry, last + declineState.retryDelay());
    }

    /** A line about Dasher's question that always goes in the log (a try, a skip that happens once). */
    private void confirmLog(String line) {
        flushLooks();
        DiagnosticLog.log(this, "confirm", line);
    }

    /**
     * A line about looking for Dasher's question that may come every read (every 100 ms while it is polled for): the
     * same line again is counted, not repeated, and the count goes in the log before the next different line.
     */
    private void noteLook(String line) {
        if (line.equals(questionMissed)) {
            questionMissRepeats++;
            return;
        }
        flushLooks();
        questionMissed = line;
        DiagnosticLog.log(this, "confirm", line);
    }

    private void flushLooks() {
        if (questionMissRepeats > 0) {
            DiagnosticLog.log(this, "confirm", "(the same line for " + questionMissRepeats + " more "
                    + (questionMissRepeats == 1 ? "read)" : "reads)"));
        }
        questionMissRepeats = 0;
        questionMissed = "";
    }

    /** A read while the question is awaited found none: where it looked, and why it found none. */
    private void noteQuestionMissing(String outcome) {
        questionLooks++;
        noteLook("question not found: " + outcome);
    }

    /** What this read made of Dasher's other windows while looking for the question, for the log. */
    private String othersRead() {
        if (otherWindowsListed == 0) return "no other window listed";
        return otherWindowsRead + " of Dasher's other windows read"
                + (questionLookIncomplete ? ", some left unread (too many, too big, or no root)" : "");
    }

    /**
     * Whether a confirmation-shaped surface is the confirmation of the offer we declined. A surface whose facts
     * contradict that offer is a different offer. A surface that still has an Accept button is the declined offer
     * with a dialog drawn over it, so it must positively show that offer; otherwise it is the next offer, perhaps
     * not fully drawn, and is judged on its own.
     */
    private boolean ownsConfirmation(Scan surface) {
        OfferSnapshot shown = OfferParser.parse(surface.text, surface.metricParts);
        if (shown.contradicts(declinedOffer)) return false;
        return surface.accept == null || shown.agreesWith(declinedOffer);
    }

    /** The log line for a question-shaped surface that {@link #ownsConfirmation} did not take for the declined offer's. */
    private String notTheDeclinedOffers(Scan surface) {
        boolean differs = OfferParser.parse(surface.text, surface.metricParts).contradicts(declinedOffer);
        return "confirmation skipped: found in " + surface.where + ", but it is not the declined offer's ("
                + (differs ? "its facts differ" : "it shows Accept without the declined offer's facts") + ")";
    }

    /** Distinct Accept and Decline targets with no question about declining: an offer, not a dialog. */
    private static boolean isOfferScreen(Scan scan) {
        return scan.accept != null && scan.decline != null && !scan.accept.equals(scan.decline)
                && !DeclineConfirmation.hasPrompt(scan.text);
    }

    /** A Dasher screen without both offer controls: delivery progress, idle, or an offer still loading. */
    private boolean handleOtherScreen(Scan scan, Look look, OfferSnapshot offer, FilterSettings settings, long now) {
        if (consumeDeclineError()) return declineError.pending();
        boolean controlsGone = scan.accept == null && scan.decline == null && !scan.acceptLabel && !scan.declineLabel;
        acceptanceObservationEligible = controlsGone && !DasherScene.showsNewOffer(scan.text)
                && !DeclineConfirmation.isSurface(scan.text) && OfferEvidence.secondsLeft(scan.text) < 0;
        noteOutcomeEvidence(scan, offer);
        // Earn by Time's warning as a screen of its own rather than Dasher's usual question (the owner's time-mode
        // report of 12 October 2026, 9:23 PM: after the first Decline Dasher showed a screen the app did not know, its
        // words not kept): never confirmed, the offer left to the user and auto-decline paused (TimeModeGuard).
        if (settings.enabled && episode.active(now) && !episode.wasConfirmed() && TimeModeGuard.endsDash(scan.text)) {
            handBack(HandBack.DASH_WOULD_END, "a screen of Dasher's of its own after the Decline", now);
            return false;
        }
        // Advance an explicitly user-approved customer message send (or its post-send un-navigation) before any
        // item-evidence, acceptance, or idle early returns can skip it, while strictly excluding offers/confirmations.
        if (messageSend != null && controlsGone && !DeclineConfirmation.isSurface(scan.text)
                && !DasherScene.showsNewOffer(scan.text)) {
            stepMessageSend(scan, look, now);
        }
        // A shopping declaration/count alone may be an offer still drawing over the idle map. It cannot
        // authorize a tap, establish completion, clear a stored route, or become an acceptance observation.
        if (!actionFact(offer) && AcceptedOfferTracker.itemOfferEvidence(offer, withParts(scan))) {
            // Item-only drawing frames interrupt an empty-screen interval even before controls or pay appear.
            if (peek.active()) peek.screen(false, Peek.now());
            if (!scan.acceptLabel && !scan.declineLabel) {
                if (offerTargetsEndedAt == NEVER) offerTargetsEndedAt = now;
                acceptedTracker.afterScreen(scan.text, true, now);
                applyNotes();
            }
            return settings.enabled;
        }
        if (OfferEvidence.isIdle(scan.text) || AcceptedOfferTracker.isDeliveryScreen(scan.text)
                || OfferEvidence.isDashOver(scan.text)) {
            if (episode.questionWasSeen() && !episode.wasConfirmed() && declineState.confirmationLapsed(now)
                    && declinedEntry != null) {
                recordRead(declinedLine(DecisionLog.Action.CONFIRMATION_NOT_TAPPED), -1, false);
            }
            // No offer is up: a re-post of a notification for an offer read before is a new offer.
            OfferNotificationService.screenOfferEnded();
            // Nor one a peek left with the user: its notification's key may be peeked at again.
            peek.offerEnded();
        }
        boolean offerGone = scan.accept == null && scan.decline == null && !scan.acceptLabel && !scan.declineLabel;
        // The first read without the last offer's controls: a click from now on is not on them.
        if (offerGone && offerTargetsEndedAt == NEVER) offerTargetsEndedAt = now;
        // A delivery, pickup or route screen with no offer on it: an offer whose notification came in the minute
        // before may be one the user accepted (from Dasher's notification, or by a tap Dasher never reported), so its
        // re-post is never peeked at, nor declined through Dasher's notification. The wait for offers or the dash's end
        // says it was not. Not while a peek has Dasher open: that is Dasher's screen before it draws the offer.
        boolean peekOpen = peek.active() && peek.phase() != Peek.Phase.ARMING;
        if (offerGone && !peekOpen && !DasherScene.showsNewOffer(scan.text) && DasherScene.showsRoute(scan.text)) {
            OfferNotificationService.screenShowedRoute();
        } else if (AcceptedOfferTracker.showsNoRoute(scan.text)) {
            OfferNotificationService.screenShowedNoRoute();
        }
        // An offer being drawn, less the figures the screen explains itself (navigation's, the dash summary's).
        boolean facts = AcceptedOfferTracker.offerFacts(offer, withParts(scan));
        if (peek.active() && peek.phase() != Peek.Phase.ARMING) {
            // Only on positive proof does the peek go back: the peeked offer's decline complete, and a screen Dasher's
            // own words explain, with none of an offer's facts (never an empty, partly drawn or unrecognised one). The
            // route the declined offer came during names its own figures (a pickup's "$9.30 this offer"): with no
            // offer control, countdown, stops, items or "+$" on it, they are the route's, not an offer's.
            boolean offerFigures = facts && !(peek.routeAfter() && routeOwnFigures(scan));
            boolean explained = offerGone && explained(scan.text, offerFigures);
            long recognisedBefore = peek.recognisedAt();
            peek.screen(explained, Peek.now());
            if (offerGone && declineProven(scan.text, offerFigures, now)) {
                peekBack("the offer was declined", true, Peek.Outcome.DECLINED_BACK, null);
            } else if (peek.recognisedAt() != recognisedBefore) {
                // With no offer yet, the wait for one starts at this first screen Dasher's words explain.
                schedulePeekTick();
            }
        }
        // The wait for offers, the dash's end or its home, with no sign of a delivery: a stored route is over (it
        // would otherwise hold the guide, the tab, update installs and what an acceptance needs, for hours).
        boolean noRoute = AcceptedOfferTracker.showsNoRoute(scan.text);
        // Dasher on a delivery, as the Directions watch and the reads' labels line need to know.
        boolean navigation = DasherScene.showsNavigation(withParts(scan));
        if (DasherScene.showsRoute(scan.text) || navigation) {
            deliveryScreenAt = SystemClock.uptimeMillis();
        } else if (noRoute) {
            deliveryScreenAt = 0;
        }
        if (noRoute || deliveryScreenAt > 0) {
            noteOffersWait(noRoute && !facts && offerGone && OfferEvidence.isIdle(scan.text)
                    && !OfferEvidence.isDashOver(scan.text));
        }
        if (noRoute) {
            if (ActiveRouteStore.load(this) != null) {
                String end = OfferEvidence.isDashOver(scan.text) ? "dash_over"
                        : OfferEvidence.isPreDashHome(scan.text) ? "dash_home" : "waiting";
                DiagnosticLog.log(this, "route", "stored route cleared: " + end + "; no delivery marker");
            }
            ActiveRouteStore.clear(this);
            MessageLedgerStore.clear(this);
            // Do not let a "Dash" menu/chat label wipe an active customer-message send unless the dash truly ended.
            if (messageSend == null || (!messageSend.returning && !messageSend.navigating
                    && OfferEvidence.isDashOver(scan.text))) {
                scanner.removeCallbacks(messageCadenceTick);
                messageTracker.clear();
                deliveryLocation.clear();
                messagePrompt = null;
                cancelMessageSend("route_ended", false);
                endHeld();
            }
            // Back to the wait for offers (or the dash's end): the decline is over, and the same offer again is new.
            episode.end();
        }
        OfferSnapshot missed = acceptedTracker.missedAcceptance(now);
        if (missed != null) {
            List<String> shown = new ArrayList<>(scan.text);
            DiagnosticLog.log(this, "accept", () -> "Not counted: no delivery screen recognized within 15 s after "
                    + "Accept on " + missed.summary() + "; screen now: " + PersonalText.kept(shown));
        }
        long outcomeAt = SystemClock.uptimeMillis();
        AcceptedOfferTracker.Acceptance accepted = acceptedTracker.observeOtherScreen(scan.text,
                facts || !offerGone, offer, acceptanceObservationEligible, outcomeAt);
        if (accepted != null) {
            recordAcceptance(accepted, "you tapped Accept, and Dasher showed a delivery screen");
            applyNotes();
            if (messageSend == null && DasherScene.showsRoute(scan.text) && CustomerMessageStore.tracking(this)
                    && Consent.accepted(this) && !PersonalText.hardAccountScreen(scan.text)) {
                updateMessagePromptFromRoute(scan.text, now);
                syncHelloCover(scan, now);
            }
            return false;
        }
        // Neither Accept nor Decline shows: the offer left alone has left the screen. What Dasher shows next is kept
        // in the screens log for a little while, and decides whether the user took it.
        long left = -1;
        if (!scan.acceptLabel && !scan.declineLabel) {
            left = acceptedTracker.leftFor(now);
            if (left < 0 && acceptedTracker.watchedSince() >= 0) left = 0;
            if (acceptedTracker.watchedSince() != aftermathOf) {
                aftermathOf = acceptedTracker.watchedSince();
                aftermathLines = 0;
            }
            noteNotificationDecline();
            acceptedTracker.afterScreen(scan.text, facts, offer, acceptanceObservationEligible, outcomeAt);
        }
        applyNotes();
        if (OfferEvidence.isIdle(scan.text) || OfferEvidence.isDashOver(scan.text)) {
            // A wait-for-offers frame between the user's Accept tap and its pickup screen leaves that tap waiting, so
            // it leaves its lesson's evidence too: a delivery screen after it still teaches.
            if (noRoute && !acceptedTracker.acceptTapPending()) {
                learningObservedOffer = null;
                learningPermit = null;
                autopilotAcceptancePermit = null;
            }
            captureOtherScreen(scan, now, OfferEvidence.isPaused(scan.text) ? "dash paused" : "idle");
        }
        // A stale wait/home label drawn with pickup/delivery evidence is contradictory, not route completion.
        // Use the same no-route guard for lifecycle effects as for clearing the stored route above.
        if (noRoute && OfferEvidence.isDashOver(scan.text)) {
            endedRightAfterDecline(now);
            Dashing.ended(this);
        } else if (noRoute && OfferEvidence.isPaused(scan.text)) {
            Dashing.paused(this);
        } else if (OfferEvidence.isIdle(scan.text) || AcceptedOfferTracker.isDeliveryScreen(scan.text)) {
            Dashing.seen(this);
        } else if (noRoute && OfferEvidence.isPreDashHome(scan.text)) {
            // Dasher's home before a dash (its "Dash" button): the screen is not held for a dash until one is seen
            // again. Whether a dash is on is left to the screens that say so.
            if (!Dashing.homeShown()) Updater.dashOver(this);
            Dashing.homeSeen();
        }
        if (noRoute && OfferEvidence.isIdle(scan.text)) {
            boolean pending = declineState.hasPendingConfirmation(now);
            recoverLateCompletion(now, "wait for offers");
            endAuthority("idle", true);
            episode.end();
            forgetTakeover("idle");
            readIdentity = null;
            clearPayBound();
            RestartSuppression.clear(this);
            autoAccept.clear();
            autoRequestedOffer = null;
            status(OfferEvidence.isPaused(scan.text) ? "Dasher is paused; this dash is still on."
                    : OfferEvidence.isDashOver(scan.text) ? "Dasher's dash ended."
                    : pending
                    ? "Dasher returned to the idle screen after decline; no active offer visible."
                    : "Dasher is finding offers.");
            return false;
        }
        // Declining an add-on returns straight to the delivery: no confirmation is coming after that.
        if (DasherScene.showsRoute(scan.text) && !facts && !scan.acceptLabel && !scan.declineLabel) {
            if (takeoverDisplayEligible && now <= takeoverDisplayUntil && takeover != Takeover.NONE) {
                if (takeoverTeaches) {
                    recordAcceptance(new AcceptedOfferTracker.Acceptance(takeover.offer, takeover.offer, false,
                            takeover.offer, false), "you took it back before its decline was confirmed, and Dasher "
                            + "showed a delivery screen");
                } else {
                    step(takeover.offer, DecisionLog.StepKind.ACCEPTED_OBSERVED,
                            "delivery screen followed the offer you took over; display only");
                    DiagnosticLog.log(this, "learner", "acceptance not taught: you took it over after "
                            + AppName.NAME + "'s decline was confirmed, or it did not come while you waited");
                }
            }
            takeoverDisplayEligible = false;
            takeoverTeaches = false;
            endAuthority("delivery", false);
            episode.end();
            forgetTakeover("delivery");
            readIdentity = null;
            clearPayBound();
            RestartSuppression.clear(this);
        }
        if (messageSend == null && offerGone && closeArrivedNote(scan.text, now)) return false;
        // Optional customer delivery lifecycle messages: derive the current stage's customized prompt in memory while
        // on a delivery screen (in-flight sends were already stepped above; never over offers or financial screens).
        if (messageSend == null && offerGone && !DeclineConfirmation.isSurface(scan.text)
                && !DasherScene.showsNewOffer(scan.text) && !PersonalText.hardAccountScreen(scan.text)
                && (DasherScene.showsRoute(scan.text)
                        || (scene == DasherScene.ROUTE && !DasherScene.showsWaiting(scan.text)
                                && !OfferEvidence.isDashOver(scan.text) && !OfferEvidence.isPreDashHome(scan.text)
                                && !DasherScene.showsEndDashQuestion(scan.text)))
                && CustomerMessageStore.tracking(this) && Consent.accepted(this)) {
            updateMessagePromptFromRoute(scan.text, now);
            syncHelloCover(scan, now);
        } else if (messageSend == null) {
            hideHelloCover();
        }
        if (scan.accept == null && scan.decline == null) {
            // With capture on, Dasher's other screens (a shopping list, an item, a delivery) are kept too, so their
            // wording can be learned from a shared report. Nothing is decided from them.
            // Not while a decline of ours is under way: that read is for its confirmation (and the next one keeps it).
            boolean aftermath = left >= 0 && left <= AFTERMATH_CAPTURE_MS && aftermathLines < AFTERMATH_LINES;
            if (!declineState.hasPendingConfirmation(now) && captureOtherScreen(scan, now, aftermath
                    ? "after an offer left (" + Math.round(left / 1000.0) + " s)" : "other") && aftermath) {
                aftermathLines++;
            }
            // A loading/map frame cannot replenish the still-pending offer's retry budget.
            if (!declineState.hasPendingConfirmation(now)) declineState.offerGone();
            return declineState.hasPendingConfirmation(now);
        }
        // Half an offer: still ours only if it positively shows the declined offer's facts.
        declinedOfferShowing = offer.agreesWith(declinedOffer);
        diagnostic("incomplete-controls", scan, offer, null);
        // A partial wallet page can expose an amount beside one offer-shaped control. Its parsed figures are
        // not offer evidence: status is persisted too, so unknown/payment surfaces keep only this generic message.
        String summary = PersonalText.recognizedDashScreen(withParts(scan)) ? offer.summary() + "\n" : "";
        status(summary + "Both offer controls are not yet readable; no action.");
        return settings.enabled;
    }

    // ---- The user's own End dash (scanner thread) ----

    /**
     * After each complete read of Dasher: Dasher's "End your current dash?" is followed for the user's "End dash" on
     * it ({@link #endDashTapped}). A read after that tap showing neither the question nor anything of the dash (the
     * wait for offers, a delivery, pickup or route, an offer's control, label, headline, countdown, stops, items or
     * "+$", or a question about declining) is the dash's end ({@link #userEndedDash}), whatever its one amount says
     * ("Total earned", "$0.00"); anything of the dash means it went on. The dash's end or Dasher's home in Dasher's own
     * words end it as before.
     */
    private void noteEndDashRead(Scan scan, long now) {
        List<String> labels = withParts(scan);
        if (endTapAt != NEVER && now - endTapAt > AcceptedOfferTracker.AFTER_MS) forgetEndQuestion();
        if (DasherScene.showsEndDashQuestion(labels)) {
            if (endQuestionAt == NEVER) endQuestionAt = now;
            endGoneAt = NEVER;
            return;
        }
        if (endQuestionAt == NEVER) return;
        // A screen between two others says nothing yet.
        if (labels.isEmpty()) return;
        if (dashGoesOn(scan, labels)) {
            forgetEndQuestion();
        } else if (endTapAt != NEVER) {
            userEndedDash("a screen without the dash followed your End dash");
        } else if (endGoneAt == NEVER) {
            // The click may be named after this read: it ends the dash then, by its own time.
            endGoneAt = now;
        } else if (now - endGoneAt > AcceptedOfferTracker.QUESTION_AGE_MS) {
            forgetEndQuestion();
        }
    }

    /**
     * Whether a read shows the dash going on after Dasher's "End your current dash?": the wait for offers (not the
     * dash's end or Dasher's home, whose "Dash now" reads as one), a delivery, pickup or route, or anything of an offer
     * but a lone amount.
     */
    private static boolean dashGoesOn(Scan scan, List<String> labels) {
        if (scan.accept != null || scan.decline != null || scan.acceptLabel || scan.declineLabel) return true;
        boolean over = OfferEvidence.isDashOver(labels) || OfferEvidence.isPreDashHome(labels);
        if ((!over && DasherScene.showsWaiting(labels)) || DasherScene.showsRoute(labels)
                || DasherScene.showsNewOffer(labels) || DeclineConfirmation.isSurface(scan.text)
                || OfferEvidence.secondsLeft(scan.text) >= 0) {
            return true;
        }
        OfferSnapshot facts = OfferParser.parse(scan.text, scan.metricParts);
        return facts.stops != null || facts.payAtMostCents != null
                || AcceptedOfferTracker.itemOfferEvidence(facts, labels);
    }

    /**
     * The user's "End dash" (a click naming exactly that, not "Go back"), by the click's own time: it counts only on
     * Dasher's "End your current dash?", made after a read first showed it, while that question was the last screen
     * read, or when the first read since it already showed the dash gone (the click is named after the read of what
     * came next). The dash screen's own "End dash", which only asks the question, came before it was read.
     */
    private void endDashTapped(long at) {
        if (endQuestionAt == NEVER || at <= endQuestionAt) return;
        if (endGoneAt == NEVER) {
            endTapAt = at;
            return;
        }
        boolean madeItGo = at <= endGoneAt && endGoneAt - at <= AcceptedOfferTracker.QUESTION_AGE_MS;
        if (madeItGo) userEndedDash("a screen without the dash followed your End dash");
        else forgetEndQuestion();
    }

    /**
     * A look found another app (or Offer Filter) in front, not split, after the user's "End dash" on Dasher's
     * question, with nothing of the dash read since: the dash ended (the user left Dasher's end screen, or never waited
     * for it). The shade or another system surface is no app in front.
     */
    private void noteEndDashFront(boolean dasherActive, boolean split, SplitWindows.Owner activeOwner) {
        if (endTapAt == NEVER || dasherActive || split) return;
        if (SystemClock.uptimeMillis() - endTapAt > AcceptedOfferTracker.AFTER_MS) {
            forgetEndQuestion();
            return;
        }
        if (activeOwner == SplitWindows.Owner.OTHER || activeOwner == SplitWindows.Owner.OURS) {
            userEndedDash("Dasher left the screen after your End dash");
        }
    }

    private void forgetEndQuestion() {
        endQuestionAt = NEVER;
        endGoneAt = NEVER;
        endTapAt = NEVER;
    }

    /**
     * The user ended the dash in Dasher: the dash is over ({@link Dashing#ended}: the screen is no longer held for it,
     * and an update waiting for the dash's end may install). A lifecycle step only: nothing is read, tapped or counted
     * for it.
     */
    /**
     * Dasher's own words ended the dash within {@link TimeModeGuard#ENDED_AFTER_DECLINE_MS} of the app's confirmed
     * decline (Earn by Time's second decline, say): auto-decline is paused, once, with its homepage line.
     */
    private void endedRightAfterDecline(long now) {
        long confirmed = lastConfirmedAt;
        if (confirmed == NEVER || now - confirmed < 0 || now - confirmed > TimeModeGuard.ENDED_AFTER_DECLINE_MS) return;
        lastConfirmedAt = NEVER;
        if (!FilterStore.load(this).enabled) return;
        DiagnosticLog.log(this, "dash", "ended " + (now - confirmed) + " ms after a confirmed decline: pausing");
        TimeModeGuard.pause(this, TimeModeGuard.ENDED_LINE);
        onMain(() -> Toast.makeText(this, "Dasher ended the dash right after a decline; auto-decline paused",
                Toast.LENGTH_LONG).show());
    }

    private void userEndedDash(String how) {
        forgetEndQuestion();
        DiagnosticLog.log(this, "dash", "ended: " + how);
        Dashing.ended(this);
    }

    /** At most eight changed fixed-category lines for an existing acceptance watch; no screen text or values. */
    private void noteOutcomeEvidence(Scan scan, OfferSnapshot offer) {
        long key = acceptedTracker.outcomeObservationKey();
        if (key < 0) return;
        if (key != outcomeEvidenceKey) {
            outcomeEvidenceKey = key;
            outcomeEvidenceLines = 0;
            lastOutcomeEvidence = "";
        }
        if (outcomeEvidenceLines >= 8) return;
        String categories = "read=complete; controls=" + (scan.acceptLabel || scan.declineLabel ? "partial" : "none")
                + "; progress=" + AcceptedOfferTracker.isDeliveryScreen(scan.text)
                + "; route=" + DasherScene.showsRoute(scan.text)
                + "; waiting=" + DasherScene.showsWaiting(scan.text)
                + "; new_offer=" + DasherScene.showsNewOffer(scan.text)
                + "; countdown=" + (OfferEvidence.secondsLeft(scan.text) >= 0)
                + "; facts=" + (offer.payCents != null || offer.payAtMostCents != null ? "pay," : "")
                + (offer.miles != null ? "distance," : "") + (offer.minutes != null ? "duration," : "")
                + (offer.stops != null ? "stops," : "") + (offer.itemCountApplicable ? "items," : "")
                + "; outcome=" + AcceptedOfferTracker.classify(scan.text,
                        AcceptedOfferTracker.offerFacts(offer, withParts(scan)))
                + "; observation=" + (acceptanceObservationEligible ? "eligible" : "blocked")
                + "; progress_kind=" + AcceptedOfferTracker.progressKind(scan.text)
                + "; pay_relation=" + acceptedTracker.retainedPayRelation(offer, withParts(scan))
                + "; money_malformed=" + OfferEvidence.malformedMoney(withParts(scan))
                + "; wait_before=" + acceptedTracker.waitBefore();
        if (categories.equals(lastOutcomeEvidence)) return;
        lastOutcomeEvidence = categories;
        outcomeEvidenceLines++;
        DiagnosticLog.log(this, "accept", "outcome evidence: " + categories);
    }

    /** Fixed vocabulary only; never raw labels or numerical values from an unclassified screen. */
    private void noteEvidenceWithoutControls(OfferSnapshot offer) {
        String evidence = (offer.payCents != null || offer.payAtMostCents != null ? "pay " : "")
                + (offer.miles != null ? "distance " : "") + (offer.minutes != null ? "duration " : "")
                + (offer.stops != null ? "stops " : "") + (offer.itemCountApplicable ? "items" : "");
        if (!evidence.isEmpty() && !evidence.equals(evidenceWithoutControls)) {
            DiagnosticLog.log(this, "screen", "offer evidence without controls: " + evidence.trim());
        }
        evidenceWithoutControls = evidence;
    }

    /**
     * Once per peek, as the offer's first facts (or both its controls) are read: "[peek] offer facts read N s after
     * Dasher came up (after launcher)", or "(… s after Dasher's notification tap)", said after the read's decision and
     * tap ({@link #flushPeekLines}).
     */
    private void notePeekFacts() {
        long now = Peek.now();
        if (!peek.facts(now) || peek.upAt() == NEVER) return;
        peekLineAfterRead("offer facts read " + Peek.seconds(now - peek.upAt()) + " after Dasher came up ("
                + (peek.ownTapRequested() ? Peek.seconds(now - peek.ownTapAt()) + " after "
                + (peek.gearTapped() ? "Dasher's gear" : "Dasher's notification tap") : "after launcher") + ")");
    }

    /** What a read during a peek made of Dasher's screen, in fixed words ("[peek] no offer … screen=…"). */
    private static String peekScreenOf(Scan scan, OfferSnapshot offer, List<String> labels) {
        if (scan.accept != null || scan.decline != null || scan.acceptLabel || scan.declineLabel) {
            return "partial:controls";
        }
        if (DasherScene.showsNewOffer(scan.text)) return "partial:headline";
        if (AcceptedOfferTracker.itemOfferEvidence(offer, labels)) return "partial:items";
        if (scan.text.isEmpty()) return "loading";
        return explained(scan.text, AcceptedOfferTracker.offerFacts(offer, labels)) ? "waiting" : "unrecognised";
    }

    /** A label holding "$" and its digits together ("$9.10", "$ 9"): Dasher's whole money label. */
    private static final java.util.regex.Pattern WHOLE_MONEY = java.util.regex.Pattern.compile("\\$\\s*\\d");

    /**
     * Both an offer's controls and its route were read, but no pay: the shapes of the money labels on that screen, as
     * counts only (whole, or drawn in pieces "$", "9", ".", "10"), never an amount or any words; once per shape.
     */
    private void notePayNotFound(Scan scan, OfferSnapshot offer) {
        if (offer.payCents != null || offer.payAtMostCents != null) return;
        if (offer.miles == null && offer.minutes == null && offer.stops == null) return;
        // An add-on's pay is its "+$" increment, read on its own line, never a standalone total.
        if (AddOnOffer.isLikely(scan.text)) return;
        int whole = 0;
        int bare = 0;
        int digits = 0;
        int dot = 0;
        for (String label : withParts(scan)) {
            String text = label.trim();
            if (text.equals("$")) bare++;
            else if (text.equals(".")) dot++;
            else if (text.matches("\\d+")) digits++;
            else if (WHOLE_MONEY.matcher(text).find()) whole++;
        }
        String facts = (offer.miles != null ? ",distance" : "") + (offer.minutes != null ? ",duration" : "")
                + (offer.stops != null ? ",stops" : "");
        String notBusy = OfferParser.noBusyTotalReason(scan.text, scan.metricParts);
        String line = "pay not found: money labels whole=" + whole + " bare-$=" + bare + " digits=" + digits
                + " dot=" + dot + "; controls=both; facts=" + facts.substring(1)
                + (notBusy == null ? "" : "; no +$ offer total: " + notBusy);
        if (line.equals(lastPayNotFound)) return;
        lastPayNotFound = line;
        DiagnosticLog.log(this, "screen", line);
    }

    /**
     * After a read: Dasher's share of the screen changed (the split entered or left, its divider dragged): whether an
     * offer's facts were already up, appeared within {@link #RESIZE_FACTS_MS}, or not ("[split] Dasher resized
     * 100%→48%; offer facts appeared 0.6 s later"). Dasher redraws a resized screen: entering split screen showed the
     * offer a resume of Dasher did not (the 0.4.72 report).
     */
    private void noteResized() {
        int share = shareOf(readWin);
        boolean split = readWin.startsWith("win=split");
        boolean facts = offerOnScreen || offerEvidence;
        long now = Peek.now();
        if (resizedAt != NEVER) {
            if (facts) {
                DiagnosticLog.log(this, "split", "Dasher resized " + resizedFrom + "; offer facts appeared "
                        + Peek.seconds(now - resizedAt) + " later");
                resizedAt = NEVER;
            } else if (now - resizedAt >= RESIZE_FACTS_MS) {
                DiagnosticLog.log(this, "split", "Dasher resized " + resizedFrom + "; offer facts none within "
                        + RESIZE_FACTS_MS / 1000 + " s");
                resizedAt = NEVER;
            }
        }
        // Full screen both times, a change is one of Dasher's sheets sliding up (Android lists it alone), not a resize.
        if (share > 0 && dasherShare > 0 && Math.abs(share - dasherShare) >= 2 && (split || dasherSplit)) {
            String change = dasherShare + "%→" + share + "%";
            if (dasherFactsUp) {
                DiagnosticLog.log(this, "split", "Dasher resized " + change + "; offer facts already up");
                resizedAt = NEVER;
            } else if (resizedAt == NEVER) {
                resizedFrom = change;
                resizedAt = now;
                scanner.removeCallbacks(resizeCheck);
                scanner.postDelayed(resizeCheck, RESIZE_FACTS_MS + 50);
            } else {
                // Dragged on: the same wait, its sizes as they are now.
                resizedFrom = resizedFrom.substring(0, resizedFrom.indexOf('→')) + "→" + share + "%";
            }
        }
        if (share > 0 || readWin.startsWith("win=hidden")) {
            dasherShare = share;
            dasherSplit = split;
        }
        dasherFactsUp = facts;
    }

    /** Whether Dasher's share was last taken in split screen (for the resize line). */
    private boolean dasherSplit;

    /** Whether the last read showed any of an offer (for the resize line: facts already up as it resized). */
    private boolean dasherFactsUp;

    /** {@link #RESIZE_FACTS_MS} after Dasher resized with no read since: none of an offer showed. */
    private final Runnable resizeCheck = () -> {
        if (stopped || resizedAt == NEVER || Peek.now() - resizedAt < RESIZE_FACTS_MS) return;
        // Not reading (no rule set), nothing was read since: no line can say whether an offer's facts showed.
        if (passive) {
            resizedAt = NEVER;
            return;
        }
        DiagnosticLog.log(this, "split", "Dasher resized " + resizedFrom + "; offer facts none within "
                + RESIZE_FACTS_MS / 1000 + " s");
        resizedAt = NEVER;
    };

    /** Dasher's share of the display from a window field ("win=split/bottom/dasher/48" is 48), -1 when unknown. */
    static int shareOf(String field) {
        if (field == null) return -1;
        int slash = field.lastIndexOf('/');
        if (slash < 0) return -1;
        try {
            return Integer.parseInt(field.substring(slash + 1));
        } catch (NumberFormatException unknown) {
            return -1;
        }
    }

    /**
     * An accepted offer: its history line says so and how it was seen (ACCEPTED; ACCEPTED_AUTOMATIC after the app's own
     * Accept request for it, ACCEPTED_ADD_ON for an add-on), its route is kept for the deliveries to come, and peeks
     * and the notification path leave it alone for a minute. Only confirmed manual standalone evidence carrying its
     * original live learner permit can teach; automatic requests and add-ons still count outcomes only.
     *
     * @param how how the acceptance was seen, in fixed words and numbers
     */
    private void recordAcceptance(AcceptedOfferTracker.Acceptance accepted, String how) {
        // No peek for a minute after an acceptance: the user is busy with it.
        lastAcceptAt = Peek.now();
        // Nor a Decline of a post of it through Dasher's notification (an add-on's own figures are not what its
        // notification shows: any offer then).
        acceptSeen = new AcceptSeen(lastAcceptAt, accepted.addOn ? null : accepted.acceptedOffer);
        DecisionLog.StepKind kind;
        String detail = how;
        boolean requestedHere = autoRequestedOffer != null
                && SystemClock.uptimeMillis() - autoRequestedAt <= AutoAccept.SUPPRESS_MS
                && autoRequestedOffer.fingerprint().equals(accepted.acceptedOffer.fingerprint());
        // Provenance only: an automatic Accept request for this very offer (this run's, or one persisted before it),
        // never the user's acceptance.
        boolean automatic = requestedHere || AutoAcceptMemory.covers(this, accepted.acceptedOffer);
        if (automatic) {
            kind = DecisionLog.StepKind.ACCEPTED_AUTOMATIC;
            detail = requestedHere ? "automatic Accept was requested, and Dasher showed a delivery screen"
                    : how + "; an automatic Accept was requested for this offer moments before";
            DiagnosticLog.log(this, "accept", "Accepted after an automatic Accept request: "
                    + accepted.acceptedOffer.summary() + "; " + detail);
        } else if (accepted.addOn) {
            kind = DecisionLog.StepKind.ACCEPTED_ADD_ON;
            DiagnosticLog.log(this, "accept", "Accepted an add-on: " + accepted.acceptedOffer.summary());
        } else {
            kind = DecisionLog.StepKind.ACCEPTED;
            if (!accepted.tapSeen) {
                DiagnosticLog.log(this, "accept", "Accepted without a seen tap: " + accepted.acceptedOffer.summary()
                        + "; " + how);
            } else {
                DiagnosticLog.log(this, "accept", "Accepted " + accepted.acceptedOffer.summary() + "; " + how);
            }
        }
        if (kind == DecisionLog.StepKind.ACCEPTED && accepted.line != null) {
            // A hand accept can hold Autopilot's bar at its score (0.6.11): the plan reads the line with its step, as
            // the main thread runs these in order, and commits only at the next safe point.
            OfferSnapshot line = accepted.line;
            String said = detail;
            onMain(() -> {
                DecisionLog.markStep(this, line, DecisionLog.StepKind.ACCEPTED, said, STEP_WINDOW_MS);
                AutopilotRuntime.requestPlan(this, AutopilotRuntime.Trigger.ACCEPTED);
            });
        } else {
            step(accepted.line, kind, detail);
        }
        if (!automatic && !accepted.addOn) {
            boolean permitted = learningPermit != null;
            FilterStore.AcceptedLesson lesson = FilterStore.recordConfirmedManualAcceptance(this, learningPermit,
                    accepted.acceptedOffer);
            // Every accept's fate goes on its own line (0.6.63; the owner, 20 November 2026: diagnostics "should be
            // more automatic and more robust"), so any report or summary says whether it set the minimums and why not.
            boolean set = lesson == FilterStore.AcceptedLesson.RAISED || lesson == FilterStore.AcceptedLesson.LOWERED
                    || lesson == FilterStore.AcceptedLesson.LIFTED || lesson == FilterStore.AcceptedLesson.SET;
            step(accepted.line, set ? DecisionLog.StepKind.LEARNER_MINIMUMS_SET : DecisionLog.StepKind.LEARNER_NOT_SET,
                    lessonWords(lesson, permitted));
            // An accept that should have set them and did not sends the dash so far on its own (opt-in on).
            if (lesson == FilterStore.AcceptedLesson.STALE || lesson == FilterStore.AcceptedLesson.UNKNOWN) {
                DashSummary.problemSoon(this);
            }
            // Every lesson's fate, in fixed words and no amounts, so a report says why an accept taught nothing.
            DiagnosticLog.log(this, "learner", "manual acceptance: " + lessonWords(lesson, permitted));
            AutopilotRuntime.confirmedManualAcceptance(this, autopilotAcceptancePermit, accepted.acceptedOffer);
        } else {
            DiagnosticLog.log(this, "learner", "acceptance not taught: " + (automatic ? "automatic" : "an add-on"));
        }
        learningPermit = null;
        autopilotAcceptancePermit = null;
        learningObservedOffer = null;
        ActiveRouteStore.save(this, accepted.routeAfter);
        if (CustomerMessageStore.tracking(this) && Consent.accepted(this)) {
            if (!accepted.addOn) {
                if (!deliveryLocation.isFrom(offerAddressKnown())) deliveryLocation.clear();
                deliveryLocation.acceptedFrom(offerAddressKnown());
            }
            OfferSnapshot route = accepted.routeAfter != null ? accepted.routeAfter : accepted.acceptedOffer;
            messageTracker.onOfferAccepted(lastOfferStore, route == null ? null : route.stops,
                    route != null && route.itemCountApplicable, SystemClock.uptimeMillis());
            // An add-on's stops may be three as well, from two stores.
            if (accepted.addOn) messageTracker.notOneStore();
        }
        status("Acceptance observed.");
    }

    /**
     * What 0.6.64 to 0.6.66 wrote for every accept that raised the bar your accepts set, an accept under 100% that
     * lifted it included; DecisionLog reads such a line, under 100%, with {@link FilterStore.AcceptedLesson#LIFTED}'s.
     */
    static final String LESSON_SET_BEFORE_0_6_67 = "at or above your minimums: the bar went back to 100%";

    /** A lesson's fate in fixed words ("[learner]" lines): never an amount, a best or a minimum. */
    static String lessonWords(FilterStore.AcceptedLesson lesson, boolean permitted) {
        switch (lesson) {
            case RAISED: return "raised your minimums where this offer paid more (each measure on its own)";
            // 0.6.67: the bar Autopilot uses is the lower of the one your accepts set and your goal's limit, so these
            // say what the accept set and leave room for the goal (the owner's 81% accept was told "the bar went back
            // to 100%" while Reach Platinum held the bar at 35%).
            // 0.6.68: "100%" is your best accept while it scores under your minimums, else your minimums.
            case LOWERED: return "under 100%: your minimums stay, and the bar is now at most this offer's score";
            case LIFTED: return "under 100%, but above the bar an earlier accept set: your minimums stay, and the bar "
                    + "can rise to this offer's score as far as your goal allows";
            case SET: return "at or above 100%: the bar can go back up to 100% as far as your goal allows";
            case SAVED: return "learned a new best; your saved minimums are still higher";
            case UNCHANGED: return "nothing new: no measure paid more than your minimums, and the bar stays (also while "
                    + "below your acceptance-rate goal)";
            case OFF: return "not taught: learning or filtering is off, or the notice is not accepted";
            case UNKNOWN: return "not taught: its pay was not read";
            case STALE:
            default:
                return permitted ? "not taught: the notice changed since the offer came, or its figures differ from "
                        + "what was first read" : "not taught: learning was off, or the notice not accepted, when the "
                        + "offer came";
        }
    }

    private static Set<String> payBoundLabels(List<String> lines) {
        Set<String> labels = new java.util.HashSet<>();
        for (String line : lines) {
            String label = OfferControls.normalize(line);
            if (!label.isEmpty() && !label.matches("\\d{1,2}:[0-5]\\d")
                    && !label.equals("incl. tips") && !label.equals("incl tips")) labels.add(label);
        }
        return labels;
    }

    private void clearPayBound() {
        boundedOffer = null;
        boundedUntil = 0;
        boundedLabels = Collections.emptySet();
        inheritedBoundAllowed = false;
    }

    private static OfferSnapshot withUnknownPay(OfferSnapshot offer, Integer ceiling) {
        return new OfferSnapshot(null, offer.miles, offer.minutes, offer.stops, ceiling)
                .withItems(offer.items, offer.itemCountApplicable);
    }

    /** A readable offer with distinct Accept and Decline targets. Only a known failure is declined, at once. */
    private boolean handleOffer(Scan scan, OfferSnapshot offer, FilterSettings settings, long now, long generation) {
        if (consumeDeclineError()) return declineError.pending();
        int readCountdown = countdown(scan.text);
        boolean newCountdown = previousCountdown >= 0 && readCountdown >= 0
                && readCountdown * 1000L > previousCountdown * 1000L - (now - previousCountdownAt) + 3_000;
        autoAccept.newOffer(offer, now, newCountdown);
        boolean isAddOn = AddOnOffer.isLikely(scan.text);
        if (isAddOn) messageTracker.noteAddOnShown(now);
        boolean continuingBound = boundedOffer != null && now < boundedUntil && !newCountdown && !isAddOn
                && !offer.contradicts(boundedOffer)
                && (!inheritedBoundAllowed || offer.payCents == null || offer.payCents <= boundedOffer.payAtMostCents);
        if (!continuingBound) {
            clearPayBound();
        }
        if (continuingBound && (!inheritedBoundAllowed || !offer.agreesWith(boundedOffer))) {
            // A previously seen conflict may itself flicker away. A later partial-looking read cannot erase it;
            // retain unknown pay without any ceiling until the original offer's identity/deadline ends.
            inheritedBoundAllowed = false;
            offer = withUnknownPay(offer, null);
        } else if (offer.payAtMostCents != null) {
            // A larger fresh bonus/order count must never inherit an older, smaller ceiling. While this is still
            // the same uncertain offer, retaining the larger ceiling also cannot turn a possible pass into failure.
            if (continuingBound && boundedOffer.payAtMostCents > offer.payAtMostCents) {
                offer = withUnknownPay(offer, boundedOffer.payAtMostCents);
            }
            boundedOffer = offer;
            boundedLabels = payBoundLabels(scan.text);
            inheritedBoundAllowed = true;
            if (boundedUntil <= now) boundedUntil = now + (readCountdown >= 0 ? readCountdown * 1000L + 3_000 : 30_000);
        } else if (continuingBound) {
            // Only disappearing labels may retain a ceiling. A new count, qualifier, malformed amount or other
            // wording invalidates it for this offer. Keep the ambiguity
            // itself through the original deadline: losing that new wording must not manufacture exact pay.
            inheritedBoundAllowed &= offer.payCents != null
                    && boundedLabels.containsAll(payBoundLabels(scan.text));
            offer = withUnknownPay(offer, inheritedBoundAllowed ? boundedOffer.payAtMostCents : null);
        }
        if (newCountdown) {
            newScreenInstancePending = true;
            // A new showing of an offer gets its own refused-Decline tries.
            refusedKey = "";
        }
        if (newCountdown && ((takeover != Takeover.NONE && offer.agreesWith(takeover.offer))
                || offer.agreesWith(declinedOffer))) {
            forgetTakeover("new instance (countdown)");
            endAuthority("new instance (countdown)", true);
            episode.end();
        }
        if (takeover != Takeover.NONE && takeoverGeneration != OfferNotificationService.generation()
                && OfferNotificationService.freshBackgroundGeneration() > takeoverGeneration) {
            if (newCountdown || offer.contradicts(takeover.offer)) {
                newScreenInstancePending = true;
                forgetTakeover("fresh notification");
                endAuthority("fresh notification", true);
                episode.end();
            } else {
                // The offer the user took over, its countdown going on (or not read yet): that notification was
                // DoorDash re-posting it as it aged, or its own notification coming late, while the user was away.
                // Never a new instance: the takeover stays, and only a later notification is weighed again.
                takeoverGeneration = OfferNotificationService.generation();
                DiagnosticLog.log(this, "takeover", "kept: a notification came while Dasher was away, but the screen "
                        + "shows the offer you took over, its countdown going on");
            }
        }
        if (declineError.pending() || declineError.hasBackAttempt()) {
            if (offer.contradicts(declinedOffer)) {
                // Positively different figures get the normal new-offer decision, with no inherited recovery.
                endAuthority("different offer during error recovery", true);
                episode.end();
            } else if (readCountdown < 0 || previousCountdown < 0
                    || !DeclineState.offerKey(offer, scan.text).equals(declinedKey)
                    || !recoveryAuthority(errorAttempt, SystemClock.uptimeMillis())) {
                // Partial facts or changed stable labels cannot create a new key and replenish any budget.
                handBack(HandBack.DASHER_ERROR, "the original offer and countdown could not be verified after its error", now);
                return false;
            } else if (declineError.returning()) {
                episode.returnedAfterErrorBack();
                declineError.clearSignal();
                DiagnosticLog.log(this, "confirm", "same offer revalidated after error recovery; normal retry limits remain");
            }
        }
        previousCountdown = readCountdown;
        previousCountdownAt = now;
        AddOnOffer addOn = isAddOn ? AddOnOffer.parse(ActiveRouteStore.load(this), scan.text) : null;
        OfferRule.Decision decision = isAddOn
                ? OfferRule.evaluateAddOn(addOn, settings) : OfferRule.evaluate(offer, settings);
        // The skip list (0.6.10): a standalone offer from a store on it is declined, whatever it pays; its stores are
        // remembered for its ticket's buttons (memory only). Add-ons are unchanged.
        if (!isAddOn) {
            List<String> stores = StoreName.stores(scan.text);
            SkipList.remember(offer, stores);
            if (SkipList.skipped(this, stores) != null) decision = OfferRule.skipped(decision);
        }
        // An add-on's own pay is its explicit "+$" increment, which is never standalone pay.
        OfferSnapshot learn = isAddOn ? addOn.incremental : offer;
        OfferSnapshot routeAfter = isAddOn ? addOn.combined : offer;
        int secondsLeft = countdown(scan.text);
        boolean routeStored = ActiveRouteStore.load(this) != null;
        waitReadOffer = offer;
        waitReadExcluded = isAddOn || routeStored;
        waitReadNewInstance = newScreenInstancePending;
        // Keep an ineligible marker too: switching learning on while this offer remains cannot recapture old evidence.
        if (learningObservedOffer == null || learningObservedAddOn != isAddOn || newScreenInstancePending
                || learn.contradicts(learningObservedOffer)) {
            learningObservedOffer = learn;
            learningObservedAddOn = isAddOn;
            learningPermit = isAddOn ? null : FilterStore.captureLearning(this, learn);
            autopilotAcceptancePermit = isAddOn ? null : FilterStore.captureAutopilotAcceptance(this, learn,
                    OfferRule.SKIP_LIST.equals(decision.reason));
        }
        // A later read can reveal the store name that was missing from the first one. That same showing must not
        // retain calibration authority after it is known to be excluded by the user's skip list.
        if (OfferRule.SKIP_LIST.equals(decision.reason)) autopilotAcceptancePermit = null;
        // The score this showing's ticket shows: an accept of it moves Autopilot's bar there (0.6.40), never a score
        // worked out again once the learner may have learned from it.
        if (autopilotAcceptancePermit != null) autopilotAcceptancePermit.noteScore(decision.scorePercent, settings);
        acceptedTracker.observeOffer(learn, routeAfter, isAddOn, decision.basis, secondsLeft, routeStored, now);
        offerAcceptTarget = scan.accept;
        offerDeclineTarget = scan.decline;
        offerTargetsAt = now;
        offerTargetsEndedAt = NEVER;
        String phase = isAddOn ? "add-on" : "offer";
        String detail = isAddOn ? addOn.summary() : offer.summary();
        String key = DeclineState.offerKey(offer, scan.text);
        // Close A before recording B, including a fresh showing with identical figures. markStep otherwise targets
        // the newest numeric match and could incorrectly put A's cancellation on B's new history line.
        if (autoAcceptWatched && autoAcceptWatchedOffer != null
                && (newCountdown || !key.equals(autoAcceptWatchedKey))) {
            noteAutoAcceptNotSent("candidate_replaced");
        }
        // The offer the read before decided and left to the user, the same showing of it, now failing: only the user's
        // own change does that while an offer is up (a knob or the badge stepped across its pay, Autopilot turned off;
        // Autopilot moves its bar only at a safe point). It stays theirs, and the new rules judge the next offer (the
        // owner's 11 October report: a knob step took a $14.40 offer's requirement to $14.48, and it was declined under
        // his finger).
        boolean keptForUser = settings.enabled && decision.result == OfferRule.Result.DECLINE && !newCountdown
                && !newScreenInstancePending && !key.isEmpty() && key.equals(decidedBefore) && !declineUnderWay(now)
                && !isTakenOver(offer, now);
        if (keptForUser && !key.equals(keptForUserKey)) {
            keptForUserKey = key;
            DiagnosticLog.log(this, "rules", "offer on screen left to you: your rules changed while it showed");
        }
        boolean declines = settings.enabled && decision.result == OfferRule.Result.DECLINE && !keptForUser;
        // The slim bar over the offer: green for a pass, amber for review or for a pass below the user's own minimums
        // (Autopilot's bar let it through; it is the user's to accept): presentation only, never a decision. Paused
        // (0.6.35, the owner: "we still show what we would recommend and it's score even if the user toggles off actual
        // decline"), a failing offer is DECLINE here: what auto-decline would do, with nothing tapped.
        offerVerdict = !declines ? OfferNotificationService.announced(decision) : null;
        // The score tag beside it (0.6.21): what the offer scored, marked declined once the app's Decline is taken.
        offerScore = decision.scorePercent;
        // The screen's line in the log comes after a decline's tap, so nothing delays the tap.
        if (!declines) diagnostic(phase, scan, offer, decision);
        if (isTakenOver(offer, now)) {
            offerVerdict = null;
            offerScore = -1;
            cancelAutoAccept(true, "user_takeover");
            if (declines) diagnostic(phase, scan, offer, decision);
            declinedOfferShowing = false;
            // Its decline was ours, even though the user has it now: a seen Accept tap on it still counts.
            acceptedTracker.offerDeclinedByApp(decision.basis, isAddOn, now);
            acceptExpectedAt = -1;
            applyNotes();
            boolean wasPeeked = peekReads(offer);
            record(scan, isAddOn, decision, settings, takeover.action, wasPeeked);
            quietTakenOver = true;
            if (wasPeeked) peekOver("left Dasher up because you took over this offer", Peek.Outcome.LEFT_WITH_USER);
            status(detail + (takeover.action == DecisionLog.Action.CONFIRMATION_NOT_TAPPED
                    ? "\nThe decline is unconfirmed and left to you; no automatic action."
                    : "\nYou took over this offer; no automatic action."));
            return false;
        }
        // A clearly different offer, or a long-expired takeover, ends it, and the decline before it.
        forgetTakeover(takeover != Takeover.NONE && now - takeover.at >= TAKEOVER_MS ? "2 min" : "different offer");
        if (episode.active(now) && offer.contradicts(episode.offer())) {
            recoverLateCompletion(now, "next offer");
            endAuthority("different offer", true);
            episode.end();
        } else if (lateCompletionUntil != 0 && offer.contradicts(declinedOffer)) {
            recoverLateCompletion(now, "next offer");
        }
        declinedOfferShowing = declines && (key.equals(declinedKey) || offer.agreesWith(declinedOffer));

        // An Accept already requested (or a quiet interval the user cancelled) never becomes an automatic Decline
        // of the same offer because its rules changed. Only a positively new instance clears this suppression.
        if (autoAccept.blocks(offer, now)) {
            cancelAutoAccept(false);
            record(scan, isAddOn, decision, settings, decision.result == OfferRule.Result.KEEP
                    ? DecisionLog.Action.PASSES : DecisionLog.Action.NEEDS_REVIEW, peekReads(offer));
            status(detail + "\nAutomatic acceptance already attempted or left to you; no repeat tap.");
            return false;
        }

        if (!settings.enabled || decision.result != OfferRule.Result.DECLINE || keptForUser) {
            endAuthority(keptForUser ? "your rules changed while the offer showed" : "offer does not fail active rules",
                    true);
            // Left alone: what the user does with it, and what Dasher shows after it, may count. The step of the
            // offer before (another offer came first) goes to the main thread ahead of this offer's line.
            acceptedTracker.offerLeftAlone(decision.basis, learn, routeAfter, isAddOn,
                    settings.enabled && decision.result == OfferRule.Result.KEEP, secondsLeft, routeStored, now);
            noteNotificationDecline();
            applyNotes();
            boolean peeked = peekReads(offer);
            record(scan, isAddOn, decision, settings, !settings.enabled
                    ? DecisionLog.Action.PAUSED
                    : keptForUser ? DecisionLog.Action.REPLAY
                    : decision.result == OfferRule.Result.KEEP ? DecisionLog.Action.PASSES
                    : DecisionLog.Action.NEEDS_REVIEW, peeked);
            if (handleAutoAccept(scan, offer, settings, isAddOn, routeStored, key, secondsLeft,
                    generation, newCountdown, now, decision.result == OfferRule.Result.KEEP)) return false;
            // Passing or unclear, the peeked offer is the user's: Dasher stays up, or while they navigate it goes back
            // to the map with its card (the user's decision).
            if (peeked && !keptForUser) {
                peek.screen(false, Peek.now());
                peek.countdown(secondsLeft, Peek.now());
                // An add-on's card carries the add-on's own figures (its "+$" and what it adds), never the standalone
                // parse, which ignores them; the offer's countdown, as read, runs on the card.
                peekLeavesOffer(decision, offer, isAddOn ? addOn : null, !settings.enabled,
                        secondsLeft >= 0 ? System.currentTimeMillis() + secondsLeft * 1000L : 0, lastFolded);
            }
            if (decision.result == OfferRule.Result.REVIEW) countUnreadable(scan, offer);
            status(detail + "\n" + decision.summary()
                    + (!settings.enabled ? "\nAuto-decline is paused; nothing is tapped."
                    : keptForUser ? "\nYour rules changed while it showed; it is left to you." : ""));
            // The same offer as the read before, decided and left to the user, nothing of the app's under way on it:
            // nothing more to do with it, so its changes get the quiet gap (as an unchanged decided offer under
            // takeover does), and an offer needing review is settled. A window change, a new window or an event whose
            // own words show an offer is read at once, as always. Paused, the same: and the offer on screen as
            // auto-decline is turned back on stays the user's, as after any change of theirs while it shows.
            quietDecided = key.equals(decidedBefore) && !autoAcceptWatched && !declineUnderWay(now);
            decidedKey = key;
            return decision.result == OfferRule.Result.REVIEW && !quietDecided;
        }
        if (autoAccept.candidate() != null) {
            cancelAutoAccept(true, "rules_changed");
            status("Offer rules changed while automatic acceptance was waiting; this offer is left to you.");
            return false;
        }
        // The declined offer again, after its screen gave way to its question (or any other screen): the user went
        // back to it, or Dasher closed the question we confirmed. Never a second first Decline, but once after
        // Dasher's glitch.
        boolean again = false;
        if (episode.active(now) && episode.covers(key, offer)) {
            DeclineEpisode.Back back = episode.offerShowing(now, readShowsQuestion || questionLookIncomplete);
            if (back == DeclineEpisode.Back.HAND_BACK || back == DeclineEpisode.Back.GIVE_UP) {
                diagnostic(phase, scan, offer, decision);
                declinedOfferShowing = false;
                acceptedTracker.offerDeclinedByApp(decision.basis, isAddOn, now);
                acceptExpectedAt = -1;
                applyNotes();
                if (back == DeclineEpisode.Back.HAND_BACK) {
                    handBack(HandBack.BACK_TO_OFFER, "it showed again, and no tap on its question's Decline was "
                            + "taken", now);
                } else {
                    handBack(HandBack.NOT_TAPPED, "Dasher closed its question twice after the app confirmed it, and "
                            + "still shows the offer", now);
                }
                return false;
            }
            if (back == DeclineEpisode.Back.HOLD) {
                diagnostic(phase, scan, offer, decision);
                if (episode.holding(now)) {
                    // Decided GLITCH_MS after it showed again, whether or not Dasher sends an event by then.
                    scanner.removeCallbacks(episodeCheck);
                    scanner.postAtTime(episodeCheck, episode.backSince() + episode.glitchMs());
                    status(detail + "\nDasher closed its question but still shows the offer; waiting for it to close.");
                }
                return true;
            }
            if (back == DeclineEpisode.Back.DECLINE_AGAIN) {
                confirmLog("Dasher glitch: its question was confirmed and closed, but the offer still shows "
                        + (now - episode.backSince()) + " ms later and nothing of the user's was seen; one more Decline");
                again = true;
            }
        }
        if (!again && !declineState.mayDecline(key, now)) {
            diagnostic(phase, scan, offer, decision);
            if (key.equals(declinedKey)) logIfStuck(scan, now);
            return declineState.hasPendingConfirmation(now);
        }
        // Android refused this offer's Decline before: tried again only on a fresh read, CONFIRM_RETRY_MS after the
        // last refusal, MAX_REFUSED_TRIES times in all, and never once the user tapped Dasher since (an Accept of
        // theirs, say): the offer is then theirs. Its line already says Android refused it.
        if (key.equals(refusedKey)) {
            String stop = refusedTries >= MAX_REFUSED_TRIES ? "tried " + refusedTries + " times"
                    : dasherClicks.get() != refusedClicks ? "you tapped Dasher" : null;
            boolean wait = stop == null && now - refusedAt < CONFIRM_RETRY_MS;
            if (stop != null || wait) {
                diagnostic(phase, scan, offer, decision);
                // Nothing was declined: what the user does with it still reaches its line.
                acceptedTracker.offerLeftAlone(decision.basis, learn, routeAfter, isAddOn, false, secondsLeft,
                        routeStored, now);
                applyNotes();
                if (stop != null && refusedTries < MAX_REFUSED_TRIES) {
                    // Once: the tries are used up from here on, which the last refusal's line already said.
                    refusedTries = MAX_REFUSED_TRIES;
                    DiagnosticLog.log(this, "accessibility", "refused Decline not tried again: " + stop
                            + "; left to you");
                }
                return wait;
            }
        }
        // Auto-decline's wait (Settings, 0.6.35): this offer's first Decline waits until it has shown
        // the slider's seconds, or its countdown is nearly out, so the user can take it by hand; a touch of theirs or a tap
        // on Dasher meanwhile leaves it theirs. Never during a peek: its offer is declined at once, so Dasher is not
        // left over the app the user was in.
        if (!again && !key.equals(declinedKey) && !key.equals(refusedKey) && !peek.active()) {
            DeclineWait wait = declineWait(offer, secondsLeft, newCountdown || newScreenInstancePending, now);
            if (wait != DeclineWait.GO) {
                boolean yours = wait == DeclineWait.YOURS;
                declineWaitReached = true;
                declinedOfferShowing = false;
                // Beside the tab, outlined: what auto-decline will do, with nothing tapped yet (or at all, once it is
                // the user's).
                offerVerdict = OfferRule.Result.DECLINE;
                diagnostic(phase, scan, offer, decision);
                acceptedTracker.offerLeftAlone(decision.basis, learn, routeAfter, isAddOn, false, secondsLeft,
                        routeStored, now);
                applyNotes();
                record(scan, isAddOn, decision, settings, yours ? DecisionLog.Action.USER_TOOK_OVER
                        : DecisionLog.Action.DECLINE_WAITING, false);
                // Nothing to do with it until its wait ends (a read is due then) or a touch or tap of the user's: the
                // same offer's changes get the quiet gap, as an unchanged decided offer's do.
                quietDecided = key.equals(waitingBefore) && !autoAcceptWatched;
                waitingKey = key;
                long left = declineWaitSince + declineWaitMs() - now;
                status(detail + "\n" + decision.summary() + (yours
                        ? "\nYou touched the screen or tapped Dasher, so it is left to you."
                        : "\nDeclining in " + Math.max(1, (left + 999) / 1000) + " s unless you take it."));
                return false;
            }
        }
        // A restart may only recover suppression, never tap authority. Persist before Android can take the request.
        if ((!episode.active(now) || !episode.covers(key, offer))
                && !RestartSuppression.remember(this, offer, secondsLeft)) {
            status("Could not preserve this offer's restart guard; no automatic action.");
            return false;
        }
        // Finish metadata calls under the old request identity, then consume any error they received.
        boolean readable = dasherStillReadable(scan.decline);
        if (consumeDeclineError()) return declineError.pending();
        // Publish identity before the Android call so a fast toast can be copied while the call is under way.
        ErrorAttempt attempt = !isAddOn && !routeStored && scene != DasherScene.ROUTE
                && !episode.questionWasSeen() && !episode.wasConfirmed()
                ? new ErrorAttempt(generation, userActions.get(), settings.minimumScalePercent,
                        SystemClock.uptimeMillis(), false)
                : null;
        errorAttempt = attempt;
        // Re-check that Dasher is still on screen just before acting: the screen can change while it is being read.
        Tap tap = readable ? ownTap(scan.decline, offer, settings.minimumScalePercent, AutoAccept.rulesKey(settings))
                : Tap.REFUSED;
        if (tap != Tap.TAPPED && errorAttempt == attempt) errorAttempt = null;
        if (tap == Tap.RULES_CHANGED) {
            staleRulesRead(settings.minimumScalePercent, "first-step Decline");
            return false;
        }
        long tappedAt = SystemClock.uptimeMillis();
        if (stopped) return false;
        diagnostic(phase, scan, offer, decision);
        if (tap == Tap.HELD) {
            // The declined offer again while a touch in split screen is judged: read again once it is.
            DiagnosticLog.log(this, "accessibility", "Decline held while a touch in split screen is judged: " + detail);
            return true;
        }
        // After the tap, so nothing delays it; ahead of this offer's line, so the offer before has its step first.
        if (tap == Tap.REFUSED) {
            // Android took no Decline: nothing was declined, so the offer is watched as one left alone, and the user's
            // own Accept or Decline of it still reaches its line.
            acceptedTracker.offerLeftAlone(decision.basis, learn, routeAfter, isAddOn, false, secondsLeft, routeStored,
                    now);
        } else {
            acceptedTracker.offerDeclinedByApp(decision.basis, isAddOn, now);
            acceptExpectedAt = -1;
        }
        applyNotes();
        boolean peeked = peekReads(offer);
        if (tap == Tap.TAKEN_OVER) {
            declinedOfferShowing = false;
            if (peeked) peekOver("left Dasher up because you took over this offer", Peek.Outcome.LEFT_WITH_USER);
            status(detail + "\nYou took over this offer; no automatic action.");
            return false;
        }
        if (tap == Tap.TAPPED) {
            refusedKey = "";
            boolean firstTap = !key.equals(declinedKey) || !declineState.hasPendingConfirmation(now);
            long remaining = secondsLeft >= 0 ? Math.max(0, secondsLeft * 1000L - (ownTapAt - now)) : -1;
            declineState.readDuration(tappedAt - currentReadStartedAt);
            declineState.declineSent(key, ownTapAt, remaining);
            if (attempt != null) {
                declineError.requested(attempt, attempt.at, declineState.declineAttempts());
                attempt.accepted = true;
            }
            authorityEndReason = "";
            declineGeneration = generation;
            declineMinimumScale = settings.minimumScalePercent;
            declinedOffer = offer;
            declinedOfferShowing = true;
            declinedScore = offerScore;
            offerDeclining = offerScore >= 0;
            if (firstTap) {
                declinedKey = key;
                declinedHadRoute = routeStored || scene == DasherScene.ROUTE;
                declinedAt = ownTapAt;
                declinedDuringRoute = routeStored || scene == DasherScene.ROUTE;
                firstTapAt = ownTapAt;
                firstTapWindows = windowChanges.get();
                confirmationFoundAt = NEVER;
                questionLooks = 0;
                flushLooks();
            }
            episode.declined(key, offer, tappedAt);
            // Watch for a takeover and silence at once, before the history line is queued for the main thread.
            syncAutomation();
            scanner.removeCallbacks(syncAutomation);
            scanner.postAtTime(syncAutomation, declineState.confirmationUntil() + RECHECK_INTERVAL_MS);
            // A peek follows its offer's decline: back once it is complete (its question confirmed, or an add-on's
            // Decline) and Dasher's own words show the offer gone.
            if (peeked) {
                peek.declined(offer, isAddOn, routeStored);
                peek.countdown(secondsLeft, Peek.now());
            }
            declinedEntry = record(scan, isAddOn, decision, settings, DecisionLog.Action.DECLINE_TAPPED, peeked);
            // Dasher's question is looked for from now on, every CONFIRM_POLL_MS, instead of re-reading everything.
            startConfirmationPoll(tappedAt);
            scanner.removeCallbacks(declineRetry);
            long retryAt = declineState.nextDeclineAt();
            if (retryAt >= 0) scanner.postAtTime(declineRetry, retryAt);
            DiagnosticLog.log(this, "accessibility", "first-step Decline REQUESTED: " + detail
                    + "; read after " + readTrigger + " (waited " + ReadLoad.ms(readWaitedMs) + ")"
                    + (readWaitedMs > 0 && lastReadDurationMs > 0 ? "; the read before: " + lastCompletedTrigger
                            + ", " + ReadLoad.ms(lastReadDurationMs) : "")
                    + "; tapped " + ReadLoad.ms(tappedAt - currentReadStartedAt) + " into its read"
                    + "; sound playing: " + OfferSilencer.playing(this));
            status("Decline requested: " + detail + "\n" + decision.summary());
        } else {
            if (!key.equals(refusedKey)) {
                // A tap of the user's on Dasher from this read's start on (an Accept, say) ends the retries.
                refusedKey = key;
                refusedTries = 0;
                refusedClicks = readClicks;
            }
            refusedTries++;
            refusedAt = SystemClock.uptimeMillis();
            boolean retry = refusedTries < MAX_REFUSED_TRIES;
            DiagnosticLog.log(this, "accessibility", "first-step Decline REFUSED (try " + refusedTries + "/"
                    + MAX_REFUSED_TRIES + "): " + lastRefusal + (retry ? "; reading again" : "; left to you"));
            record(scan, isAddOn, decision, settings, DecisionLog.Action.DECLINE_REFUSED, peeked);
            if (peeked) peekOver("left Dasher up because Android refused the Decline", Peek.Outcome.LEFT_WITH_USER);
            if (retry) {
                // A fresh read, even without an event of Dasher's: the retry taps the node that read finds.
                scanner.removeCallbacks(refusalRetry);
                scanner.postAtTime(refusalRetry, refusedAt + CONFIRM_RETRY_MS);
            }
            status("Decline click was not accepted by Android. No completion claimed.");
            return retry;
        }
        return true;
    }

    /** Opt-in acceptance never reuses a notification action or an old node; this scan is the final full reread. */
    private boolean handleAutoAccept(Scan scan, OfferSnapshot offer, FilterSettings settings, boolean addOn,
                                     boolean routeStored, String key, int secondsLeft, long generation,
                                     boolean freshInstance, long readAt, boolean decidedKeep) {
        long now = SystemClock.uptimeMillis();
        long actions = autoAcceptActions.get();
        if (autoAcceptWatched && actions != autoAcceptActionBaseline) {
            cancelAutoAccept(true, "user_action");
            return true;
        }
        // 0.6.68: only an offer this very read passed (the skip list, max stops and the bar all decided), never one
        // the rules alone would pass.
        if (!decidedKeep || !AutoAccept.eligible(offer, settings, FilterStore.autoAcceptEnabled(this), addOn,
                routeStored || scene == DasherScene.ROUTE, secondsLeft)
                || stopped || scannerFaulted || !Consent.accepted(this) || !phoneReadable()
                || inCall() || keyboardListed() || declineUnderWay(now) || episode.active(now)
                || now - currentReadStartedAt > 2_000) {
            cancelAutoAccept(true, "offer_or_phone_ineligible");
            return false;
        }
        AutoAccept.State state = autoAccept.observe(offer, key, settings, secondsLeft, generation,
                readAt, freshInstance);
        if (state == AutoAccept.State.BLOCKED) { cancelAutoAccept(false, "candidate_expired_or_changed"); return true; }
        autoAcceptWatchedOffer = autoAccept.candidate();
        autoAcceptWatchedKey = key;
        if (!autoAcceptWatched) {
            autoAcceptActionBaseline = actions;
            autoAcceptBeganAt = now;
            autoAcceptWatched = true;
            if (peek.active()) peekOver("left Dasher up to verify automatic acceptance", Peek.Outcome.LEFT_WITH_USER);
            syncAutomation();
        }
        long quietUntil = Math.max(autoAccept.due(), Math.max(autoAcceptBeganAt, watchReadyAt) + AutoAccept.QUIET_MS);
        if (state != AutoAccept.State.READY || watchState != WATCH_UP || now < quietUntil) {
            if (now - autoAcceptBeganAt > 3_000 && watchState != WATCH_UP) {
                cancelAutoAccept(true, "touch_monitor_unavailable");
                status("Automatic acceptance skipped because touch monitoring is unavailable.");
                return true;
            }
            scanner.removeCallbacks(autoAcceptCheck);
            scanner.postAtTime(autoAcceptCheck, Math.max(now + 100, quietUntil));
            status("Offer matches your rules. Verifying before automatic Accept; touch to take over.");
            return true;
        }
        // Finish metadata/node queries before checking mutable user/rule/notification authority for the last time.
        boolean visible = dasherStillReadable(scan.accept);
        String refusal = clickRefusal(scan.accept);
        boolean keyboard = keyboardListed();
        boolean call = inCall();
        FilterSettings current = FilterStore.load(this);
        now = SystemClock.uptimeMillis();
        String reason = !visible ? "target_window_hidden" : refusal != null ? "target_unusable"
                : keyboard ? "keyboard" : call ? "call" : autoAcceptRefusal(offer, key, current, now);
        if (reason != null) {
            if ("content_changed".equals(reason)
                    && autoAcceptRefusal(offer, key, current, now, false) == null
                    && autoAccept.rereadAfterContent(now)) {
                // A countdown/content event invalidates this node, not necessarily the offer. No tap or
                // persistence has happened. Re-read the same full offer under its unchanged original deadline.
                scanner.removeCallbacks(autoAcceptCheck);
                scanner.postAtTime(autoAcceptCheck, now + 150);
                DiagnosticLog.log(this, "auto-accept",
                        "Accept verification reread; reason=content_changed; phase=before_persistence");
                return true;
            }
            cancelAutoAccept(true, reason);
            status("Automatic acceptance cancelled because the offer or phone state changed; left to you.");
            return true;
        }
        // Commit suppression before Android sees any request. A reconnect can only leave this offer to the user.
        AutoAcceptMemory.Prepared provenance = RestartSuppression.remember(this, offer, secondsLeft)
                ? AutoAcceptMemory.prepare(this, offer) : null;
        if (provenance == null) {
            cancelAutoAccept(true, "persistence_failed");
            status("Could not preserve this offer's restart guard; no automatic acceptance.");
            return true;
        }
        now = SystemClock.uptimeMillis();
        // Persistence can take time. Recheck window, keyboard and call metadata after it, then the event counters
        // and saved rules below. An incoming same-window content event invalidates even an unchanged window id.
        visible = dasherStillReadable(scan.accept);
        keyboard = keyboardListed();
        call = inCall();
        current = FilterStore.load(this);
        now = SystemClock.uptimeMillis();
        reason = !visible ? "target_window_hidden" : keyboard ? "keyboard" : call ? "call"
                : autoAcceptRefusal(offer, key, current, now);
        if (reason != null) {
            // This exact prepared record never reached Android. Restore any earlier request provenance, while
            // keeping the independent restart/tap suppression and every genuine/ambiguous request suppressive.
            AutoAcceptMemory.discardUnsent(this, provenance);
            if ("content_changed".equals(reason)) DiagnosticLog.log(this, "auto-accept",
                    "Accept verification stopped; reason=content_changed; phase=after_persistence");
            cancelAutoAccept(true, reason);
            return true;
        }
        autoAccept.block(now); // Once per offer, even if Android refuses or throws after receiving the request.
        autoRequestedOffer = offer;
        autoRequestedAt = now;
        ownTapAt = now;
        ownTapTarget = scan.accept;
        ownTaps.began(scan.accept, now);
        boolean tapped = false;
        try {
            tapped = scan.accept.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), tapped);
            autoAcceptWatched = false;
            autoAcceptWatchedOffer = null;
            autoAcceptWatchedKey = "";
            scanner.removeCallbacks(autoAcceptCheck);
            syncAutomation();
        }
        acceptedTracker.automaticAcceptRequested(offer, now, tapped);
        applyNotes();
        if (tapped) {
            lastAcceptAt = Peek.now();
            acceptSeen = new AcceptSeen(lastAcceptAt, offer);
        }
        DiagnosticLog.log(this, "auto-accept", tapped ? "Accept REQUESTED; awaiting observed delivery"
                : "Accept REFUSED; offer left to user");
        status(tapped ? "Accept requested. Waiting for Dasher to show a delivery; no completion claimed."
                : "Android refused automatic Accept. This offer is left to you.");
        return true;
    }

    /**
     * The final mutable guard, in the same short-circuit order as the action predicate. Null grants authority;
     * a fixed category explains refusal without another platform query or any raw node/event text.
     */
    private String autoAcceptRefusal(OfferSnapshot offer, String key, FilterSettings current, long now) {
        return autoAcceptRefusal(offer, key, current, now, true);
    }

    private String autoAcceptRefusal(OfferSnapshot offer, String key, FilterSettings current, long now,
                                     boolean requireCurrentContent) {
        if (stopped) return "service_stopped";
        if (scannerFaulted) return "scanner_fault";
        if (!Consent.accepted(this)) return "notice_required";
        if (!phoneReadable()) return "screen_off_or_locked";
        if (!FilterStore.autoAcceptEnabled(this)) return "auto_accept_disabled";
        if (!current.enabled) return "rules_paused";
        if (autoAcceptActions.get() != autoAcceptActionBaseline) return "user_action";
        if (watchState != WATCH_UP) return "touch_monitor_unavailable";
        if (windowChanges.get() != readWindowChanges) return "window_changed";
        if (requireCurrentContent && dasherEvents.get() != lastReadEvents) return "content_changed";
        if (now - currentReadStartedAt > 2_000) return "read_too_old";
        if (isTakenOver(offer, now)) return "user_takeover";
        if (declineUnderWay(now)) return "decline_pending";
        if (ActiveRouteStore.load(this) != null) return "route_present";
        if (!autoAccept.current(offer, key, current, OfferNotificationService.generation(), now)) {
            return "offer_rules_or_deadline_changed";
        }
        // As the candidate was armed: never below 100% of the user's own minimums, whatever Autopilot's bar is.
        if (!AutoAccept.meetsRequirements(offer, current)) {
            return "offer_no_longer_passes";
        }
        return null;
    }

    /** Candidate authority ends on a touch, lock, hidden/partial screen or changed setting; no automatic retry. */
    private void cancelAutoAccept(boolean suppress) {
        cancelAutoAccept(suppress, "screen_or_offer_changed");
    }

    private void cancelAutoAccept(boolean suppress, String reason) {
        boolean watched = autoAcceptWatched;
        OfferSnapshot candidate = autoAccept.candidate();
        noteAutoAcceptNotSent(reason);
        if (candidate != null && suppress) {
            RestartSuppression.remember(this, candidate, Math.max(-1, previousCountdown));
            autoAccept.block(SystemClock.uptimeMillis());
        } else autoAccept.clearCandidate();
        autoAcceptWatched = false;
        autoAcceptWatchedOffer = null;
        autoAcceptWatchedKey = "";
        scanner.removeCallbacks(autoAcceptCheck);
        if (watched) syncAutomation();
    }

    /** This is display/diagnostic provenance only; the user's later actual acceptance can still be observed. */
    private void noteAutoAcceptNotSent(String reason) {
        OfferSnapshot candidate = autoAcceptWatchedOffer;
        autoAcceptWatchedOffer = null; // At most one terminal step, even if cleanup enters another cancellation path.
        autoAcceptWatchedKey = "";
        if (!autoAcceptWatched || candidate == null) return;
        try {
            step(candidate, DecisionLog.StepKind.AUTO_ACCEPT_NOT_SENT, reason);
            DiagnosticLog.log(this, "auto-accept", "Accept NOT_SENT; reason=" + reason + "; offer left to user");
            DashSummary.notSent(this, reason);
        } catch (RuntimeException unavailable) {
            // History/log failures cannot retain an armed candidate, its timer or touch watch during cancellation.
        }
    }

    /**
     * A declined offer, or its confirmation, still on screen {@link #STUCK_MS} after the first Decline tap means
     * Dasher is still ringing for it: logged once per offer, with how far the decline got.
     */
    private void logIfStuck(Scan scan, long now) {
        if (declinedKey.isEmpty() || declinedKey.equals(reportedStuck) || now - declinedAt < STUCK_MS) return;
        reportedStuck = declinedKey;
        String stage = !episode.questionWasSeen() ? "waiting for the question"
                : episode.wasConfirmed() ? "question requested; waiting for Dasher to close it"
                : "question seen; not confirmed";
        DiagnosticLog.log(this, "accessibility", "decline still showing after " + (now - declinedAt)
                + " ms; " + stage + "; first-step requests " + declineState.declineAttempts()
                + "/" + DeclineState.MAX_ATTEMPTS);
        DashSummary.stuck(this, stage);
    }

    /** A visible offer the rules could not judge, once per offer, for the opt-in dash summary (nothing when off). */
    private void countUnreadable(Scan scan, OfferSnapshot offer) {
        if (!DashSummary.collecting(this)) return;
        String key = DeclineState.offerKey(offer, scan.text);
        if (key.equals(countedUnreadable)) return;
        countedUnreadable = key;
        List<String> labels = new ArrayList<>(scan.text);
        labels.addAll(scan.metricParts);
        DashSummary.unreadable(this, labels);
    }

    /** @param peeked whether this offer was read because a peek brought Dasher up for it: its line says so */
    private DecisionLog.Entry record(Scan scan, boolean addOn, OfferRule.Decision decision, FilterSettings settings,
                                     DecisionLog.Action action, boolean peeked) {
        List<String> labels = new ArrayList<>(scan.text);
        labels.addAll(scan.metricParts);
        DecisionLog.Entry entry = DecisionLog.Entry.of(DecisionLog.Source.SCREEN, addOn, decision.basis, decision,
                action, settings.enabled, labels).peeked(peeked).withScreen(scan.text, scan.metricParts);
        boolean freshInstance = newScreenInstancePending;
        newScreenInstancePending = false;
        FoldedTag folded = new FoldedTag();
        lastFolded = folded;
        recordRead(entry, OfferEvidence.secondsLeft(scan.text), true, freshInstance, folded);
        // After the history took it (the same queue): "Same store 9 min later" on both tickets (0.6.9).
        onMain(() -> CameBack.note(this, entry, labels));
        return entry;
    }

    /**
     * The card tag of the notification a screen reading folded into its line (the offer's notification incarnation),
     * written on the main thread as the history takes the reading, and read there after it; null when it folded none.
     */
    static final class FoldedTag {
        volatile String tag;
    }

    /** The last screen reading's {@link FoldedTag} (scanner thread). */
    private FoldedTag lastFolded;

    /**
     * Records a screen reading. Dasher's notifications of the same offer are folded into its line, and our card for
     * each is cleared, whether or not it rang (never Dasher's own notification): the screen has the offer now.
     *
     * <p>All of it happens in one go on the main thread, where Dasher's notifications are handled, so a notification
     * is folded either before this reading (and its card cleared here) or after it (and given no card), never both
     * or neither. A new reading is stamped as the history takes it, so a notification handled before it is earlier
     * and one handled after it later; a later step of a reading already recorded keeps that reading's time.
     */
    private void recordRead(DecisionLog.Entry entry, int secondsLeft, boolean newReading) {
        recordRead(entry, secondsLeft, newReading, false);
    }

    private void recordRead(DecisionLog.Entry entry, int secondsLeft, boolean newReading, boolean freshInstance) {
        recordRead(entry, secondsLeft, newReading, freshInstance, null);
    }

    /** @param folded told the card tag of the first notification folded in, if any (main thread) */
    private void recordRead(DecisionLog.Entry entry, int secondsLeft, boolean newReading, boolean freshInstance,
                            FoldedTag folded) {
        onMain(() -> {
            DecisionLog.Entry stamped = newReading ? entry.withTime(System.currentTimeMillis()) : entry;
            for (DecisionLog.Entry notice : DecisionLog.record(this, stamped, secondsLeft, freshInstance)) {
                if (notice.alertTag == null) continue;
                if (folded != null && folded.tag == null) folded.tag = notice.alertTag;
                OfferAlerts.clear(this, notice.alertTag);
                OfferNotificationService.readOnScreen(notice.alertTag, entry.facts);
            }
        });
    }

    /**
     * Dasher's question about declining. With no decline of ours under way, only in the window just read. With one
     * under way (its confirmation authority, or its episode): in the window just read when it asks the question; else
     * in Dasher's other windows ({@link #questionElsewhere}); else in the window just read when it shows a way back
     * beside Decline.
     *
     * @param look this read's look at the windows, moments ago
     */
    private Scan confirmationScan(Scan primary, boolean lookForQuestion, Look look) {
        boolean surface = DeclineConfirmation.isSurface(primary.text);
        if (!lookForQuestion) return surface ? primary : null;
        if (surface && DeclineConfirmation.hasPrompt(primary.text)) return primary;
        Scan elsewhere = questionElsewhere(look);
        if (elsewhere != null) return elsewhere;
        return surface ? primary : null;
    }

    /**
     * Dasher's question in Dasher's windows other than the one just read: the newest (front-most) first,
     * {@link #MAX_CONFIRM_WINDOWS} at most, each read to {@link #MAX_CONFIRM_NODES} at most (a question is a few nodes),
     * never the window just read again. A window left unread (one too many, one too big, or one whose root Android
     * would not give) makes this read's look incomplete: the declined offer showing beside it is not taken for the
     * user going back to it.
     */
    private Scan questionElsewhere(Look look) {
        List<AccessibilityWindowInfo> others = new ArrayList<>();
        for (AccessibilityWindowInfo window : look.windows) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || isOwnWindow(window.getId())) continue;
            // The window just read.
            if (window == look.dasherWindow
                    || (look.dasherWindow == null && look.dasherActive && window.isActive())) {
                continue;
            }
            others.add(window);
        }
        // Front-most first; Android lists them so already, and the sort keeps that order among equals.
        Collections.sort(others, (a, b) -> Integer.compare(b.getLayer(), a.getLayer()));
        otherWindowsListed = others.size();
        for (AccessibilityWindowInfo window : others) {
            if (otherWindowsRead >= MAX_CONFIRM_WINDOWS) {
                questionLookIncomplete = true;
                break;
            }
            AccessibilityNodeInfo root = look.roots.containsKey(window) ? look.roots.get(window)
                    : windowRoot(window, true);
            if (root == null) {
                questionLookIncomplete = true;
                continue;
            }
            if (!isDasher(root)) continue;
            otherWindowsRead++;
            Scan candidate = read(root, MAX_CONFIRM_NODES, null);
            candidate.where = "another window of Dasher's (layer " + window.getLayer() + ")";
            if (candidate.truncated) {
                questionLookIncomplete = true;
                continue;
            }
            if (DeclineConfirmation.isSurface(candidate.text)) return candidate;
        }
        return null;
    }

    /**
     * One bounded read of a window, its time counted for the slow-read line.
     *
     * @param stop asked before each node is fetched; when it says so, the read stops, {@link Scan#abandoned}
     */
    private Scan read(AccessibilityNodeInfo root, int maxNodes, BooleanSupplier stop) {
        long started = System.nanoTime();
        CustomerMessageSender.Session send = messageSend;
        boolean collectBack = send != null && (send.returning || send.lastNavWasBridge);
        boolean collectDirections = send != null && (send.returning || send.navigating || send.arriving);
        int displayHeight = send == null ? 0 : display().height();
        Scan scan = Scan.of(root, maxNodes, stop, pruneMaps(), send != null,
                send == null ? "" : send.recipient,
                send == null ? Collections.emptySet() : send.others,
                send == null ? "" : send.text,
                collectBack,
                collectDirections,
                displayHeight);
        readTraversalNanos += System.nanoTime() - started;
        scanNodes += scan.visited;
        remoteFetches += scan.remoteFetches;
        // For the read budget: Dasher's content was read, how slowly it answered, and the maps left unread.
        readContent = true;
        readSlowestFetchMs = Math.max(readSlowestFetchMs, scan.slowestFetchMs);
        readMaps += scan.prunedMaps;
        readMapChildren += scan.prunedChildren;
        if (readPrimary == null) readPrimary = scan;
        return scan;
    }

    /**
     * Whether a read leaves a map's subtree unread ({@link MapNodes}). Not while a decline-error recovery or an
     * automatic acceptance is being verified: Back and Accept go only by a complete read, where a map's own controls
     * (zoom, my location) and anything else drawn inside it count as what they are.
     */
    private boolean pruneMaps() {
        return !declineError.pending() && !autoAcceptWatched;
    }

    /** Partial item/shopping evidence may hold a read, but never authorizes a click by itself. */
    private static boolean anyFact(OfferSnapshot offer) {
        return actionFact(offer) || offer.itemCountApplicable;
    }

    /** Existing offer facts required alongside both controls before a screen may be judged for a tap. */
    private static boolean actionFact(OfferSnapshot offer) {
        return offer.payCents != null || offer.payAtMostCents != null || offer.miles != null || offer.minutes != null
                || offer.stops != null;
    }

    /**
     * What happened to one of the app's own taps. {@link #HELD}: not made yet, because a touch in split screen is
     * still being judged (Offer Filter's half, or Dasher's); it is tried again once it is.
     */
    private enum Tap { TAPPED, REFUSED, TAKEN_OVER, HELD, RULES_CHANGED }

    /**
     * The app's own tap, unless the user touched the screen since this offer's decline began: then the offer is
     * theirs, and nothing is tapped. Checked right before the tap, so a touch in the middle of a read counts too.
     * Its click event, arriving just after, is not mistaken for the user's. While a touch in split screen is being
     * judged, nothing is tapped on the offer being declined.
     *
     * @param minimumScale the bar the tap was decided at
     * @param decidedRules for an offer's first Decline, {@link AutoAccept#rulesKey} of the rules its read decided under
     *     (every minimum, max stops, the switch and the bar), else null: a decline under way stays pinned to its bar
     *     alone, so its question is confirmed under a minimum changed after its first tap, but never past a pause
     */
    private Tap ownTap(AccessibilityNodeInfo node, OfferSnapshot offer, int minimumScale, String decidedRules) {
        // Before the touches are taken: a touch judged the user's is counted before it stops being held.
        boolean held = touchesHeld > 0;
        takeOverIfTouched();
        long now = SystemClock.uptimeMillis();
        if (isTakenOver(offer, now)) return Tap.TAKEN_OVER;
        if (held && declineUnderWay(now) && !offer.contradicts(declinedOffer)) return Tap.HELD;
        // The service stopped (Accessibility turned off, an update) while this read was under way: nothing is tapped.
        if (stopped) {
            lastRefusal = "screen reading stopped";
            return Tap.REFUSED;
        }
        String refusal = clickRefusal(node);
        if (refusal != null) {
            // Nothing is asked of Android, so no echo can come: no echo window opens.
            lastRefusal = refusal;
            return Tap.REFUSED;
        }
        // The rules this tap was decided under, checked again right before it, so a slow read never acts under an
        // obsolete cutoff: a bar changed since (only by the user while a decision is under way), a pause (auto-decline
        // off, or no rule left) saved during the read, or, for a first Decline, any minimum or max stops saved during
        // its read, leaves it untapped, and the offer is judged again under the rules now saved (staleRulesRead).
        FilterSettings current = FilterStore.load(this);
        if (current.minimumScalePercent != minimumScale || !current.enabled || !current.hasAnyRule()
                || (decidedRules != null && !decidedRules.equals(AutoAccept.rulesKey(current)))) {
            return Tap.RULES_CHANGED;
        }
        if (!phoneReadable() || scannerFaulted) {
            lastRefusal = scannerFaulted ? "screen reading faulted" : "the screen went off or locked";
            return Tap.REFUSED;
        }
        ownTapAt = now;
        ownTapTarget = node;
        // For the touch watch and the clicks: a touch from here until OWN_ACTION_ECHO_MS after the call returns is
        // this tap's echo, and so is a click on this node. Each call has a window of its own.
        ownTaps.began(node, now);
        boolean tapped = false;
        try {
            tapped = node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        } finally {
            ownTaps.ended(SystemClock.uptimeMillis(), tapped);
        }
        lastRefusal = tapped ? "" : refusedClick(node);
        return tapped ? Tap.TAPPED : Tap.REFUSED;
    }

    /**
     * Why Android refused a click it was asked for, in fixed words: Dasher redrew the control since the read (the node
     * is gone), or the control is still there, as it now says. One call into Dasher, and only after a refusal.
     */
    private static String refusedClick(AccessibilityNodeInfo node) {
        try {
            if (!node.refresh()) return "Android refused the click: Dasher redrew the control after the read";
            return "Android refused the click: the control is still there (" + (node.isVisibleToUser() ? "visible" : "hidden")
                    + ", " + (node.isEnabled() ? "enabled" : "disabled") + ", "
                    + (hasClickAction(node) ? "clickable" : "not clickable") + ")";
        } catch (RuntimeException unavailable) {
            return "Android refused the click";
        }
    }

    /** Whether Dasher can still be read, as just before a tap: its window is active, or its half of a split screen. */
    private boolean dasherStillReadable(AccessibilityNodeInfo target) {
        int targetId = target == null ? -1 : target.getWindowId();
        boolean visible = knownDasherVisible(targetId);
        if (!visible) lastRefusal = "Dasher's target window is no longer visible (" + hiddenBecause(targetId) + ")";
        return visible;
    }

    /** Why {@link #knownDasherVisible} said no, in fixed words, from Android's list of windows alone (for the log). */
    private String hiddenBecause(int targetId) {
        if (!phoneReadable() || scannerFaulted) return "the screen is off or locked";
        List<AccessibilityWindowInfo> windows;
        try { windows = windowSource.get(); } catch (RuntimeException unavailable) { windows = null; }
        if (windows == null || windows.isEmpty()) return "Android listed no windows";
        AccessibilityWindowInfo activeApp = null;
        AccessibilityWindowInfo target = null;
        for (AccessibilityWindowInfo window : windows) {
            if (window.isActive() && window.getType() == AccessibilityWindowInfo.TYPE_SYSTEM) {
                return "a system surface is active";
            }
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            if (window.isActive()) activeApp = window;
            // As knownDasherVisible: a known Dasher window, the target's own when its ID is real.
            boolean known = dasherWindowIds.contains(window.getId())
                    || (!realWindowId(window.getId()) && window == lastReadableWindow);
            if (known && (!realWindowId(targetId) || window.getId() == targetId)) target = window;
        }
        if (target == null) return "its window is no longer listed as Dasher's";
        if (activeApp == null) return "no app window is active";
        String cover = SplitWindows.covered(windows, target, target == activeApp ? null : activeApp);
        return cover != null ? cover : "another app's window is active";
    }

    /** Window metadata only: never asks an app's UI thread for a root, including on the notification main thread. */
    private boolean knownDasherVisible(int targetId) {
        if (!phoneReadable() || scannerFaulted) return false;
        android.os.PowerManager power = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        if (power != null && !power.isInteractive()) return false;
        List<AccessibilityWindowInfo> windows;
        try { windows = windowSource.get(); } catch (RuntimeException unavailable) { return false; }
        if (windows == null) return false;
        AccessibilityWindowInfo activeApp = null;
        boolean split = false;
        for (AccessibilityWindowInfo window : windows) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) split = true;
            if (window.isActive() && window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) activeApp = window;
            if (window.isActive() && window.getType() == AccessibilityWindowInfo.TYPE_SYSTEM) return false;
        }
        for (AccessibilityWindowInfo window : windows) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            boolean known = dasherWindowIds.contains(window.getId())
                    || (!realWindowId(window.getId()) && window == lastReadableWindow);
            if (!known || (realWindowId(targetId) && window.getId() != targetId)) continue;
            if (window == activeApp && activeWindowUncovered(windows, window)) return true;
            if (split && activeApp != null && SplitWindows.covered(windows, window, activeApp) == null) return true;
        }
        return false;
    }

    /** Active Dasher may omit bounds. Keep foreground behavior then, but never guess around a keyboard/system layer. */
    private static boolean activeWindowUncovered(List<AccessibilityWindowInfo> windows,
                                                 AccessibilityWindowInfo active) {
        Rect bounds = new Rect();
        active.getBoundsInScreen(bounds);
        if (!bounds.isEmpty()) return SplitWindows.covered(windows, active, null) == null;
        for (AccessibilityWindowInfo window : windows) {
            int type = window.getType();
            if (type == AccessibilityWindowInfo.TYPE_INPUT_METHOD || type == AccessibilityWindowInfo.TYPE_SYSTEM) {
                return false;
            }
        }
        return true;
    }

    /** One look at the windows: what it found, before anything is published. */
    private static final class Look {
        /** Whether a window is active: its root was read, or it is one of Offer Filter's own (not asked for). */
        final boolean activeKnown;
        /** Whether Dasher's window is the active one. */
        final boolean dasherActive;
        /** Dasher's window to read: the active one, or Dasher's half of a split screen; null when neither. */
        final AccessibilityNodeInfo dasherRoot;
        /** The window that root is in, when Android listed it. */
        final AccessibilityWindowInfo dasherWindow;
        /** Whether Android's split-screen divider is listed. */
        final boolean split;
        /** Whether the screen is split with a window of Dasher's in it, shown to us or not. */
        final boolean dasherBeside;
        /** The windows Android listed (empty when it would not say). */
        final List<AccessibilityWindowInfo> windows;
        /** The roots this look already fetched, by listed window: not asked for again. */
        final java.util.Map<AccessibilityWindowInfo, AccessibilityNodeInfo> roots;
        /** The active application window, as listed; null when none is. */
        final AccessibilityWindowInfo activeApp;
        /** Why Dasher's half beside the active app is not really in view ({@link SplitWindows#covered}), or null. */
        final String covered;

        Look(boolean activeKnown, boolean dasherActive, AccessibilityNodeInfo dasherRoot,
             AccessibilityWindowInfo dasherWindow, boolean split, boolean dasherBeside,
             List<AccessibilityWindowInfo> windows,
             java.util.Map<AccessibilityWindowInfo, AccessibilityNodeInfo> roots, AccessibilityWindowInfo activeApp,
             String covered) {
            this.activeKnown = activeKnown;
            this.dasherActive = dasherActive;
            this.dasherRoot = dasherRoot;
            this.dasherWindow = dasherWindow;
            this.split = split;
            this.dasherBeside = dasherBeside;
            this.windows = windows;
            this.roots = roots;
            this.activeApp = activeApp;
            this.covered = covered;
        }
    }

    /**
     * Where Dasher can be read, as Android's windows show it now. Dasher's window is the active one, or Dasher's half
     * of a split screen while another app's half is the active window. While the shade, recents or any other system
     * surface is in front, nothing: Dasher is left alone then, as when it is off screen. With the screen not split,
     * only the active window's root is asked for. Offer Filter's own windows are known by their IDs, so their roots are
     * not asked for again.
     *
     * <p>Publishes nothing. {@code onScanner}: called on the scanner thread, so it may count the roots it asks for
     * and remember Offer Filter's own windows; otherwise (the notification path) it changes nothing at all.
     *
     * @param stop asked before each step (each a call into Android or Dasher); when it says so, the look stops
     * @return null when {@code stop} stopped it
     */
    private Look see(boolean onScanner, BooleanSupplier stop) {
        if (!phoneReadable()) return new Look(true, false, null, null, false, false,
                Collections.emptyList(), new java.util.IdentityHashMap<>(), null, "screen off or locked");
        List<AccessibilityWindowInfo> listed;
        long started = System.nanoTime();
        try {
            listed = windowSource.get();
        } catch (RuntimeException unavailable) {
            listed = null;
        }
        if (onScanner) readWindowsNanos += System.nanoTime() - started;
        if (listed == null) listed = Collections.emptyList();
        java.util.Map<AccessibilityWindowInfo, AccessibilityNodeInfo> roots = new java.util.IdentityHashMap<>();
        boolean split = false;
        AccessibilityWindowInfo activeApp = null;
        for (AccessibilityWindowInfo window : listed) {
            if (stop != null && stop.getAsBoolean()) return null;
            if (window.getType() == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) split = true;
            if (activeApp == null && window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && window.isActive()) {
                activeApp = window;
            }
        }
        if (stop != null && stop.getAsBoolean()) return null;
        for (AccessibilityWindowInfo window : listed) {
            if (window.isActive() && window.getType() == AccessibilityWindowInfo.TYPE_SYSTEM) {
                return new Look(true, false, null, null, split, false, listed, roots, activeApp,
                        "a system surface is active");
            }
        }
        boolean activeOurs = activeApp != null && isOwnWindow(activeApp.getId());
        boolean activeOther = activeApp != null && otherWindows.contains(activeApp.getId());
        AccessibilityNodeInfo activeRoot = activeOurs || activeOther ? null
                : activeApp == null ? activeRoot(onScanner) : windowRoot(activeApp, onScanner);
        if (activeRoot == null && !activeOurs && !activeOther) activeRoot = activeRoot(onScanner);
        boolean activeKnown = activeOurs || activeOther || activeRoot != null;
        boolean dasherActive = isDasher(activeRoot);
        // The active window may have changed between the list and the root: the root is the listed window's only
        // when their IDs agree.
        boolean activeRootListed = activeApp != null && activeRoot != null && sameWindow(activeRoot, activeApp);
        if (activeRootListed) roots.put(activeApp, activeRoot);
        if (!split) {
            // Full screen: Dasher is readable only as the active window.
            return new Look(activeKnown, dasherActive, dasherActive ? activeRoot : null,
                    dasherActive && activeRootListed ? activeApp : null, false, false, listed, roots, activeApp,
                    null);
        }
        AccessibilityWindowInfo otherActive = null;
        AccessibilityWindowInfo dasher = null;
        AccessibilityNodeInfo dasherWindowRoot = null;
        for (AccessibilityWindowInfo window : listed) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            if (stop != null && stop.getAsBoolean()) return null;
            AccessibilityNodeInfo root = isOwnWindow(window.getId()) || otherWindows.contains(window.getId()) ? null
                    : window == activeApp && activeRootListed ? activeRoot : windowRoot(window, onScanner);
            if (root != null) roots.put(window, root);
            if (!isDasher(root)) {
                if (window.isActive() && otherActive == null) otherActive = window;
                continue;
            }
            // The active Dasher window first, else the one in front.
            if (dasher == null || (window.isActive() && !dasher.isActive())
                    || (window.isActive() == dasher.isActive() && window.getLayer() > dasher.getLayer())) {
                dasher = window;
                dasherWindowRoot = root;
            }
        }
        // Beside the app the user is in, Dasher's half is read only while it is really in view: that app's window is
        // the other half (not recent apps, a pop-up or a window over Dasher's), and no keyboard or system surface
        // covers it.
        String covered = dasher != null && !dasherActive && otherActive != null
                ? SplitWindows.covered(listed, dasher, otherActive) : null;
        AccessibilityWindowInfo shown = dasher != null && (dasherActive || (otherActive != null && covered == null))
                ? dasher : null;
        AccessibilityNodeInfo dasherRoot = dasherActive ? activeRoot : shown == null ? null : dasherWindowRoot;
        return new Look(activeKnown, dasherActive, dasherRoot, shown, true, dasher != null, listed, roots, activeApp,
                covered);
    }

    /**
     * Looks at the windows ({@link #see}) and publishes what it found ({@link #screen}, and a sighting of Dasher
     * beside). The area is where Dasher is on screen, for the filter tab: its window's bounds (half the screen when
     * split), or the whole screen when Android does not say; null when Dasher is not on screen. Scanner thread only.
     */
    private Look look() {
        return look(null);
    }

    /**
     * As {@link #look()}, stopping at its next step when {@code stop} says so.
     *
     * @return null when stopped: nothing published
     */
    private Look look(BooleanSupplier stop) {
        long now = SystemClock.uptimeMillis();
        lastLookAt = now;
        Look seen = see(true, stop);
        if (seen == null) return null;
        lastLookWindows = windowsSignature(seen.windows);
        lastReturnSignature = returnSignature(seen.windows);
        scanWindows = Math.max(scanWindows, seen.windows.size());
        for (java.util.Map.Entry<AccessibilityWindowInfo, AccessibilityNodeInfo> listed : seen.roots.entrySet()) {
            if (isDasher(listed.getValue())) rememberDasher(listed.getKey().getId());
        }
        Rect area = null;
        if (seen.dasherWindow != null) {
            Rect bounds = new Rect();
            seen.dasherWindow.getBoundsInScreen(bounds);
            if (!bounds.isEmpty()) area = bounds;
        }
        // The bounds of Dasher's own window: in split screen, only then is a touch known to be on its half or not.
        boolean bounded = area != null;
        if (area == null && seen.dasherActive) area = display();
        lastReadableWindow = seen.dasherWindow;
        // Split: whether the other half is Offer Filter's own (its window, known by ID or by the root just read).
        boolean oursBeside = false;
        if (seen.split) {
            for (AccessibilityWindowInfo window : seen.windows) {
                if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && window != seen.dasherWindow
                        && ownerOf(window, seen) == SplitWindows.Owner.OURS) {
                    oursBeside = true;
                }
            }
        }
        Screen next = new Screen(true, seen.dasherRoot != null, area, seen.split, bounded, oursBeside);
        if (!next.equals(screen)) screen = next;
        readWin = SplitWindows.field(seen.windows, window -> ownerOf(window, seen), display());
        DashSummary.window(this, readWin);
        noteCover(seen.covered == null ? "" : seen.covered);
        noteBackToMapLook(seen);
        return seen;
    }

    /**
     * Once per change: why Dasher's half beside the active app is left unread (the keyboard, a system surface or
     * another window over it), and when it is in view again.
     */
    private void noteCover(String cover) {
        if (cover.equals(coverNoted)) return;
        String was = coverNoted;
        coverNoted = cover;
        String win = readWin;
        if (!cover.isEmpty()) {
            DiagnosticLog.log(this, "split", "Dasher's half not read: " + cover + " (" + win + ")");
        } else if (!was.isEmpty()) {
            DiagnosticLog.log(this, "split", "Dasher's half in view again (" + win + ")");
        }
    }

    /** The display, as this service's resources give it (widened to the windows by {@link SplitWindows#field}). */
    private Rect display() {
        android.util.DisplayMetrics display = getResources().getDisplayMetrics();
        return new Rect(0, 0, display.widthPixels, display.heightPixels);
    }

    /** One of Dasher's windows, by ID, for the log's window field: a bounded set, as for Offer Filter's own. */
    private void rememberDasher(int windowId) {
        if (!realWindowId(windowId) || dasherWindowIds.contains(windowId)) return;
        if (dasherWindowIds.size() >= MAX_OWN_WINDOWS) dasherWindowIds.clear();
        dasherWindowIds.add(windowId);
    }

    /** Whose a listed application window is, from this look's roots, else from the windows known by ID. */
    private SplitWindows.Owner ownerOf(AccessibilityWindowInfo window, Look seen) {
        if (window == seen.activeApp && seen.dasherActive) return SplitWindows.Owner.DASHER;
        AccessibilityNodeInfo root = seen.roots.get(window);
        if (root == null) return knownOwner(window);
        if (isDasher(root)) return SplitWindows.Owner.DASHER;
        return getPackageName().contentEquals(nonNull(root.getPackageName())) ? SplitWindows.Owner.OURS
                : SplitWindows.Owner.OTHER;
    }

    /** Whose a listed application window is, by its ID alone (any thread): Dasher's, Offer Filter's, or another's. */
    private SplitWindows.Owner knownOwner(AccessibilityWindowInfo window) {
        int id = window.getId();
        if (isOwnWindow(id)) return SplitWindows.Owner.OURS;
        if (realWindowId(id) && dasherWindowIds.contains(id)) return SplitWindows.Owner.DASHER;
        return SplitWindows.Owner.OTHER;
    }

    /**
     * The active window's root, asked for when Android lists no active application window (or would not give the
     * listed one's): whose it is is not known, so the root alone is asked for, nothing below it. On the scanner
     * thread, counted, and remembered if it is Offer Filter's own.
     */
    private AccessibilityNodeInfo activeRoot(boolean onScanner) {
        return fetchRoot(null, ROOT_IDENTITY, onScanner);
    }

    /**
     * A listed window's root. A window known to be Dasher's comes with the prefetch of the read under way (an offer's
     * read asks for its nodes all at once, as always; a routine read lets Dasher's UI thread break off); any other
     * window's, another app's included, is asked for alone, only to learn whose it is. On the scanner thread, counted,
     * and remembered if it is Offer Filter's own.
     */
    private AccessibilityNodeInfo windowRoot(AccessibilityWindowInfo window, boolean onScanner) {
        int id = window.getId();
        boolean dasher = realWindowId(id) ? dasherWindowIds.contains(id) : window == lastReadableWindow;
        AccessibilityNodeInfo root = fetchRoot(window, dasher ? rootPrefetch : ROOT_IDENTITY, onScanner);
        // A window not known yet that turns out to be Dasher's, for a read taken at once (an offer's, perhaps, in a new
        // window announced only by Android's list): asked for again with Dasher's nodes, all at once, so its first read
        // is not one call into Dasher per node. Once only: it is known by its ID from now on (a window Android gave no
        // ID could not be, so it is not asked twice).
        if (!dasher && onScanner && rootPrefetch == ROOT_FOR_OFFER && realWindowId(id) && isDasher(root)) {
            AccessibilityNodeInfo again = fetchRoot(window, rootPrefetch, true);
            if (again != null) root = again;
        }
        return root;
    }

    /** A root from Android ({@code window} null: the active window's), with that prefetch. */
    private AccessibilityNodeInfo fetchRoot(AccessibilityWindowInfo window, int prefetch, boolean onScanner) {
        long started = System.nanoTime();
        long startedMs = SystemClock.uptimeMillis();
        java.util.function.IntConsumer hook = rootFetchForTests;
        if (hook != null && onScanner) hook.accept(prefetch);
        AccessibilityNodeInfo root = null;
        if (onScanner) {
            if (prefetch == ROOT_IDENTITY) {
                identityRootFetches++;
            } else if ((prefetch & AccessibilityNodeInfo.FLAG_PREFETCH_UNINTERRUPTIBLE) != 0) {
                uninterruptibleRootFetches++;
            }
        }
        try { root = window == null ? getRootInActiveWindow(prefetch) : window.getRoot(prefetch); }
        catch (IllegalStateException | IllegalArgumentException unsupportedPrefetch) { /* Fall back below. */ }
        if (root == null) root = window == null ? getRootInActiveWindow() : window.getRoot();
        if (onScanner) {
            long elapsed = System.nanoTime() - started;
            readRootNanos += elapsed;
            if (elapsed >= 2_000_000) remoteFetches++;
            rootFetches++;
            readSlowestFetchMs = Math.max(readSlowestFetchMs, SystemClock.uptimeMillis() - startedMs);
            if (root != null) rememberIfOwn(root, window == null ? root.getWindowId() : window.getId());
        }
        return root;
    }

    private void rememberIfOwn(AccessibilityNodeInfo root, int windowId) {
        if (!realWindowId(windowId)) return;
        if (isDasher(root)) { rememberDasher(windowId); return; }
        Set<Integer> set = getPackageName().contentEquals(nonNull(root.getPackageName())) ? ownWindows : otherWindows;
        if (set.size() >= MAX_OWN_WINDOWS) set.clear();
        set.add(windowId);
    }

    private boolean isOwnWindow(int windowId) {
        return realWindowId(windowId) && ownWindows.contains(windowId);
    }

    /** Whether a root is in that window, as far as their IDs say (a stand-in without one is taken to be). */
    private static boolean sameWindow(AccessibilityNodeInfo root, AccessibilityWindowInfo window) {
        int id = root.getWindowId();
        return !realWindowId(id) || id == window.getId();
    }

    /** Android's IDs for real windows; tests and stand-ins have none (-1). */
    private static boolean realWindowId(int windowId) {
        return windowId >= 0 && windowId != Integer.MAX_VALUE;
    }

    private static CharSequence nonNull(CharSequence text) {
        return text == null ? "" : text;
    }

    private static boolean isDasherPackage(CharSequence packageName) {
        return packageName != null && DASHER_PACKAGE.contentEquals(packageName);
    }

    private static boolean isDasher(AccessibilityNodeInfo node) {
        return node != null && isDasherPackage(node.getPackageName());
    }

    private static boolean hasClickAction(AccessibilityNodeInfo node) {
        return node.isClickable()
                || node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
    }

    /** The nearest visible, enabled, clickable node at or above a label. */
    private static AccessibilityNodeInfo clickTarget(AccessibilityNodeInfo node) {
        for (int depth = 0; depth < MAX_CLICK_TARGET_ANCESTORS && node != null; depth++, node = node.getParent()) {
            if (node.isVisibleToUser() && node.isEnabled() && hasClickAction(node)) return node;
        }
        return null;
    }

    /** Why a node cannot be clicked at all (nothing is then asked of Android), or null when it can. */
    private static String clickRefusal(AccessibilityNodeInfo node) {
        if (node == null) return "no control";
        if (!isDasher(node)) return "not Dasher's";
        if (!node.isEnabled()) return "not enabled";
        if (!node.isVisibleToUser()) return "not visible";
        if (!hasClickAction(node)) return "not clickable";
        return null;
    }

    /** The last other screen captured (navigation aside), and when. */
    private int lastOtherScreen;
    private long lastOtherScreenAt;
    /** When the last navigation screen was captured. */
    private long lastNavigationAt = NEVER;
    /** A screen whose only change is a number (a countdown, an ETA) is kept at most this often. */
    static final long SAME_SCREEN_MS = 60_000;
    /** Turn-by-turn navigation, whatever its words and numbers, is kept at most this often. */
    static final long NAVIGATION_SCREEN_MS = 60_000;

    /**
     * With capture on, one line per distinct other Dasher screen (at most one a second): its words, as read, into
     * the screens log. Numbers alone changing (a clock ticking) does not make a new screen more than once a minute.
     * Turn-by-turn navigation ({@link DasherScene#showsNavigation}: its speed and a distance) changes its words at
     * every turn, so it is kept at most once a minute whatever it says, on a budget of its own: it never holds back
     * another screen (the pickup leg after an Accept), and in the log it never pushes one of the last 30 minutes out
     * ({@link DiagnosticLog#logNavigation}). Only while a dash is on, or within {@link #CAPTURE_AFTER_OFFER_MS} of
     * the last offer read; and a payment, account or earnings screen is never kept, not even masked (one line says
     * so, at most once a minute: {@link DiagnosticLog#NOT_KEPT}).
     */
    private boolean captureOtherScreen(Scan scan, long now, String kind) {
        if (!DiagnosticLog.isEnabled(this)) return false;
        boolean afterOffer = offerReadAt != NEVER && now - offerReadAt < CAPTURE_AFTER_OFFER_MS;
        if (!afterOffer && !Dashing.on(this)) return false;
        if (DasherScene.showsNavigation(withParts(scan))) {
            if (lastNavigationAt != NEVER && now - lastNavigationAt < NAVIGATION_SCREEN_MS) return false;
            lastNavigationAt = now;
            Supplier<String> labels = labelsLine(kind, scan, true);
            String tail = " " + readWin + (lastLoadLine.isEmpty() ? "" : " | " + lastLoadLine);
            DiagnosticLog.logNavigation(this, () -> {
                String line = labels.get();
                return DiagnosticLog.NOT_KEPT.equals(line) ? line : line + tail;
            });
            return true;
        }
        // Its words, digits and a trailing ".", "!", "?" or "…" aside: Dasher's animated "Finding offers." /
        // "Finding offers..." is one screen, not a new line every second pushing every other screen out of the log.
        int words = (unpunctuated(scan.text) + "|" + unpunctuated(scan.metricParts)).replaceAll("[0-9]", "#")
                .hashCode();
        long since = now - lastOtherScreenAt;
        if (since < 1000 || (words == lastOtherScreen && since < SAME_SCREEN_MS)) return false;
        lastOtherScreen = words;
        lastOtherScreenAt = now;
        Supplier<String> line = labelsLine(kind, scan, false);
        String win = readWin;
        DiagnosticLog.logScreen(this, () -> {
            String labels = line.get();
            return DiagnosticLog.NOT_KEPT.equals(labels) ? labels : labels + " " + win;
        });
        return true;
    }

    private static final java.util.regex.Pattern TRAILING_PUNCTUATION = java.util.regex.Pattern.compile("[.!?…]+$");

    /** Labels without their trailing punctuation, for telling one screen from another. */
    private static String unpunctuated(List<String> labels) {
        StringBuilder out = new StringBuilder();
        for (String label : labels) {
            out.append(TRAILING_PUNCTUATION.matcher(label).replaceAll("")).append('\u001f');
        }
        return out.toString();
    }

    /** A read's labels and the metric parts joined from its sibling nodes ("0.4", "mi" read "0.4 mi"). */
    private static List<String> withParts(Scan scan) {
        List<String> labels = new ArrayList<>(scan.text);
        labels.addAll(scan.metricParts);
        return labels;
    }

    /**
     * The steps the acceptance tracker noted: each onto its offer's history line (on the main thread, after that
     * line) and into the log; an acceptance is recorded ({@link #recordAcceptance}), and an unrecognised screen after
     * an offer goes to the screens log. Nothing is learned from any of them. Then the tracker's next deadline is set.
     */
    private void applyNotes() {
        for (AcceptedOfferTracker.Note note : acceptedTracker.takeNotes()) {
            // An offer gone as an accepted one goes, during a delivery (0.6.98): its customer, once Dasher names them,
            // gets the order acknowledgement.
            if (note.accepted != null || note.kind == DecisionLog.StepKind.NOT_LEARNED) {
                messageTracker.noteOrderAccepted(SystemClock.uptimeMillis(), freshOfferAt);
            }
            if (note.accepted != null) {
                recordAcceptance(note.accepted, note.detail);
                continue;
            }
            if (note.kind == DecisionLog.StepKind.DECLINE_COUNTED && note.line != null) {
                // A decline by hand can raise Autopilot's bar just above that offer (0.6.37), as an accept holds it:
                // the plan reads the line with its step, and commits only at the next safe point.
                OfferSnapshot line = note.line;
                String said = note.detail;
                onMain(() -> {
                    DecisionLog.markStep(this, line, DecisionLog.StepKind.DECLINE_COUNTED, said, STEP_WINDOW_MS);
                    AutopilotRuntime.requestPlan(this, AutopilotRuntime.Trigger.DECLINED);
                });
            } else {
                step(note.line, note.kind, note.detail);
            }
            DiagnosticLog.log(this, "outcome", note.line.summary() + ": " + note);
            if (note.screen != null) {
                List<String> screen = new ArrayList<>(note.screen);
                // What kind of screen it was, in fixed words, for the summary (0.6.99: accepts went uncounted after
                // a screen no report could show).
                DashSummary.unclearAfterOffer(this, "in front " + (lastDasherClass == null ? "unknown" : lastDasherClass)
                        + "; screen " + DasherScreen.read(screen).kind.name().toLowerCase(java.util.Locale.US)
                        + ", progress " + AcceptedOfferTracker.progressKind(screen)
                        + ", labels " + screen.size()
                        + (messageSend != null ? ", a dash step under way" : ""));
                DiagnosticLog.logScreen(this, () -> PersonalText.accountScreen(screen) ? DiagnosticLog.NOT_KEPT
                        : "after an offer left, neither a delivery nor the wait for offers: labels="
                                + PersonalText.kept(screen));
            }
        }
        scanner.removeCallbacks(aftermathTick);
        long due = acceptedTracker.nextDeadline();
        if (due >= 0 && !stopped) scanner.postAtTime(aftermathTick, Math.max(due, SystemClock.uptimeMillis()));
    }

    /**
     * A decline requested through Dasher's notification lately: the offer watched is never taken as accepted without
     * a tap (Dasher's decline question is already never taken as the user's then).
     */
    private void noteNotificationDecline() {
        if (OfferNotificationService.declineActionWithin(NOTIFICATION_DECLINE_MS)) {
            acceptedTracker.declineRequestedElsewhere();
        }
    }

    /** An outcome step onto an offer's history line, on the main thread after that line. */
    private void step(OfferSnapshot line, DecisionLog.StepKind kind, String detail) {
        if (line == null) return;
        onMain(() -> DecisionLog.markStep(this, line, kind, detail, STEP_WINDOW_MS));
    }

    /**
     * Seconds left on the offer's countdown: a label that is only the countdown ("0:35"), or Accept with it ("Accept
     * 0:30"); -1 when none shows.
     */
    static int countdown(List<String> labels) {
        int seconds = OfferEvidence.secondsLeft(labels);
        if (seconds >= 0) return seconds;
        for (String label : labels) {
            if (!OfferControls.isButton(label, "accept")) continue;
            java.util.regex.Matcher clock = java.util.regex.Pattern.compile("(\\d{1,2}):([0-5]\\d)")
                    .matcher(OfferEvidence.normalize(label));
            if (clock.find()) {
                int value = Integer.parseInt(clock.group(1)) * 60 + Integer.parseInt(clock.group(2));
                if (value <= 60) return value;
            }
        }
        return -1;
    }

    private void diagnostic(String phase, Scan scan, OfferSnapshot offer, OfferRule.Decision decision) {
        if (!DiagnosticLog.isEnabled(this)) return;
        // Where Dasher was (its half, which window is active, how much of the screen it has): a change, such as the
        // user touching Dasher's half, writes a new line.
        String signature = phase
                + "|" + (offer == null ? "" : offer.fingerprint())
                + "|" + (decision == null ? "" : decision.summary())
                + "|" + (scan.accept != null)
                + "|" + (scan.decline != null)
                + " " + readWin;
        if (signature.equals(lastDiagnosticSignature)) return;
        lastDiagnosticSignature = signature;
        DiagnosticLog.log(this, DiagnosticLog.SCREEN_SOURCE, labelsLine(signature, scan, false));
    }

    /**
     * "{@code head} labels=[…] metricParts=[…]" for a log, built and masked ({@link PersonalText}) on the log's own
     * thread from copies taken here, so the screen reader never waits for it. Decisions use the raw labels. A
     * payment, account or earnings screen gives {@link DiagnosticLog#NOT_KEPT} alone: none of its words are kept. An
     * offer drawn above Dasher's own screen keeps its labels down to its Accept when such a word shows only below it
     * ({@link PersonalText#offerPart}, 0.6.30), with a note naming the word in place of the rest and no metric parts.
     *
     * @param navigation whether the screen is known to be turn-by-turn navigation, whose streets are masked too (else
     *     the log's thread tells from the labels)
     */
    private Supplier<String> labelsLine(String head, Scan scan, boolean navigation) {
        return labelsLine(head, scan, navigation, dasherOnDelivery(this));
    }

    /**
     * {@link #labelsLine(String, Scan, boolean)}, {@code delivery} whether a delivery is under way: then a screen with
     * a control named exactly "Directions" (the drop-off screen, 0.6.11) is kept, masked, as a recognized one is. For
     * the log only: it is no evidence of any scene and counts nothing.
     */
    private static Supplier<String> labelsLine(String head, Scan scan, boolean navigation, boolean delivery) {
        List<String> text = new ArrayList<>(scan.text);
        List<String> parts = new ArrayList<>(scan.metricParts);
        // An unrecognised screen keeps no word, only counts from the read already made (no call into Dasher).
        String counts = "; nodes " + scan.visited + ", clickable " + scan.clickable + ", with text " + text.size();
        return () -> {
            List<String> shown = PersonalText.offerPart(text);
            if (shown == null || PersonalText.accountScreen(parts)) return DiagnosticLog.NOT_KEPT;
            boolean cut = shown.size() < text.size();
            List<String> metrics = cut ? new ArrayList<>() : parts;
            List<String> all = new ArrayList<>(shown);
            all.addAll(metrics);
            boolean recognized = cut ? PersonalText.recognizedOfferPart(shown, text)
                    : PersonalText.recognizedDashScreen(all);
            if (!recognized && !(delivery && PersonalText.namesDirections(shown))) {
                return PersonalText.UNKNOWN_NOT_KEPT + counts;
            }
            boolean streets = navigation || DasherScene.showsNavigation(all);
            List<String> labels = new ArrayList<>(shown);
            if (cut) {
                labels.add(PersonalText.notKeptNote(PersonalText.accountWord(text.subList(shown.size(), text.size())),
                        true));
            }
            return head + " labels=" + PersonalText.mask(labels, streets) + " metricParts="
                    + PersonalText.mask(metrics, streets);
        };
    }

    /** The last status, shown on the main page: set on the main thread, in order with the notification path's. */
    private void status(String message) {
        if (message.equals(lastStatus)) return;
        lastStatus = message;
        DiagnosticLog.log(this, "status", message);
        onMain(() -> FilterStore.setLastStatus(this, message));
    }

    // ---- Values handed between threads ----

    /**
     * What a click event said, taken on the main thread as it came (Android recycles the event afterwards): its text,
     * its description and its node, whose surroundings the scanner reads.
     */
    private static final class Click {
        final List<String> text;
        final String description;
        final AccessibilityNodeInfo source;
        final long at;

        private Click(List<String> text, String description, AccessibilityNodeInfo source, long at) {
            this.text = text;
            this.description = description;
            this.source = source;
            this.at = at;
        }

        /**
         * @param at when the event reached the service (uptime); the click's own time is used when Android gives it,
         *     so a busy main thread never makes Offer Filter's own tap look like a later one of the user's
         */
        static Click of(AccessibilityEvent event, long at) {
            long when = event.getEventTime();
            if (when > 0 && when <= at) at = when;
            List<String> text = new ArrayList<>();
            for (CharSequence label : event.getText()) addTapLabel(text, label);
            CharSequence description = event.getContentDescription();
            AccessibilityNodeInfo source = null;
            try {
                Runnable hook = clickSourceForTests;
                if (hook != null) hook.run();
                source = event.getSource();
            } catch (RuntimeException unavailable) {
                // The click still counts by its text.
            }
            return new Click(text, description == null ? "" : OfferEvidence.normalize(description.toString()), source,
                    at);
        }

        /**
         * What the click was on, for the log: its node's class and a fixed action category (an Accept or a Decline
         * control, by the words its event or node holds), never a label: click diagnostics keep only shape and action
         * category, never event, ancestor or child text (PRIVACY.md). Only what the event and its node already hold:
         * nothing is asked of Dasher.
         */
        String shape() {
            List<String> words = new ArrayList<>(text);
            words.add(description);
            String kind = "";
            if (source != null) {
                try {
                    CharSequence name = source.getClassName();
                    if (name != null) kind = name.toString().substring(name.toString().lastIndexOf('.') + 1);
                    if (source.getText() != null) words.add(source.getText().toString());
                    if (source.getContentDescription() != null) words.add(source.getContentDescription().toString());
                } catch (RuntimeException gone) {
                    // Named by what was read before the node went away.
                }
            }
            boolean accept = false;
            boolean decline = false;
            for (String word : words) {
                accept |= OfferControls.isButton(word, "accept");
                decline |= OfferControls.isButton(word, "decline");
            }
            String category = accept == decline ? "" : accept ? ", Accept" : ", Decline";
            return (kind.isEmpty() ? "a control" : kind) + category + (source == null ? ", no node" : "");
        }
    }

    /** A click still to be read around (scanner thread), and how often that was tried. */
    private static final class LateClick {
        final Click click;
        int tries;

        LateClick(Click click) {
            this.click = click;
        }
    }

    /** What a look at the windows found, for any thread. */
    private static final class ErrorAttempt {
        final long generation, actions, at;
        /** The bar the request was made at. */
        final int scale;
        final boolean confirmation;
        volatile boolean accepted;
        /** The first validated toast timestamp; no message or Android event is retained. */
        final AtomicLong errorAt = new AtomicLong(-1);
        /** Scanner-owned: each latched signal is applied at most once, including while a read is under way. */
        boolean errorConsumed;
        ErrorAttempt(long generation, long actions, int scale, long at, boolean confirmation) {
            this.generation = generation; this.actions = actions; this.scale = scale; this.at = at;
            this.confirmation = confirmation;
        }
    }

    private static final class Screen {
        static final Screen UNKNOWN = new Screen(false, false, null, false, false);
        /** A look that failed: as Dasher not on screen. */
        static final Screen NOT_SHOWN = new Screen(true, false, null, false, false);
        /** Whether the service has looked at all since it connected. */
        final boolean known;
        /** Whether Dasher can be read: its window is active, or its half of a split screen while ours is active. */
        final boolean dasherReadable;
        /** Where Dasher is on screen, or null when it is not. */
        final Rect area;
        /** Whether Android's split-screen divider is listed. */
        final boolean split;
        /** Whether {@link #area} is the bounds of Dasher's own window (not the whole display, for want of them). */
        final boolean bounded;
        /**
         * Split, with one of Offer Filter's own windows in the other half (its mascot is there: no tab over Dasher).
         * Split beside another app (a map, say), the tab shows over Dasher's half.
         */
        final boolean oursBeside;

        Screen(boolean known, boolean dasherReadable, Rect area, boolean split, boolean bounded) {
            this(known, dasherReadable, area, split, bounded, split);
        }

        Screen(boolean known, boolean dasherReadable, Rect area, boolean split, boolean bounded, boolean oursBeside) {
            this.known = known;
            this.dasherReadable = dasherReadable;
            this.area = area == null ? null : new Rect(area);
            this.split = split;
            this.bounded = bounded && area != null;
            this.oursBeside = split && oursBeside;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Screen)) return false;
            Screen that = (Screen) other;
            return known == that.known && dasherReadable == that.dasherReadable && split == that.split
                    && bounded == that.bounded && oursBeside == that.oursBeside
                    && (area == null ? that.area == null : area.equals(that.area));
        }

        @Override public int hashCode() {
            return (known ? 1 : 0) + (dasherReadable ? 2 : 0) + (split ? 4 : 0) + (area == null ? 0 : area.hashCode());
        }
    }

    /** The offer the user took over, and when (uptime); {@link #NONE} for none. */
    private static final class Takeover {
        static final Takeover NONE = new Takeover(OfferSnapshot.UNKNOWN, 0);
        final OfferSnapshot offer;
        final long at;
        final DecisionLog.Action action;

        Takeover(OfferSnapshot offer, long at) {
            this(offer, at, DecisionLog.Action.USER_TOOK_OVER);
        }

        Takeover(OfferSnapshot offer, long at, DecisionLog.Action action) {
            this.offer = offer;
            this.at = at;
            this.action = action;
        }

        boolean covers(OfferSnapshot facts, long now) {
            return at != 0 && now - at < TAKEOVER_MS && !facts.contradicts(offer);
        }
    }

    /** What the tab, the guide, the Back to map chip and the customer message prompt card are given. */
    private static final class OverlayState {
        final Rect area;
        final boolean split;
        /** Split with Offer Filter's own window in the other half: its mascot is there, so no tab over Dasher. */
        final boolean oursBeside;
        final DasherScene scene;
        /** The offer on screen passes (KEEP) or needs review (REVIEW), as decided: the slim bar's tint; else null. */
        final OfferRule.Result verdict;
        /** The offer on screen's score for the tag beside the bar, -1 for none; and whether the app declines it. */
        final int score;
        final boolean declining;
        /** The Back to map chip shows. */
        final boolean backToMap;
        /** Dasher's events counted as the read that wants the chip began; -1 without the chip. */
        final long chipEvents;
        /** Current customer delivery lifecycle message suggestion, or null. */
        final CustomerMessages.Prompt messagePrompt;
        /** Dasher's events counted as the read that produced the prompt began; -1 without one. */
        final long promptEvents;
        /** The store Dasher's directions head to on the way to a pickup (0.6.88), "" for none. */
        final String pickupStore;

        OverlayState(Rect area, boolean split, boolean oursBeside, DasherScene scene, OfferRule.Result verdict,
                     int score, boolean declining, boolean backToMap, long chipEvents,
                     CustomerMessages.Prompt messagePrompt, long promptEvents, String pickupStore) {
            this.area = area == null ? null : new Rect(area);
            this.split = split;
            this.oursBeside = split && oursBeside;
            this.scene = scene;
            this.verdict = verdict;
            this.score = score;
            this.declining = declining;
            this.backToMap = backToMap;
            this.chipEvents = chipEvents;
            this.messagePrompt = messagePrompt;
            this.promptEvents = promptEvents;
            this.pickupStore = pickupStore == null ? "" : pickupStore;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof OverlayState)) return false;
            OverlayState that = (OverlayState) other;
            return split == that.split && oursBeside == that.oursBeside && scene == that.scene
                    && verdict == that.verdict && score == that.score && declining == that.declining
                    && backToMap == that.backToMap && chipEvents == that.chipEvents
                    && promptEvents == that.promptEvents && pickupStore.equals(that.pickupStore)
                    && (messagePrompt == null ? that.messagePrompt == null : messagePrompt.equals(that.messagePrompt))
                    && (area == null ? that.area == null : area.equals(that.area));
        }

        @Override public int hashCode() {
            return (split ? 1 : 0) + (oursBeside ? 2 : 0) + (backToMap ? 4 : 0) + scene.ordinal() * 8
                    + (verdict == null ? 0 : (verdict.ordinal() + 1) * 64) + score * 256 + (declining ? 16 : 0)
                    + (messagePrompt == null ? 0 : messagePrompt.hashCode() * 31)
                    + pickupStore.hashCode() * 17
                    + (area == null ? 0 : area.hashCode());
        }
    }

    /** One bounded read of a window: distinct labels, joined metric siblings, and offer control targets. */
    private static final class Scan {
        int remoteFetches;
        private AccessibilityNodeInfo child(AccessibilityNodeInfo node, int index) {
            long began = System.nanoTime();
            try {
                AccessibilityNodeInfo child = null;
                try { child = node.getChild(index, AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_HYBRID); }
                catch (IllegalStateException | IllegalArgumentException unsupportedPrefetch) { /* Fall back below. */ }
                return child == null ? node.getChild(index) : child;
            } finally { if (System.nanoTime() - began >= 2_000_000) remoteFetches++; }
        }
        final List<String> text = new ArrayList<>();
        final List<String> metricParts = new ArrayList<>();
        final List<String> declineLabels = new ArrayList<>();
        final List<AccessibilityNodeInfo> declineTargets = new ArrayList<>();
        AccessibilityNodeInfo accept;
        AccessibilityNodeInfo decline;
        /** The node labelled as Dasher's gear ({@link #GEAR_LABEL}), else null: its click target is found only to tap it. */
        AccessibilityNodeInfo gear;
        /** The node labelled {@link CustomerMessages#CURRENT_DASH}: the delivery screen's cog (0.7.27), else null. */
        AccessibilityNodeInfo dashControl;
        /** Prioritized clickable candidate for screen-scoped chat navigation. */
        /** A label naming a person, or Dasher's word "Customer" (then ""), and its node (0.7.39). */
        static final class NameNode {
            final AccessibilityNodeInfo node;
            final String name;

            NameNode(AccessibilityNodeInfo node, String name) {
                this.node = node;
                this.name = name;
            }
        }

        private final List<NameNode> nameNodes = new ArrayList<>();

        static final class NavCandidate {
            final AccessibilityNodeInfo node;
            final String key;
            final int priority;
            /** The person the control names, lower case ("Message Sam" → "sam"); "" when it names no one. */
            final String person;

            NavCandidate(AccessibilityNodeInfo node, String key, int priority, String person) {
                this.node = node;
                this.key = key;
                this.priority = priority;
                this.person = person == null ? "" : person;
            }
        }

        private static final int MAX_NAV_CANDIDATES = 12;
        /** Above every word- or id-matched chat control (3 at most). */
        static final int LEARNED_CHAT_RANK = 5;

        /** Chat controls collected only while an explicitly user-approved customer message send is in flight. */
        final List<NavCandidate> chatButtons = new ArrayList<>();
        final List<NavCandidate> chatBridges = new ArrayList<>();
        final List<NavCandidate> chatThreads = new ArrayList<>();
        /** Every row naming the recipient, those with the same words too, which {@link #chatThreads} keeps once. */
        final List<AccessibilityNodeInfo> chatThreadRows = new ArrayList<>();
        AccessibilityNodeInfo chatButton;
        int chatButtonRank;
        AccessibilityNodeInfo chatButtonOffScreen;
        int chatButtonOffScreenRank;
        AccessibilityNodeInfo chatExpandable;
        long chatExpandableArea;
        AccessibilityNodeInfo chatBridge;
        int chatBridgePriority;
        AccessibilityNodeInfo chatScrollable;
        long chatScrollableScore;
        AccessibilityNodeInfo chatAdjacentToCall;
        AccessibilityNodeInfo chatThread;
        int chatThreadPriority;
        AccessibilityNodeInfo navExitButton;
        int navExitPriority;
        String navExitKey = "";
        AccessibilityNodeInfo directionsButton;
        /** The node saying "Directions", noted on every read (0.7.32: the hello's cover stands over its button). */
        AccessibilityNodeInfo directionsLabel;
        /** Dasher's Arrived at store, while Automate dash steps' arrival step runs (0.6.87). */
        AccessibilityNodeInfo arrivedButton;
        AccessibilityNodeInfo chatInput;
        int chatInputScore;
        boolean chatInputLooksLikeComposer;
        AccessibilityNodeInfo chatSend;
        AccessibilityNodeInfo chatAdjacentSend;
        AccessibilityNodeInfo chatBackButton;
        /** Whether an Accept or Decline label showed, with or without a button to tap yet. */
        boolean acceptLabel;
        boolean declineLabel;
        /** Whether a Decline label is in the tree but not on screen (a sheet still sliding up): never a target. */
        boolean declineOffScreen;
        /** Any visible enabled click target blocks global Back, even an unrecognized control. */
        boolean actionable;
        /** How many of them the read found: a count only, for an unrecognised screen's line. */
        int clickable;
        /** Controls with the learned chat control's view id (0.6.89); one alone on a screen is tapped first. */
        private final List<AccessibilityNodeInfo> learnedChat = new ArrayList<>();
        boolean truncated;
        int visited;
        /** Which window this read was of, for the log ("the active window", "another window of Dasher's"). */
        String where = "";
        /** Whether the read stopped early because it was told to (it is then {@link #truncated} too). */
        boolean abandoned;
        /** The slowest single child fetch (ms), and the map subtrees counted and left unread, with their children. */
        long slowestFetchMs;
        int prunedMaps;
        int prunedChildren;
        private int maxNodes = MAX_SCAN_NODES;
        private BooleanSupplier stop;
        private boolean pruneMaps = true;
        private boolean collectChatControls;
        private String chatCustomerName = "";
        private String chatExpectedText = "";
        private Set<String> chatOthers = Collections.emptySet();
        private boolean collectChatBack;
        private boolean collectDirections;
        private int chatDisplayHeight;
        private List<AccessibilityNodeInfo> chatClickables;
        /** How many times a chat control's height its own button may be; anything taller is a card holding it. */
        private static final int CHAT_WRAPPER_MOST = 4;
        /** A chat control that takes no tap yet, and the tappable card around it (0.7.38). */
        private AccessibilityNodeInfo chatNotReady;
        private AccessibilityNodeInfo chatNotReadyWithin;
        /**
         * Whose chat this is (0.6.85), collected only during a send: every label naming a person, or the recipient by
         * first name alone, with where it is on screen; how many labels only Dasher's delivery, pickup and offer
         * screens show; and the path of nodes down to the message box, so the chat's own part of the window can be
         * told from the delivery card behind it. In memory only; never kept or logged.
         */
        final List<CustomerMessageSender.ChatName> chatNames = new ArrayList<>();
        boolean chatNamesOverflow;
        /**
         * Where the delivery screen shows "Delivery for" over "Customer", Dasher's word in place of the customer's name
         * before the store (0.6.88), else null: a hello with no name opens its chat only by a control in this row.
         */
        Rect customerRow;
        /** Every "Customer" row on the delivery screen, top to bottom (0.6.95: a stacked delivery shows one each). */
        final List<Rect> customerRows = new ArrayList<>();
        private String lastLabelLower = "";
        private final Rect lastLabelBounds = new Rect();
        private int nonChatLabels;
        private final ArrayList<Frame> openFrames = new ArrayList<>();
        private List<Frame> inputPath = Collections.emptyList();
        /** Where the message box is on screen (null without one). */
        Rect chatInputBounds;
        private AccessibilityNodeInfo callAnchor;
        /** The person the Call control used as an anchor names ("Call Sam" → "sam"), else "". */
        String callAnchorPerson = "";

        /**
         * @param maxNodes nodes read at most; a window with more is {@link #truncated}
         * @param stop asked before each child is fetched (each a call into Dasher); null to read on regardless
         * @param pruneMaps whether a map's subtree is left unread ({@link MapNodes})
         * @param collectChatControls whether to locate chat controls for an in-flight user-approved message send
         * @param chatCustomerName customer first name (in memory only) for inbox/task customer row matching
         * @param chatExpectedText approved message text (in memory only) so populated chat boxes stay matched
         * @param collectChatBack whether to locate Dasher's top-bar Back/Close button for return or backtracking
         * @param collectDirections whether to locate Dasher's Directions button for post-send nav resume
         * @param chatDisplayHeight screen height in pixels for top-bar Back bounds filtering
         */
        static Scan of(AccessibilityNodeInfo root, int maxNodes, BooleanSupplier stop, boolean pruneMaps,
                       boolean collectChatControls, String chatCustomerName, Set<String> chatOthers,
                       String chatExpectedText, boolean collectChatBack, boolean collectDirections,
                       int chatDisplayHeight) {
            Scan scan = new Scan();
            scan.maxNodes = maxNodes;
            scan.stop = stop;
            scan.pruneMaps = pruneMaps;
            scan.collectChatControls = collectChatControls;
            scan.chatCustomerName = chatCustomerName == null ? "" : chatCustomerName;
            scan.chatOthers = chatOthers;
            scan.chatExpectedText = chatExpectedText == null ? "" : chatExpectedText;
            scan.collectChatBack = collectChatBack;
            scan.collectDirections = collectDirections;
            scan.chatDisplayHeight = chatDisplayHeight;
            if (collectChatControls) scan.chatClickables = new ArrayList<>();
            scan.visit(root, 0);
            if (collectChatControls && scan.learnedChat.size() == 1) {
                scan.recordChatButtonCandidate(scan.learnedChat.get(0), "", LEARNED_CHAT_RANK);
            }
            if (collectChatControls && scan.chatClickables != null && !scan.chatClickables.isEmpty()) {
                if (scan.chatInput != null && scan.chatSend == null) {
                    Rect inputBounds = new Rect();
                    scan.chatInput.getBoundsInScreen(inputBounds);
                    if (!inputBounds.isEmpty()) {
                        AccessibilityNodeInfo best = null;
                        int bestRight = Integer.MIN_VALUE;
                        for (AccessibilityNodeInfo candidate : scan.chatClickables) {
                            if (candidate == scan.chatInput) continue;
                            if (CustomerMessageSender.isAdjacentSendCandidate(candidate, inputBounds)) {
                                Rect cb = new Rect();
                                candidate.getBoundsInScreen(cb);
                                if (cb.right > bestRight) {
                                    bestRight = cb.right;
                                    best = candidate;
                                }
                            }
                        }
                        scan.chatAdjacentSend = best;
                    }
                }
                if (scan.chatInput == null && scan.chatButton == null && scan.callAnchor != null) {
                    Rect callBounds = new Rect();
                    scan.callAnchor.getBoundsInScreen(callBounds);
                    if (!callBounds.isEmpty()) {
                        AccessibilityNodeInfo best = null;
                        int bestDist = Integer.MAX_VALUE;
                        for (AccessibilityNodeInfo candidate : scan.chatClickables) {
                            if (candidate == scan.callAnchor) continue;
                            if (CustomerMessageSender.isAdjacentToCallChatCandidate(candidate, callBounds)) {
                                Rect cb = new Rect();
                                candidate.getBoundsInScreen(cb);
                                int dist = Math.abs(cb.centerX() - callBounds.centerX());
                                if (dist < bestDist) {
                                    bestDist = dist;
                                    best = candidate;
                                }
                            }
                        }
                        scan.chatAdjacentToCall = best;
                    }
                }
            }
            return scan;
        }

        /**
         * Clickable node at/above {@code node}, or a visible enabled clickable descendant (up to depth 2), or a lone
         * clickable sibling inside a small Compose wrapper (e.g. {@code Column { IconButton(); Text("Message") }}).
         */
        private AccessibilityNodeInfo chatClickTarget(AccessibilityNodeInfo node) {
            AccessibilityNodeInfo target = clickTarget(node);
            if (target != null || node == null) return target;
            target = findClickableDescendant(node, 0);
            if (target != null) return target;
            return findLoneClickableSibling(node);
        }

        private AccessibilityNodeInfo findClickableDescendant(AccessibilityNodeInfo node, int depth) {
            if (node == null || depth >= 2) return null;
            int count = Math.min(node.getChildCount(), 6);
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo c = child(node, i);
                if (c == null || !c.isVisibleToUser() || !c.isEnabled()) continue;
                if (hasClickAction(c)) return c;
                AccessibilityNodeInfo nested = findClickableDescendant(c, depth + 1);
                if (nested != null) return nested;
            }
            return null;
        }

        private AccessibilityNodeInfo findLoneClickableSibling(AccessibilityNodeInfo node) {
            AccessibilityNodeInfo parent = node.getParent();
            if (parent == null) return null;
            int count = parent.getChildCount();
            if (count < 2 || count > 5) return null;
            AccessibilityNodeInfo lone = null;
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo sibling = child(parent, i);
                if (sibling == null || !sibling.isVisibleToUser() || !sibling.isEnabled()) continue;
                AccessibilityNodeInfo clickable = hasClickAction(sibling)
                        ? sibling : findClickableDescendant(sibling, 1);
                if (clickable != null) {
                    if (lone != null) return null; // Ambiguous: multiple buttons in the same row.
                    lone = clickable;
                }
            }
            return lone;
        }

        /** Best node to call ACTION_SHOW_ON_SCREEN on for an off-screen chat button already present in the tree. */
        private static AccessibilityNodeInfo offScreenChatTarget(AccessibilityNodeInfo node) {
            AccessibilityNodeInfo cur = node;
            for (int depth = 0; depth < MAX_CLICK_TARGET_ANCESTORS && cur != null; depth++, cur = cur.getParent()) {
                if (cur.isEnabled() && hasClickAction(cur)) return cur;
            }
            return node;
        }

        private static void addNavCandidate(List<NavCandidate> list, AccessibilityNodeInfo target,
                                            String key, int priority, String person) {
            if (target == null || key == null || key.isEmpty() || priority <= 0) return;
            for (int i = 0; i < list.size(); i++) {
                NavCandidate existing = list.get(i);
                if (existing.key.equals(key)) {
                    if (priority > existing.priority) {
                        list.set(i, new NavCandidate(target, key, priority, person));
                    }
                    return;
                }
            }
            if (list.size() < MAX_NAV_CANDIDATES) {
                list.add(new NavCandidate(target, key, priority, person));
            } else {
                int minIdx = 0;
                for (int i = 1; i < list.size(); i++) {
                    if (list.get(i).priority < list.get(minIdx).priority) minIdx = i;
                }
                if (priority > list.get(minIdx).priority) {
                    list.set(minIdx, new NavCandidate(target, key, priority, person));
                }
            }
        }

        /** @return the node's own label, or its only child's, so a parent can join split metric siblings */
        private String visit(AccessibilityNodeInfo node, int depth) {
            if (node == null) return "";
            if (depth > MAX_SCAN_DEPTH || visited++ >= maxNodes) {
                truncated = true;
                return "";
            }
            if (!collectChatControls) return visitNode(node, depth);
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            Frame frame = new Frame(chatNames.size(), nonChatLabels, bounds.top);
            openFrames.add(frame);
            try {
                return visitNode(node, depth);
            } finally {
                frame.namesEnd = chatNames.size();
                frame.nonChatEnd = nonChatLabels;
                openFrames.remove(openFrames.size() - 1);
            }
        }

        private String visitNode(AccessibilityNodeInfo node, int depth) {
            String own = "";
            if (node.isVisibleToUser()) {
                if (node.isEnabled() && hasClickAction(node)) {
                    actionable = true;
                    clickable++;
                    if (collectChatControls && chatClickables != null && chatClickables.size() < 512) {
                        chatClickables.add(node);
                    }
                }
                if (collectChatControls) {
                    int inputScore = CustomerMessageSender.chatInputScore(node, chatExpectedText);
                    if (inputScore > chatInputScore) {
                        chatInput = node;
                        chatInputScore = inputScore;
                        chatInputLooksLikeComposer = CustomerMessageSender.looksLikeChatComposer(node);
                        inputPath = new ArrayList<>(openFrames);
                        chatInputBounds = new Rect();
                        node.getBoundsInScreen(chatInputBounds);
                    }
                    if (ChatControlMemory.matches(node) && learnedChat.size() < 4
                            && !CustomerMessageSender.isCustomerCallAnchorNode(node)) {
                        learnedChat.add(node);
                    }
                    int idRank = CustomerMessageSender.chatOpenNodeRank(node);
                    if (idRank >= 2) {
                        recordChatButtonCandidate(node, "", idRank);
                    } else if (idRank == 1) {
                        int bridgePrio = CustomerMessageSender.chatBridgeNodePriority(node);
                        if (bridgePrio > 0) recordChatBridgeCandidate(node, "", bridgePrio);
                    }
                    if (callAnchor == null && CustomerMessageSender.isCustomerCallAnchorNode(node)) {
                        AccessibilityNodeInfo target = chatClickTarget(node);
                        if (target != null) callAnchor = target;
                    }
                    if (chatSend == null && CustomerMessageSender.isChatSendNode(node)) {
                        chatSend = chatClickTarget(node);
                    }
                    if (CustomerMessageSender.isNavExitButton(node)) {
                        AccessibilityNodeInfo target = chatClickTarget(node);
                        if (target != null) {
                            String exitLabel = OfferControls.normalize(
                                    (node.getText() == null ? "" : node.getText().toString()) + " "
                                            + (node.getContentDescription() == null ? ""
                                                    : node.getContentDescription().toString()));
                            String id = node.getViewIdResourceName() == null ? ""
                                    : node.getViewIdResourceName().toLowerCase(Locale.US);
                            int prio = (exitLabel.contains("exit") || exitLabel.contains("navigation")
                                    || exitLabel.contains("delivery") || exitLabel.contains("order")
                                    || id.contains("exit") || id.contains("nav")) ? 2 : 1;
                            if (prio > navExitPriority) {
                                navExitButton = target;
                                navExitPriority = prio;
                                navExitKey = CustomerMessageSender.navKey(node, exitLabel);
                            }
                        }
                    }
                    if (collectDirections && directionsButton == null
                            && CustomerMessageSender.isDirectionsButton(node)) {
                        directionsButton = chatClickTarget(node);
                    }
                    if (collectDirections && arrivedButton == null
                            && CustomerMessageSender.isArrivedAtStoreButton(node)) {
                        arrivedButton = chatClickTarget(node);
                    }
                    if (collectChatBack && chatBackButton == null
                            && CustomerMessageSender.isChatBackButton(node, chatDisplayHeight)) {
                        chatBackButton = chatClickTarget(node);
                    }
                    if (!mapSubtree(node)) {
                        if (CustomerMessageSender.isExpandableSheetCandidate(node)) {
                            Rect eb = new Rect();
                            node.getBoundsInScreen(eb);
                            long area = (long) eb.width() * eb.height();
                            if (area > chatExpandableArea) {
                                chatExpandableArea = area;
                                chatExpandable = node;
                            }
                        }
                        long scrollScore = CustomerMessageSender.scrollCandidateScore(node);
                        if (scrollScore > chatScrollableScore) {
                            chatScrollableScore = scrollScore;
                            chatScrollable = node;
                        }
                    }
                    checkChatLabel(node, node.getTooltipText());
                    checkChatLabel(node, node.getStateDescription());
                }
                addLabel(node, node.getText());
                addLabel(node, node.getContentDescription());
                own = OfferEvidence.normalize(node.getText() == null ? null : node.getText().toString());
                if (own.isEmpty() && node.getContentDescription() != null) {
                    own = OfferEvidence.normalize(node.getContentDescription().toString());
                }
            } else {
                if (declineWord(node.getText()) || declineWord(node.getContentDescription())) {
                    declineOffScreen = true;
                }
                if (collectChatControls && node.isEnabled()) {
                    int idRank = CustomerMessageSender.chatOpenNodeRank(node);
                    if (idRank >= 2 && idRank > chatButtonOffScreenRank) {
                        chatButtonOffScreen = offScreenChatTarget(node);
                        chatButtonOffScreenRank = idRank;
                    }
                    checkOffScreenChatLabel(node, node.getText());
                    checkOffScreenChatLabel(node, node.getContentDescription());
                    checkOffScreenChatLabel(node, node.getTooltipText());
                    checkOffScreenChatLabel(node, node.getStateDescription());
                }
            }
            List<String> childLabels = new ArrayList<>();
            int children = node.getChildCount();
            // A map view: counted, its children left unread (every one would be a call into Dasher as it draws).
            if (children > 0 && pruneMaps && mapSubtree(node)) {
                prunedMaps++;
                prunedChildren += children;
                return own;
            }
            // During active chat sends, hitting MAX_LABELS still marks truncated (protecting offer evaluation) while
            // continuing node traversal up to maxNodes so bottom chat composers on long threads/lists are still found.
            for (int i = 0; i < children && !abandoned && visited < maxNodes
                    && (!truncated || collectChatControls); i++) {
                if (stop != null && stop.getAsBoolean()) {
                    abandoned = true;
                    truncated = true;
                    break;
                }
                long began = SystemClock.uptimeMillis();
                beforeNodeFetch();
                java.util.function.Consumer<AccessibilityNodeInfo> fetching = childFetchForTests;
                if (fetching != null) fetching.accept(node);
                AccessibilityNodeInfo child = child(node, i);
                slowestFetchMs = Math.max(slowestFetchMs, SystemClock.uptimeMillis() - began);
                childLabels.add(visit(child, depth + 1));
            }
            metricParts.addAll(OfferParser.joinMetricSiblings(childLabels));
            return own.isEmpty() && children == 1 && childLabels.size() == 1 ? childLabels.get(0) : own;
        }

        /**
         * A node on the path being read, during a send: how many chat names and delivery-screen labels came before it,
         * and once it is read, how many are inside it; and its top on screen.
         */
        static final class Frame {
            final int namesAt;
            final int nonChatAt;
            final int top;
            int namesEnd = -1;
            int nonChatEnd = -1;

            Frame(int namesAt, int nonChatAt, int top) {
                this.namesAt = namesAt;
                this.nonChatAt = nonChatAt;
                this.top = top;
            }

            boolean closed() {
                return namesEnd >= 0 && nonChatEnd >= 0;
            }
        }

        /**
         * The chat's own part of the window (0.6.85): the largest node around the message box with none of the labels
         * only Dasher's delivery, pickup and offer screens show in it; null without a message box. A chat filling its
         * window is the whole window; one drawn over the delivery screen is its own sheet, never the card behind it.
         */
        Frame chatPart() {
            if (chatInput == null || inputPath.isEmpty()) return null;
            Frame part = null;
            for (int i = inputPath.size() - 1; i >= 0; i--) {
                Frame frame = inputPath.get(i);
                if (!frame.closed() || frame.nonChatEnd > frame.nonChatAt) break;
                part = frame;
            }
            return part;
        }

        /** The names inside {@code part}, in reading order. */
        List<CustomerMessageSender.ChatName> chatNamesIn(Frame part) {
            if (part == null || !part.closed()) return Collections.emptyList();
            int from = Math.max(0, Math.min(part.namesAt, chatNames.size()));
            int to = Math.max(from, Math.min(part.namesEnd, chatNames.size()));
            return chatNames.subList(from, to);
        }

        /** For the log, in fixed words: the chat's part is the whole window, a part of it, or the message box alone. */
        String chatPartKind(Frame part) {
            if (part == null) return "none";
            if (!inputPath.isEmpty() && part == inputPath.get(0)) return "window";
            if (!inputPath.isEmpty() && part == inputPath.get(inputPath.size() - 1)) return "box";
            return "part";
        }

        /**
         * Notes where the delivery screen's "Delivery for" / "Customer" row is (0.6.88): the heading and Dasher's word
         * in the next label, or both in one ("Delivery for Customer").
         */
        private void noteCustomerRow(AccessibilityNodeInfo node, String label) {
            String lower = label.toLowerCase(Locale.US).replaceAll("[.!?…:]+$", "").trim();
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            if (!bounds.isEmpty()) {
                Rect found = null;
                if (CustomerMessages.isHiddenNameRow(lower)) {
                    found = new Rect(bounds);
                } else if (lower.equals("customer") && CustomerMessages.isHiddenNameHeading(lastLabelLower)
                        && !lastLabelBounds.isEmpty()) {
                    found = new Rect(bounds);
                    found.union(lastLabelBounds);
                }
                if (found != null) {
                    boolean known = false;
                    for (Rect row : customerRows) {
                        if (Rect.intersects(row, found)) {
                            row.union(found);
                            known = true;
                        }
                    }
                    if (!known && customerRows.size() < 6) customerRows.add(found);
                    if (customerRow == null) customerRow = customerRows.get(0);
                }
            }
            lastLabelLower = lower;
            lastLabelBounds.set(bounds);
        }

        /** Whether {@code node} sits in the delivery screen's "Customer" row ({@link #customerRow}). */
        boolean inCustomerRow(AccessibilityNodeInfo node) {
            return inCustomerRow(node, 0);
        }

        /** Whether {@code node} sits in the {@code index}th "Customer" row, top to bottom (0.6.95). */
        boolean inCustomerRow(AccessibilityNodeInfo node, int index) {
            if (index < 0 || index >= customerRows.size()) return false;
            Rect customerRow = customerRows.get(index);
            if (node == null) return false;
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            if (bounds.isEmpty()) return false;
            int pad = Math.max(1, customerRow.height() / 2);
            int middle = bounds.centerY();
            return middle >= customerRow.top - pad && middle <= customerRow.bottom + pad;
        }

        /** Notes a label's names and whether it is one only Dasher's delivery, pickup and offer screens show. */
        private void noteChatName(AccessibilityNodeInfo node, String label) {
            if (CustomerMessageSender.isNonChatContextLabel(label)) nonChatLabels++;
            if (CustomerMessageSender.isCustomerPlaceholderLabel(label)) {
                if (nameNodes.size() < 12) nameNodes.add(new NameNode(node, ""));
                if (chatNames.size() >= CustomerMessageSender.MAX_CHAT_NAMES) {
                    chatNamesOverflow = true;
                    return;
                }
                Rect at = new Rect();
                node.getBoundsInScreen(at);
                chatNames.add(CustomerMessageSender.ChatName.placeholderAt(at.top, at.bottom));
            }
            List<CustomerMessageSender.ChatName> found = CustomerMessageSender.namesInLabel(label, chatCustomerName,
                    node.isClickable() || hasClickAction(node));
            // Another customer known to the app, however Dasher writes them there (0.7.60).
            String other = found.isEmpty()
                    ? CustomerMessageSender.otherCustomerIn(label, chatCustomerName, chatOthers) : "";
            if (!other.isEmpty()) {
                if (chatNames.size() >= CustomerMessageSender.MAX_CHAT_NAMES) {
                    chatNamesOverflow = true;
                    return;
                }
                Rect at = new Rect();
                node.getBoundsInScreen(at);
                chatNames.add(new CustomerMessageSender.ChatName(other, "", true, at.top, at.bottom));
                return;
            }
            if (found.isEmpty()) return;
            if (found.size() == 1 && nameNodes.size() < 12) nameNodes.add(new NameNode(node, found.get(0).name));
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            for (CustomerMessageSender.ChatName name : found) {
                if (chatNames.size() >= CustomerMessageSender.MAX_CHAT_NAMES) {
                    chatNamesOverflow = true;
                    return;
                }
                chatNames.add(name.at(bounds.top, bounds.bottom));
            }
        }

        private void recordChatButtonCandidate(AccessibilityNodeInfo node, String label, int rank) {
            // A control naming someone other than the recipient ("Message Alex" for Sam's message) is never kept.
            String person = CustomerMessageSender.namedPerson(label);
            if (!person.isEmpty() && !chatCustomerName.isEmpty()
                    && !person.equals(chatCustomerName.toLowerCase(Locale.US))) {
                return;
            }
            // The store's own contact card (0.7.44; "mx" is Dasher's word for the merchant): never the customer's chat.
            CharSequence id = node.getViewIdResourceName();
            if (id != null && id.toString().contains("/mx_")) return;
            AccessibilityNodeInfo target = chatOpenTarget(node);
            if (target == null) return;
            String key = CustomerMessageSender.navKey(node, label);
            addNavCandidate(chatButtons, target, key, rank, person);
            if (rank > chatButtonRank) {
                chatButton = target;
                chatButtonRank = rank;
            }
        }

        /**
         * What to tap for a chat control (0.7.38). One Dasher has drawn but not made tappable yet used to give the
         * order's card around it, which opens no chat: refused as a pickup step, or a tap that changed nothing. Such a
         * control is kept as {@link #chatNotReady} instead, and the send waits for it.
         */
        private AccessibilityNodeInfo chatOpenTarget(AccessibilityNodeInfo node) {
            AccessibilityNodeInfo target = chatClickTarget(node);
            if (target == null || target.equals(node)) return target;
            Rect own = new Rect();
            Rect around = new Rect();
            node.getBoundsInScreen(own);
            target.getBoundsInScreen(around);
            boolean card = !own.isEmpty() && around.height() > own.height() * CHAT_WRAPPER_MOST;
            if (!card && !CustomerMessageSender.isYourStep(target)) return target;
            if (chatNotReady == null) {
                chatNotReady = node;
                chatNotReadyWithin = target;
            }
            return null;
        }

        private void recordChatBridgeCandidate(AccessibilityNodeInfo node, String label, int priority) {
            AccessibilityNodeInfo target = chatClickTarget(node);
            if (target == null) return;
            String key = CustomerMessageSender.navKey(node, label);
            addNavCandidate(chatBridges, target, key, priority, "");
            if (priority > chatBridgePriority) {
                chatBridge = target;
                chatBridgePriority = priority;
            }
        }

        private void checkOffScreenChatLabel(AccessibilityNodeInfo node, CharSequence value) {
            if (value == null) return;
            String label = OfferEvidence.normalize(value.toString());
            if (label.isEmpty() || label.length() > OfferEvidence.MAX_LABEL_LENGTH) return;
            int rank = CustomerMessageSender.chatOpenRank(label);
            if (rank >= 2 && rank > chatButtonOffScreenRank) {
                chatButtonOffScreen = offScreenChatTarget(node);
                chatButtonOffScreenRank = rank;
            }
        }

        /** Matches chat/call/send labels from text, contentDescription, tooltipText, or stateDescription during send. */
        private void checkChatLabel(AccessibilityNodeInfo node, CharSequence value) {
            if (value == null) return;
            String label = OfferEvidence.normalize(value.toString());
            if (label.isEmpty() || label.length() > OfferEvidence.MAX_LABEL_LENGTH) return;
            int rank = CustomerMessageSender.chatOpenRank(label);
            if (rank >= 2) {
                recordChatButtonCandidate(node, label, rank);
            } else if (rank == 1) {
                int bridgePrio = CustomerMessageSender.chatBridgePriority(label);
                if (bridgePrio > 0) recordChatBridgeCandidate(node, label, bridgePrio);
            }
            if (callAnchor == null && CustomerMessageSender.isCustomerCallAnchorLabel(label, chatCustomerName)) {
                AccessibilityNodeInfo target = chatClickTarget(node);
                if (target != null) {
                    callAnchor = target;
                    callAnchorPerson = CustomerMessageSender.namedPerson(label);
                }
            }
            // Only rows naming the recipient (0.6.84): never "Customer" or another "First L" thread.
            if (CustomerMessageSender.isCustomerThreadLabel(label, chatCustomerName)) {
                AccessibilityNodeInfo target = chatClickTarget(node);
                if (target != null) {
                    String key = CustomerMessageSender.navKey(node, label);
                    int prio = 2;
                    if (!chatThreadRows.contains(target)) chatThreadRows.add(target);
                    addNavCandidate(chatThreads, target, key, prio, chatCustomerName.toLowerCase(Locale.US));
                    if (prio > chatThreadPriority) {
                        chatThread = target;
                        chatThreadPriority = prio;
                    }
                }
            }
            if (chatSend == null && CustomerMessageSender.isChatSendLabel(label)) {
                chatSend = chatClickTarget(node);
            }
        }

        /** Whether a node's words are a Decline button's ("Decline", "Decline offer"), as {@link #addLabel} tells. */
        private static boolean declineWord(CharSequence value) {
            return value != null && OfferControls.isButton(OfferEvidence.normalize(value.toString()), "decline");
        }

        /** A map view ({@link MapNodes#isMap}) whose own words show nothing of an offer. */
        private static boolean mapSubtree(AccessibilityNodeInfo node) {
            CharSequence description = node.getContentDescription();
            if (!MapNodes.isMap(node.getClassName(), node.getViewIdResourceName(), description)) return false;
            return !MapNodes.showsOffer(MapNodes.words(Collections.singletonList(node.getText()), description));
        }

        private void addLabel(AccessibilityNodeInfo node, CharSequence value) {
            if (value == null) return;
            String label = OfferEvidence.normalize(value.toString());
            if (label.isEmpty()) return;
            if (collectChatControls) {
                noteChatName(node, label);
                noteCustomerRow(node, label);
            }
            boolean labelOverCap = label.length() > OfferEvidence.MAX_LABEL_LENGTH
                    || text.size() >= OfferEvidence.MAX_LABELS;
            if (labelOverCap) {
                truncated = true;
                if (!collectChatControls) return;
            } else {
                if (!text.contains(label)) text.add(label);
                if (gear == null && GEAR_LABEL.equalsIgnoreCase(label)) gear = node;
                if (directionsLabel == null && "directions".equalsIgnoreCase(label)) directionsLabel = node;
                if (dashControl == null && CustomerMessages.CURRENT_DASH.equalsIgnoreCase(label)) dashControl = node;
            }
            if (collectChatControls && label.length() <= OfferEvidence.MAX_LABEL_LENGTH) {
                checkChatLabel(node, label);
            }
            if (OfferControls.isButton(label, "accept")) {
                acceptLabel = true;
                if (accept == null) accept = clickTarget(node);
            }
            if (OfferControls.isButton(label, "decline")) {
                declineLabel = true;
                AccessibilityNodeInfo target = clickTarget(node);
                if (target != null) {
                    if (decline == null) decline = target;
                    declineLabels.add(label);
                    declineTargets.add(target);
                }
            }
        }
    }
}

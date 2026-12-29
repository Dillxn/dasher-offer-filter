package com.local.dasherfilter;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The app's two pages, kept quiet. The main page is one picture in one fluid layout ({@link ScenePage},
 * {@link FluidLayout}), the same at every window size: along the top the band, which never fades (the mascot in its
 * ring, the one button that pauses or resumes; the tile, OfferFilter.org over the latest offer's badge, pay and trip,
 * as labels, never a sentence; the dash's three counts; under them Autopilot's chip, the scoring mode's and the status
 * words, with the header's buttons at their end where the window is wide enough, else on a row of their own); a line
 * only when something needs the user; then the stage: the minimums as a constellation with recent offers marked (tap
 * an offer for its ticket), the skyline of recent offers (tap for a ticket) and a map of where offers pay best, in
 * three columns in a short window, the map under the skyline as it grows taller, the constellation above them in a
 * tall one; the road along the bottom. Every rule lives on the constellation and saves at once: the knobs (pay, per
 * mile and per hour, hollow until set) and the max stops badge by the pin (the Learn button is retired in 0.6.68:
 * learning is always on). Autopilot is the band's chip. As the window
 * shrinks, the road goes first; then the stage shrinks to its three columns, and only then fades away; the band and
 * the lines stay. A resize only lays the page out again (the screen is not made again for it). Settings holds only
 * what exists nowhere else: setup still needing a fix, two switches, updates, anonymous feedback, reports and a tip,
 * each one row. Pause and Resume take effect at once. The drawings move gently and shift with the phone's tilt while
 * the app fills the screen, unless Android's animations are off; in split screen they move calmly and the tilt sensor
 * rests.
 */
public final class MainActivity extends Activity implements Updater.Busy {
    /** The alerts permission's request code (asked by setup, or Settings' line for alerts, answered here). */
    static final int NOTIFICATION_PERMISSION_REQUEST = 13;
    private static final int LOCATION_REQUEST = 14;
    private static final int BACKGROUND_LOCATION_REQUEST = 15;
    private static final int PRECISE_LOCATION_REQUEST = 16;
    private static final String PRECISE_LOCATION_ASKED = "precise_location_asked";
    private static final String DASHER_PACKAGE = "com.doordash.driverapp";
    private static final String SIGNATURE_LINK = "https://jesuslovesyou.xyz/";
    private static final Pattern TOO_MANY_STOPS = Pattern.compile("(\\d+) stops exceeds maximum (\\d+)");
    private static final String SHOWING_SETTINGS = "settings";
    private static final String SETTINGS_PAGE = "settings_page";
    private static final String FEE_NOTICE = "fee_notice";
    /**
     * With no rule saved, the status words beside the chips: the fewest words that say how to begin. It opens the
     * starter.
     */
    static final String START_LINE = "Tap to start with typical minimums";
    static final String STARTER_TITLE = "Start with typical minimums?";
    static final String STARTER_TEXT = "$2.00 per stop ($4.00 for a single order) · $1.00 per mile · $15 per hour "
            + "of trip time. These are "
            + "typical of Cincinnati offers seen in October 2026. Drag any knob to change them.";
    static final String STARTER_USE = "Use these";
    static final String STARTER_OWN = "Set my own";
    /** Said with the knobs' beckoning, when the user chose to set a first minimum by hand. */
    static final String KNOBS_HINT = "Drag a knob to start. Each knob sets a minimum.";
    /** "Set my own" in a window too short for the constellation (it has faded away): how to reach its knobs. */
    /** The ticket's skip-list buttons (0.6.10): "Skip DiBella's Subs from now on", "Stop skipping DiBella's Subs". */
    static final String SKIP_ADD = "Skip ";
    static final String SKIP_ADD_END = " from now on";
    static final String SKIP_STOP = "Stop skipping ";
    static final String KNOBS_NEED_ROOM = "Drag the divider for more room, then drag a knob.";
    /** Settings' line while Offer Filter's alerts are off (asked once in setup; its Fix asks again, or opens them). */
    static final String ALERTS_OFF = "Alerts are off";
    /**
     * The status line while auto-decline is paused with Autopilot off: the same words as Autopilot's line says then,
     * so a pause reads the same either way, and two words where the sleeping mascot shows the rest (screen readers hear
     * that nothing is declined). While auto-decline is on with nothing else to say, the line is empty: the awake mascot
     * shows it, and says "Auto-decline on" to screen readers.
     */
    static final String PAUSED_LINE = "Auto-decline paused";
    /**
     * Settings' Auto-decline slider (0.7.25, the owner: "make the auto decline toggle a quantized slider instead from 0s
     * to 10s to off"): a stop a second, then Off, which is the mascot's pause.
     */
    static final String DECLINE_SLIDER = "Auto-decline";
    static final int DECLINE_OFF_STOP = FilterStore.DECLINE_WAIT_MAX_S + 1;

    static String declineStopName(int stop) {
        return stop >= DECLINE_OFF_STOP ? "Off" : stop == 0 ? "At once" : "After " + stop + (stop == 1 ? " second"
                : " seconds");
    }

    static String declineStopLine(int stop) {
        return stop >= DECLINE_OFF_STOP ? "Offers are still scored; nothing is declined"
                : stop == 0 ? "An offer that fails your rules is declined right away"
                : "Time to take an offer yourself; a touch keeps it yours";
    }

    static final String FIRST_RULE = "Rule saved. Tap the mascot to turn on auto-decline.";
    /** The one-time 0.5.0 notice (FilterStore's model notice). */
    static final String NOTICE_TITLE = "Your 0.5.0 rule changes";
    static final String NOTICE_TYPICAL = "Use typical minimums";
    static final String NOTICE_KEEP = "Keep mine";
    static final String NOTICE_OK = "OK";
    static final String NOTICE_AUTOPILOT = "Set up Autopilot";
    /** The pass check: offers counted at most, and the least for the check to say anything. */
    static final int PASS_CHECK_LINES = 200;
    static final int PASS_CHECK_LEAST = 20;
    /** Settings' auto-accept confirmation: what it takes, and that below-minimum passes are always left to the user. */
    static final String AUTO_ACCEPT_TITLE = "Auto-accept matching offers?";
    static final String AUTO_ACCEPT_MESSAGE = "This can commit you to a delivery without another tap. It accepts "
            + "complete standalone offers that pass Autopilot's bar, the same rule the filter uses, including offers "
            + "below your best accept when Autopilot lowers the bar for your acceptance-rate goal. Add-ons and unclear "
            + "offers stay yours. Your touch stops the current attempt.\n\nThe app can misread an offer. Enable this "
            + "only if you accept that risk.";
    /**
     * Settings' dash flow automation switch (0.6.84; the owner, 16 December 2026: "the dash process automation part
     * should be toggle able in settings"): off until its confirmation is accepted. From 0.6.87 (the owner, 17 December
     * 2026: "let's just go ahead and assume some default messages will be sent if auto steps is toggled on. so it
     * should be gps aware") it runs the dash steps end to end: the hello and directions after you accept, Arrived at
     * store and the arrived message when GPS places you at the store, on-my-way and directions after the pickup
     * (OfferFilterService.maybeAutoStep, stepArrive, stepMessageNav).
     */
    static final String DASH_AUTOMATION_SWITCH = "Automate dash steps";
    static final String DASH_AUTOMATION_LINE = "Opens GPS directions and taps Arrived at store by itself";
    static final String DASH_AUTO_SEND_SWITCH = "Send messages automatically";
    static final String DASH_SEAL_SWITCH = "Seal bag by social contract";
    static final String DASH_SEAL_LINE = "Answers Dasher's Verify items with \"Bag is sealed\" once you start the pickup";
    static final String DASH_SEAL_TITLE = "Seal bag by social contract?";
    static final String DASH_SEAL_MESSAGE = "When you tap Start pickup and Dasher then asks you to verify items, "
            + AppName.NAME + " taps Verify items, Can't verify items, Bag is sealed and Submit for you, on every order.\n\n"
            + "\u2022 It cannot see the bag. It tells DoorDash the bag is sealed even when it is not, in your name, and a "
            + "missing or wrong item may then be held against you. Checking the order is up to you.\n"
            + "\u2022 Confirm pickup, \"On my way\" and directions follow by themselves, so tap Start pickup only once "
            + "you have the order in hand.\n"
            + "\u2022 To check the items in Dasher yourself, tap Verify items first: that check is then yours. Any tap of "
            + "yours stops it. Photos stay yours.";
    static final String DASH_AUTO_SEND_LINE = "The order acknowledgement, arrived, still waiting, On my way and delivered messages, by "
            + "themselves (style and stages in Customer messages)";
    static final String DASH_AUTOMATION_TITLE = "Automate dash steps?";
    static final String DASH_AUTOMATION_MESSAGE = AppName.NAME + " then runs these dash steps for you:\n\n"
            + "• You accept an order: Dasher's GPS directions to the store open (after the order acknowledgement, "
            + "when Send messages automatically is on).\n"
            + "• GPS shows you at the store: it leaves the directions (Dasher's own, or brings Dasher back over Maps "
            + "or Waze), taps Dasher's Arrived at store and closes the note Dasher shows after it (then the arrived message, the one with the customer's "
            + "first name, when messages are on; after 5 minutes there, \"Still waiting\", once).\n"
            + "• Dasher takes your receipt photo (on a single order) or your finished item check, and then offers "
            + "Confirm pickup: it taps that and the Continue after it. Every step before it is yours (the item "
            + "check too, unless you turn on " + DASH_SEAL_SWITCH + " below).\n"
            + "• The pickup is confirmed: directions to the customer open (after \"On my way\", when messages are "
            + "on).\n"
            + "• The drop-off itself is yours. Once Dasher shows it is over, the delivered message goes (when messages "
            + "are on).\n\n"
            + "Send messages automatically, just below this switch, is on unless you turn it off. A message goes "
            + "only into the customer's own chat, by its title; one it can't send waits on its card (a "
            + "delivered message is dropped). Your touch, an offer, or another app in front stops a step, and nothing is sent while Dasher "
            + "shows directions.\n\n"
            + "It taps on Dasher's screen (and with messages on, messages customers) for you, and the app can misread "
            + "a screen or GPS. Turn this on only if you accept that.";
    /**
     * Clear history's confirmation: the spec's words, with the unsent automatic diagnostics it also clears (the
     * anonymous-feedback package's addition) kept in the list, and both things of Autopilot's it forgets named: the
     * acceptance rate Dasher showed and the note of its last bar change (AutopilotRuntime.cleared).
     */
    static final String CLEAR_HISTORY = "Removes the offer decisions, waiting estimates, captured screen text, offer "
            + "areas, cached place names, unsent automatic diagnostics, and Autopilot's acceptance-rate reading and "
            + "recent bar changes from this phone, with its note that your minimums grew and the Undo of your last "
            + "accept. "
            + "Your minimums go back to the typical $2.00 a stop, $1.00 a mile and $15 an hour (0.6.54); your other "
            + "rules and Autopilot settings stay.";
    /** The view of Autopilot's details' words ({@link #showAutopilotDetails}). */
    static final int DETAILS_WORDS_ID = 0x4F460104;
    /**
     * What the status line says: the start, paused, Autopilot's status, the wait for a matching offer, or that
     * auto-decline is on. All but the last are a tap away from their own dialog (or resume).
     */
    private static final int SLOT_START = 1;
    private static final int SLOT_PAUSED = 2;
    private static final int SLOT_AUTOPILOT = 3;
    private static final int SLOT_WAIT = 4;
    private static final int SLOT_ON = 5;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (!started) return;
            refresh();
            if (started) handler.postDelayed(this, 1000);
        }
    };
    /**
     * Android's answers that change only when the user changes something, asked at most this often by the
     * once-a-second refresh (each is a call into Android), and again at once when the page resumes or a permission
     * answer comes back.
     */
    static final long ASK_EVERY_MS = 30_000;
    /** Where the phone is, for the map's dot, asked at most this often while the map shows. */
    static final long HERE_EVERY_MS = 5_000;
    private final Asked<Boolean> dasherInstalled = new Asked<>(() -> DasherLaunch.launcher(this) != null);
    private final Asked<Boolean> alertsAllowed = new Asked<>(() -> OfferAlerts.canNotify(this));
    private final Asked<Boolean> locationAllowed = new Asked<>(() -> AreaMap.hasPermission(this));
    private final Asked<Boolean> locationAlways = new Asked<>(() -> AreaMap.hasBackgroundPermission(this));
    private final Asked<Boolean> preciseLocationAllowed = new Asked<>(() -> DeliveryLocation.hasPrecisePermission(this));
    private final Asked<Boolean> batteryRestricted = new Asked<>(() -> BatteryLimits.restricted(this));
    private final Asked<double[]> here = new Asked<>(() -> AreaMap.here(this));
    /** Whether this app may install its updates ("Install unknown apps"): the homepage's Update ready line asks. */
    private final Asked<Boolean> installsAllowed = new Asked<>(() -> getPackageManager().canRequestPackageInstalls());
    /** Whether the page is resumed, so leaving split screen knows whether to start the tilt again. */
    private boolean resumed;
    private boolean started;
    private Ui ui;
    /** The main page's scroller: it scrolls only where even the band and the lines need more. */
    private ScrollView mainPage;
    private ScenePage scene;
    /**
     * The tab on the screen's edge that opens Dasher (0.6.34, in place of the header's Open Dasher): the tab over
     * Dasher's twin, in its place, with Dasher's own icon ({@link DasherTab#showDasher}).
     */
    private DasherTab homeTab;
    /** Where Offer Filter's tab was (its translation) as a drag of it began, and whether one is under way. */
    private float homeTabFromX;
    private float homeTabFromY;
    private boolean homeTabDragging;
    private FrameLayout root;
    /** A card sliding up over the main page for the chosen offer's ticket or the map: the page itself never scrolls. */
    private FrameLayout sheet;
    private DrawerCard sheetCard;
    private TextView areaLine;
    /** Over everything while an update installs; after a minute it offers "Still updating? Continue". */
    private UpdatingCover updatingCover;
    private ScrollView settingsPage;
    /** Settings' own pages (0.6.86): Customer messages, and History & places. */
    private ScrollView messagesPage;
    private ScrollView historyPage;
    /** The Settings page open over its list, or null for the list itself. */
    private ScrollView settingsSubPage;
    private TextView timeScoreState;
    private boolean showingSettings;
    /**
     * The first-run notice, over everything until it is accepted: the homepage shows only it, and nothing behind it
     * is refreshed (no place lookups, no readiness checks).
     */
    private ScrollView notice;

    // Main page: the band along the top.
    /** The latest offer as a label and its badge (0.6.3: never a sentence); a tap opens that offer's ticket. */
    private VerdictTile verdictTile;
    /** Autopilot's chip, the scoring mode's and the status words, in the band's second row. */
    private AutopilotChip.Row chipRow;
    /** The status words beside the chips: the start, paused, Autopilot's status or the wait (as {@code slot} says). */
    private AcceptanceMeter.Words statusLine;
    private AcceptanceMeter meter;
    private int slot = SLOT_ON;
    /** Autopilot's chip at the status line's start, at every size: a tap opens the details, a long press the goal. */
    private AutopilotChip chip;
    /** How offers are judged, beside Autopilot's chip (0.6.86, back from the radar's middle, where it sat on the shape). */
    private ModeChip modeChip;
    /** The skyline's caption: the chosen offer's line ("Latest" or "Selected"), a tap opening its ticket. */
    private TextView offerCaption;
    /** The offer clock drawn in the skyline caption's row while it has no words (0.6.2), and what it shows. */
    private HourBlocks.Face hoursFace;
    private HourBlocks hourBlocks;
    private RecentOffers.Panel offersPanel;
    /** What Autopilot is doing, as last shown. */
    private AutopilotText.Status autopilotStatus;
    /** Told on the main thread after a plan or a commit: the page shows the new status. */
    private final AutopilotRuntime.Listener autopilotListener = () -> {
        if (started) refresh();
    };
    /** The one-time 0.5.0 notice, while it shows; whether this screen looked for it yet. */
    private AlertDialog modelNotice;
    private boolean modelNoticeAsked;
    private boolean readyForOffers;
    private FilterHeroView hero;
    private int shownState;
    private String shownHero = "";
    /**
     * Setup (0.6.26): while Offer Filter cannot filter, and through the first run's walk, its page is the whole screen,
     * one step and one button at a time ({@link SetupFlow} decides, {@link SetupPage} shows).
     */
    private SetupFlow setupFlow;
    private SetupPage setupPage;
    /** Android's question for location came from setup's step: a refusal there is the user's answer, with no toast. */
    private boolean locationFromSetup;
    /** Peek paused itself for a while (never the Settings switch): why, and Resume. */
    private Readiness peekPaused;
    /**
     * Dasher seen only on its launch screen 10 s after a start of this app's
     * ({@link OfferFilterService#launchScreenHeldSince}): "Dasher stuck on its launch screen?" with Recent apps, the
     * user's to tap. Nothing is done to Dasher for it.
     */
    private Readiness launchScreen;
    /**
     * The hold the launch-screen line was last logged as shown for (its start, elapsed real time), so it is logged once
     * per hold.
     */
    private static long launchScreenLogged;
    /**
     * The lines that need the user, under the header: setup, an update, Peek paused, a stop, the one-time cards and
     * note.
     */
    private LinearLayout problems;
    /** The stored route's own line, only while its offer is older than the skyline's (0.6.3: else they mark it). */
    private LinearLayout routeRow;
    private TextView routeNote;
    /** The retired extra-stop fee's note, shown once on the homepage until tapped; null when there is none. */
    private String feeNotice;
    private boolean feeNoticeAsked;
    private LinearLayout feeRow;
    private TextView feeText;

    // Main page: offers.
    private DecisionChartView chart;
    private LinearLayout ticket;
    private Decor.Ticket ticketShape;
    private long shownHistoryVersion = -1;
    /** The newest offer the page has seen (when it was recorded), so the mascot plays out each new one once. */
    private long seenOfferAt = -1;
    private long liveAnimationOfferAt;
    private DecisionLog.Outcome shownOfferOutcome;
    /** A new offer plays out only when decided this recently, a moment after it was recorded (its line settled). */
    private static final long OFFER_FRESH_MS = 20_000;
    private static final long OFFER_SETTLE_MS = 1200;
    /** The rules (Autopilot's bar among them) when the star and the skyline were last drawn. */
    private String shownRules = "";
    private List<DecisionLog.Entry> recentEntries = Collections.emptyList();
    /** The ticket follows each new offer until an older one is picked. */
    private boolean followNewest = true;
    /** The chosen offer's ticket is folded away until its line or a building is tapped. */
    private boolean ticketOpen;
    /** A retained count result older than the visible skyline; no plotted selection is implied. */
    private DecisionLog.Entry countTicket;

    // Main page: minimums and areas.
    private MinimumsStarView minimums;
    /** The band's scoring-mode chip beside Autopilot's (0.6.3: the owner, "the mode button being on the homepage"). */
    /** The main page's empty title: screen readers hear the page's name from it first. */
    private TextView mainTitle;
    /** The sun (or moon) button in the main page's header. */
    private AppearanceButton sunButton;
    private long appearanceCheckedAt = -1;
    private boolean changingAppearance;
    private AreaMapView areaMap;
    private AreaMap.Cell shownArea;
    private String shownAreas = "";
    private double[] areaHere;
    /** What Places shows, for the full map it opens (0.6.86). */
    private List<AreaMap.Cell> areaCells = java.util.Collections.emptyList();
    private java.util.Map<String, String> areaNames = java.util.Collections.emptyMap();
    private String areaHereName;
    private boolean pickedArea;

    // Settings page: only what is set nowhere else, one row each.
    /** Setup that needs a fix and has no row on the homepage; each hidden while all is well. */
    private Readiness doorDashAlerts;
    /** Alerts turned off: setup asks Android once, and this line is where they are allowed after. */
    private Readiness alertsOff;
    /** Android's "Restricted" battery setting stops the update and feedback jobs (BETA-16). */
    private Readiness battery;
    private Readiness location;
    private Readiness locationAllTheTime;
    private Readiness messagesGps;
    private Switch areasToggle;
    private Switch customerMessagesToggle;
    /** Settings' Customer messages row: on or off and how, opening its page (0.6.86). */
    private Button messagesRow;
    /** Settings' History & places row: the offer map's state, opening its page (0.6.86). */
    private Button historyRow;
    private Button customerMessagesRow;
    private Switch dashAutomationToggle;
    private Switch dashAutoSendToggle;
    private Switch dashSealToggle;
    private Switch playlistToggle;
    /** The version line at Settings' end: where updates stand, and a tap checks (0.6.86; the Updates row before). */
    private Button updatesRow;
    /** Feedback, its line saying what waits or what was last sent. */
    private Button feedbackRow;
    private Switch diagnosticsToggle;
    /** The feedback and offer-report dialogs, and what this screen shows of a submission's fate. */
    private FeedbackDialogs feedbackDialogs;
    /** On the homepage after the app stopped unexpectedly, while Share anonymous diagnostics is off. */
    private Readiness stopNotice;
    /** On the homepage: a held, verified update while no dash is on. */
    private UpdateReadyRow updateReady;
    /** One-time cards on the homepage: what Peek does (the first time filtering is on), what is new after an update. */
    private PeekIntroCard peekIntro;
    /** The one-time note that the minimums grew, with Undo and OK (0.5.1). */
    private GrowthCard growthCard;
    /** The note that an offer you accepted set your minimums (0.6.62), with Undo and OK. */
    private AcceptNoteCard acceptNote;
    private WhatsNewCard whatsNew;
    /** This screen was made fresh (not recreated by day and night): its first resume checks at once. */
    private boolean freshScreen;

    /** Day or night as chosen with the sun and moon, for every view and dialog of this screen. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        android.content.res.Configuration chosen = Appearance.override(base);
        if (chosen != null) applyOverrideConfiguration(chosen);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        freshScreen = state == null;
        ui = new Ui(this);
        // The pictures in the round for this palette, decoded off this thread while the page is built (0.6.16).
        Art.preload(ui);
        // A crash notes where it happened (never what was on screen), for the next start's summary.
        StopReports.install(this);
        feedbackDialogs = new FeedbackDialogs(this, ui, this::feedbackChanged);
        OfferAlerts.ensureChannel(this);
        FilterStore.forgetRetiredEmail(this);
        // Settings has no Automatic updates switch any more: an "off" kept from an older version is cleared once.
        Updater.retireSwitch(this);
        // What an older version kept of Dasher's screens (it could hold a payment card page) goes once, off this thread.
        DiagnosticLog.cleanUpSoon(this);
        // What the retired GitHub connection and its report queues left goes once, off this thread.
        LegacyReportingCleanup.cleanUpSoon(this);
        // Retires an old extra-stop fee now, so its note is ready for the homepage.
        FilterStore.load(this);
        if (state != null) {
            feeNotice = state.getString(FEE_NOTICE);
            feeNoticeAsked = state.getBoolean(FEE_NOTICE + "_asked", false);
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(ui.page);
        setupFlow = new SetupFlow(this, NOTIFICATION_PERMISSION_REQUEST, this::askLocationFromSetup,
                this::startFromSetup, this::setMyOwnFromSetup);
        scene = new ScenePage(this, ui);
        mainPage = addPage(root, scene);
        LinearLayout settings = ui.column();
        settingsPage = addPage(root, settings);
        LinearLayout messages = ui.column();
        messagesPage = addPage(root, messages);
        LinearLayout history = ui.column();
        historyPage = addPage(root, history);
        buildMain(scene);
        buildSettings(settings);
        buildMessagesPage(messages);
        buildHistoryPage(history);
        buildHomeTab(root);
        buildSheet(root);
        // Setup's page over the pages while it has a step, under an update's cover and the notice.
        setupPage = new SetupPage(this, ui, (step, action) -> {
            setupFlow.act(step, action);
            refresh();
        }, this::toggleAutoDecline, this::stuckInSetup);
        root.addView(setupPage.view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        updatingCover = new UpdatingCover(this, ui, root);
        notice = NoticePage.build(this, ui, this::acceptNotice, this::finish, this::read);
        root.addView(notice, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        Updater.relaunched(this);

        setContentView(root);
        styleSystemBars(this, ui);
        fitToSystemBars(root);
        if (state != null) settingsSubPage = settingsPageNamed(state.getString(SETTINGS_PAGE, ""));
        showSettings(state != null && state.getBoolean(SHOWING_SETTINGS, false));
        showNotice(!Consent.accepted(this));
        // How the last process ended, and a dash that went quiet meanwhile, are looked at off this thread.
        StopReports.checkSoon(this);
        DashSummary.checkSoon(this);
        // Feedback still waiting (its job lost to a crash, a reboot or a stop) goes now, off this thread.
        FeedbackOutbox.resume(this);
        // Today's anonymous count, if due (never before the notice is accepted), goes off this thread.
        DailyCount.trigger(this);
        if (Consent.accepted(this)) feedbackDialogs.restore(state);
        Updater.schedule(this);
        refresh();
    }

    /** In Settings, reading a ticket or the map, the notice or setup: an update waits rather than interrupt. */
    @Override public boolean midTask() {
        return noticeShown() || setupShown() || showingSettings
                || (sheet != null && sheet.getVisibility() == View.VISIBLE);
    }

    private boolean setupShown() {
        return setupPage != null && setupPage.shown();
    }

    private boolean noticeShown() {
        return notice != null && notice.getVisibility() == View.VISIBLE;
    }

    /** The notice alone, or the pages as they were; screen readers reach only what is shown. */
    private void showNotice(boolean shown) {
        notice.setVisibility(shown ? View.VISIBLE : View.GONE);
        if (shown) {
            mainPage.setVisibility(View.GONE);
            hideSettingsPages();
            sheet.setVisibility(View.GONE);
            syncHomeTab();
            root.setBackgroundColor(ui.page);
        } else {
            showSettings(showingSettings);
        }
    }

    /**
     * I understand: kept at once, then what waited for it begins. The screen is read now and Dasher's notifications
     * are replayed (a replay never rings, declines or hides anything).
     */
    private void acceptNotice() {
        // A re-accepting reader just read what changed in the notice's box: the What is new card stays away.
        boolean toldWhatChanged = !BundledNotes.noticeChanges(NoticePage.acceptedBefore(this)).isEmpty();
        Consent.accept(this);
        OfferFilterService.playlistChanged();
        if (toldWhatChanged) WhatsNewCard.toldByNotice(this);
        showNotice(false);
        forgetAnswers();
        OfferNotificationService.rulesChanged();
        OfferFilterService.requestCheckFromNotification();
        // Nothing was scheduled or checked before (0.6.18): the first update check runs now.
        Updater.noticeAccepted(this);
        // Nor planned (0.6.19): Autopilot's plan now, so the bar it is heading for shows at once.
        AutopilotRuntime.noticeAccepted(this);
        refresh();
    }

    /** One of the bundled texts, on its own page. */
    private void read(LegalTexts.Doc doc) {
        open(LegalActivity.intent(this, doc));
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(SHOWING_SETTINGS, showingSettings);
        state.putString(SETTINGS_PAGE, settingsSubPage == messagesPage ? "messages"
                : settingsSubPage == historyPage ? "history" : "");
        // Taken once from the store: a recreated page (a resize, day and night) keeps showing it until it is tapped.
        if (feeNotice != null) state.putString(FEE_NOTICE, feeNotice);
        state.putBoolean(FEE_NOTICE + "_asked", feeNoticeAsked);
        feedbackDialogs.save(state);
    }

    /** Back from Settings returns to the main page; back from the main page leaves. */
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        // While updating, nothing is to be interrupted; the new version opens by itself.
        if (updatingCover.shown()) return;
        // Back from the notice is Not now: the app closes, and the notice comes again next time. Back from setup
        // leaves too: there is nothing behind it until it is done.
        if (noticeShown() || setupShown()) super.onBackPressed();
        else if (sheet.getVisibility() == View.VISIBLE) closeSheet();
        else if (showingSettings && settingsSubPage != null) showSettingsPage(null);
        else if (showingSettings) showSettings(false);
        else super.onBackPressed();
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        handler.removeCallbacks(refresh);
        handler.post(refresh);
        // Results of submissions reach this screen only while it is started.
        feedbackDialogs.start();
        // Autopilot's plans and commits reach this screen while it is started; a plan for display is asked for now.
        AutopilotRuntime.listen(autopilotListener);
        AutopilotRuntime.requestPlan(this, AutopilotRuntime.Trigger.RESUME);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        appearanceCheckedAt = -1;
        // Sound left turned down by a decline the screen reader could not finish is put back here too.
        if (!OfferFilterService.isConnected()) OfferSilencer.restore(this);
        Updater.foreground(this);
        // Back from Android's settings, perhaps: ask again.
        forgetAnswers();
        // Back from Android's settings: what setup sent the user there to do is looked at once (never behind the
        // notice); its page then shows the next step.
        setupFlow.resumed(noticeShown());
        followSplit(isInMultiWindowMode());
        handler.removeCallbacks(refresh);
        handler.post(refresh);
        // Opening the app checks at once; coming back to it checks at most every five minutes.
        Updater.check(this, freshScreen ? UpdateCadence.Trigger.OPENED : UpdateCadence.Trigger.RESUMED, null);
        freshScreen = false;
        // Where Dasher is now, not at Dasher's next event: the tab over Dasher goes as this page comes in front.
        OfferFilterService.lookSoon(windowsLooked);
    }

    @Override public void onMultiWindowModeChanged(boolean inMultiWindow, Configuration configuration) {
        super.onMultiWindowModeChanged(inMultiWindow, configuration);
        followSplit(inMultiWindow);
        OfferFilterService.lookSoon(windowsLooked);
        refresh();
    }

    /** The screen reader looked at the windows for this page: refreshed for what it saw. */
    private final Runnable windowsLooked = () -> {
        if (started) refresh();
    };

    /**
     * A finger landing on this page is not on Dasher: in split screen, a touch here during an automatic decline does
     * not hand the offer back (the user's decision). Only its time is passed on, before anything else sees it.
     */
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        OwnWindowTouches.onTouch(event);
        return super.dispatchTouchEvent(event);
    }

    /**
     * Beside another app the page stays on screen for a whole dash: no tilt sensor then, and the drawings' steady
     * motion is calm (about ten frames a second). A whole screen has both back.
     */
    private void followSplit(boolean inMultiWindow) {
        Motion.setCalm(inMultiWindow);
        if (inMultiWindow || !resumed) Tilt.stop();
        else Tilt.start(this);
    }

    private void forgetAnswers() {
        dasherInstalled.forget();
        alertsAllowed.forget();
        locationAllowed.forget();
        locationAlways.forget();
        preciseLocationAllowed.forget();
        batteryRestricted.forget();
        installsAllowed.forget();
        if (setupFlow != null) setupFlow.forget();
        here.forget();
    }

    /** One of Android's answers, kept for a while (see {@link #ASK_EVERY_MS}). Main thread only. */
    static final class Asked<T> {
        private final java.util.function.Supplier<T> ask;
        private T answer;
        private long askedAt;
        private boolean known;

        Asked(java.util.function.Supplier<T> ask) {
            this.ask = ask;
        }

        T get(long keepMs) {
            long now = android.os.SystemClock.uptimeMillis();
            if (!known || now - askedAt >= keepMs || now < askedAt) {
                answer = ask.get();
                askedAt = now;
                known = true;
            }
            return answer;
        }

        T get() {
            return get(ASK_EVERY_MS);
        }

        void forget() {
            known = false;
        }
    }

    @Override protected void onPause() {
        resumed = false;
        feedbackDialogs.cancelExport();
        refreshScreenAwake();
        Tilt.stop();
        Updater.background(this);
        super.onPause();
    }

    @Override protected void onStop() {
        started = false;
        handler.removeCallbacks(refresh);
        feedbackDialogs.stop();
        AutopilotRuntime.unlisten(autopilotListener);
        super.onStop();
    }

    @Override protected void onDestroy() {
        feedbackDialogs.destroy();
        // The notice is kept until a button is tapped: a recreated screen shows it again.
        if (modelNotice != null && modelNotice.isShowing()) modelNotice.dismiss();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        forgetAnswers();
        refresh();
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        // Alerts: the page says it (setup walks on; Settings' line goes, or stays). Location asked from setup: the step
        // walks on, a refusal being the user's answer there (the map stays away until it is allowed in Settings).
        if (requestCode == LOCATION_REQUEST) {
            boolean fromSetup = locationFromSetup;
            locationFromSetup = false;
            if (!granted && !fromSetup) {
                toast("Location not allowed, so no areas are kept. You can allow it in Android's app settings.");
            }
        } else if (requestCode == BACKGROUND_LOCATION_REQUEST) {
            LocationRationale.answered(this, granted);
            if (granted && CustomerMessageStore.tracking(this)) {
                OfferFilterService.customerMessagesConfigChanged();
            }
        } else if (requestCode == PRECISE_LOCATION_REQUEST) {
            if (DeliveryLocation.hasPrecisePermission(this)) {
                OfferFilterService.customerMessagesConfigChanged();
                if (!AreaMap.hasBackgroundPermission(this)) {
                    askForMessagesBackgroundLocation();
                }
            } else {
                toast("Precise GPS not allowed — customer messages will use screen cues only. "
                        + "Allow Precise location in App info.");
            }
        }
    }

    // ---- Pages ----

    private ScrollView addPage(FrameLayout root, View page) {
        // The main page fills exactly one screen; it scrolls only if a very large font leaves no other way.
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVisibility(View.GONE);
        scroll.addView(page, Ui.matchWidth());
        root.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return scroll;
    }

    /** Swaps the pages in place; each keeps its own scroll position. */
    private void showSettings(boolean settings) {
        if (!settings) settingsSubPage = null;
        View shown = !settings ? mainPage : settingsSubPage != null ? settingsSubPage : settingsPage;
        boolean changed = shown.getVisibility() != View.VISIBLE;
        showingSettings = settings;
        mainPage.setVisibility(settings ? View.GONE : View.VISIBLE);
        settingsPage.setVisibility(shown == settingsPage ? View.VISIBLE : View.GONE);
        messagesPage.setVisibility(shown == messagesPage ? View.VISIBLE : View.GONE);
        historyPage.setVisibility(shown == historyPage ? View.VISIBLE : View.GONE);
        if (!settings) feedbackDialogs.cancelExport();
        else if (!noticeShown()) refreshSettings();
        // Behind the status bar: the top of the main page's sky, or the Settings page.
        root.setBackgroundColor(settings ? ui.page : ScenePage.skyTop(ui));
        View focused = getCurrentFocus();
        if (focused != null && !focused.isShown()) focused.clearFocus();
        if (changed) {
            shown.setAlpha(0f);
            shown.animate().alpha(1f).setDuration(160);
        }
        syncHomeTab();
    }

    /** Settings' list and its pages, all hidden (the notice or setup over them). */
    private void hideSettingsPages() {
        settingsPage.setVisibility(View.GONE);
        messagesPage.setVisibility(View.GONE);
        historyPage.setVisibility(View.GONE);
    }

    /** The Settings page a saved state named ("messages", "history"), or null for the list. */
    private ScrollView settingsPageNamed(String name) {
        return "messages".equals(name) ? messagesPage : "history".equals(name) ? historyPage : null;
    }

    /**
     * Setup's page alone while it has a step ({@code step}), or the pages as they were once it has none; screen readers
     * reach only what is shown.
     */
    private void showSetup(SetupFlow.Page step) {
        boolean was = setupPage.shown();
        if (step == null) {
            if (!was) return;
            setupPage.view.setVisibility(View.GONE);
            showSettings(showingSettings);
            return;
        }
        setupPage.show(step);
        setupPage.showToggle(setupToggle());
        if (was) return;
        setupPage.view.setVisibility(View.VISIBLE);
        mainPage.setVisibility(View.GONE);
        hideSettingsPages();
        closeSheet();
        syncHomeTab();
        root.setBackgroundColor(ui.page);
        View focused = getCurrentFocus();
        if (focused != null && !focused.isShown()) focused.clearFocus();
    }

    /**
     * A sky strip across the top of a page: the title and its round buttons. Settings' ({@code back}) has its own strip
     * of sky, Back and the title. The main page's is only the band's buttons (0.6.3; {@link FluidLayout} puts them at
     * the end of the chips' row, or on their own row under it in a narrow window): Navigate, the sun and Settings, each
     * round button 48 dp with 4 dp before it and the sun 56 dp, after its title, an empty heading only screen readers
     * hear (the page's picture needs none) in the band's gap before them. Dasher opens from the tab on the screen's
     * edge (0.6.34), no longer from a button here.
     */
    /**
     * The main page's header: the title's room, then the buttons, which spread evenly across whatever the box has past
     * them (on a row of their own, the band's width; 0.6.12, the owner: "still awkward negative space gaps"), the last at
     * its end. Beside the words its box is just their width, so nothing moves.
     */
    static final class SpreadRow extends LinearLayout {
        SpreadRow(android.content.Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (getChildCount() < 3) return;
            View title = getChildAt(0);
            int shown = 0;
            View first = null;
            View last = null;
            for (int i = 1; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                shown++;
                if (first == null) first = child;
                last = child;
            }
            if (shown < 2 || last == null) return;
            int extra = (r - l) - getPaddingRight() - last.getRight();
            if (extra <= 0) return;
            // The title's room (it shows no words here) joins the spread as the row widens past the buttons' own: the
            // title narrows by what the first button takes of it.
            // It keeps a pixel, so screen readers still find the heading.
            int from = Math.max(title.getLeft() + 1, first.getLeft() - Math.min(first.getLeft() - title.getLeft(), extra));
            if (from < title.getRight()) title.layout(title.getLeft(), title.getTop(), from, title.getBottom());
            int to = (r - l) - getPaddingRight() - last.getWidth();
            int step = 0;
            for (int i = 1; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                child.offsetLeftAndRight(Math.round(from + (to - from) * step / (float) (shown - 1)) - child.getLeft());
                step++;
            }
        }
    }

    private View header(String title, boolean back) {
        return header(title, back, () -> showSettings(false));
    }

    /**
     * A Settings page's header: its own strip of sky, Back ({@code onBack}) and the title, the sun standing further
     * right so it never sits behind a longer title ("Customer messages").
     */
    private View header(String title, Runnable onBack) {
        View header = header(title, true, onBack);
        if (header.getBackground() instanceof Scenery) ((Scenery) header.getBackground()).sunAt(0.86f);
        return header;
    }

    private View header(String title, boolean back, Runnable onBack) {
        LinearLayout header = back ? ui.row() : new SpreadRow(this);
        header.setMinimumHeight(ui.dp(back ? 84 : 56));
        if (!back) {
            // The title takes what the header's box has beside the buttons (the band's gap, as the page leaves it for
            // the title: FluidLayout.BAND_GAP_DP), so a pixel's rounding never pushes Settings past the box's edge.
            TextView name = ui.text("", 22, ui.ink, true);
            name.setContentDescription(title);
            name.setAccessibilityHeading(true);
            name.setMinWidth(ui.dp(FluidLayout.BAND_GAP_DP));
            header.addView(name, new LinearLayout.LayoutParams(ui.dp(FluidLayout.BAND_GAP_DP), ui.dp(48)));
            mainTitle = name;
            header.addView(bandButton(Glyph.Shape.PIN, "Navigate", this::chooseNavigation));
            // The existing sun/moon cycles modes directly; no chooser or duplicate Settings row.
            AppearanceButton sun = new AppearanceButton(this, ui);
            sun.show(Appearance.resolve(this));
            sun.setOnClickListener(tapped -> cycleAppearance());
            header.addView(sun, new LinearLayout.LayoutParams(ui.dp(56), ui.dp(56)));
            scene.setSunAnchor(sun);
            sunButton = sun;
            header.addView(bandButton(Glyph.Shape.SLIDERS, "Settings", () -> showSettings(true)));
            return header;
        }
        // Settings has its own strip of sky; the main page's sky is the whole scene behind it.
        header.setBackground(new Scenery(Scenery.Part.SKY, ui));
        header.setPadding(ui.dp(8), ui.dp(18), ui.dp(12), ui.dp(12));
        header.addView(iconButton(Glyph.Shape.BACK, "Back", onBack));
        TextView name = ui.text(title, 22, ui.ink, true);
        name.setPadding(ui.dp(8), 0, 0, 0);
        name.setAccessibilityHeading(true);
        header.addView(name, Ui.weighted());
        return header;
    }

    /** A round button of the main page's band: 48 dp, 4 dp after what stands before it (0.6.3; it was 52 dp). */
    private ImageButton bandButton(Glyph.Shape icon, String description, Runnable action) {
        ImageButton button = iconButton(icon, description, action);
        button.setBackground(ui.rounded(ui.surface, ui.dark ? 0x40FFFFFF : 0x330B0B0B, 24));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48));
        params.setMarginStart(ui.dp(4));
        button.setLayoutParams(params);
        return button;
    }

    /** A round button carrying a drawn icon; its description is what screen readers say. */
    private ImageButton iconButton(Glyph.Shape icon, String description, Runnable action) {
        ImageButton button = new ImageButton(this);
        button.setImageDrawable(new Glyph(icon, ui.ink, ui.dp(24)));
        button.setContentDescription(description);
        // A long press names it, for eyes as screen readers hear it.
        button.setTooltipText(description);
        button.setBackground(ui.rounded(ui.surface, ui.dark ? 0x40FFFFFF : 0x330B0B0B, 26));
        button.setOnClickListener(clicked -> action.run());
        button.setLayoutParams(new LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)));
        return button;
    }

    /**
     * Dasher's own icon, as this phone's home screen draws it, for Offer Filter's tab (the owner, 12 October 2026, of
     * the drawn phone with a pin in it the header's Open Dasher first had: it "isn't clear visually what it does").
     * Only the icon is asked of Android: nothing of Dasher is opened or read for it. The drawn phone when Android
     * cannot give it.
     */
    private android.graphics.drawable.Drawable dashersIcon() {
        try {
            android.graphics.drawable.Drawable icon = getPackageManager().getApplicationIcon(DASHER_PACKAGE);
            int size = ui.dp(48);
            android.graphics.Bitmap drawn = android.graphics.Bitmap.createBitmap(size, size,
                    android.graphics.Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, size, size);
            icon.draw(new android.graphics.Canvas(drawn));
            return new android.graphics.drawable.BitmapDrawable(getResources(), drawn);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return new Glyph(Glyph.Shape.PHONE, ui.ink, ui.dp(24));
        }
    }

    // ---- Offer Filter's tab, which opens Dasher ----

    /**
     * Offer Filter's own tab (0.6.34, the owner: "door dash swap button should be same as offer filter swap button on
     * its screen", "the tab"): over the pages, under the sheet, setup's page, an update's cover and the notice. A tap
     * opens Dasher as its launcher icon does, at the user's tap only; a drag moves it, and the tab over Dasher with it.
     */
    private void buildHomeTab(FrameLayout root) {
        homeTab = new DasherTab(this, ui, new DasherTab.Listener() {
            @Override public void tapped() {
                String said = DasherLaunch.openDasher(MainActivity.this);
                if (said != null) toast(said);
            }

            @Override public void held() {
                // No hold here: pausing is the mascot's, on this screen.
            }

            @Override public void dragStarted() {
                homeTabDragging = true;
                homeTabFromX = homeTab.getTranslationX();
                homeTabFromY = homeTab.getTranslationY();
                homeTab.setLook(DasherTab.Look.FLOATING, homeTab.onRight(), false);
            }

            @Override public void dragged(float dx, float dy) {
                android.graphics.Rect box = homeTabBox();
                float wide = Math.max(0, box.width() - ui.dp(DasherTab.WIDTH_DP));
                float tall = Math.max(0, box.height() - ui.dp(DasherTab.HEIGHT_DP));
                homeTab.setTranslationX(Math.max(0, Math.min(wide, homeTabFromX + dx)));
                homeTab.setTranslationY(Math.max(0, Math.min(tall, homeTabFromY + dy)));
            }

            @Override public void dropped() {
                homeTabDragging = false;
                // It lands on the nearer edge, where it was let go, at the height it was let go (kept in its band).
                android.graphics.Rect box = homeTabBox();
                boolean right = homeTab.getTranslationX() + ui.dp(DasherTab.WIDTH_DP) / 2f > box.width() / 2f;
                rememberHomeTab(right, Math.round(homeTabWindowTop(homeTab.getTranslationY())));
                placeHomeTab();
            }

            @Override public boolean move(DasherTab.Move how) {
                String orientation = homeTabOrientation();
                boolean right = DasherOverlay.tabOnRight(MainActivity.this, orientation);
                int full = getWindow().getDecorView().getHeight();
                int top = DasherOverlay.tabTop(0, full, DasherOverlay.tabTopShare(MainActivity.this, orientation), ui);
                int next = how == DasherTab.Move.UP ? top - ui.dp(DasherOverlay.STEP_DP)
                        : how == DasherTab.Move.DOWN ? top + ui.dp(DasherOverlay.STEP_DP) : top;
                next = Math.max(DasherOverlay.minTop(0, full, ui), Math.min(DasherOverlay.maxTop(0, full, ui), next));
                if (how == DasherTab.Move.OTHER_SIDE) right = !right;
                else if (next == top) return false;
                rememberHomeTab(right, next);
                placeHomeTab();
                return true;
            }
        });
        homeTab.showDasher(dashersIcon());
        homeTab.setVisibility(View.GONE);
        root.addView(homeTab, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START));
        root.addOnLayoutChangeListener((view, l, t, r, b, oldL, oldT, oldR, oldB) -> placeHomeTab());
    }

    /** The box the tab moves in: the root's, inside its system bars, in the root's own coordinates. */
    private android.graphics.Rect homeTabBox() {
        return new android.graphics.Rect(root.getPaddingLeft(), root.getPaddingTop(),
                root.getWidth() - root.getPaddingRight(), root.getHeight() - root.getPaddingBottom());
    }

    /** As the tab over Dasher keeps its place: one for a window wider than tall, one for the rest. */
    private String homeTabOrientation() {
        View window = getWindow().getDecorView();
        return DasherOverlay.orientation(window.getWidth(), window.getHeight());
    }

    /** A translation's top as the window measures it, as the overlay measures Dasher's full-screen window. */
    private float homeTabWindowTop(float translationY) {
        int[] at = new int[2];
        root.getLocationInWindow(at);
        return at[1] + root.getPaddingTop() + translationY;
    }

    private void rememberHomeTab(boolean right, int windowTop) {
        int full = getWindow().getDecorView().getHeight();
        int top = Math.max(DasherOverlay.minTop(0, full, ui), Math.min(DasherOverlay.maxTop(0, full, ui), windowTop));
        DasherOverlay.rememberTab(this, homeTabOrientation(), right,
                full > 0 ? top / (float) full : DasherOverlay.TOP_SHARE);
    }

    /**
     * Puts the tab where the tab over Dasher is: the same edge, the same share of the screen's height (kept off its
     * bars as over Dasher), half tucked past the edge.
     */
    private void placeHomeTab() {
        if (homeTab == null || homeTabDragging || root.getWidth() == 0) return;
        String orientation = homeTabOrientation();
        boolean right = DasherOverlay.tabOnRight(this, orientation);
        int full = getWindow().getDecorView().getHeight();
        int top = DasherOverlay.tabTop(0, full, DasherOverlay.tabTopShare(this, orientation), ui);
        android.graphics.Rect box = homeTabBox();
        int height = ui.dp(DasherTab.HEIGHT_DP);
        float y = top - homeTabWindowTop(0);
        y = Math.max(0, Math.min(Math.max(0, box.height() - height), y));
        homeTab.setLook(DasherTab.Look.REST, right, false);
        homeTab.setMoves(top > DasherOverlay.minTop(0, full, ui), top < DasherOverlay.maxTop(0, full, ui));
        homeTab.setTranslationX(right ? box.width() - ui.dp(DasherTab.WIDTH_DP) : 0);
        homeTab.setTranslationY(y);
    }

    /** Shown only with the homepage itself: Dasher installed, and no Settings, setup page or notice over it. */
    private void syncHomeTab() {
        if (homeTab == null) return;
        boolean shown = mainPage.getVisibility() == View.VISIBLE && !noticeShown() && !setupShown()
                && dasherInstalled.get();
        int visibility = shown ? View.VISIBLE : View.GONE;
        if (homeTab.getVisibility() != visibility) {
            homeTab.setVisibility(visibility);
            if (shown) placeHomeTab();
        }
    }

    /** The padded column a page's content goes in, between its sky and its ground. */
    private LinearLayout body(LinearLayout page) {
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(12));
        page.addView(body, Ui.matchWidth());
        return body;
    }

    /** The drawn hills and road a page ends on. */
    private View ground(LinearLayout page, int heightDp) {
        View ground = new View(this);
        ground.setBackground(new Scenery(Scenery.Part.GROUND, ui));
        ground.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(ground, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(heightDp)));
        return ground;
    }

    private void buildSheet(FrameLayout root) {
        sheet = new FrameLayout(this);
        sheet.setBackground(new android.graphics.drawable.ColorDrawable(0x66000000));
        sheet.setVisibility(View.GONE);
        sheet.setClickable(true);
        sheet.setOnClickListener(tapped -> closeSheet());
        // A drawer: a downward drag closes it, as do a tap on the dimmed page and Back.
        sheetCard = new DrawerCard(this, ui);
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(ui.page);
        float corner = ui.dp(24);
        shape.setCornerRadii(new float[] {corner, corner, corner, corner, 0, 0, 0, 0});
        sheetCard.setBackground(shape);
        sheetCard.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(16));
        // Taps on the card stay on it; only the dimmed page around it closes the sheet.
        sheetCard.setClickable(true);
        View handle = new View(this);
        handle.setBackground(ui.rounded(ui.baseline, 0, 2));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(ui.dp(36), ui.dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = ui.dp(10);
        sheetCard.addView(handle, handleParams);
        ScrollView scroll = new ScrollView(this) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int most = Math.round(root.getHeight() * 0.8f);
                super.onMeasure(widthSpec, most > 0
                        ? MeasureSpec.makeMeasureSpec(most, MeasureSpec.AT_MOST) : heightSpec);
            }
        };
        LinearLayout content = ui.column();
        content.addView(ticket, Ui.matchWidth());
        scroll.addView(content, Ui.matchWidth());
        sheetCard.addView(scroll, Ui.matchWidth());
        sheetCard.setUp(scroll, sheet, this::closeSheet);
        sheet.addView(sheetCard, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        root.addView(sheet, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Slides the sheet up with {@code content} (the ticket or the map) in it. */
    private void openSheet(View content) {
        ticket.setVisibility(content == ticket ? View.VISIBLE : View.GONE);
        if (sheet.getVisibility() == View.VISIBLE) return;
        sheetCard.settle();
        sheet.setVisibility(View.VISIBLE);
        sheet.setAlpha(0f);
        sheet.animate().alpha(1f).setDuration(160);
        sheetCard.setTranslationY(ui.dp(120));
        sheetCard.animate().translationY(0).setDuration(220);
    }

    private void closeSheet() {
        if (sheet.getVisibility() != View.VISIBLE) return;
        sheet.setVisibility(View.GONE);
        if (ticketOpen) setTicketOpen(false);
    }

    // ---- Main page ----

    private void buildMain(ScenePage page) {
        View header = header(AppName.NAME, false);

        // The band along the top (0.6.3): the mascot is the button (a tap pauses, resumes, or with no rule yet offers
        // typical minimums), beside the latest offer's tile and the dash's counts; under them Autopilot's chip, the
        // scoring mode's and the status words, with the header's buttons at their end where the window is wide enough.
        hero = new FilterHeroView(this, ui);
        hero.setOnMascotClickListener(tapped -> toggleAutoDecline());
        hero.setOnCountClickListener(this::openLatestCountedOffer);
        // The latest offer as labels and its badge, never a sentence (the owner, 12 October 2026: "that sentence needs
        // to be removed at all sizes and replaced with more thoughtful, concise (either via label and or graphic)
        // expression"); screen readers hear the whole sentence and its reason, and a tap opens its ticket.
        verdictTile = new VerdictTile(this, ui);
        verdictTile.setOnClickListener(tapped -> openLatestOffer());
        // The status words, 14 sp in the row's 56 dp: with no rule, the start; with Autopilot on, its status in every
        // state, a tap opening its details; else, with Autopilot off, paused (a tap resumes), the wait for a matching
        // offer, or that auto-decline is on. A tap only where they are a touch target wide (the chips and the mascot
        // do the same). Never a live region: Autopilot moving its bar by itself is never announced.
        statusLine = new AcceptanceMeter.Words(this, ui);
        statusLine.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        statusLine.setTextColor(ui.inkSecondary);
        statusLine.setLineSpacing(0, 1.15f);
        statusLine.setMinHeight(ui.dp(48));
        statusLine.setGravity(Gravity.CENTER_VERTICAL);
        meter = new AcceptanceMeter(ui, statusLine);
        statusLine.setCompoundDrawablePadding(ui.dp(6));
        statusLine.setOnClickListener(tapped -> statusTapped());
        // Autopilot's chip at the status line's start, at every size: beside its 48 dp line it costs no height.
        chip = new AutopilotChip(this, ui);
        chip.setOnClickListener(tapped -> showAutopilotDetails());
        chip.setOnLongClickListener(held -> {
            chooseAutopilotGoal();
            return true;
        });
        // The scoring mode beside it (0.6.86): the radar's middle word from 0.6.6 sat on the minimums' shape, and
        // Autopilot's chip stood alone in its row while nothing else needed saying.
        modeChip = new ModeChip(this, ui);
        modeChip.setOnClickListener(tapped -> chooseScoreMode());
        chipRow = new AutopilotChip.Row(this, ui, new TextView[] {chip, modeChip}, statusLine, 14);

        // The lines that need the user, under the header.
        LinearLayout lines = ui.column();
        lines.setPadding(ui.dp(16), 0, ui.dp(16), 0);
        problems = ui.column();
        lines.addView(problems, Ui.matchWidth());
        // A verified update held back while no dash is on: "Update ready · Install now" (the user's own check).
        updateReady = new UpdateReadyRow(this, ui, problems);
        // Peek paused itself for a while (until the next dash, or 15 minutes): why, and the user's own Resume.
        peekPaused = new Readiness(problems, "Peek paused", "Resume", () -> {
            Peek.resumeNow(this);
            refresh();
        });
        // Dasher seen only on its launch screen after a start of this app's: the user may pick its card with the dash
        // in recent apps. Only their tap opens them; nothing automatic acts on Dasher for it.
        launchScreen = new Readiness(problems, DasherLaunch.LAUNCH_SCREEN_LINE, DasherLaunch.LAUNCH_SCREEN_ACTION,
                () -> {
                    toast(DasherLaunch.recentAppsForLaunchScreen(this));
                    refresh();
                });
        launchScreen.spokenAsButton(DasherLaunch.LAUNCH_SCREEN_SPOKEN);
        // After a stop, with Share anonymous diagnostics off: one line offering a report the user still sends.
        // Offered once: the line goes as its dialog opens; the stop stays in diagnostics for a day.
        stopNotice = new Readiness(problems, AppName.NAME + " stopped unexpectedly last time", FeedbackDialogs.TITLE, () -> {
            StopReports.acknowledge(this);
            feedbackDialogs.feedback(Feedback.Category.BUG, true);
            refresh();
        });
        peekIntro = new PeekIntroCard(this, ui, problems, () -> showSettings(true));
        whatsNew = new WhatsNewCard(this, ui, problems);
        growthCard = new GrowthCard(this, ui, problems, this::undoGrowth);
        acceptNote = new AcceptNoteCard(this, ui, problems, () -> {
            rulesChanged();
            refresh();
            toast("Back to what it was before your accept.");
        });
        addFeeNotice(problems);
        // The stored route's own line, only for an offer older than the skyline's (refreshRoute).
        routeRow = ui.row();
        routeRow.setPadding(0, ui.dp(10), 0, 0);
        routeNote = ui.text("", 13, ui.inkSecondary, false);
        routeNote.setCompoundDrawablesRelative(new Glyph(Glyph.Shape.ROAD, ui.inkSecondary, ui.dp(18)), null, null,
                null);
        routeNote.setCompoundDrawablePadding(ui.dp(8));
        routeRow.addView(routeNote, Ui.weighted());
        routeRow.addView(ui.button("Forget", false, () -> {
            ActiveRouteStore.clear(this);
            refresh();
        }));
        lines.addView(routeRow);

        // Then the stage (0.6.86): the hours strip over the skyline, the minimums' constellation with the recent offers'
        // panel beside it, and Places (the offer map) under them in a tall window; the constellation beside the
        // skyline in a short one; and the road along the bottom.
        addMinimums();
        // The hours strip stands in the skyline's caption row, which shows words instead only while an older offer is
        // selected.
        hoursFace = new HourBlocks.Face(ui);
        offerCaption = caption(13, ui.ink, wide -> Math.round(hoursFace.sideFor(wide)));
        offerCaption.setBackground(hoursFace);
        offerCaption.setOnClickListener(tapped -> {
            if (offerCaption.length() > 0 && chart.selectedEntry() != null) setTicketOpen(true);
            else if (hourBlocks != null) showHoursDetails();
        });
        addOffers();
        offersPanel = new RecentOffers.Panel(this, ui);
        offersPanel.setBackground(ui.pressable(12));
        offersPanel.setOnClickListener(tapped -> showRecentOffersDetails());
        addAreas();
        View road = new View(this);
        road.setBackground(new Scenery(Scenery.Part.GROUND, ui));
        page.setParts(verdictTile, chipRow, hero, header, lines, minimums, offerCaption, chart, offersPanel, areaMap,
                areaLine, road);
        // Screen readers hear the page's name first, from the header's empty title, then the latest offer.
        mainTitle.setId(View.generateViewId());
        verdictTile.setId(View.generateViewId());
        mainTitle.setAccessibilityTraversalBefore(verdictTile.getId());
    }

    /**
     * A caption of {@code sp} words in its 48 dp row, wherever the page puts it (its width changes with the window): one
     * line where the words fit, else two, smaller by the least that fits, never below three quarters of the user's size
     * nor below the default size; only words longer still are cut short with a mark (screen readers hear the whole of
     * it). Lines without the font's own padding above and below: with it, two lines at the least size came out taller
     * than the row at twice the font on Android 8. Its side padding is what {@code sides} gives, in pixels, for the
     * width it is measured at (0.6.3: less in a narrow column), set as it is measured: set from a layout listener, it
     * would ask for a layout Android drops, and the words would keep the width they were measured for.
     */
    private TextView caption(float sp, int color, java.util.function.IntUnaryOperator sides) {
        TextView line = new TextView(this) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED) {
                    int side = Math.max(0, sides.applyAsInt(MeasureSpec.getSize(widthSpec)));
                    if (getPaddingLeft() != side || getPaddingRight() != side) setPadding(side, 0, side, 0);
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        line.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
        line.setTextColor(color);
        line.setTypeface(Ui.MEDIUM);
        line.setMaxLines(2);
        line.setEllipsize(android.text.TextUtils.TruncateAt.END);
        line.setGravity(Gravity.CENTER);
        line.setLineSpacing(0, 1f);
        line.setIncludeFontPadding(false);
        int full = Math.round(line.getTextSize());
        int least = Math.min(full, Math.max(Math.round(full * SetupRow.LEAST_SCALE), ui.dp(sp)));
        if (least < full) {
            line.setAutoSizeTextTypeUniformWithConfiguration(least, full, 1, android.util.TypedValue.COMPLEX_UNIT_PX);
        }
        return line;
    }

    private void addOffers() {
        chart = new DecisionChartView(this, ui);
        chart.setOnSelect(entry -> {
            countTicket = null;
            followNewest = !recentEntries.isEmpty() && entry == recentEntries.get(0);
            // By area, the constellation picks out the chosen offer's polygon and score.
            if (minimums != null) minimums.emphasize(followNewest ? null : entry);
            showSelection(entry);
        });
        // A tapped building opens its ticket; the screen's own choice of the newest does not.
        chart.setOnClickListener(tapped -> setTicketOpen(true));
        chart.setOnCount(this::openLatestCountedOffer);
        // The ticket unfolds in the sheet over the page.
        ticket = ui.column();
        ticketShape = new Decor.Ticket(ui);
        ticket.setBackground(ticketShape);
        ticket.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(14));
        ticket.setVisibility(View.GONE);
    }

    /** Unfolds or folds the chosen offer's ticket. */
    private void setTicketOpen(boolean open) {
        countTicket = null;
        ticketOpen = open;
        if (chart.selectedEntry() != null) showSelection(chart.selectedEntry());
        else if (minimums != null) minimums.showTicket(null);
        if (open) openSheet(ticket);
        else if (sheet != null && ticket.getVisibility() != View.VISIBLE) sheet.setVisibility(View.GONE);
    }

    /**
     * An offer picked on the constellation (its mark or its shape) opens exactly as a tap on its building does: chosen
     * in the skyline (and so on the constellation), its ticket unfolded.
     */
    private void openOffer(DecisionLog.Entry entry) {
        if (!chart.choose(entry)) return;
        setTicketOpen(true);
    }

    /** A tap on the latest offer's tile: its ticket, as a tap on its building opens it. */
    private void openLatestOffer() {
        refreshHistory();
        if (!recentEntries.isEmpty()) openOffer(recentEntries.get(0));
    }

    /**
     * The minimums' constellation, where every rule is set, in the page's sky at every window size where it fits. Its
     * knobs set the minimums and its badge the max stops, each saved at once through {@link FilterStore},
     * (the Learn button that turned learning on or off is retired in 0.6.68); a tap
     * on a marked offer opens its ticket, as its building in the skyline does, and a tap off every offer while an older
     * one is chosen chooses the newest again.
     */
    private void addMinimums() {
        minimums = new MinimumsStarView(this, ui);
        minimums.setOfferTaps(new MinimumsStarView.OfferTaps() {
            @Override public void open(DecisionLog.Entry entry) {
                openOffer(entry);
            }

            @Override public void chooseNewest() {
                if (!recentEntries.isEmpty()) chart.choose(recentEntries.get(0));
            }
        });
        minimums.setChanges(new MinimumsStarView.Changes() {
            @Override public void setMinimum(int axis, int cents) {
                MainActivity.this.setMinimum(axis, cents);
            }

            @Override public void setMaxStops(int stops) {
                setStops(stops);
            }

            @Override public void chooseScoreMode() {
                MainActivity.this.chooseScoreMode();
            }
        });
    }

    /**
     * A minimum set on the constellation (a knob let go or adjusted by a screen reader): pay, per mile or per minute of
     * trip time, in cents (0: off), saved at once through {@link FilterStore} and applied to any offer on screen.
     *
     * @return whether the rules were saved
     */
    private boolean setMinimum(int axis, int cents) {
        FilterSettings saved = FilterStore.load(this);
        int value = Math.max(0, Math.min(FilterSettings.MOST_CENTS, cents));
        int flat = axis == AreaScore.PAY ? value : saved.flatCents;
        int mile = axis == AreaScore.MILE ? value : saved.perMileCents;
        int minute = axis == AreaScore.MINUTE ? value : saved.perMinuteCents;
        if (flat == saved.flatCents && mile == saved.perMileCents && minute == saved.perMinuteCents) return false;
        return saveRules(saved, saved.withMinimums(flat, mile, minute));
    }

    /** Max stops set on the constellation's badge (0: no limit), saved at once. @return whether it changed */
    private boolean setStops(int stops) {
        FilterSettings saved = FilterStore.load(this);
        int next = Math.max(0, Math.min(99, stops));
        if (next == saved.maxStops) return false;
        return saveRules(saved, saved.withMaxStops(next));
    }

    /**
     * Saves rules changed on the constellation and applies them to any offer on screen. The on or paused state stays as
     * saved, except that no rule left pauses; a first rule saved while paused says auto-decline stays paused (nothing
     * here ever turns auto-decline on).
     */
    private boolean saveRules(FilterSettings saved, FilterSettings rules) {
        FilterSettings stored = storeRules(saved, rules);
        boolean firstRule = !saved.hasAnyRule() && stored.hasAnyRule() && !stored.enabled;
        if (rules.enabled && !stored.enabled) toast("No rules left, so auto-decline is paused.");
        else if (firstRule) toast(FIRST_RULE);
        return true;
    }

    /**
     * Saves {@code rules} (no rule left pauses auto-decline), tells Autopilot when a minimum or max stops changed (never
     * for pausing or resuming), and applies them to any offer on screen. @return the rules as saved
     */
    private FilterSettings storeRules(FilterSettings saved, FilterSettings rules) {
        if (rules.enabled && !rules.hasAnyRule()) rules = rules.withEnabled(false);
        // Only what this change changed: minimums Autopilot grew since they were loaded stay grown.
        FilterStore.save(this, saved, rules);
        if (rules.flatCents != saved.flatCents || rules.perMileCents != saved.perMileCents
                || rules.perMinuteCents != saved.perMinuteCents || rules.maxStops != saved.maxStops) {
            AutopilotRuntime.rulesChanged(this);
        }
        rulesChanged();
        updateMeter();
        return rules;
    }

    // ---- Autopilot ----

    private void refreshRuleChoices(FilterSettings rules) {
        // The scoring mode is the band's chip beside Autopilot's (0.6.86; the radar's middle word from 0.6.6, the
        // band's chip in 0.6.3, Settings before that).
        if (modeChip != null) modeChip.show(rules.scoreByArea);
    }

    private void chooseScoreMode() {
        FilterSettings rules = FilterStore.load(this);
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(20), 0, ui.dp(20), ui.dp(12));
        android.widget.RadioGroup modes = new android.widget.RadioGroup(this);
        String[] names = {"Strict · every active minimum must be met",
                "Area · stronger pay or rates can compensate for weaker ones"};
        for (int i = 0; i < names.length; i++) {
            android.widget.RadioButton mode = new android.widget.RadioButton(this);
            mode.setId(i + 1);
            mode.setText(names[i]);
            mode.setTextColor(ui.ink);
            mode.setMinHeight(ui.dp(48));
            modes.addView(mode);
        }
        modes.check(rules.scoreByArea ? 2 : 1);
        modes.setOnCheckedChangeListener((group, id) -> {
            FilterStore.setScoreByArea(this, id == 2);
            rulesChanged();
            refresh();
        });
        body.addView(modes, Ui.matchWidth());
        Switch time = ui.toggle(body, "Time-aware scoring", rules.timeAware);
        TextView state = ui.text("", 15, ui.inkSecondary, false);
        timeScoreState = state;
        refreshTimeScoreState(rules);
        time.setOnCheckedChangeListener((view, on) -> {
            FilterStore.setTimeAware(this, on);
            rulesChanged();
            refresh();
        });
        body.addView(state, Ui.matchWidth());
        body.addView(ui.text(TimeScore.EXPLANATION + "\n\nAutopilot applies its bar once. Max stops stays a hard "
                + "limit and missing required facts stay for review. A passing offer is left for you to decide. "
                + "Automatic acceptance is a separate opt-in; it takes every offer that passes Autopilot's bar.\n\n"
                + LEARNING_WORDS, 15, ui.inkSecondary, false), Ui.matchWidth());
        FilterStore.Adoption adoption = FilterStore.pendingAdoption(this);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        AlertDialog dialog = OwnWindowTouches.show(new AlertDialog.Builder(this).setTitle("How offers are judged")
                .setView(scroll).setPositiveButton("Close", null));
        dialog.setOnDismissListener(ignored -> { if (timeScoreState == state) timeScoreState = null; });
        // 0.6.68: Undo last change, which the retired Learn button's Learned minimums held; the homepage's note keeps
        // its own Undo until you close it.
        Button undo = ui.button(UNDO_LAST_CHANGE, false, () -> {
            boolean changed = adoption != null && FilterStore.undoAdoption(this, adoption.id);
            dialog.dismiss();
            if (changed) rulesChanged();
            refresh();
            toast(changed ? "Your minimums from before your last accept are back." : "No minimums changed.");
        });
        undo.setEnabled(adoption != null);
        body.addView(undo, Ui.matchWidth());
    }

    /** How offers are judged's button that puts back the minimums from before your last accept (0.6.68). */
    static final String UNDO_LAST_CHANGE = "Undo last change";
    /** How offers are judged's words on what your accepts do (0.6.68: always, with no Learn switch). */
    static final String LEARNING_WORDS = "When you accept an offer yourself, each minimum it beat rises to what it "
            + "paid on that measure, so your minimums are the highest each one has been on an offer you accepted; "
            + "none is ever lowered. The best offer you accepted scores 100%. Automatic accepts, add-ons, declines and "
            + "unclear acceptances change nothing. Undo last change puts back your minimums from before your last "
            + "accept, until you change them yourself or Clear history.";

    private void refreshTimeScoreState(FilterSettings rules) {
        if (timeScoreState == null) return;
        TimeScore.Weight comparison = TimeScoreRuntime.current(rules, System.currentTimeMillis());
        timeScoreState.setText(TimeScore.describeCurrent(rules, comparison));
        if (rules.timeAware && rules.hasMonetaryRule() && comparison == null) {
            // Reconcile from saved inputs even without a scanner, an active dash or another offer.
            // The result notifies this Activity while started; no computation or history I/O on the UI thread.
            AutopilotRuntime.requestPlan(this, AutopilotRuntime.Trigger.RESUME);
        }
    }


    /** What Autopilot is doing now (finalSpec explainability), as the button, the chip and the status line say it. */
    private AutopilotText.Status autopilotStatus() {
        return AutopilotRuntime.status(this, System.currentTimeMillis(), OfferFilterService.isConnected());
    }

    /** From the chip's details: Autopilot off while on (exactly the minimums again); while off, the goal chooser. */
    private void toggleAutopilot() {
        FilterSettings saved = FilterStore.load(this);
        if (saved.autopilot) {
            AutopilotRuntime.setAutopilot(this, false, saved.autopilotGoalPercent);
            toast(AutopilotText.TOAST_OFF);
            refresh();
        } else if (!saved.hasMonetaryRule()) {
            toast(AutopilotText.TOAST_NEEDS_MINIMUM);
        } else {
            chooseAutopilotGoal();
        }
    }

    /**
     * "What matters more?", a single-choice list with the stored goal checked (70% at first): one tap applies it and
     * closes (Autopilot on with it, or its goal changed while on); "About acceptance rate" explains, leaving the choice
     * open; "Not now" (or Back) leaves Autopilot as it was. While Autopilot is off, one line under the choices says an
     * answer turns it on (the chooser also opens after the starter and the first resume, when no one asked for
     * Autopilot by name); while it is on by default with no goal chosen yet (0.6.2), one line says it is on already and
     * Not now keeps it. Any answer counts as asked. With Autopilot off and no money minimum, it cannot be on: the
     * toast says what is needed.
     */
    private void chooseAutopilotGoal() {
        FilterSettings saved = FilterStore.load(this);
        if (!saved.autopilot && !saved.hasMonetaryRule()) {
            toast(AutopilotText.TOAST_NEEDS_MINIMUM);
            return;
        }
        String[] items = AutopilotText.chooserItems().toArray(new String[0]);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(AutopilotText.CHOOSER_TITLE)
                .setSingleChoiceItems(items, AutopilotText.chooserIndex(saved.autopilotGoalPercent), (dialog, which) -> {
                    dialog.dismiss();
                    chooseGoal(Autopilot.GOALS.get(which));
                })
                .setNeutralButton(AutopilotText.CHOOSER_ABOUT, null)
                .setNegativeButton(AutopilotText.CHOOSER_NOT_NOW, (dialog, which) -> FilterStore.setGoalAsked(this, true))
                .setOnCancelListener(dialog -> FilterStore.setGoalAsked(this, true));
        String under = !saved.autopilot ? AutopilotText.CHOOSER_TURNS_ON
                : !FilterStore.goalAsked(this) ? AutopilotText.CHOOSER_ON_BY_DEFAULT : null;
        if (under != null) {
            TextView words = ui.text(under, 14, ui.inkSecondary, false);
            words.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(4));
            builder.setView(words);
        }
        AlertDialog chooser = OwnWindowTouches.show(builder);
        // About explains without closing the choice.
        android.widget.Button about = chooser.getButton(AlertDialog.BUTTON_NEUTRAL);
        if (about != null) about.setOnClickListener(tapped -> OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle(AutopilotText.CHOOSER_ABOUT)
                .setMessage(AutopilotText.ABOUT_ACCEPTANCE_RATE)
                .setPositiveButton("OK", null)));
    }

    /** A goal chosen: Autopilot on with it (or the goal changed while on), said in a toast. */
    private void chooseGoal(int goal) {
        boolean wasOn = FilterStore.load(this).autopilot;
        AutopilotRuntime.setAutopilot(this, true, goal);
        toast(wasOn ? AutopilotText.toastGoalChanged(goal) : AutopilotText.toastTurnedOn(goal));
        refresh();
    }

    /**
     * Autopilot's details ({@link AutopilotText#detailsLines}): each line only when its facts are known, the words
     * ({@link #DETAILS_WORDS_ID}) and the cost per mile under them scrolling together as the dialog's one view, so its
     * buttons keep their room in a short window at a large font (words set as the dialog's message beside a view of
     * its own would push them out of it); "Let my minimums grow" is gone from 0.6.21, since nothing grows the minimums;
     * its buttons ({@link AutopilotText#detailsButtons}): while on, "Change goal" ("Use typical minimums" while even the
     * lowest bar passes too few and the minimums are not those already), "Turn off" and "Close"; while off, "Turn on"
     * (the goal chooser) and "Close".
     */
    private void showAutopilotDetails() {
        AutopilotText.Status status = autopilotStatus();
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(20), 0, ui.dp(20), ui.dp(4));
        TextView words = ui.text(autopilotDetailWords(status), 16, ui.inkSecondary,
                false);
        words.setId(DETAILS_WORDS_ID);
        // A little room of their own at the sides (0.6.21: in line with the switch's words before).
        words.setPaddingRelative(ui.dp(4), 0, ui.dp(4), ui.dp(4));
        body.addView(words, Ui.matchWidth());
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(AutopilotText.DETAILS_TITLE)
                .setView(scroll);
        for (String button : AutopilotText.detailsButtons(status)) {
            switch (button) {
                case AutopilotText.DETAILS_TYPICAL_MINIMUMS:
                    builder.setNeutralButton(button, (dialog, which) -> {
                        if (useTypicalMinimums("Autopilot's details")) toast(typicalSet());
                    });
                    break;
                case AutopilotText.DETAILS_CHANGE_GOAL:
                    builder.setNeutralButton(button, (dialog, which) -> chooseAutopilotGoal());
                    break;
                case AutopilotText.DETAILS_TURN_OFF:
                case AutopilotText.DETAILS_TURN_ON:
                    builder.setNegativeButton(button, (dialog, which) -> toggleAutopilot());
                    break;
                default:
                    builder.setPositiveButton(button, null);
                    break;
            }
        }
        OwnWindowTouches.show(builder);
    }

    /** Settings' row of skipped stores (0.6.10). */
    static final String SKIPPED_STORES = "Skipped stores";
    static final String SKIPPED_NONE = "None yet. Add a store from an offer's details: \"Skip … from now on\".";
    private Button skippedRow;

    private void showSkippedCount() {
        if (skippedRow == null) return;
        int count = SkipList.stores(this).size();
        ui.setRow(skippedRow, SKIPPED_STORES, count == 0 ? "None" : count + (count == 1 ? " store" : " stores"));
    }

    /** The skipped stores, oldest first; a tap on one asks to stop skipping it. */
    private void showSkippedStores() {
        List<String> stores = SkipList.stores(this);
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(SKIPPED_STORES)
                .setPositiveButton("Close", null);
        if (stores.isEmpty()) builder.setMessage(SKIPPED_NONE);
        else builder.setItems(stores.toArray(new String[0]), (dialog, which) -> {
            String store = stores.get(which);
            OwnWindowTouches.show(new AlertDialog.Builder(this)
                    .setTitle(SKIP_STOP + store + "?")
                    .setMessage("Its offers will be judged by your rules again.")
                    .setNegativeButton("Keep skipping", null)
                    .setPositiveButton("Stop skipping", (again, button) -> {
                        SkipList.remove(this, store);
                        showSkippedCount();
                        toast("Stopped skipping " + store);
                    }));
        });
        OwnWindowTouches.show(builder);
    }


    private String autopilotDetailWords(AutopilotText.Status status) {
        return String.join("\n\n", AutopilotText.detailsLines(status));
    }

    /**
     * With no rule yet: "Start with typical minimums?" "Use these" saves $2.00 a stop, $1.00 a mile and $15 an hour (auto-decline
     * stays paused; the mascot turns it on) and asks for Autopilot's goal; "Set my own" makes the hollow knobs beckon
     * (in a window too short for them, it says how to reach them).
     */
    private void showStarter() {
        OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle(STARTER_TITLE)
                .setMessage(STARTER_TEXT)
                .setPositiveButton(STARTER_USE, (dialog, which) -> {
                    useTypicalMinimums("the start line");
                    chooseAutopilotGoal();
                    toast(FIRST_RULE);
                })
                .setNegativeButton(STARTER_OWN, (dialog, which) -> beckonKnobs()));
    }

    /**
     * Typical minimums ($2.00 a stop, $1.00 a mile, $15 an hour), max stops and the switch as they are, logged as chosen from
     * {@code where}. With Autopilot on its bar goes back to exactly 100% first, so its plan for them starts there (the
     * owner's decision D1). Minimums that are the typical ones already change nothing: the bar stays where Autopilot
     * has it and no change is noted (nothing was changed).
     *
     * @return whether the minimums changed
     */
    private boolean useTypicalMinimums(String where) {
        FilterSettings saved = FilterStore.load(this);
        if (AutopilotText.typicalMinimums(saved)) return false;
        AutopilotRuntime.barBackToMinimums(this);
        storeRules(saved, saved.withMinimums(Autopilot.STARTER_FLAT_CENTS, Autopilot.STARTER_PER_MILE_CENTS,
                Autopilot.STARTER_PER_MINUTE_CENTS));
        DiagnosticLog.log(this, "rules", "typical minimums chosen from " + where);
        return true;
    }

    /**
     * The growth note's Undo ({@link GrowthCard}): the minimums from before the growth come back, only while they are
     * still the grown ones. It is the user's change: applied to any offer on screen like a knob's, and said in a toast.
     */
    private void undoGrowth(long at) {
        AutopilotStore.Grew grew = AutopilotRuntime.growthNote(this);
        if (grew != null && grew.at == at && AutopilotRuntime.undoGrowth(this, at)) {
            rulesChanged();
            updateMeter();
            toast(AutopilotText.growthUndoneToast(grew.grown));
        } else {
            refresh();
        }
    }

    /** "Typical minimums set: $2/stop · $1/mi · $15/hr". */
    private static String typicalSet() {
        return "Typical minimums set: " + DecisionLog.shortMoney(Autopilot.STARTER_FLAT_CENTS) + "/stop · "
                + DecisionLog.shortMoney(Autopilot.STARTER_PER_MILE_CENTS) + "/mi · "
                + DecisionLog.shortMoney(Autopilot.STARTER_PER_MINUTE_CENTS * 60L) + "/hr";
    }

    /**
     * The one-time 0.5.0 notice ({@link FilterStore#peekModelNotice}): what changed, in the owner's order, and, when the
     * minimums would have passed fewer than one in five of the last offers, the pass check and "Use typical minimums"
     * (unless the minimums are the typical ones already: then the check, with OK and "Set up Autopilot"). It stays
     * until a button is tapped (a recreated screen shows it again), and only ever opens once the constellation is on
     * screen ({@link #refresh}).
     */
    private void showModelNotice(String json) {
        org.json.JSONObject facts;
        try {
            facts = new org.json.JSONObject(json);
        } catch (org.json.JSONException unreadable) {
            FilterStore.dismissModelNotice(this);
            return;
        }
        List<String> lines = modelNoticeLines(facts);
        FilterSettings saved = FilterStore.load(this);
        int[] check = passCheck(saved, DecisionLog.recent(this, DecisionLog.MAX_ENTRIES));
        if (check != null) {
            lines.add("Your minimums would have passed " + check[0] + " of your last " + check[1] + " offers.");
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(NOTICE_TITLE)
                .setMessage("• " + String.join("\n\n• ", lines))
                .setCancelable(false);
        if (check != null && !AutopilotText.typicalMinimums(saved)) {
            builder.setPositiveButton(NOTICE_TYPICAL, (dialog, which) -> {
                noticeAnswered();
                if (useTypicalMinimums("the 0.5.0 notice")) toast(typicalSet());
                chooseAutopilotGoal();
            }).setNegativeButton(NOTICE_KEEP, (dialog, which) -> noticeAnswered());
        } else {
            builder.setPositiveButton(NOTICE_OK, (dialog, which) -> noticeAnswered())
                    .setNeutralButton(NOTICE_AUTOPILOT, (dialog, which) -> {
                        noticeAnswered();
                        chooseAutopilotGoal();
                    });
        }
        modelNotice = OwnWindowTouches.show(builder);
    }

    private void noticeAnswered() {
        FilterStore.dismissModelNotice(this);
        modelNotice = null;
    }

    /** Historical migration facts, not current settings: the notice may have waited through later rule changes. */
    static List<String> modelNoticeLines(org.json.JSONObject facts) {
        List<String> lines = new java.util.ArrayList<>();
        if (facts.optBoolean("area")) {
            lines.add("0.5.0 replaced area scoring with strict checks.");
        }
        int perStop = facts.optInt("perStop");
        if (perStop > 0) {
            int folded = facts.optInt("foldedFlat");
            int before = facts.optInt("flatBefore");
            lines.add(folded > before
                    ? "Per stop was removed. Your " + DecisionLog.money(perStop) + " per stop became a "
                            + DecisionLog.money(folded) + " minimum pay, so single orders were judged the same. Use Max "
                            + "stops to limit stacked orders."
                    : "Per stop was removed. Your " + DecisionLog.money(perStop) + " per stop was below your "
                            + DecisionLog.money(before) + " minimum pay, so single orders were judged the same. Use Max "
                            + "stops to limit stacked orders.");
        }
        int buffer = facts.optInt("buffer", FilterSettings.BAR_AT_MINIMUMS);
        if (buffer != FilterSettings.BAR_AT_MINIMUMS) {
            List<String> now = new java.util.ArrayList<>();
            if (facts.optInt("newFlat") > 0) now.add(DecisionLog.money(facts.optInt("newFlat")));
            if (facts.optInt("newMile") > 0) now.add(DecisionLog.money(facts.optInt("newMile")) + "/mi");
            if (facts.optInt("newMinute") > 0) now.add(DecisionLog.money(facts.optInt("newMinute") * 60L) + "/hr");
            lines.add("Your " + buffer + "% buffer was built into these minimums"
                    + (now.isEmpty() ? "." : ": " + String.join(" · ", now) + "."));
        }
        if (facts.optInt("perItem") > 0) {
            lines.add("Pay per item is gone: shopping time is already in each offer's minutes.");
        }
        if (facts.optBoolean("adaptive")) {
            lines.add("The old learned minimums were deleted; they only ever rose.");
        }
        if (facts.optInt("hotspot") > 0) lines.add("The hotspot rule is gone: its distance could never be read.");
        if (facts.optBoolean("autoAcceptOff")) {
            lines.add("Auto-accept was turned off because your rules changed. You can change it in Settings.");
        }
        if (facts.optBoolean("paused")) lines.add("No rule was left, so auto-decline was paused.");
        lines.add("Area scoring is back as a choice on the homepage (the word in the radar's middle), and offers you "
                + "accept now raise your minimums. No old learned values were carried over, and Autopilot remains "
                + "separate.");
        return lines;
    }

    /**
     * The notice's pass check: of the newest {@link #PASS_CHECK_LINES} standalone, non-replay lines with pay, miles
     * and minutes read, how many {@code rules} pass at exactly 100%: {k, n}, only when {@code n ≥ 20} and
     * {@code k × 5 < n}; else null.
     */
    static int[] passCheck(FilterSettings rules, List<DecisionLog.Entry> newestFirst) {
        FilterSettings exact = rules.withMinimumScalePercent(FilterSettings.BAR_AT_MINIMUMS);
        int counted = 0;
        int passed = 0;
        for (DecisionLog.Entry entry : newestFirst) {
            if (counted >= PASS_CHECK_LINES) break;
            OfferSnapshot facts = entry.facts;
            if (entry.addOn || entry.replay || entry.action == DecisionLog.Action.REPLAY || facts.payCents == null
                    || facts.miles == null || facts.minutes == null) continue;
            counted++;
            if (OfferRule.evaluate(facts, exact).result == OfferRule.Result.KEEP) passed++;
        }
        return counted >= PASS_CHECK_LEAST && passed * 5 < counted ? new int[] {passed, counted} : null;
    }

    /**
     * The ground: the offer areas as a map, beside or under the constellation at every window size where they fit, and
     * one line under it naming the chosen area, which opens it in Maps. Before location is allowed (or with mapping
     * turned off), a tap on the map asks for it.
     */
    private void addAreas() {
        areaMap = new AreaMapView(this, ui);
        // A tap on the square already named (the best, until another is picked) opens it in Maps: the line under the
        // map that did is gone (0.6.6).
        areaMap.setOnSelect(cell -> {
            if (shownArea != null && shownArea.row == cell.row && shownArea.col == cell.col) {
                openArea();
                return;
            }
            pickedArea = true;
            showArea(cell);
        });
        // Places zooms to one place (0.6.86); its corner control opens every square.
        areaMap.setOnExpand(this::openFullMap);
        areaMap.setOnClickListener(tapped -> {
            if (!AreaMap.enabled(this)) {
                AreaMap.setEnabled(this, true);
                refresh();
            }
            if (!AreaMap.hasPermission(this)) askForLocation();
        });
        // One line where it fits (else two, its rate and count a little smaller), a 48 dp target under the map.
        // Its sides 8 dp in a column 120 dp wide, 16 dp from 200 dp, in step (0.6.3: they were 16 dp at every width).
        areaLine = caption(13, ui.ink, wide -> ui.dp(8) + Math.round(ui.dp(8)
                * Math.max(0f, Math.min(1f, (wide - ui.dp(120)) / (float) ui.dp(80)))));
        areaLine.setBackground(ui.pressable(12));
        areaLine.setOnClickListener(tapped -> openArea());
        areaLine.setVisibility(View.GONE);
    }

    // ---- Settings page ----

    /** Settings' groups and pages (0.6.86). */
    static final String DASHING_GROUP = "While dashing";
    static final String MESSAGES_GROUP = "Customer messages";
    static final String HISTORY_GROUP = "Offers & history";
    static final String HELP_GROUP = "Help & privacy";
    static final String JESUS_GROUP = "JesusLovesYou.xyz features";
    static final String PLAYLIST_SWITCH = "Play the Audio Bible on connect";
    static final String PLAYLIST_LINE = "Plays or resumes the NKJV Audio Bible playlist in YouTube when you plug in or "
            + "connect something to listen on";
    static final String PLAYLIST_TITLE = "Play the Audio Bible on connect?";
    static final String PLAYLIST_MESSAGE = "When you plug in an aux cord or headphones, or connect Bluetooth or USB audio, "
            + AppName.NAME + " opens YouTube and plays the NKJV Audio Bible playlist from where you last were in it.\n\n"
            + "\u2022 To know that place it reads what YouTube says it is playing (the title, channel, length and "
            + "position), through the notification access you gave, and whether other apps are playing. It keeps only "
            + "the playlist's video you heard last and how far in, on this phone. Listening from before you turn "
            + "this on is not known.\n"
            + "\u2022 It leaves a call or other audio alone, and waits for an offer, a dash step or the lock screen.\n"
            + "\u2022 Over Dasher or a map it goes back there once YouTube plays. To keep hearing it then, YouTube needs "
            + "picture-in-picture or Premium.";
    static final String HISTORY_PAGE = "History & places";
    static final String AREAS_SWITCH = "Offer map";
    static final String AREAS_LINE = "Where offers came in, in squares of about 2 km";
    static final String HISTORY_KEPT = "Kept on this phone: your latest 200 offers, the offer map's squares (about 2 km "
            + "each, up to 300) and 24 hours of logs. Clear history removes them; your rules stay.";

    /**
     * Settings (0.6.86, the owner: "we also need to simplify the settings screen substantially"): what needs a fix
     * across the app, only while it does, then ten rows in four groups. While dashing: the four switches for what
     * happens on Dasher's screen. Customer messages: one row, opening its own page (the switch, style and stages,
     * Automate dash steps, and the GPS fix while one is needed). Offers & history: Skipped stores, and History &
     * places, a page with the offer map's switch, its location fixes, what is kept and Clear history. Help & privacy:
     * Feedback & help (the setup guide is in its form) and the two privacy switches. Then the version line, whose tap
     * checks for updates as the Updates row's did, the bundled texts, Tip and the signature.
     * Saved minimums are on the homepage's constellation, the learner's switch is its round button and the scoring
     * mode is the band's chip beside Autopilot's (0.6.3): none of them is here.
     */
    private void buildSettings(LinearLayout page) {
        page.addView(header("Settings", true));
        LinearLayout body = body(page);

        LinearLayout setup = ui.column();
        body.addView(setup, Ui.matchWidth());
        // DoorDash's offer channel sounded for an offer (so for declined ones too): its own page lets the user silence
        // it. Dasher still rings for an offer itself beside its offer channel made with no sound
        // (OfferNotificationService.ringsByItself); silenced on any other channel (Silent, its sound and pop-up off, or
        // held back by Do Not Disturb), an offer Offer Filter cannot judge gets Offer Filter's own card, ringing once,
        // instead (OfferNotificationService.alertsByItself): following this Fix never leaves an offer with no alert.
        alertsOff = new Readiness(setup, ALERTS_OFF, () -> setupFlow.allowAlerts());
        doorDashAlerts = new Readiness(setup, "DoorDash's offer alert also sounded", this::openDoorDashChannel);
        battery = new Readiness(setup, BatteryLimits.PROBLEM, () -> BatteryLimits.open(this, this::open));

        LinearLayout dashing = section(body, DASHING_GROUP, true);
        declineSlider = ui.slider(dashing, DECLINE_SLIDER, DECLINE_OFF_STOP, declineStop(),
                MainActivity::declineStopName, MainActivity::declineStopLine, this::setDeclineStop);
        Switch mute = ui.toggle(dashing, "Quiet Dasher while declining",
                FilterStore.silenceWhileDeclining(this));
        mute.setOnCheckedChangeListener((view, on) -> FilterStore.setSilenceWhileDeclining(this, on));
        // Peek (on unless turned off): Dasher is brought up for a moment to read a background offer.
        Switch peek = ui.toggle(dashing, "Peek at background offers", FilterStore.peek(this));
        peek.setText(ui.twoLines("Peek at background offers", Peek.LOCKED_NOTE));
        peek.setOnCheckedChangeListener((view, on) -> {
            if (on == FilterStore.peek(this)) return;
            FilterStore.setPeek(this, on);
            DiagnosticLog.log(this, "peek", "turned " + (on ? "on" : "off") + " in Settings");
        });
        Switch autoAccept = ui.toggle(dashing, "Auto-accept matching offers", FilterStore.autoAcceptEnabled(this));
        autoAccept.setOnCheckedChangeListener((view, on) -> {
            if (on == FilterStore.autoAcceptEnabled(this)) return;
            if (!on) {
                FilterStore.setAutoAcceptEnabled(this, false);
                DiagnosticLog.log(this, "auto-accept", "turned off in Settings");
                return;
            }
            // The switch stays off until the separate commitment is explicitly confirmed.
            autoAccept.setChecked(false);
            OwnWindowTouches.show(new AlertDialog.Builder(this)
                    .setTitle(AUTO_ACCEPT_TITLE)
                    .setMessage(AUTO_ACCEPT_MESSAGE)
                    .setNegativeButton("Not now", null)
                    .setPositiveButton("Enable auto-accept", (dialog, which) -> {
                        FilterStore.setAutoAcceptEnabled(this, true);
                        autoAccept.setChecked(true);
                        DiagnosticLog.log(this, "auto-accept", "explicitly enabled in Settings");
                    }));
        });

        // Automate dash steps (0.6.84; its own feature from 0.6.92): off until its own confirmation, with or without
        // Customer delivery messages; whether its steps send messages is its own switch just below.
        dashAutomationToggle = ui.toggle(dashing, DASH_AUTOMATION_SWITCH, DashAutomationStore.enabled(this));
        dashAutomationToggle.setText(ui.twoLines(DASH_AUTOMATION_SWITCH, dashAutomationLine()));
        dashAutomationToggle.setOnCheckedChangeListener((view, on) -> {
            if (on == DashAutomationStore.enabled(this)) return;
            if (!on) {
                DashAutomationStore.setEnabled(this, false);
                DiagnosticLog.log(this, "dashflow", "dash flow automation turned off in Settings");
                OfferFilterService.customerMessagesConfigChanged();
                refreshSettings();
                return;
            }
            // The switch stays off until the confirmation is explicitly accepted.
            dashAutomationToggle.setChecked(false);
            OwnWindowTouches.show(new AlertDialog.Builder(this)
                    .setTitle(DASH_AUTOMATION_TITLE)
                    .setMessage(DASH_AUTOMATION_MESSAGE)
                    .setNegativeButton("Not now", null)
                    .setPositiveButton("Turn on", (dialog, which) -> {
                        DashAutomationStore.setEnabled(this, true);
                        dashAutomationToggle.setChecked(true);
                        DiagnosticLog.log(this, "dashflow", "dash flow automation explicitly turned on in Settings");
                        OfferFilterService.customerMessagesConfigChanged();
                        if (!DeliveryLocation.hasReadyLocation(this)) askForPreciseLocation();
                        refreshSettings();
                    }));
        });
        dashAutoSendToggle = ui.toggle(dashing, DASH_AUTO_SEND_SWITCH, DashAutomationStore.sendsMessages(this));
        dashAutoSendToggle.setText(ui.twoLines(DASH_AUTO_SEND_SWITCH, DASH_AUTO_SEND_LINE));
        dashAutoSendToggle.setPadding(ui.dp(24), dashAutoSendToggle.getPaddingTop(),
                dashAutoSendToggle.getPaddingRight(), dashAutoSendToggle.getPaddingBottom());
        dashAutoSendToggle.setVisibility(DashAutomationStore.enabled(this) ? View.VISIBLE : View.GONE);
        dashAutoSendToggle.setOnCheckedChangeListener((view, on) -> {
            if (on == DashAutomationStore.sendsMessages(this)) return;
            DashAutomationStore.setSendsMessages(this, on);
            DiagnosticLog.log(this, "dashflow", "dash steps' messages turned " + (on ? "on" : "off") + " in Settings");
            OfferFilterService.customerMessagesConfigChanged();
        });

        // Seal bag by social contract (0.7.62): off until its own confirmation.
        dashSealToggle = ui.toggle(dashing, DASH_SEAL_SWITCH, DashAutomationStore.sealChosen(this));
        dashSealToggle.setText(ui.twoLines(DASH_SEAL_SWITCH, DASH_SEAL_LINE));
        dashSealToggle.setPadding(ui.dp(24), dashSealToggle.getPaddingTop(), dashSealToggle.getPaddingRight(),
                dashSealToggle.getPaddingBottom());
        dashSealToggle.setVisibility(DashAutomationStore.enabled(this) ? View.VISIBLE : View.GONE);
        dashSealToggle.setOnCheckedChangeListener((view, on) -> {
            if (on == DashAutomationStore.sealChosen(this)) return;
            if (!on) {
                DashAutomationStore.setSealChosen(this, false);
                DiagnosticLog.log(this, "dashflow", "seal bag turned off in Settings");
                return;
            }
            dashSealToggle.setChecked(false);
            OwnWindowTouches.show(new AlertDialog.Builder(this)
                    .setTitle(DASH_SEAL_TITLE)
                    .setMessage(DASH_SEAL_MESSAGE)
                    .setNegativeButton("Not now", null)
                    .setPositiveButton("Turn on", (dialog, which) -> {
                        DashAutomationStore.setSealChosen(this, true);
                        dashSealToggle.setChecked(true);
                        DiagnosticLog.log(this, "dashflow", "seal bag explicitly turned on in Settings");
                    }));
        });

        // Customer messages: one row; its switch, style and stages are on its own page.
        LinearLayout messages = section(body, MESSAGES_GROUP, false);
        messagesRow = ui.listRow(messages, CustomerMessageDialogs.SWITCH_TITLE, () -> showSettingsPage(messagesPage));

        LinearLayout offers = section(body, HISTORY_GROUP, false);
        // The skip list (0.6.10) exists nowhere else: its stores, each removable.
        skippedRow = ui.listRow(offers, SKIPPED_STORES, this::showSkippedStores);
        showSkippedCount();
        historyRow = ui.listRow(offers, HISTORY_PAGE, () -> showSettingsPage(historyPage));

        // The Audio Bible at a listening device's connection (0.7.94): off until its own confirmation.
        LinearLayout jesus = section(body, JESUS_GROUP, false);
        playlistToggle = ui.toggle(jesus, PLAYLIST_SWITCH, PlaylistStore.enabled(this));
        playlistToggle.setText(ui.twoLines(PLAYLIST_SWITCH, playlistLine()));
        playlistToggle.setOnCheckedChangeListener((view, on) -> {
            if (on == PlaylistStore.enabled(this)) return;
            if (!on) {
                PlaylistStore.setEnabled(this, false);
                DiagnosticLog.log(this, "playlist", "turned off in Settings");
                OfferFilterService.playlistChanged();
                refreshSettings();
                return;
            }
            playlistToggle.setChecked(false);
            if (getPackageManager().getLaunchIntentForPackage(PlaylistPlayer.YOUTUBE) == null) {
                Toast.makeText(this, "The YouTube app is not installed.", Toast.LENGTH_LONG).show();
                return;
            }
            OwnWindowTouches.show(new AlertDialog.Builder(this)
                    .setTitle(PLAYLIST_TITLE)
                    .setMessage(PLAYLIST_MESSAGE)
                    .setNegativeButton("Not now", null)
                    .setPositiveButton("Turn on", (dialog, which) -> {
                        PlaylistStore.setEnabled(this, true);
                        playlistToggle.setChecked(true);
                        DiagnosticLog.log(this, "playlist", "explicitly turned on in Settings");
                        OfferFilterService.playlistChanged();
                        refreshSettings();
                    }));
        });

        LinearLayout help = section(body, HELP_GROUP, false);
        // The feedback form, with the website's install and setup guide at its top (BETA-22; 0.6.86).
        feedbackRow = ui.listRow(help, FeedbackDialogs.SETTINGS, () -> feedbackDialogs.feedback(null, null));
        // The one diagnostics switch (0.6.34): off unless the user turns it on (no update does), and only after its own
        // confirmation (FeedbackDialogs.diagnostics, which refreshes Settings as it turns on).
        diagnosticsToggle = ui.toggle(help, Feedback.DIAGNOSTICS_SWITCH, Feedback.diagnosticsOn(this));
        diagnosticsToggle.setText(ui.twoLines(Feedback.DIAGNOSTICS_SWITCH, Feedback.DIAGNOSTICS_LINE));
        diagnosticsToggle.setOnCheckedChangeListener((view, on) -> {
            if (on == Feedback.diagnosticsOn(this)) return;
            if (!on) {
                Feedback.setDiagnostics(this, false);
                refresh();
                return;
            }
            diagnosticsToggle.setChecked(false);
            feedbackDialogs.diagnostics();
        });
        // On unless the user turns it off: once a UTC day, the app's version, whether this install was counted before
        // and the day's random token (DailyCount). Off cancels its job and discards the day's token, on looks at
        // today's count, both off this thread.
        Switch dailyCount = ui.toggle(help, DailyCount.SWITCH, DailyCount.on(this));
        dailyCount.setText(ui.twoLines(DailyCount.SWITCH, DailyCount.SWITCH_LINE));
        dailyCount.setOnCheckedChangeListener((view, on) -> DailyCount.setOn(this, on));

        // The version line (with its small Beta label, BETA-22) and where updates stand. Checks are always automatic;
        // a tap checks now, or, with a verified update waiting only for updates to be allowed, opens that switch.
        // Public signed updates need no user account.
        updatesRow = versionLine(body);
        // The terms, the privacy text and the licence, bundled: they open with no connection; then the ways to tip.
        LinearLayout texts = ui.row();
        texts.setGravity(Gravity.CENTER_HORIZONTAL);
        for (LegalTexts.Doc doc : LegalTexts.Doc.values()) texts.addView(ui.link(doc.title, () -> read(doc)));
        if (!Support.methods().isEmpty()) texts.addView(ui.link("Tip", this::chooseTip));
        body.addView(texts, Ui.matchWidth());
        ImageView closing = new ImageView(this);
        closing.setImageDrawable(new SettingsSignatureDrawable(getResources()));
        closing.setContentDescription("Jesus Loves You. We love each other because He loves us first. 1 John 4:19.");
        closing.setAdjustViewBounds(true);
        closing.setScaleType(ImageView.ScaleType.FIT_CENTER);
        closing.setMaxWidth(ui.dp(121)); // 55% of the previous 220 dp signature.
        closing.setMaxHeight(ui.dp(113)); // Scaled height plus breathing room before the passage.
        closing.setColorFilter(ui.dark ? android.graphics.Color.WHITE : 0xFF776550);
        closing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        // A tap opens the emblem's own page in the browser; the app sends nothing with it.
        closing.setOnClickListener(v -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(SIGNATURE_LINK))));
        LinearLayout.LayoutParams signature = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        signature.gravity = Gravity.CENTER_HORIZONTAL;
        signature.topMargin = ui.dp(16);
        signature.bottomMargin = ui.dp(12);
        body.addView(closing, signature);
        ground(page, 170);
    }

    /**
     * Settings' Customer messages page (0.6.86): the feature's switch, its style and stages, the GPS fix while one is
     * needed, and Automate dash steps, which works only with the messages on.
     */
    private void buildMessagesPage(LinearLayout page) {
        page.addView(header(MESSAGES_GROUP, () -> showSettingsPage(null)));
        LinearLayout body = body(page);
        customerMessagesToggle = ui.toggle(body, CustomerMessageDialogs.SWITCH_TITLE,
                CustomerMessageStore.enabled(this));
        customerMessagesToggle.setText(ui.twoLines(CustomerMessageDialogs.SWITCH_TITLE,
                CustomerMessageDialogs.SWITCH_LINE));
        customerMessagesToggle.setOnCheckedChangeListener((view, on) -> {
            if (on == CustomerMessageStore.enabled(this)) return;
            if (!on) {
                CustomerMessageStore.setEnabled(this, false);
                OfferFilterService.customerMessagesConfigChanged();
                DiagnosticLog.log(this, "messages", "customer delivery messages turned off in Settings");
                refreshSettings();
                return;
            }
            customerMessagesToggle.setChecked(false);
            CustomerMessageDialogs.confirmEnable(this, customerMessagesToggle, () -> {
                OfferFilterService.customerMessagesConfigChanged();
                if (!DeliveryLocation.hasReadyLocation(this)) askForPreciseLocation();
                refreshSettings();
            });
        });
        LinearLayout fixes = ui.column();
        body.addView(fixes, Ui.matchWidth());
        messagesGps = new Readiness(fixes, "Customer messages need precise GPS", this::askForPreciseLocation);
        customerMessagesRow = ui.listRow(body, CustomerMessageDialogs.CUSTOMIZE_ROW,
                () -> CustomerMessageDialogs.showCustomize(this, ui, this::refreshSettings, this::askForPreciseLocation));
        ui.setRow(customerMessagesRow, CustomerMessageDialogs.CUSTOMIZE_ROW, CustomerMessageStore.summary(this));
        ground(page, 170);
    }

    /**
     * Settings' History & places page (0.6.86): the offer map's switch and its location fixes while one is needed,
     * what is kept on the phone, and Clear history.
     */
    private void buildHistoryPage(LinearLayout page) {
        page.addView(header(HISTORY_PAGE, () -> showSettingsPage(null)));
        LinearLayout body = body(page);
        areasToggle = ui.toggle(body, AREAS_SWITCH, AreaMap.enabled(this));
        areasToggle.setText(ui.twoLines(AREAS_SWITCH, AREAS_LINE));
        areasToggle.setOnCheckedChangeListener((view, on) -> {
            if (on == AreaMap.enabled(this)) return;
            AreaMap.setEnabled(this, on);
            if (on && !AreaMap.hasPermission(this)) askForLocation();
            refresh();
        });
        LinearLayout fixes = ui.column();
        body.addView(fixes, Ui.matchWidth());
        location = new Readiness(fixes, "The offer map needs location", this::askForLocation);
        locationAllTheTime = new Readiness(fixes, "The offer map needs location all the time", this::askForLocation);
        TextView kept = ui.note(HISTORY_KEPT);
        kept.setPadding(ui.dp(4), ui.dp(14), ui.dp(4), ui.dp(4));
        body.addView(kept, Ui.matchWidth());
        ui.listRow(body, "Clear history", this::confirmClearHistory);
        ground(page, 170);
    }

    /** A group's heading, then the column its rows go in (the first closer under the page's sky). */
    private LinearLayout section(LinearLayout body, String title, boolean first) {
        TextView heading = ui.heading(body, title);
        if (first) {
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) heading.getLayoutParams();
            params.topMargin = ui.dp(14);
            heading.setLayoutParams(params);
        }
        LinearLayout group = ui.column();
        body.addView(group, Ui.matchWidth());
        return group;
    }

    /**
     * Settings' version line: "Offer Filter v0.6.86 [Beta] · Not a DoorDash app.", and under it where updates stand
     * ("Updates: …", in link ink, so "Tap Updates" in the updater's own words still names it). A tap is the user's own
     * update check, as the Updates row's was (0.6.86), or opens Android's switch while a verified update waits only
     * for updates to be allowed.
     */
    private Button versionLine(LinearLayout body) {
        Button line = new Button(this);
        line.setAllCaps(false);
        line.setTypeface(android.graphics.Typeface.DEFAULT);
        line.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        line.setTextColor(ui.inkSecondary);
        line.setGravity(Gravity.CENTER);
        line.setMinHeight(ui.dp(48));
        line.setMinimumHeight(ui.dp(48));
        line.setMinWidth(0);
        line.setMinimumWidth(0);
        line.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6));
        line.setStateListAnimator(null);
        line.setBackground(ui.pressable(12));
        line.setOnClickListener(tapped -> {
            if (Updater.waitsForPermission(this)) open(UpdateNotices.allowUpdates(this));
            else Updater.check(this, true, null);
        });
        LinearLayout.LayoutParams params = Ui.matchWidth();
        params.topMargin = ui.dp(28);
        body.addView(line, params);
        return line;
    }

    /** The version line's words: the version and, under it, where updates stand; unchanged words are not set again. */
    private void showVersionLine() {
        String version = Updater.version(this);
        String status = Updater.status(this);
        android.text.SpannableStringBuilder words = new android.text.SpannableStringBuilder(
                BetaProgram.footer(ui, version)).append('\n');
        int start = words.length();
        words.append("Updates: ").append(status);
        words.setSpan(new android.text.style.ForegroundColorSpan(ui.link), start, words.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        words.setSpan(new android.text.style.RelativeSizeSpan(13f / 12f), start, words.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (!android.text.TextUtils.equals(words, updatesRow.getText())) updatesRow.setText(words);
        updatesRow.setContentDescription(BetaProgram.footerSaid(version) + " Updates: " + status
                + (Updater.waitsForPermission(this) ? "" : " Double tap to check for updates."));
    }

    /**
     * Opens one of Settings' own pages over its list ({@code page}: the Customer messages or History & places page),
     * or, with null, goes back to the list. Back from a page returns to the list, and from the list to the homepage.
     */
    private void showSettingsPage(ScrollView page) {
        settingsSubPage = page;
        showSettings(true);
    }

    /** The configured ways to tip, to choose from; each opens only at the user's tap. */
    private void chooseTip() {
        List<Support.Method> methods = Support.methods();
        if (methods.isEmpty()) return;
        String[] labels = new String[methods.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = methods.get(i).label;
        OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle("Tip with")
                .setItems(labels, (dialog, which) ->
                        open(new Intent(Intent.ACTION_VIEW, Uri.parse(Support.link(methods.get(which))))))
                .setNegativeButton("Cancel", null));
    }

    // ---- State ----

    private void cycleAppearance() {
        if (changingAppearance) return;
        if (!Appearance.choose(this, Appearance.mode(this).next())) {
            toast("Theme could not be saved. Please try again.");
            return;
        }
        appearanceCheckedAt = -1;
        refreshAppearance();
        Appearance.State state = Appearance.resolve(this);
        toast(state.mode.label + (state.mode == Appearance.Mode.AUTO && state.clockFallback
                ? " · 6 am–6 pm local-clock fallback" : ""));
    }

    /** A visible page follows sunrise/sunset within a minute; no timer or location read while stopped. */
    private boolean refreshAppearance() {
        if (changingAppearance) return true;
        long now = android.os.SystemClock.uptimeMillis();
        if (appearanceCheckedAt >= 0 && now >= appearanceCheckedAt && now - appearanceCheckedAt < 60_000) return false;
        appearanceCheckedAt = now;
        Appearance.State appearance = Appearance.resolve(this);
        if (sunButton != null) sunButton.show(appearance);
        if (appearance.night == ui.dark) return false;
        changingAppearance = true;
        recreate();
        return true;
    }

    private void refreshScreenAwake() {
        int flag = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        if (resumed && OfferFilterService.isConnected() && !Dashing.isPaused(this)
                && ScreenAwake.wanted(this)) getWindow().addFlags(flag);
        else getWindow().clearFlags(flag);
    }

    private void refresh() {
        refreshScreenAwake();
        if (statusLine == null || noticeShown()) return;
        if (refreshAppearance()) return;
        // Setup's page alone while a step is due (0.6.26): nothing behind it is refreshed.
        SetupFlow.Page step = setupFlow.page();
        showSetup(step);
        if (step != null) {
            updatingCover.refresh();
            return;
        }
        FilterSettings saved = FilterStore.load(this);
        refreshTimeScoreState(saved);
        int state = saved.enabled ? 1 : saved.hasAnyRule() ? 2 : 3;
        shownState = state;
        hero.setAction(saved.enabled ? SetupPage.PAUSE : saved.hasAnyRule() ? SetupPage.RESUME : "Set up rules");
        // Offer Filter's tab, whenever Dasher is installed (0.6.34, in place of the header's Open Dasher).
        syncHomeTab();

        boolean readerConnected = OfferFilterService.isConnected();
        // Alerts are not needed to filter (0.6.26): auto-decline works with them off.
        readyForOffers = saved.enabled && saved.hasAnyRule() && readerConnected
                && OfferNotificationService.isConnected();
        QualifyingWait.Estimate estimate = QualifyingWaitStore.estimate(this, saved);
        boolean showWait = readyForOffers && estimate.status == QualifyingWait.Status.READY
                && QualifyingWaitStore.observingWaiting(this);
        AutopilotText.Status status = autopilotStatus();
        refreshAutopilot(status);
        boolean installs = installsAllowed.get();
        // Allowed (from the Update ready line, the notice or Settings): the notice goes and Settings stops asking.
        if (installs) Updater.installsAllowed(this);
        updateReady.refresh(installs);
        // Only while the Settings switch is on: Peek turned off there is the user's own choice, not a pause.
        String paused = FilterStore.peek(this) ? Peek.pausedWhy(this) : null;
        if (paused != null) peekPaused.problem("Peek paused: " + paused);
        peekPaused.update(paused == null);
        long stuck = OfferFilterService.launchScreenHeldSince(this);
        if (stuck != 0 && stuck != launchScreenLogged) {
            launchScreenLogged = stuck;
            DiagnosticLog.log(this, "launch", "launch-screen line shown");
        }
        // No hold now: the next one is logged as shown, whenever it began.
        if (stuck == 0) launchScreenLogged = 0;
        launchScreen.update(stuck == 0);
        stopNotice.update(Feedback.diagnosticsOn(this) || !StopReports.unacknowledged(this));
        peekIntro.refresh(saved.enabled);
        whatsNew.refresh();
        growthCard.refresh();
        acceptNote.refresh(status);
        refreshFeeNotice();
        // The status line beside the chip: the start with no rule; with Autopilot on, its status in every state of
        // the spec's (auto-decline paused among them: the sleeping mascot resumes); with Autopilot off, paused, that
        // nothing is declined (a tap resumes), else the wait, or that auto-decline is on.
        String guarded = TimeModeGuard.line(this);
        if (!saved.hasAnyRule()) {
            showSlot(SLOT_START, START_LINE, null, ui.link);
        } else if (!saved.enabled && guarded != null) {
            // Paused by the Earn by Time guard (TimeModeGuard): its line, whether or not Autopilot is on.
            showSlot(SLOT_PAUSED, guarded, guarded + ": nothing is declined. Resume auto-decline", ui.ink);
        } else if (saved.autopilot) {
            if (AutopilotText.meters(status)) {
                int fill = status.belowGoal() ? Ui.resultColor(OfferRule.Result.REVIEW)
                        : Ui.resultColor(OfferRule.Result.KEEP);
                String rate = AutopilotText.arShort(status);
                String goal = rate + " / " + status.goal + "%";
                showSlot(SLOT_AUTOPILOT, meterWords(AutopilotText.meterLabel(status), goal, fill),
                        AutopilotText.chipDescription(status), ui.inkSecondary);
                meter.set(status.shownArPercent(), status.goal, fill);
                showMeter(meterWords(AutopilotText.meterLabel(status), goal, fill), meterWords(AutopilotText.METER_SHORT, goal, fill),
                        meterWords(AutopilotText.METER_SHORT, rate, fill));
            } else {
                showSlot(SLOT_AUTOPILOT, AutopilotText.statusLine(status), AutopilotText.chipDescription(status),
                        ui.inkSecondary);
            }
        } else if (!saved.enabled) {
            showSlot(SLOT_PAUSED, PAUSED_LINE, PAUSED_LINE + ": nothing is declined. Resume auto-decline", ui.ink);
        } else if (status.shownArPercent() >= 0) {
            // Autopilot off, the acceptance rate known (0.6.8: the owner, with Autopilot off, saw no rate at all): the
            // meter with the rate alone, no goal, since nothing pursues one.
            int rate = status.shownArPercent();
            String words = (status.arSource == Autopilot.ArSource.ESTIMATE ? "~" : "") + rate + "%";
            showSlot(SLOT_ON, meterWords("ACCEPTANCE  ", words, ui.ink), "Acceptance rate " + rate + " percent", ui.inkSecondary);
            meter.set(rate, 0, ui.inkSecondary);
            showMeter(meterWords("ACCEPTANCE  ", words, ui.ink), meterWords(AutopilotText.METER_SHORT, words, ui.ink));
        } else if (showWait) {
            showSlot(SLOT_WAIT, estimate.label(), null, ui.inkSecondary);
        } else {
            // Nothing to add: the awake mascot already says auto-decline is on (the owner, 11 October 2026: no
            // sentence for what a picture shows). Screen readers hear it from the mascot.
            showSlot(SLOT_ON, "", null, ui.inkSecondary);
        }

        refreshHistory();
        OfferSnapshot route = ActiveRouteStore.load(this);
        refreshVerdict(route);
        refreshRoute(route);
        refreshRuleChoices(saved);
        refreshOfferCaption(chart.selectedEntry());
        refreshLive();
        // Rules saved elsewhere, and Autopilot moving its bar or another goal chosen without a new offer in the
        // history: the star and the skyline's rails follow them as well.
        String rules = saved.describe() + "/" + saved.autopilot + "/" + saved.autopilotGoalPercent;
        if (!rules.equals(shownRules)) {
            shownRules = rules;
            updateMeter();
        }
        refreshAreas();
        showWhenWorks();
        refreshHero(saved.enabled ? FilterHeroView.State.ON
                : saved.hasAnyRule() ? FilterHeroView.State.PAUSED : FilterHeroView.State.OFF);
        updatingCover.refresh();
        refreshSettings();
        // The one-time 0.5.0 notice, once the screen is up (never behind the first-run notice), and only once the
        // constellation it speaks of is on screen: in a window too short for it, it waits in the store (only a button
        // closes it) until the window gives the page room.
        if (started && scene.stageShown() && !modelNoticeAsked) {
            modelNoticeAsked = true;
            String notice = FilterStore.peekModelNotice(this);
            if (notice != null) showModelNotice(notice);
        }
    }

    /**
     * Autopilot as everything on the page shows it: the constellation's dashed shape, and the chip,
     * amber by one rule (below the goal). Quiet: nothing is announced when Autopilot moves the bar by itself.
     */
    private void refreshAutopilot(AutopilotText.Status status) {
        autopilotStatus = status;
        minimums.setAutopilot(status.on, status.bar, status.belowGoal());
        chip.show(status);
        // The chart's purple line says what holds the bar (0.6.67): "Platinum bar 37%".
        if (chart != null) chart.setBarReason(AutopilotText.barLineWord(status));
    }

    /**
     * The status line, as {@code which} says: its words, what screen readers hear, its ink, and whether a tap does
     * something.
     */
    private void showSlot(int which, CharSequence words, String said, int color) {
        slot = which;
        showMeter(false);
        // Nothing to say (Autopilot waiting, say, whose chip says it all and opens its details): no words, no tap, and
        // nothing for screen readers to stop on.
        boolean blank = words.length() == 0;
        if (blank) said = null;
        if (!words.toString().contentEquals(statusLine.getText()) || words instanceof android.text.Spanned) {
            statusLine.setText(words);
        }
        if (!java.util.Objects.equals(said, statusLine.getContentDescription() == null ? null
                : statusLine.getContentDescription().toString())) {
            statusLine.setContentDescription(said);
        }
        if (statusLine.getCurrentTextColor() != color) statusLine.setTextColor(color);
        android.graphics.Typeface face = which == SLOT_START || which == SLOT_PAUSED ? Ui.MEDIUM
                : android.graphics.Typeface.DEFAULT;
        if (statusLine.getTypeface() != face) statusLine.setTypeface(face);
        // A tap only where the row gives the words a touch target's width (AutopilotChip.Row).
        chipRow.setWordsTappable(which != SLOT_ON && !blank);
        int important = blank ? View.IMPORTANT_FOR_ACCESSIBILITY_NO : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO;
        if (statusLine.getImportantForAccessibility() != important) statusLine.setImportantForAccessibility(important);
    }

    /**
     * The acceptance meter after the status words on their one line ({@link AcceptanceMeter}), or none: drawn as their
     * background, it takes none of their room (until 0.6.10 its track ran under them, which read as a line break).
     */
    private void showMeter(boolean shown) {
        if (!shown) statusLine.forms((CharSequence[]) null);
        if ((statusLine.getBackground() == meter) == shown) return;
        statusLine.setBackground(shown ? meter : null);
    }

    /**
     * The meter with the status words in {@code forms}, longest first: the first that leaves its track room on their
     * one line ({@link AcceptanceMeter.Words}; 0.6.11, never wrapped).
     */
    private void showMeter(CharSequence... forms) {
        showMeter(true);
        statusLine.forms(forms);
    }

    /** "ACCEPTANCE 7% / 70%": the {@code label} small and quiet, the rate bold in the fill's {@code ink}. */
    private static CharSequence meterWords(String label, String rate, int ink) {
        android.text.SpannableStringBuilder words = new android.text.SpannableStringBuilder(label);
        words.setSpan(new android.text.style.RelativeSizeSpan(0.8f), 0, words.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int start = words.length();
        int slash = rate.indexOf(" / ");
        words.append(rate);
        int end = slash < 0 ? words.length() : start + slash;
        words.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, end,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        words.setSpan(new android.text.style.ForegroundColorSpan(ink), start, end,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return words;
    }

    /** The status line's tap: the starter, resume, Autopilot's details, or how long until a matching offer. */
    private void statusTapped() {
        switch (slot) {
            case SLOT_START:
                showStarter();
                break;
            case SLOT_PAUSED:
                toggleAutoDecline();
                break;
            case SLOT_AUTOPILOT:
                showAutopilotDetails();
                break;
            case SLOT_WAIT:
                OwnWindowTouches.show(new AlertDialog.Builder(this)
                        .setTitle("Time until a matching offer")
                        .setMessage(QualifyingWaitStore.estimate(this, FilterStore.load(this)).detail())
                        .setPositiveButton("OK", null));
                break;
            default:
                break;
        }
    }

    /**
     * The latest offer at the top of the page, at every window size (the owner: an offer dinged in split screen and
     * Dasher showed only "Finding offers"): its tile's badge, pay, tag, age and trip, with the stored {@code route}'s
     * road and stops when it is that offer (0.6.3, {@link VerdictTile}; never a sentence). Screen readers hear the
     * verdict ({@link #verdict}) and its reason; the reason is in its ticket too. With no offer yet, whether everything
     * is ready.
     */
    private void refreshVerdict(OfferSnapshot route) {
        DecisionLog.Entry latest = recentEntries.isEmpty() ? null : recentEntries.get(0);
        verdictTile.show(latest, readyForOffers, System.currentTimeMillis(), route);
    }

    /** Settings' rows: what needs a fix, each group's line, and where the accountless updater stands. */
    /** The Audio Bible switch's second line: what it does, or while on, where it goes on from. */
    private String playlistLine() {
        Playlist.Place place = PlaylistStore.enabled(this) ? PlaylistStore.place(this) : null;
        return place == null ? PLAYLIST_LINE : "Next: " + Playlist.words(Playlist.start(place));
    }

    private void refreshSettings() {
        if (declineSlider != null) declineSlider.show(declineStop());
        if (playlistToggle != null) playlistToggle.setText(ui.twoLines(PLAYLIST_SWITCH, playlistLine()));
        alertsOff.update(alertsAllowed.get());
        doorDashAlerts.update(!FilterStore.doorDashChannelAlerts(this));
        battery.update(!batteryRestricted.get());
        showVersionLine();
        // What waits to send is read only while Settings shows, and as it opens.
        if (showingSettings) ui.setRow(feedbackRow, FeedbackDialogs.SETTINGS, Feedback.status(this));
        boolean diagnostics = Feedback.diagnosticsOn(this);
        if (diagnosticsToggle.isChecked() != diagnostics) diagnosticsToggle.setChecked(diagnostics);
        boolean messagesOn = CustomerMessageStore.enabled(this);
        if (customerMessagesToggle != null && customerMessagesToggle.isChecked() != messagesOn) {
            customerMessagesToggle.setChecked(messagesOn);
        }
        // The Customer messages row (0.6.86): off, or on with its style, its GPS and whether dash steps are automated.
        if (messagesRow != null) {
            ui.setRow(messagesRow, CustomerMessageDialogs.SWITCH_TITLE, !messagesOn ? "Off"
                    : "On · " + CustomerMessageStore.summary(this)
                            );
        }
        if (messagesGps != null) {
            boolean precise = preciseLocationAllowed.get();
            boolean always = locationAlways.get();
            if (!precise) {
                messagesGps.problem("Customer messages need precise GPS");
            } else if (!always) {
                messagesGps.problem("Customer messages need GPS all the time");
            }
            messagesGps.update(!(messagesOn || DashAutomationStore.enabled(this)) || (precise && always));
        }
        if (customerMessagesRow != null) {
            ui.setRow(customerMessagesRow, CustomerMessageDialogs.CUSTOMIZE_ROW, CustomerMessageStore.summary(this));
        }
        if (dashAutomationToggle != null) {
            boolean automate = DashAutomationStore.enabled(this);
            if (dashAutomationToggle.isChecked() != automate) dashAutomationToggle.setChecked(automate);
            if (dashAutoSendToggle != null) {
                dashAutoSendToggle.setVisibility(automate ? View.VISIBLE : View.GONE);
                boolean sends = DashAutomationStore.sendsMessages(this);
                if (dashAutoSendToggle.isChecked() != sends) dashAutoSendToggle.setChecked(sends);
            }
            if (dashSealToggle != null) {
                dashSealToggle.setVisibility(automate ? View.VISIBLE : View.GONE);
                boolean seals = DashAutomationStore.sealChosen(this);
                if (dashSealToggle.isChecked() != seals) dashSealToggle.setChecked(seals);
            }
            String line = dashAutomationLine();
            if (!line.equals(shownAutomationLine)) {
                shownAutomationLine = line;
                dashAutomationToggle.setText(ui.twoLines(DASH_AUTOMATION_SWITCH, line));
            }
        }
    }

    /** The automation switch's second line as last set, so a refresh sets its words only when they change. */
    private String shownAutomationLine;

    /** The automation switch's line: what it does, or that it needs customer messages on to do anything. */
    private String dashAutomationLine() {
        return DASH_AUTOMATION_LINE;
    }

    /** A submission changed (sent, waiting, refused): Settings' line follows, if the page is up. */
    private void feedbackChanged() {
        if (!noticeShown()) refreshSettings();
    }

    /**
     * The homepage's one-time note that an older version's extra-stop fee was retired: taken from the store the first
     * time the homepage shows (never behind the first-run notice), kept through a recreation, gone once tapped.
     */
    private void addFeeNotice(LinearLayout parent) {
        feeRow = ui.row();
        feeRow.setBackground(ui.pressable(16));
        feeRow.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6));
        feeRow.setMinimumHeight(ui.dp(48));
        feeRow.setClickable(true);
        feeRow.setFocusable(true);
        feeRow.setOnClickListener(tapped -> {
            feeNotice = null;
            refreshFeeNotice();
        });
        View sign = new View(this);
        sign.setBackground(new Glyph(Glyph.Shape.PIN, ui.accent, ui.dp(20)));
        sign.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        feeRow.addView(sign, new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)));
        feeText = ui.text("", 14, ui.ink, false);
        feeText.setPadding(ui.dp(10), 0, ui.dp(8), 0);
        feeRow.addView(feeText, Ui.weighted());
        feeRow.addView(ui.text("OK", 15, ui.accent, true));
        feeRow.setVisibility(View.GONE);
        parent.addView(feeRow, Ui.matchWidth());
    }

    private void refreshFeeNotice() {
        if (!feeNoticeAsked) {
            feeNoticeAsked = true;
            feeNotice = FilterStore.takeStopFeeNotice(this);
        }
        boolean shown = feeNotice != null;
        if (shown && !feeNotice.contentEquals(feeText.getText())) {
            feeText.setText(feeNotice);
            feeRow.setContentDescription(feeNotice + " OK.");
        }
        if (shown != (feeRow.getVisibility() == View.VISIBLE)) feeRow.setVisibility(shown ? View.VISIBLE : View.GONE);
    }

    /** While dashing, the searchlights sweep the sky; screen readers hear it from the mascot. */
    private void refreshLive() {
        boolean live = Dashing.now(this);
        scene.setWatching(live);
        hero.setWatching(live);
    }

    private void refreshHistory() {
        long version = DecisionLog.version();
        if (version == shownHistoryVersion) return;
        shownHistoryVersion = version;
        List<DecisionLog.Entry> recent = DecisionLog.recent(this, DecisionLog.MAX_ENTRIES);
        recentEntries = recent;
        long seenBefore = seenOfferAt;
        noteNewOffer(recent);
        // A new offer brings the skyline back to the newest, and with it the offer clock in the caption's row, unless an
        // older offer's ticket is open (0.6.12; the owner, 13 October 2026, with an older bar still picked: "not seeing
        // time chart anymore").
        if (seenBefore >= 0 && seenOfferAt > seenBefore && !followNewest && !ticketOpen) {
            followNewest = true;
            countTicket = null;
            if (minimums != null) minimums.emphasize(null);
        }
        chart.setEntries(recent);
        boolean empty = recent.isEmpty();
        if (empty) {
            countTicket = null;
            ticketOpen = false;
            ticket.setVisibility(View.GONE);
            if (sheet != null) sheet.setVisibility(View.GONE);
            if (minimums != null) minimums.showTicket(null);
        }
        if (!empty) {
            if (countTicket != null) {
                long selectedAt = countTicket.at;
                countTicket = null;
                for (DecisionLog.Entry entry : recent) if (entry.at == selectedAt) countTicket = entry;
            }
            DecisionLog.Entry selected = chart.selectedEntry();
            if (countTicket != null) {
                if (followNewest || selected == null) {
                    // Keep the skyline current without replacing the older count ticket being inspected.
                    DecisionLog.Entry inspected = countTicket;
                    chart.select(Math.min(DecisionChartView.SLOTS, recent.size()) - 1);
                    countTicket = inspected;
                }
                showSelection(countTicket);
            } else if (followNewest || selected == null) {
                chart.select(Math.min(DecisionChartView.SLOTS, recent.size()) - 1);
            } else {
                showSelection(selected);
            }
        }
        updateMeter();
    }

    /** The header counts inspect history; they never change auto-decline. */
    private void openLatestCountedOffer(DecisionLog.Tally tally) {
        refreshHistory();
        List<DecisionLog.Entry> recent = DecisionLog.recent(this, DecisionLog.MAX_ENTRIES);
        for (int i = 0; i < recent.size(); i++) {
            DecisionLog.Entry entry = recent.get(i);
            if (DecisionLog.tally(entry) != tally) continue;
            if (i < DecisionChartView.SLOTS) {
                openOffer(entry);
            } else {
                // Retained history outlives the visible skyline. Its ticket can still explain this count.
                countTicket = entry;
                ticketOpen = true;
                showSelection(entry);
                openSheet(ticket);
            }
            return;
        }
        String kind = tally == DecisionLog.Tally.PASSED ? "passed offers"
                : tally == DecisionLog.Tally.FILTERED ? "filtered offers" : "offers left to review";
        toast("No recent " + kind + " in history.");
    }

    /**
     * A new offer at the top of the history, decided moments ago, is played out by the mascot a little later, once its
     * line has settled (its confirmation tapped, say, or taken over), as what became of it by then. Offers already in
     * the history when the page opened, and older ones, are not.
     */
    private void noteNewOffer(List<DecisionLog.Entry> recent) {
        long newest = recent.isEmpty() ? 0 : recent.get(0).at;
        boolean opening = seenOfferAt < 0;
        if (!opening && newest == seenOfferAt) {
            if (newest == liveAnimationOfferAt && shownOfferOutcome != null
                    && System.currentTimeMillis() - newest <= OFFER_FRESH_MS) {
                DecisionLog.Outcome outcome = DecisionLog.outcome(recent.get(0));
                if (outcome != shownOfferOutcome) {
                    shownOfferOutcome = outcome;
                    hero.showOffer(outcome);
                }
            }
            return;
        }
        if (!opening && newest < seenOfferAt) return;
        seenOfferAt = newest;
        liveAnimationOfferAt = 0;
        shownOfferOutcome = null;
        if (opening || System.currentTimeMillis() - newest > OFFER_FRESH_MS) return;
        liveAnimationOfferAt = newest;
        handler.postDelayed(() -> {
            if (!started || isFinishing() || isDestroyed() || liveAnimationOfferAt != newest
                    || System.currentTimeMillis() - newest > OFFER_FRESH_MS) return;
            List<DecisionLog.Entry> now = DecisionLog.recent(this, 1);
            if (!now.isEmpty() && now.get(0).at == newest) {
                shownOfferOutcome = DecisionLog.outcome(now.get(0));
                hero.showOffer(shownOfferOutcome);
            }
        }, OFFER_SETTLE_MS);
    }

    /** The filter picture with this dash's counts and all-time totals; redrawn only when something it shows changed. */
    private void refreshHero(FilterHeroView.State state) {
        long[] dash = Dashing.lastDash(this);
        int[] counts = new int[DecisionLog.Tally.values().length];
        if (dash != null) {
            for (DecisionLog.Entry entry : recentEntries) {
                if (entry.at >= dash[0] && entry.at <= dash[1]) counts[DecisionLog.tally(entry).ordinal()]++;
            }
        }
        int[] totals = DecisionLog.totals(this);
        String label = dash == null ? "No dash yet" : dash[1] == Long.MAX_VALUE ? "This dash" : "Last dash";
        String shown = state + "/" + java.util.Arrays.toString(counts) + java.util.Arrays.toString(totals) + label;
        if (shown.equals(shownHero)) return;
        shownHero = shown;
        hero.set(state, counts, totals, label);
        chart.setCounts(counts, totals, label, state == FilterHeroView.State.ON);
    }

    /** Fixed display comparison only: actual offers are still scored using their own miles and trip time. */
    private static final OfferSnapshot CHART_COMPARISON = new OfferSnapshot(null, 5.0, 20, 2);

    /** Redraws current rule references and minimums on the same comparison route at every refresh. */
    private void updateMeter() {
        if (minimums == null) return;
        FilterSettings rules = FilterStore.load(this);
        if (chart != null) {
            chart.setRules(rules);
            chart.setBarChanges(AutopilotStore.changes(this));
        }
        minimums.show(rules, CHART_COMPARISON, recentEntries);
        hourBlocks = HourBlocks.of(recentEntries, ZoneId.systemDefault(), System.currentTimeMillis());
        if (offersPanel != null) offersPanel.show(RecentOffers.of(recentEntries, rules));
        if (offerCaption != null && chart != null) refreshOfferCaption(chart.selectedEntry());
    }

    /** What the hours strip means, then each block on a line of its own (HourBlocks.table). */
    private void showHoursDetails() {
        if (hourBlocks == null) return;
        OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle(HourBlocks.TITLE + " by time of day")
                .setMessage(HourBlocks.DETAILS + "\n\n" + hourBlocks.table())
                .setPositiveButton("OK", null));
    }

    /** What the recent offers' panel means. */
    private void showRecentOffersDetails() {
        RecentOffers.Stats stats = offersPanel == null ? null : offersPanel.stats();
        String figures = RecentOffers.Panel.said(stats);
        OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle(RecentOffers.TITLE)
                .setMessage(figures + "\n\n" + RecentOffers.DETAILS)
                .setPositiveButton("OK", null));
    }

    private void refreshOfferCaption(DecisionLog.Entry entry) {
        boolean latest = entry != null && !recentEntries.isEmpty() && recentEntries.get(0).at == entry.at;
        if (entry == null || latest) {
            // No offer yet, or the latest: the tile at the top of the page shows it already (the owner, 11 October
            // 2026: the latest offer showed twice). Only another offer tapped on the skyline gets this caption; the
            // row shows the hours strip instead (0.6.86), its current block following the clock on the wall.
            if (offerCaption.length() > 0) offerCaption.setText("");
            // A new hour, or another time zone (travel, or the zone changed in Settings): the offers sort afresh.
            long now = System.currentTimeMillis();
            ZoneId zone = ZoneId.systemDefault();
            if (hourBlocks != null && !hourBlocks.current(now, zone)) {
                hourBlocks = HourBlocks.of(recentEntries, zone, now);
            }
            hoursFace.show(hourBlocks);
            String said = hourBlocks == null ? null : hourBlocks.said();
            CharSequence heard = offerCaption.getContentDescription();
            if (!java.util.Objects.equals(said, heard == null ? null : heard.toString())) {
                offerCaption.setContentDescription(said);
            }
            offerCaption.setClickable(hourBlocks != null);
            return;
        }
        hoursFace.show(null);
        String label = "Selected · "
                + (entry.facts.payCents == null ? "Pay unread" : DecisionLog.money(entry.facts.payCents))
                + " · " + captionOutcome(entry);
        if (!label.contentEquals(offerCaption.getText())) offerCaption.setText(label);
        String description = label + ". " + when(entry.at) + ". Open offer details";
        if (!description.contentEquals(String.valueOf(offerCaption.getContentDescription()))) {
            offerCaption.setContentDescription(description);
        }
        offerCaption.setClickable(true);
    }

    /**
     * Qualify acceptance only when the stored observation distinguishes its source: "Automatically accepted" after the
     * app's own Accept request, "Accepted by you" after the user's; older lines by their old steps. An offer that
     * passed only by Autopilot's lowered bar never reads as a full pass: "Passed below your minimums" (left to the
     * user). The tile at the top of the page shows the same, and screen readers hear it there ({@link #verdict}).
     */
    static String captionOutcome(DecisionLog.Entry entry) {
        DecisionLog.Outcome outcome = DecisionLog.outcome(entry);
        if (outcome == DecisionLog.Outcome.PASSED && AutopilotText.passedBelowMinimums(entry)) {
            return AutopilotText.passedBelowWords(entry);
        }
        if (outcome != DecisionLog.Outcome.ACCEPTED) return outcome.said;
        for (int i = entry.steps.size() - 1; i >= 0; i--) {
            DecisionLog.Step step = entry.steps.get(i);
            if (step.kind == DecisionLog.StepKind.ACCEPTED_AUTOMATIC) return VerdictTile.AUTOMATICALLY_ACCEPTED;
            if (step.kind == DecisionLog.StepKind.ACCEPTED || step.kind == DecisionLog.StepKind.ACCEPTED_ADD_ON) {
                return "Accepted by you";
            }
            // Written before 0.5.0.
            if (step.kind == DecisionLog.StepKind.ACCEPTED_NOT_LEARNED) {
                return step.detail.startsWith("automatic Accept was requested, and Dasher showed a delivery screen")
                        ? VerdictTile.AUTOMATICALLY_ACCEPTED : DecisionLog.Outcome.ACCEPTED.said;
            }
            if (step.kind == DecisionLog.StepKind.ACCEPTED_OBSERVED) return DecisionLog.Outcome.ACCEPTED.said;
            if (step.kind == DecisionLog.StepKind.ACCEPTED_LEARNED
                    || step.kind == DecisionLog.StepKind.ACCEPTED_BEST_SAVED
                    || step.kind == DecisionLog.StepKind.ACCEPTED_MINIMUMS_UNCHANGED) return "Accepted by you";
        }
        return DecisionLog.Outcome.ACCEPTED.said;
    }

    /**
     * The latest offer's verdict as screen readers hear it from the tile at the top of the page (0.6.3: no longer shown
     * as a sentence, {@link VerdictTile}): its pay, miles and trip time before the outcome and age. An unread fact is
     * named, never omitted or inferred. The reason follows it in the tile's description, and is in the ticket.
     */
    static String verdict(DecisionLog.Entry entry, long now) {
        return verdict(entry, ago(now - entry.at));
    }

    /** The verdict for {@code entry}, saying how long ago in {@code ago}'s words. */
    private static String verdict(DecisionLog.Entry entry, String ago) {
        StringBuilder line = new StringBuilder(entry.facts.payCents == null ? "Pay unread"
                : DecisionLog.money(entry.facts.payCents));
        if (entry.facts.miles != null) {
            double miles = entry.facts.miles;
            line.append(" · ").append(miles == Math.rint(miles) ? String.valueOf((long) miles) : String.valueOf(miles))
                    .append(" mi");
        } else line.append(" · Miles unread");
        line.append(" · ").append(entry.facts.minutes == null ? "Time unread" : entry.facts.minutes + " min");
        return line.append(" · ").append(captionOutcome(entry)).append(" · ").append(ago).toString();
    }

    /** The full reason, without repeating the below-minimums outcome, kept in the overview's spoken description. */
    static String verdictReason(DecisionLog.Entry entry) {
        String why = reasonLine(entry);
        if (!AutopilotText.isPassedBelow(captionOutcome(entry))) return why;
        for (String below : new String[] {"Below your minimums · ", "Below your best accept · "}) {
            if (why.startsWith(below)) return why.substring(below.length());
        }
        return why;
    }

    /**
     * The stored {@code route} where its offer shows (0.6.3; after the history is refreshed): the road on the tile's
     * badge and its stops on the tile's trip while it is the latest offer ({@link #refreshVerdict}), and the road over
     * its building while it is among the skyline's, whose ticket has "Forget this route". Its own line under the
     * header, with Forget, only for an offer older than those, or one not in the history.
     */
    private void refreshRoute(OfferSnapshot route) {
        String fingerprint = route == null ? null : route.fingerprint();
        chart.setRoute(fingerprint);
        boolean inSkyline = false;
        int shown = Math.min(DecisionChartView.SLOTS, recentEntries.size());
        for (int i = 0; fingerprint != null && !inSkyline && i < shown; i++) {
            inSkyline = fingerprint.equals(recentEntries.get(i).facts.fingerprint());
        }
        int visibility = route == null || inSkyline ? View.GONE : View.VISIBLE;
        if (routeRow.getVisibility() != visibility) routeRow.setVisibility(visibility);
        if (visibility != View.VISIBLE) return;
        String words = routeLine(route);
        if (!words.contentEquals(routeNote.getText())) routeNote.setText(words);
        String said = routeSaid(route);
        if (!said.contentEquals(String.valueOf(routeNote.getContentDescription()))) routeNote.setContentDescription(said);
    }

    /**
     * The route row's words, as labels: "On a route · $9.30 · 5.2 mi · 21 min · 2 stops" (it shows only for an offer
     * the tile and the skyline do not show). Unread facts are named, never left out.
     */
    static String routeLine(OfferSnapshot route) {
        StringBuilder line = new StringBuilder("On a route");
        line.append(" · ").append(route.payCents == null ? "Pay unread" : DecisionLog.money(route.payCents));
        line.append(" · ").append(route.miles == null ? "Miles unread" : miles(route.miles) + " mi");
        line.append(" · ").append(route.minutes == null ? "Time unread" : route.minutes + " min");
        line.append(" · ").append(route.stops == null ? "Stops unread"
                : route.stops + (route.stops == 1 ? " stop" : " stops"));
        if (route.itemCountApplicable) {
            line.append(" · ").append(route.items == null ? "Items unread"
                    : route.items + (route.items == 1 ? " item" : " items"));
        }
        return line.toString();
    }

    /** The route row as screen readers hear it: every fact, in words. */
    static String routeSaid(OfferSnapshot route) {
        return "On a route: " + (route.payCents == null ? "pay unread" : "pay " + DecisionLog.money(route.payCents))
                + ", " + (route.miles == null ? "miles unread" : miles(route.miles) + " miles")
                + ", " + (route.minutes == null ? "minutes unread" : route.minutes + " minutes")
                + ", " + (route.stops == null ? "stops unread" : route.stops + (route.stops == 1 ? " stop" : " stops"))
                + (route.itemCountApplicable ? ", " + (route.items == null ? "items unread"
                : route.items + (route.items == 1 ? " item" : " items")) : "") + ".";
    }

    /** Miles as the verdict says them: "5.2", or "5" for a whole number. */
    static String miles(double miles) {
        return miles == Math.rint(miles) ? String.valueOf((long) miles) : String.valueOf(miles);
    }

    /** How long ago, in a few words: "just now", "12 min ago", "3 h ago" (under two days), "4 days ago". */
    static String ago(long ms) {
        return ms < 60_000 ? "just now" : AutopilotText.ago(ms);
    }

    /**
     * The chosen offer (a tapped building in the skyline), unfolded as a ticket: its outcome stamped on the stub with
     * the time ({@link DecisionLog#outcome}: what became of it, not only what the rules said), then the drawn offer (pay
     * against needed, the route), the rules' reason (with their verdict where the stamp says otherwise), what the app
     * did, and the exact lines read.
     */
    private void showSelection(DecisionLog.Entry entry) {
        refreshOfferCaption(countTicket == null ? entry : chart.selectedEntry());
        // The constellation picks out the offer whose ticket is open.
        if (minimums != null) minimums.showTicket(ticketOpen && countTicket == null ? entry : null);
        ticket.removeAllViews();
        ticket.setVisibility(ticketOpen ? View.VISIBLE : View.GONE);
        if (!ticketOpen) return;
        LinearLayout stub = ui.row();
        stub.addView(new Decor.Stamp(this, ui, DecisionLog.outcome(entry)));
        TextView time = ui.text(when(entry.at) + (entry.addOn ? " · add-on" : ""), 13, ui.inkSecondary, false);
        time.setGravity(Gravity.END);
        stub.addView(time, Ui.weighted());
        // The tear line runs under the stub however tall a large font makes it.
        stub.setMinimumHeight(ui.dp(Decor.Ticket.STUB_DP));
        stub.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                ticketShape.setStub(bottom));
        ticket.addView(stub, Ui.matchWidth());

        DecisionLog.Step outcomeStep = latestOutcomeStep(entry);
        if (outcomeStep != null) {
            TextView outcome = ui.text(outcomeStep.text(), 14, ui.ink, true);
            outcome.setPadding(0, ui.dp(12), 0, 0);
            ticket.addView(outcome);
        }
        OfferCardView card = new OfferCardView(this, ui);
        card.show(entry);
        LinearLayout.LayoutParams cardParams = Ui.matchWidth();
        cardParams.topMargin = ui.dp(12);
        ticket.addView(card, cardParams);
        // The score as decided (a line decided under the retired rules says so); a reason by area score already says
        // it.
        String scoreLine = entry.model < 2 && entry.reason.startsWith("score ") ? null
                : AutopilotText.ticketScoreLine(entry, FilterStore.load(this));
        if (scoreLine != null) {
            TextView score = ui.text(scoreLine, 14, ui.inkSecondary, true);
            score.setPadding(0, ui.dp(8), 0, 0);
            ticket.addView(score);
        }
        // Passed only because Autopilot lowered the bar: left to the user, never auto-accepted.
        if (AutopilotText.passedBelowMinimums(entry)) {
            TextView below = ui.text(AutopilotText.ticketBelowMinimums(entry), 14, ui.ink, true);
            below.setPadding(0, ui.dp(6), 0, 0);
            ticket.addView(below);
        }
        // "Came back?" (0.6.9): the same store's offer within 30 minutes, either way round.
        for (DecisionLog.Step step : entry.steps) {
            if (!sameStore(step)) continue;
            TextView again = ui.text(step.text(), 14, ui.ink, true);
            again.setPadding(0, ui.dp(6), 0, 0);
            ticket.addView(again);
        }
        boolean exempt = DecisionLog.hasStep(entry, DecisionLog.StepKind.AR_EXEMPT);
        if (exempt) {
            TextView free = ui.text(AutopilotText.TICKET_EXEMPT, 13, ui.inkSecondary, false);
            free.setPadding(0, ui.dp(6), 0, 0);
            ticket.addView(free);
        }
        TextView reason = ui.text(reasonLine(entry), 16, ui.ink, true);
        reason.setPadding(0, ui.dp(10), 0, 0);
        ticket.addView(reason);
        TextView action = ui.text(entry.action.label
                + (entry.source == DecisionLog.Source.SCREEN
                        ? " · on screen" + (entry.peeked ? " (peeked)" : "") : " · from notification")
                + (entry.autoDecline ? "" : " · while paused"), 13, ui.inkSecondary, false);
        action.setPadding(0, ui.dp(4), 0, 0);
        ticket.addView(action);
        if (!entry.steps.isEmpty()) {
            List<String> steps = new java.util.ArrayList<>();
            for (DecisionLog.Step step : entry.steps) {
                if (step != outcomeStep && step.kind != DecisionLog.StepKind.AR_EXEMPT && !sameStore(step)) {
                    steps.add(step.text());
                }
            }
            if (!steps.isEmpty()) {
                TextView followed = ui.text(String.join("\n", steps), 13, ui.inkSecondary, false);
                followed.setPadding(0, ui.dp(6), 0, 0);
                ticket.addView(followed);
            }
        }
        TextView minimumDetails = ui.text(MinimumsDetails.describe(FilterStore.load(this), entry), 13,
                ui.inkSecondary, false);
        minimumDetails.setPadding(0, ui.dp(6), 0, 0);
        minimumDetails.setVisibility(View.GONE);
        Button minimumKey = ui.addButton(ticket, AutopilotText.TICKET_KEY, false, () -> {});
        minimumKey.setContentDescription("Show how this offer was judged against your minimums");
        minimumKey.setOnClickListener(clicked -> {
            boolean expanded = minimumDetails.getVisibility() != View.VISIBLE;
            minimumDetails.setVisibility(expanded ? View.VISIBLE : View.GONE);
            minimumKey.setContentDescription((expanded ? "Hide" : "Show")
                    + " how this offer was judged against your minimums");
        });
        ticket.addView(minimumDetails);
        if (entry.notification != null) {
            // Dasher's notification of this same offer, folded into its line.
            TextView notice = ui.text("Dasher's notification " + DecisionLog.noticeWhen(entry) + ": "
                    + plainReason(entry.notification) + " · " + entry.notification.action.label, 13,
                    ui.inkSecondary, false);
            notice.setPadding(0, ui.dp(4), 0, 0);
            ticket.addView(notice);
        }
        // What the screen showed; a note that the screen below the offer was not kept is for reports alone.
        List<String> shown = PersonalText.withoutNotKeptNotes(entry.evidence);
        if (!shown.isEmpty()) {
            TextView read = ui.text("Read: " + String.join("  ·  ", shown), 12, ui.inkMuted, false);
            read.setPadding(0, ui.dp(4), 0, 0);
            read.setTextIsSelectable(true);
            ticket.addView(read);
        }
        // The stored route's offer: its ticket forgets the route (0.6.3: the route's own line under the header shows
        // only for an offer older than the skyline's).
        OfferSnapshot route = ActiveRouteStore.load(this);
        if (route != null && route.fingerprint().equals(entry.facts.fingerprint())) {
            ui.addButton(ticket, "Forget this route", false, () -> {
                ActiveRouteStore.clear(this);
                refresh();
                // The ticket again without this button (refresh rebuilds it only for a new history).
                DecisionLog.Entry shownNow = countTicket != null ? countTicket : chart.selectedEntry();
                if (shownNow != null) showSelection(shownNow);
            });
        }
        // The skip list (0.6.10): each store read on this offer, while the app remembers it (memory only).
        if (!entry.addOn) {
            for (String store : SkipList.storesOf(entry.facts)) {
                boolean skipped = SkipList.contains(this, store);
                ui.addButton(ticket, skipped ? SKIP_STOP + store : SKIP_ADD + store + SKIP_ADD_END, false, () -> {
                    if (skipped) {
                        SkipList.remove(this, store);
                        toast("Stopped skipping " + store);
                    } else {
                        SkipList.add(this, store);
                        toast("Offers from " + store + " will be declined");
                    }
                    showSkippedCount();
                    DecisionLog.Entry shownNow = countTicket != null ? countTicket : chart.selectedEntry();
                    if (shownNow != null) showSelection(shownNow);
                });
            }
        }
        ui.addButton(ticket, FeedbackDialogs.TITLE, false, () -> reportOffer(entry));
    }

    /** A "Same store" mark ({@link CameBack}), shown on its own line rather than among what followed. */
    private static boolean sameStore(DecisionLog.Step step) {
        return step.kind == DecisionLog.StepKind.SAME_STORE_LATER
                || step.kind == DecisionLog.StepKind.SAME_STORE_EARLIER;
    }

    /**
     * Keep the most recent observed outcome prominent, without inventing one from a passed rule: accepted (by the
     * user, after an automatic request, or as an older version recorded it), not accepted (Dasher went back to the
     * wait for offers or the dash ended), counted as the user's own Decline (and an older version's verdict on one),
     * or not counted from what followed.
     */
    private static DecisionLog.Step latestOutcomeStep(DecisionLog.Entry entry) {
        for (int i = entry.steps.size() - 1; i >= 0; i--) {
            DecisionLog.Step step = entry.steps.get(i);
            switch (step.kind) {
                case ACCEPTED:
                case ACCEPTED_AUTOMATIC:
                case ACCEPTED_OBSERVED:
                case ACCEPTED_LEARNED:
                case ACCEPTED_NOT_LEARNED:
                case ACCEPTED_BEST_SAVED:
                case ACCEPTED_MINIMUMS_UNCHANGED:
                case ACCEPTED_ADD_ON:
                case NOT_ACCEPTED:
                case NOT_LEARNED:
                case DECLINE_COUNTED:
                case DECLINE_TAUGHT:
                case DECLINE_NOT_TAUGHT:
                    return step;
                default: break;
            }
        }
        // A canceled or still-unconfirmed automatic request must be easy to find too.
        for (int i = entry.steps.size() - 1; i >= 0; i--) {
            DecisionLog.Step step = entry.steps.get(i);
            if (step.kind == DecisionLog.StepKind.AUTO_ACCEPT_NOT_SENT
                    || step.kind == DecisionLog.StepKind.AUTO_ACCEPT_UNCONFIRMED
                    || step.kind == DecisionLog.StepKind.AUTO_ACCEPT_REQUESTED
                    || step.kind == DecisionLog.StepKind.ACCEPT_UNCONFIRMED) return step;
        }
        return null;
    }

    /**
     * The ticket's reason line: the rules' reason in everyday words; where the stamp says something other than the
     * rules did (an offer left to you, or accepted), their verdict first, so it stays in view: "Rules: decline — too
     * many stops (4, max 3)".
     */
    static String reasonLine(DecisionLog.Entry entry) {
        String plain = plainReason(entry);
        if (DecisionLog.outcome(entry).isVerdict(entry.result)) return plain;
        String verdict = entry.result == OfferRule.Result.KEEP ? "pass"
                : entry.result == OfferRule.Result.DECLINE ? "decline" : "review";
        return "Rules: " + verdict + (plain.isEmpty() ? "" : " — " + lowerFirst(plain));
    }

    /** A reason in everyday words, for the middle of a sentence: "miles, time or stops not readable". */
    static String inlineReason(String reason) {
        return lowerFirst(plainReason(reason));
    }

    /** "Too many stops" as "too many stops"; a word in capitals ("ETA") stays as it is. */
    private static String lowerFirst(String text) {
        if (text.length() > 1 && Character.isUpperCase(text.charAt(1))) return text;
        return text.isEmpty() ? text : Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    static String plainReason(DecisionLog.Entry entry) {
        if (entry.reason.equals("pay not found")) {
            return entry.source == DecisionLog.Source.NOTIFICATION ? "Notification showed no pay" : "Pay not readable";
        }
        return plainReason(entry.reason);
    }

    /** "82% bar: dollars per mile": what Autopilot's bar asked (0.5.0). */
    private static final Pattern BAR_REASON = Pattern.compile("(\\d+)% bar: (.+)");
    /** "97% of baseline: dollars per mile": the retired minimums scale. */
    private static final Pattern BASELINE_REASON = Pattern.compile("(\\d+)% of baseline: (.+)");
    private static final Pattern MEETS_BAR = Pattern.compile("meets the (\\d+)% bar");
    private static final Pattern BELOW_PASSES = Pattern.compile("below your minimums; passes the (\\d+)% bar");
    /** 0.6.68: "85% of your best accept: area requirement", a decline against your best accept's level. */
    private static final Pattern BEST_REASON = Pattern.compile("(\\d+)% of your best accept: (.+)");
    private static final Pattern BELOW_PASSES_BEST = Pattern.compile("below your best accept; passes the (\\d+)% bar");
    private static final Pattern ADD_ON_BELOW_BEST =
            Pattern.compile("combined route and add-on below your best accept; pass the (\\d+)% bar");
    private static final Pattern ADD_ON_MEETS_BAR = Pattern.compile("combined route and add-on meet the (\\d+)% bar");
    private static final Pattern ADD_ON_BELOW_PASSES =
            Pattern.compile("combined route and add-on below your minimums; pass the (\\d+)% bar");
    /** The retired minimums scale's pass and the retired area score, on older lines. */
    private static final Pattern MEETS_SCALE = Pattern.compile("meets enabled rules at (\\d+)% minimum scale");
    private static final Pattern AREA_SCORE = Pattern.compile("score (\\d+)% \\(needs (\\d+)%\\)");

    /** Rule reasons in everyday words; the report keeps the exact wording. Older lines keep their own words. */
    static String plainReason(String reason) {
        if (reason == null || reason.isEmpty()) return "";
        if (reason.startsWith(OfferRule.ADD_ON_UNCLEAR + ": ")) {
            return "Add-on needs review: unread " + reason.substring((OfferRule.ADD_ON_UNCLEAR + ": ").length());
        }
        if (reason.startsWith("combined route fails: ")) {
            return "Whole route: " + plainReason(reason.substring("combined route fails: ".length()));
        }
        // "pay at most $8.35 with its +$ amount; dollars per stop": even the most it can pay fails that rule.
        int bound = reason.indexOf(" with its +$ amount; ");
        if (reason.startsWith("pay at most ") && bound > 0) {
            return "Even at " + reason.substring("pay at most ".length(), bound) + " with its +$: "
                    + lowerFirst(plainReason(reason.substring(bound + " with its +$ amount; ".length())));
        }
        Matcher best = BEST_REASON.matcher(reason);
        if (best.matches()) {
            // "Below 85% of your best accept", with the binding measure in strict mode: "(per-mile minimum)".
            String level = "100".equals(best.group(1)) ? "Below your best accept"
                    : "Below " + best.group(1) + "% of your best accept";
            String plain = plainReason(best.group(2));
            return "area requirement".equals(best.group(2)) || !plain.startsWith("Below your ") ? level
                    : level + " (" + plain.substring("Below your ".length()) + ")";
        }
        Matcher belowBest = BELOW_PASSES_BEST.matcher(reason);
        if (belowBest.matches()) {
            return "Below your best accept · passed by Autopilot's " + belowBest.group(1) + "% bar";
        }
        Matcher addOnBelowBest = ADD_ON_BELOW_BEST.matcher(reason);
        if (addOnBelowBest.matches()) {
            return "Add-on below your best accept · passed by Autopilot's " + addOnBelowBest.group(1) + "% bar";
        }
        Matcher bar = BAR_REASON.matcher(reason);
        if (bar.matches()) {
            String plain = plainReason(bar.group(2));
            // Above 100% the offer may meet the minimum itself (a $4.50 offer under a $4.00 pay per stop, declined at
            // 119%): it missed Autopilot's raised share of it, so the words never say it is below the minimum.
            if (bar.group(1).length() <= 3 && Integer.parseInt(bar.group(1)) > FilterSettings.BAR_AT_MINIMUMS
                    && plain.startsWith("Below your ")) {
                return "Below Autopilot's " + bar.group(1) + "% of your " + plain.substring("Below your ".length());
            }
            return plain + " (Autopilot " + bar.group(1) + "%)";
        }
        Matcher baseline = BASELINE_REASON.matcher(reason);
        if (baseline.matches()) return plainReason(baseline.group(2)) + " (buffer " + baseline.group(1) + "%)";
        Matcher meets = MEETS_BAR.matcher(reason);
        if (meets.matches()) return "Meets Autopilot's " + meets.group(1) + "% bar";
        Matcher below = BELOW_PASSES.matcher(reason);
        if (below.matches()) return "Below your minimums · passed by Autopilot's " + below.group(1) + "% bar";
        Matcher addOnMeets = ADD_ON_MEETS_BAR.matcher(reason);
        if (addOnMeets.matches()) return "Add-on meets Autopilot's " + addOnMeets.group(1) + "% bar";
        Matcher addOnBelow = ADD_ON_BELOW_PASSES.matcher(reason);
        if (addOnBelow.matches()) {
            return "Add-on below your minimums · passed by Autopilot's " + addOnBelow.group(1) + "% bar";
        }
        Matcher scale = MEETS_SCALE.matcher(reason);
        if (scale.matches()) return "Meets your rules (buffer " + scale.group(1) + "%)";
        Matcher area = AREA_SCORE.matcher(reason);
        if (area.matches()) return "Area score " + area.group(1) + "% (needed " + area.group(2) + "%)";
        if (reason.startsWith("must beat highest accepted payout ")) {
            return "Not above your highest accepted " + reason.substring("must beat highest accepted payout ".length());
        }
        // Recorded before 0.4.22, when the pay minimum followed the last accepted offer.
        if (reason.startsWith("must beat last accepted payout ")) {
            return "Not above last accepted " + reason.substring("must beat last accepted payout ".length());
        }
        if (reason.startsWith("must match best accepted ")) {
            return "Below your best accepted " + reason.substring("must match best accepted ".length());
        }
        if (reason.startsWith("must beat declined payout ")) {
            return "Not above an offer you declined, " + reason.substring("must beat declined payout ".length());
        }
        if (reason.startsWith("must beat declined ")) {
            return "Not above an offer you declined, " + reason.substring("must beat declined ".length());
        }
        Matcher stops = TOO_MANY_STOPS.matcher(reason);
        if (stops.matches()) return "Too many stops (" + stops.group(1) + ", max " + stops.group(2) + ")";
        // Recorded while per stop was a fee added on top of the other minimums, before it became a minimum itself.
        boolean stopFees = reason.endsWith(" and extra stops");
        String base = stopFees ? reason.substring(0, reason.length() - " and extra stops".length()) : reason;
        String plain;
        switch (base) {
            case "flat minimum": plain = "Below your minimum pay"; break;
            // 0.6.12's pay per stop (before 0.5.0, the retired per-stop rate, in the same words).
            case OfferRule.PAY_PER_STOP: plain = "Below your pay per stop"; break;
            case OfferRule.SKIP_LIST: plain = "A store on your skip list"; break;
            case "dollars per mile": plain = "Below your per-mile minimum"; break;
            case "dollars per hour": plain = "Below your hourly minimum"; break;
            case "meets your minimums": plain = "Meets your minimums"; break;
            case "combined route and add-on meet your minimums": plain = "Add-on meets your minimums"; break;
            case "combined route and add-on meet your best accept": plain = "Add-on meets your best accept"; break;
            case "pay not found": plain = "Pay not readable"; break;
            case "an enabled value was not found": plain = "Miles, time or stops not readable"; break;
            case "add-on marginal economics": plain = "Add-on pays too little for what it adds"; break;
            case "add-on has missing or ambiguous incremental/route evidence": plain = "Add-on details unclear"; break;
            case "auto-decline is off; inspect this offer manually": plain = "Auto-decline paused"; break;
            // Recorded before 0.5.0, under the retired rules.
            case "dollars per minute": plain = "Below your per-minute rate"; break;
            case "dollars per item": plain = "Below your per-item rate"; break;
            case "meets enabled rules": plain = "Meets your rules"; break;
            case "combined route and add-on meet enabled rules": plain = "Add-on meets your rules"; break;
            default: plain = Character.toUpperCase(base.charAt(0)) + base.substring(1);
        }
        return stopFees ? plain + " (with stop fees)" : plain;
    }

    /** "9:41 PM" today, otherwise "Sep 28, 9:41 PM". */
    private String when(long at) {
        if (DateUtils.isToday(at)) return DateFormat.getTimeFormat(this).format(new Date(at));
        return DateUtils.formatDateTime(this, at, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME
                | DateUtils.FORMAT_ABBREV_MONTH | DateUtils.FORMAT_NO_YEAR);
    }

    // ---- Offer areas ----

    /** Approximate location first; "all the time" only once offers have come in without a location. */
    private void askForLocation() {
        if (!AreaMap.hasPermission(this)) {
            requestPermissions(new String[] {Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_REQUEST);
        } else if (!AreaMap.hasBackgroundPermission(this)) {
            // One line of why first; Android's request only after Continue (App info once Android won't ask).
            LocationRationale.ask(this, () -> requestPermissions(
                    new String[] {Manifest.permission.ACCESS_BACKGROUND_LOCATION}, BACKGROUND_LOCATION_REQUEST),
                    this::open);
        }
    }

    /**
     * Precise GPS for optional Customer delivery messages (never called for Offer Map): requests both FINE and COARSE
     * together per Android 12+ rules, falls back to App info if permanently denied, and then guides to "Allow all the
     * time" so live pickup/destination proximity stays active while Dasher is in front.
     */
    private void askForPreciseLocation() {
        if (!DeliveryLocation.hasPrecisePermission(this)) {
            android.content.SharedPreferences prefs = getSharedPreferences(SetupFlow.PREFS, MODE_PRIVATE);
            if (!prefs.getBoolean(PRECISE_LOCATION_ASKED, false)
                    || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
                prefs.edit().putBoolean(PRECISE_LOCATION_ASKED, true).apply();
                requestPermissions(new String[] {
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                }, PRECISE_LOCATION_REQUEST);
            } else {
                DiagnosticLog.log(this, "location", "Android will not ask for precise GPS again; App info opens");
                toast("In App info: Permissions → Location → Use precise location.");
                open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        } else if (!AreaMap.hasBackgroundPermission(this)) {
            askForMessagesBackgroundLocation();
        }
    }

    private void askForMessagesBackgroundLocation() {
        OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle("Allow GPS all the time?")
                .setMessage("So customer delivery messages can check your GPS relative to the pickup store and "
                        + "customer drop-off while Dasher is open. On the next screen, choose Allow all the time.")
                .setPositiveButton("Continue", (dialog, which) -> LocationRationale.proceed(this,
                        () -> requestPermissions(
                                new String[] {Manifest.permission.ACCESS_BACKGROUND_LOCATION},
                                BACKGROUND_LOCATION_REQUEST),
                        this::open))
                .setNegativeButton("Not now", null));
    }

    /**
     * Settings' offer map switch and its fixes (location, or "all the time" once offers came in without one, since
     * Android may share it only while the app is open), then the treasure map when anything it shows changed.
     */
    private void refreshAreas() {
        boolean on = AreaMap.enabled(this);
        if (areasToggle.isChecked() != on) areasToggle.setChecked(on);
        List<AreaMap.Cell> cells = AreaMap.cells(this);
        int unlocated = AreaMap.unlocated(this);
        boolean permitted = locationAllowed.get();
        boolean needsAllTheTime = permitted && unlocated > 0 && !locationAlways.get();
        location.update(!on || permitted);
        locationAllTheTime.update(!on || !needsAllTheTime);
        // Settings' History & places row (0.6.86): the map's state, a fix it waits for, and that Clear history is there.
        ui.setRow(historyRow, HISTORY_PAGE, !on ? "Offer map off · Clear history"
                : !permitted ? "The offer map needs location"
                : needsAllTheTime ? "The offer map needs location all the time" : "Offer map on · Clear history");
        if (!on) {
            areaMap.setEmptyMessage("Tap to map where offers pay best");
        } else if (!permitted) {
            areaMap.setEmptyMessage("Tap to allow location");
        } else {
            areaMap.setEmptyMessage("Offers will pin here");
        }
        List<AreaMap.Cell> shownCells = on ? cells : java.util.Collections.<AreaMap.Cell>emptyList();
        // With the map faded away (a short window) only the signpost's place name uses where the phone is.
        double[] here = on && permitted ? this.here.get(scene.stageShown() ? HERE_EVERY_MS : ASK_EVERY_MS) : null;
        String shown = on + "/" + AreaMap.version() + "/" + Places.version() + "/" + (here == null ? "-"
                : Math.round(here[0] * 2000) + "," + Math.round(here[1] * 2000));
        if (shown.equals(shownAreas)) return;
        shownAreas = shown;
        areaHere = here;
        areaMap.show(shownCells, here);
        List<AreaMap.Cell> ranked = AreaMap.ranked(shownCells);
        // Place names from the phone's lookup: where you are, near the best three, and the best square of each of the
        // first six places, which wait at Places' edge by name (0.6.86).
        java.util.Map<String, String> names = new java.util.HashMap<>();
        List<AreaMap.Cell> named = new java.util.ArrayList<>(ranked.subList(0, Math.min(3, ranked.size())));
        named.addAll(areaMap.placeBests(6));
        for (AreaMap.Cell cell : named) {
            String key = AreaMapView.key(cell);
            if (names.containsKey(key)) continue;
            String name = Places.name(this, cell.latitude(), cell.longitude());
            if (name != null) names.put(key, name);
        }
        String hereName = here == null ? null : Places.name(this, here[0], here[1]);
        areaMap.setNames(names, hereName);
        areaCells = shownCells;
        areaNames = names;
        areaHereName = hereName;
        // No signpost from 0.6.6: the map names the best area itself.
        // Until a square is picked, the best one is shown, following it as the ranking changes.
        if (!pickedArea && !ranked.isEmpty()) areaMap.select(ranked.get(0));
        if (areaMap.selected() != null) {
            showArea(areaMap.selected());
        } else {
            shownArea = null;
            areaLine.setVisibility(View.GONE);
        }
    }

    /**
     * Each part of the homepage only once it works (0.6.26; the owner: "all ui on screen needs to be justified by what
     * is currently functional"): the skyline, its hours strip and the recent offers' panel from the first offer (kept
     * room while hidden, so nothing moves as they come); Places while the map is on with location allowed, and from
     * 0.6.86 none of its room otherwise, which goes to the skyline (Settings has its switch and its fix).
     */
    private void showWhenWorks() {
        boolean offers = !recentEntries.isEmpty();
        boolean map = AreaMap.enabled(this) && locationAllowed.get();
        show(chart, offers);
        show(offerCaption, offers);
        if (offersPanel != null) show(offersPanel, offers);
        int mapVisibility = map ? View.VISIBLE : View.GONE;
        if (areaMap.getVisibility() != mapVisibility) areaMap.setVisibility(mapVisibility);
        if (!map && areaLine.getVisibility() == View.VISIBLE) areaLine.setVisibility(View.INVISIBLE);
        else if (map && areaLine.getVisibility() == View.INVISIBLE) areaLine.setVisibility(View.VISIBLE);
    }

    private static void show(View part, boolean shown) {
        int visibility = shown ? View.VISIBLE : View.INVISIBLE;
        if (part.getVisibility() != visibility) part.setVisibility(visibility);
    }

    /**
     * The chosen square in one line under the map: its place, how far and which way, its pay per mile, and a way to see
     * it. Beside Dasher in split screen this line, not a guide over Dasher's half, says where the best area is (0.6.3).
     */
    private void showArea(AreaMap.Cell cell) {
        shownArea = cell;
        int rank = areaMap.rank(cell);
        String where = AreaMap.from(areaHere, cell);
        String name = Places.name(this, cell.latitude(), cell.longitude());
        String samples = cell.mileOffers + (cell.mileOffers == 1 ? " offer" : " offers");
        String rate = cell.ranked() ? cell.perMile() + " · " + samples : "Unranked · " + samples + " with miles";
        // Its rank is on its coin; "of you" and Maps go without saying on the page, not to screen readers. How far and
        // which way stay beside a place name ("Hunt Road · 2.2 mi S"): beside Offer Filter's own half no guide over
        // Dasher says it.
        List<String> parts = new java.util.ArrayList<>();
        if (name != null) parts.add(name);
        if (!where.isEmpty()) parts.add(where.replace(" of you", ""));
        parts.add(rate);
        areaLine.setText(String.join(" · ", parts) + "  ›");
        // 0.6.6: the map names the square and its rate; the line stays only for what screen readers hear on the map.
        String spoken = (rank > 0 ? "#" + rank : "Not ranked yet") + (name == null ? "" : " · " + name)
                + (where.isEmpty() ? "" : " · " + where) + " · " + rate;
        areaLine.setContentDescription(spoken + ". Average " + DecisionLog.money(cell.averagePayCents()) + ", last "
                + when(cell.lastAt) + ". Opens it in Maps.");
        areaMap.setSelectedSaid("Selected: " + spoken + ". Average " + DecisionLog.money(cell.averagePayCents())
                + ", last " + when(cell.lastAt) + ". Tap it again to open it in Maps.");
        areaMap.invalidate();
    }

    /**
     * The full offer map (0.6.86): every square and you, as the strip under the radar showed before Places zoomed to
     * one place, with what it means under it. A tap picks a square on both (the homepage's Places follows), and the
     * named square's second tap opens it in Maps, as on the homepage.
     */
    private void openFullMap() {
        if (areaCells.isEmpty() && areaHere == null) return;
        AreaMapView full = new AreaMapView(this, ui);
        full.setWhole(true);
        full.show(areaCells, areaHere);
        full.setNames(areaNames, areaHereName);
        full.setEmptyMessage("Offers will pin here");
        full.select(areaMap.selected());
        full.setOnSelect(cell -> {
            if (shownArea != null && shownArea.row == cell.row && shownArea.col == cell.col) {
                openArea();
                return;
            }
            pickedArea = true;
            areaMap.select(cell);
            full.select(cell);
            showArea(cell);
        });
        int tall = Math.max(ui.dp(220), Math.round(getResources().getDisplayMetrics().heightPixels * 0.5f));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(full, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, tall));
        TextView about = new TextView(this);
        about.setText(AreaMapView.HELP);
        about.setTextSize(14);
        about.setTextColor(ui.ink);
        about.setLineSpacing(0, 1.15f);
        about.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(4));
        box.addView(about);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle("Offer map")
                .setView(scroll)
                .setPositiveButton("Done", null));
    }

    private void openArea() {
        AreaMap.Cell cell = shownArea;
        if (cell == null) return;
        // In the map's own task (nothing cleared or reset), as every map handoff opens.
        open(new Intent(Intent.ACTION_VIEW, Uri.parse(String.format(Locale.US,
                "geo:%.4f,%.4f?q=%.4f,%.4f(Offer area)", cell.latitude(), cell.longitude(), cell.latitude(),
                cell.longitude()))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** Always available in the header, at every window size, including when the map has faded away. */
    private void chooseNavigation() {
        boolean areasOn = AreaMap.enabled(this);
        AreaMap.Cell best = areasOn ? NavigationShortcuts.best(AreaMap.cells(this)) : null;
        String bestDetail = !areasOn ? "Offer map is off" : best == null
                ? "Needs 3 offers with readable miles in an area"
                : best.perMile() + " · " + best.mileOffers
                        + " offers\nApproximate historical area, not a live hotspot";
        String[] choices = {"Best offer area\n" + bestDetail,
                "Nearby gas\nChoose a station in your map app",
                "Compare gas prices\nChoose from prices listed in your map app"};
        ArrayAdapter<String> rows = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, choices) {
            @Override public boolean areAllItemsEnabled() { return best != null; }
            @Override public boolean isEnabled(int position) { return position != 0 || best != null; }
            @Override public View getView(int position, View reused, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, reused, parent);
                row.setLayoutParams(new android.widget.AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                row.setMinHeight(ui.dp(48));
                row.setPadding(ui.dp(20), ui.dp(10), ui.dp(20), ui.dp(10));
                row.setTextSize(16);
                row.setTextColor(isEnabled(position) ? ui.ink : ui.inkMuted);
                android.text.SpannableString words = new android.text.SpannableString(choices[position]);
                words.setSpan(new android.text.style.RelativeSizeSpan(13f / 16f),
                        choices[position].indexOf('\n') + 1, words.length(),
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                row.setText(words);
                return row;
            }
        };
        OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle("Navigate")
                .setAdapter(rows, (dialog, which) -> {
                    if (which == 0 && best == null) return;
                    NavigationShortcuts.Destination destination = which == 0
                            ? NavigationShortcuts.area(best) : NavigationShortcuts.gas(which == 2);
                    if (!NavigationShortcuts.open(this, destination)) {
                        toast("No map app or browser could open this search.");
                    }
                })
                .setNegativeButton("Cancel", null));
    }

    // ---- Actions ----

    /** Pause, Resume, or with no saved rule, the starter (typical minimums, or a pointer to the knobs). */
    private void toggleAutoDecline() {
        FilterSettings saved = FilterStore.load(this);
        if (saved.enabled) pause();
        else if (saved.hasAnyRule()) resume();
        else showStarter();
    }

    /**
     * "Set my own": the constellation's hollow knobs beckon, and screen readers hear how to begin. In a window too
     * short for the constellation (it has faded away) it says how to reach them (a toast, which screen readers hear too).
     */
    private void beckonKnobs() {
        if (!scene.stageShown()) {
            toast(KNOBS_NEED_ROOM);
            return;
        }
        minimums.beckon();
        hero.announceForAccessibility(KNOBS_HINT);
    }

    /**
     * Setup's last step, Start auto-decline: the typical minimums saved and auto-decline on at once, as Resume would.
     * Autopilot keeps its suggested goal (pay first); its chooser waits for a later Resume rather than end setup on a
     * dialog.
     */
    private void startFromSetup() {
        useTypicalMinimums("setup");
        FilterSettings saved = FilterStore.load(this);
        if (!saved.enabled) FilterStore.save(this, saved, saved.withEnabled(true));
        TimeModeGuard.resumed(this);
        AutopilotRuntime.requestPlan(this, AutopilotRuntime.Trigger.USER);
        rulesChanged();
        toast("Auto-decline is on.");
    }

    /** Setup's Set my own: the homepage, its hollow knobs beckoning once it is laid out. */
    private void setMyOwnFromSetup() {
        refresh();
        mainPage.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                mainPage.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                if (!isFinishing() && mainPage.getVisibility() == View.VISIBLE) beckonKnobs();
            }
        });
    }

    /** Setup's step for the offer map: Android's question for approximate location, its answer walking setup on. */
    private void askLocationFromSetup() {
        if (AreaMap.hasPermission(this)) return;
        locationFromSetup = true;
        requestPermissions(new String[] {Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_REQUEST);
    }

    /**
     * Setup's page's Pause or Resume (its foot): while screen reading runs with a rule saved, auto-decline goes on
     * behind the page (only background offers wait), so the mascot's toggle is there too; none while nothing could be
     * declined (screen reading not running, or no rule yet).
     */
    private String setupToggle() {
        if (!OfferFilterService.isConnected()) return null;
        FilterSettings saved = FilterStore.load(this);
        if (!saved.hasAnyRule()) return null;
        return saved.enabled ? SetupPage.PAUSE : SetupPage.RESUME;
    }

    /** Setup page's "Stuck? Send feedback": the feedback form as Usability (diagnostics only with the switch on). */
    private void stuckInSetup() {
        SetupFlow.Page step = setupPage.page();
        DiagnosticLog.log(this, "setup", "Stuck? Send feedback tapped" + (step == null ? ""
                : " on " + step.screen.name().toLowerCase(Locale.US).replace('_', ' ')));
        feedbackDialogs.feedback(Feedback.Category.USABILITY, null);
    }

    private Ui.Slider declineSlider;

    /** The slider's stop now: Off while auto-decline is paused, or has no rule to go by yet. */
    private int declineStop() {
        return FilterStore.load(this).enabled ? FilterStore.declineWaitSeconds(this) : DECLINE_OFF_STOP;
    }

    /** A stop chosen on the slider: Off pauses as the mascot does; seconds are kept, and resume when paused. */
    private void setDeclineStop(int stop) {
        boolean on = FilterStore.load(this).enabled;
        if (stop >= DECLINE_OFF_STOP) {
            if (on) pause();
        } else {
            FilterStore.setDeclineWaitSeconds(this, stop);
            if (!on) resume();
        }
        DiagnosticLog.log(this, "rules", "Auto-decline slider: " + declineStopName(stop));
        // With no rule to decline by, it goes back to Off.
        declineSlider.show(declineStop());
    }

    /** Persists auto-decline off immediately, keeping every saved rule. */
    private void pause() {
        FilterSettings saved = FilterStore.load(this);
        FilterStore.save(this, saved, saved.withEnabled(false));
        rulesChanged();
        toast("Paused. Nothing will be declined.");
    }

    /**
     * Turns auto-decline on with the saved rules. The first time it does with a money minimum, and Autopilot's goal
     * was never asked, the goal chooser opens once.
     */
    private void resume() {
        FilterSettings saved = FilterStore.load(this);
        if (!saved.hasAnyRule()) {
            showStarter();
            return;
        }
        FilterStore.save(this, saved, saved.withEnabled(true));
        TimeModeGuard.resumed(this);
        // Autopilot's plans are for the rules with their switch: a plan made while paused says nothing now, so one is
        // asked for, for display. Never AutopilotRuntime.rulesChanged: resuming changes no minimum (and makes no jump).
        AutopilotRuntime.requestPlan(this, AutopilotRuntime.Trigger.USER);
        rulesChanged();
        toast("Auto-decline is on.");
        // Once, off or on (on by default from 0.6.2: the chooser then confirms the suggested goal).
        if (saved.hasMonetaryRule() && !FilterStore.goalAsked(this)) chooseAutopilotGoal();
    }

    private void rulesChanged() {
        OfferNotificationService.rulesChanged();
        OfferFilterService.requestCheckForRules();
        refresh();
    }

    /** Accountless report of one selected offer (OfferReport: masked twice, no learning steps). */
    private void reportOffer(DecisionLog.Entry entry) {
        feedbackDialogs.reportOffer(entry);
    }

    /**
     * One confirm for decisions, waiting estimates, captured text, offer areas, cached place names, unsent automatic
     * diagnostics, and Autopilot's acceptance-rate reading and last change. Rules and Autopilot's settings stay. The
     * order is PrivacyBoundaryTest's: the decisions and the watched waiting first, then Autopilot (it plans afresh
     * from what is left), then the logs, so a line Autopilot queued just before goes with them.
     */
    private void confirmClearHistory() {
        OwnWindowTouches.show(new AlertDialog.Builder(this)
                .setTitle("Clear history?")
                .setMessage(CLEAR_HISTORY)
                .setPositiveButton("Clear", (dialog, which) -> {
                    feedbackDialogs.cancelExport();
                    FeedbackDialogs.forgetContext();
                    DecisionLog.clear(this);
                    QualifyingWaitStore.clear(this);
                    ChatControlMemory.clear(this);
                    MessageLedgerStore.clear(this);
                    // A clean start (the owner, 19 November 2026, after a clear left adopted minimums in place while
                    // Autopilot went back to 100% for its first 20 offers: "Also reset minimums"). Before Autopilot's
                    // clear, so its own jump ("history cleared") is the bar's reason, with no other bar note.
                    FilterSettings saved = FilterStore.load(this);
                    if (!AutopilotText.typicalMinimums(saved)) {
                        storeRules(saved, saved.withMinimums(Autopilot.STARTER_FLAT_CENTS,
                                Autopilot.STARTER_PER_MILE_CENTS, Autopilot.STARTER_PER_MINUTE_CENTS));
                    }
                    // After the history and the watched waiting it plans from: its reading and change note go too.
                    AutopilotRuntime.cleared(this);
                    DiagnosticLog.clear(this);
                    AreaMap.forget(this);
                    Places.forget(this);
                    RestartSuppression.clear(this);
                    AutoAcceptMemory.clear(this);
                    ScannerFailure.clear(this);
                    OfferFilterService.clearCustomerMessages();
                    // Automatic diagnostics not yet sent, what this dash counted for them, and stop summaries (their
                    // files go off this thread; a summary being built is never queued).
                    Feedback.clearAutomatic(this);
                    StopReports.clearSoon(this);
                    pickedArea = false;
                    areaMap.select(null);
                    followNewest = true;
                    ticketOpen = false;
                    refresh();
                })
                .setNegativeButton("Cancel", null));
    }

    private void openDoorDashChannel() {
        String channel = FilterStore.doorDashOfferChannel(this);
        Intent intent = new Intent(channel.isEmpty()
                ? Settings.ACTION_APP_NOTIFICATION_SETTINGS : Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, DASHER_PACKAGE);
        if (!channel.isEmpty()) intent.putExtra(Settings.EXTRA_CHANNEL_ID, channel);
        open(intent);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (RuntimeException error) {
            // Plain words for the user; the detail goes to the log (BETA-20).
            DiagnosticLog.log(this, "ui", "Android could not open " + intent.getAction() + ": "
                    + error.getClass().getSimpleName());
            toast("Android couldn't open that screen.");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    // ---- Window ----

    /** System bar icons that contrast with the page in light and dark themes (the page shows behind the bars). */
    static void styleSystemBars(Activity activity, Ui ui) {
        WindowInsetsController controller = activity.getWindow().getInsetsController();
        if (controller != null) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            controller.setSystemBarsAppearance(ui.dark ? 0 : light, light);
        }
    }

    /**
     * Android 15 draws apps targeting API 35 edge to edge, so the pages must keep themselves clear of the status bar,
     * navigation bar, cutouts, and keyboard.
     */
    static void fitToSystemBars(View content) {
        content.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    /**
     * One setup problem as a quiet row, a small warning sign, what is off, and "Fix", that is itself the button;
     * the row is hidden while that part works.
     */
    private final class Readiness {
        private final LinearLayout row;
        private final TextView text;
        private final String action;

        Readiness(LinearLayout parent, String problem, Runnable onFix) {
            this(parent, problem, "Fix", onFix);
        }

        /** @param action the word at the row's end, that a tap does ("Fix", "Send report") */
        Readiness(LinearLayout parent, String problem, String action, Runnable onFix) {
            this.action = action;
            row = ui.row();
            row.setBackground(ui.pressable(16));
            row.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6));
            row.setMinimumHeight(ui.dp(48));
            row.setClickable(true);
            row.setFocusable(true);
            row.setContentDescription(problem + ". " + action + ".");
            row.setOnClickListener(tapped -> onFix.run());
            View sign = new View(MainActivity.this);
            sign.setBackground(new Glyph(Glyph.Shape.SIGN, Ui.CRITICAL, ui.dp(20)));
            sign.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(sign, new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)));
            text = ui.text(problem, 15, ui.ink, false);
            text.setPadding(ui.dp(10), 0, ui.dp(8), 0);
            row.addView(text, Ui.weighted());
            // Link ink: the accent itself read at 3.6:1 on the night sky (BETA-21).
            row.addView(ui.text(action, 15, ui.link, true));
            parent.addView(row, Ui.matchWidth());
        }

        void update(boolean ready) {
            row.setVisibility(ready ? View.GONE : View.VISIBLE);
        }

        void problem(String problem) {
            if (problem.contentEquals(text.getText())) return;
            text.setText(problem);
            row.setContentDescription(problem + ". " + action + ".");
        }

        /** What screen readers hear of the row instead of its words, as a button ("…, button"). */
        void spokenAsButton(String words) {
            row.setContentDescription(words);
            row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host,
                        android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName(android.widget.Button.class.getName());
                }
            });
        }
    }
}

package com.local.dasherfilter;

import android.app.Notification;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.Duration;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowSystemClock;
import org.robolectric.shadows.ShadowWindowManagerImpl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The first-run notice and its consent, through real Android adapters: until it is accepted the screen reader
 * declines nothing and the notification path posts nothing, and the homepage is only the notice; explicit acceptance is kept,
 * Not now closes the app, an existing install sees it once, and the bundled texts open from the notice and Settings.
 * Every other test runs with the notice accepted (ConsentedTestApp); these start from a phone that has not seen it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {35, 36})
@LooperMode(LooperMode.Mode.PAUSED)
public class ConsentGateTest extends AndroidAdapterTestBase {
    @Before
    public void notYetAccepted() {
        ConsentedTestApp.forget(app);
    }

    // ---- Nothing acts before the notice is accepted ----

    @Test
    public void theScreenReaderReadsDecidesAndTapsNothingUntilTheNoticeIsAccepted() {
        FilterStore.save(app, FilterSettings.of(true, 2000, 0, 0, 0));
        ServiceController<OfferFilterService> controller = Robolectric.buildService(OfferFilterService.class).create();
        ShadowSystemClock.advanceBy(Duration.ofSeconds(1));
        try {
            OfferFilterService service = controller.get();
            service.onServiceConnected();
            idle();
            AccessibilityNodeInfo[] buttons = new AccessibilityNodeInfo[2];
            show(service, offer("$7.90", buttons));
            // A notification's or a rules change's request for a read finds nothing to do either.
            OfferFilterService.requestCheckFromNotification();
            idle();

            assertTrue("no Decline tap", Shadows.shadowOf(buttons[1]).getPerformedActions().isEmpty());
            assertTrue("no Accept tap", Shadows.shadowOf(buttons[0]).getPerformedActions().isEmpty());
            assertTrue("nothing decided", DecisionLog.recent(app, 10).isEmpty());
            assertEquals("no read at all", 0, service.rootFetches);
            assertTrue("no tab over Dasher", windows(service).isEmpty());
            assertFalse("nothing captured", DiagnosticLog.read(app).contains("$7.90"));
            assertFalse(DiagnosticLog.readScreens(app).contains("$7.90"));

            // Accepted: the very next offer is declined at once, as always.
            Consent.accept(app);
            AccessibilityNodeInfo[] next = new AccessibilityNodeInfo[2];
            show(service, offer("$7.80", next));
            assertEquals(1, Shadows.shadowOf(next[1]).getPerformedActions().size());
            assertTrue(Shadows.shadowOf(next[0]).getPerformedActions().isEmpty());
            assertEquals(DecisionLog.Action.DECLINE_TAPPED, DecisionLog.recent(app, 1).get(0).action);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void theNotificationPathPostsHidesAndDeclinesNothingUntilTheNoticeIsAccepted() {
        FilterStore.save(app, FilterSettings.of(true, 2000, 0, 0, 0));
        ServiceController<OfferNotificationService> controller =
                Robolectric.buildService(OfferNotificationService.class).create();
        try {
            controller.get().onListenerConnected();
            // One that would ring "Offers to check", and one below the minimum that would be filtered.
            controller.get().onNotificationPosted(doorDashOffer("New Order: Go to Chick-fil-A"), null);
            controller.get().onNotificationPosted(offerNotification("NEW_ORDER_2", "$3.50 · 2 stops (6.2 mi) • 21 min"),
                    null);
            idle();

            // No card: only the one reminder that the app is paused (ConsentReminderTest).
            assertEquals("no card", 1, notifications().size());
            assertNotNull(notifications().getNotification(ConsentReminder.NOTIFICATION_ID));
            assertTrue("nothing decided, hidden or declined", DecisionLog.recent(app, 10).isEmpty());
            assertFalse(OfferNotificationService.hasActiveOffer());
            assertFalse(OfferNotificationService.declineActionWithin(60_000));
            assertNull(Shadows.shadowOf(app).getNextStartedActivity());

            // Accepted: a new offer gets its card as before.
            Consent.accept(app);
            controller.get().onNotificationPosted(offerNotification("NEW_ORDER_3", "New Order: Go to Taco Bell"),
                    null);
            idle();
            assertEquals(1, notifications().size());
            assertEquals("CHECK_BELL", DecisionLog.recent(app, 1).get(0).action.name());
        } finally {
            controller.destroy();
        }
    }

    // ---- The homepage is only the notice ----

    /** The notice's point with this lead. */
    private static String point(String lead) {
        for (String[] point : Consent.POINTS) if (lead.equals(point[0])) return point[1];
        throw new AssertionError("no point " + lead);
    }

    /**
     * 0.6.20: the notice says what leaves the phone, how and who keeps it, once and in a few lines; Privacy, which it
     * names, says the rest (everythingTheShortNoticeLeavesOutIsInTheTermsOrPrivacy).
     */
    @Test
    public void theNoticeSaysWhatLeavesThePhoneAndWhoKeepsIt() {
        String data = point("Your data.");
        for (String fact : new String[] {"Your offers, rules and history stay on this phone.",
                "Feedback and reports leave only when you tap Send",
                // 0.6.18: or with the notice's own switch (0.6.20: showing the choice already made; 0.6.34: the
                // one switch, after each dash and with feedback).
                "masked diagnostics only with the switch below on: after each dash and with feedback you send",
                "What you type is sent as written, and masking can miss details.",
                "The feedback service keeps what you send 90 days",
                "the developer may review it with AI tools (Anthropic's Claude or OpenAI's ChatGPT/Codex)",
                "The Terms and Privacy say the rest, including what updates, the daily count, place lookups and map "
                        + "links send."}) {
            assertTrue(fact, data.contains(fact));
        }
        assertFalse("no account of any kind", data.contains("GitHub"));
    }

    /**
     * The notice in a few plain points (0.6.20 cut it from 11 points and about 1,230 words; the owner, 14 October 2026:
     * "that screen is way too long"): the acceptance-rate risk first and the account risk next, word for word as
     * before; what it does; what is on by default, and how each turns off; then the risk, the road and the data.
     */
    @Test
    public void theNoticeSaysWhatItDoesAndWhatIsOnByDefaultInFewPlainPoints() {
        String[] leads = new String[Consent.POINTS.length];
        for (int i = 0; i < leads.length; i++) leads[i] = Consent.POINTS[i][0];
        assertEquals(java.util.Arrays.asList("Acceptance rate.", "Your Dasher account.", "What it does.",
                "On by default.", "At your own risk.", "Not while driving.", "Your data."),
                java.util.Arrays.asList(leads));
        int words = 0;
        for (String[] point : Consent.POINTS) words += (point[0] + " " + point[1]).split("\\s+").length;
        assertTrue(words + " words", words <= 420);
        assertEquals("64 (0.7.51): Continue is tapped after the app's Confirm pickup", 64,
                Consent.VERSION);
        // 0.6.17 (notice 25): what DoorDash's terms say, plainly, and that the app is such a tool.
        String account = point("Your Dasher account.");
        assertEquals(AppName.NAME + " is not made by, endorsed by or affiliated with DoorDash. DoorDash's terms ban "
                + "automated tools that read or collect data from its apps, and this is one. DoorDash could limit or "
                + "deactivate your account.", account);
        String does = point("What it does.");
        for (String fact : new String[] {"It reads Dasher's screen and notifications on this phone",
                "declines offers that fail your rules, or come from stores on your skip list",
                // 0.6.18 (notice 26): only Dasher's usual question is confirmed; any other pauses.
                "by tapping Decline and Dasher's usual question (\"Are you sure you want to decline this offer?\"). "
                        + "Any other question it leaves to you and pauses.",
                "go Back after a Dasher error", "tap Dasher's ⚙ once to bring up a missing offer",
                // 0.6.33 (notice 33): the split-screen divider is no longer moved (notice 28 to 32 said it was).
                "briefly turn offer sound down",
                "keep your unlocked screen on during a dash",
                "Auto-accept is off unless you turn it on in Settings.",
                // 0.6.84 (notice 55): Automate dash steps, off unless turned on, taps Directions. 0.6.87 (notice 56):
                // it also sends the default customer messages and taps Arrived at store by itself.
                "So is Automate dash steps, which sends your customer messages, answers a customer's thank-you "
                        + "and taps Dasher's Directions, Arrived at store and, after your receipt photo, "
                        + "Confirm pickup.",
                "Your touch stops it."}) {
            assertTrue(fact, does.contains(fact));
        }
        String defaults = point("On by default.");
        for (String fact : new String[] {
                // 0.6.62 (notice 48): one set of minimums; the bar is at most 100% of them. 0.6.68 (notice 52): 100%
                // is your best accept, and the bar and the raises follow it.
                "Autopilot puts pay first. Scores are a percent of your best accept, the best offer you accepted.",
                "Its bar moves from " + FilterStore.BAR_MIN + "% to " + FilterStore.BAR_MAX + "% of that, lower for "
                        + "an acceptance-rate goal or after you accept an offer below it.",
                // 0.6.68: every accept raises what it beat, whatever it scores; the Learn switch is gone.
                "Each offer you accept raises any minimum it beat to what it paid; Undo is on the homepage.",
                "This can allow offers below your minimums.",
                "Peek can briefly open Dasher to read a background offer.",
                // 0.6.3 (notice 20): the anonymous daily count.
                "An anonymous daily count tells the developer how many people use the app.",
                "Turn any of them off: Autopilot from its chip, Peek and the count in Settings."}) {
            assertTrue(fact, defaults.contains(fact));
        }
        // 0.5.1 (notice 15) to 0.6.20: the minimums grew, at most 10% at a time, with Undo; from 0.6.21 (notice 28)
        // nothing grows them ("autopilot is the buffer"), so the notice no longer says it.
        assertFalse(defaults, defaults.contains("grow"));
        assertTrue(point("At your own risk.").contains("no warranty"));
        assertTrue(point("Not while driving.").contains("Don't handle your phone while driving."));
    }

    /**
     * What 0.6.20 took off the notice is still said where it links (the Terms and Privacy, in the app and on the site),
     * in their own words: the rules, Autopilot, learning, Peek and the other actions in the Terms; what is kept, how
     * long and who sees it, the daily count and the timing study in Privacy.
     */
    @Test
    public void everythingTheShortNoticeLeavesOutIsInTheTermsOrPrivacy() {
        String terms = LegalTexts.Doc.TERMS.text();
        for (String fact : new String[] {"It reads the Dasher app's screen and notifications on your phone",
                "so $5 a stop asks $10 of a single order and $15 of three stops",
                "Area mode is the default (from 0.6.27, and set once then for earlier installs",
                "Strict mode checks every active minimum; choose it in How offers are judged",
                "An offer permitted by the filter is not an accepted delivery",
                "From 0.6.18 it confirms only a decline question worded as Dasher's usual one",
                "It also declines a standalone offer from a store you put on your skip list",
                // 0.6.62 (notice 48): one set of minimums, set by your accepts; the bar at most 100%.
                "It never asks more than your minimums, and it never changes them.",
                "each active minimum it beat (pay per stop, the pickup included, pay per mile or pay per hour) rises to that offer's own rate",
                "A note on the homepage says what changed, with Undo",
                "offer's score is its pay as a share of what your minimums ask of it",
                "Merely passing, timing out or disappearing is not an acceptance", "Auto-accept starts off.",
                "it can press Back and retry the same offer, at most twice",
                "Peek is on by default after you accept the current notice", "Peek may tap Dasher's ⚙ button once",
                "You can turn Peek off in Settings.", "it keeps your unlocked screen from timing out",
                "it can turn media and alarm sound down for a moment",
                // 0.6.68: learning is always on; its Learn button is gone.
                "Acceptance learning is always on",
                "Feedback and offer reports are accountless and are sent only when you tap Send",
                "turn it off with " + DailyCount.SWITCH + " in Settings"}) {
            assertTrue(fact, terms.contains(fact));
        }
        String privacy = LegalTexts.Doc.PRIVACY.text();
        for (String fact : new String[] {"with a 24-hour retention window",
                "Up to 200 numeric wait-estimate records in a rolling 24-hour window", "The latest 200 decisions",
                "This history has no age-based expiry",
                // Until 0.6.61: legacy hand accepts and working rates, bounded; 0.6.62 deletes them.
                "at most " + AutopilotStore.KEPT_ACCEPTS_MAX + ", each for 7 days",
                "at most three exact numeric rate pairs", "a pending copy",
                "latest 200 decision snapshots still retain the exact adjustments",
                "not included in reports, automatic summaries or the timing study",
                // Dasher's acceptance rate never goes in the summary after a dash.
                "It is never in the summary after each dash",
                "Auto theme can use the same existing, fresh approximate location",
                "recognized payment, account and earnings screens are discarded",
                "What you type in feedback, including notes about a selected offer, is not masked",
                "Nothing is sent unless the current notice is accepted", "each at most 7 days",
                "Submissions are kept on the feedback service for 90 days",
                "Anthropic's Claude or OpenAI's ChatGPT/Codex", "necessarily receive ordinary connection metadata",
                "Masking is pattern-based and can miss unfamiliar wording",
                // 0.6.3: the daily count, what it carries and how long it is kept.
                "Once a UTC day at most", "a random code made new for each UTC day", "400 days",
                // The optional timing study, part of Share anonymous diagnostics from 0.6.34.
                "It records nothing while that switch is off", "Turning the switch on starts a fresh study",
                "Accepting the notice never turns the switch on"}) {
            assertTrue(fact, privacy.contains(fact));
        }
    }

    @Test
    public void acceptanceRateRiskIsTheFirstPointAndRequiresExplicitAcknowledgement() {
        assertEquals("Acceptance rate.", Consent.POINTS[0][0]);
        assertEquals("Automatic declines may dramatically lower your DoorDash acceptance rate. "
                + "Only continue if you understand and accept that risk.", Consent.POINTS[0][1]);
        assertEquals("I understand and accept", Consent.ACCEPT);
        assertTrue(Consent.AGREEMENT.contains("acknowledge this acceptance-rate risk"));
        assertTrue(Consent.AGREEMENT.contains("at your own risk"));
        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            View content = activity.get().findViewById(android.R.id.content);
            TextView risk = shownTextContaining(content, Consent.POINTS[0][1]);
            assertNotNull("the actual warning is shown, not only its heading", risk);
            LinearLayout body = (LinearLayout) risk.getParent();
            assertEquals("the warning precedes every other notice point", 0, body.indexOfChild(risk));
            assertNotNull(shownTextContaining(content, Consent.AGREEMENT));
            assertFalse("opening or reading the warning accepts nothing", Consent.accepted(app));
            shownButton(content, "I understand and accept").performClick();
            idle();
            assertTrue(Consent.accepted(app));
            assertHomepageShown(content);
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h400dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void explicitAcknowledgementAndNotNowRemainReadableInShortLargeTextWindows() {
        RuntimeEnvironment.setFontScale(2f);
        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            View content = activity.get().findViewById(android.R.id.content);
            int width = Math.round(320 * app.getResources().getDisplayMetrics().density);
            int height = Math.round(400 * app.getResources().getDisplayMetrics().density);
            content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            content.layout(0, 0, width, height);
            Button accept = shownButton(content, Consent.ACCEPT);
            Button notNow = shownButton(content, Consent.NOT_NOW);
            assertEquals("both actions are in the scrolling notice", accept.getParent(), notNow.getParent());
            LinearLayout body = (LinearLayout) accept.getParent();
            assertEquals(LinearLayout.VERTICAL, body.getOrientation());
            assertTrue("the actions never overlap", accept.getTop() >= notNow.getBottom());
            for (Button action : new Button[] {notNow, accept}) {
                assertEquals("each label gets the full body width", body.getWidth() - body.getPaddingLeft()
                        - body.getPaddingRight(), action.getWidth());
                assertNotNull(action.getLayout());
                for (int line = 0; line < action.getLayout().getLineCount(); line++) {
                    assertEquals("no acknowledgement words are ellipsized", 0,
                            action.getLayout().getEllipsisCount(line));
                }
                assertTrue("all lines fit vertically", action.getLayout().getHeight()
                        <= action.getHeight() - action.getCompoundPaddingTop() - action.getCompoundPaddingBottom());
            }
            ScrollView scroll = (ScrollView) ((View) body.getParent()).getParent();
            assertNotNull(scroll);
            assertTrue("the long notice can scroll to its actions", scroll.getChildAt(0).getHeight() > scroll.getHeight());
            assertFalse("layout and scrolling never imply consent", Consent.accepted(app));
        } finally {
            RuntimeEnvironment.setFontScale(1f);
        }
    }

    @Test
    public void theHomepageShowsOnlyTheNoticeUntilIUnderstandWhichIsKept() {
        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            View content = activity.get().findViewById(android.R.id.content);
            assertNoticeShown(content);
            assertTrue("an update waits while the notice is read", activity.get().midTask());

            shownButton(content, Consent.ACCEPT).performClick();
            idle();

            assertTrue(Consent.accepted(app));
            assertHomepageShown(content);
            assertFalse(activity.get().midTask());
        }
        SharedPreferences kept = app.getSharedPreferences(Consent.PREFS, android.content.Context.MODE_PRIVATE);
        assertEquals("the notice's version is kept", Consent.VERSION, kept.getInt(Consent.ACCEPTED_VERSION, 0));
        assertTrue(kept.getLong(Consent.ACCEPTED_AT, 0) > 0);
        assertTrue(DiagnosticLog.read(app).contains("notice " + Consent.VERSION + " accepted"));

        // Opened again, and recreated (a rotation, day and night): straight to the homepage.
        try (ActivityController<MainActivity> again = Robolectric.buildActivity(MainActivity.class).setup()) {
            assertHomepageShown(again.get().findViewById(android.R.id.content));
            again.recreate();
            assertHomepageShown(again.get().findViewById(android.R.id.content));
        }
    }

    @Test
    public void notNowClosesTheAppAndTheNoticeComesAgain() {
        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            View content = activity.get().findViewById(android.R.id.content);
            shownButton(content, Consent.NOT_NOW).performClick();
            assertTrue("Not now closes the app", activity.get().isFinishing());
            assertFalse(Consent.accepted(app));
            assertNoAcceptanceStored();
        }
        // Back from the notice is Not now too, and it comes again each time until accepted.
        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            assertNoticeShown(activity.get().findViewById(android.R.id.content));
            activity.get().onBackPressed();
            assertTrue(activity.get().isFinishing());
            assertFalse(Consent.accepted(app));
            assertNoAcceptanceStored();
        }
        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            assertNoticeShown(activity.get().findViewById(android.R.id.content));
        }
    }

    @Test
    public void anExistingInstallSeesTheNoticeOnceAfterThisUpdate() {
        // A phone in use before the notice existed: rules on, offers in its history, the map and sound settings.
        FilterStore.save(app, FilterSettings.of(true, 2000, 150, 0, 3));
        FilterStore.setSilenceWhileDeclining(app, true);
        DecisionLog.record(app, declinedEntry());
        // Version 13 described reports through GitHub; 14 describes accountless feedback and its opt-in diagnostics,
        // Autopilot and the acceptance-rate reading, the screen hold and the dated beta terms; 15, the minimums'
        // growth; 20, the anonymous daily count; 21, the store skip list and the cost per mile; 22, the bar an accepted
        // offer holds and the divider moved during a delivery; 23, pay per stop; 24, the pickup counted; 25, the plain
        // account warning; 26, pay first by default and the 7-day floor; 27, the floor kept through Autopilot off and
        // on, and its accepts kept 7 days; 28, the 24-offer hold, the minimums no longer growing on their own, and the
        // divider moved for a map; 29, area scoring by default; 30, independent working minimums following each accept; 31, total pay in each
        // Autopilot Area score; 32, Autopilot's bar down to 10%; 33, split screen retired with the divider's moves;
        // 34, one Share anonymous diagnostics switch; 35, paused offers read and scored, nothing tapped; 36, a decline
        // by hand raises Autopilot's bar just above that offer; 37, an accept moves the bar to that offer's own score,
        // and the bar's changes are kept for the chart; 38, retained confirmations repair current working minimums
        // and bar; 39, optional time-aware scoring; 40, an add-on line keeps its route before and after; 41, Clear
        // history sets the minimums back to the typical ones; 42, diagnostics also go soon after an unread offer; 43, with
        // Learn on and no minimums, an accept sets them; 44, a line keeps its offer's masked text; 45, accepts made while paused teach;
        // 46, Dasher's Ratings page read for Reach Platinum; 47, learned raises adopted at once; 48, one set of minimums;
        // 49, an accept moves them together by its score; 50, per-measure raises and an accept bar; 51, that bar set
        // up or down to an accept's score; 52, scores and the bar against your best accept; 53, optional customer
        // delivery lifecycle messages; 54, optional GPS awareness relative to pickup and drop-off for customer messages;
        // 55, optional Automate dash steps and recipient-checked customer messages; 56, Automate dash steps sends the
        // customer messages and taps Arrived at store by itself; 57, Automate dash steps on stacked deliveries, the
        // hello while Dasher hides the name, steps held across a screen-off and their outcomes in the summary; 58,
        // diagnostics also go during the dash, after its steps; 59, the hello or On my way over Dasher's directions
        // while GPS shows you parked; 60, a summary also lists the dash steps' decisions as facts to replay;
        // 62, a single order's chat may be titled only "Your Customer"; 63, Confirm pickup after the receipt photo;
        // 64, the Continue right after it.
        // A phone that accepted 14 (0.5.0) sees it again too.
        assertEquals(64, Consent.VERSION);
        app.getSharedPreferences(Consent.PREFS, android.content.Context.MODE_PRIVATE).edit()
                .putInt(Consent.ACCEPTED_VERSION, 14).commit();
        assertFalse("the old notice cannot authorize filtering after this update", Consent.accepted(app));

        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            View content = activity.get().findViewById(android.R.id.content);
            assertNoticeShown(content);
            assertNull("the history waits behind it", find(content, OfferCardView.class));
            shownButton(content, Consent.ACCEPT).performClick();
            idle();
            assertHomepageShown(content);
        }
        assertEquals("its rules are untouched", 2000, FilterStore.load(app).flatCents);
        assertTrue(FilterStore.load(app).enabled);
        for (int open = 0; open < 2; open++) {
            try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
                assertHomepageShown(activity.get().findViewById(android.R.id.content));
            }
        }
    }

    // ---- The bundled texts ----

    @Test
    public void theNoticeLinksOpenTheTermsAndThePrivacyText() {
        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            View content = activity.get().findViewById(android.R.id.content);
            assertNotNull(shownTextContaining(content, Consent.AGREEMENT));
            for (LegalTexts.Doc doc : new LegalTexts.Doc[] {LegalTexts.Doc.TERMS, LegalTexts.Doc.PRIVACY}) {
                shownButton(content, doc.title).performClick();
                assertOpens(doc);
            }
            assertFalse("reading them accepts nothing", Consent.accepted(app));
            assertNoticeShown(content);
        }
    }

    @Test
    public void theSettingsFooterLinksOpenTheBundledTexts() {
        Consent.accept(app);
        try (ActivityController<MainActivity> activity = Robolectric.buildActivity(MainActivity.class).setup()) {
            View content = activity.get().findViewById(android.R.id.content);
            iconButton(content, "Settings").performClick();
            idle();
            assertNotNull(shownTextContaining(content, "Not a DoorDash app."));
            for (LegalTexts.Doc doc : LegalTexts.Doc.values()) {
                Button link = shownButton(content, doc.title);
                assertNotNull(doc.title, link);
                link.performClick();
                assertOpens(doc);
            }
        }
    }

    // ---- Helpers ----

    private void assertNoAcceptanceStored() {
        SharedPreferences prefs = app.getSharedPreferences(Consent.PREFS, android.content.Context.MODE_PRIVATE);
        assertFalse(prefs.contains(Consent.ACCEPTED_VERSION));
        assertFalse(prefs.contains(Consent.ACCEPTED_AT));
    }

    /** The page the last tap opened is {@code doc}'s, and it shows that text with no connection. */
    private void assertOpens(LegalTexts.Doc doc) {
        Intent started = Shadows.shadowOf(app).getNextStartedActivity();
        assertNotNull(doc.title + " opens a page", started);
        assertEquals(LegalActivity.class.getName(), started.getComponent().getClassName());
        assertEquals(doc.name(), started.getStringExtra(LegalActivity.DOC));
        try (ActivityController<LegalActivity> page = Robolectric.buildActivity(LegalActivity.class, started).setup()) {
            View shown = page.get().findViewById(android.R.id.content);
            assertNotNull(findText(shown, doc.title));
            if (doc != LegalTexts.Doc.LICENSE) {
                // Dated beta texts, never drafts.
                boolean terms = doc == LegalTexts.Doc.TERMS;
                String dated = (terms ? "Beta terms" : "Beta privacy policy")
                        + ", effective " + (terms ? LegalTextsTest.TERMS_EFFECTIVE : LegalTextsTest.PRIVACY_EFFECTIVE)
                        + " · for " + AppName.NAME + " "
                        + (terms ? LegalTextsTest.TERMS_VERSION : LegalTextsTest.PRIVACY_VERSION);
                assertNotNull(doc.title + ": " + dated, shownTextContaining(shown, dated));
                assertNull(shownTextContaining(shown, "Not legal advice"));
            }
            String line = doc == LegalTexts.Doc.TERMS ? "Auto-accept starts off."
                    : doc == LegalTexts.Doc.PRIVACY ? "positions rounded to about half a kilometre"
                    : "Permission is hereby granted, free of charge";
            assertNotNull(doc.title + ": " + line, shownTextContaining(shown, line));
            iconButton(shown, "Back").performClick();
            assertTrue("Back closes it", page.get().isFinishing());
        }
    }

    private void assertNoticeShown(View content) {
        assertNotNull(shownTextContaining(content, Consent.TITLE));
        for (String[] point : Consent.POINTS) assertNotNull(point[0], shownTextContaining(content, point[0]));
        assertNotNull(shownButton(content, Consent.ACCEPT));
        assertNotNull(shownButton(content, Consent.NOT_NOW));
        assertNull("nothing of the homepage", shownIcon(content, "Settings"));
        assertNull(shownIcon(content, Appearance.resolve(app).description()));
        assertFalse(find(content, FilterHeroView.class).isShown());
        assertFalse(find(content, MinimumsStarView.class).isShown());
    }

    private void assertHomepageShown(View content) {
        assertNull(shownTextContaining(content, Consent.TITLE));
        assertNull(shownButton(content, Consent.ACCEPT));
        assertNotNull(shownIcon(content, "Settings"));
        assertTrue(find(content, FilterHeroView.class).isShown());
    }

    private AccessibilityNodeInfo node(String text, boolean clickable) {
        AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain(new View(app));
        node.setPackageName("com.doordash.driverapp");
        node.setText(text);
        node.setVisibleToUser(true);
        node.setEnabled(true);
        node.setClickable(clickable);
        if (clickable) {
            node.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
            Shadows.shadowOf(node).setOnPerformActionListener((action, args) -> true);
        }
        return node;
    }

    /** An offer screen showing {@code money}; {@code buttons} gets its Accept and Decline. */
    private AccessibilityNodeInfo offer(String money, AccessibilityNodeInfo[] buttons) {
        AccessibilityNodeInfo root = node("", false);
        buttons[0] = node("Accept", true);
        buttons[1] = node("Decline", true);
        Shadows.shadowOf(root).addChild(node(money, false));
        Shadows.shadowOf(root).addChild(node("2 stops (7.2 mi) • 21 min", false));
        Shadows.shadowOf(root).addChild(buttons[0]);
        Shadows.shadowOf(root).addChild(buttons[1]);
        return root;
    }

    private static void show(OfferFilterService service, AccessibilityNodeInfo root) {
        TestWindows.full(service, root);
        AccessibilityEvent event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        event.setPackageName("com.doordash.driverapp");
        service.onAccessibilityEvent(event);
        idle();
    }

    private static java.util.List<View> windows(OfferFilterService service) {
        ShadowWindowManagerImpl windows = Shadow.extract(service.getSystemService(WindowManager.class));
        return windows.getViews();
    }

    /** A DoorDash offer notification on its own key, posted now. */
    private StatusBarNotification offerNotification(String tag, String text) {
        Notification payload = new Notification.Builder(app, "source")
                .setSmallIcon(android.R.drawable.stat_notify_more)
                .setContentTitle("New Delivery!")
                .setContentText(text)
                .build();
        return new StatusBarNotification("com.doordash.driverapp", "com.doordash.driverapp", tag.hashCode(), tag,
                10001, 0, 0, payload, android.os.Process.myUserHandle(), System.currentTimeMillis());
    }

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));
    }
}

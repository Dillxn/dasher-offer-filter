package com.local.dasherfilter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Short notes bundled with each release, written by the docs package, read with no connection:
 * <ul>
 * <li>what changed in the notice, by the {@link Consent#VERSION} that brought it: a "What changed" box at the top of
 * the notice for someone who accepted an older one (never for a new install, which reads the whole notice anyway);</li>
 * <li>what is new in a version, by its version name: a one-time card on the homepage after an update to it.</li>
 * </ul>
 * Until the docs package writes the final words, the lines are marked placeholders and nothing is shown:
 * {@link #WRITTEN} stays false. The docs package replaces every placeholder and sets WRITTEN to true in the same
 * change; BundledNotesTest then fails while any placeholder remains, while the current notice version or app version
 * has no entry, or while every line is written but WRITTEN is still false. A few short lines each; no paragraph.
 */
final class BundledNotes {
    /** The docs package's one switch: true once every line below is final (and none is a placeholder). */
    static final boolean WRITTEN = true;
    /** 0.6.68: one scale, your best accept's (notice 52 and the 0.6.68 card). */
    static final String BEST_ACCEPT = "Scores are now a percent of your best accept, the best offer you accepted, which "
            + "scores 100%. Autopilot's bar, auto-accept and the chart all use that one score.";
    /** 0.6.68: accepts raise what they beat, and the Learn switch is gone (notice 52 and the 0.6.68 card). */
    static final String ACCEPTS_RAISE = "Every offer you accept raises any minimum it beat, whatever it scores, so your "
            + "minimums are the highest you have accepted. Learning is always on: the Learn button is gone, and Undo "
            + "last change is in How offers are judged.";
    /**
     * 0.6.84, stricter from 0.6.85: a customer message goes only into its own customer's chat (notice 55, whose box
     * says the rule as it is now, and the 0.6.84 card).
     */
    static final String RECIPIENT_CHECKED = "Customer messages are now pasted and sent only in a chat whose own title "
            + "names the customer they were written for; otherwise nothing is sent.";
    /** 0.6.85: the chat's own title decides whose chat it is (the 0.6.85 card). */
    static final String CHAT_TITLE_CHECKED = "A customer message now goes only into a chat whose own title names your "
            + "customer, checked twice before anything is pasted and again before Send. The delivery card behind a "
            + "chat no longer counts, and with no customer name shown nothing is sent.";
    /** 0.6.85: message cards wait for a stop (the 0.6.85 card). */
    static final String CARDS_WAIT = "Message cards no longer pop up over Dasher's turn-by-turn navigation or over a "
            + "screen only passing by; \"On my way\" goes once GPS shows you at the customer.";
    /** 0.6.84: the optional Automate dash steps switch (notice 55 and the 0.6.84 card). */
    static final String AUTOMATE_DASH_STEPS = "New in Settings, off unless you turn it on: Automate dash steps. After you "
            + "send or skip the picked-up message, it taps Dasher's Directions and keeps GPS directions open, without "
            + "pressing Back. Your touch stops it.";
    /** 0.6.87: Automate dash steps runs a delivery end to end (notice 56 and the 0.6.87 card). */
    static final String DASH_STEPS_END_TO_END = "With Automate dash steps on, your default messages now go by "
            + "themselves: a hello as you accept, then directions to the store; at the store by GPS it leaves the "
            + "directions, taps Arrived at store and sends the arrived message, the one with the customer's name; after "
            + "pickup, \"On my way\" and directions. The drop-off stays yours; your touch stops any step.";
    /** 0.6.88: the owner's dash on 0.6.87, fixed (notice 57 and the 0.6.88 card). */
    static final String DASH_STEPS_FIXED = "Automate dash steps now sends the hello even while Dasher shows "
            + "\"Customer\" in place of the name, waits until you are parked at the store before leaving directions, and "
            + "goes on once you unlock your phone if the screen went off mid-step.";
    /** 0.6.88: stacked deliveries (notice 57 and the 0.6.88 card). */
    static final String DASH_STEPS_STACKED = "On a stacked delivery each store gets its own directions and arrival, "
            + "and each customer gets the arrived message and \"On my way\" at their own stop, by name only once.";
    /** How a line still to be written starts. */
    static final String PLACEHOLDER = "[DOCS PACKAGE:";

    private static final Map<Integer, List<String>> NOTICE = new LinkedHashMap<>();
    private static final Map<String, List<String>> RELEASES = new LinkedHashMap<>();

    /** Notice 24's lines, also 0.6.14's card: pay per stop counts the pickup. */
    private static final String[] PICKUP_COUNTED = {
            "Pay per stop now counts every stop Dasher shows, the pickup included: $5 a stop asks $10 of a single order "
                    + "and $15 of three stops.",
            "Your number wasn't changed, so a single order now asks twice what it did; set it to what you want per "
                    + "stop.",
            "Learning's best pay per stop counts the pickup too.",
            "If Dasher shows Finding offers without an offer it announced, the app taps Dasher's ⚙ once to bring it "
                    + "up, as you would."};

    /** Notice 25's lines, also 0.6.17's card: the account warning says plainly what DoorDash's terms ban. */
    private static final String[] TERMS_PLAIN = {
            "The account warning is plainer: DoorDash's terms ban automated tools that read or collect data from "
                    + "its apps, and this app is one.",
            "DoorDash could limit or deactivate your account. Nothing about how the app works has changed."};

    /**
     * Notice 27's lines, also 0.6.19's card: turning Autopilot off and on keeps the best accept's hold, which lasts its
     * full 7 days, and with pay first the update counts the accepts of the last 7 days again.
     */
    private static final String[] FLOOR_HOLDS = {
            "Turning Autopilot off and on no longer lets go of your best accept: it keeps holding the bar for its 7 "
                    + "days.",
            "It holds even after 200 newer offers: the app keeps the figures of offers you accept yourself for 7 days, "
                    + "on this phone only.",
            "With pay first, this update also counts your accepts of the last 7 days again: the bar rises to your best "
                    + "one as soon as no offer is up."};

    /**
     * Notice 26's lines, also 0.6.18's card: pay first by default, the best accept of 7 days holds the bar, and a
     * decline is confirmed only on Dasher's usual question.
     */
    private static final String[] EARNINGS_FIRST = {
            "Autopilot puts pay first by default now. The goals that protect your acceptance rate are a choice in its "
                    + "goal question.",
            "Your goal moved to pay first unless you had picked 50% or pay first; a long press on Autopilot's chip "
                    + "brings 70% back.",
            "The best score you accepted yourself in the last 7 days now holds Autopilot's bar across dashes, until "
                    + "you change your goal or minimums.",
            "A decline is confirmed only on Dasher's usual question; any other question is left to you and pauses "
                    + "auto-decline.",
            "This notice ends with a switch to share anonymous diagnostics; it starts off and Settings can change it "
                    + "later.",
            "If screen reading stops on a fault it restarts once, then a notification says offers aren't filtered; "
                    + "update checks wait for this notice."};

    /**
     * Notice 28's lines, also 0.6.21's card: an accept holds the bar for the next 24 offers, and the minimums no longer
     * grow on their own (learning raises what offers must meet; Autopilot is the buffer). Its third line, a map's half
     * getting 70% of a split, went with split screen in 0.6.33; 0.6.21's card keeps it ({@link #MAP_SEVENTY}).
     */
    private static final String[] HOLD_GROWTH = {
            "An offer you accept yourself now holds Autopilot's bar for your next " + Autopilot.FLOOR_OFFERS
                    + " offers, instead of 7 days.",
            "Your minimums no longer grow on their own. Learning raises the minimums offers must meet when you accept "
                    + "one that beats your best; Autopilot only moves its bar."};
    /** 0.6.21's card only: a map's half of a split screen got 70% (retired with split screen in 0.6.33). */
    private static final String MAP_SEVENTY = "In split screen, a map in either half now gets 70% of the screen, not "
            + "only during a delivery. Move the divider yourself and it stops for that dash.";

    /** Notice 29's lines, also 0.6.27's card: offers are scored by area by default, Strict a pick in the radar's middle. */
    private static final String[] AREA_BY_DEFAULT = {
            "Offers are scored by Area by default now: stronger pay or rates can make up for a weaker one.",
            "If yours was Strict, it moved to Area with this update. Tap the word in the radar's middle to choose "
                    + "Strict, which checks every minimum."};

    /** Notice 30 and 0.6.29: each accepted offer sets independent working minimums in either direction. */
    private static final String[] ACCEPTED_AXES = {
            "With Autopilot on, your newest confirmed personal acceptance sets each readable active minimum up or "
                    + "down. Tap Auto for its working minimums.",
            "With Learn on, the dashed green triangle covers the higher saved or learned value on every active axis. Readable short "
                    + "trips can teach new highs.",
            "Saved minimums and learned bests stay separate. The bar still moves working minimums together; unread "
                    + "and disabled measures stay as they are."};

    /** Notice 31 and 0.6.31: a quarter of each Autopilot Area score is total pay against the latest acceptance's. */
    private static final String[] TOTAL_PAY = {
            "With Autopilot on, a quarter of each Area score is now an offer's total pay against your latest "
                    + "acceptance's.",
            "So a bigger offer a little under that acceptance's rates can pass, and a smaller one at its rates can be "
                    + "declined.",
            "The chart's pay line now shows that acceptance's total pay at the bar."};

    /** Notice 32 and 0.6.32: Autopilot's bar can come down to 10% of its working minimums, not only to 50%. */
    private static final String[] LOW_BAR = {
            "Autopilot's bar can now come down to 10% of its working minimums instead of stopping at 50%, so a slow "
                    + "dash doesn't decline nearly everything.",
            "With pay first it keeps about one offer in five coming. Offers below your saved or learned minimums "
                    + "are left to you, never auto-accepted.",
            "An offer you accept still sets its working minimums and holds the bar there for the 24 offers after "
                    + "it."};

    /**
     * Notice 33 and 0.6.33: split screen is gone, the divider's moves with it; the tab over Dasher comes back here, and
     * a touch held on it pauses or resumes.
     */
    private static final String[] NO_SPLIT = {
            "Split screen is gone: the app no longer splits the screen with Dasher or moves its divider for a map.",
            "To come back here from Dasher, tap the tab on the screen's edge.",
            "To pause or resume from Dasher, touch and hold the tab. Tapping the mascot here still does it too."};

    /**
     * Notice 34 and 0.6.34: one Share anonymous diagnostics switch for every diagnostic, off for everyone until turned
     * on; and the release's other change, the same tab on this screen, opening Dasher.
     */
    private static final String[] ONE_SWITCH = {
            "Share anonymous diagnostics is now one switch for the summary after each dash, masked diagnostics with "
                    + "feedback you send and the offer timing study.",
            "It covers more than each earlier choice did, so it is off for everyone until you turn it on."};
    private static final String HOME_TAB = "To go to Dasher, tap the tab on this screen's edge: the same tab as over "
            + "Dasher, in the same spot, with Dasher's icon. Moving one moves both.";

    /**
     * Notice 35 and 0.6.35: paused, the app reads and scores each offer on Dasher's screen and taps nothing (it read
     * nothing of the screen before); the Accessibility switch is the full stop.
     */
    private static final String[] PAUSED_SCORES = {
            "Paused, the app now still reads each offer on Dasher's screen and shows its score beside the tab, "
                    + "outlined when it would decline, but taps nothing.",
            "Offers read while paused don't teach learning or move Autopilot. To stop all reading, turn the app off in "
                    + "Android's Accessibility settings."};
    /** 0.6.35's other change: Settings' Decline after 10 seconds. */
    private static final String[] DECLINE_WAIT = {
            "New in Settings: Decline after 10 seconds waits that long before declining an offer on Dasher's screen; a "
                    + "touch in that time keeps it yours.",
            "Offers that come while you're in another app are still declined at once."};
    /** Notice 36's lines, also 0.6.37's card: an offer you decline yourself raises Autopilot's bar just above it. */
    private static final String[] DECLINE_RAISES = {
            "When you decline an offer yourself, Autopilot now raises its bar to just above that offer, so offers no "
                    + "better are declined, and holds it there for your next 24 offers.",
            "It never lowers the bar. Your next accept replaces it and sets Autopilot's minimums, as before."};

    /**
     * 0.6.40 (the owner, 23 October 2026, of a 32% offer accepted at a 25% bar: "the app should be declarative and
     * therefore naturally self healing: the 32% accepted offer within 11 orders from most recent should be setting the
     * auto bar"): notice 37's box and 0.6.40's card.
     */
    private static final String[] BAR_FOLLOWS = {
            "When you accept an offer yourself, Autopilot's bar now moves to that offer's own score and holds there "
                    + "for your next 24 offers, so the offer keeps the score it showed.",
            "The chart's purple bar line now follows the bar offer by offer, with a word where it moved (accepted, "
                    + "hold over, 1 in 5 pass…)."};

    /** Notice 38 and 0.6.44: the current bar and working minimums reconcile from confirmed retained history. */
    private static final String[] HISTORY_REPAIRS = {
            "Autopilot now checks your retained history to correct its bar and working minimums from your latest "
                    + "confirmed acceptance, including one missed before this update. You do not need to accept again.",
            "For the original 24-offer hold, the bar stays at that offer's recorded score unless a newer offer you "
                    + "decline holds it higher. Passing or timing out does not count as accepting.",
            "Clear history and changes to your goal or rules prevent earlier offers from restoring old adjustments."};

    private static final String SKYLINE_BACK =
            "The chart's buildings and trees are back: each building is the offer's pay, its tree the score, with a "
                    + "pay line and the 100% line.";

    static {
        // What changed in the notice since the one before it. Two or three short lines, plain words. Notice 14 was
        // first published with 0.5.0; its reader last accepted notice 13. Notice 15 comes with 0.5.1.
        // Notice 13 and earlier texts called the repository older versions filed reports in "private"; it is public
        // (the owner's decision, 6 October 2026), and the first line corrects that for everyone who read them.
        notice(14,
                "Feedback needs no account and GitHub is gone. Reports older versions sent went to the project's "
                        + "public GitHub repository, not a private one.",
                "Optional Autopilot moves your cutoff up or down and may pass offers below your minimums to you. "
                        + "Dasher's last acceptance rate is kept, used 7 days at most.",
                "Mid-dash your unlocked screen won't time out, and Peek can check an offer that came while locked. "
                        + "Dash diagnostics are opt-in. The Terms name Ohio law.");
        notice(15,
                "Autopilot now raises your minimums after offers have paid above them for a while: at most 10% at a "
                        + "time, with Undo.",
                "Higher minimums can mean more declines. \"Let my minimums grow\" in Autopilot's details turns it "
                        + "off.",
                "Autopilot keeps a note of its last growth: when, how much, and your minimums and bar before and "
                        + "after.");
        // What is new in this version, shown once after the update. Two or three short lines, plain words. Keyed by
        // the versionName that ships (BundledNotesTest requires the current versionName's entry). What the code does,
        // never an outcome no phone has shown yet.
        notice(16,
                "An optional offer timing study records estimates before outcomes and keeps numeric observations "
                        + "for up to 24 hours. It changes no driving controls.",
                "Its checked draft in Settings enables nothing until you tap Save choice. Existing opt-outs "
                        + "and automatic-sharing choices stay unchanged.",
                "Uncheck and save to discard study data and remove it from unsent reports. Preview before sharing.");
        notice(17,
                "Area mode and acceptance learning are separate, initially off choices. Strict remains the default; "
                        + "Autopilot keeps its own bar and controls.",
                "Learning uses new confirmed manual standalone acceptances. Reset clears active bests and adoption "
                        + "Undo; adopted saved minimums stay.",
                "Clear history removes active learning and earlier decision snapshots. Reset alone keeps those "
                        + "snapshots.",
                "Automatic acceptance stays strict. The optional timing study still needs its own saved choice; "
                        + "this notice enables neither learning nor sharing.");
        notice(18,
                "Learning is on by default: an accept of yours that beats your best pay, pay per mile or pay per hour "
                        + "raises the learned minimums.",
                "Offers must meet the learned minimums too, which can mean more declines. Your own minimums stay as "
                        + "you set them.",
                "The homepage says what rose, with Adopt to make them yours; the Learn button on the radar turns "
                        + "learning off.");
        // 0.6.2 (the owner, 12 October 2026): Autopilot on by default. A reader of notice 18 sees no What's-new card
        // with this notice, so its last line names the offer clock too.
        notice(19,
                "Autopilot is on by default: this update turns it on once, with the goal you chose before or else "
                        + "70% acceptance rate. Its chip on the homepage turns it off.",
                "It moves your cutoff between 50% and 150% of your minimums: raised, it declines offers that meet "
                        + "them; lowered, offers below them are yours to decide.",
                "It also raises your minimums after offers have paid above them for a while, at most 10% at a time, "
                        + "with Undo.",
                "New over the skyline: your offers by time of day, as a percent of your minimums now. Tap it for "
                        + "what it means.");
        // 0.6.3 (the owner, 12 October 2026: "i want to keep track of if anyone besides me downloads the app"): the
        // anonymous daily count, on by default. A reader of notice 19 sees no What's-new card with this notice, so its
        // last line names 0.6.3's homepage and split changes too.
        notice(20,
                "Once a day the app sends one anonymous count, so the developer can see how many people use it: its "
                        + "version and whether this install was counted before.",
                "Nothing about your offers, phone or account goes with it; the service keeps daily totals for 400 "
                        + "days. Settings → Send an anonymous daily count turns it off.",
                "Also new: Strict or Area is a chip beside Autopilot's, and the latest offer is a short label.");
        // 0.6.10 (the owner, 13 October 2026, of the #DeclineNow study: "yeah I want all its recommendations"): the
        // store skip list and the driver's cost per mile, both changing what gets declined, so one notice for both.
        notice(21,
                "New: a skip list. \"Skip <store> from now on\" on an offer's details declines its offers, whatever "
                        + "they pay. Settings → Skipped stores removes one.",
                "An offer from two stores is declined if either is on the list; an offer whose store can't be read is "
                        + "judged by your rules as before.",
                "Also new, off unless you set it: your own cost per mile for gas and wear, in Autopilot's details. "
                        + "Autopilot then weighs pay after that cost.");
        notice(22,
                "When you accept an offer yourself above Autopilot's bar, the bar rises to that score for the rest of "
                        + "the dash, even past what your acceptance goal allows.",
                "It starts over at your next dash or when you change your goal or minimums.");
        // 0.6.12 (the owner, 13 October 2026: "swap overall payout for pay per stop"): the pay minimum is per stop. Its
        // rule C counting (each stop but the pickup) was superseded by 0.6.14, so its lines no longer describe it.
        notice(23,
                "Minimum pay is now pay per stop, so an offer with more stops must pay more; your number didn't "
                        + "change.",
                "Learning keeps your best pay per stop.");
        // 0.6.14 (the owner, 14 October 2026: "i don't want the pay per stop to not count the pickup"): every stop
        // counts, the pickup included; the saved number is unchanged ("it doesn't need to do any halving").
        notice(24, PICKUP_COUNTED);
        // 0.6.17 (the owner chose "Say it plainly", 14 October 2026): the account point says DoorDash's terms ban
        // automated tools that read or collect data from its apps, and that this is one, where it said "may break".
        notice(25, TERMS_PLAIN);
        // 0.6.18 (the owner chose "Earnings first", 14 October 2026): pay first is the default goal, a 70% goal moves
        // to it once, and the best hand-accepted score of the last 7 days holds Autopilot's bar across dashes; and
        // (option A, 19:36 UTC) only Dasher's usual decline question is confirmed, any other pauses auto-decline.
        notice(26, EARNINGS_FIRST);
        // 0.6.19 (the owner, 14 October 2026: "it dropped the auto score below my recent high again on 6.18"): turning
        // Autopilot off and on no longer restarts the accepted floor, and the accepts it counts are kept 7 days.
        notice(27, FLOOR_HOLDS);
        // 0.6.21 (the owner, 15 October 2026: "We may have to do it by like two dozen orders", "mins should grow as we
        // accept offers with higher mins when adaptive / learned mins is on. autopilot is the buffer", "whenever one
        // half has nav open make it 70% height"). Notice 15's growth (0.5.1) is retired by it.
        notice(28, HOLD_GROWTH);
        // 0.6.27 (the owner, 17 October 2026: "it should be on area score mode by default").
        notice(29, AREA_BY_DEFAULT);
        notice(30, ACCEPTED_AXES);
        // 0.6.31 (the owner, 22 October 2026: "we must factor in overall pay", and "we had some issue before with
        // overall pay compounding weird with pay per stop"): total against total, never pay per stop times stops.
        notice(31, TOTAL_PAY);
        // 0.6.32 (the owner, 22 October 2026: "i think auto needs to be able to go below 50%, like maybe even 10%?").
        notice(32, LOW_BAR);
        // 0.6.33 (the owner, 22 October 2026: "i say let's get rid of split screen mode. we haven't been able to get the
        // auto resizing to work and it's so buggy. instead can we have an easy way to swap back to the offerfilter
        // app?"). Notices 20, 22 and 28 no longer say what split screen did.
        notice(33, NO_SPLIT);
        // 0.6.34 (the owner, 22 October 2026: "we should combine all diagnostics opt in into one").
        notice(34, ONE_SWITCH);
        // 0.6.35 (the owner, 22 October 2026: "we still show what we would recommend and it's score even if the user
        // toggles off actual decline"), reversing his "Read nothing" of 6 October.
        notice(35, PAUSED_SCORES);
        // 0.6.37 (the owner, 23 October 2026: "if i decline an offer then autopilot should raise my mins to its").
        notice(36, DECLINE_RAISES);
        // 0.6.40 (the owner, 23 October 2026: "the app should be declarative and therefore naturally self healing").
        notice(37, BAR_FOLLOWS);
        notice(38, HISTORY_REPAIRS);
        // 0.6.84 (the owner, 16 December 2026: "it just sent the message to the wrong person"; "continue to automate
        // the dash app process by clicking onto the gps nav ... the dash process automation part should be toggle
        // able in settings").
        notice(55, RECIPIENT_CHECKED, AUTOMATE_DASH_STEPS);
        // 0.6.87 (the owner, 17 December 2026: "let's just go ahead and assume some default messages will be sent if
        // auto steps is toggled on. so it should be gps aware").
        notice(56, DASH_STEPS_END_TO_END);
        // 0.6.88 (the owner, 17 December 2026: "it skipped acknowledge message and went straight to gps"; "it's also
        // struggling with multi stop dashes").
        notice(57, DASH_STEPS_FIXED, DASH_STEPS_STACKED);
        // 0.7.13 (the owner, 21 December 2026: "yes it sounds like we need to do all the phases").
        notice(60, "With Share anonymous diagnostics on, each dash summary also lists Automate dash steps' latest "
                + "decisions, so a missed message can be traced: the kind of screen, yes-or-no facts such as at the "
                + "store or parked, times, your distance from the store to the nearest 10 meters and your speed. Never "
                + "a name, a store, a message or your location.");
        // 0.7.1 (the owner, 19 December 2026: "it missed the acknowledgement and omw messages so far this dash").
        notice(59, "With Automate dash steps on, the hello after an accept and \"On my way\" after a pickup can now "
                + "go while Dasher's directions are up, but only while your phone's GPS shows you parked, within 75 "
                + "seconds of the accept or 90 seconds of the pickup: the app leaves the directions, sends, and opens "
                + "them again. Never while you are moving; your touch stops it.");
        // 0.6.96 (the owner, 18 December 2026: "make reports not require dash ends").
        notice(58, "With Share anonymous diagnostics on, the dash so far is also sent about a minute after Automate "
                + "dash steps or a customer message step acts, at most every 10 minutes and 40 times a day, while you "
                + "keep dashing; the summary at the dash's end covers the rest. Same masked content as before, with the "
                + "masked log lines around every dash step, not only one that went wrong.");
        // 0.6.81: optional GPS awareness relative to pickup store and customer drop-off for customer delivery messages.
        notice(54,
                "Optional Customer delivery messages (off by default) can now use precise GPS in memory to track "
                        + "where you are relative to the pickup store and customer drop-off, stopping premature "
                        + "drop-off prompts before you leave the store.",
                "While that switch is on during a delivery, prompts show your live distance or GPS status, and "
                        + "delivery addresses may be looked up through Android's geocoder to measure distance "
                        + "(nothing is saved or logged).");
        // 0.6.71: optional, zero-LLM customer delivery lifecycle messages (off by default, per-send approval).
        notice(53, "Settings now has an optional Customer delivery messages switch (off by default). Turned on, it "
                + "suggests customized greeting, store-wait, on-the-way and drop-off messages using the customer's "
                + "first name, food emojis and delivery cues, with no AI/LLM; nothing is sent until you tap Send.");
        // 0.6.68 (the owner, 25 November 2026: "that derivative score is the score we want to display and make
        // decisions on").
        notice(52, BEST_ACCEPT, ACCEPTS_RAISE);
        // 0.6.67 (the owner, 22 November 2026, after an 81% accept: "I don't know what the 35% bar rating means").
        notice(51, "An offer you accept below your minimums sets the bar to its score, which can raise it after an "
                + "earlier, lower accept. Your acceptance-rate goal can still hold the bar lower, and the app now says "
                + "when it does.");
        // 0.6.64 (the owner, 20 November 2026: "an accept of a lower score doesn't change your mins but instead lowers
        // the score bar").
        notice(50, "An offer you accept that beats your minimums raises each one it beat to what it paid. One below "
                + "them leaves your minimums and lowers the bar to its score instead.");
        // 0.6.63 (the owner, 20 November 2026: diagnostics "should be more automatic and more robust").
        notice(49, "An offer you accept now moves all your minimums together, so it scores exactly 100%; a short or "
                + "long trip can't throw one measure off. Each accept's history line says whether it set them.");
        // 0.6.62 (the owner, 20 November 2026: "okay what's the clean model?").
        notice(48, "One set of minimums: an offer you accept sets them, up or down, with Undo. Autopilot's bar never "
                + "goes above them, and scores show the share of what an offer needs, so 100% passes.");
        // 0.6.61 (the owner, 20 November 2026: "remove the manual adoption step").
        notice(47, "When an offer you accept raises your learned minimums, they now become your minimums at once, "
                + "add-ons included. No Adopt step; Undo last raise is in Learned minimums.");
        // 0.6.60 (the owner, 20 November 2026: Autopilot "weighs rating tier wiggle room").
        notice(46, "Autopilot can aim for Platinum: it reads the numbers on Dasher's Ratings page and keeps the "
                + "acceptance rate your other ratings need, plus 2.");
        // 0.6.59 (the owner, 20 November 2026, of an accept made while paused: it "should have set the min").
        notice(45, "An offer you accept while auto-decline is paused now sets your minimums too, for learning and "
                + "Autopilot. Pausing only stops taps.");
        // 0.6.58 (the owner, 20 November 2026: "the data parsing ... needs to happen on view render").
        notice(44, "Each offer in your history now keeps the masked text that was read of it, and its figures are "
                + "worked out from that text whenever you look, so a better reading fixes past offers too.");
        // 0.6.57 (the owner, 20 November 2026: "when I accept an order it should raise my mins to that if I have no mins set").
        notice(43, "With Learn on and no minimums set, Offer Filter now reads offers (tapping nothing), and the first "
                + "offer you accept sets your minimums.");
        // 0.6.56 (the owner, 19 November 2026: "i want all diagnostics to be automatic and consolidated").
        notice(42, "With Share anonymous diagnostics on, a summary now also goes soon after an offer whose pay wasn't "
                + "read, so the problem can be fixed without you sending anything.");
        // 0.6.54 (the owner, 19 November 2026: "Also reset minimums").
        notice(41, "Clear history now also sets your minimums back to the typical $2.00 a stop, $1.00 a mile and $15 an "
                + "hour.");
        // 0.6.52 (the owner, 19 November 2026: "I want it to be data driven and declarative, not event driven").
        notice(40, "An add-on's line in your history now keeps your route before it and the whole route after it, and "
                + "its score is worked out from them.");
        notice(39, "Time-aware scoring is an optional switch in How offers are judged; it starts off.",
                "It uses recent offers on this phone to adjust scores for the local time of day, with normal "
                        + "scoring until enough history exists. The adjustment is kept with each decision.",
                "Changes apply between offers. Add-ons and automatic acceptance keep their existing checks.");
        release("0.5.0",
                "New Autopilot (the Auto button) adjusts how much of your minimums an offer must pay, toward a goal "
                        + "you pick: acceptance rate 70%, 50%, or pay first.",
                "Peek now taps Dasher's own notification when an offer won't show and checks an offer that came "
                        + "while locked; mid-dash your unlocked screen won't time out.",
                "Lighter on Dasher: recognized maps are skipped and screens with no offer are read less often. "
                        + "Feedback needs no account: Settings → Send anonymous feedback.");
        release("0.5.1",
                "Your minimums grow: when Autopilot's bar stays at 103% or more for 30 offers over 2 days, that gain "
                        + "moves into your minimums, at most 10% at a time.",
                "A note says what grew and why, with Undo. All the minimums you set grow together; max stops "
                        + "never changes.",
                "Autopilot can still lower its bar to protect your acceptance rate. Turn growth off in Autopilot's "
                        + "details.");
        release("0.5.2",
                "An offer that rings while Dasher is on screen but never shows now gets Dasher's own notification "
                        + "tapped once after 5 s, in split screen too.",
                "The app's own Decline tap, reported late by a busy phone, no longer counts as your touch. A split "
                        + "left unmade no longer holds back Peek.",
                "Offers are read sooner after their notification, Dasher's question is tapped as soon as it shows "
                        + "in split screen, and directions keep talking.");
        release("0.5.3",
                "Directions work during a delivery: DoorDash's re-post of the order you are delivering no longer "
                        + "pulls Dasher back over your map.",
                "The split button now splits the screen in one tap, Dasher beside this app; recent apps open only "
                        + "if your phone doesn't split for it.");
        release("0.5.4",
                "Dasher opens as its own icon opens it: its navigation comes back as it was, never hidden under "
                        + "\"Searching for offers\".",
                "That covers the split button, Peek and taps on this app's cards.");
        release("0.5.5",
                "One homepage at every window size: the radar and the offer map stand together, and everything "
                        + "resizes gradually as you drag the divider.",
                "The latest offer's verdict is always at the top, with why and how long ago; tap it for the "
                        + "ticket.");
        release("0.5.6",
                "Navigate can find installed Google Maps and Waze on recent Android versions before using the "
                        + "browser fallback.",
                "Anonymous feedback now goes to the replacement feedback service. No account is needed.");
        release("0.5.7",
                "Diagnostic logs mask more combined street and route labels, and unquoted delivery instructions.",
                "Pay, miles, minutes and stop counts stay available for troubleshooting. Review diagnostics before sharing.");
        release("0.5.8",
                "Diagnostics drop malformed account-screen prefixes and mask more delivery-instruction continuations.",
                "Unclear instruction boundaries may hide extra text. Review diagnostics before sharing.");
        release("0.5.10",
                "Update checks now recheck cancellation when a download finishes.",
                "A download that finishes after its time limit is rejected.");
        release("0.5.11",
                "Short windows show pay, miles and trip time first. The outer comparison triangle stays steady "
                        + "while your minimums and Autopilot bar stay the same.",
                "Peek needs a confirmed full-screen view before returning to a map. Report Offer keeps Send in "
                        + "reach as its disclosure scrolls.",
                "The optional offer timing study needs its own saved choice. Turning it off and saving removes "
                        + "study data from unsent reports; preview before sharing.");
        release("0.6.0",
                "Settings → Mode: Strict or Area; separate Learned control. Area permits compensation; max stops "
                        + "stays hard and add-ons stay strict.",
                "Learning uses confirmed manual acceptances. Inspect bests, adopt, undo adoption or reset. "
                        + "Teal shows learned bests; purple shows Autopilot's adjustment.",
                "Learning starts empty. Autopilot, its growth Undo and 0.5.11 repairs remain. Permitted by the "
                        + "filter means left for you to decide, not accepted.");
        release("0.6.1",
                "A new high you accept raises the learned minimums, with Adopt on the homepage; your own stay as you "
                        + "set them. Accepts on a new dash's first pickup count again.",
                "Moving a knob leaves the offer on screen to you. An offer you take back from a decline before its "
                        + "confirmation teaches when you accept it.",
                "Learning is on by default: the radar's Learn button, long press for what it learned. Autopilot is "
                        + "the chip at the top. Split mid-delivery opens recent apps.");
        release("0.6.2",
                "Autopilot is on by default: this update turns it on once, with the goal you chose before or else "
                        + "70% acceptance rate. Its chip at the top turns it off.",
                "Offers by time of day, over the skyline: each bar is the middle score of your offers in those three "
                        + "hours, as a percent of your minimums now.",
                "Tap it for what it means. It is history, not a promise.");
        release("0.6.3",
                "The latest offer is a label now: its badge, pay, age and trip. A small split window keeps the radar, "
                        + "skyline, offer map and counts.",
                "Split opens Dasher full screen first, then puts this app beside it. Strict or Area is a chip beside "
                        + "Autopilot's; Settings has no Mode row.",
                "A take-back from a peek's decline teaches, the green or amber tab shows beside this app too, and a "
                        + "daily anonymous count has a Settings switch.");
        release("0.6.4",
                "Split works again: this app opens a small pane beside the screen, which opens Dasher in its half. "
                        + "Where a phone won't split, recent apps open at once.",
                "If Android stops this app reading Dasher mid-dash, one notification says so; notification access "
                        + "reconnects itself when it stays down.");
        release("0.6.5",
                "In Earn by Time, when Dasher says another decline would end your dash, the offer is left to you and "
                        + "auto-decline pauses until you resume it.",
                "It pauses too if Dasher ends the dash right after a decline.");
        release("0.6.6",
                "A calmer homepage that says each thing once: one bar per offer, in % of your minimums, coloured by "
                        + "what happened, with the dash's counts under it.",
                "Each minimum stands at its knob, the mode sits in the radar's middle, Autopilot shows a small meter, "
                        + "and the map names the best area.");
        release("0.6.7",
                "Split is back to how 0.6.2 did it: one tap opens Dasher beside this app straight away, with no small "
                        + "pane in between.",
                "If the screen doesn't split, recent apps open so you can pick Dasher's card.");
        release("0.6.8",
                "The homepage now looks like the mockup: the radar and the chart side by side over a wide map, the "
                        + "buttons beside the latest offer.",
                "The latest offer's pay is bigger, your acceptance rate shows as a bar even with Autopilot off, and "
                        + "each minimum sits by its knob.");
        release("0.6.9",
                "When an offer comes from the same store as one declined in the last half hour, both tickets say so, "
                        + "with how much later and for how much.",
                "Each minimum's value now stays readable over the offer's outline, and the chart says which end is latest.");
        release("0.6.10",
                "Skip a store: on an offer's details, \"Skip <store> from now on\" declines its offers from then on. "
                        + "Settings → Skipped stores lists them.",
                "Your own cost per mile, off unless you set it in Autopilot's details, lets Autopilot weigh pay after "
                        + "gas and wear.");
        release("0.6.11",
                "Autopilot follows your accepts: accept an offer above its bar and the bar rises to that score for the "
                        + "rest of the dash.",
                "In split screen, the navigating app gets more room during a delivery.",
                "The acceptance meter stays on one line at every width.");
        release("0.6.12",
                "Minimum pay is now pay per stop, so an offer with more stops must pay more; your number didn't "
                        + "change.",
                "Learning keeps your best pay per stop.",
                "Fewer empty gaps on the homepage, and the time-of-day chart comes back after each new offer.",
                "No second card of ours beside Dasher's own offer notification: Dasher rings for offers itself.");
        release("0.6.13",
                "A customer's name shown alone on a pickup screen is now masked in reports.");
        release("0.6.14", PICKUP_COUNTED[0], PICKUP_COUNTED[1], PICKUP_COUNTED[2], PICKUP_COUNTED[3],
                SKYLINE_BACK);
        release("0.6.15", "Downloads from the website are now counted at the download link itself, so a long press or a "
                + "shared link counts too. Privacy says how.");
        release("0.6.16", "The homepage's pictures are the website's 3D art now: the mascot, the sun, moon and clouds, "
                + "the chart's buildings and trees, and the road's houses and car.");
        release("0.6.17", TERMS_PLAIN[0], TERMS_PLAIN[1]);
        release("0.6.18", EARNINGS_FIRST);
        release("0.6.19", FLOOR_HOLDS);
        release("0.6.20",
                "Off a dash, Autopilot's bar now moves at once instead of waiting for Dasher, so after an update it no "
                        + "longer sits below your best accept.",
                "The notice is a short summary now, the details left to Terms and Privacy, and its diagnostics switch "
                        + "shows your choice.");
        release("0.6.21", HOLD_GROWTH[0], HOLD_GROWTH[1], MAP_SEVENTY,
                "Beside the tab over Dasher, each offer's score shows at a glance: ✕ 52% while it's declined, for "
                        + DasherOverlay.SCORE_STAYS_MS / 1000 + " seconds after.",
                "The offer map's grid reaches its edges and fades out, with no outline.");
        release("0.6.22", "Drag the offer map and it follows your finger, then springs back into place when you let go.");
        // 0.6.23 (the owner, 15 October 2026, with every update held beside Dasher's Dash button: "in app won't update
        // even though no ongoing dash").
        release("0.6.23", "Updates install when you're not dashing, even with Dasher's home screen in the other half.");
        // 0.6.24 (the owner, 15 October 2026: "since I have learn on shouldn't a 109% offer raise my mins, not just
        // autopilot?"; his 4:56 AM accept, right after two of the app's declines, was never counted).
        release("0.6.24", "An offer you accept yourself right after the app declines others now counts as accepted, and "
                + "raises your learned minimums when it beats your best.");
        // 0.6.25 (the owner, 16 October 2026, with Samsung's "App was denied access" over Accessibility: "we need to
        // streamline this process and make it user friendly").
        release("0.6.25", "Setup now opens each of Android's screens for you in turn and says what to tap there, Allow "
                + "restricted settings included.");
        // 0.6.26 (the owner, 16 October 2026: "shouldn't have this limbo screen. if the app is unable to work for
        // permissions or whathaveyou then we shepherd the user directly to resolution. all ui on screen needs to be
        // justified by what is currently functional").
        release("0.6.26", "Setup now goes one step at a time on a page of its own, and the home screen shows each part "
                + "only once it works.");
        // 0.6.27 (the owner, 17 October 2026: "it should be on area score mode by default").
        release("0.6.27", AREA_BY_DEFAULT);
        // 0.6.28 (the owner's two reports of 16 October 2026: "was +1 didnt read it", of Dasher's add-on card, and a
        // "+$3" offer it "didnt read" through several showings, a lifetime "N orders completed" drawn under it).
        release("0.6.28", "Offers with a +$ amount are read again when Dasher shows \"orders completed\" under "
                + "them: if even pay plus the +$ misses your minimums, they're declined.",
                "Dasher's add-on card, such as +$9.40 for +1 stop and +7 min, is read as an add-on to your route; one "
                + "paying too little for its minutes is declined.");
        release("0.6.29", ACCEPTED_AXES);
        // 0.6.30 (the owner's reports of 20 October 2026, "seems like the app isn't reading them", and his choice of
        // 21 October that Dasher's total already includes its +$ amount).
        release("0.6.30", "On busy offers with a +$ amount, Dasher's total is now read as the whole pay, the +$ "
                + "included, so they're judged like any other offer.",
                "Reports and your history now keep a full-screen offer's own lines; nothing of Dasher's screen below "
                + "the offer is kept.");
        // 0.6.31 (the owner, 22 October 2026: "we must factor in overall pay").
        release("0.6.31", TOTAL_PAY);
        // 0.6.32 (the owner, 22 October 2026: "i think auto needs to be able to go below 50%, like maybe even 10%?").
        release("0.6.32", LOW_BAR);
        // 0.6.33 (the owner, 22 October 2026: "i say let's get rid of split screen mode").
        release("0.6.33", NO_SPLIT);
        // 0.6.34 (the owner, 22 October 2026: "we should combine all diagnostics opt in into one", and of the tab,
        // "door dash swap button should be same as offer filter swap button on its screen").
        release("0.6.34", ONE_SWITCH[0], ONE_SWITCH[1], HOME_TAB);
        // 0.6.35 (the owner, 22 October 2026: the score while paused, and "we could also make auto decline timing
        // configurable like immediate vs 10s").
        release("0.6.35", PAUSED_SCORES[0], PAUSED_SCORES[1], DECLINE_WAIT[0], DECLINE_WAIT[1]);
        // 0.6.36 (the owner, 22 October 2026, of his $8.30 at 6:17 PM: "why did the higher. offer here not bump up the
        // purple?", then "yes I accepted it").
        release("0.6.36", "An offer you accept yourself now counts even when Dasher showed another screen for a while "
                + "after its wait for offers, as long as no other offer came in between.",
                "Counted, it sets Autopilot's minimums and can raise your learned ones, like your other accepts.",
                "Reports now also mask a customer's name written in lower case after Deliver to.");
        // 0.6.37 (the owner, 23 October 2026: "if i decline an offer then autopilot should raise my mins to its").
        release("0.6.37", DECLINE_RAISES);
        // 0.6.38 (the owner, 23 October 2026: "right beside the mascot logo in the place the offer value is now we need
        // OfferFilter.org printed").
        release("0.6.38", "OfferFilter.org now shows beside the mascot, where the latest offer's pay was.",
                "The latest offer moved to the line under it: its badge, pay, trip and how long ago.");
        // 0.6.39 (the owner's report of 23 October 2026, "bug, misread": an offer that came at 7:36 AM with a system
        // screen in front showed "Pay unknown", Offer Filter in front again 3.5 s later).
        release("0.6.39", "An offer that came while the notification shade or another system screen was open showed "
                + "\"Pay unknown\". Peek now reads it once you're back in an app, within 10 seconds of the offer.");
        // 0.6.40 (the owner, 23 October 2026, of a 32% offer accepted at a 25% bar: "the 32% accepted offer within 11
        // orders from most recent should be setting the auto bar", and "we should track it's level rather than it be
        // static across the bar").
        release("0.6.40", BAR_FOLLOWS);
        // 0.6.43: 0.6.40's change whole again. Play Protect blocked 0.6.40, 0.6.41 (its accept half) and 0.6.42 (0.6.39's
        // code under a new number) alike, so no code of 0.6.40's was the cause.
        release("0.6.43", BAR_FOLLOWS);
        release("0.6.46", "Time-aware scoring is in How offers are judged. It starts off.",
                "When on, the same offer scores higher during typically weaker hours and lower during stronger "
                        + "hours. It uses the history already on this phone; normal scoring applies when that "
                        + "history has fewer than the required offers or days.",
                "Open an offer's details to see its time adjustment and score before that adjustment.");
        release("0.6.47",
                "Time-aware scoring shows the comparison from your saved offers and the current local time, "
                        + "without waiting for another offer or for screen reading to connect.",
                "Its history counts explain when normal scoring applies. The same history, rules and time "
                        + "interval give the same comparison after reopening or restarting.",
                "Autopilot shows the bar actually in use and its eligible-history count. A time adjustment "
                        + "still changes only between offers.");
        // 0.6.68 (the owner, 25 November 2026: "we should track highest mins area score of an offer").
        release("0.6.68", BEST_ACCEPT, ACCEPTS_RAISE, "Auto-accept, if you turn it on, takes every offer that passes "
                + "Autopilot's bar. The chart's Mins line shows where your minimums stand.");
        // 0.6.69 (the owner, 25 November 2026: "we should track pay per active hour average over a rolling window and
        // graph it's change over time over our tree graph").
        // 0.6.87 (the owner, 17 December 2026: "when i accept an order it should automatically send the acknowledgement
        // message and then get me into the gps navigation. when i arrive at the restaurant it should automatically exit
        // the gps and proceed through the 'arrived at restaurant' button and then send the arrived message").
        // 0.6.88 (the owner, 17 December 2026, after a dash on 0.6.87: "it skipped acknowledge message and went straight
        // to gps. ended gps before I arrived at restaurant. floating tab should say restaurant name when in gps view going
        // to restaurant ... i think I turned off the screen. can it work like that?"; "it's also struggling with multi
        // stop dashes").
        // 0.8.5 (the owner, 30 December 2026: "we need a way for Dashers to be able to submit feedback or get in touch").
        // 0.8.7 (the report of 31 December 2026, 01:51 UTC).
        // 0.8.8 (the owner's dash of 31 December 2026, 04:00 to 05:06 UTC).
        // 0.8.9 (the reports of 31 December 2026, 07:33 to 08:59 UTC).
        // 0.8.10 (the owner, 31 December 2026: "sending two messages goes through every step ... then goes back in").
        // 0.8.14 (the reports of 31 December 2026, 07:33 UTC, to 1 January 2027, 07:17 UTC).
        // 0.8.15 (the report of 1 January 2027, 07:26 UTC).
        // 0.8.17 (the report of 2 January 2027, 18:48 UTC).
        release("0.8.17", "\"On my way\" is no longer skipped when the app first took an order as picked up too early.");
        // 0.8.16 (the reports of 2 January 2027, 18:06 and 18:16 UTC).
        release("0.8.16", "Confirm pickup is tapped for you after a receipt photo that came after Seal bag's item check.",
                "The arrived message no longer waits when Dasher shows the order with only a Continue button.");
        release("0.8.15", "Directions that close right after a pickup open again after about 6 seconds instead of 20.");
        release("0.8.14", "Arrived at store no longer starts its wait over when you roll up and then stop.",
                "Directions that close right after a pickup open again after about 20 seconds, if you touch nothing.",
                "The hello goes to both customers of a new order even when its accept is counted late.",
                "The seal bag no longer waits for a message your touch stopped.");
        release("0.8.13", "Directions open again when Dasher sends you to another store first.");
        release("0.8.12", "The hello no longer waits for a chat button that is not there before it goes by Dasher's "
                + "Current dash.");
        release("0.8.11", "The seal bag steps now start before \"I'm at the store\" when Dasher's list of pickup steps is up, "
                + "instead of after a few seconds.", "The hello waits for a slow Current dash page instead of starting over.");
        release("0.8.10", "Messages to two customers in a row go from one chat to the next, without going back to the "
                + "delivery in between.", "The app leaves a chat in one step instead of two.");
        release("0.8.9", "The delivered message now goes when the next order is already under way.", "The hello to two "
                + "customers of one offer, and messages by way of Current dash, start again sooner when Dasher is slow.");
        release("0.8.8", "Automate dash steps now taps Arrived at store in a drive-through, where you never come to a "
                + "stop.", "The seal bag step starts sooner after your Start pickup.", "The delivered message now also goes after an order that ends with \"Confirm to complete delivery\".");
        release("0.8.7", "\"On my way\" and directions no longer stay away after a pickup of several orders when the "
                + "customer's address has something written like a name.");
        // 0.8.6 (the reports of 31 December 2026, 01:35 to 02:47 UTC).
        release("0.8.6", "Between two drop-offs of one delivery, the delivered message to the first customer now finds its "
                + "chat.");
        release("0.8.5", "You can now add your email to feedback if you'd like a reply: Settings, Feedback & help. Leave it "
                + "empty and feedback stays anonymous.");
        // 0.8.4 (the report of 30 December 2026, 23:29 UTC).
        release("0.8.4", "When you deliver several orders together, the delivered message to one customer now goes before "
                + "the drive to the next.");
        // 0.8.3 (the owner, 30 December 2026: "it should judge add on orders by the mileage and minutes they add to the
        // route").
        release("0.8.3", "Add-on orders are judged by the miles and minutes they add to your route. Pay per stop no "
                + "longer counts against them.");
        // 0.8.2 (the owner, 30 December 2026: "what about the not fixed yet?").
        release("0.8.2", "A message your touch stopped with its words already in the box is sent once you leave the phone "
                + "alone. \"On my way\" and directions no longer stay away right after a pickup, and more store addresses "
                + "are read, so more arrivals are noticed.");
        // 0.8.1 (the owner, 30 December 2026: "find any automated steps I ended up having to manually press anyway").
        release("0.8.1", "Directions open again by themselves if they close while you drive, and are left a little sooner "
                + "at the customer's.");
        // 0.8.0 (the report of 30 December 2026, 09:39 UTC).
        release("0.8.0", "\"On my way\" is never sent by itself while Dasher still shows the drive to the store.");
        // 0.7.99 (the reports of 30 December 2026, 08:06 to 09:29 UTC).
        release("0.7.99", "An order you accept while finishing a drop-off now gets its hello and directions.");
        // 0.7.98 (the reports of 30 December 2026, 01:09 to 02:11 UTC).
        release("0.7.98", "Three customer messages missed on a dash are fixed: at the store, on the way, and delivered.");
        // 0.7.97 (the owner, 30 December 2026: "it got panera bread store name wrong as like Pickup or something").
        release("0.7.97", "A pickup shelf or counter is no longer taken for the store's name.");
        // 0.7.96 (reports of 29 December 2026, 22:12 to 23:43 UTC, 0.7.95: what two slow steps wait for).
        release("0.7.96", "Reports now say why a delivered message waited and which page stopped Seal bag.");
        // 0.7.95 (the owner, 29 December 2026: "updates used to automatically prompt me. would love it if we could automate
        // update process somehow").
        release("0.7.95", "Updates install by themselves sooner after a dash. One that can't now shows a notification, and one tap installs it.");
        // 0.7.94 (the owner, 29 December 2026: "automatically plays or resumes this playlist in the official youtube app
        // whenever an audio listening device such as an aux cord are connected").
        release("0.7.94", "New in Settings, off unless you turn it on: Play the Audio Bible on connect. Plug in an aux cord "
                + "or connect Bluetooth and YouTube goes on where you last were in the NKJV Audio Bible playlist.");
        // 0.7.93 (report of 29 December 2026, 19:28 UTC: no thank-you after an order handed to the customer).
        release("0.7.93", "The delivered message now also goes when you hand the order to the customer.");
        // 0.7.92 (reports of 29 December 2026: thank-yous dropped when the next order came within seconds; 0.7.88's one
        // failed install kept the phone on 0.7.86).
        release("0.7.92", "The delivered message now goes even when the next order comes right away, and a failed update is tried once more by itself.");
        // 0.7.91 (reports of 29 December 2026: Seal bag sat after Verify items until the owner went on).
        release("0.7.91", "Seal bag no longer sits on the item check waiting for its next button.");
        // 0.7.90 (reports of 29 December 2026: three hellos held back by a false alarm; updates waiting for a tap).
        release("0.7.90", "Hellos go again after an order with several customers, and a failed update no longer stops the next one.");
        // 0.7.89 (reports of 28 December 2026: "on my way" missed on a two-customer order; 0.7.87 held for over an hour).
        release("0.7.89", "\"On my way\" now goes on orders with several customers, and updates install between orders again.");
        // 0.7.88 (reports of 28 December 2026: a shop order's arrived message never went; an arrival dropped after a touch).
        release("0.7.88", "\"I'm at the store\" now goes on shop orders, where Dasher's screens hide the name.");
        // 0.7.87 (reports of 28 December 2026: a shop order's arrived message waited 53 s for its shopper to stand still).
        release("0.7.87", "\"I'm at the store\" no longer waits for you to stand still once Dasher shows you arrived.");
        // 0.7.86 (reports of 28 December 2026: a missed "I'm at the store" and "on my way" whose cause was not recorded).
        release("0.7.86", "Reports now say why a store or on-my-way message was held back.");
        // 0.7.85 (reports of 28 December 2026: a 4.4 s read of Current dash used up the hello's 5 s).
        release("0.7.85", "The hello no longer gives up when the phone is slow to read Dasher's Current dash screen.");
        // 0.7.84 (the owner, 28 December 2026: "it sent an 'on my way' when gps showed i was already at the restaurant").
        release("0.7.84", "The hello no longer says you're on your way when GPS shows you're already at the store.");
        // 0.7.83 (the owner, 28 December 2026: "a 'this is your shopping score' drawer with an 'ok' button that can be automated").
        release("0.7.83", "On shop orders, the app now taps OK on Dasher's shopping score drawer.");
        // 0.7.82 (reports of 28 December 2026: two hellos missed in a dash that otherwise went by itself).
        release("0.7.82", "The hello now waits for Dasher's list of chats when it is slow to open.");
        // 0.7.81 (the owner, 28 December 2026: "why do we care what style someone writes their name in?").
        release("0.7.81", "Messages now go to customers however they write their name in the chat, as long as it is the right person.");
        // 0.7.80 (report of 27 December 2026: a single order took a second store after Confirm pickup).
        release("0.7.80", "After Confirm pickup on a single order, the app no longer thinks there is a second store, so on my way and later messages can go.");
        // 0.7.79 (reports of 27 December 2026: a stack's second store, and two drop-off messages Dasher's chat refused).
        release("0.7.79", "On stacked orders, the second store now has its own location, so its arrival and messages can run. Drop-off messages no longer stop at a refused chat tap.");
        // 0.7.78 (reports of 26 December 2026: the second hello of a stack, and Confirm pickup after the receipt photo).
        release("0.7.78", "On stacked orders, the second customer's hello no longer gets stuck in the chat list. Confirm pickup is tapped after a receipt photo taken last.");
        // 0.7.77 (reports of 26 December 2026: a failed message's own line was pushed out of the report).
        release("0.7.77", "Reports now keep the reason a message or step stopped.");
        // 0.7.76 (the owner, 26 December 2026: "yes it was the cog, and yes that's how the drop off messages should work").
        release("0.7.76", "The delivered message now goes through Dasher's cog to the customer's chat, after the drop-off.");
        // 0.7.75 (reports of 26 December 2026): 42 s without a look for Confirm pickup.
        release("0.7.75", "After the item check, the app keeps looking for Confirm pickup until it shows.");
        // 0.7.74 (reports of 26 December 2026): an arrived message 6 s after Confirm pickup.
        release("0.7.74", "No more \"I'm at the store\" once the pickup is confirmed.");
        // 0.7.73 (reports of 26 December 2026): the wait for a chat control that takes no tap.
        release("0.7.73", "The first hello skips one more wait, up to about 2 seconds.");
        // 0.7.72 (reports of 26 December 2026): 2.5 s spent on a chat control out of view.
        release("0.7.72", "The first hello after you accept goes out about 2 seconds sooner.");
        // 0.7.71 (reports of 26 December 2026): the arrived message was tried over Dasher's help.
        release("0.7.71", "Nothing is sent or tapped while you are in Dasher's help, and the first hello goes out sooner.");
        // 0.7.70 (the owner, 26 December 2026): off by default.
        release("0.7.70", "New: your own signature line under the drop-off message, in Settings, Message style & stages.");
        // 0.7.69 (the owner, 26 December 2026): one wording for handed over and left at the door.
        release("0.7.69", "The drop-off message is now a thank-you, whether you hand the order over or leave it.");
        // 0.7.68 (report of 26 December 2026): the drop-off message reached the chat and did not send.
        release("0.7.68", "Reports now say what held a message up right before Send.");
        // 0.7.67 (the owner, 26 December 2026): the app waited for a standstill at the customer's.
        release("0.7.67", "At the customer's, directions close sooner: as you roll up to the address.");
        // 0.7.66 (the owner, 26 December 2026): "I am skeptical it didn't show it"; the name was in small letters.
        release("0.7.66", "A customer's name written in small letters is read as a name, so their messages go.");
        // 0.7.65 (the owner, 25 December 2026): the promise about missing items went after the shop was done.
        release("0.7.65", "Shop orders: no \"I'll text if anything's out\" once you are shopping, and no \"still waiting\" then.");
        // 0.7.64: Back at the customer's made Dasher ask whether to leave the page (report of 25 December 2026).
        release("0.7.64", "At the customer's, Dasher's directions close without its \"leave this page?\" question.");
        // 0.7.63 (the owner, 25 December 2026: "missed drop off message which should happen post drop off").
        release("0.7.63", "A delivered message goes by itself after the drop-off. Dasher's note after Arrived at store is closed for you.");
        // 0.7.62 (the owner, 25 December 2026: "it should behave like all the others"; "seal bag by social contract").
        release("0.7.62", "Still waiting goes by itself after 5 minutes at the store. New, off by default: Seal bag by social contract answers Verify items for you.");
        // 0.7.61 (the owner, 25 December 2026: "if it can't confirm the name it shouldn't send the message").
        release("0.7.61", "No message is sent unless the chat shows the customer's name as Send is tapped.");
        // 0.7.60 (the owner, 25 December 2026: "the name was visible, app could have checked before sending").
        release("0.7.60", "A chat headed by another of your customers is never written in, however the name is shown.");
        // 0.7.59: two restaurants on one offer were mixed up on the owner's dash of 24 December 2026.
        release("0.7.59", "With two restaurants, each customer keeps their own, and Arrived at store waits for GPS at the second.");
        // 0.7.58 (the owner, 25 December 2026: "a you're welcome just missed").
        release("0.7.58", "A thank-you is answered as soon as Dasher is back in front.");
        // 0.7.57: the owner's phone was over an hour behind after a dash.
        release("0.7.57", "Updates are asked for as soon as a dash ends, and reports say where updates stand.");
        // 0.7.56 (the owner, 24 December 2026, asked about the second Confirm pickup: "probably").
        release("0.7.56", "After you finish Dasher's item check, Automate dash steps taps the Confirm pickup behind it.");
        // 0.7.55 (the owner, 24 December 2026: "it just sent merry Christmas twice to a customer").
        release("0.7.55", "A customer gets one holiday wish, and an add-on's customer is greeted only once.");
        // 0.7.54: the release build left out what 0.7.53 needs to install between orders.
        release("0.7.54", "Updates between orders now work: the last version could not tell when one was safe to install.");
        // 0.7.53 (the owner, Christmas Eve 2026: "even mid-dash"; "add some holiday intelligence").
        release("0.7.53", "Updates now install between orders during a dash, and messages wish customers a happy holiday "
                + "on the day.");
        // 0.7.52 (the owner, 24 December 2026: "just saw red card as store name").
        release("0.7.52", "Dasher's Red Card and Shop & deliver badges are no longer taken for the store's name.");
        // 0.7.51 (the owner, 24 December 2026: "use your best judgment. my fast guess is yes").
        release("0.7.51", "The Continue that Dasher shows right after the app's Confirm pickup is tapped for you too.");
        // 0.7.50 (the owner, 24 December 2026: "that tap is not consequential despite its shallow appearance").
        release("0.7.50", "On a single order, Confirm pickup is tapped for you once Dasher has your receipt photo. "
                + "Every step before it stays yours.");
        // 0.7.49 (0.7.48's Terms).
        release("0.7.49", "The Terms now say a single order's chat may be titled only \"Your Customer\".");
        // 0.7.48 (the owner, 24 December 2026: "did you notice any issues in the last dash?").
        release("0.7.48", "Messages go into a chat Dasher titles only \"Your Customer\", for a single order opened from "
                + "its own delivery screen. They waited there for a name that never came.");
        // 0.7.47 (the owner, 24 December 2026: "it sent message and then just sat at the chat screen").
        release("0.7.47", "After a message, the app leaves the chat even if a touch interrupted it on the way back.");
        // 0.7.46 (the owner, 24 December 2026: "how did that dash do?").
        release("0.7.46", "Dash reports are no longer filled up by the notifications of Dasher's directions.");
        // 0.7.45 (the owner, 24 December 2026: "can we implement a good "thank you" detector to send replies?").
        release("0.7.45", "A customer's thank-you gets a \"You're welcome!\" by itself, once each. Anything more in "
                + "their message is left to you. Its switch is in Message style & stages.");
        // 0.7.44 (the owner, 24 December 2026: "new edge case for you, dash just ended").
        release("0.7.44", "Two orders for one customer: the hello opens the right chat, and \"I'm here\" goes from "
                + "Dasher's list of orders to pick up.");
        // 0.7.43 (the owner, 23 December 2026: "It missed every single message, that dash").
        release("0.7.43", "Orders from two stores get their messages: the drive to a store no longer reads as being "
                + "there, and each customer gets the hello, \"I'm here\" and \"on my way\".");
        // 0.7.42 (the owner, 23 December 2026: "missed the chat button AGAIN").
        release("0.7.42", "When a delivery screen has no chat button that works, the message goes through Dasher's "
                + "Current dash instead of giving up.");
        // 0.7.41 (the owner, 23 December 2026: "the auto dash flow should recover robustly").
        release("0.7.41", "A message or step that fails is tried again by itself, up to six times, for as long as it is "
                + "still true, instead of being left after one try.");
        // 0.7.40 (the owner, 23 December 2026: "missed the chat button AGAIN"; "Are we not recording when it works and
        // when it doesn't?").
        release("0.7.40", "A chat that is still opening is no longer closed, two-customer screens no longer hide the "
                + "chat button, and reports show what worked beside what failed.");
        // 0.7.39 (the owner, 23 December 2026: "It just went directly to GPS after accepting an order").
        release("0.7.39", "Orders for two customers from one store now get their hello and \"I'm here\", and directions "
                + "close by themselves once you are parked at the customer's.");
        // 0.7.38 (the owner, 23 December 2026: "dash ended, most messages were not sent automatically").
        release("0.7.38", "The hello waits for Dasher's chat button to be ready, and is tried again if it was not. "
                + "\"On my way\" is no longer held back because you opened the chat at the store.");
        // 0.7.37 (the owner, 23 December 2026: "missed multiple things. I hit skip on one message because the thing was
        // in the way").
        release("0.7.37", "On two-customer orders, \"I'm here\" and the second customer's \"on my way\" can now go by "
                + "themselves. A chat that won't open is given up in seconds, and the message card is one small line "
                + "until you tap it.");
        // 0.7.36 (the owner, 22 December 2026: a tap or two after item verification that the app could do).
        release("0.7.36", "Reports now show which buttons Dasher asks for after item verification, so more of them can be "
                + "automated.");
        // 0.7.35 (the owner, 22 December 2026: "yes speed up the message sending too").
        release("0.7.35", "Messages that go by themselves are sent sooner: each step goes on once Dasher shows the last "
                + "one worked.");
        // 0.7.34 (the owner, 22 December 2026: every step came seconds late).
        release("0.7.34", "Automate dash steps reacts sooner: faster screen reading, and no fixed wait once your tap "
                + "has done its job.");
        // 0.7.33 (the owner, 22 December 2026: an arrived message went from home, right after the accept).
        release("0.7.33", "\"I'm at the store\" no longer goes by Dasher's screen alone: GPS at the store's address or "
                + "Arrived at store must agree.");
        // 0.7.32 (the owner, 22 December 2026: his Directions tap after an accept skipped the hello).
        release("0.7.32", "After you accept, Directions waits while the hello is sent, then opens by itself. Tap it twice "
                + "to skip the hello.");
        // 0.7.31 (the owner, 22 December 2026: a second arrived message after updating mid-dash).
        release("0.7.31", "Updating or restarting during a delivery no longer repeats a message that already went. "
                + "Messages name the store once per customer.");
        // 0.7.30 (the owner, 22 December 2026: "failed to leave gps automatically on store arrival").
        release("0.7.30", "The accept message goes straight to the chat and takes the customer's name from there. "
                + "Arriving at the store now waits for you if you switch apps, then finishes.");
        // 0.7.29 (the owner, 22 December 2026: "message sending is still failing catastrophically").
        release("0.7.29", "The accept message opens the customer's chat at once instead of scrolling, and the arrived "
                + "message finds the customer's name when Dasher hides it.");
        // 0.7.28 (the owner, 22 December 2026: "it just failed to send accepted message").
        release("0.7.28", "Automatic messages can now reach the customer's chat through Dasher's Current dash when the "
                + "pickup screen has no chat button.");
        // 0.7.27 (the owner, 22 December 2026: "it also didn't arrive at restaurant automatically").
        release("0.7.27", "The first message looks up the customer's name in Dasher's Current dash. A touch while the "
                + "app arrives at the store only pauses it.");
        // 0.7.26 (the owner, 22 December 2026: "wording is too redundant").
        release("0.7.26", "The first customer message greets by name when Dasher shows it. Later ones are shorter, "
                + "with no second hello.");
        // 0.7.25 (the owner, 22 December 2026: "make the auto decline toggle a quantized slider instead").
        release("0.7.25", "In Settings, Auto-decline is now a slider: decline at once, after 1 to 10 seconds, or Off.");
        // 0.7.24 (the owner, 22 December 2026: "it told a customer there "may be" another stop before theirs").
        release("0.7.24", "With several orders, On my way now tells the customer they're your next stop once Dasher shows "
                + "it.");
        // 0.7.23 (the owner, 22 December 2026: "it sent a shop for your order message but it's taco bell not a store").
        release("0.7.23", "On an offer with several orders, messages now mention shopping only for the store you shop "
                + "at.");
        // 0.7.22 (the owner, 22 December 2026, in a drive-through: "the app did not automatically arrive").
        release("0.7.22", "Automatic arrival now works at stores on numbered roads, and when Dasher's directions say "
                + "Arriving soon.");
        // 0.7.21 (the owner, 22 December 2026: "it tried to go through pickup steps before I was ready. that's manual").
        release("0.7.21", "Offer Filter no longer presses Dasher's pickup steps. On my way and directions now follow once "
                + "Dasher shows the delivery to the customer.");
        // 0.7.20 (the owner, 22 December 2026: "it did not successfully exit gps and arrive at store automatically").
        release("0.7.20", "Arriving at the store no longer depends on one address lookup, and a message your touch "
                + "interrupted picks up sooner.");
        // 0.7.19 (the owner, 22 December 2026: "here it just never sent").
        release("0.7.19", "The arrived message now sends by itself on Dasher's Start pickup screen.");
        // 0.7.18 (the owner, 22 December 2026: "I keep sitting at screens waiting for it to move forward").
        release("0.7.18", "When a delivery stands still, Offer Filter now tries the step again and opens directions. It also "
                + "tells you when the next step is yours.");
        // 0.7.17 (the owner, 22 December 2026: "it went to the dash chat screen but just sat there").
        release("0.7.17", "If you touch the phone while a hello is being sent, Offer Filter now leaves the chat and tries "
                + "again once you stop. It also shows when it's sending.");
        // 0.7.16 (the owner, 22 December 2026: "let's make sure all messages are situationally accurate").
        release("0.7.16", "With more than one order, messages no longer say you're heading to a customer's store or "
                + "straight to them. They say the trip has more than one order.");
        // 0.7.15 (the owner, 21 December 2026: "it sent the greeting message twice").
        release("0.7.15", "A customer no longer gets the same message twice when Offer Filter misreads where you are on "
                + "the way to the store.");
        // 0.7.14 (the owner, 21 December 2026: "it took a long time and then opened the dash chat and struggled").
        release("0.7.14", "The hello after you accept no longer stops when its chat shows the customer's name, and the "
                + "arrived message no longer goes while GPS shows you're still away from the store.");
        // 0.7.13 (the owner, 21 December 2026: "yes it sounds like we need to do all the phases").
        release("0.7.13", "Diagnostic reports now show what each automatic dash step looked at and chose, so a missed "
                + "message can be traced and its fix checked. The steps themselves work as before.");
        // 0.7.12 (the owner, 21 December 2026: "dash I just ended didn't send omw").
        release("0.7.12", "\"On my way\" now tries again when Dasher's chat button doesn't take the tap, and starts "
                + "sooner after you open directions while parked.");
        // 0.7.11 (the owner, 21 December 2026: "it just missed sending the arrived message", "missed the omw message too").
        release("0.7.11", "The arrived message now waits for Dasher to show the customer's name instead of giving up. "
                + "\"On my way\" goes when you open directions after the pickup, while you are still parked.");
        // 0.7.10 (the owner, 21 December 2026: "it just missed an acknowledgement message (offer accepted)").
        release("0.7.10", "A tap of yours right after you accept no longer loses the acknowledgement: it goes once you "
                + "leave the phone alone.");
        // 0.7.9 (the owner, 19 December 2026: "it just missed the arrived at and pickedup/omw messages").
        release("0.7.9", "Opening Dasher's directions after you reach the store now counts as the pickup, so \"On my "
                + "way\" can go before you drive off. The arrived message no longer goes late.");
        // 0.7.8 (the owner, 19 December 2026: "it did not reliably arrive at store automatically"; "step automation is
        // too slow. maybe base it on signals than a guessed delay").
        release("0.7.8", "Dash steps are quicker: each GPS fix and each finished step moves the next one on, with "
                + "shorter waits. The arrival step tries again after 20 seconds when Dasher isn't ready.");
        // 0.7.7 (the owner, 19 December 2026: "i'd rather have features than passing").
        release("0.7.7", "Back from 0.7.5: if you open the customer's chat yourself, the automatic message waits on its "
                + "card for 2 minutes.");
        // 0.7.6 (the owner, 19 December 2026: "latest version just tested harmful").
        release("0.7.6", "0.7.5 rebuilt so it installs without Play Protect's warning.");
        // 0.7.5 (the owner, 19 December 2026: "yes go ahead with phase 3").
        release("0.7.5", "Dash steps now wait while you are using Dasher. Reports say why each step waited.");
        // 0.7.4 (the owner, 19 December 2026: "app update flagged as harmful").
        release("0.7.4", "0.7.3's changes, rebuilt so the update installs without Play Protect's warning: no dash step "
                + "starts while another of Dasher's screens is open over the delivery.");
        // 0.7.3 (the owner, 19 December 2026: "so far it's struggled with acknowledgement and arrived messages").
        release("0.7.3", "The hello now goes when Dasher shows no customer name at all after you accept, through the "
                + "same checked Customer chat.");
        // 0.7.2 (the owner, 19 December 2026: "go ahead with phase 2").
        release("0.7.2", "Each order of a delivery now keeps its own record of the messages sent, so switching between "
                + "customers on a stacked delivery can no longer resend or skip one.");
        // 0.7.1 (the owner, 19 December 2026: "it was trying to send arrived messages after already sending. and it
        // missed the acknowledgement and omw messages").
        release("0.7.1", "The hello and \"On my way\" now go even when you open Dasher's directions right away, while "
                + "GPS shows you parked; one arrived message per store visit.");
        // 0.7.0 (the owner, 18 December 2026: "ideally we have one holistic, deterministic, pure, functional, data
        // driven, well architected simple app"; "yes please").
        release("0.7.0", "One reading of Dasher's screen for the whole app: an accept followed by Dasher's pickup "
                + "screen now counts, where the offer history and the dash steps used to disagree about it.");
        // 0.6.99 (the owner, 18 December 2026: "will you please review the reporting from the latest dash").
        release("0.6.99", "Reports now say why a dash step did not run, and what kind of screen followed an accept "
                + "the app could not count. The arrival step starts after 5 s parked at the store.");
        // 0.6.98 (the owner, 18 December 2026: "please review the report and make the dash steps and messages system
        // accurate and robust"; "I accepted 3 orders").
        release("0.6.98", "Your touch now pauses a dash step instead of ending it: it picks up once you leave the "
                + "phone alone. Orders you accept during a delivery get their acknowledgement, and the arrival step "
                + "also starts when Dasher's own directions say you are there.");
        // 0.6.97 (the owner, 18 December 2026: "it just sent on my way to a customer when I was at their house").
        release("0.6.97", "\"On my way\" now goes only right after the pickup, near the store: never after a drive, "
                + "even one made with the screen off.");
        // 0.6.96 (the owner, 18 December 2026: "it's not auto arriving at store via gps ..."; "make reports not require
        // dash ends").
        release("0.6.96", "Diagnostics now go during the dash too, after Automate dash steps acts. Arriving by GPS is "
                + "quicker, the acknowledgement's card no longer pops up at the store, and an add-on at the store you "
                + "are at gets its pickup greeting.");
        // 0.6.95 (the owner, 18 December 2026: "it did not send the acknowledgement message before gps nav after
        // accept", on a stacked delivery).
        release("0.6.95", "On a stacked delivery whose names Dasher hides, Automate dash steps now sends the order "
                + "acknowledgement into each customer's chat, then opens GPS.");
        // 0.6.94 (the owner, 18 December 2026: "it sent a heading over message when I was at a drop-off. just need to
        // be situationally accurate and robust").
        release("0.6.94", "\"On my way\" now goes only while it is true: never once you have driven to the customer "
                + "with Dasher's GPS, and never at the drop-off.");
        // 0.6.93 (the owner, 18 December 2026: "one message told a customer I'm at the home screen. gps didn't exit when
        // I arrived at the restaurant. auto steps was too slow after I accepted an order").
        release("0.6.93", "Automate dash steps starts sooner after you accept, leaves Dasher's GPS at the store even "
                + "when its screen looks unfamiliar, and never names a screen of the app as the store in a message.");
        // 0.6.92 (the owner, 18 December 2026: "we also need to separate automate dash steps from the messages feature
        // ... that should be a toggle within the automated dash steps menu not vice versa"; "it just had a chat send
        // bubble up for 'hey I'm here at the restaurant' on a screen after I confirmed pickup").
        release("0.6.92", "Automate dash steps is its own switch under While dashing and works without Customer "
                        + "messages. Send messages automatically, just below it, decides whether its steps also message "
                        + "the customer.",
                "The arrived message's card no longer shows once you have confirmed the pickup.");
        // 0.6.91 (the owner, 18 December 2026: "it just pulled up gps nav before sending the acknowledgement message").
        release("0.6.91", "Automate dash steps no longer opens GPS before the order acknowledgement: if the hello "
                + "can't be sent, its card waits, and your Send or Skip opens the directions.");
        // 0.6.90 (the owner, 18 December 2026: "the settings for dash messages doesn't have a toggle for order
        // acknowledgement on offer accept"; "greeting is order pickup which uses the person's name").
        release("0.6.90", "Customer messages has its own Order acknowledgement switch for the short hello sent right "
                + "after you accept. Greeting is now just the pickup message with the customer's name.");
        // 0.6.89 (the owner, 18 December 2026: "it *still* is failing the chat navigation flow. it looks in places but
        // doesn't find the chat button.").
        release("0.6.89", "Customer messages now open Dasher's chat the way you do: the first time you open a "
                + "customer's chat yourself during a delivery, Offer Filter remembers which button that was and uses it "
                + "from then on. Every chat is still checked by its title before anything is sent.");
        release("0.6.88", DASH_STEPS_FIXED, DASH_STEPS_STACKED, "While Dasher's directions head to a pickup, the "
                + "floating tab shows the store's name beside it.");
        release("0.6.87", DASH_STEPS_END_TO_END, "Dasher's own directions to the store, which list its pickup "
                + "instructions, no longer count as being at the store, so the store wait and \"On my way\" no longer "
                + "come early.");
        // 0.6.86 (the owner, 16 December 2026: "my map is sparse and takes up a lot of real estate. maybe we should zoom
        // by cluster? or the whole homepage could use a rethink. the graph and atlas are the stars"; "we also need to
        // simplify the settings screen substantially").
        release("0.6.86", "A new homepage: the skyline runs the full width with your pay per active hour by time of "
                        + "day above it, and beside the radar, how recent offers would do under your minimums now.",
                "Places replaces the big map: it zooms to where your offers came in, other places wait at its edge "
                        + "with how far they are, and its corner opens the full map.",
                "Settings is shorter, in four groups. Customer messages and History & places have their own pages, "
                        + "Help is in Feedback & help, and updates are on the version line.");
        // 0.6.85 (the owner, 16 December 2026: "the message just tried to send to the wrong person"; "message
        // situational timing needs work").
        release("0.6.85", CHAT_TITLE_CHECKED, CARDS_WAIT);
        // 0.6.84 (the owner, 16 December 2026: "it just sent the message to the wrong person. i also want to remove the
        // swap and copy buttons and replace with skip").
        release("0.6.84", RECIPIENT_CHECKED, "The message card's Swap and Copy buttons are gone; Skip leaves a message "
                + "unsent.", AUTOMATE_DASH_STEPS);
        release("0.6.83",
                "Fixed automatic message sending getting stuck on navigation screens: Offer Filter now cleanly exits "
                        + "Dasher's in-app navigation to reach customer chat, prioritizes delivery/order details over "
                        + "generic menus, and resumes Directions after sending.",
                "Customer messages no longer suggest \"On the way\" (picked up) before Dasher actually goes through "
                        + "pickup, and heading-to-store ETAs no longer leak into drop-off messages.",
                "Shortened all customer delivery messages so every stage reads crisply and efficiently while staying "
                        + "strictly factual.");
        release("0.6.82",
                "Switched customer message entry from direct text injection to standard paste (clearing the "
                        + "clipboard right after) to test resolving Play Protect's install warning while keeping "
                        + "automatic Send and return.");
        release("0.6.81",
                "Customer delivery messages are now aware of your live GPS position relative to the pickup store and "
                        + "customer drop-off, stopping premature drop-off prompts before you leave the store.",
                "Prompts show your relative GPS status (such as At pickup (GPS), distance to drop-off, or At "
                        + "destination (GPS)); allow precise GPS all the time in Settings → Message style & stages.");
        release("0.6.80",
                "After sending a customer message in Dasher's chat, Offer Filter now steps back to your delivery "
                        + "screen automatically (stopping immediately if you touch the screen or an offer arrives).",
                "Fixed the remaining causes of not reaching Dasher's chat box: expands collapsed delivery sheets, "
                        + "scrolls both down and up, backtracks dead-end menus, handles chat banners and open keyboards "
                        + "without stalling, and recognizes Compose trailing Send buttons.");
        release("0.6.79",
                "Customer messaging now scrolls Dasher's delivery sheet, reveals off-screen chat buttons, and follows "
                        + "multi-screen navigation (Order details, Tasks, Contact, Messages) to reach chat automatically.",
                "Removed password and input-type inspection calls from the accessibility helper to avoid Play Protect "
                        + "credential-scanner false positives.");
        release("0.6.78",
                "Fixed customer chat sending failing to find Dasher's chat button on delivery screens with live maps, "
                        + "Compose tooltips, secondary windows, or high-DPI icon layouts.",
                "Upgraded food emoji matching to read Dasher's split item quantities, combos, plurals, accents, and "
                        + "hundreds of dishes and local restaurant types.");
        release("0.6.77",
                "Customer delivery messages now send directly in Dasher's chat when you tap Send, without falling back "
                        + "to copying to your clipboard.",
                "Removed the wait cooldown between message stages and fixed back-to-back order transitions so prompts "
                        + "show as soon as each delivery stage arrives.");
        release("0.6.76",
                "Customer delivery messages now use 1-tap Copy & chat: copies your tailored message and opens "
                        + "Dasher's customer chat so you can paste and send with one tap.");
        release("0.6.75",
                "Fixed getting stuck on the Reconnect background offers screen after an update: Reconnect nudges "
                        + "Android to rebind, returning from Notification Access resets the wait timer, and a "
                        + "Continue without background offers link lets you reach the homepage anytime.");
        release("0.6.74",
                "Fixed customer message prompt taps passing through during live Dasher map updates and added "
                        + "immediate tap feedback.");
        release("0.6.73",
                "Customer delivery messages now include only factually verified details: removed unverified drink-check, "
                        + "quiet-knock, stop-order, and busy-line claims, and only quote live GPS ETAs (never Deliver-by "
                        + "deadlines) and actual at-store wait times.",
                "Food emojis now come strictly from read order items when available (never padded with guessed chain "
                        + "emojis), and stacked orders isolate each customer's store and items cleanly.");
        release("0.6.72",
                "Customer delivery messages now keep emojis fresh across a whole conversation, pace automatic prompts "
                        + "so rapid pickups never double-text customers, and distinguish pickup/receipt screens from "
                        + "drop-off.",
                "In-app Send is more reliable across pickup screens with pay or time figures, 2-step chat/contact "
                        + "flows, and Compose chat inputs.");
        release("0.6.71",
                "Optional Customer delivery messages (off by default in Settings): prompts you with customized "
                        + "greeting, store-wait, on-the-way and drop-off messages using the customer's first name, "
                        + "food emojis and delivery cues — zero LLM, and nothing sends until you tap Send.",
                "Customize tone, stages, emojis and an optional sign-off name under Settings → Message style & stages.");
        release("0.6.70", "Mid-dash add-ons use their own added pay, distance, time and stops. "
                + "An extra $4 for 1 mile and 2 minutes earns $4 per mile and $2 per minute.");
        release("0.6.69", "A blue line on the chart tracks your pay per active hour: what your last 10 accepts paid "
                + "for the time Dasher estimated they'd take, as of each offer, with a dot where an accept moved it. "
                + "Its newest level is named at its right end (\"$31/active hr\").");
        // 0.6.67 (the owner, 22 November 2026: an 81% accept's tree looked over 100%, "I don't know what the 35% bar
        // rating means", then "tan line should show highest paid offer on graph" and "it is not obvious to me at a glance").
        release("0.6.67", "The chart names its lines: \"Mins 100%\", the tan line at the top pay shown (\"Top "
                + "$17.60\"), and Autopilot's purple bar with what holds it (\"Platinum bar 37%\"). The marked "
                + "offer's tree shows its score at its tip, clear of its badge.", "An accept's note and history line now say "
                + "where it set the bar and when your acceptance-rate goal holds the bar lower; an offer's details say "
                + "what the bar is.");
        // 0.6.66 (the owner, 20 November 2026: "it declined an order that brought me down into gold").
        release("0.6.66", "Below your acceptance-rate goal, Autopilot now protects it at once, even with little "
                + "history, and drops the bar straight to what the goal needs instead of a step a minute.");
        // 0.6.65 (the owner, 20 November 2026: an add-on "is the exact shape of the minimums but it's tree and score are
        // larger than the 100% line").
        release("0.6.65", "Add-ons on the chart stand at their whole route's score against your minimums now, like "
                + "every other offer, and a ticket shows that score beside the one it was decided at.");
        // 0.6.64 (the owner, 20 November 2026).
        release("0.6.64", "Accepts raise each minimum the offer beat, never lower one. An accept below your minimums "
                + "lowers the bar instead, back to 100% at your next accept above them (unless you're below your "
                + "acceptance-rate goal). The chart scores every offer against your minimums now, with the bar as its line.");
        // 0.6.63 (the owner, 20 November 2026).
        release("0.6.63", "Accepts move all your minimums together by the offer's score, so a 0.5-mile trip can't set "
                + "$10.50 a mile. A pause or resume before you accept no longer stops an accept from setting them, and "
                + "an accept that doesn't set them reports itself automatically.");
        // 0.6.62 (the owner, 20 November 2026).
        release("0.6.62", "One set of minimums. An offer you accept sets them to what it paid, even below them; the "
                + "homepage offers Undo. Autopilot only lowers the bar, for an acceptance-rate goal, and a score of "
                + "100% now always means the offer passes. Fixes offers under a \"Very busy +$2\" banner reading as "
                + "pay not found.");
        // 0.6.61 (the owner, 20 November 2026).
        release("0.6.61", "No more Adopt: when an accept raises your learned minimums they become your minimums at once, "
                + "add-ons included. Undo last raise is in Learned minimums.");
        // 0.6.60 (the owner, 20 November 2026).
        release("0.6.60", "New Autopilot goal, Reach Platinum: open Dasher's Ratings page once and Autopilot works out the "
                + "acceptance rate Platinum needs from your other ratings, then keeps 2 points above it.");
        // 0.6.59 (the owner, 20 November 2026).
        release("0.6.59", "Accepts made while auto-decline is paused now set your minimums and Autopilot's bar, like any "
                + "accept. Pausing only stops Offer Filter from tapping.");
        // 0.6.58 (the owner, 20 November 2026).
        release("0.6.58", "Your history now keeps what was read of each offer, masked, and works its pay, miles and time out "
                + "from it whenever you look: a reading improved later fixes offers already on your chart.");
        // 0.6.57 (the owner, 20 November 2026).
        release("0.6.57", "With no minimums set and Learn on, the first offer you accept sets your minimums from its own "
                + "pay per stop, per mile and per hour. Until then offers are read and shown, and nothing is tapped.");
        // 0.6.56 (the owner, 19 November 2026: "i want all diagnostics to be automatic and consolidated").
        release("0.6.56", "Diagnostics go on their own now: with Share anonymous diagnostics on, an offer whose pay wasn't "
                + "read sends the dash so far about a minute and a half later. Nothing to tap.");
        // 0.6.55 (the owner's report of 19 November 2026 of an add-on judged with no known route: "didn't score").
        release("0.6.55", "An add-on judged without your current route now shows a score too: its own pay against what "
                + "its added miles and time ask.");
        // 0.6.54 (the owner, 19 November 2026, after a clear left adopted minimums in place: "Also reset minimums").
        release("0.6.54", "Clear history now gives you a clean start: your minimums go back to the typical $2.00 a stop, "
                + "$1.00 a mile and $15 an hour, so Autopilot's first offers aren't judged against your old ones.");
        // 0.6.53 (the owner, 19 November 2026: "data driven and declarative, not event driven"; the audit after 0.6.52).
        release("0.6.53",
                "More of what Offer Filter shows and uses is now worked out from your history, so a missed moment (a "
                        + "restart, an accept seen late) no longer leaves it wrong.");
        // 0.6.52 (the owner, 19 November 2026: "I want it to be data driven and declarative, not event driven").
        release("0.6.52",
                "An add-on's score now comes from the route it keeps in your history, so the ticket and chart always "
                        + "match what was read.",
                "The added distance Dasher shows in brackets, as in +1 stop (3.5 mi), is read, so the whole route has "
                        + "its miles and a score.");
        // 0.6.51 (the owner's report of 19 November 2026 of a declined add-on: "was not scored / did not display a score").
        release("0.6.51",
                "Add-ons now show a score too: your whole route's, after accepting, as a percent of your minimums, on "
                        + "the ticket and as a tree on the chart.");
        // 0.6.50 (the owner's report of 19 November 2026 and the diagnostics of 17 and 18 November: Platinum offers read
        // as "pay unknown").
        release("0.6.50",
                "Offers that show \"Includes $0.50 for Platinum\" above their pay are read again: the pay is the "
                        + "offer's amount, not \"pay unknown\".");
        // 0.6.49 (the owner's two reports of 18 November 2026: "+$4.85" and "+$8.15" add-ons read as "pay unknown").
        release("0.6.49",
                "An add-on whose card also says what part of its pay is for (\"Includes $0.50 for …\") is read as an "
                        + "add-on again, with its +$ pay, instead of \"pay unknown\".");
        release("0.6.48",
                "Offers whose pay couldn't be read no longer use up the 24 offers an accept or a decline holds "
                        + "Autopilot's bar for.",
                "When your history is full, those unread offers go first, so they no longer push readable "
                        + "offers out.",
                "Diagnostics keep more of the recent log and keep the lines around each problem of a dash.");
        release("0.6.44", HISTORY_REPAIRS);
        release("0.6.45",
                "Feedback is one screen now. Open Feedback in Settings, choose a recent offer when relevant, "
                        + "preview what goes and send it there. An offer's Send feedback opens the same screen.",
                "Your recent references and optional Export diagnostics are in Feedback too.",
                "Add-ons now explain which added or whole-route figures need review. They use strict checks, "
                        + "not a standalone score.");
        // 0.4.73 never shipped and nothing builds under its name any more: it has no entry (and so no card).
    }

    private BundledNotes() {}

    private static void notice(int version, String... lines) {
        NOTICE.put(version, Collections.unmodifiableList(Arrays.asList(lines)));
    }

    private static void release(String versionName, String... lines) {
        RELEASES.put(versionName, Collections.unmodifiableList(Arrays.asList(lines)));
    }

    /** What changed since the notice {@code accepted} was accepted; nothing for a new install or while unwritten. */
    static List<String> noticeChanges(int accepted) {
        return noticeChanges(accepted, WRITTEN);
    }

    /**
     * As {@link #noticeChanges(int)}, with whether the words are final given: the lines of every notice after
     * {@code accepted} up to the current one, oldest first. {@code accepted} 0 is a new install: nothing.
     */
    static List<String> noticeChanges(int accepted, boolean written) {
        List<String> lines = new ArrayList<>();
        if (!written || accepted <= 0 || accepted >= Consent.VERSION) return lines;
        for (Map.Entry<Integer, List<String>> notice : NOTICE.entrySet()) {
            if (notice.getKey() > accepted && notice.getKey() <= Consent.VERSION) lines.addAll(notice.getValue());
        }
        return lines;
    }

    /** What is new in {@code versionName}; nothing while unwritten or with no entry. */
    static List<String> whatsNew(String versionName) {
        return whatsNew(versionName, WRITTEN);
    }

    static List<String> whatsNew(String versionName, boolean written) {
        List<String> lines = written ? RELEASES.get(versionName) : null;
        return lines == null ? Collections.<String>emptyList() : lines;
    }

    /** Every line, notices then releases, for the docs package's checks. */
    static List<String> allLines() {
        List<String> all = new ArrayList<>();
        for (List<String> lines : NOTICE.values()) all.addAll(lines);
        for (List<String> lines : RELEASES.values()) all.addAll(lines);
        return all;
    }

    static boolean hasNotice(int version) {
        return NOTICE.containsKey(version);
    }

    static boolean hasRelease(String versionName) {
        return RELEASES.containsKey(versionName);
    }
}

package com.local.dasherfilter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * What each of Automate dash steps' decisions looked at and chose (0.7.13, phase 4 of the owner's rebuild: "it sounds
 * like we need to do all the phases"), one compact line each, so a dash's decisions can be run again from its report
 * ({@link #replay}, tools/replay-report.sh). Pure but for the lines kept.
 *
 * <p>A line is letters and ages alone: never a name, a store, a message, a label or a coordinate. The GPS facts are
 * flags, the distance from the store to the nearest 10 m and the speed in whole m/s. Kept in memory only, the newest
 * {@link #MOST}, while Share anonymous diagnostics is on; a line only when a flag or the choice changed. What a step did
 * goes before what was only looked at (0.7.77): GPS flags changing back and forth pushed a failed message's own lines out.
 *
 * <pre>flow G:&lt;situation&gt; D:&lt;delivery&gt; R:&lt;route&gt; = verdict/step/route</pre>
 */
final class DashTrace {
    static final int MOST = 90;
    private static final char ON = '1';

    private static final class Line {
        final long at;
        final String text;

        Line(long at, String text) {
            this.at = at;
            this.text = text;
        }

        boolean did() {
            return text.startsWith("did ");
        }
    }

    private static final Deque<Line> LINES = new ArrayDeque<>();
    private static String lastKey = "";

    private DashTrace() {
    }

    // ---- Keeping ----

    /** Keeps a decision's line, unless the last one had the same flags and choice (ages and distances aside). */
    static void keep(long at, String text) {
        String key = text.replaceAll("[tuvwxyzmsl]-?\\d+", "");
        synchronized (LINES) {
            if (key.equals(lastKey)) return;
            lastKey = key;
            add(at, text);
        }
    }

    /** Keeps a step's outcome, in {@link DashSummary#dashStep}'s fixed words. */
    static void outcome(long at, String words) {
        synchronized (LINES) {
            lastKey = "";
            add(at, "did " + words);
        }
    }

    private static void add(long at, String text) {
        LINES.addLast(new Line(at, text));
        while (LINES.size() > MOST) {
            Line oldest = null;
            int did = 0;
            for (Line line : LINES) {
                if (line.did()) did++;
                else if (oldest == null) oldest = line;
            }
            // Decisions first, the newest third of the lines kept for them.
            if (oldest != null && MOST - did >= MOST / 3) LINES.remove(oldest);
            else for (Line line : LINES) {
                if (!line.did()) continue;
                LINES.remove(line);
                break;
            }
        }
    }

    static void clear() {
        synchronized (LINES) {
            LINES.clear();
            lastKey = "";
        }
    }

    /** The report's section for {@code start} to {@code end}, its newest lines within {@code most} characters: what was done first. */
    static String section(long start, long end, int most) {
        String head = "== Dash step decisions, to replay (flags and ages only)\n";
        List<String> out = new ArrayList<>();
        int size = head.length();
        synchronized (LINES) {
            Line[] all = LINES.toArray(new Line[0]);
            String[] kept = new String[all.length];
            for (int pass = 0; pass < 2; pass++) {
                for (int i = all.length - 1; i >= 0; i--) {
                    Line line = all[i];
                    if (line.did() != (pass == 0) || line.at < start || line.at > end) continue;
                    long ms = line.at - start;
                    String text = String.format(Locale.US, "~%d:%02d.%d %s\n", ms / 60_000, ms / 1000 % 60,
                            ms / 100 % 10, line.text);
                    if (size + text.length() > most) break;
                    size += text.length();
                    kept[i] = text;
                }
            }
            for (String text : kept) if (text != null) out.add(text);
        }
        return out.isEmpty() ? "" : head + String.join("", out);
    }

    // ---- One decision as a line ----

    static String flow(DasherScreen.Kind screen, DashDecision.Situation s, DashDecision.Delivery d,
                       DashDecision.RouteFacts r) {
        return "flow " + screen + " G:" + situation(s) + (d == null ? "" : " D:" + delivery(d))
                + (r == null ? "" : " R:" + route(r)) + " = " + decide(s, d, r);
    }

    static String arrival(DasherScreen.Kind screen, DashDecision.Situation s) {
        DashDecision.Gate gate = DashDecision.arrivalGate(s);
        return "arrive " + screen + " G:" + situation(s) + " = " + gate.verdict;
    }

    /** The choice, by the app's own functions: the gate's verdict, then the step due, then how its message goes. */
    private static String decide(DashDecision.Situation s, DashDecision.Delivery d, DashDecision.RouteFacts r) {
        DashDecision.Gate gate = DashDecision.gate(s);
        if (!gate.goes() || d == null) return gate.verdict.toString();
        DashDecision.Step step = DashDecision.step(d);
        String out = gate.verdict + "/" + step.kind + (step.stage == null ? "" : ":" + step.stage)
                + (step.directions ? "+DIRECTIONS" : "");
        if (r == null || step.kind != DashDecision.StepKind.MESSAGE) return out;
        return out + "/" + DashDecision.route(r).kind;
    }

    /** Why a line chose what it did, in the app's fixed words ("" for none). */
    private static String why(DashDecision.Situation s, DashDecision.Delivery d, DashDecision.RouteFacts r) {
        DashDecision.Gate gate = DashDecision.gate(s);
        if (!gate.goes() || d == null) return gate.why;
        DashDecision.Step step = DashDecision.step(d);
        if (r != null && step.kind == DashDecision.StepKind.MESSAGE) return DashDecision.route(r).why;
        return step.note;
    }

    private static String flags(boolean... on) {
        StringBuilder out = new StringBuilder("b");
        for (boolean one : on) out.append(one ? ON : '0');
        return out.toString();
    }

    private static String situation(DashDecision.Situation s) {
        long tap = s.userTapAt < 0 || s.now < s.userTapAt ? -1 : s.now - s.userTapAt;
        return flags(s.ready, s.busy, s.offerOnScreen, s.question, s.declining, s.phoneReadable, s.otherActivity)
                + "_" + flags(s.held, s.heldExpired, s.onRoute, s.onDirections, s.dueOverDirections, s.parked,
                        s.chatOrOfferShown) + "_t" + capped(tap);
    }

    private static String delivery(DashDecision.Delivery d) {
        return flags(d.active, d.automating, d.manual, d.newOrder, d.leftPickup, d.atStore, d.stacked) + "_"
                + flags(d.named, d.namesHidden, d.arrivedThisVisit, d.sameStoreNext, d.screenAtStore,
                        d.screenAtDropoff, d.driveSeen, d.nextDrop) + "_"
                + flags(d.acknowledge, d.greeting, d.onTheWayOn, d.autoSend, d.gpsAtStore, d.gpsNearCustomer,
                        d.gpsDriven, d.oneStore) + "_"
                + sent(d.hello) + "_" + sent(d.arrived) + "_" + sent(d.onTheWay) + "_n" + d.acceptedDuring + "_"
                + (d.stage == null ? "-" : d.stage.name().replace('_', '-')) + "_u" + capped(d.stageAge) + "_v"
                + capped(d.atStoreAge) + "_w" + capped(d.helloAge) + "_x" + capped(d.onTheWayAge) + "_m"
                + d.metersFromStore + "_s" + d.metersPerSecond + "_" + sent(d.waiting) + "_"
                + flags(d.waitOn, d.waitedThisVisit, d.handover, d.confirmed) + "_l" + capped(d.sinceSent);
    }

    private static String sent(DashDecision.Sent one) {
        return flags(one.started, one.sent, one.dismissed);
    }

    private static String route(DashDecision.RouteFacts r) {
        return flags(r.named, r.stacked, r.addOn, r.namelessHello, r.stackHello, r.awaitName, r.oneStore) + "_" + r.onScreen
                + "_n" + r.hiddenRows + "_n" + r.maxStackRows + "_y" + capped(r.userChatAge);
    }

    /** An age in ms, at most 20 minutes: past every limit a decision has, and never a long number. */
    private static long capped(long age) {
        return Math.min(age, 1_200_000L);
    }

    // ---- Replaying ----

    /**
     * A report's line decided again by this version's functions: what it chose then, what it chooses now, and why; or
     * null for a line that is none of a decision's.
     */
    static String replay(String line) {
        int at = line.indexOf("flow ");
        boolean arrival = at < 0;
        if (arrival) at = line.indexOf("arrive ");
        int equals = line.lastIndexOf(" = ");
        if (!line.startsWith("~") || at < 0 || equals < at) return null;
        DashDecision.Situation s = null;
        DashDecision.Delivery d = null;
        DashDecision.RouteFacts r = null;
        for (String part : line.substring(at, equals).split(" ")) {
            if (part.startsWith("G:")) s = readSituation(part.substring(2).split("_"));
            if (part.startsWith("D:")) d = readDelivery(part.substring(2).split("_"));
            if (part.startsWith("R:")) r = readRoute(part.substring(2).split("_"));
        }
        if (s == null) return null;
        String then = line.substring(equals + 3).trim();
        String now = arrival ? DashDecision.arrivalGate(s).verdict.toString() : decide(s, d, r);
        String why = arrival ? DashDecision.arrivalGate(s).why : why(s, d, r);
        return line.substring(0, at) + (arrival ? "arrival " : "") + then + (then.equals(now) ? "" : "  NOW " + now)
                + (why.isEmpty() ? "" : "  (" + why + ")");
    }

    private static boolean on(String flags, int index) {
        // A flag added after the line was written reads as off.
        return flags.length() > index + 1 && flags.charAt(index + 1) == ON;
    }

    private static long number(String part) {
        return Long.parseLong(part.substring(1));
    }

    private static DashDecision.Situation readSituation(String[] p) {
        long tap = number(p[2]);
        long now = 10_000_000L;
        return new DashDecision.Situation(now, on(p[0], 0), on(p[0], 1), on(p[0], 2), on(p[0], 3), on(p[0], 4),
                on(p[0], 5), on(p[0], 6), on(p[1], 0), on(p[1], 1), on(p[1], 2), on(p[1], 3), on(p[1], 4), on(p[1], 5),
                on(p[1], 6), tap < 0 ? -1 : now - tap);
    }

    private static DashDecision.Delivery readDelivery(String[] p) {
        DashDecision.Delivery d = new DashDecision.Delivery();
        d.active = on(p[0], 0);
        d.automating = on(p[0], 1);
        d.manual = on(p[0], 2);
        d.newOrder = on(p[0], 3);
        d.leftPickup = on(p[0], 4);
        d.atStore = on(p[0], 5);
        d.stacked = on(p[0], 6);
        d.named = on(p[1], 0);
        d.namesHidden = on(p[1], 1);
        d.arrivedThisVisit = on(p[1], 2);
        d.sameStoreNext = on(p[1], 3);
        d.screenAtStore = on(p[1], 4);
        d.screenAtDropoff = on(p[1], 5);
        d.driveSeen = on(p[1], 6);
        d.nextDrop = on(p[1], 7);
        d.acknowledge = on(p[2], 0);
        d.greeting = on(p[2], 1);
        d.onTheWayOn = on(p[2], 2);
        d.autoSend = on(p[2], 3);
        d.gpsAtStore = on(p[2], 4);
        d.gpsNearCustomer = on(p[2], 5);
        d.gpsDriven = on(p[2], 6);
        d.oneStore = on(p[2], 7);
        d.hello = readSent(p[3]);
        d.arrived = readSent(p[4]);
        d.onTheWay = readSent(p[5]);
        d.acceptedDuring = (int) number(p[6]);
        d.stage = p[7].equals("-") ? null : CustomerMessages.Stage.valueOf(p[7].replace('-', '_'));
        d.stageAge = number(p[8]);
        d.atStoreAge = number(p[9]);
        d.helloAge = number(p[10]);
        d.onTheWayAge = number(p[11]);
        d.metersFromStore = (int) number(p[12]);
        d.metersPerSecond = (int) number(p[13]);
        if (p.length > 16) {
            d.sinceSent = number(p[16]);
            d.waiting = readSent(p[14]);
            d.waitOn = on(p[15], 0);
            d.waitedThisVisit = on(p[15], 1);
            d.handover = on(p[15], 2);
            d.confirmed = on(p[15], 3);
        }
        return d;
    }

    private static DashDecision.Sent readSent(String flags) {
        return new DashDecision.Sent(on(flags, 0), on(flags, 1), on(flags, 2));
    }

    private static DashDecision.RouteFacts readRoute(String[] p) {
        DashDecision.RouteFacts r = new DashDecision.RouteFacts(number(p[4]), on(p[0], 0),
                DashDecision.OnScreen.valueOf(p[1]), on(p[0], 1), on(p[0], 2), (int) number(p[2]), on(p[0], 3),
                on(p[0], 4), (int) number(p[3]), on(p[0], 5));
        r.oneStore = on(p[0], 6);
        return r;
    }
}

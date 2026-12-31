package com.local.dasherfilter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The delivery under way as orders, each with its own message ledger (0.7.2, phase 2 of the owner's "one holistic,
 * deterministic, pure, functional, data driven, well architected simple app", 18 December 2026). Immutable: every
 * change returns a new model, and the same changes in the same order give the same model.
 *
 * <p>Before, {@link CustomerMessages.Tracker} kept the followed customer's ledger in six mutable sets, cleared them on
 * a switch to another customer and copied them in and out of a side map of "conversations", while what was
 * acknowledged and which store visit had its arrived message sat in fields of their own. A switch that cleared one set
 * and not another, or a name read twice, let a message go twice or not at all (the owner, 19 December 2026: "it was
 * trying to send arrived messages after already sending"). Now each customer is one {@link Order}, found by name, and
 * following another customer only changes which order is followed: nothing is cleared or copied.
 *
 * <p>An order with no name yet (Dasher hides it, or a stacked pickup names several) has the key "". When Dasher then
 * names its customer, that order becomes theirs, joined with anything already known of them.
 */
final class DeliveryModel {
    /** What happened to one stage's message for one customer. */
    enum Mark {
        /** It was sent. */
        SENT,
        /** Its card was skipped. */
        DISMISSED,
        /** Automate dash steps started on it (sent or not, never started again for this customer). */
        STARTED,
        /** Automate dash steps could not send it: its card shows instead. */
        GAVE_UP,
        /** The message sent named the store (0.7.31): no later one to this customer names it again. */
        NAMED_STORE
    }

    /** Where an order is, as Dasher's screens and GPS showed it; only ever moves forward. */
    enum Phase {
        ACCEPTED("accepted"),
        TO_STORE("heading to store"),
        AT_STORE("at store"),
        PICKED_UP("picked up"),
        DELIVERING("at the customer"),
        DONE("done");

        final String words;

        Phase(String words) {
            this.words = words;
        }
    }

    /** One customer's messages: which stages went, were skipped, started or given up, and when each first showed. */
    static final class Ledger {
        static final Ledger EMPTY = new Ledger(new EnumMap<>(Mark.class), new EnumMap<>(CustomerMessages.Stage.class),
                Collections.emptySet());

        private final Map<Mark, Set<CustomerMessages.Stage>> marks;
        private final Map<CustomerMessages.Stage, Long> firstSeen;
        private final Set<String> emojis;

        private Ledger(Map<Mark, Set<CustomerMessages.Stage>> marks, Map<CustomerMessages.Stage, Long> firstSeen,
                       Set<String> emojis) {
            this.marks = marks;
            this.firstSeen = firstSeen;
            this.emojis = emojis;
        }

        boolean has(Mark mark, CustomerMessages.Stage stage) {
            Set<CustomerMessages.Stage> set = marks.get(mark);
            return stage != null && set != null && set.contains(stage);
        }

        boolean sent(CustomerMessages.Stage stage) {
            return has(Mark.SENT, stage);
        }

        boolean dismissed(CustomerMessages.Stage stage) {
            return has(Mark.DISMISSED, stage);
        }

        boolean started(CustomerMessages.Stage stage) {
            return has(Mark.STARTED, stage);
        }

        boolean gaveUp(CustomerMessages.Stage stage) {
            return has(Mark.GAVE_UP, stage);
        }

        /** Sent or skipped: its message is settled. */
        boolean settled(CustomerMessages.Stage stage) {
            return sent(stage) || dismissed(stage);
        }

        /** Whether a message to this customer already named the store. */
        boolean namedStore() {
            Set<CustomerMessages.Stage> set = marks.get(Mark.NAMED_STORE);
            return set != null && !set.isEmpty();
        }

        boolean sentAny() {
            Set<CustomerMessages.Stage> set = marks.get(Mark.SENT);
            return set != null && !set.isEmpty();
        }

        /** When {@code stage} first showed for this customer, or null. */
        Long firstSeen(CustomerMessages.Stage stage) {
            return firstSeen.get(stage);
        }

        Set<String> emojis() {
            return emojis;
        }

        Ledger with(Mark mark, CustomerMessages.Stage stage) {
            if (stage == null || has(mark, stage)) return this;
            Map<Mark, Set<CustomerMessages.Stage>> next = copyMarks();
            next.get(mark).add(stage);
            if (mark == Mark.SENT) next.get(Mark.DISMISSED).remove(stage);
            return new Ledger(next, firstSeen, emojis);
        }

        Ledger without(Mark mark, CustomerMessages.Stage stage) {
            if (stage == null || !has(mark, stage)) return this;
            Map<Mark, Set<CustomerMessages.Stage>> next = copyMarks();
            next.get(mark).remove(stage);
            return new Ledger(next, firstSeen, emojis);
        }

        Ledger seen(CustomerMessages.Stage stage, long uptimeMs) {
            if (stage == null || firstSeen.containsKey(stage)) return this;
            EnumMap<CustomerMessages.Stage, Long> next = new EnumMap<>(CustomerMessages.Stage.class);
            next.putAll(firstSeen);
            next.put(stage, uptimeMs);
            return new Ledger(marks, next, emojis);
        }

        Ledger unseen(CustomerMessages.Stage stage) {
            if (stage == null || !firstSeen.containsKey(stage)) return this;
            EnumMap<CustomerMessages.Stage, Long> next = new EnumMap<>(CustomerMessages.Stage.class);
            next.putAll(firstSeen);
            next.remove(stage);
            return new Ledger(marks, next, emojis);
        }

        Ledger withEmojis(Set<String> used) {
            if (used == null || used.isEmpty() || emojis.containsAll(used)) return this;
            Set<String> next = new LinkedHashSet<>(emojis);
            next.addAll(used);
            return new Ledger(marks, firstSeen, Collections.unmodifiableSet(next));
        }

        /** Both ledgers: every mark of either; the first-seen times and emojis of this one first. */
        Ledger join(Ledger other) {
            if (other == null || other == EMPTY) return this;
            if (this == EMPTY) return other;
            Map<Mark, Set<CustomerMessages.Stage>> next = copyMarks();
            for (Map.Entry<Mark, Set<CustomerMessages.Stage>> one : other.marks.entrySet()) {
                next.get(one.getKey()).addAll(one.getValue());
            }
            EnumMap<CustomerMessages.Stage, Long> seen = new EnumMap<>(CustomerMessages.Stage.class);
            seen.putAll(other.firstSeen);
            seen.putAll(firstSeen);
            Set<String> used = new LinkedHashSet<>(emojis);
            used.addAll(other.emojis);
            return new Ledger(next, seen, Collections.unmodifiableSet(used));
        }

        private Map<Mark, Set<CustomerMessages.Stage>> copyMarks() {
            Map<Mark, Set<CustomerMessages.Stage>> next = new EnumMap<>(Mark.class);
            for (Mark mark : Mark.values()) {
                Set<CustomerMessages.Stage> set = marks.get(mark);
                next.put(mark, set == null || set.isEmpty() ? EnumSet.noneOf(CustomerMessages.Stage.class)
                        : EnumSet.copyOf(set));
            }
            return next;
        }
    }

    /** One order of the delivery: its customer, what was read of it, its ledger and its phase. */
    static final class Order {
        /** The customer's first name in lower case; "" while Dasher names no one. */
        final String key;
        final String store;
        final List<String> items;
        final CustomerMessages.DropoffStyle style;
        final Ledger ledger;
        final Phase phase;
        /** Its customer was sent, or tried for, a new order's acknowledgement (0.6.98). */
        final boolean acknowledged;

        private Order(String key, String store, List<String> items, CustomerMessages.DropoffStyle style,
                      Ledger ledger, Phase phase, boolean acknowledged) {
            this.key = key;
            this.store = store == null ? "" : store;
            this.items = items == null ? Collections.emptyList() : items;
            this.style = style == null ? CustomerMessages.DropoffStyle.UNKNOWN : style;
            this.ledger = ledger == null ? Ledger.EMPTY : ledger;
            this.phase = phase == null ? Phase.ACCEPTED : phase;
            this.acknowledged = acknowledged;
        }

        static Order of(String key) {
            return new Order(key, "", null, null, Ledger.EMPTY, Phase.ACCEPTED, false);
        }

        Order withLedger(Ledger next) {
            return next == ledger ? this : new Order(key, store, items, style, next, phase, acknowledged);
        }

        Order withDetails(String store, List<String> items, CustomerMessages.DropoffStyle style) {
            List<String> kept = items == null || items.isEmpty() ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(items));
            return new Order(key, store, kept, style, ledger, phase, acknowledged);
        }

        /** Moves forward to {@code next}; never back. */
        Order at(Phase next) {
            if (next == null || next.ordinal() <= phase.ordinal()) return this;
            return new Order(key, store, items, style, ledger, next, acknowledged);
        }

        Order acknowledge() {
            return acknowledged ? this : new Order(key, store, items, style, ledger, phase, true);
        }

        /** This order and {@code other}, the same customer's: this one's reads first, both ledgers, the later phase. */
        Order join(Order other) {
            if (other == null) return this;
            return new Order(key.isEmpty() ? other.key : key,
                    store.isEmpty() ? other.store : store,
                    items.isEmpty() ? other.items : items,
                    style == CustomerMessages.DropoffStyle.UNKNOWN ? other.style : style,
                    ledger.join(other.ledger),
                    phase.ordinal() >= other.phase.ordinal() ? phase : other.phase,
                    acknowledged || other.acknowledged);
        }

        private Order renamed(String to) {
            return new Order(to, store, items, style, ledger, phase, acknowledged);
        }
    }

    /** Orders kept beside the followed one (a stacked delivery's other customers), oldest dropped first. */
    static final int MAX_KEPT = 6;

    static final DeliveryModel EMPTY = new DeliveryModel(Collections.emptyMap(), Order.of(""), 0, -1);

    /** The delivery's other orders by key, oldest first; never the followed one. */
    private final Map<String, Order> kept;
    /** The order Dasher's screens follow now. */
    final Order current;
    /** Orders accepted while this delivery was under way. */
    final int acceptedDuring;
    /** The pickup leg (store visit) an arrived message last went in, or -1 (0.7.1: one a visit on a single order). */
    final int arrivedLeg;

    private DeliveryModel(Map<String, Order> kept, Order current, int acceptedDuring, int arrivedLeg) {
        this.kept = kept;
        this.current = current;
        this.acceptedDuring = acceptedDuring;
        this.arrivedLeg = arrivedLeg;
    }

    private static String keyOf(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.US);
    }

    /** The followed order's ledger. */
    Ledger ledger() {
        return current.ledger;
    }

    /** Whether this delivery knows {@code name}'s order (followed, kept, or acknowledged). */
    boolean knows(String name) {
        String key = keyOf(name);
        return !key.isEmpty() && (key.equals(current.key) || kept.containsKey(key));
    }

    /** The first names of every order's customer, lower case (0.7.60); in memory only. */
    java.util.Set<String> customers() {
        java.util.Set<String> out = new LinkedHashSet<>(kept.keySet());
        out.add(current.key);
        out.remove("");
        return out;
    }

    /** Whether {@code name}'s order, not the followed one, had come to its drop-off; never while no one is followed. */
    boolean droppedOffBefore(String name) {
        Order order = kept.get(keyOf(name));
        return !current.key.isEmpty() && order != null && order.phase.ordinal() >= Phase.DELIVERING.ordinal();
    }

    /** Whether {@code name}'s order was kept for their own stop (not the followed one). */
    boolean keeps(String name) {
        String key = keyOf(name);
        return !key.isEmpty() && kept.containsKey(key);
    }

    /** Whether {@code name}'s customer was acknowledged as a new order. */
    boolean acknowledged(String name) {
        String key = keyOf(name);
        if (key.isEmpty()) return false;
        if (key.equals(current.key)) return current.acknowledged;
        Order order = kept.get(key);
        return order != null && order.acknowledged;
    }

    private DeliveryModel with(Map<String, Order> nextKept, Order nextCurrent, int accepted, int arrived) {
        return new DeliveryModel(nextKept, nextCurrent, accepted, arrived);
    }

    private DeliveryModel withCurrent(Order next) {
        return next == current ? this : with(kept, next, acceptedDuring, arrivedLeg);
    }

    /** Marks the followed order's {@code stage}. */
    DeliveryModel mark(Mark mark, CustomerMessages.Stage stage) {
        return withCurrent(current.withLedger(current.ledger.with(mark, stage)));
    }

    DeliveryModel unmark(Mark mark, CustomerMessages.Stage stage) {
        return withCurrent(current.withLedger(current.ledger.without(mark, stage)));
    }

    /** {@code stage} showed for the followed order at {@code uptimeMs} (its first time is kept). */
    DeliveryModel seen(CustomerMessages.Stage stage, long uptimeMs) {
        return withCurrent(current.withLedger(current.ledger.seen(stage, uptimeMs)));
    }

    DeliveryModel unseen(CustomerMessages.Stage stage) {
        return withCurrent(current.withLedger(current.ledger.unseen(stage)));
    }

    /** {@code stage}'s message went to the followed order's customer with {@code emojis}, in pickup leg {@code leg}. */
    DeliveryModel sent(CustomerMessages.Stage stage, Set<String> emojis, int leg) {
        Ledger next = current.ledger.with(Mark.SENT, stage).withEmojis(emojis);
        DeliveryModel out = withCurrent(current.withLedger(next));
        return stage == CustomerMessages.Stage.ARRIVED ? out.with(out.kept, out.current, acceptedDuring, leg) : out;
    }

    DeliveryModel at(Phase phase) {
        return withCurrent(current.at(phase));
    }

    DeliveryModel details(String store, List<String> items, CustomerMessages.DropoffStyle style) {
        return withCurrent(current.withDetails(store, items, style));
    }

    /** An offer was accepted while this delivery was under way. */
    DeliveryModel orderAccepted() {
        return with(kept, current, acceptedDuring + 1, arrivedLeg);
    }

    /**
     * A new order's customer was acknowledged (0.6.98): their order is kept with the hello started, so following them
     * later sends no second hello.
     */
    DeliveryModel acknowledge(String name) {
        String key = keyOf(name);
        if (key.isEmpty()) return this;
        if (key.equals(current.key)) {
            return withCurrent(current.acknowledge()
                    .withLedger(current.ledger.with(Mark.STARTED, CustomerMessages.Stage.GREETING)));
        }
        Order order = kept.get(key);
        if (order == null) order = Order.of(key);
        order = order.acknowledge().withLedger(order.ledger.with(Mark.STARTED, CustomerMessages.Stage.GREETING));
        return with(put(kept, order, null), current, acceptedDuring, arrivedLeg);
    }

    /** A new order's hello went to its customer (0.7.55): their next message is not their first. */
    DeliveryModel helloSent(String name, Set<String> emojis) {
        DeliveryModel known = acknowledge(name);
        String key = keyOf(name);
        if (key.isEmpty()) return this;
        if (key.equals(known.current.key)) {
            return known.withCurrent(known.current.withLedger(known.current.ledger
                    .with(Mark.SENT, CustomerMessages.Stage.GREETING).withEmojis(emojis)));
        }
        Order order = known.kept.get(key);
        order = order.withLedger(order.ledger.with(Mark.SENT, CustomerMessages.Stage.GREETING).withEmojis(emojis));
        return with(put(known.kept, order, null), known.current, acceptedDuring, arrivedLeg);
    }

    /**
     * Dasher's screens now follow {@code name}'s order. An order with no name yet becomes theirs (joined with what was
     * known of them); a named one is kept for its own stop. Nothing of one customer's ledger reaches another's.
     */
    DeliveryModel follow(String name) {
        String key = keyOf(name);
        if (key.equals(current.key)) return this;
        Order theirs = kept.get(key);
        Map<String, Order> nextKept;
        Order next;
        if (current.key.isEmpty()) {
            nextKept = put(kept, null, key);
            // A customer who has their arrived message, or whose store is known, keeps their own store (0.7.59): the
            // unnamed pickup looked at in between was another order's.
            next = (elsewhere(theirs) ? current.withDetails(theirs.store, theirs.items, theirs.style) : current)
                    .renamed(key).join(theirs);
        } else {
            nextKept = put(kept, current, key);
            next = theirs != null ? theirs : Order.of(key);
        }
        return with(nextKept, next, acceptedDuring, arrivedLeg);
    }

    private static boolean elsewhere(Order theirs) {
        return theirs != null && (!theirs.store.isEmpty() || theirs.ledger.sent(CustomerMessages.Stage.ARRIVED));
    }

    /** Whether {@code name}'s order is kept from a pickup of its own, as an unnamed one is followed now (0.7.59). */
    boolean returnsTo(String name) {
        return current.key.isEmpty() && elsewhere(kept.get(keyOf(name)));
    }

    /**
     * A pickup at another store begins with no customer named (0.6.88): the followed customer's order is kept for
     * their own stop, and the new pickup's order starts empty with that store.
     */
    DeliveryModel followUnnamed(String store) {
        Map<String, Order> nextKept = current.key.isEmpty() ? kept : put(kept, current, "");
        return with(nextKept, Order.of("").withDetails(store, null, null), acceptedDuring, arrivedLeg);
    }

    /** The same store's next order (0.6.88): its hello and wait are due again for the order followed. */
    DeliveryModel nextLegSameStore() {
        Ledger next = current.ledger.without(Mark.STARTED, CustomerMessages.Stage.GREETING)
                .without(Mark.GAVE_UP, CustomerMessages.Stage.GREETING)
                .unseen(CustomerMessages.Stage.GREETING)
                .unseen(CustomerMessages.Stage.WAITING_UPDATE);
        return withCurrent(current.withLedger(next));
    }

    /** {@code kept} with {@code add} put last and {@code drop}'s key left out, at most {@link #MAX_KEPT}. */
    private static Map<String, Order> put(Map<String, Order> kept, Order add, String drop) {
        LinkedHashMap<String, Order> next = new LinkedHashMap<>(kept);
        if (drop != null) next.remove(drop);
        if (add != null && !add.key.isEmpty()) {
            next.remove(add.key);
            next.put(add.key, add);
        }
        while (next.size() > MAX_KEPT) next.remove(next.keySet().iterator().next());
        return Collections.unmodifiableMap(next);
    }

    // ---- The record kept across a restart (0.7.31, MessageLedgerStore) ----

    /**
     * {@code key}'s customer as saved: "#" and two bytes of a digest with the delivery's own random {@code salt}, so
     * the phone's storage holds no name and many names share each code. "" stays "", and a code stays itself.
     */
    static String code(String key, long salt) {
        if (key == null || key.isEmpty() || key.startsWith("#")) return key == null ? "" : key;
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest((salt + ":" + key).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return String.format(Locale.US, "#%02x%02x", digest[0] & 0xff, digest[1] & 0xff);
        } catch (java.security.NoSuchAlgorithmException unavailable) {
            return "#none";
        }
    }

    /** The marks of every order, the followed one first: "accepted;arrived leg;order;order...". */
    String save(long salt) {
        StringBuilder out = new StringBuilder().append(acceptedDuring).append(';').append(arrivedLeg);
        List<Order> all = new ArrayList<>();
        all.add(current);
        all.addAll(kept.values());
        for (Order order : all) {
            out.append(';').append(code(order.key, salt)).append(',').append(order.acknowledged ? 1 : 0);
            for (Mark mark : Mark.values()) {
                Set<CustomerMessages.Stage> set = order.ledger.marks.get(mark);
                if (set == null) continue;
                for (CustomerMessages.Stage stage : set) {
                    out.append(',').append(mark.name()).append('=').append(stage.name());
                }
            }
        }
        return out.toString();
    }

    /** What {@link #save} wrote, its customers still codes ({@link #recognise}); null when it does not read. */
    static DeliveryModel restore(String saved) {
        try {
            String[] parts = saved.split(";");
            Order followed = null;
            Map<String, Order> others = Collections.emptyMap();
            for (int i = 2; i < parts.length; i++) {
                String[] fields = parts[i].split(",");
                Ledger ledger = Ledger.EMPTY;
                for (int f = 2; f < fields.length; f++) {
                    int eq = fields[f].indexOf('=');
                    ledger = ledger.with(Mark.valueOf(fields[f].substring(0, eq)),
                            CustomerMessages.Stage.valueOf(fields[f].substring(eq + 1)));
                }
                Order order = Order.of(fields[0]).withLedger(ledger);
                if ("1".equals(fields[1])) order = order.acknowledge();
                if (followed == null) followed = order;
                else others = put(others, order, null);
            }
            return followed == null ? null : new DeliveryModel(others, followed, Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]));
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** {@code name}, read on Dasher's screen after a restart: the order saved under their code is theirs again. */
    DeliveryModel recognise(String name, long salt) {
        String key = keyOf(name);
        if (key.isEmpty() || knows(name)) return this;
        String code = code(key, salt);
        if (code.equals(current.key)) return withCurrent(current.renamed(key));
        Order order = kept.get(code);
        return order == null ? this : with(put(kept, order.renamed(key), code), current, acceptedDuring, arrivedLeg);
    }

    /**
     * The orders in fixed words for the log (no names): how many, and how many are in each phase, e.g. "orders: 2
     * (1 at store, 1 accepted)".
     */
    String describe() {
        EnumMap<Phase, Integer> counts = new EnumMap<>(Phase.class);
        int total = 0;
        List<Order> all = new ArrayList<>(kept.values());
        if (!current.key.isEmpty() || current.phase != Phase.ACCEPTED || current.ledger != Ledger.EMPTY) {
            all.add(current);
        }
        for (Order order : all) {
            counts.merge(order.phase, 1, Integer::sum);
            total++;
        }
        StringBuilder out = new StringBuilder("orders: ").append(total);
        if (total > 0) {
            out.append(" (");
            boolean first = true;
            for (Map.Entry<Phase, Integer> one : counts.entrySet()) {
                if (!first) out.append(", ");
                out.append(one.getValue()).append(' ').append(one.getKey().words);
                first = false;
            }
            out.append(')');
        }
        if (acceptedDuring > 0) out.append("; accepted during: ").append(acceptedDuring);
        return out.toString();
    }
}

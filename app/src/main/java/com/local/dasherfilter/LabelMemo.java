package com.local.dasherfilter;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * A label's cleaned form, worked out once (0.7.34): over half of a slow read's time was the app's own, most of it
 * cleaning the same words again for every question asked of them. Pure functions of the words only. In memory only,
 * bounded, and emptied by {@link #clearAll} at every read of a screen that is neither an offer nor a delivery.
 */
final class LabelMemo {
    private static final int MOST = 600;
    private static final int LONGEST = 300;
    private static final java.util.List<LabelMemo> ALL = new java.util.concurrent.CopyOnWriteArrayList<>();

    private final ConcurrentHashMap<String, String> known = new ConcurrentHashMap<>();
    private final UnaryOperator<String> work;

    LabelMemo(UnaryOperator<String> work) {
        this.work = work;
        ALL.add(this);
    }

    String of(String raw) {
        if (raw.length() > LONGEST) return work.apply(raw);
        String done = known.get(raw);
        if (done != null) return done;
        done = work.apply(raw);
        if (known.size() >= MOST) known.clear();
        known.put(raw, done);
        return done;
    }

    static void clearAll() {
        for (LabelMemo memo : ALL) memo.known.clear();
    }
}

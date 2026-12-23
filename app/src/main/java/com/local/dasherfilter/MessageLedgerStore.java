package com.local.dasherfilter;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Which messages already went on the delivery under way, kept across a restart of the app (0.7.31; the owner, 22
 * December 2026: "New version just sent an erroneous second at the store message after updating mid-dash": the record
 * was in memory only, so the update forgot it). Never a name, a store or a message: each customer is a two-byte code
 * made with a random number new for each delivery ({@link DeliveryModel#code}). Deleted with the route, and never used
 * more than three hours after it was written.
 */
final class MessageLedgerStore {
    private static final String PREFS = "message_ledger";
    private static final long MAX_AGE_MS = 10_800_000L;
    private static final String SAVED_AT = "at";
    private static final String LEDGER = "ledger";

    private static String last;

    /** Written at once: an update can end the process the next moment. */
    static synchronized void save(Context context, String ledger) {
        if (ledger == null || ledger.isEmpty() || ledger.equals(last)) return;
        last = ledger;
        prefs(context).edit().putLong(SAVED_AT, System.currentTimeMillis()).putString(LEDGER, ledger).commit();
    }

    /** The saved record, or "" when there is none, it is over three hours old, or the clock moved backwards. */
    static synchronized String load(Context context) {
        SharedPreferences prefs = prefs(context);
        long age = System.currentTimeMillis() - prefs.getLong(SAVED_AT, 0);
        String ledger = prefs.getString(LEDGER, "");
        if (ledger.isEmpty()) return "";
        if (age < 0 || age > MAX_AGE_MS) {
            clear(context);
            return "";
        }
        return ledger;
    }

    static synchronized void clear(Context context) {
        last = null;
        SharedPreferences prefs = prefs(context);
        if (prefs.contains(LEDGER)) prefs.edit().clear().apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private MessageLedgerStore() {}
}

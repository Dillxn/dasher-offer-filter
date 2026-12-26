package com.local.dasherfilter;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Local preferences for optional customer delivery lifecycle messages. Keeps only the user's own choices (on/off,
 * message tone, which lifecycle stages prompt, emoji toggle, optional dasher first-name sign-off and the drop-off
 * message's optional signature line). Never stores
 * customer names, store names, food items, or message text.
 */
final class CustomerMessageStore {
    private static final String PREFS = "customer_messages";
    private static final String ENABLED = "enabled";
    private static final String TONE = "tone";
    private static final String EMOJI = "emoji";
    private static final String DASHER_NAME = "dasher_name";
    private static final String STAGE_PREFIX = "stage_";
    private static final String ACKNOWLEDGE = "acknowledge_on_accept";
    static final int MAX_DASHER_NAME_CHARS = 24;
    private static final String SIGNATURE_ON = "drop_off_signature_on";
    private static final String SIGNATURE = "drop_off_signature";
    static final int MAX_SIGNATURE_CHARS = 80;
    /** The owner's own default (0.7.70), used only once the switch is on. */
    static final String DEFAULT_SIGNATURE = "Jesus Loves You!";

    enum Tone {
        FRIENDLY("Friendly"),
        CASUAL("Casual"),
        PROFESSIONAL("Professional");

        final String label;

        Tone(String label) {
            this.label = label;
        }

        static Tone fromName(String raw) {
            if (raw != null) {
                for (Tone tone : values()) if (tone.name().equals(raw)) return tone;
            }
            return FRIENDLY;
        }
    }

    /** Immutable snapshot of the user's message preferences. */
    static final class Config {
        final boolean enabled;
        final Tone tone;
        final boolean includeEmoji;
        final String dasherName;
        final boolean greeting;
        final boolean waitingUpdate;
        final boolean onTheWay;
        final boolean dropOff;
        /**
         * The order acknowledgement (0.6.89; the owner: "the settings for dash messages doesn't have a toggle for order
         * acknowledgement on offer accept"): Automate dash steps' hello right after an accept, which names no one. The
         * Greeting switch is the pickup message that uses the customer's name.
         */
        final boolean acknowledge;
        /** Customer delivery messages' own switch: its cards, sent by your tap (0.6.92). */
        final boolean cards;
        /** Automate dash steps with its Send messages switch on: the steps' messages go by themselves (0.6.92). */
        final boolean autoSend;
        /** Holiday wishes on (0.7.53), and today's holiday then; NONE on any other day or with the switch off. */
        final boolean wishes;
        final Holiday holiday;
        /** The line under the drop-off message (0.7.70), or "" with its switch off. */
        final String signature;

        Config(boolean enabled, Tone tone, boolean includeEmoji, String dasherName,
               boolean greeting, boolean waitingUpdate, boolean onTheWay, boolean dropOff, boolean acknowledge) {
            this(enabled, tone, includeEmoji, dasherName, greeting, waitingUpdate, onTheWay, dropOff, acknowledge,
                    enabled, false);
        }

        /**
         * @param enabled whether the delivery is followed at all: Customer delivery messages or Automate dash steps on
         */
        Config(boolean enabled, Tone tone, boolean includeEmoji, String dasherName,
               boolean greeting, boolean waitingUpdate, boolean onTheWay, boolean dropOff, boolean acknowledge,
               boolean cards, boolean autoSend) {
            this(enabled, tone, includeEmoji, dasherName, greeting, waitingUpdate, onTheWay, dropOff, acknowledge,
                    cards, autoSend, false, Holiday.NONE, "");
        }

        private Config(boolean enabled, Tone tone, boolean includeEmoji, String dasherName,
                       boolean greeting, boolean waitingUpdate, boolean onTheWay, boolean dropOff, boolean acknowledge,
                       boolean cards, boolean autoSend, boolean wishes, Holiday holiday,
                       String signature) {
            this.enabled = enabled;
            this.tone = tone == null ? Tone.FRIENDLY : tone;
            this.includeEmoji = includeEmoji;
            this.dasherName = cleanDasherName(dasherName);
            this.greeting = greeting;
            this.waitingUpdate = waitingUpdate;
            this.onTheWay = onTheWay;
            this.dropOff = dropOff;
            this.acknowledge = acknowledge;
            this.cards = cards;
            this.autoSend = autoSend;
            this.wishes = wishes;
            this.holiday = wishes && holiday != null ? holiday : Holiday.NONE;
            this.signature = cleanSignature(signature);
        }

        /** The same preferences with Holiday wishes {@code on}, on {@code today}. */
        Config withWishes(boolean on, java.time.LocalDate today) {
            return new Config(enabled, tone, includeEmoji, dasherName, greeting, waitingUpdate, onTheWay, dropOff,
                    acknowledge, cards, autoSend, on, Holiday.on(today), signature);
        }

        /** The same preferences with {@code line} under the drop-off message while {@code on}. */
        Config withSignature(boolean on, String line) {
            return new Config(enabled, tone, includeEmoji, dasherName, greeting, waitingUpdate, onTheWay, dropOff,
                    acknowledge, cards, autoSend, wishes, holiday, on ? line : "");
        }

        boolean stageEnabled(CustomerMessages.Stage stage) {
            if (stage == null) return false;
            switch (stage) {
                case GREETING: return greeting;
                case WAITING_UPDATE: return waitingUpdate;
                case ON_THE_WAY: return onTheWay;
                case DROP_OFF: return dropOff;
                // The arrived message (Automate dash steps, 0.6.87) is a greeting: the Greeting stage's switch.
                case ARRIVED: return greeting;
                default: return false;
            }
        }

        int enabledStageCount() {
            return (greeting ? 1 : 0) + (waitingUpdate ? 1 : 0) + (onTheWay ? 1 : 0) + (dropOff ? 1 : 0);
        }
    }

    private static final String REPLY_THANKS = "reply_thanks";
    private static final String HOLIDAY_WISHES = "holiday_wishes";

    private CustomerMessageStore() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean enabled(Context context) {
        return prefs(context).getBoolean(ENABLED, false);
    }

    /**
     * Whether a delivery is followed (its stage, store and customer read in memory): Customer delivery messages or
     * Automate dash steps on (0.6.92: the steps run without the messages' cards).
     */
    static boolean tracking(Context context) {
        return enabled(context) || DashAutomationStore.enabled(context);
    }

    static void setEnabled(Context context, boolean on) {
        prefs(context).edit().putBoolean(ENABLED, on).apply();
    }

    static Tone tone(Context context) {
        return Tone.fromName(prefs(context).getString(TONE, Tone.FRIENDLY.name()));
    }

    static void setTone(Context context, Tone tone) {
        prefs(context).edit().putString(TONE, (tone == null ? Tone.FRIENDLY : tone).name()).apply();
    }

    static boolean includeEmoji(Context context) {
        return prefs(context).getBoolean(EMOJI, true);
    }

    static void setIncludeEmoji(Context context, boolean on) {
        prefs(context).edit().putBoolean(EMOJI, on).apply();
    }

    static String dasherName(Context context) {
        return cleanDasherName(prefs(context).getString(DASHER_NAME, ""));
    }

    static void setDasherName(Context context, String name) {
        prefs(context).edit().putString(DASHER_NAME, cleanDasherName(name)).apply();
    }

    static boolean stageEnabled(Context context, CustomerMessages.Stage stage) {
        if (stage == null) return false;
        return prefs(context).getBoolean(STAGE_PREFIX + stage.name(), true);
    }

    static boolean acknowledge(Context context) {
        return prefs(context).getBoolean(ACKNOWLEDGE, true);
    }

    static void setAcknowledge(Context context, boolean on) {
        prefs(context).edit().putBoolean(ACKNOWLEDGE, on).apply();
    }

    /** Whether a customer's thank-you is answered by itself (0.7.45), with Automate dash steps' messages on. */
    static boolean replyToThanks(Context context) {
        return prefs(context).getBoolean(REPLY_THANKS, true);
    }

    static void setReplyToThanks(Context context, boolean on) {
        prefs(context).edit().putBoolean(REPLY_THANKS, on).apply();
    }

    /** Whether a chat's first message on a holiday says so, and a customer's holiday wish is answered (0.7.53). */
    static boolean holidayWishes(Context context) {
        return prefs(context).getBoolean(HOLIDAY_WISHES, true);
    }

    static void setHolidayWishes(Context context, boolean on) {
        prefs(context).edit().putBoolean(HOLIDAY_WISHES, on).apply();
    }

    /** Whether the drop-off message ends with the signature line (0.7.70); off unless turned on. */
    static boolean signatureOn(Context context) {
        return prefs(context).getBoolean(SIGNATURE_ON, false);
    }

    static String signature(Context context) {
        return cleanSignature(prefs(context).getString(SIGNATURE, DEFAULT_SIGNATURE));
    }

    static void setSignature(Context context, boolean on, String line) {
        prefs(context).edit().putBoolean(SIGNATURE_ON, on).putString(SIGNATURE, cleanSignature(line)).apply();
    }

    static void setStageEnabled(Context context, CustomerMessages.Stage stage, boolean on) {
        if (stage == null) return;
        prefs(context).edit().putBoolean(STAGE_PREFIX + stage.name(), on).apply();
    }

    static Config load(Context context) {
        SharedPreferences p = prefs(context);
        boolean cards = p.getBoolean(ENABLED, false);
        boolean automation = DashAutomationStore.enabled(context);
        return new Config(
                cards || automation,
                Tone.fromName(p.getString(TONE, Tone.FRIENDLY.name())),
                p.getBoolean(EMOJI, true),
                p.getString(DASHER_NAME, ""),
                p.getBoolean(STAGE_PREFIX + CustomerMessages.Stage.GREETING.name(), true),
                p.getBoolean(STAGE_PREFIX + CustomerMessages.Stage.WAITING_UPDATE.name(), true),
                p.getBoolean(STAGE_PREFIX + CustomerMessages.Stage.ON_THE_WAY.name(), true),
                p.getBoolean(STAGE_PREFIX + CustomerMessages.Stage.DROP_OFF.name(), true),
                p.getBoolean(ACKNOWLEDGE, true),
                cards,
                automation && DashAutomationStore.sendsMessages(context))
                .withWishes(p.getBoolean(HOLIDAY_WISHES, true), java.time.LocalDate.now())
                .withSignature(p.getBoolean(SIGNATURE_ON, false), p.getString(SIGNATURE, DEFAULT_SIGNATURE));
    }

    static String summary(Context context) {
        Config cfg = load(context);
        StringBuilder out = new StringBuilder();
        out.append(cfg.tone.label);
        out.append(" · ").append(cfg.enabledStageCount()).append("/4 prompts");
        if (!cfg.includeEmoji) out.append(" · no emoji");
        if (!cfg.dasherName.isEmpty()) out.append(" · signed ").append(cfg.dasherName);
        if (DeliveryLocation.hasReadyLocation(context)) {
            out.append(" · GPS active");
        } else if (DeliveryLocation.hasPrecisePermission(context)) {
            out.append(" · GPS needs all the time");
        } else if (DeliveryLocation.hasAnyPermission(context)) {
            out.append(" · approx GPS");
        } else {
            out.append(" · GPS off");
        }
        return out.toString();
    }

    static String cleanDasherName(String raw) {
        return oneLine(raw, MAX_DASHER_NAME_CHARS);
    }

    static String cleanSignature(String raw) {
        return oneLine(raw, MAX_SIGNATURE_CHARS);
    }

    private static String oneLine(String raw, int most) {
        if (raw == null) return "";
        String trimmed = raw.replaceAll("\\s+", " ").trim();
        if (trimmed.length() <= most) return trimmed;
        // Never half an emoji.
        int end = Character.isHighSurrogate(trimmed.charAt(most - 1)) ? most - 1 : most;
        return trimmed.substring(0, end).trim();
    }
}

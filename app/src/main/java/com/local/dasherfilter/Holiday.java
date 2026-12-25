package com.local.dasherfilter;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The holidays a customer message may wish someone (0.7.53; the owner, Christmas Eve 2026: "I really think we should
 * add some holiday intelligence"). Pure: the phone's own date and fixed words. A wish goes once in a chat, in its first
 * message, and in the answer to a thank-you. Only days people greet each other on: no day of mourning, and no Mother's
 * or Father's Day, which not everyone can be wished.
 */
enum Holiday {
    NONE("", ""),
    NEW_YEARS_DAY("Happy New Year", "\uD83C\uDF89"),
    EASTER("Happy Easter", "\uD83D\uDC23"),
    INDEPENDENCE_DAY("Happy Fourth", "\uD83C\uDF86"),
    HALLOWEEN("Happy Halloween", "\uD83C\uDF83"),
    THANKSGIVING("Happy Thanksgiving", "\uD83E\uDD83"),
    CHRISTMAS("Merry Christmas", "\uD83C\uDF84"),
    NEW_YEARS_EVE("Happy New Year's Eve", "\uD83C\uDF89"),
    /** Never a day: what a customer may wish on any of them. */
    HOLIDAYS("Happy holidays", "\u2728");

    final String words;
    final String emoji;

    Holiday(String words, String emoji) {
        this.words = words;
        this.emoji = emoji;
    }

    /** The holiday of {@code day}, by the phone's own calendar. */
    static Holiday on(LocalDate day) {
        int month = day.getMonthValue(), date = day.getDayOfMonth();
        if (month == 1 && date == 1) return NEW_YEARS_DAY;
        if (month == 7 && date == 4) return INDEPENDENCE_DAY;
        if (month == 10 && date == 31) return HALLOWEEN;
        if (month == 12 && (date == 24 || date == 25)) return CHRISTMAS;
        if (month == 12 && date == 31) return NEW_YEARS_EVE;
        if (month == 11 && day.equals(day.with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY)))) {
            return THANKSGIVING;
        }
        return day.equals(easter(day.getYear())) ? EASTER : NONE;
    }

    /** Western Easter Sunday (the anonymous Gregorian computus). */
    static LocalDate easter(int year) {
        int a = year % 19, b = year / 100, c = year % 100;
        int h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30;
        int l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int n = h + l - 7 * m + 114;
        return LocalDate.of(year, n / 31, n % 31 + 1);
    }

    private static final Pattern GREETS = Pattern.compile("\\b(?:merry|happy|blessed|great|good|wonderful|nice|safe|"
            + "lovely|amazing|awesome)\\b");

    /** The holiday a customer's words wish the Dasher ("merry christmas to you!"), or NONE. */
    static Holiday wishedIn(String said) {
        if (said == null) return NONE;
        String text = said.toLowerCase(java.util.Locale.US).replaceAll("['\u2019`]", "").replaceAll("[^\\p{L}]+", " ");
        if (!GREETS.matcher(text).find()) return NONE;
        if (text.matches(".*\\b(?:christmas|xmas)\\b.*")) return CHRISTMAS;
        if (text.contains("new year")) return NEW_YEARS_DAY;
        if (text.contains("thanksgiving")) return THANKSGIVING;
        if (text.contains("easter")) return EASTER;
        if (text.contains("halloween")) return HALLOWEEN;
        return text.matches(".*\\bholidays?\\b.*") ? HOLIDAYS : NONE;
    }

    /** "Merry Christmas! 🎄", in the tone; "" on any other day. */
    String wish(boolean formal, boolean emojiOn) {
        return this == NONE ? "" : words + (formal ? "." : "!") + (emojiOn ? " " + emoji : "");
    }

    /** Any holiday's wish as a message of the app's carries it, with its emoji. */
    private static final Pattern ANY_WISH;
    static {
        StringBuilder all = new StringBuilder();
        for (Holiday day : values()) {
            if (day == NONE) continue;
            all.append(all.length() == 0 ? "" : "|").append(Pattern.quote(day.words)).append("(?: to you too)?[.!](?: ")
                    .append(Pattern.quote(day.emoji)).append(")?");
        }
        ANY_WISH = Pattern.compile("(?:" + all + ")");
    }

    /** Whether a message of the app's says a holiday wish. */
    static boolean saidIn(String message) {
        return message != null && ANY_WISH.matcher(message).find();
    }

    /**
     * {@code message} without its wish, for a chat that already has one (0.7.55, the owner: "it just sent merry Christmas
     * twice to a customer"). A message that was only the wish says thank you instead.
     */
    static String without(String message) {
        if (!saidIn(message)) return message;
        String rest = ANY_WISH.matcher(message).replaceAll("").replaceAll(" {2,}", " ").trim();
        return rest.isEmpty() ? message.contains("!") ? "Thank you!" : "Thank you." : rest;
    }

    /** A message's opening hello, with the emoji after it. */
    private static final Pattern HELLO = Pattern.compile("^((?:Hi|Hey|Hello|Morning|Good \\p{L}+)(?: [^.!]{1,24})?[.!])"
            + "(?: (?:\uD83D\uDC4B|\uD83C\uDF19|\uD83D\uDCCD))?(?= )");

    /** {@code message} with the wish right after its hello, its emoji in the hello's place; as it is with no hello. */
    String after(String message, boolean formal, boolean emojiOn) {
        if (this == NONE || message == null) return message;
        return HELLO.matcher(message).replaceFirst("$1 " + Matcher.quoteReplacement(wish(formal, emojiOn)));
    }
}

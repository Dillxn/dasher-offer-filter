package com.local.dasherfilter;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * A customer's thank-you, and the reply to it (0.7.45; the owner, 24 December 2026: "can we implement a good 'thank you'
 * detector to send replies?"). Pure words, no language model: a message is a thank-you only when every word in it is one
 * people use to say thanks. One word more ("thanks, the gate code is 12", "thanks but leave it at the side door") may ask
 * or tell something, and that message is the Dasher's to read.
 */
final class ThankYou {
    private static final int MOST_WORDS = 18;
    private static final Set<String> ROOTS = words("thanks thank thankyou thankyouu thx thnx thanx tks ty tysm tyvm tyty "
            + "gracias appreciate appreciated");
    /** What may stand beside it. A word that could ask, tell or place something is left out on purpose. */
    private static final Set<String> BESIDE = words("you u ya so very much soo sooo a an lot lots ton tons bunch million "
            + "again ok okay k kk alright great perfect awesome cool sounds good wonderful amazing excellent fantastic "
            + "nice sweet lovely best i we really truly it all this that thats its the for your ur help helping hard work "
            + "service delivery delivering food order update updates letting me us know heads up have having day night "
            + "evening morning afternoon weekend one rest of and too as well drive safe safely be careful stay warm dry "
            + "hi hello hey yes yep yay yea yeah aww oh wow lol haha god bless man sir maam dude bro buddy friend dear "
            + "sweetie hun kind kindly happy merry christmas holidays holiday new year to with muchas mil muy amable por "
            + "todo no worries worry problem rush hurry take time got received nothing driver dasher "
            + "xmas eve easter thanksgiving halloween family blessed yall both wish wishing hope");
    /** Asks or refuses, whatever else it says. */
    private static final java.util.regex.Pattern NOT_THANKS = java.util.regex.Pattern.compile(
            "\\b(?:no thanks|no thank|no ty|for nothing|have you|have u|got you|do not|you got|u got|you have (?:the|it|my"
                    + "|all|food|order)|take it|take the|take this|take that|take (?:your|ur) (?:food|order)|to me|to us)\\b");

    private static Set<String> words(String all) {
        return new HashSet<>(Arrays.asList(all.split(" ")));
    }

    /** Whether the whole message says thanks and nothing else. {@code dasherName} may be in it. */
    static boolean isThanks(String raw, String dasherName) {
        return onlyKind(raw, dasherName) && thanksIn(raw);
    }

    /** Whether the whole message is a holiday wish ("Merry Christmas to you and your family!"), with no thanks in it. */
    static boolean isWish(String raw, String dasherName) {
        return onlyKind(raw, dasherName) && !thanksIn(raw) && Holiday.wishedIn(raw) != Holiday.NONE;
    }

    private static boolean thanksIn(String raw) {
        if (raw.contains("\uD83D\uDE4F")) return true;
        for (String word : raw.toLowerCase(Locale.US).replaceAll("['\u2019`]", "").split("[^\\p{L}]+")) {
            if (ROOTS.contains(word) || ROOTS.contains(word.replaceAll("(\\p{L})\\1{2,}", "$1"))) return true;
        }
        return false;
    }

    /** Whether every word is one of thanks or kindness, and there is something to it. */
    private static boolean onlyKind(String raw, String dasherName) {
        if (raw == null || raw.length() > 200 || raw.indexOf('?') >= 0) return false;
        String text = raw.toLowerCase(Locale.US).replaceAll("['\u2019`]", "");
        // Digits are never thanks: a code, a number, a time.
        if (text.matches("(?s).*\\d.*")) return false;
        boolean hands = text.contains("\uD83D\uDE4F");
        String plain = text.replaceAll("[^\\p{L}]+", " ").trim();
        if (plain.isEmpty()) return hands;
        if (NOT_THANKS.matcher(plain).find()) return false;
        String[] words = plain.split(" ");
        if (words.length > MOST_WORDS) return false;
        String self = CustomerMessages.firstWordOf(dasherName).toLowerCase(Locale.US);
        for (int i = 0; i < words.length; i++) {
            // "thankssss", "youuu", "sooo": a letter held down is the same word.
            String word = words[i];
            String once = word.replaceAll("(\\p{L})\\1{2,}", "$1");
            if (ROOTS.contains(word) || ROOTS.contains(once)) continue;
            if (!self.isEmpty() && word.equals(self)) continue;
            // "No rush", "no hurry", "take your time" are kind; "hurry" and "rush" alone are not.
            if ((once.equals("hurry") || once.equals("rush") || once.equals("problem") || once.equals("worry")
                    || once.equals("nothing")) && (i == 0 || !words[i - 1].equals("no"))) return false;
            if (once.equals("take") && !(i + 2 < words.length && words[i + 2].equals("time"))) return false;
            if (!BESIDE.contains(word) && !BESIDE.contains(once)) return false;
        }
        return true;
    }

    /**
     * The customer's words of a notification's text: all of it, or what follows "Sam: " or "Message from Sam: ". Only a
     * lead of at most four words that names a customer or says it is a message is cut off.
     */
    static String said(String text, Set<String> customers) {
        if (text == null) return "";
        int colon = text.indexOf(':');
        if (colon <= 0 || colon > 48) return text;
        String lead = text.substring(0, colon);
        if (lead.trim().split("\\s+").length > 4) return text;
        return !nameIn(lead, customers).isEmpty() || saysMessage(lead) ? text.substring(colon + 1).trim() : text;
    }

    /** Whether a notification's title says it carries a customer's message. */
    static boolean saysMessage(String title) {
        if (title == null) return false;
        String plain = " " + title.toLowerCase(Locale.US).replaceAll("[^\\p{L}]+", " ") + " ";
        return plain.contains(" message ") || plain.contains(" messages ") || plain.contains(" customer ")
                || plain.contains(" chat ");
    }

    /** The one customer (lower-case first names) a title names, "" for none or two. */
    static String nameIn(String title, Set<String> customers) {
        if (title == null || customers == null) return "";
        String found = "";
        for (String word : title.toLowerCase(Locale.US).split("[^\\p{L}'\u2019-]+")) {
            if (!customers.contains(word) || word.equals(found)) continue;
            if (!found.isEmpty()) return "";
            found = word;
        }
        return found;
    }

    /**
     * The reply: short, and a wish for the day only once their order is delivered. A holiday they wished is wished back
     * in their own words, else today's (0.7.53); {@code only} when their message was that wish alone.
     */
    static String reply(CustomerMessageStore.Config config, boolean delivered, int hour, Holiday wished, boolean only) {
        CustomerMessageStore.Tone tone = config == null ? CustomerMessageStore.Tone.FRIENDLY : config.tone;
        boolean formal = tone == CustomerMessageStore.Tone.PROFESSIONAL;
        boolean emojiOn = config == null || config.includeEmoji;
        Holiday day = config == null || !config.wishes ? Holiday.NONE : wished != Holiday.NONE ? wished : config.holiday;
        if (day != Holiday.NONE) {
            if (only) return day.words + " to you too" + (formal ? "." : "!") + (emojiOn ? " " + day.emoji : "");
            return (formal ? "You're welcome." : tone == CustomerMessageStore.Tone.CASUAL ? "Anytime!"
                    : "You're welcome!") + " " + day.wish(formal, emojiOn);
        }
        String wish = "";
        if (delivered) {
            String part = hour >= 21 || hour < 5 ? "night" : hour >= 17 ? "evening" : "day";
            wish = " Have a " + (tone == CustomerMessageStore.Tone.PROFESSIONAL ? "good " : "great ") + part
                    + (tone == CustomerMessageStore.Tone.PROFESSIONAL ? "." : "!");
        }
        if (tone == CustomerMessageStore.Tone.PROFESSIONAL) return "You're welcome." + wish;
        String said = tone == CustomerMessageStore.Tone.CASUAL ? "Anytime!" : "You're welcome!";
        return said + wish + (config == null || config.includeEmoji ? " \uD83D\uDE0A" : "");
    }

    private ThankYou() {}
}

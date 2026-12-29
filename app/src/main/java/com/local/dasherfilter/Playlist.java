package com.local.dasherfilter;

import java.util.Locale;

/**
 * The NKJV Audio Bible playlist on YouTube (0.7.94), and where to start in it. Pure: no Android, no clock, no network.
 * The list is the playlist as it stood on 29 December 2026, in its own order; a video added to it later is not known
 * here, plays as YouTube plays it and is no place to resume.
 */
final class Playlist {
    static final String ID = "PLoWnT3pVn4Fme4G6yAHp8XBzAHgZm82ep";
    /** The channel's name, as YouTube names the artist of what it plays. */
    private static final String CHANNEL = "NKJV AUDIO BIBLE";
    /** What a video's length may differ by between YouTube's page and its player. */
    private static final long LENGTH_SLACK_MS = 3_000;
    /** This close to its end a video is finished: the next one is next. */
    private static final long FINISHED_MS = 5_000;

    static final class Video {
        final String id;
        final String title;
        final long lengthMs;

        Video(String id, String title, int seconds) {
            this.id = id;
            this.title = title;
            this.lengthMs = seconds * 1000L;
        }

        /** "Genesis 1 of 2", "Exodus". */
        String book() {
            return title.replace(" NKJV Audio Bible", "");
        }
    }

    /** A place in the playlist: which video (from 0) and how far into it. */
    static final class Place {
        final int video;
        final long positionMs;

        Place(int video, long positionMs) {
            this.video = video;
            this.positionMs = positionMs;
        }
    }

    static final Video[] VIDEOS = {
            new Video("EE055QU5ZM4", "Genesis NKJV Audio Bible 1 of 2", 8874),
            new Video("9_GqXCT2uUA", "Genesis NKJV Audio Bible 2 of 2", 8517),
            new Video("IN5eEfHF118", "Exodus NKJV Audio Bible", 14384),
            new Video("JtRIoC830sM", "Leviticus NKJV Audio Bible", 9850),
            new Video("Zj9s5DWKLJI", "Numbers NKJV Audio Bible", 13738),
            new Video("OrONkZCXS50", "Deuteronomy NKJV Audio Bible", 16724),
            new Video("y0RNxC-1ivg", "Joshua NKJV Audio Bible", 8482),
            new Video("bpOwGxORYzc", "Judges NKJV Audio Bible", 8270),
            new Video("cuL-_2O01lY", "Ruth NKJV Audio Bible", 1069),
            new Video("oD3JHw04CpI", "1st Samuel NKJV Audio Bible", 10784),
            new Video("nE1E4ynYu5I", "2nd Samuel NKJV Audio Bible", 8970),
            new Video("bU-4tcNokw0", "1st Kings NKJV Audio Bible", 10707),
            new Video("afNS2s2hDyE", "2nd Kings NKJV Audio Bible", 9958),
            new Video("SMylEZU9fkY", "1st Chronicles NKJV Audio Bible", 10071),
            new Video("fG4ApdXY9NE", "2nd Chronicles NKJV Audio Bible", 11354),
            new Video("Heds899dQhQ", "Ezra NKJV Audio Bible", 3272),
            new Video("yoqn461SDow", "Nehemiah NKJV Audio Bible", 4387),
            new Video("_ixbbH-ApUU", "Esther NKJV Audio Bible", 2586),
            new Video("zmA_rE4B78M", "Job NKJV Audio Bible", 8375),
            new Video("Xpn0FqFNKrw", "Psalms NKJV Audio Bible 1 of 2", 11319),
            new Video("p5AQnqvn_sM", "Psalms NKJV Audio Bible 2 of 2", 10502),
            new Video("B6PZu9aRCHU", "Proverbs NKJV Audio Bible", 7487),
            new Video("kGsDWoN_1hI", "Ecclesiastes NKJV Audio Bible", 2561),
            new Video("HbA0uibnzVo", "Song of Songs NKJV Audio Bible", 1409),
            new Video("aA6gVEDW9Hk", "Isaiah NKJV Audio Bible", 16367),
            new Video("79XnLgXfVqc", "Jeremiah NKJV Audio Bible", 18216),
            new Video("PepCD-gSqIk", "Lamentations NKJV Audio Bible", 1914),
            new Video("5-fcg7KQaw0", "Ezekiel NKJV Audio Bible", 17858),
            new Video("mE15XxxLIs8", "Daniel NKJV Audio Bible", 5413),
            new Video("NFKTOszV9pE", "Hosea NKJV Audio Bible", 2503),
            new Video("pO5WONPQkFE", "Joel NKJV Audio Bible", 871),
            new Video("zaGZyZ5wZsA", "Amos NKJV Audio Bible", 1978),
            new Video("Vzvr8d868cY", "Obadiah NKJV Audio Bible", 290),
            new Video("Dq0XZrTn1qs", "Jonah NKJV Audio Bible", 773),
            new Video("9zh_14bb-Qo", "Micah NKJV Audio Bible", 1699),
            new Video("zPzB6dk6xtA", "Nahum NKJV Audio Bible", 550),
            new Video("f74F0T-dELA", "Habakkuk NKJV Audio Bible", 691),
            new Video("91ZgdqW55zI", "Zephaniah NKJV Audio Bible", 771),
            new Video("jYKR1ndBspg", "Haggai NKJV Audio Bible", 484),
            new Video("SlI22bU6nxE", "Zechariah NKJV Audio Bible", 2718),
            new Video("g4zokwrffSc", "Malachi NKJV Audio Bible", 815),
            new Video("fDhuHunaTRM", "Matthew NKJV Audio Bible", 10243),
            new Video("mY66M9mkNmg", "Mark NKJV Audio Bible", 6224),
            new Video("6TZ5Pz4HT-A", "Luke NKJV Audio Bible", 10524),
            new Video("cNtVcooYKb4", "John NKJV Audio Bible", 8089),
            new Video("qjNpW6tUh8c", "Acts NKJV Audio Bible", 10120),
            new Video("e2qa2XeVtPs", "Romans NKJV Audio Bible", 4214),
            new Video("ygOiOrfuyMw", "1st Corinthians NKJV Audio Bible", 3782),
            new Video("JVgYhR6U1_8", "2nd Corinthians NKJV Audio Bible", 2454),
            new Video("85oixsXb6xU", "Galatians NKJV Audio Bible", 1327),
            new Video("D30bKhL7nZw", "Ephesians NKJV Audio Bible", 1300),
            new Video("0jk75xUFx9U", "Philippians NKJV Audio Bible", 932),
            new Video("FqhI_bxPgFo", "Colossians NKJV Audio Bible", 895),
            new Video("895TGhOfr0Y", "1st Thessalonians NKJV Audio Bible", 804),
            new Video("yq2MAJcuH2w", "2nd Thessalonians NKJV Audio Bible", 435),
            new Video("3kBUrm6QXdQ", "1st Timothy NKJV Audio Bible", 1017),
            new Video("E-FCL7hImmo", "2nd Timothy NKJV Audio Bible", 748),
            new Video("Oq4cVPKWVF4", "Titus NKJV Audio Bible", 446),
            new Video("xbu1ZFbrIds", "Philemon NKJV Audio Bible", 209),
            new Video("_cMSDTAXpNI", "Hebrews NKJV Audio Bible", 3212),
            new Video("TOHhMWgW90g", "James NKJV Audio Bible", 914),
            new Video("K1yiy8IeUWA", "1st Peter NKJV Audio Bible", 1025),
            new Video("mRRBsmI6mqo", "2nd Peter NKJV Audio Bible", 660),
            new Video("Ed4s8VOKnrQ", "1st John NKJV Audio Bible", 1033),
            new Video("7vb5jJsfpkc", "2nd John NKJV Audio Bible", 133),
            new Video("5ewI9UCLxpo", "3rd John NKJV Audio Bible", 128),
            new Video("ZV6e2oK_pxk", "Jude NKJV Audio Bible", 277),
            new Video("DEa-a1JTccc", "Revelation NKJV Audio Bible", 4649),
    };

    /** The number of the video with this YouTube id, or -1. */
    static int byId(String id) {
        for (int i = 0; i < VIDEOS.length; i++) if (VIDEOS[i].id.equals(id)) return i;
        return -1;
    }

    /**
     * Which video YouTube says it plays, or -1: by its title, else (YouTube may show titles translated) by the channel
     * and a length only one video has. A known title with another length is an advertisement shown over it: none.
     *
     * @param lengthMs what YouTube gives as the length; 0 or less when it gives none
     */
    static int match(String title, String artist, long lengthMs) {
        String said = plain(title);
        for (int i = 0; i < VIDEOS.length; i++) {
            if (!plain(VIDEOS[i].title).equals(said)) continue;
            return lengthMs <= 0 || sameLength(i, lengthMs) ? i : -1;
        }
        if (lengthMs <= 0 || !plain(CHANNEL).equals(plain(artist))) return -1;
        int found = -1;
        for (int i = 0; i < VIDEOS.length; i++) {
            if (!sameLength(i, lengthMs)) continue;
            if (found >= 0) return -1;
            found = i;
        }
        return found;
    }

    private static boolean sameLength(int video, long lengthMs) {
        return Math.abs(VIDEOS[video].lengthMs - lengthMs) <= LENGTH_SLACK_MS;
    }

    private static String plain(String words) {
        return words == null ? "" : words.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /**
     * Where to start, from the place last listened to: the beginning when there is none, the next video when that one
     * was finished (the first again after the last), else that place itself.
     */
    static Place start(Place last) {
        if (last == null || last.video < 0 || last.video >= VIDEOS.length) return new Place(0, 0);
        if (last.positionMs >= VIDEOS[last.video].lengthMs - FINISHED_MS) {
            return new Place((last.video + 1) % VIDEOS.length, 0);
        }
        return new Place(last.video, Math.max(0, last.positionMs));
    }

    /** The link that plays from {@code place} and goes on down the playlist. */
    static String link(Place place) {
        long seconds = place.positionMs / 1000;
        return "https://www.youtube.com/watch?v=" + VIDEOS[place.video].id + "&list=" + ID + "&index="
                + (place.video + 1) + (seconds > 0 ? "&t=" + seconds + "s" : "");
    }

    /** "Exodus, 1:02:10". */
    static String words(Place place) {
        long s = place.positionMs / 1000;
        String time = s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
        return VIDEOS[place.video].book() + ", " + time;
    }

    private Playlist() {}
}

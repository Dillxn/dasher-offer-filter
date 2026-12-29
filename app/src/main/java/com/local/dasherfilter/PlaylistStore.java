package com.local.dasherfilter;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The Audio Bible switch (0.7.94), off unless turned on through its own confirmation, and the one place last listened
 * to: the video and how far into it. Kept on this phone only.
 */
final class PlaylistStore {
    private static final String PREFS = "playlist";
    private static final String ENABLED = "enabled";
    private static final String VIDEO = "video";
    private static final String POSITION = "position_ms";

    static boolean enabled(Context context) {
        return prefs(context).getBoolean(ENABLED, false);
    }

    static void setEnabled(Context context, boolean on) {
        prefs(context).edit().putBoolean(ENABLED, on).apply();
    }

    /** The place last listened to, or null when nothing of the playlist was. */
    static Playlist.Place place(Context context) {
        SharedPreferences prefs = prefs(context);
        int video = Playlist.byId(prefs.getString(VIDEO, ""));
        return video < 0 ? null : new Playlist.Place(video, prefs.getLong(POSITION, 0));
    }

    static void setPlace(Context context, Playlist.Place place) {
        prefs(context).edit().putString(VIDEO, Playlist.VIDEOS[place.video].id)
                .putLong(POSITION, place.positionMs).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private PlaylistStore() {}
}

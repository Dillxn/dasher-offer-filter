package com.local.dasherfilter;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plays the Audio Bible playlist ({@link Playlist}) in the YouTube app when a listening device is connected (0.7.94; the
 * owner, 29 December 2026: "automatically plays or resumes this playlist in the official youtube app whenever an audio
 * listening device such as an aux cord are connected ... we need to resume the one they actually were listening to most
 * recently (not necessarily the last one chronologically in the list)"). Only while its own switch is on.
 *
 * <p>Two halves. It follows what YouTube says it plays (Android's media session, which notification access allows),
 * however the user started it, and keeps one place: the playlist's video heard last and how far into it
 * ({@link PlaylistStore}). And at a connection it starts from that place: Play, when YouTube still holds that video
 * paused, else YouTube opened at it. Other audio playing, a call, or YouTube already playing is left alone. It acts once
 * a connection, so a pause of the user's stays one.
 *
 * <p>All on the main thread, but the service's half ({@link Host}).
 */
final class PlaylistPlayer {
    static final String YOUTUBE = "com.google.android.youtube";

    /** The screen reader's half: it alone knows what is in front, and may open an app from the background. */
    interface Host {
        /** Opens YouTube when nothing on screen is in the way; answers on the main thread. */
        void open(Intent youtube, Answer answer);

        /** Brings back the app YouTube was opened over, if YouTube is still in front. */
        void back(Peek.Front front);
    }

    interface Answer {
        /**
         * @param refused why YouTube was not opened, null when it was
         * @param front the app to go back to once it plays (Dasher or a map); null to stay in YouTube
         */
        void opened(String refused, Peek.Front front);
    }

    /** From the connection to the first try: the phone moves its sound over, and a car may start its own music. */
    private static final long SETTLE_MS = 2_000;
    /** A try held off (an offer, a call, the lock) is made again this often, for {@link #WAIT_MS} at most. */
    private static final long RETRY_MS = 5_000;
    private static final long WAIT_MS = 10 * 60_000L;
    /**
     * A device back within this was never gone (Bluetooth drops out and changes its codec that way): what the user had
     * paused stays paused, and only what the drop itself stopped, playing until {@link #STOPPED_BY_IT_MS} before it,
     * goes on.
     */
    private static final long FLAP_MS = 10_000;
    private static final long STOPPED_BY_IT_MS = 3_000;
    /** How long YouTube's paused video gets to play before YouTube is opened instead. */
    private static final long PLAY_WAIT_MS = 3_000;
    /** How long an opened YouTube gets to start; and how long it plays before the app under it comes back. */
    private static final long START_WAIT_MS = 20_000;
    private static final long PLAYS_MS = 1_500;
    private static final long LOOK_MS = 500;
    /** The place is kept this often while it plays. */
    private static final long KEEP_MS = 15_000;
    /** Another video, or a jump back, is where the user listens only once it has played this long. */
    private static final long HEARD_MS = 10_000;
    private static final long JUMP_BACK_MS = 60_000;
    /** YouTube starting this far before the place asked for is moved to it, twice at most. */
    private static final long SEEK_SLACK_MS = 10_000;
    private static final long TARGET_MS = 90_000;

    private final Context context;
    private final Host host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final MediaSessionManager sessions;
    private final ComponentName listener;
    private boolean running;

    PlaylistPlayer(Context context, Host host) {
        this.context = context;
        this.host = host;
        audio = context.getSystemService(AudioManager.class);
        sessions = context.getSystemService(MediaSessionManager.class);
        listener = new ComponentName(context, OfferNotificationService.class);
    }

    /** As the switch and the notice say now: starts, stops, or tries again to follow YouTube. */
    void sync() {
        boolean on = PlaylistStore.enabled(context) && Consent.accepted(context);
        if (!on) {
            stop();
            return;
        }
        if (!running) {
            running = true;
            devicesKnown = false;
            if (audio != null) audio.registerAudioDeviceCallback(devices, main);
        }
        follow();
    }

    void stop() {
        if (!running) return;
        running = false;
        if (audio != null) audio.unregisterAudioDeviceCallback(devices);
        if (following) sessions.removeOnActiveSessionsChangedListener(sessionsChanged);
        following = false;
        attach(null);
        main.removeCallbacksAndMessages(null);
        connected.clear();
        gone.clear();
        waitUntil = 0;
        target = null;
    }

    // ---- Listening devices ----

    /** Listening devices connected now, by Android's id; and when each kind last left. */
    private final Map<Integer, String> connected = new HashMap<>();
    private final Map<String, Long> gone = new HashMap<>();
    /** Android first names every device already there: that is no connection. */
    private boolean devicesKnown;
    /** Whether YouTube played as the last device left. */
    private boolean stoppedByIt;

    private final AudioDeviceCallback devices = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
            boolean first = !devicesKnown;
            devicesKnown = true;
            long now = SystemClock.elapsedRealtime();
            boolean fresh = false;
            for (AudioDeviceInfo device : added) {
                if (!forListening(device)) continue;
                String kind = device.getType() + ":" + device.getProductName();
                boolean there = connected.containsValue(kind);
                connected.put(device.getId(), kind);
                Long left = gone.remove(kind);
                if (!first && !there && (left == null || now - left > FLAP_MS || stoppedByIt)) fresh = true;
            }
            if (!running || !fresh) return;
            log("a listening device connected");
            waitUntil = now + WAIT_MS;
            askedToPlay = false;
            heldWhy = "";
            main.removeCallbacks(attempt);
            main.postDelayed(attempt, SETTLE_MS);
        }

        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
            long now = SystemClock.elapsedRealtime();
            for (AudioDeviceInfo device : removed) {
                String kind = connected.remove(device.getId());
                if (kind == null) continue;
                gone.put(kind, now);
                stoppedByIt = youtube != null && (playing(youtube) || now - playedAt < STOPPED_BY_IT_MS);
            }
        }
    };

    private static boolean forListening(AudioDeviceInfo device) {
        if (!device.isSink()) return false;
        switch (device.getType()) {
            case AudioDeviceInfo.TYPE_WIRED_HEADPHONES:
            case AudioDeviceInfo.TYPE_WIRED_HEADSET:
            case AudioDeviceInfo.TYPE_LINE_ANALOG:
            case AudioDeviceInfo.TYPE_LINE_DIGITAL:
            case AudioDeviceInfo.TYPE_AUX_LINE:
            case AudioDeviceInfo.TYPE_USB_HEADSET:
            case AudioDeviceInfo.TYPE_USB_DEVICE:
            case AudioDeviceInfo.TYPE_USB_ACCESSORY:
            case AudioDeviceInfo.TYPE_DOCK:
            case AudioDeviceInfo.TYPE_DOCK_ANALOG:
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
            case AudioDeviceInfo.TYPE_BLE_HEADSET:
            case AudioDeviceInfo.TYPE_BLE_SPEAKER:
            case AudioDeviceInfo.TYPE_HEARING_AID:
                return true;
            default:
                return false;
        }
    }

    // ---- Starting ----

    /** Until when (since boot) this connection's start may still be made; 0 for none due. */
    private long waitUntil;
    private String heldWhy = "";
    /** YouTube's paused video was asked to play once for this connection. */
    private boolean askedToPlay;
    private final Runnable attempt = this::attempt;

    /** The phone was unlocked: a start that waited for it goes now. */
    void unlocked() {
        if (!running || waitUntil == 0) return;
        main.removeCallbacks(attempt);
        main.postDelayed(attempt, LOOK_MS);
    }

    private void attempt() {
        if (!running || waitUntil == 0) return;
        if (connected.isEmpty()) {
            finish("disconnected before it could start");
            return;
        }
        if (SystemClock.elapsedRealtime() > waitUntil) {
            finish("not started: it had to wait too long");
            return;
        }
        if (audio != null && audio.getMode() != AudioManager.MODE_NORMAL) {
            hold("a call is under way");
            return;
        }
        follow();
        try {
            for (MediaController other : sessions.getActiveSessions(listener)) {
                if (!playing(other)) continue;
                finish(YOUTUBE.equals(other.getPackageName()) ? "YouTube already plays" : "other audio plays: left alone");
                return;
            }
        } catch (SecurityException noAccess) {
            // Without notification access nothing says what plays: YouTube is opened, at the place last kept.
        }
        Playlist.Place place = Playlist.start(PlaylistStore.place(context));
        if (!askedToPlay && youtube != null && place.positionMs > 0
                && place.video == videoOf(youtube.getMetadata())) {
            askedToPlay = true;
            aim(place);
            youtube.getTransportControls().play();
            log("asked YouTube to play on");
            // Looked at once more: playing by then, it is done; else YouTube is opened.
            main.postDelayed(attempt, PLAY_WAIT_MS);
            return;
        }
        open(place);
    }

    private void open(Playlist.Place place) {
        Intent link = new Intent(Intent.ACTION_VIEW, Uri.parse(Playlist.link(place))).setPackage(YOUTUBE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        host.open(link, (refused, front) -> {
            if (!running || waitUntil == 0) return;
            if (refused != null) {
                hold(refused);
                return;
            }
            aim(place);
            finish("opened YouTube at video " + (place.video + 1) + ", " + place.positionMs / 60_000 + " min in");
            awaitStart(front, SystemClock.elapsedRealtime(), 0, false);
        });
    }

    private void hold(String why) {
        if (!why.equals(heldWhy)) log("waiting: " + why);
        heldWhy = why;
        main.removeCallbacks(attempt);
        main.postDelayed(attempt, RETRY_MS);
    }

    private void finish(String how) {
        waitUntil = 0;
        main.removeCallbacks(attempt);
        log(how);
    }

    /** Looks until YouTube plays (an advertisement counts), then brings back what it was opened over. */
    private void awaitStart(Peek.Front front, long openedAt, long playsSince, boolean asked) {
        main.postDelayed(() -> {
            if (!running) return;
            long now = SystemClock.elapsedRealtime();
            follow();
            boolean plays = youtube != null && playing(youtube);
            long since = !plays ? 0 : playsSince == 0 ? now : playsSince;
            boolean ask = asked;
            // Opened at the place but paused (YouTube's autoplay off): Play, once.
            if (!plays && !ask && youtube != null && now - openedAt > START_WAIT_MS / 3) {
                youtube.getTransportControls().play();
                ask = true;
            }
            boolean started = plays && now - since >= PLAYS_MS;
            if (!started && now - openedAt < START_WAIT_MS) {
                awaitStart(front, openedAt, since, ask);
                return;
            }
            log(started ? "YouTube plays" : following ? "YouTube did not start" : "cannot tell whether YouTube plays");
            if (front == null) return;
            host.back(front);
            if (started) main.postDelayed(this::playOnBehind, PLAY_WAIT_MS);
        }, LOOK_MS);
    }

    /** YouTube may stop as it leaves the screen (no Premium, no picture-in-picture): asked once to play on. */
    private void playOnBehind() {
        if (!running || connected.isEmpty() || (youtube != null && playing(youtube))) return;
        log("YouTube stopped as it left the screen" + (youtube == null ? "" : "; asked to play on"));
        if (youtube != null) youtube.getTransportControls().play();
    }

    // ---- Following YouTube ----

    private boolean following;
    private MediaController youtube;
    /** The playlist's video YouTube is on, or -1; whether another was before it here, and since when (since boot). */
    private int current = -1;
    private boolean changed;
    private long currentSince;
    /** Since when it has played without a stop; 0 while it does not. */
    private long playingSince;
    /** The place a start of ours asked for, until YouTube is there; nothing is kept meanwhile. */
    private Playlist.Place target;
    /** When YouTube was last known to play (since boot). */
    private long playedAt;
    private boolean wasPlaying;
    private long targetUntil;
    private int seeks;
    private long soughtAt;

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChanged = this::pick;
    private final Runnable keep = this::look;
    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata metadata) {
            look();
        }

        @Override public void onPlaybackStateChanged(PlaybackState state) {
            look();
        }

        @Override public void onSessionDestroyed() {
            attach(null);
        }
    };

    /** Follows YouTube's media session; without notification access, tried again at the next chance. */
    private void follow() {
        if (sessions == null) return;
        try {
            if (!following) {
                sessions.addOnActiveSessionsChangedListener(sessionsChanged, listener, main);
                following = true;
            }
            pick(sessions.getActiveSessions(listener));
        } catch (SecurityException noAccess) {
            following = false;
        }
    }

    private void pick(List<MediaController> active) {
        if (!running) return;
        MediaController found = null;
        if (active != null) for (MediaController one : active) {
            if (YOUTUBE.equals(one.getPackageName())) {
                found = one;
                break;
            }
        }
        if (found != null && youtube != null && found.getSessionToken().equals(youtube.getSessionToken())) return;
        attach(found);
    }

    private void attach(MediaController next) {
        if (youtube != null) youtube.unregisterCallback(callback);
        main.removeCallbacks(keep);
        youtube = next;
        current = -1;
        changed = false;
        playingSince = 0;
        wasPlaying = false;
        if (next == null) return;
        next.registerCallback(callback, main);
        look();
    }

    private static boolean playing(MediaController controller) {
        PlaybackState state = controller.getPlaybackState();
        return state != null && state.getState() == PlaybackState.STATE_PLAYING;
    }

    private static int videoOf(MediaMetadata meta) {
        if (meta == null) return -1;
        String title = meta.getString(MediaMetadata.METADATA_KEY_TITLE);
        if (title == null) title = meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        return Playlist.match(title, meta.getString(MediaMetadata.METADATA_KEY_ARTIST),
                meta.getLong(MediaMetadata.METADATA_KEY_DURATION));
    }

    /** One look at what YouTube says: keeps the place when it is one the user listens to. */
    private void look() {
        main.removeCallbacks(keep);
        if (!running || youtube == null) return;
        PlaybackState state = youtube.getPlaybackState();
        int video = videoOf(youtube.getMetadata());
        long now = SystemClock.elapsedRealtime();
        boolean plays = state != null && state.getState() == PlaybackState.STATE_PLAYING;
        // Its stop is the last moment it played.
        if (plays || wasPlaying) playedAt = now;
        wasPlaying = plays;
        if (video != current) {
            changed = current >= 0;
            current = video;
            currentSince = now;
            playingSince = 0;
        }
        if (video < 0 || state == null) return;
        // The moment it pauses still counts: that is the place exactly.
        boolean paused = state.getState() == PlaybackState.STATE_PAUSED && playingSince > 0;
        if (plays) {
            if (playingSince == 0) playingSince = now;
            main.postDelayed(keep, now - playingSince < HEARD_MS || target != null ? HEARD_MS / 4 : KEEP_MS);
        }
        long heard = playingSince == 0 ? 0 : now - playingSince;
        if (plays || paused) consider(video, position(state, plays, now), plays, heard, now);
        if (!plays && state.getState() != PlaybackState.STATE_BUFFERING) playingSince = 0;
    }

    private long position(PlaybackState state, boolean plays, long now) {
        long at = state.getPosition();
        long updated = state.getLastPositionUpdateTime();
        // The next video's name can come before its position: until then the old position is the last video's.
        if (changed && updated < currentSince) return playingSince == 0 ? 0 : now - playingSince;
        if (plays && updated > 0) at += (long) ((now - updated) * state.getPlaybackSpeed());
        return Math.max(0, Math.min(at, Playlist.VIDEOS[current].lengthMs));
    }

    private void consider(int video, long at, boolean plays, long heard, long now) {
        if (target != null) {
            if (video == target.video && at < target.positionMs - SEEK_SLACK_MS && now < targetUntil) {
                if (plays && seeks < 2 && now - soughtAt > HEARD_MS / 4) {
                    seeks++;
                    soughtAt = now;
                    log("YouTube began before the place kept: moved to it");
                    youtube.getTransportControls().seekTo(target.positionMs);
                }
                return;
            }
            if (video != target.video && heard < HEARD_MS) return;
            target = null;
        }
        Playlist.Place kept = PlaylistStore.place(context);
        boolean elsewhere = kept != null && (kept.video != video || at < kept.positionMs - JUMP_BACK_MS);
        if ((kept == null || elsewhere) && heard < HEARD_MS) return;
        if (kept == null || kept.video != video) log("now follows video " + (video + 1));
        PlaylistStore.setPlace(context, new Playlist.Place(video, at));
    }

    private void aim(Playlist.Place place) {
        target = place;
        targetUntil = SystemClock.elapsedRealtime() + TARGET_MS;
        seeks = 0;
        soughtAt = 0;
    }

    private void log(String line) {
        DiagnosticLog.log(context, "playlist", line);
    }
}

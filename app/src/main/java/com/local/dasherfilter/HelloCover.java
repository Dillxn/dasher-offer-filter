package com.local.dasherfilter;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * Over Dasher's Directions button alone while the accept message goes out (0.7.32; the owner, 22 December 2026: "it let
 * me accidentally skip the acknowledgement text by hitting directions after accept"). It says what is happening and
 * takes one tap out of habit; a second one, {@link #HABIT_MS} later, is meant: the message is left out and directions
 * open. The rest of the screen stays Dasher's, and it goes by itself {@link #STALE_MS} after the last read that wanted
 * it, so it never lingers over another screen. Main thread only, but for {@link #up}.
 */
final class HelloCover {
    static final long STALE_MS = 4_000L;
    /** A second tap sooner than this is the same habit. */
    static final long HABIT_MS = 700L;
    /** Longest a hello's cover may be asked for, from when its delivery screen first showed. */
    static final long LONGEST_MS = 15_000L;

    static final String FIRST = "Sending hello first, then directions\u2026";
    static final String AGAIN = "Sending hello\u2026 tap again to skip it";

    private final AccessibilityService service;
    private final Runnable skip;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable stale = this::hide;
    private TextView view;
    private Rect at;
    private long firstTapAt = -1;
    private long tookAt = -1;
    private volatile boolean up;

    HelloCover(AccessibilityService service, Runnable skip) {
        this.service = service;
        this.skip = skip;
    }

    boolean up() {
        return up;
    }

    /** Whether the touch that landed at {@code touchAt} was on the cover (the same event, by its own time). */
    boolean took(long touchAt) {
        return tookAt >= 0 && Math.abs(touchAt - tookAt) <= 2;
    }

    @SuppressLint("ClickableViewAccessibility")
    void show(Rect bounds) {
        main.removeCallbacks(stale);
        main.postDelayed(stale, STALE_MS);
        if (view != null && bounds.equals(at)) return;
        WindowManager windows = service.getSystemService(WindowManager.class);
        if (windows == null) return;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(bounds.width(), bounds.height(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = bounds.left;
        params.y = bounds.top;
        try {
            if (view != null) {
                windows.updateViewLayout(view, params);
                at = new Rect(bounds);
                return;
            }
            Ui ui = new Ui(service);
            TextView next = new TextView(service);
            next.setText(firstTapAt < 0 ? FIRST : AGAIN);
            next.setTextColor(0xFFFFFFFF);
            next.setAutoSizeTextTypeUniformWithConfiguration(10, 15, 1, TypedValue.COMPLEX_UNIT_SP);
            next.setPadding(ui.dp(8), 0, ui.dp(8), 0);
            next.setTypeface(Ui.MEDIUM);
            next.setGravity(Gravity.CENTER);
            next.setMaxLines(2);
            GradientDrawable fill = new GradientDrawable();
            fill.setColor(ui.accent);
            fill.setCornerRadius(Math.min(bounds.height() / 2f, ui.dp(28)));
            next.setBackground(fill);
            next.setOnTouchListener((touched, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) tapped(event.getEventTime());
                return true;
            });
            windows.addView(next, params);
            view = next;
            at = new Rect(bounds);
            up = true;
            DiagnosticLog.log(service, "dashflow", "Directions covered while the hello goes out");
        } catch (RuntimeException refused) {
            DiagnosticLog.logOnChange(service, "accessibility", "hello-cover",
                    "hello cover unavailable: " + refused.getClass().getSimpleName());
            hide();
        }
    }

    private void tapped(long eventAt) {
        tookAt = eventAt;
        long now = SystemClock.uptimeMillis();
        if (firstTapAt < 0) {
            firstTapAt = now;
            if (view != null) view.setText(AGAIN);
            DiagnosticLog.log(service, "dashflow", "your tap on Directions was held: the hello goes first");
        } else if (now - firstTapAt >= HABIT_MS) {
            main.post(() -> {
                hide();
                newDelivery();
                skip.run();
            });
        }
    }

    /** The next cover's first tap is a habit's again. */
    void newDelivery() {
        firstTapAt = -1;
    }

    void hide() {
        main.removeCallbacks(stale);
        up = false;
        at = null;
        if (view == null) return;
        TextView gone = view;
        view = null;
        try {
            service.getSystemService(WindowManager.class).removeViewImmediate(gone);
        } catch (RuntimeException alreadyGone) {
            // The window was removed with the service.
        }
    }
}

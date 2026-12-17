package com.local.dasherfilter;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/**
 * The store Dasher's directions head to, beside the filter tab while you drive to a pickup (0.6.88; the owner, after a
 * dash on 0.6.87: "floating tab should say restaurant name when in gps view going to restaurant"): "🌯 Bubbakoo's
 * Burritos" on the page's own colour, ringed like the tab, cut short with "…" where it would not fit. Touches pass
 * through it to Dasher; it is read out as "Heading to" the store. Its words are Dasher's own, on Dasher's own screen;
 * nothing of them is kept.
 */
@SuppressLint("ViewConstructor")
final class StoreTag extends View {
    static final int HEIGHT_DP = 28;

    private final Ui ui;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pill = new RectF();
    private String store = "";
    private String shown = "";
    private int widest;

    StoreTag(Context context, Ui ui) {
        super(context);
        this.ui = ui;
        text.setTypeface(Ui.MEDIUM);
        text.setTextSize(Math.min(ui.sp(14), ui.dp(18)));
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Math.max(1, ui.dp(1)));
    }

    /** The store, and the widest it may be drawn (pixels): longer names end in "…". */
    void show(String store, int widest) {
        String name = store == null ? "" : store.trim();
        if (name.equals(this.store) && widest == this.widest) return;
        this.store = name;
        this.widest = widest;
        String emoji = FoodEmoji.matchStore(name);
        String full = emoji == null ? name : emoji + " " + name;
        float room = Math.max(0, widest - ui.dp(20));
        shown = TextUtils.ellipsize(full, text, room, TextUtils.TruncateAt.END).toString();
        setContentDescription("Heading to " + name);
        requestLayout();
        invalidate();
    }

    /** The store it names. */
    String store() {
        return store;
    }

    /** What it says, as drawn. */
    String label() {
        return shown;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = Math.round(text.measureText(shown) + ui.dp(20));
        if (widest > 0) width = Math.min(width, widest);
        setMeasuredDimension(width, ui.dp(HEIGHT_DP));
    }

    @Override protected void onDraw(Canvas canvas) {
        float height = getHeight();
        float round = height / 2;
        pill.set(0, 0, getWidth(), height);
        fill.setColor(ui.surface);
        canvas.drawRoundRect(pill, round, round, fill);
        float inset = ring.getStrokeWidth() / 2;
        pill.inset(inset, inset);
        ring.setColor(ui.dark ? 0x40FFFFFF : 0x330B0B0B);
        canvas.drawRoundRect(pill, round - inset, round - inset, ring);
        text.setColor(ui.ink);
        Paint.FontMetrics metrics = text.getFontMetrics();
        canvas.drawText(shown, ui.dp(10), round - (metrics.ascent + metrics.descent) / 2, text);
    }
}

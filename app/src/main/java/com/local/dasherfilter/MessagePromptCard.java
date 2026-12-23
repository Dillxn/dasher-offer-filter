package com.local.dasherfilter;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Floating per-send approval card shown over Dasher's delivery screens when customer lifecycle messages are enabled.
 * Displays the detected stage, situation cues, and exact customized message text; nothing is ever sent until the user
 * explicitly taps Send. Skip leaves the stage's message unsent (0.6.84: Skip replaced Swap, Copy and the ✕; the owner,
 * 16 December 2026: "remove the swap and copy buttons and replace with skip"). With dash flow automation on, the
 * picked-up message's card says that GPS directions open next, whether it is sent or skipped. Styled with {@link Ui}
 * to match Offer Filter's day and night surfaces.
 */
@SuppressLint({"ViewConstructor", "SetTextI18n"})
final class MessagePromptCard extends LinearLayout {
    interface Listener {
        void sendApproved(CustomerMessages.Prompt prompt);
        void cycleStage();
        void skipPrompt(CustomerMessages.Prompt prompt);
    }

    static final int MAX_WIDTH_DP = 360;
    static final int SIDE_MARGIN_DP = 12;
    static final int BELOW_STATUS_DP = 54;

    private final Ui ui;
    private final Listener listener;
    private final TextView stagePill;
    private final TextView sentTag;
    private final TextView contextHint;
    private final TextView preview;
    private final Button sendButton;
    private final Button skipButton;
    private final TextView nextStep;
    private final LinearLayout actions;
    private final TextView skipSmall;
    private CustomerMessages.Prompt current;
    /** One line until tapped (0.7.37; the owner: "I hit skip on one message because the thing was in the way"). */
    private boolean small;
    private Runnable resized;

    MessagePromptCard(Context context, Ui ui, Listener listener) {
        super(context);
        this.ui = ui;
        this.listener = listener;
        setOrientation(VERTICAL);
        setBackground(ui.rounded(ui.surface, ui.dark ? 0x40FFFFFF : 0x330B0B0B, 16));
        setElevation(ui.dp(6));
        int padH = ui.dp(14);
        int padV = ui.dp(10);
        setPadding(padH, padV, padH, padV);

        // Header row: tappable stage pill (cycles stage) + optional "Sent" tag.
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        stagePill = new TextView(context);
        stagePill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        stagePill.setTypeface(Ui.MEDIUM);
        stagePill.setTextColor(ui.link);
        stagePill.setBackground(ui.rounded(ui.dark ? 0x268AB4F0 : 0x1A256ABF, 0, 10));
        stagePill.setPadding(ui.dp(9), ui.dp(4), ui.dp(9), ui.dp(4));
        stagePill.setClickable(true);
        stagePill.setFocusable(true);
        stagePill.setContentDescription("Switch message stage");
        stagePill.setOnClickListener(v -> {
            if (small) {
                small = false;
                if (current != null) show(current);
                if (resized != null) resized.run();
            } else if (this.listener != null) {
                this.listener.cycleStage();
            }
        });
        header.addView(stagePill);

        sentTag = new TextView(context);
        sentTag.setText("Sent");
        sentTag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        sentTag.setTypeface(Ui.MEDIUM);
        sentTag.setTextColor(Ui.GOOD);
        sentTag.setPadding(ui.dp(8), 0, 0, 0);
        sentTag.setVisibility(GONE);
        header.addView(sentTag);

        LinearLayout spacer = new LinearLayout(context);
        header.addView(spacer, new LayoutParams(0, 1, 1f));
        skipSmall = new TextView(context);
        skipSmall.setText("\u2715");
        skipSmall.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        skipSmall.setTextColor(ui.inkSecondary);
        skipSmall.setGravity(Gravity.CENTER);
        skipSmall.setMinWidth(ui.dp(40));
        skipSmall.setMinHeight(ui.dp(32));
        skipSmall.setContentDescription("Skip this message");
        skipSmall.setVisibility(GONE);
        header.addView(skipSmall);
        addView(header, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Context hint line (store + emoji + situational cues).
        contextHint = new TextView(context);
        contextHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        contextHint.setTextColor(ui.inkSecondary);
        contextHint.setSingleLine(true);
        contextHint.setEllipsize(TextUtils.TruncateAt.END);
        contextHint.setPadding(0, ui.dp(3), 0, ui.dp(4));
        addView(contextHint, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Message body preview.
        preview = new TextView(context);
        preview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        preview.setTextColor(ui.ink);
        preview.setLineSpacing(0, 1.15f);
        preview.setMaxLines(4);
        preview.setEllipsize(TextUtils.TruncateAt.END);
        preview.setPadding(0, 0, 0, ui.dp(8));
        addView(preview, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Action row: Send (primary) and Skip (this stage's message is not sent).
        actions = new LinearLayout(context);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        sendButton = compactButton(context, "Send", true);
        sendButton.setOnClickListener(v -> {
            if (this.listener != null && current != null && sendButton.isEnabled()) {
                sendButton.setEnabled(false);
                sendButton.setText("Sending…");
                this.listener.sendApproved(current);
            }
        });
        LayoutParams sendParams = new LayoutParams(0, ui.dp(38), 1.3f);
        sendParams.setMarginEnd(ui.dp(6));
        actions.addView(sendButton, sendParams);

        skipButton = compactButton(context, "Skip", false);
        skipButton.setContentDescription("Skip this message");
        skipButton.setOnClickListener(v -> {
            if (this.listener != null && current != null && skipButton.isEnabled()) {
                skipButton.setEnabled(false);
                sendButton.setEnabled(false);
                this.listener.skipPrompt(current);
            }
        });
        skipSmall.setOnClickListener(v -> skipButton.performClick());
        LayoutParams skipParams = new LayoutParams(0, ui.dp(38), 1f);
        actions.addView(skipButton, skipParams);

        addView(actions, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // What dash flow automation does next (the picked-up message only).
        nextStep = new TextView(context);
        nextStep.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        nextStep.setTextColor(ui.inkSecondary);
        nextStep.setSingleLine(true);
        nextStep.setEllipsize(TextUtils.TruncateAt.END);
        nextStep.setPadding(0, ui.dp(6), 0, 0);
        nextStep.setText("Then GPS directions open (Settings → Automate dash steps)");
        nextStep.setVisibility(GONE);
        addView(nextStep, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private Button compactButton(Context context, String label, boolean primary) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTypeface(Ui.MEDIUM, Typeface.NORMAL);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setPadding(ui.dp(10), 0, ui.dp(10), 0);
        button.setMinHeight(ui.dp(38));
        button.setMinimumHeight(ui.dp(38));
        button.setStateListAnimator(null);
        ui.style(button, primary);
        return button;
    }

    /** Whether it shows as one line; the overlay narrows its window then. */
    boolean small() {
        return small;
    }

    /** As one line until it is tapped; {@code whenResized} runs once it opens. */
    void startSmall(Runnable whenResized) {
        small = true;
        resized = whenResized;
    }

    void show(CustomerMessages.Prompt prompt) {
        // The same suggestion shown again (the overlay re-syncs often) keeps a tap already in flight: Send stays
        // "Sending…" and Skip stays off until the card goes or a new suggestion comes.
        boolean again = prompt != null && prompt.equals(current);
        current = prompt;
        if (prompt == null) return;
        stagePill.setText(small ? "Not sent: " + prompt.badge + " ▸" : prompt.badge + " ▾");
        stagePill.setContentDescription(small ? "Open the message not sent" : "Switch message stage");
        skipSmall.setVisibility(small ? VISIBLE : GONE);
        preview.setVisibility(small ? GONE : VISIBLE);
        actions.setVisibility(small ? GONE : VISIBLE);
        int padV = ui.dp(small ? 3 : 10);
        setPadding(ui.dp(small ? 6 : 14), padV, ui.dp(small ? 2 : 14), padV);
        sentTag.setVisibility(prompt.alreadySent ? VISIBLE : GONE);
        contextHint.setText(prompt.contextHint);
        contextHint.setVisibility(small || prompt.contextHint.isEmpty() ? GONE : VISIBLE);
        preview.setText(prompt.message);
        if (!again) {
            sendButton.setEnabled(true);
            sendButton.setText(prompt.alreadySent ? "Send again" : "Send");
            skipButton.setEnabled(true);
        }
        boolean directionsNext = prompt.stage == CustomerMessages.Stage.ON_THE_WAY
                && DashAutomationStore.enabled(getContext());
        nextStep.setVisibility(directionsNext && !small ? VISIBLE : GONE);
        setContentDescription("Customer message suggestion for " + prompt.badge + ": " + prompt.message
                + (directionsNext ? ". Then GPS directions open." : ""));
    }

    /** Send and Skip back on: the tap in flight sent nothing (an offer came, or the customer changed). */
    void ready() {
        if (current == null) return;
        sendButton.setEnabled(true);
        sendButton.setText(current.alreadySent ? "Send again" : "Send");
        skipButton.setEnabled(true);
    }

    CustomerMessages.Prompt current() {
        return current;
    }
}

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
 * explicitly taps Send. Styled with {@link Ui} to match Offer Filter's day and night surfaces.
 */
@SuppressLint({"ViewConstructor", "SetTextI18n"})
final class MessagePromptCard extends LinearLayout {
    interface Listener {
        void sendApproved(CustomerMessages.Prompt prompt);
        void swapVariant();
        void cycleStage();
        void copyMessage(CustomerMessages.Prompt prompt);
        void dismissPrompt();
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
    private final Button swapButton;
    private final Button copyButton;
    private CustomerMessages.Prompt current;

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

        // Header row: tappable stage pill (cycles stage) + optional "Sent" tag + dismiss button.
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
            if (this.listener != null) this.listener.cycleStage();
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

        TextView dismiss = new TextView(context);
        dismiss.setText("✕");
        dismiss.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        dismiss.setTextColor(ui.inkMuted);
        dismiss.setGravity(Gravity.CENTER);
        dismiss.setMinWidth(ui.dp(36));
        dismiss.setMinHeight(ui.dp(36));
        dismiss.setClickable(true);
        dismiss.setFocusable(true);
        dismiss.setContentDescription("Skip message");
        dismiss.setOnClickListener(v -> {
            if (this.listener != null) this.listener.dismissPrompt();
        });
        header.addView(dismiss);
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

        // Action row: Send (primary), Swap (cycles phrasing), Copy (clipboard fallback).
        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        sendButton = compactButton(context, "Copy & chat", true);
        sendButton.setOnClickListener(v -> {
            if (this.listener != null && current != null && sendButton.isEnabled()) {
                sendButton.setEnabled(false);
                sendButton.setText("Opening…");
                this.listener.sendApproved(current);
            }
        });
        LayoutParams sendParams = new LayoutParams(0, ui.dp(38), 1.4f);
        sendParams.setMarginEnd(ui.dp(6));
        actions.addView(sendButton, sendParams);

        swapButton = compactButton(context, "Swap", false);
        swapButton.setOnClickListener(v -> {
            if (this.listener != null) this.listener.swapVariant();
        });
        LayoutParams swapParams = new LayoutParams(0, ui.dp(38), 1f);
        swapParams.setMarginEnd(ui.dp(6));
        actions.addView(swapButton, swapParams);

        copyButton = compactButton(context, "Copy", false);
        copyButton.setOnClickListener(v -> {
            if (this.listener != null && current != null) this.listener.copyMessage(current);
        });
        LayoutParams copyParams = new LayoutParams(0, ui.dp(38), 0.75f);
        actions.addView(copyButton, copyParams);

        addView(actions, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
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

    void show(CustomerMessages.Prompt prompt) {
        current = prompt;
        if (prompt == null) return;
        stagePill.setText(prompt.badge + " ▾");
        sentTag.setVisibility(prompt.alreadySent ? VISIBLE : GONE);
        contextHint.setText(prompt.contextHint);
        contextHint.setVisibility(prompt.contextHint.isEmpty() ? GONE : VISIBLE);
        preview.setText(prompt.message);
        sendButton.setEnabled(true);
        sendButton.setText(prompt.alreadySent ? "Copy & chat" : "Copy & chat");
        swapButton.setText("Swap " + (prompt.variantIndex + 1) + "/" + prompt.variantCount);
        setContentDescription("Customer message suggestion for " + prompt.badge + ": " + prompt.message);
    }

    CustomerMessages.Prompt current() {
        return current;
    }
}

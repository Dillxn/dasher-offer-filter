package com.local.dasherfilter;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Settings dialogs for optional, deterministic (zero-LLM) customer delivery lifecycle messages: explicit opt-in
 * confirmation and a style/stage customizer with live sample previews.
 */
@SuppressLint("SetTextI18n")
final class CustomerMessageDialogs {
    static final String SWITCH_TITLE = "Customer delivery messages";
    static final String SWITCH_LINE = "Suggest tailored pickup, wait and drop-off messages using your GPS relative to store and destination";
    static final String CUSTOMIZE_ROW = "Message style & stages";
    static final String CONFIRM_TITLE = "Turn on customer delivery messages?";
    static final String CONFIRM_MESSAGE = "During a delivery, " + AppName.NAME + " can prompt you with a tailored "
            + "greeting, store-wait update, on-the-way update or drop-off message using facts visible on Dasher's "
            + "screen (customer first name, store, order items, live ETA, leave at door vs hand-off, batched routes "
            + "and actual store wait time), local time of day, and your phone's GPS location relative to the pickup "
            + "store and customer drop-off destination. When precise GPS is allowed, each prompt shows your live "
            + "location relative to pickup or drop-off and prevents premature drop-off messages while you are still "
            + "at the store or far from the customer. Everything runs on this phone with fixed templates and no AI "
            + "or LLM (delivery addresses may be looked up through Android's geocoder to measure distance).\n\n"
            + "Nothing is sent automatically. Only after you tap Send on a prompt will " + AppName.NAME + " open "
            + "Dasher's customer chat, enter that exact message, tap Send and step back to your delivery screen. "
            + "Your touch always stops it. Customer names, addresses, coordinates and message text stay in memory "
            + "only for the active delivery and are never saved to storage, logs or reports.";

    private CustomerMessageDialogs() {}

    static void confirmEnable(Activity activity, Switch toggle, Runnable onEnabled) {
        OwnWindowTouches.show(new AlertDialog.Builder(activity)
                .setTitle(CONFIRM_TITLE)
                .setMessage(CONFIRM_MESSAGE)
                .setNegativeButton("Not now", null)
                .setPositiveButton("Enable messages", (dialog, which) -> {
                    CustomerMessageStore.setEnabled(activity, true);
                    toggle.setChecked(true);
                    DiagnosticLog.log(activity, "messages", "customer delivery messages enabled in Settings");
                    if (onEnabled != null) onEnabled.run();
                }));
    }

    static void showCustomize(Activity activity, Ui ui, Runnable onChanged) {
        showCustomize(activity, ui, onChanged, null);
    }

    static void showCustomize(Activity activity, Ui ui, Runnable onChanged, Runnable onRequestLocation) {
        ScrollView scroll = new ScrollView(activity);
        LinearLayout body = ui.column();
        int pad = ui.dp(20);
        body.setPadding(pad, ui.dp(12), pad, ui.dp(8));
        scroll.addView(body, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        body.addView(ui.text("Tone", 13, ui.inkSecondary, true));
        LinearLayout toneRow = ui.row();
        LinearLayout.LayoutParams toneRowParams = Ui.matchWidth();
        toneRowParams.topMargin = ui.dp(6);
        toneRowParams.bottomMargin = ui.dp(12);
        body.addView(toneRow, toneRowParams);

        CustomerMessageStore.Tone[] tones = CustomerMessageStore.Tone.values();
        Button[] toneButtons = new Button[tones.length];
        CustomerMessageStore.Tone[] selectedTone = {CustomerMessageStore.tone(activity)};

        TextView previewHeader = ui.text("Live preview (sample Taco Bell order for Sam)", 13, ui.inkSecondary, true);
        TextView previewGreeting = ui.text("", 13, ui.ink, false);
        // Automate dash steps (0.6.87) sends the hello without a name and an arrived message that names the customer.
        boolean automating = DashAutomationStore.autoSends(activity);
        TextView previewArrived = ui.text("", 13, ui.ink, false);
        previewArrived.setVisibility(automating ? View.VISIBLE : View.GONE);
        TextView previewOnWay = ui.text("", 13, ui.ink, false);
        TextView previewDropOff = ui.text("", 13, ui.ink, false);

        Switch acknowledgeToggle = ui.toggle(body, "Order acknowledgement",
                CustomerMessageStore.acknowledge(activity));
        acknowledgeToggle.setText(ui.twoLines("Order acknowledgement", automating
                ? "A short hello right after you accept, without the customer's name"
                : "A short hello right after you accept (sent by Automate dash steps)"));

        Switch greetingToggle = ui.toggle(body, "Greeting",
                CustomerMessageStore.stageEnabled(activity, CustomerMessages.Stage.GREETING));
        greetingToggle.setText(ui.twoLines("Greeting", automating
                ? "At pickup, by the customer's name, once you arrive at the store"
                : "At pickup, by the customer's name: heading to pickup, at the store, or shopping"));

        Switch waitToggle = ui.toggle(body, "Store wait update",
                CustomerMessageStore.stageEnabled(activity, CustomerMessages.Stage.WAITING_UPDATE));
        waitToggle.setText(ui.twoLines("Store wait update", automating
                ? "Once, after 5 min at the store, before you start the pickup"
                : "After 5 min at the store or when Dasher shows a delay"));

        Switch onWayToggle = ui.toggle(body, "On the way",
                CustomerMessageStore.stageEnabled(activity, CustomerMessages.Stage.ON_THE_WAY));
        onWayToggle.setText(ui.twoLines("On the way", "When heading to the customer, with live ETA when shown"));

        Switch dropOffToggle = ui.toggle(body, "Drop-off",
                CustomerMessageStore.stageEnabled(activity, CustomerMessages.Stage.DROP_OFF));
        dropOffToggle.setText(ui.twoLines("Drop-off", "A thank-you once the order is delivered; with Automate dash steps, by itself once the drop-off is over"));

        Switch signatureToggle = ui.toggle(body, "Drop-off signature line", CustomerMessageStore.signatureOn(activity));
        signatureToggle.setText(ui.twoLines("Drop-off signature line", "Your own words on a line under the drop-off message"));
        EditText signatureInput = new EditText(activity);
        signatureInput.setHint(CustomerMessageStore.DEFAULT_SIGNATURE);
        signatureInput.setContentDescription("Drop-off signature line, your words");
        signatureInput.setSingleLine(true);
        signatureInput.setTextColor(ui.ink);
        signatureInput.setHintTextColor(ui.inkMuted);
        signatureInput.setFilters(new InputFilter[] {new InputFilter.LengthFilter(CustomerMessageStore.MAX_SIGNATURE_CHARS)});
        signatureInput.setText(CustomerMessageStore.signature(activity));
        signatureInput.setVisibility(signatureToggle.isChecked() ? View.VISIBLE : View.GONE);
        body.addView(signatureInput, Ui.matchWidth());

        Switch thanksToggle = ui.toggle(body, "Reply to thank-yous", CustomerMessageStore.replyToThanks(activity));
        thanksToggle.setText(ui.twoLines("Reply to thank-yous", automating
                ? "\u201cYou're welcome!\u201d once per customer, only when their message is just a thank-you"
                : "Answers a customer's thank-you (sent by Automate dash steps)"));

        Switch wishesToggle = ui.toggle(body, "Holiday wishes", CustomerMessageStore.holidayWishes(activity));
        wishesToggle.setText(ui.twoLines("Holiday wishes", "\u201cMerry Christmas!\u201d and the like on the day, once "
                + "in each customer's chat"));

        Switch emojiToggle = ui.toggle(body, "Food & situation emojis",
                CustomerMessageStore.includeEmoji(activity));

        TextView signOffLabel = ui.text("Optional sign-off name", 13, ui.inkSecondary, true);
        signOffLabel.setPadding(0, ui.dp(10), 0, ui.dp(4));
        body.addView(signOffLabel);

        EditText signOffInput = new EditText(activity);
        signOffInput.setHint("Leave blank for no sign-off (e.g. Dillon)");
        signOffInput.setSingleLine(true);
        signOffInput.setTextColor(ui.ink);
        signOffInput.setHintTextColor(ui.inkMuted);
        signOffInput.setText(CustomerMessageStore.dasherName(activity));
        signOffInput.setFilters(new InputFilter[] {new InputFilter.LengthFilter(CustomerMessageStore.MAX_DASHER_NAME_CHARS)});
        body.addView(signOffInput, Ui.matchWidth());

        LinearLayout gpsBox = ui.column();
        gpsBox.setBackground(ui.rounded(ui.selectionWash, ui.border, 12));
        int gpsPad = ui.dp(12);
        gpsBox.setPadding(gpsPad, gpsPad, gpsPad, gpsPad);
        gpsBox.addView(ui.text("GPS awareness relative to destination", 13, ui.inkSecondary, true));
        TextView gpsStatus = ui.text(DeliveryLocation.permissionSummary(activity), 13, ui.ink, false);
        gpsStatus.setPadding(0, ui.dp(4), 0, 0);
        gpsBox.addView(gpsStatus);
        TextView gpsNote = ui.text("Uses your phone's GPS in memory only to check whether you are at the pickup "
                + "store or near the customer's drop-off (never saved or logged).", 12, ui.inkSecondary, false);
        gpsNote.setPadding(0, ui.dp(4), 0, 0);
        gpsBox.addView(gpsNote);
        LinearLayout.LayoutParams gpsParams = Ui.matchWidth();
        gpsParams.topMargin = ui.dp(12);
        body.addView(gpsBox, gpsParams);

        Runnable refreshPreview = () -> {
            CustomerMessageStore.Config cfg = new CustomerMessageStore.Config(
                    true, selectedTone[0], emojiToggle.isChecked(),
                    signOffInput.getText() == null ? "" : signOffInput.getText().toString(),
                    greetingToggle.isChecked(), waitToggle.isChecked(),
                    onWayToggle.isChecked(), dropOffToggle.isChecked(), acknowledgeToggle.isChecked())
                    .withWishes(wishesToggle.isChecked(), java.time.LocalDate.now())
                    .withSignature(signatureToggle.isChecked(), signatureInput.getText().toString());
            CustomerMessages.DeliveryContext sample = CustomerMessages.DeliveryContext.sample();
            int hour = CustomerMessages.currentLocalHour();
            java.util.Set<String> used = new java.util.LinkedHashSet<>();
            String greeting = CustomerMessages.compose(CustomerMessages.Stage.GREETING,
                    sample, cfg, hour, 0);
            used.addAll(FoodEmoji.extractEmojis(greeting));
            CustomerMessages.DeliveryContext afterGreeting = sample.withPrior(true, false, used);
            if (automating) {
                String arrived = CustomerMessages.compose(CustomerMessages.Stage.ARRIVED, afterGreeting, cfg, hour, 0);
                used.addAll(FoodEmoji.extractEmojis(arrived));
                afterGreeting = sample.withPrior(true, false, used).withoutName();
                previewArrived.setText(cfg.greeting ? "At the store: " + arrived : "At the store: (off)");
            }
            String onWay = CustomerMessages.compose(CustomerMessages.Stage.ON_THE_WAY, afterGreeting, cfg, hour, 0);
            used.addAll(FoodEmoji.extractEmojis(onWay));
            CustomerMessages.DeliveryContext afterOnWay = sample.withPrior(true, false, used);
            String dropOff = CustomerMessages.compose(CustomerMessages.Stage.DROP_OFF, afterOnWay, cfg, hour, 0);
            previewGreeting.setText(automating
                    ? "Order acknowledgement: " + (cfg.acknowledge ? greeting : "(off)")
                    : "Greeting: " + greeting);
            previewOnWay.setText("On the way: " + onWay);
            previewDropOff.setText("Drop-off: " + dropOff);
        };

        for (int i = 0; i < tones.length; i++) {
            CustomerMessageStore.Tone tone = tones[i];
            Button btn = ui.button(tone.label, tone == selectedTone[0], () -> {
                selectedTone[0] = tone;
                for (int j = 0; j < tones.length; j++) ui.style(toneButtons[j], tones[j] == selectedTone[0]);
                refreshPreview.run();
            });
            btn.setPadding(ui.dp(10), 0, ui.dp(10), 0);
            btn.setTextSize(13);
            btn.setMinHeight(ui.dp(40));
            btn.setMinimumHeight(ui.dp(40));
            toneButtons[i] = btn;
            LinearLayout.LayoutParams lp = Ui.weighted();
            if (i < tones.length - 1) lp.setMarginEnd(ui.dp(6));
            toneRow.addView(btn, lp);
        }

        wishesToggle.setOnCheckedChangeListener((v, checked) -> refreshPreview.run());
        emojiToggle.setOnCheckedChangeListener((v, checked) -> refreshPreview.run());
        acknowledgeToggle.setOnCheckedChangeListener((v, checked) -> refreshPreview.run());
        greetingToggle.setOnCheckedChangeListener((v, checked) -> refreshPreview.run());
        signatureToggle.setOnCheckedChangeListener((v, checked) -> {
            signatureInput.setVisibility(checked ? View.VISIBLE : View.GONE);
            refreshPreview.run();
        });
        TextWatcher typed = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { refreshPreview.run(); }
        };
        signOffInput.addTextChangedListener(typed);
        signatureInput.addTextChangedListener(typed);

        LinearLayout previewBox = ui.column();
        previewBox.setBackground(ui.rounded(ui.selectionWash, ui.border, 12));
        int boxPad = ui.dp(12);
        previewBox.setPadding(boxPad, boxPad, boxPad, boxPad);
        previewBox.addView(previewHeader);
        previewGreeting.setPadding(0, ui.dp(6), 0, ui.dp(4));
        previewArrived.setPadding(0, ui.dp(4), 0, ui.dp(4));
        previewOnWay.setPadding(0, ui.dp(4), 0, ui.dp(4));
        previewDropOff.setPadding(0, ui.dp(4), 0, 0);
        previewBox.addView(previewGreeting);
        previewBox.addView(previewArrived);
        previewBox.addView(previewOnWay);
        previewBox.addView(previewDropOff);
        LinearLayout.LayoutParams boxParams = Ui.matchWidth();
        boxParams.topMargin = ui.dp(12);
        body.addView(previewBox, boxParams);

        refreshPreview.run();

        AlertDialog dialog = OwnWindowTouches.show(new AlertDialog.Builder(activity)
                .setTitle(CUSTOMIZE_ROW)
                .setView(scroll)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dlg, which) -> {
                    CustomerMessageStore.setTone(activity, selectedTone[0]);
                    CustomerMessageStore.setAcknowledge(activity, acknowledgeToggle.isChecked());
                    CustomerMessageStore.setStageEnabled(activity, CustomerMessages.Stage.GREETING,
                            greetingToggle.isChecked());
                    CustomerMessageStore.setStageEnabled(activity, CustomerMessages.Stage.WAITING_UPDATE,
                            waitToggle.isChecked());
                    CustomerMessageStore.setStageEnabled(activity, CustomerMessages.Stage.ON_THE_WAY,
                            onWayToggle.isChecked());
                    CustomerMessageStore.setStageEnabled(activity, CustomerMessages.Stage.DROP_OFF,
                            dropOffToggle.isChecked());
                    CustomerMessageStore.setReplyToThanks(activity, thanksToggle.isChecked());
                    CustomerMessageStore.setHolidayWishes(activity, wishesToggle.isChecked());
                    CustomerMessageStore.setSignature(activity, signatureToggle.isChecked(),
                            signatureInput.getText().toString());
                    CustomerMessageStore.setIncludeEmoji(activity, emojiToggle.isChecked());
                    CustomerMessageStore.setDasherName(activity,
                            signOffInput.getText() == null ? "" : signOffInput.getText().toString());
                    OfferFilterService.customerMessagesConfigChanged();
                    if (onChanged != null) onChanged.run();
                }));

        if (onRequestLocation != null && !DeliveryLocation.hasReadyLocation(activity)) {
            String gpsBtnLabel = DeliveryLocation.hasPrecisePermission(activity)
                    ? "Allow GPS all the time"
                    : "Allow precise GPS";
            Button gpsBtn = ui.button(gpsBtnLabel, false, () -> {
                dialog.dismiss();
                onRequestLocation.run();
            });
            gpsBtn.setTextSize(13);
            gpsBtn.setMinHeight(ui.dp(38));
            gpsBtn.setMinimumHeight(ui.dp(38));
            LinearLayout.LayoutParams gpsBtnLp = Ui.matchWidth();
            gpsBtnLp.topMargin = ui.dp(8);
            gpsBox.addView(gpsBtn, gpsBtnLp);
        }
    }
}

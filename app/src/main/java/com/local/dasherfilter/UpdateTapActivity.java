package com.local.dasherfilter;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Where a tap on the notice of an update that did not install lands (0.7.95): a screen that never shows. It opens Offer
 * Filter, so that Android may ask its own question over it, and runs the user's own check, as Updates in Settings does
 * (fresh feed, every check of the APK). Not exported: only this app's notice starts it.
 */
public final class UpdateTapActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        DiagnosticLog.log(this, "update", "update notice tapped");
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        Updater.check(this, true, null);
        finish();
    }
}

package io.github.voidpassenger.controllerc6k;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Keeps the remote open when Android removes the previous launcher alias. */
public final class LauncherActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        startActivity(new Intent(this, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }
}

package com.renqin.libu;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Window;

/** Standalone return-gift ledger screen opened from 我的; shares the same panel as the 账本 tab switch. */
public class ReturnsActivity extends Activity {
    private ReturnsPanel panel;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Ui.applySystemBars(this);
        AppStore store = AppStore.get(this);
        panel = new ReturnsPanel(this, store, true, new Runnable() {
            @Override public void run() { finish(); }
        }, null);
        setContentView(panel);
    }

    @Override protected void onResume() {
        super.onResume();
        if (panel != null) panel.reload();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (panel != null && panel.onActivityResult(requestCode, resultCode, data)) return;
    }
}
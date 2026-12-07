package io.github.fxxk_bilibili.nomediasession;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private boolean moduleActive;

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            prefs = getSharedPreferences(HookPrefs.PREFS_NAME, Context.MODE_WORLD_READABLE);
            moduleActive = true;
        } catch (SecurityException ignored) {
            prefs = null;
            moduleActive = false;
        }

        int pad = dp(20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText(getString(R.string.app_name) + " v" + BuildConfig.VERSION_NAME);
        title.setTextSize(22f);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView status = new TextView(this);
        status.setText(moduleActive ? R.string.status_active : R.string.status_inactive);
        status.setTextSize(13f);
        status.setAlpha(0.75f);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(6);
        statusLp.bottomMargin = dp(20);
        root.addView(status, statusLp);

        root.addView(makeDivider());
        root.addView(makeToggleRow(
                R.string.toggle_media_title,
                R.string.toggle_media_desc,
                HookPrefs.KEY_BLOCK_MEDIA_SESSION,
                true
        ));
        root.addView(makeDivider());
        root.addView(makeToggleRow(
                R.string.toggle_smaps_title,
                R.string.toggle_smaps_desc,
                HookPrefs.KEY_BLOCK_SMAPS_MONITOR,
                true
        ));
        root.addView(makeDivider());

        TextView footer = new TextView(this);
        footer.setText(R.string.footer_note);
        footer.setTextSize(12.5f);
        footer.setAlpha(0.65f);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = dp(18);
        root.addView(footer, footerLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    private View makeToggleRow(int titleRes, int descRes, final String prefKey, boolean defaultVal) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(16), 0, dp(16));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMarginEnd(dp(14));

        TextView titleTv = new TextView(this);
        titleTv.setText(titleRes);
        titleTv.setTextSize(16f);
        titleTv.setTypeface(null, Typeface.BOLD);
        textCol.addView(titleTv);

        TextView descTv = new TextView(this);
        descTv.setText(descRes);
        descTv.setTextSize(13f);
        descTv.setAlpha(0.75f);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(4);
        textCol.addView(descTv, descLp);

        row.addView(textCol, colLp);

        final Switch sw = new Switch(this);
        boolean checked = prefs != null ? prefs.getBoolean(prefKey, defaultVal) : defaultVal;
        sw.setChecked(checked);
        sw.setEnabled(moduleActive);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (prefs != null) {
                    prefs.edit().putBoolean(prefKey, isChecked).apply();
                    Toast.makeText(MainActivity.this, R.string.toast_restart_hint, Toast.LENGTH_SHORT).show();
                }
            }
        });
        row.addView(sw);

        if (moduleActive) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sw.setChecked(!sw.isChecked());
                }
            });
        }

        return row;
    }

    private View makeDivider() {
        View v = new View(this);
        v.setBackgroundColor(0x26888888);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        v.setLayoutParams(lp);
        return v;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}

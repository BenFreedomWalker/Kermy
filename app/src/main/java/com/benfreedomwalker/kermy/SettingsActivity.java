package com.benfreedomwalker.kermy;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private android.content.SharedPreferences prefs() { return getSharedPreferences("kermy_apps", MODE_PRIVATE); }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); return t;
    }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(14), dp(20), dp(20));
        final boolean dark = prefs().getBoolean("dark_mode", false);
        final int bg = dark ? Color.rgb(18,18,18) : Color.rgb(250,250,250);
        final int card = dark ? Color.rgb(35,35,35) : Color.WHITE;
        final int fg = dark ? Color.WHITE : Color.BLACK;
        root.setBackgroundColor(bg);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 :
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("‹", 34, Color.DKGRAY);
        back.setGravity(Gravity.CENTER);
        back.setPadding(0, 0, dp(18), 0);
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        header.addView(back);
        TextView title = text("Settings", 25, fg);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(title);
        root.addView(header);

        TextView general = text("GENERAL", 12, Color.GRAY);
        general.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams sectionLp = new LinearLayout.LayoutParams(-1, -2);
        sectionLp.topMargin = dp(28); sectionLp.bottomMargin = dp(10);
        root.addView(general, sectionLp);

        LinearLayout engineCard = new LinearLayout(this);
        engineCard.setOrientation(LinearLayout.VERTICAL);
        engineCard.setPadding(dp(16), dp(14), dp(16), dp(12));
        engineCard.setBackground(shape(card, 16));
        TextView engineTitle = text("Search engine", 16, fg);
        engineCard.addView(engineTitle);
        TextView engineInfo = text("Used when you search from the browser bar.", 12, Color.GRAY);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(-1, -2);
        infoLp.topMargin = dp(4); engineCard.addView(engineInfo, infoLp);
        RadioGroup engines = new RadioGroup(this);
        engines.setOrientation(RadioGroup.VERTICAL);
        RadioButton google = new RadioButton(this); google.setText("Google"); google.setId(1);
        RadioButton ddg = new RadioButton(this); ddg.setText("DuckDuckGo"); ddg.setId(2);
        engines.addView(google); engines.addView(ddg);
        String selected = prefs().getString("search_engine", "Google");
        engines.check(selected.equals("DuckDuckGo") ? 2 : 1);
        engines.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int checkedId) {
                prefs().edit().putString("search_engine", checkedId == 2 ? "DuckDuckGo" : "Google").apply();
            }
        });
        engineCard.addView(engines);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        root.addView(engineCard, cardLp);

        TextView privacy = text("PRIVACY", 12, Color.GRAY);
        privacy.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sectionLp = new LinearLayout.LayoutParams(-1, -2);
        sectionLp.topMargin = dp(24); sectionLp.bottomMargin = dp(10);
        root.addView(privacy, sectionLp);
        LinearLayout blockCard = new LinearLayout(this);
        blockCard.setOrientation(LinearLayout.VERTICAL);
        blockCard.setPadding(dp(16), dp(12), dp(16), dp(14));
        blockCard.setBackground(shape(card, 16));
        CheckBox blocker = new CheckBox(this);
        blocker.setText("Block ads and trackers");
        blocker.setTextSize(16);
        blocker.setChecked(prefs().getBoolean("adblock_enabled", false));
        blocker.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                prefs().edit().putBoolean("adblock_enabled", checked).commit();
            }
        });
        blockCard.addView(blocker);
        TextView description = text("Uses downloadable hosts lists. Blocking applies to websites opened in Kermy.", 12, Color.GRAY);
        blockCard.addView(description);
        TextView update = text("Update blocklists", 15, Color.rgb(110,80,20));
        update.setGravity(Gravity.CENTER);
        update.setPadding(dp(14), dp(12), dp(14), dp(12));
        update.setBackground(shape(Color.rgb(255,235,180), 12));
        LinearLayout.LayoutParams updateLp = new LinearLayout.LayoutParams(-1, -2);
        updateLp.topMargin = dp(14);
        blockCard.addView(update, updateLp);
        update.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                update.setEnabled(false);
                update.setText("Updating…");
                Blocker.update(SettingsActivity.this, new Runnable() {
                    @Override public void run() {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                update.setEnabled(true);
                                update.setText("Update blocklists");
                                Toast.makeText(SettingsActivity.this, "Ad blocklists updated", Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                });
            }
        });
        root.addView(blockCard);

        TextView dataHeading = text("WEBAPP DATA", 12, Color.GRAY);
        dataHeading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sectionLp = new LinearLayout.LayoutParams(-1, -2);
        sectionLp.topMargin = dp(24); sectionLp.bottomMargin = dp(10);
        root.addView(dataHeading, sectionLp);
        LinearLayout dataCard = new LinearLayout(this);
        dataCard.setOrientation(LinearLayout.VERTICAL);
        dataCard.setPadding(dp(16), dp(8), dp(16), dp(8));
        dataCard.setBackground(shape(card, 16));
        TextView exportApps = text("Export WebApps", 16, fg);
        exportApps.setPadding(0, dp(13), 0, dp(13));
        exportApps.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent intent = new Intent(SettingsActivity.this, MainActivity.class);
                intent.setAction("com.benfreedomwalker.kermy.EXPORT_APPS");
                startActivity(intent);
            }
        });
        dataCard.addView(exportApps);
        View dataDivider = new View(this);
        dataDivider.setBackgroundColor(dark ? Color.DKGRAY : Color.LTGRAY);
        dataCard.addView(dataDivider, new LinearLayout.LayoutParams(-1, dp(1)));
        TextView importApps = text("Import WebApps", 16, fg);
        importApps.setPadding(0, dp(13), 0, dp(13));
        importApps.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent intent = new Intent(SettingsActivity.this, MainActivity.class);
                intent.setAction("com.benfreedomwalker.kermy.IMPORT_APPS");
                startActivity(intent);
            }
        });
        dataCard.addView(importApps);
        root.addView(dataCard);

        TextView appearance = text("APPEARANCE", 12, Color.GRAY);
        appearance.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sectionLp = new LinearLayout.LayoutParams(-1, -2);
        sectionLp.topMargin = dp(24); sectionLp.bottomMargin = dp(10);
        root.addView(appearance, sectionLp);
        LinearLayout appearanceCard = new LinearLayout(this);
        appearanceCard.setOrientation(LinearLayout.VERTICAL);
        appearanceCard.setPadding(dp(16), dp(10), dp(16), dp(10));
        appearanceCard.setBackground(shape(card, 16));
        CheckBox darkMode = new CheckBox(this);
        darkMode.setText("Dark mode"); darkMode.setTextColor(fg); darkMode.setChecked(dark);
        darkMode.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                prefs().edit().putBoolean("dark_mode", checked).apply(); recreate();
            }
        });
        appearanceCard.addView(darkMode);
        CheckBox darkReader = new CheckBox(this);
        darkReader.setText("Dark Reader for websites"); darkReader.setTextColor(fg);
        darkReader.setChecked(prefs().getBoolean("dark_reader", false));
        darkReader.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                prefs().edit().putBoolean("dark_reader", checked).apply();
            }
        });
        appearanceCard.addView(darkReader);
        TextView darkInfo = text("Dark mode changes Kermy's interface. Dark Reader applies a dark style to website pages.", 12,
            dark ? Color.LTGRAY : Color.GRAY);
        appearanceCard.addView(darkInfo);
        root.addView(appearanceCard);
        setContentView(root);
    }
}

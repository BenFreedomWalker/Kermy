package com.benfreedomwalker.kermy;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String PREFS = "kermy_apps";
    private static final String KEY_APPS = "items";
    private LinearLayout list;

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        buildUi();
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(18), dp(20), dp(12));
        root.setBackgroundColor(Color.rgb(250,250,250));

        TextView title = text("Kermy", 28, Color.rgb(25,25,25));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = text("Your websites, as apps.", 14, Color.DKGRAY);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.topMargin = dp(4);
        root.addView(subtitle, subLp);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView section = text("Your WebApps", 18, Color.BLACK);
        section.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(section, new LinearLayout.LayoutParams(0, -2, 1));
        TextView add = text("+  Create", 15, Color.BLACK);
        add.setGravity(Gravity.CENTER);
        add.setPadding(dp(18), dp(11), dp(18), dp(11));
        add.setBackground(shape(Color.rgb(255,224,130), 24));
        add.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showCreateDialog(); } });
        header.addView(add);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(-1, -2);
        headerLp.topMargin = dp(30);
        headerLp.bottomMargin = dp(16);
        root.addView(header, headerLp);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        renderApps();
    }

    private JSONArray apps() {
        try { return new JSONArray(getPreferences(0).getString(KEY_APPS, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private void renderApps() {
        list.removeAllViews();
        JSONArray data = apps();
        if (data.length() == 0) {
            TextView empty = text("Nothing here yet.\nCreate a WebApp from any website.", 15, Color.GRAY);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(48), dp(20), dp(48));
            list.addView(empty);
            return;
        }
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item == null) continue;
            final String name = item.optString("name", "WebApp");
            final String url = item.optString("url", "");
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setBackground(shape(Color.WHITE, 16));
            TextView icon = text("🌐", 25, Color.BLACK);
            icon.setGravity(Gravity.CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(dp(52), dp(52)));
            LinearLayout labels = new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.setPadding(dp(12), 0, 0, 0);
            TextView n = text(name, 16, Color.BLACK);
            n.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            TextView u = text(url, 12, Color.GRAY);
            u.setSingleLine(true);
            u.setEllipsize(android.text.TextUtils.TruncateAt.END);
            labels.addView(n);
            LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(-1, -2);
            urlLp.topMargin = dp(3);
            labels.addView(u, urlLp);
            row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
            row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openApp(name, url); } });
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
            rowLp.bottomMargin = dp(10);
            list.addView(row, rowLp);
        }
    }

    private void showCreateDialog() {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(dp(20), dp(8), dp(20), 0);
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("App name (e.g. Wikipedia)");
        EditText url = new EditText(this);
        url.setSingleLine(true);
        url.setHint("Website URL (https://...)");
        url.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        fields.addView(name);
        fields.addView(url);
        new AlertDialog.Builder(this).setTitle("Create WebApp").setView(fields)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    String address = url.getText().toString().trim();
                    if (address.isEmpty()) return;
                    if (!address.matches("(?i)^https?://.*")) address = "https://" + address;
                    String label = name.getText().toString().trim();
                    if (label.isEmpty()) {
                        try { label = android.net.Uri.parse(address).getHost(); } catch (Exception ignored) {}
                    }
                    if (label == null || label.isEmpty()) label = address;
                    JSONArray data = apps();
                    JSONObject item = new JSONObject();
                    try { item.put("name", label); item.put("url", address); data.put(item); }
                    catch (Exception ignored) {}
                    getPreferences(0).edit().putString(KEY_APPS, data.toString()).apply();
                    renderApps();
                }
            }).show();
    }

    private void openApp(String name, String url) {
        Intent intent = new Intent(this, WebAppActivity.class);
        intent.putExtra("name", name);
        intent.putExtra("url", url);
        startActivity(intent);
    }
}
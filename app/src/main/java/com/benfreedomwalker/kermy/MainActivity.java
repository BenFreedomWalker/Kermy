package com.benfreedomwalker.kermy;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String KEY_APPS = "items";
    private static final int PICK_ICON = 4102;
    private LinearLayout appList;
    private TextView trash;
    private boolean gridMode = true;
    private String pendingIconUri;
    private EditText nameField;
    private EditText urlField;

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); return t;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        buildUi();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(12));
        root.setBackgroundColor(Color.rgb(250,250,250));
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(View view, android.view.WindowInsets insets) {
                view.setPadding(
                    dp(18) + insets.getSystemWindowInsetLeft(),
                    dp(16) + insets.getSystemWindowInsetTop(),
                    dp(18) + insets.getSystemWindowInsetRight(),
                    dp(12) + insets.getSystemWindowInsetBottom()
                );
                return insets;
            }
        });

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Kermy", 27, Color.rgb(25,25,25));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView settings = text("⚙", 24, Color.DKGRAY);
        settings.setGravity(Gravity.CENTER);
        settings.setPadding(dp(12), dp(6), dp(8), dp(6));
        settings.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showSettings(); } });
        top.addView(settings);
        root.addView(top);

        TextView subtitle = text("Your websites, as apps.", 14, Color.DKGRAY);
        root.addView(subtitle);

        trash = text("🗑  Drop here to delete", 16, Color.WHITE);
        trash.setGravity(Gravity.CENTER);
        trash.setPadding(dp(12), dp(14), dp(12), dp(14));
        trash.setBackground(shape(Color.rgb(190,35,45), 14));
        trash.setVisibility(View.GONE);
        trash.setOnDragListener(new View.OnDragListener() {
            @Override public boolean onDrag(View v, android.view.DragEvent event) {
                if (event.getAction() == android.view.DragEvent.ACTION_DRAG_ENTERED) {
                    trash.setBackground(shape(Color.rgb(235,45,55), 14));
                } else if (event.getAction() == android.view.DragEvent.ACTION_DRAG_EXITED) {
                    trash.setBackground(shape(Color.rgb(190,35,45), 14));
                } else if (event.getAction() == android.view.DragEvent.ACTION_DROP) {
                    try {
                        int index = Integer.parseInt(event.getClipData().getItemAt(0).getText().toString());
                        deleteApp(index);
                    } catch (Exception ignored) {}
                } else if (event.getAction() == android.view.DragEvent.ACTION_DRAG_ENDED) {
                    trash.setVisibility(View.GONE);
                }
                return true;
            }
        });
        LinearLayout.LayoutParams trashLp = new LinearLayout.LayoutParams(-1, -2);
        trashLp.topMargin = dp(12);
        root.addView(trash, trashLp);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView section = text("Your WebApps", 18, Color.BLACK);
        section.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(section, new LinearLayout.LayoutParams(0, -2, 1));
        TextView viewMode = text("☷", 23, Color.DKGRAY);
        viewMode.setGravity(Gravity.CENTER);
        viewMode.setPadding(dp(10), dp(6), dp(12), dp(6));
        viewMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { gridMode = !gridMode; viewMode.setText(gridMode ? "☷" : "▦"); renderApps(); }
        });
        header.addView(viewMode);
        TextView add = text("+ Create", 14, Color.BLACK);
        add.setGravity(Gravity.CENTER);
        add.setPadding(dp(16), dp(10), dp(16), dp(10));
        add.setBackground(shape(Color.rgb(255,224,130), 24));
        add.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showCreateDialog(); } });
        header.addView(add);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(-1, -2);
        headerLp.topMargin = dp(22);
        headerLp.bottomMargin = dp(12);
        root.addView(header, headerLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(appList);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        root.requestApplyInsets();
        renderApps();
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences("kermy_apps", MODE_PRIVATE);
    }
    private JSONArray apps() {
        try {
            String saved = prefs().getString(KEY_APPS, null);
            if (saved == null) {
                saved = getPreferences(0).getString(KEY_APPS, "[]");
                prefs().edit().putString(KEY_APPS, saved).apply();
            }
            return new JSONArray(saved);
        } catch (Exception e) { return new JSONArray(); }
    }
    private void saveApps(JSONArray data) {
        prefs().edit().putString(KEY_APPS, data.toString()).apply();
    }

    private void renderApps() {
        appList.removeAllViews();
        JSONArray data = apps();
        if (data.length() == 0) {
            TextView empty = text("Nothing here yet.\nCreate a WebApp from any website.", 15, Color.GRAY);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(48), dp(20), dp(48));
            appList.addView(empty);
            return;
        }
        if (gridMode) {
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(4);
            for (int i = 0; i < data.length(); i++) {
                JSONObject item = data.optJSONObject(i);
                if (item == null) continue;
                View cell = makeAppView(item, i, true);
                GridLayout.LayoutParams p = new GridLayout.LayoutParams();
                p.width = 0;
                p.height = dp(112);
                p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                p.setMargins(dp(2), dp(4), dp(2), dp(8));
                grid.addView(cell, p);
            }
            appList.addView(grid);
        } else {
            for (int i = 0; i < data.length(); i++) {
                JSONObject item = data.optJSONObject(i);
                if (item == null) continue;
                View row = makeAppView(item, i, false);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.bottomMargin = dp(9);
                appList.addView(row, p);
            }
        }
    }

    private View makeAppView(JSONObject item, final int index, boolean grid) {
        final String name = item.optString("name", "WebApp");
        final String url = item.optString("url", "");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        if (!grid) {
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            box.setPadding(dp(12), dp(10), dp(12), dp(10));
            box.setBackground(shape(Color.WHITE, 15));
        } else {
            box.setPadding(dp(2), dp(4), dp(2), dp(4));
        }
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setBackground(shape(Color.rgb(238,238,238), 15));
        loadIcon(icon, item, url);
        int iconSize = grid ? dp(58) : dp(50);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        if (!grid) iconLp.rightMargin = dp(13);
        box.addView(icon, iconLp);

        TextView label = text(name, grid ? 12 : 15, Color.rgb(35,35,35));
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (grid) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(7);
            box.addView(label, lp);
        } else {
            LinearLayout labels = new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.addView(label);
            TextView address = text(url, 11, Color.GRAY);
            address.setSingleLine(true);
            address.setEllipsize(android.text.TextUtils.TruncateAt.END);
            labels.addView(address);
            label.setGravity(Gravity.LEFT);
            box.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        }
        box.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openApp(name, url); } });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                ClipData clip = ClipData.newPlainText("app-index", String.valueOf(index));
                View.DragShadowBuilder shadow = new View.DragShadowBuilder(v);
                trash.setVisibility(View.VISIBLE);
                if (Build.VERSION.SDK_INT >= 24) v.startDragAndDrop(clip, shadow, null, 0);
                else v.startDrag(clip, shadow, null, 0);
                return true;
            }
        });
        return box;
    }

    private void loadIcon(ImageView view, JSONObject item, String url) {
        String custom = item.optString("icon", "");
        try {
            if (!custom.isEmpty()) {
                view.setImageURI(Uri.parse(custom));
                if (view.getDrawable() != null) return;
            }
        } catch (Exception ignored) {}
        String encoded = getPreferences(0).getString("favicon_" + url.hashCode(), "");
        if (!encoded.isEmpty()) {
            try {
                byte[] bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT);
                view.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
                return;
            } catch (Exception ignored) {}
        }
        view.setImageResource(android.R.drawable.sym_def_app_icon);
    }

    private void deleteApp(int index) {
        JSONArray data = apps();
        if (index >= 0 && index < data.length()) {
            data.remove(index);
            saveApps(data);
            Toast.makeText(this, "WebApp deleted", Toast.LENGTH_SHORT).show();
            renderApps();
        }
    }

    private void showCreateDialog() {
        pendingIconUri = null;
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(dp(20), dp(8), dp(20), 0);
        nameField = new EditText(this);
        nameField.setSingleLine(true);
        nameField.setHint("App name (e.g. Wikipedia)");
        urlField = new EditText(this);
        urlField.setSingleLine(true);
        urlField.setHint("Website URL (https://...)");
        urlField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        Button choose = new Button(this);
        choose.setText("Choose custom icon");
        choose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("image/*");
                startActivityForResult(pick, PICK_ICON);
            }
        });
        fields.addView(nameField);
        fields.addView(urlField);
        fields.addView(choose);
        new AlertDialog.Builder(this).setTitle("Create WebApp").setView(fields)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    String address = urlField.getText().toString().trim();
                    if (address.isEmpty()) return;
                    if (!address.matches("(?i)^https?://.*")) address = "https://" + address;
                    String label = nameField.getText().toString().trim();
                    if (label.isEmpty()) {
                        try { label = Uri.parse(address).getHost(); } catch (Exception ignored) {}
                    }
                    if (label == null || label.isEmpty()) label = address;
                    JSONArray data = apps();
                    JSONObject item = new JSONObject();
                    try {
                        item.put("name", label);
                        item.put("url", address);
                        if (pendingIconUri != null) item.put("icon", pendingIconUri);
                        data.put(item);
                    } catch (Exception ignored) {}
                    saveApps(data);
                    renderApps();
                }
            }).show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_ICON && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (Exception ignored) {}
            pendingIconUri = uri.toString();
            Toast.makeText(this, "Custom icon selected", Toast.LENGTH_SHORT).show();
        }
    }

    private void showSettings() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(10), dp(20), dp(4));
        CheckBox blocker = new CheckBox(this);
        blocker.setText("Block ads and trackers");
        blocker.setTextSize(16);
        blocker.setChecked(prefs().getBoolean("adblock_enabled", false));
        panel.addView(blocker);
        TextView info = text("Uses downloadable hosts lists. Blocking applies inside Kermy WebApps.", 12, Color.GRAY);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(-1, -2);
        infoLp.topMargin = dp(4);
        panel.addView(info, infoLp);
        new AlertDialog.Builder(this).setTitle("Settings").setView(panel)
            .setNeutralButton("Update blocklists", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    Blocker.update(MainActivity.this, new Runnable() {
                        @Override public void run() { runOnUiThread(new Runnable() {
                            @Override public void run() { Toast.makeText(MainActivity.this, "Ad blocklists updated", Toast.LENGTH_LONG).show(); }
                        }); }
                    });
                    Toast.makeText(MainActivity.this, "Updating blocklists…", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Close", null)
            .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    prefs().edit().putBoolean("adblock_enabled", blocker.isChecked()).apply();
                    Toast.makeText(MainActivity.this, blocker.isChecked() ? "Ad blocking enabled" : "Ad blocking disabled", Toast.LENGTH_SHORT).show();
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

package com.benfreedomwalker.kermy;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.PopupMenu;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.UUID;
import java.util.ArrayList;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String KEY_APPS = "items";
    private static final int PICK_ICON = 4102;
    private LinearLayout appList;
    private EditText appFilter;
    private boolean gridMode = true;
    private String pendingIconPath;
    private ImageView iconPreview;
    private EditText nameField;
    private EditText urlField;
    private AlertDialog appDialog;
    private int editingIndex = -1;
    private final Handler iconHandler = new Handler();
    private Runnable iconFetchTask;
    private TextView iconStatus;
    private String pendingWebsiteIconPath;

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
                view.setPadding(dp(18)+insets.getSystemWindowInsetLeft(), dp(16)+insets.getSystemWindowInsetTop(),
                    dp(18)+insets.getSystemWindowInsetRight(), dp(12)+insets.getSystemWindowInsetBottom());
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
        root.addView(text("Your websites, as apps.", 14, Color.DKGRAY));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(10), dp(2), dp(12), dp(2));
        searchRow.setBackground(shape(Color.WHITE, 14));
        LinearLayout.LayoutParams searchRowLp = new LinearLayout.LayoutParams(-1, -2);
        searchRowLp.topMargin = dp(14);
        root.addView(searchRow, searchRowLp);

        final EditText browserSearch = new EditText(this);
        browserSearch.setSingleLine(true);
        browserSearch.setTextSize(15);
        browserSearch.setHint("Search the web or enter an address");
        browserSearch.setBackgroundColor(Color.TRANSPARENT);
        browserSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        browserSearch.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        browserSearch.setPadding(dp(5), dp(9), dp(5), dp(9));
        searchRow.addView(browserSearch, new LinearLayout.LayoutParams(0, -2, 1));

        TextView searchGo = text("↵", 23, Color.DKGRAY);
        searchGo.setGravity(Gravity.CENTER);
        searchGo.setPadding(dp(12), dp(5), dp(4), dp(5));
        searchRow.addView(searchGo);
        View.OnClickListener launchSearch = new View.OnClickListener() {
            @Override public void onClick(View v) {
                String query = browserSearch.getText().toString().trim();
                if (query.isEmpty()) return;
                Intent intent = new Intent(MainActivity.this, WebAppActivity.class);
                intent.putExtra("query", query);
                startActivity(intent);
            }
        };
        searchGo.setOnClickListener(launchSearch);
        browserSearch.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView view, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_GO ||
                    (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER &&
                     event.getAction() == android.view.KeyEvent.ACTION_DOWN)) {
                    launchSearch.onClick(view);
                    return true;
                }
                return false;
            }
        });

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
        add.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showAppDialog(null, -1); } });
        header.addView(add);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(-1, -2);
        headerLp.topMargin = dp(22); headerLp.bottomMargin = dp(12);
        root.addView(header, headerLp);

        appFilter = new EditText(this);
        appFilter.setSingleLine(true);
        appFilter.setTextSize(14);
        appFilter.setHint("Filter WebApps…");
        appFilter.setBackground(shape(Color.WHITE, 12));
        appFilter.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams filterLp = new LinearLayout.LayoutParams(-1, -2);
        filterLp.bottomMargin = dp(10);
        root.addView(appFilter, filterLp);
        appFilter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) { renderApps(); }
            @Override public void afterTextChanged(Editable value) {}
        });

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

    private android.content.SharedPreferences prefs() { return getSharedPreferences("kermy_apps", MODE_PRIVATE); }

    // The JSON file in app-private storage survives normal APK upgrades.
    private JSONArray apps() {
        File file = new File(getFilesDir(), "webapps.json");
        if (file.exists()) {
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
                StringBuilder value = new StringBuilder(); String line;
                while ((line = reader.readLine()) != null) value.append(line);
                reader.close();
                return new JSONArray(value.toString());
            } catch (Exception ignored) {}
        }
        try {
            String legacy = prefs().getString(KEY_APPS, null);
            if (legacy == null) legacy = getPreferences(0).getString(KEY_APPS, "[]");
            JSONArray migrated = new JSONArray(legacy);
            saveApps(migrated);
            return migrated;
        } catch (Exception e) { return new JSONArray(); }
    }

    private void saveApps(JSONArray data) {
        try {
            File temp = new File(getFilesDir(), "webapps.json.tmp");
            OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(temp), "UTF-8");
            writer.write(data.toString(2)); writer.flush(); writer.close();
            File target = new File(getFilesDir(), "webapps.json");
            if (target.exists()) target.delete();
            if (!temp.renameTo(target)) throw new Exception("Could not replace app data file");
            prefs().edit().putString(KEY_APPS, data.toString()).apply();
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't save WebApps: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onResume() { super.onResume(); if (appList != null) renderApps(); }

    private void renderApps() {
        appList.removeAllViews();
        JSONArray all = apps();
        String filter = appFilter == null ? "" : appFilter.getText().toString().trim().toLowerCase(java.util.Locale.US);
        ArrayList<JSONObject> visible = new ArrayList<JSONObject>();
        ArrayList<Integer> originalIndices = new ArrayList<Integer>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject item = all.optJSONObject(i);
            if (item == null) continue;
            String name = item.optString("name", "WebApp").toLowerCase(java.util.Locale.US);
            String url = item.optString("url", "").toLowerCase(java.util.Locale.US);
            if (filter.isEmpty() || name.contains(filter) || url.contains(filter)) {
                visible.add(item);
                originalIndices.add(Integer.valueOf(i));
            }
        }
        if (all.length() == 0) {
            TextView empty = text("Nothing here yet.\\nCreate a WebApp from any website.", 15, Color.GRAY);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(48), dp(20), dp(48));
            appList.addView(empty);
            return;
        }
        if (visible.isEmpty()) {
            TextView empty = text("No matching WebApps", 14, Color.GRAY);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(32), dp(16), dp(32));
            appList.addView(empty);
            return;
        }
        if (gridMode) {
            LinearLayout grid = new LinearLayout(this);
            grid.setOrientation(LinearLayout.VERTICAL);
            int rows = (visible.size() + 3) / 4;
            for (int row = 0; row < rows; row++) {
                LinearLayout line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                for (int col = 0; col < 4; col++) {
                    int index = row * 4 + col;
                    View cell = index < visible.size()
                        ? makeAppView(visible.get(index), originalIndices.get(index).intValue(), true)
                        : new View(this);
                    LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, dp(112), 1f);
                    cellLp.setMargins(dp(2), dp(4), dp(2), dp(8));
                    line.addView(cell, cellLp);
                }
                grid.addView(line, new LinearLayout.LayoutParams(-1, -2));
            }
            appList.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        } else {
            for (int i = 0; i < visible.size(); i++) {
                View row = makeAppView(visible.get(i), originalIndices.get(i).intValue(), false);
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
        box.setOrientation(grid ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        box.setGravity(grid ? Gravity.TOP | Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
        if (!grid) { box.setPadding(dp(12), dp(10), dp(12), dp(10)); box.setBackground(shape(Color.WHITE, 15)); }
        else box.setPadding(dp(2), dp(4), dp(2), dp(4));

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setBackground(shape(Color.rgb(238,238,238), 15));
        loadIcon(icon, item);
        int iconSize = grid ? dp(58) : dp(50);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        if (!grid) iconLp.rightMargin = dp(13);
        box.addView(icon, iconLp);

        TextView label = text(name, grid ? 12 : 15, Color.rgb(35,35,35));
        label.setGravity(grid ? Gravity.CENTER : Gravity.LEFT);
        label.setMaxLines(2); label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (grid) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(7); box.addView(label, lp);
        } else {
            LinearLayout labels = new LinearLayout(this); labels.setOrientation(LinearLayout.VERTICAL);
            labels.addView(label);
            TextView address = text(url, 11, Color.GRAY);
            address.setSingleLine(true); address.setEllipsize(android.text.TextUtils.TruncateAt.END);
            labels.addView(address); box.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        }
        box.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openApp(name, url); } });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                PopupMenu menu = new PopupMenu(MainActivity.this, v);
                menu.getMenu().add("Edit").setOnMenuItemClickListener(new android.view.MenuItem.OnMenuItemClickListener() {
                    @Override public boolean onMenuItemClick(android.view.MenuItem item) {
                        showAppDialog(apps().optJSONObject(index), index); return true;
                    }
                });
                menu.getMenu().add("Delete").setOnMenuItemClickListener(new android.view.MenuItem.OnMenuItemClickListener() {
                    @Override public boolean onMenuItemClick(android.view.MenuItem item) {
                        new AlertDialog.Builder(MainActivity.this).setTitle("Delete " + name + "?")
                            .setMessage("This removes the WebApp from Kermy.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface dialog, int which) { deleteApp(index); }
                            }).show();
                        return true;
                    }
                });
                menu.show(); return true;
            }
        });
        return box;
    }

    private void loadIcon(ImageView view, JSONObject item) {
        String custom = item.optString("customIcon", "");
        if (custom.isEmpty()) custom = item.optString("websiteIcon", "");
        try {
            if (!custom.isEmpty()) {
                Bitmap b = BitmapFactory.decodeFile(new File(getFilesDir(), custom).getAbsolutePath());
                if (b != null) { view.setImageBitmap(b); return; }
            }
            // Backward compatibility with previously saved URI-based custom icons.
            String oldUri = item.optString("icon", "");
            if (!oldUri.isEmpty()) { view.setImageURI(Uri.parse(oldUri)); if (view.getDrawable() != null) return; }
            String favicon = item.optString("favicon", "");
            if (!favicon.isEmpty()) {
                byte[] bytes = android.util.Base64.decode(favicon, android.util.Base64.DEFAULT);
                Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (b != null) { view.setImageBitmap(b); return; }
            }
            String legacy = prefs().getString("favicon_" + item.optString("url", "").hashCode(), "");
            if (!legacy.isEmpty()) {
                byte[] bytes = android.util.Base64.decode(legacy, android.util.Base64.DEFAULT);
                Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (b != null) { view.setImageBitmap(b); return; }
            }
        } catch (Exception ignored) {}
        view.setImageResource(android.R.drawable.sym_def_app_icon);
    }

    private void deleteApp(int index) {
        JSONArray data = apps();
        if (index >= 0 && index < data.length()) {
            data.remove(index); saveApps(data);
            Toast.makeText(this, "WebApp deleted", Toast.LENGTH_SHORT).show(); renderApps();
        }
    }

    private void showAppDialog(JSONObject existing, int index) {
        editingIndex = index;
        pendingIconPath = existing == null ? null : existing.optString("customIcon", null);
        pendingWebsiteIconPath = existing == null ? null : existing.optString("websiteIcon", null);
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(dp(20), dp(8), dp(20), 0);
        nameField = new EditText(this); nameField.setSingleLine(true); nameField.setHint("App name");
        urlField = new EditText(this); urlField.setSingleLine(true); urlField.setHint("Website URL (https://...)");
        urlField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        if (existing != null) { nameField.setText(existing.optString("name", "")); urlField.setText(existing.optString("url", "")); }

        iconPreview = new ImageView(this);
        iconPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iconPreview.setBackground(shape(Color.rgb(238,238,238), 14));
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(dp(64), dp(64));
        previewLp.gravity = Gravity.CENTER_HORIZONTAL; previewLp.topMargin = dp(8);
        fields.addView(iconPreview, previewLp);
        if (existing != null) loadIcon(iconPreview, existing);
        else iconPreview.setImageResource(android.R.drawable.sym_def_app_icon);
        iconStatus = text("Enter a website address to find its icon", 12, Color.GRAY);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.topMargin = dp(4);
        fields.addView(iconStatus, statusLp);
        urlField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                scheduleWebsiteIconFetch(value.toString());
            }
            @Override public void afterTextChanged(Editable value) {}
        });

        Button choose = new Button(this); choose.setText("Choose custom icon");
        choose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE); pick.setType("image/*");
                pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                startActivityForResult(pick, PICK_ICON);
            }
        });
        fields.addView(nameField); fields.addView(urlField); fields.addView(choose);
        appDialog = new AlertDialog.Builder(this).setTitle(existing == null ? "Create WebApp" : "Edit WebApp")
            .setView(fields).setNegativeButton("Cancel", null)
            .setPositiveButton(existing == null ? "Create" : "Save", null).create();
        appDialog.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
            @Override public void onShow(android.content.DialogInterface dialog) {
                appDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { saveDialogApp(); }
                });
            }
        });
        appDialog.show();
    }


    private void scheduleWebsiteIconFetch(final String rawAddress) {
        if (iconFetchTask != null) iconHandler.removeCallbacks(iconFetchTask);
        final String address = rawAddress.trim();
        if (address.length() < 5) return;
        iconStatus.setText("Looking for website icon…");
        iconStatus.setTextColor(Color.GRAY);
        iconFetchTask = new Runnable() {
            @Override public void run() { fetchWebsiteIcon(address); }
        };
        iconHandler.postDelayed(iconFetchTask, 900);
    }

    private void fetchWebsiteIcon(final String rawAddress) {
        new Thread(new Runnable() {
            @Override public void run() {
                Bitmap found = null;
                try {
                    String address = rawAddress.matches("(?i)^https?://.*") ? rawAddress : "https://" + rawAddress;
                    URL page = new URL(address);
                    HttpURLConnection pageConnection = (HttpURLConnection) page.openConnection();
                    pageConnection.setConnectTimeout(7000);
                    pageConnection.setReadTimeout(7000);
                    pageConnection.setInstanceFollowRedirects(true);
                    pageConnection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
                    InputStream pageStream = pageConnection.getInputStream();
                    ByteArrayOutputStream htmlBytes = new ByteArrayOutputStream();
                    byte[] pageBuffer = new byte[4096];
                    int pageCount;
                    while ((pageCount = pageStream.read(pageBuffer)) != -1 && htmlBytes.size() < 512000) htmlBytes.write(pageBuffer, 0, pageCount);
                    pageStream.close();
                    pageConnection.disconnect();
                    String html = new String(htmlBytes.toByteArray(), "UTF-8");
                    String iconHref = null;
                    Matcher tags = Pattern.compile("(?is)<link[^>]*>").matcher(html);
                    while (tags.find() && iconHref == null) {
                        String tag = tags.group();
                        if (tag.toLowerCase(java.util.Locale.US).contains("icon")) {
                            Matcher href = Pattern.compile("(?i)href\\\\s*=\\\\s*['\\\"]([^'\\\"]+)['\\\"]").matcher(tag);
                            if (href.find()) iconHref = href.group(1);
                        }
                    }
                    URL iconUrl = iconHref == null
                        ? new URL(page.getProtocol(), page.getHost(), page.getPort(), "/favicon.ico")
                        : new URL(page, iconHref);
                    HttpURLConnection connection = (HttpURLConnection) iconUrl.openConnection();
                    connection.setConnectTimeout(7000);
                    connection.setReadTimeout(7000);
                    connection.setInstanceFollowRedirects(true);
                    connection.setRequestProperty("User-Agent", "Mozilla/5.0");
                    InputStream stream = connection.getInputStream();
                    found = BitmapFactory.decodeStream(stream);
                    stream.close();
                    connection.disconnect();
                } catch (Exception ignored) {}
                final Bitmap result = found;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (urlField == null || !urlField.getText().toString().trim().equals(rawAddress)) return;
                        if (result != null) {
                            try {
                                File dir = new File(getFilesDir(), "icons"); dir.mkdirs();
                                String filename = "website_" + UUID.randomUUID().toString() + ".png";
                                FileOutputStream out = new FileOutputStream(new File(dir, filename));
                                result.compress(Bitmap.CompressFormat.PNG, 100, out);
                                out.flush(); out.close();
                                pendingWebsiteIconPath = "icons/" + filename;
                                pendingIconPath = null;
                                iconPreview.setImageBitmap(result);
                                iconStatus.setText("✓ Website icon found");
                                iconStatus.setTextColor(Color.rgb(35,145,65));
                            } catch (Exception e) {
                                iconStatus.setText("Couldn't save website icon");
                            }
                        } else {
                            iconStatus.setText("No /favicon.ico found — try a custom icon");
                            iconStatus.setTextColor(Color.GRAY);
                        }
                    }
                });
            }
        }, "Kermy-Favicon").start();
    }

    private void saveDialogApp() {
        String address = urlField.getText().toString().trim();
        if (address.isEmpty()) { urlField.setError("Enter a website URL"); return; }
        if (!address.matches("(?i)^https?://.*")) address = "https://" + address;
        String label = nameField.getText().toString().trim();
        if (label.isEmpty()) { label = Uri.parse(address).getHost(); }
        if (label == null || label.isEmpty()) label = address;
        JSONArray data = apps();
        JSONObject item = editingIndex >= 0 ? data.optJSONObject(editingIndex) : new JSONObject();
        if (item == null) item = new JSONObject();
        try {
            item.put("name", label); item.put("url", address);
            if (pendingIconPath != null) {
                item.put("customIcon", pendingIconPath);
                item.remove("websiteIcon");
            } else if (pendingWebsiteIconPath != null) {
                item.put("websiteIcon", pendingWebsiteIconPath);
                item.remove("customIcon");
            }
            if (editingIndex < 0) data.put(item);
            saveApps(data); renderApps(); appDialog.dismiss();
        } catch (Exception ignored) {}
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_ICON && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                InputStream in = getContentResolver().openInputStream(uri);
                Bitmap bitmap = BitmapFactory.decodeStream(in); if (in != null) in.close();
                if (bitmap == null) throw new Exception("Unsupported image");
                File dir = new File(getFilesDir(), "icons"); dir.mkdirs();
                String filename = "icon_" + UUID.randomUUID().toString() + ".png";
                FileOutputStream out = new FileOutputStream(new File(dir, filename));
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out); out.flush(); out.close();
                pendingIconPath = "icons/" + filename;
                pendingWebsiteIconPath = null;
                iconPreview.setImageBitmap(bitmap);
                iconStatus.setText("✓ Custom icon selected");
                iconStatus.setTextColor(Color.rgb(35,145,65));
                Toast.makeText(this, "Custom icon ready — save to apply", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Couldn't load that image", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showSettings() {
        LinearLayout panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(10), dp(20), dp(4));
        CheckBox blocker = new CheckBox(this); blocker.setText("Block ads and trackers");
        blocker.setTextSize(16); blocker.setChecked(prefs().getBoolean("adblock_enabled", false));
        blocker.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                prefs().edit().putBoolean("adblock_enabled", checked).commit();
            }
        });
        panel.addView(blocker);
        TextView info = text("Uses downloadable hosts lists. Blocking applies inside Kermy WebApps.", 12, Color.GRAY);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(-1, -2); infoLp.topMargin = dp(4); panel.addView(info, infoLp);
        new AlertDialog.Builder(this).setTitle("Settings").setView(panel)
            .setNeutralButton("Update blocklists", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    Blocker.update(MainActivity.this, new Runnable() { @Override public void run() { runOnUiThread(new Runnable() {
                        @Override public void run() { Toast.makeText(MainActivity.this, "Ad blocklists updated", Toast.LENGTH_LONG).show(); }
                    }); }});
                    Toast.makeText(MainActivity.this, "Updating blocklists…", Toast.LENGTH_SHORT).show();
                }
            }).setNegativeButton("Close", null)
            .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    prefs().edit().putBoolean("adblock_enabled", blocker.isChecked()).commit();
                    Toast.makeText(MainActivity.this, blocker.isChecked() ? "Ad blocking enabled" : "Ad blocking disabled", Toast.LENGTH_SHORT).show();
                }
            }).show();
    }

    private void openApp(String name, String url) {
        Intent intent = new Intent(this, WebAppActivity.class);
        intent.putExtra("name", name); intent.putExtra("url", url); startActivity(intent);
    }
}

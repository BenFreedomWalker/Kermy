package com.benfreedomwalker.kermy;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.PopupMenu;
import android.widget.PopupWindow;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.Build;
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
import java.util.Collections;
import java.util.Comparator;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String KEY_APPS = "items";
    private static final int PICK_ICON = 4102;
    private static final int EXPORT_APPS = 4103;
    private static final int IMPORT_APPS = 4104;
    private LinearLayout appList;
    private EditText browserSearch;
    private PopupWindow drawer;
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
    private String currentFolder = "All";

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
        currentFolder = prefs().getString("start_folder", "All");
        buildUi();
        openIncomingWebLink(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openIncomingWebLink(intent);
    }

    private void openIncomingWebLink(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return;
        Uri uri = intent.getData();
        if (uri == null) return;
        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) return;
        Intent browser = new Intent(this, WebAppActivity.class);
        browser.putExtra("url", uri.toString());
        startActivity(browser);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, dp(16), 0, dp(12));
        boolean darkMode = prefs().getBoolean("dark_mode", false);
        int surface = darkMode ? Color.rgb(18,18,18) : Color.rgb(250,250,250);
        int foreground = darkMode ? Color.WHITE : Color.rgb(35,35,35);
        root.setBackgroundColor(surface);
        getWindow().setStatusBarColor(surface);
        getWindow().setNavigationBarColor(surface);
        getWindow().getDecorView().setSystemUiVisibility(darkMode ? 0 :
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(View view, android.view.WindowInsets insets) {
                view.setPadding(insets.getSystemWindowInsetLeft(), dp(16)+insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), dp(12)+insets.getSystemWindowInsetBottom());
                return insets;
            }
        });

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);

        TextView menuButton = text("☰", 25, foreground);
        menuButton.setGravity(Gravity.CENTER);
        menuButton.setPadding(dp(12), dp(8), dp(12), dp(8));
        menuButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showDrawer(); }
        });
        toolbar.addView(menuButton, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(10), 0, dp(10), 0);
        searchRow.setBackground(shape(darkMode ? Color.rgb(38,38,38) : Color.WHITE, 14));
        browserSearch = new EditText(this);
        browserSearch.setSingleLine(true);
        browserSearch.setTextColor(foreground);
        browserSearch.setHintTextColor(darkMode ? Color.LTGRAY : Color.GRAY);
        browserSearch.setTextSize(15);
        browserSearch.setHint("Search WebApps or the web");
        browserSearch.setBackgroundColor(Color.TRANSPARENT);
        browserSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        browserSearch.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        browserSearch.setPadding(dp(3), dp(9), dp(3), dp(9));
        searchRow.addView(browserSearch, new LinearLayout.LayoutParams(0, -2, 1));
        TextView searchGo = text("↵", 22, foreground);
        searchGo.setGravity(Gravity.CENTER);
        searchGo.setPadding(dp(8), dp(5), dp(3), dp(5));
        searchRow.addView(searchGo);
        toolbar.addView(searchRow, new LinearLayout.LayoutParams(0, -2, 1));

        TextView viewMode = text(gridMode ? "☷" : "▦", 23, foreground);
        viewMode.setGravity(Gravity.CENTER);
        viewMode.setPadding(dp(12), dp(8), dp(12), dp(8));
        viewMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                gridMode = !gridMode;
                viewMode.setText(gridMode ? "☷" : "▦");
                renderApps();
            }
        });
        toolbar.addView(viewMode, new LinearLayout.LayoutParams(-2, -2));
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));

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
        browserSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) { renderApps(); }
            @Override public void afterTextChanged(Editable value) {}
        });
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

    private JSONArray folders() {
        try { return new JSONArray(prefs().getString("folders", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private void saveFolders(JSONArray data) {
        prefs().edit().putString("folders", data.toString()).apply();
    }

    private void createFolder() {
        final EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint("Folder name");
        new AlertDialog.Builder(this).setTitle("Create folder").setView(field)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    String name = field.getText().toString().trim();
                    if (name.isEmpty() || name.equalsIgnoreCase("All")) {
                        Toast.makeText(MainActivity.this, "Choose another folder name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    JSONArray list = folders();
                    for (int i=0;i<list.length();i++) {
                        if (name.equalsIgnoreCase(list.optString(i))) {
                            Toast.makeText(MainActivity.this, "That folder already exists", Toast.LENGTH_SHORT).show();
                            return;
                        }
                    }
                    list.put(name);
                    saveFolders(list);
                    currentFolder = name;
                    renderApps();
                    if (drawer != null && drawer.isShowing()) drawer.dismiss();
                    Toast.makeText(MainActivity.this, "Folder created", Toast.LENGTH_SHORT).show();
                }
            }).show();
    }

    private void chooseAppFolder(final int appIndex) {
        final JSONArray list = folders();
        final String[] choices = new String[list.length()+1];
        choices[0] = "All (remove from folders)";
        for (int i=0;i<list.length();i++) choices[i+1] = list.optString(i);
        new AlertDialog.Builder(this).setTitle("Add WebApp to folder")
            .setItems(choices, new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    JSONArray data = apps();
                    JSONObject item = data.optJSONObject(appIndex);
                    if (item == null) return;
                    try {
                        if (which == 0) item.remove("folder");
                        else item.put("folder", choices[which]);
                        saveApps(data);
                        renderApps();
                        Toast.makeText(MainActivity.this, which == 0 ? "WebApp removed from folders" : "Added to " + choices[which], Toast.LENGTH_SHORT).show();
                    } catch (Exception ignored) {}
                }
            }).show();
    }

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

    @Override public void onBackPressed() {
        if (drawer != null && drawer.isShowing()) { drawer.dismiss(); return; }
        super.onBackPressed();
    }

    private void renderApps() {
        appList.removeAllViews();
        JSONArray all = apps();
        String filter = browserSearch == null ? "" : browserSearch.getText().toString().trim().toLowerCase(java.util.Locale.US);
        boolean folderExists = currentFolder.equals("All");
        JSONArray knownFolders = folders();
        for (int f=0;f<knownFolders.length();f++) if (currentFolder.equals(knownFolders.optString(f))) folderExists = true;
        if (!folderExists) currentFolder = "All";
        final ArrayList<Integer> visibleIndices = new ArrayList<Integer>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject item = all.optJSONObject(i);
            if (item == null) continue;
            String name = item.optString("name", "WebApp").toLowerCase(java.util.Locale.US);
            String url = item.optString("url", "").toLowerCase(java.util.Locale.US);
            String assignedFolder = item.optString("folder", "");
            boolean inCurrentFolder = currentFolder.equals("All") || currentFolder.equals(assignedFolder);
            if (inCurrentFolder && (filter.isEmpty() || name.contains(filter) || url.contains(filter))) visibleIndices.add(Integer.valueOf(i));
        }
        final String sortOrder = prefs().getString("sort_order", "added");
        if (!sortOrder.equals("added")) {
            Collections.sort(visibleIndices, new Comparator<Integer>() {
                @Override public int compare(Integer first, Integer second) {
                    JSONObject a = all.optJSONObject(first.intValue());
                    JSONObject b = all.optJSONObject(second.intValue());
                    String an = a == null ? "" : a.optString("name", "");
                    String bn = b == null ? "" : b.optString("name", "");
                    int result = an.compareToIgnoreCase(bn);
                    return sortOrder.equals("name_desc") ? -result : result;
                }
            });
        }
        if (all.length() == 0) {
            TextView empty = text("Nothing here yet.\\nCreate a WebApp from any website.", 15, Color.GRAY);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(48), dp(20), dp(48));
            appList.addView(empty);
            return;
        }
        if (visibleIndices.isEmpty()) {
            TextView empty = text("No matching WebApps", 14, Color.GRAY);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(32), dp(16), dp(32));
            appList.addView(empty);
            return;
        }
        if (gridMode) {
            LinearLayout grid = new LinearLayout(this);
            grid.setOrientation(LinearLayout.VERTICAL);
            int rows = (visibleIndices.size() + 3) / 4;
            for (int row = 0; row < rows; row++) {
                LinearLayout line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                for (int col = 0; col < 4; col++) {
                    int index = row * 4 + col;
                    View cell = index < visibleIndices.size()
                        ? makeAppView(all.optJSONObject(visibleIndices.get(index).intValue()), visibleIndices.get(index).intValue(), true)
                        : new View(this);
                    LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, dp(112), 1f);
                    cellLp.setMargins(0, dp(4), 0, dp(8));
                    line.addView(cell, cellLp);
                }
                grid.addView(line, new LinearLayout.LayoutParams(-1, -2));
            }
            appList.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        } else {
            for (int i = 0; i < visibleIndices.size(); i++) {
                int appIndex = visibleIndices.get(i).intValue();
                View row = makeAppView(all.optJSONObject(appIndex), appIndex, false);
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
        if (!grid) { box.setPadding(dp(12), dp(10), dp(12), dp(10)); box.setBackground(shape(prefs().getBoolean("dark_mode", false) ? Color.rgb(35,35,35) : Color.WHITE, 15)); }
        else box.setPadding(dp(2), dp(4), dp(2), dp(4));

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setBackground(shape(Color.rgb(238,238,238), 15));
        loadIcon(icon, item);
        int iconSize = grid ? dp(58) : dp(50);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        if (!grid) iconLp.rightMargin = dp(13);
        box.addView(icon, iconLp);

        TextView label = text(name, grid ? 12 : 15, prefs().getBoolean("dark_mode", false) ? Color.WHITE : Color.rgb(35,35,35));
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
        box.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openApp(item); } });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                PopupMenu menu = new PopupMenu(MainActivity.this, v);
                menu.getMenu().add("Edit").setOnMenuItemClickListener(new android.view.MenuItem.OnMenuItemClickListener() {
                    @Override public boolean onMenuItemClick(android.view.MenuItem item) {
                        showAppDialog(apps().optJSONObject(index), index); return true;
                    }
                });
                menu.getMenu().add("Add to folder").setOnMenuItemClickListener(new android.view.MenuItem.OnMenuItemClickListener() {
                    @Override public boolean onMenuItemClick(android.view.MenuItem item) {
                        chooseAppFolder(index); return true;
                    }
                });
                menu.getMenu().add("Add to Home screen").setOnMenuItemClickListener(new android.view.MenuItem.OnMenuItemClickListener() {
                    @Override public boolean onMenuItemClick(android.view.MenuItem item) {
                        addWebAppToHomeScreen(name, url);
                        return true;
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

    private CheckBox sandboxToggle, cameraToggle, microphoneToggle, locationToggle, fileUploadToggle, downloadsToggle;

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
        TextView securityHeading = text("SANDBOX & PERMISSIONS", 12, Color.GRAY);
        securityHeading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams securityLp = new LinearLayout.LayoutParams(-1, -2);
        securityLp.topMargin = dp(18); securityLp.bottomMargin = dp(4);
        fields.addView(securityHeading, securityLp);
        sandboxToggle = new CheckBox(this);
        sandboxToggle.setText("Enable isolated storage and sandbox");
        sandboxToggle.setChecked(existing != null && existing.optBoolean("sandboxed", false));
        fields.addView(sandboxToggle);
        TextView sandboxInfo = text("Separate cookies and website data. Requires a recent Android System WebView.", 11, Color.GRAY);
        fields.addView(sandboxInfo);
        cameraToggle = new CheckBox(this); cameraToggle.setText("Allow camera");
        microphoneToggle = new CheckBox(this); microphoneToggle.setText("Allow microphone");
        locationToggle = new CheckBox(this); locationToggle.setText("Allow location");
        fileUploadToggle = new CheckBox(this); fileUploadToggle.setText("Allow file uploads");
        downloadsToggle = new CheckBox(this); downloadsToggle.setText("Allow downloads (including blob/data)");
        cameraToggle.setChecked(existing != null && existing.optBoolean("sandboxCamera", false));
        microphoneToggle.setChecked(existing != null && existing.optBoolean("sandboxMicrophone", false));
        locationToggle.setChecked(existing != null && existing.optBoolean("sandboxLocation", false));
        fileUploadToggle.setChecked(existing != null && existing.optBoolean("sandboxFileUpload", false));
        downloadsToggle.setChecked(existing != null && existing.optBoolean("sandboxDownloads", false));
        fields.addView(cameraToggle); fields.addView(microphoneToggle);
        fields.addView(locationToggle); fields.addView(fileUploadToggle); fields.addView(downloadsToggle);
        android.widget.CompoundButton.OnCheckedChangeListener sandboxOptions = new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                cameraToggle.setEnabled(checked); microphoneToggle.setEnabled(checked);
                locationToggle.setEnabled(checked); fileUploadToggle.setEnabled(checked); downloadsToggle.setEnabled(checked);
            }
        };
        sandboxToggle.setOnCheckedChangeListener(sandboxOptions);
        sandboxOptions.onCheckedChanged(sandboxToggle, sandboxToggle.isChecked());
        ScrollView formScroll = new ScrollView(this);
        formScroll.setFillViewport(false);
        formScroll.addView(fields);
        appDialog = new AlertDialog.Builder(this).setTitle(existing == null ? "Create WebApp" : "Edit WebApp")
            .setView(formScroll).setNegativeButton("Cancel", null)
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
                String address = rawAddress.matches("(?i)^https?://.*") ? rawAddress : "https://" + rawAddress;
                final Bitmap result = FaviconFetcher.fetch(address);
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
                                iconStatus.setText("✓ High-resolution website icon found");
                                iconStatus.setTextColor(Color.rgb(35,145,65));
                            } catch (Exception e) {
                                iconStatus.setText("Couldn't save website icon");
                            }
                        } else {
                            iconStatus.setText("No usable website icon found — try a custom icon");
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
            item.put("sandboxed", sandboxToggle.isChecked());
            if (sandboxToggle.isChecked() && item.optString("sandboxId", "").isEmpty()) item.put("sandboxId", UUID.randomUUID().toString());
            item.put("sandboxCamera", sandboxToggle.isChecked() && cameraToggle.isChecked());
            item.put("sandboxMicrophone", sandboxToggle.isChecked() && microphoneToggle.isChecked());
            item.put("sandboxLocation", sandboxToggle.isChecked() && locationToggle.isChecked());
            item.put("sandboxFileUpload", sandboxToggle.isChecked() && fileUploadToggle.isChecked());
            item.put("sandboxDownloads", sandboxToggle.isChecked() && downloadsToggle.isChecked());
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
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (requestCode == EXPORT_APPS) { exportToUri(data.getData()); return; }
            if (requestCode == IMPORT_APPS) { importFromUri(data.getData()); return; }
        }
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

    private void deleteFolder(final String folderName) {
        new AlertDialog.Builder(this)
            .setTitle("Delete folder")
            .setMessage("Delete \"" + folderName + "\"? WebApps inside it will remain in All and become unassigned.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    JSONArray list = folders();
                    JSONArray remaining = new JSONArray();
                    for (int i = 0; i < list.length(); i++) {
                        String value = list.optString(i);
                        if (!value.equals(folderName)) remaining.put(value);
                    }
                    saveFolders(remaining);

                    JSONArray data = apps();
                    for (int i = 0; i < data.length(); i++) {
                        JSONObject item = data.optJSONObject(i);
                        if (item != null && item.optString("folder", "").equals(folderName)) {
                            item.remove("folder");
                        }
                    }
                    saveApps(data);

                    if (folderName.equals(currentFolder)) currentFolder = "All";
                    if (folderName.equals(prefs().getString("start_folder", "All"))) {
                        prefs().edit().putString("start_folder", "All").apply();
                    }
                    if (drawer != null && drawer.isShowing()) drawer.dismiss();
                    renderApps();
                    Toast.makeText(MainActivity.this, "Folder deleted", Toast.LENGTH_SHORT).show();
                }
            }).show();
    }

    private void addDrawerFolder(LinearLayout panel, final String folderName, boolean selected) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView entry = text((selected ? "●  " : "   ") + folderName, 15,
            prefs().getBoolean("dark_mode", false) ? Color.WHITE : Color.rgb(35,35,35));
        entry.setGravity(Gravity.CENTER_VERTICAL);
        entry.setPadding(dp(22), dp(13), dp(8), dp(13));
        entry.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                currentFolder = folderName;
                drawer.dismiss();
                renderApps();
            }
        });
        row.addView(entry, new LinearLayout.LayoutParams(0, -2, 1));

        if (!folderName.equals("All")) {
            TextView more = text("⋮", 22,
                prefs().getBoolean("dark_mode", false) ? Color.LTGRAY : Color.DKGRAY);
            more.setGravity(Gravity.CENTER);
            more.setPadding(dp(16), dp(7), dp(18), dp(7));
            more.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    PopupMenu menu = new PopupMenu(MainActivity.this, more);
                    menu.getMenu().add("Delete folder");
                    menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
                        @Override public boolean onMenuItemClick(android.view.MenuItem item) {
                            if (item.getTitle().toString().equals("Delete folder")) {
                                deleteFolder(folderName);
                                return true;
                            }
                            return false;
                        }
                    });
                    menu.show();
                }
            });
            row.addView(more, new LinearLayout.LayoutParams(-2, -2));
        }
        panel.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showDrawer() {
        if (drawer != null && drawer.isShowing()) { drawer.dismiss(); return; }
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(0, dp(12), 0, dp(12));
        panel.setBackgroundColor(prefs().getBoolean("dark_mode", false) ? Color.rgb(30,30,30) : Color.WHITE);
        panel.setElevation(dp(14));
        TextView heading = text("Kermy", 22, prefs().getBoolean("dark_mode", false) ? Color.WHITE : Color.BLACK);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setPadding(dp(22), dp(18), dp(18), dp(18));
        panel.addView(heading);
        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(232,232,232));
        panel.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        TextView home = text("⌂    WebApps", 16, prefs().getBoolean("dark_mode", false) ? Color.WHITE : Color.rgb(35,35,35));
        home.setGravity(Gravity.CENTER_VERTICAL);
        home.setPadding(dp(22), dp(17), dp(18), dp(17));
        home.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { drawer.dismiss(); } });
        panel.addView(home);
        TextView create = text("＋    Create WebApp", 16, prefs().getBoolean("dark_mode", false) ? Color.WHITE : Color.rgb(35,35,35));
        create.setGravity(Gravity.CENTER_VERTICAL);
        create.setPadding(dp(22), dp(17), dp(18), dp(17));
        create.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                drawer.dismiss();
                showAppDialog(null, -1);
            }
        });
        panel.addView(create);
        TextView settings = text("⚙    Settings", 16, prefs().getBoolean("dark_mode", false) ? Color.WHITE : Color.rgb(35,35,35));
        settings.setGravity(Gravity.CENTER_VERTICAL);
        settings.setPadding(dp(22), dp(17), dp(18), dp(17));
        settings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                drawer.dismiss();
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        panel.addView(settings);
        TextView foldersHeading = text("FOLDERS", 11, Color.GRAY);
        foldersHeading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        foldersHeading.setPadding(dp(22), dp(18), dp(18), dp(6));
        panel.addView(foldersHeading);
        addDrawerFolder(panel, "All", currentFolder.equals("All"));
        JSONArray folderList = folders();
        for (int i=0;i<folderList.length();i++) {
            String folderName = folderList.optString(i);
            if (!folderName.trim().isEmpty()) addDrawerFolder(panel, folderName, currentFolder.equals(folderName));
        }
        TextView newFolder = text("＋    Create folder", 15, prefs().getBoolean("dark_mode", false) ? Color.WHITE : Color.rgb(35,35,35));
        newFolder.setGravity(Gravity.CENTER_VERTICAL);
        newFolder.setPadding(dp(22), dp(13), dp(18), dp(13));
        newFolder.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { drawer.dismiss(); createFolder(); }
        });
        panel.addView(newFolder);
        android.widget.ScrollView drawerScroll = new android.widget.ScrollView(this);
        drawerScroll.setFillViewport(true);
        drawerScroll.setVerticalScrollBarEnabled(false);
        drawerScroll.addView(panel, new android.widget.ScrollView.LayoutParams(-1, -2));
        drawer = new PopupWindow(drawerScroll, dp(285), -1, true);
        drawer.setBackgroundDrawable(shape(Color.WHITE, 0));
        drawer.setOutsideTouchable(true);
        drawer.setElevation(dp(16));
        drawer.showAtLocation(getWindow().getDecorView(), Gravity.LEFT | Gravity.TOP, 0, 0);
    }

    private void exportApps() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "kermy-webapps.json");
        startActivityForResult(intent, EXPORT_APPS);
    }

    private void importApps() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, IMPORT_APPS);
    }

    private void exportToUri(Uri uri) {
        try {
            JSONArray source = apps(), clean = new JSONArray();
            for (int i = 0; i < source.length(); i++) {
                JSONObject item = source.optJSONObject(i);
                if (item == null) continue;
                JSONObject entry = new JSONObject();
                entry.put("name", item.optString("name", "WebApp"));
                entry.put("url", item.optString("url", ""));
                clean.put(entry);
            }
            OutputStreamWriter writer = new OutputStreamWriter(getContentResolver().openOutputStream(uri), "UTF-8");
            writer.write(clean.toString(2)); writer.flush(); writer.close();
            Toast.makeText(this, "WebApps exported", Toast.LENGTH_LONG).show();
        } catch (Exception e) { Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private void importFromUri(Uri uri) {
        try {
            InputStream input = getContentResolver().openInputStream(uri);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096]; int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            input.close();
            JSONArray incoming = new JSONArray(new String(bytes.toByteArray(), "UTF-8"));
            JSONArray current = apps();
            int added = 0, updated = 0;
            ArrayList<String> iconUrls = new ArrayList<String>();
            for (int i = 0; i < incoming.length(); i++) {
                JSONObject raw = incoming.optJSONObject(i);
                if (raw == null) continue;
                String name = raw.optString("name", "").trim(), url = raw.optString("url", "").trim();
                if (name.isEmpty() || url.isEmpty() || !(url.startsWith("http://") || url.startsWith("https://"))) continue;
                JSONObject match = null;
                for (int j = 0; j < current.length(); j++) {
                    JSONObject old = current.optJSONObject(j);
                    if (old != null && old.optString("url", "").equalsIgnoreCase(url)) { match = old; break; }
                }
                if (match == null) { match = new JSONObject(); match.put("name", name); match.put("url", url); current.put(match); added++; }
                else { match.put("name", name); updated++; }
                if (match.optString("customIcon", "").isEmpty() && match.optString("websiteIcon", "").isEmpty()) {
                    iconUrls.add(url);
                }
            }
            saveApps(current); renderApps();
            Toast.makeText(this, "Imported " + added + " new, updated " + updated +
                (iconUrls.size() > 0 ? " — fetching icons…" : ""), Toast.LENGTH_LONG).show();
            if (!iconUrls.isEmpty()) fetchImportedIcons(iconUrls);
        } catch (Exception e) { Toast.makeText(this, "Import failed: invalid WebApps JSON", Toast.LENGTH_LONG).show(); }
    }

    private void fetchImportedIcons(final ArrayList<String> urls) {
        new Thread(new Runnable() {
            @Override public void run() {
                int saved = 0;
                for (int i = 0; i < urls.size(); i++) {
                    final String address = urls.get(i);
                    Bitmap bitmap = FaviconFetcher.fetch(address);
                    if (bitmap == null) continue;
                    try {
                        File dir = new File(getFilesDir(), "icons");
                        dir.mkdirs();
                        String filename = "import_" + UUID.randomUUID().toString() + ".png";
                        FileOutputStream out = new FileOutputStream(new File(dir, filename));
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                        out.flush(); out.close();
                        final String path = "icons/" + filename;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                JSONArray latest = apps();
                                for (int j = 0; j < latest.length(); j++) {
                                    JSONObject entry = latest.optJSONObject(j);
                                    if (entry != null && entry.optString("url", "").equalsIgnoreCase(address) &&
                                        entry.optString("customIcon", "").isEmpty()) {
                                        try { entry.put("websiteIcon", path); } catch (Exception ignored) {}
                                        saveApps(latest); renderApps(); break;
                                    }
                                }
                            }
                        });
                        saved++;
                    } catch (Exception ignored) {}
                }
                final int count = saved;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(MainActivity.this, "Fetched " + count + " high-resolution website icons", Toast.LENGTH_LONG).show();
                    }
                });
            }
        }, "Kermy-Import-Icons").start();
    }

    private String sandboxProfileName(String url) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(url.getBytes("UTF-8"));
            StringBuilder result = new StringBuilder("kermy_");
            for (int i = 0; i < 16; i++) result.append(String.format(java.util.Locale.US, "%02x", digest[i] & 255));
            return result.toString();
        } catch (Exception e) { return "kermy_" + Integer.toHexString(url.hashCode()); }
    }

    private void addWebAppToHomeScreen(String name, String url) {
        Intent launch = new Intent(this, WebAppActivity.class);
        launch.setAction(Intent.ACTION_VIEW);
        launch.putExtra("name", name);
        launch.putExtra("url", url);
        addSecurityExtras(launch, findApp(url), url);
        String shortcutId = "webapp_" + Integer.toHexString(url.hashCode());
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                ShortcutManager manager = (ShortcutManager) getSystemService(SHORTCUT_SERVICE);
                if (manager == null || !manager.isRequestPinShortcutSupported()) {
                    Toast.makeText(this, "Your launcher doesn't support pinned shortcuts", Toast.LENGTH_LONG).show();
                    return;
                }
                Bitmap shortcutBitmap = findWebAppIcon(url);
                if (shortcutBitmap == null) {
                    int iconId = getResources().getIdentifier("icon", "mipmap", getPackageName());
                    if (iconId != 0) shortcutBitmap = BitmapFactory.decodeResource(getResources(), iconId);
                }
                if (shortcutBitmap == null) {
                    shortcutBitmap = Bitmap.createBitmap(dp(48), dp(48), Bitmap.Config.ARGB_8888);
                    shortcutBitmap.eraseColor(Color.rgb(70, 130, 180));
                }
                ShortcutInfo shortcut = new ShortcutInfo.Builder(this, shortcutId)
                    .setShortLabel(name.length() > 25 ? name.substring(0, 25) : name)
                    .setLongLabel(name)
                    .setIcon(Icon.createWithBitmap(shortcutBitmap))
                    .setIntent(launch)
                    .build();
                manager.requestPinShortcut(shortcut, null);
                Toast.makeText(this, "Home screen shortcut requested", Toast.LENGTH_SHORT).show();
            } else {
                Intent install = new Intent("com.android.launcher.action.INSTALL_SHORTCUT");
                install.putExtra(Intent.EXTRA_SHORTCUT_INTENT, launch);
                install.putExtra(Intent.EXTRA_SHORTCUT_NAME, name);
                install.putExtra(Intent.EXTRA_SHORTCUT_ICON, shortcutBitmapForLegacy(url));
                sendBroadcast(install);
                Toast.makeText(this, "Shortcut request sent", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't create home screen shortcut", Toast.LENGTH_LONG).show();
        }
    }

    private Bitmap findWebAppIcon(String url) {
        JSONArray data = apps();
        for (int i = 0; i < data.length(); i++) {
            JSONObject entry = data.optJSONObject(i);
            if (entry == null || !entry.optString("url", "").equalsIgnoreCase(url)) continue;
            String path = entry.optString("customIcon", "");
            if (path.isEmpty()) path = entry.optString("websiteIcon", "");
            if (!path.isEmpty()) {
                Bitmap bitmap = BitmapFactory.decodeFile(new File(getFilesDir(), path).getAbsolutePath());
                if (bitmap != null) return bitmap;
            }
            String encoded = entry.optString("favicon", "");
            if (encoded.isEmpty()) encoded = prefs().getString("favicon_" + url.hashCode(), "");
            if (!encoded.isEmpty()) {
                try {
                    byte[] bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT);
                    Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (bitmap != null) return bitmap;
                } catch (Exception ignored) {}
            }
            break;
        }
        return null;
    }

    private Bitmap shortcutBitmapForLegacy(String url) {
        Bitmap bitmap = findWebAppIcon(url);
        if (bitmap == null) {
            int iconId = getResources().getIdentifier("icon", "mipmap", getPackageName());
            bitmap = iconId != 0 ? BitmapFactory.decodeResource(getResources(), iconId) : null;
        }
        if (bitmap == null) {
            bitmap = Bitmap.createBitmap(dp(48), dp(48), Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(Color.rgb(70, 130, 180));
        }
        return bitmap;
    }

    private JSONObject findApp(String url) {
        JSONArray data = apps();
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item != null && item.optString("url", "").equalsIgnoreCase(url)) return item;
        }
        return null;
    }

    private void addSecurityExtras(Intent intent, JSONObject item, String url) {
        boolean sandbox = item != null && item.optBoolean("sandboxed", false);
        intent.putExtra("sandboxed", sandbox);
        if (item != null) intent.putExtra("sandbox_id", item.optString("sandboxId", ""));
        if (!sandbox) return;
        String profileId = item.optString("sandboxId", "");
        intent.putExtra("sandbox_profile", "kermy_" + (profileId.isEmpty() ? sandboxProfileName(url).substring(6) : profileId.replaceAll("[^A-Za-z0-9_]", "")));
        intent.putExtra("sandbox_camera", item.optBoolean("sandboxCamera", false));
        intent.putExtra("sandbox_microphone", item.optBoolean("sandboxMicrophone", false));
        intent.putExtra("sandbox_location", item.optBoolean("sandboxLocation", false));
        intent.putExtra("sandbox_file_upload", item.optBoolean("sandboxFileUpload", false));
        intent.putExtra("sandbox_downloads", item.optBoolean("sandboxDownloads", false));
    }

    private void openApp(JSONObject item) {
        if (item == null) return;
        String url = item.optString("url", "");
        Intent intent = new Intent(this, WebAppActivity.class);
        intent.putExtra("name", item.optString("name", "WebApp"));
        intent.putExtra("url", url);
        addSecurityExtras(intent, item, url);
        startActivity(intent);
    }
}

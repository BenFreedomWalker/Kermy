package com.benfreedomwalker.kermy;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.Manifest;
import org.unifiedpush.android.connector.ConstantsKt;
import org.unifiedpush.android.connector.UnifiedPush;
import android.app.role.RoleManager;
import android.content.Intent;
import android.provider.Settings;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.UUID;
import android.os.Bundle;
import android.os.Build;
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
import android.net.Uri;
import java.io.*;
import org.json.JSONArray;
import org.json.JSONObject;

public class SettingsActivity extends Activity {
    private static final int EXPORT_APPS = 7101;
    private TextView defaultBrowserAction;
    private TextView pushDistributorStatus;
    private static final int IMPORT_APPS = 7102;

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (requestCode == EXPORT_APPS) {
                JSONArray stored = readApps();
                JSONArray clean = new JSONArray();
                for (int i = 0; i < stored.length(); i++) {
                    JSONObject app = stored.optJSONObject(i);
                    if (app == null) continue;
                    JSONObject entry = new JSONObject();
                    entry.put("name", app.optString("name", "WebApp"));
                    entry.put("url", app.optString("url", ""));
                    String[] securityKeys = { "sandboxed", "sandboxCamera", "sandboxMicrophone", "sandboxLocation", "sandboxFileUpload", "sandboxDownloads" };
                    for (String key : securityKeys) entry.put(key, app.optBoolean(key, false));
                    clean.put(entry);
                }
                OutputStream out = getContentResolver().openOutputStream(uri);
                out.write(clean.toString(2).getBytes("UTF-8"));
                out.close();
                Toast.makeText(this, "WebApps exported", Toast.LENGTH_LONG).show();
            } else if (requestCode == IMPORT_APPS) {
                InputStream in = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096]; int count;
                while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
                in.close();
                JSONArray incoming = new JSONArray(new String(bytes.toByteArray(), "UTF-8"));
                JSONArray stored = readApps();
                int added = 0, updated = 0;
                for (int i = 0; i < incoming.length(); i++) {
                    JSONObject item = incoming.optJSONObject(i);
                    if (item == null) continue;
                    String name = item.optString("name", "").trim();
                    String url = item.optString("url", "").trim();
                    if (name.isEmpty() || url.isEmpty() ||
                        !(url.startsWith("http://") || url.startsWith("https://"))) continue;
                    JSONObject match = null;
                    for (int j = 0; j < stored.length(); j++) {
                        JSONObject old = stored.optJSONObject(j);
                        if (old != null && old.optString("url", "").equalsIgnoreCase(url)) { match = old; break; }
                    }
                    if (match == null) {
                        match = new JSONObject(); match.put("name", name); match.put("url", url);
                        stored.put(match); added++;
                    } else { match.put("name", name); updated++; }
                    if (item.has("sandboxed")) {
                        String[] securityKeys = { "sandboxed", "sandboxCamera", "sandboxMicrophone", "sandboxLocation", "sandboxFileUpload", "sandboxDownloads" };
                        for (String key : securityKeys) match.put(key, item.optBoolean(key, false));
                        if (match.optBoolean("sandboxed", false) && match.optString("sandboxId", "").isEmpty())
                            match.put("sandboxId", UUID.randomUUID().toString());
                    }
                }
                writeApps(stored);
                Toast.makeText(this, "Imported " + added + " new, updated " + updated, Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't process WebApps file", Toast.LENGTH_LONG).show();
        }
    }

    private JSONArray readApps() throws Exception {
        File file = new File(getFilesDir(), "webapps.json");
        if (!file.exists()) return new JSONArray();
        FileInputStream in = new FileInputStream(file);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096]; int count;
        while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
        in.close();
        return new JSONArray(new String(bytes.toByteArray(), "UTF-8"));
    }

    private void writeApps(JSONArray apps) throws Exception {
        File file = new File(getFilesDir(), "webapps.json");
        File temp = new File(getFilesDir(), "webapps.json.tmp");
        FileOutputStream out = new FileOutputStream(temp);
        out.write(apps.toString(2).getBytes("UTF-8"));
        out.flush(); out.getFD().sync(); out.close();
        if (file.exists() && !file.delete()) throw new Exception("Cannot replace WebApps file");
        if (!temp.renameTo(file)) throw new Exception("Cannot save WebApps file");
    }

    private void openDefaultBrowserSettings() {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = getSystemService(RoleManager.class);
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                if (roles.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                    Toast.makeText(this, "Kermy is already the default browser", Toast.LENGTH_SHORT).show();
                    updateDefaultBrowserAction();
                } else {
                    startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_BROWSER), 7103);
                }
                return;
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
            } else {
                Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"));
                startActivity(view);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Open Android Settings and choose Kermy under Default apps", Toast.LENGTH_LONG).show();
        }
    }

    private void updateDefaultBrowserAction() {
        if (defaultBrowserAction == null) return;
        boolean isDefault = false;
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = getSystemService(RoleManager.class);
            isDefault = roles != null && roles.isRoleAvailable(RoleManager.ROLE_BROWSER)
                && roles.isRoleHeld(RoleManager.ROLE_BROWSER);
        }
        defaultBrowserAction.setText(isDefault ? "Kermy is the default browser" : "Set as default browser");
        defaultBrowserAction.setEnabled(!isDefault);
    }

    @Override protected void onResume() {
        super.onResume();
        updateDefaultBrowserAction();
        updatePushDistributorStatus();
    }

    private void downloadMissingFavicons(final TextView button) {
        button.setEnabled(false);
        button.setText("Finding high-resolution icons…");
        new Thread(new Runnable() {
            @Override public void run() {
                int saved = 0, failed = 0;
                try {
                    JSONArray apps = readApps();
                    for (int i = 0; i < apps.length(); i++) {
                        JSONObject item = apps.optJSONObject(i);
                        if (item == null || !item.optString("customIcon", "").isEmpty()) continue;
                        String address = item.optString("url", "").trim();
                        Bitmap bitmap = FaviconFetcher.fetch(address);
                        if (bitmap == null) { failed++; continue; }
                        try {
                            File dir = new File(getFilesDir(), "icons");
                            if (!dir.exists()) dir.mkdirs();
                            String filename = "download_" + UUID.randomUUID().toString() + ".png";
                            FileOutputStream iconOut = new FileOutputStream(new File(dir, filename));
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, iconOut);
                            iconOut.flush(); iconOut.close();
                            item.put("websiteIcon", "icons/" + filename);
                            saved++;
                        } catch (Exception ignored) { failed++; }
                    }
                    writeApps(apps);
                } catch (Exception ignored) { }
                final int downloaded = saved, notFound = failed;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        button.setEnabled(true);
                        button.setText("Download missing favicons");
                        Toast.makeText(SettingsActivity.this,
                            "Saved " + downloaded + " high-resolution icons" +
                            (notFound > 0 ? ", " + notFound + " unavailable" : ""),
                            Toast.LENGTH_LONG).show();
                    }
                });
            }
        }, "Kermy-Favicon-Download").start();
    }

    private String pushDistributorName(String packageName) {
        if (packageName == null || packageName.isEmpty()) return "Not selected";
        try {
            android.content.pm.ApplicationInfo info =
                getPackageManager().getApplicationInfo(packageName, 0);
            return getPackageManager().getApplicationLabel(info).toString();
        } catch (Exception e) {
            return packageName;
        }
    }

    private void updatePushDistributorStatus() {
        if (pushDistributorStatus == null) return;
        pushDistributorStatus.setText("Checking…");
        new Thread(new Runnable() {
            @Override public void run() {
                final String name = pushDistributorName(
                    UnifiedPush.getSavedDistributor(SettingsActivity.this));
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (pushDistributorStatus != null) {
                            pushDistributorStatus.setText(name);
                        }
                    }
                });
            }
        }, "Kermy-Push-Status").start();
    }

    private void registerForUnifiedPush() {
        try {
            UnifiedPush.register(this, ConstantsKt.INSTANCE_DEFAULT, "Kermy", null);
            Toast.makeText(this, "Push registration requested", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Push setup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void choosePushDistributor() {
        final java.util.List<String> distributors = UnifiedPush.getDistributors(this);
        if (distributors == null || distributors.isEmpty()) {
            new AlertDialog.Builder(this)
                .setTitle("No push service available")
                .setMessage("Install Sunup, then return here to select it.")
                .setPositiveButton("OK", null)
                .show();
            return;
        }

        final String[] packages = distributors.toArray(new String[distributors.size()]);
        final String[] labels = new String[packages.length];
        for (int i = 0; i < packages.length; i++) {
            labels[i] = pushDistributorName(packages[i]);
        }

        new AlertDialog.Builder(this)
            .setTitle("Choose push service")
            .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                    UnifiedPush.saveDistributor(SettingsActivity.this, packages[which]);
                    updatePushDistributorStatus();
                    Toast.makeText(SettingsActivity.this,
                        labels[which] + " selected", Toast.LENGTH_SHORT).show();
                }
            }).show();
    }

    private void enablePushNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 7110);
            return;
        }

        String distributor = UnifiedPush.getSavedDistributor(this);
        if (distributor == null || distributor.isEmpty()) {
            choosePushDistributor();
            return;
        }

        try {
            UnifiedPush.register(this, ConstantsKt.INSTANCE_DEFAULT, "Kermy", null);
            prefs().edit().putBoolean("push_enabled", true).apply();
            Toast.makeText(this, "Push registration requested", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Push setup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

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

        LinearLayout defaultBrowserCard = new LinearLayout(this);
        defaultBrowserCard.setOrientation(LinearLayout.VERTICAL);
        defaultBrowserCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        defaultBrowserCard.setBackground(shape(card, 16));
        TextView defaultBrowserTitle = text("Default browser", 16, fg);
        defaultBrowserCard.addView(defaultBrowserTitle);
        TextView defaultBrowserInfo = text("Use Kermy to open web links from other apps.", 12, Color.GRAY);
        LinearLayout.LayoutParams defaultInfoLp = new LinearLayout.LayoutParams(-1, -2);
        defaultInfoLp.topMargin = dp(4);
        defaultBrowserCard.addView(defaultBrowserInfo, defaultInfoLp);
        defaultBrowserAction = text("Set as default browser", 15, fg);
        defaultBrowserAction.setGravity(Gravity.CENTER);
        defaultBrowserAction.setPadding(dp(12), dp(12), dp(12), dp(12));
        defaultBrowserAction.setBackground(shape(dark ? Color.rgb(55,55,55) : Color.rgb(238,238,238), 12));
        LinearLayout.LayoutParams defaultActionLp = new LinearLayout.LayoutParams(-1, -2);
        defaultActionLp.topMargin = dp(12);
        defaultBrowserCard.addView(defaultBrowserAction, defaultActionLp);
        defaultBrowserAction.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openDefaultBrowserSettings(); }
        });
        root.addView(defaultBrowserCard, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout pushCard = new LinearLayout(this);
        pushCard.setOrientation(LinearLayout.VERTICAL);
        pushCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        pushCard.setBackground(shape(card, 16));
        LinearLayout.LayoutParams pushCardLp = new LinearLayout.LayoutParams(-1, -2);
        pushCardLp.topMargin = dp(10);
        TextView pushTitle = text("Website notifications", 16, fg);
        pushCard.addView(pushTitle);
        LinearLayout distributorRow = new LinearLayout(this);
        distributorRow.setGravity(Gravity.CENTER_VERTICAL);
        distributorRow.setPadding(0, dp(12), 0, dp(4));
        TextView distributorLabel = text("Push service", 14, fg);
        distributorRow.addView(distributorLabel, new LinearLayout.LayoutParams(0, -2, 1));
        pushDistributorStatus = text("Not selected", 14, Color.GRAY);
        distributorRow.addView(pushDistributorStatus);
        pushCard.addView(distributorRow);
        TextView chooseDistributor = text("Choose push service", 15, fg);
        chooseDistributor.setGravity(Gravity.CENTER);
        chooseDistributor.setPadding(dp(12), dp(12), dp(12), dp(12));
        chooseDistributor.setBackground(shape(dark ? Color.rgb(55,55,55) : Color.rgb(238,238,238), 12));
        LinearLayout.LayoutParams chooseLp = new LinearLayout.LayoutParams(-1, -2);
        chooseLp.topMargin = dp(8);
        pushCard.addView(chooseDistributor, chooseLp);
        chooseDistributor.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { choosePushDistributor(); }
        });
        TextView pushAction = text("Enable push notifications", 15, fg);
        pushAction.setGravity(Gravity.CENTER);
        pushAction.setPadding(dp(12), dp(12), dp(12), dp(12));
        pushAction.setBackground(shape(dark ? Color.rgb(55,55,55) : Color.rgb(238,238,238), 12));
        LinearLayout.LayoutParams pushActionLp = new LinearLayout.LayoutParams(-1, -2);
        pushActionLp.topMargin = dp(8);
        pushCard.addView(pushAction, pushActionLp);
        pushAction.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { enablePushNotifications(); }
        });
        updatePushDistributorStatus();
        root.addView(pushCard);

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

        TextView menuHeading = text("MAIN MENU", 12, Color.GRAY);
        menuHeading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sectionLp = new LinearLayout.LayoutParams(-1, -2);
        sectionLp.topMargin = dp(24); sectionLp.bottomMargin = dp(10);
        root.addView(menuHeading, sectionLp);
        LinearLayout sortCard = new LinearLayout(this);
        sortCard.setOrientation(LinearLayout.VERTICAL);
        sortCard.setPadding(dp(16), dp(14), dp(16), dp(12));
        sortCard.setBackground(shape(card, 16));
        TextView sortTitle = text("Sort WebApps", 16, fg);
        sortCard.addView(sortTitle);
        TextView sortInfo = text("Choose how WebApps are arranged on the home screen.", 12, Color.GRAY);
        LinearLayout.LayoutParams sortInfoLp = new LinearLayout.LayoutParams(-1, -2);
        sortInfoLp.topMargin = dp(4); sortCard.addView(sortInfo, sortInfoLp);
        RadioGroup sorting = new RadioGroup(this);
        sorting.setOrientation(RadioGroup.VERTICAL);
        RadioButton added = new RadioButton(this); added.setText("Recently added (default order)"); added.setId(11);
        RadioButton ascending = new RadioButton(this); ascending.setText("Name (A–Z)"); ascending.setId(12);
        RadioButton descending = new RadioButton(this); descending.setText("Name (Z–A)"); descending.setId(13);
        sorting.addView(added); sorting.addView(ascending); sorting.addView(descending);
        String sortOrder = prefs().getString("sort_order", "added");
        sorting.check(sortOrder.equals("name_asc") ? 12 : sortOrder.equals("name_desc") ? 13 : 11);
        sorting.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int checkedId) {
                String value = checkedId == 12 ? "name_asc" : checkedId == 13 ? "name_desc" : "added";
                prefs().edit().putString("sort_order", value).apply();
            }
        });
        sortCard.addView(sorting);
        root.addView(sortCard);
        LinearLayout startCard = new LinearLayout(this);
        startCard.setOrientation(LinearLayout.VERTICAL);
        startCard.setPadding(dp(16), dp(14), dp(16), dp(12));
        startCard.setBackground(shape(card, 16));
        TextView startTitle = text("Starting folder", 16, fg);
        startCard.addView(startTitle);
        TextView startInfo = text("Choose which collection Kermy opens when launched.", 12, Color.GRAY);
        LinearLayout.LayoutParams startInfoLp = new LinearLayout.LayoutParams(-1, -2);
        startInfoLp.topMargin = dp(4);
        startCard.addView(startInfo, startInfoLp);
        RadioGroup startFolders = new RadioGroup(this);
        startFolders.setOrientation(RadioGroup.VERTICAL);
        RadioButton startAll = new RadioButton(this);
        startAll.setText("All");
        startAll.setId(500);
        startFolders.addView(startAll);
        JSONArray folderNames;
        try { folderNames = new JSONArray(prefs().getString("folders", "[]")); }
        catch (Exception e) { folderNames = new JSONArray(); }
        for (int i=0;i<folderNames.length();i++) {
            String folderName = folderNames.optString(i);
            if (folderName.trim().isEmpty()) continue;
            RadioButton option = new RadioButton(this);
            option.setText(folderName);
            option.setId(501+i);
            startFolders.addView(option);
        }
        final JSONArray availableFolders = folderNames;
        String startingFolder = prefs().getString("start_folder", "All");
        int selectedFolderId = 500;
        for (int i=0;i<availableFolders.length();i++) {
            if (startingFolder.equals(availableFolders.optString(i))) selectedFolderId = 501+i;
        }
        startFolders.check(selectedFolderId);
        startFolders.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int checkedId) {
                String value = "All";
                if (checkedId >= 501) {
                    int index = checkedId - 501;
                    value = availableFolders.optString(index, "All");
                }
                prefs().edit().putString("start_folder", value).apply();
            }
        });
        startCard.addView(startFolders);
        LinearLayout.LayoutParams startCardLp = new LinearLayout.LayoutParams(-1, -2);
        startCardLp.topMargin = dp(10);
        root.addView(startCard, startCardLp);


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
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/json");
                intent.putExtra(Intent.EXTRA_TITLE, "kermy-webapps.json");
                startActivityForResult(intent, 7101);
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
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, 7102);
            }
        });
        dataCard.addView(importApps);
        View faviconDivider = new View(this);
        faviconDivider.setBackgroundColor(dark ? Color.DKGRAY : Color.LTGRAY);
        dataCard.addView(faviconDivider, new LinearLayout.LayoutParams(-1, dp(1)));
        TextView downloadFavicons = text("Download missing favicons", 16, fg);
        downloadFavicons.setPadding(0, dp(13), 0, dp(13));
        downloadFavicons.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { downloadMissingFavicons(downloadFavicons); }
        });
        dataCard.addView(downloadFavicons);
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
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.addView(root, new android.widget.ScrollView.LayoutParams(-1, -2));
        setContentView(scroll);
    }
}

package com.benfreedomwalker.kermy;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.io.OutputStreamWriter;
import org.json.JSONArray;
import org.json.JSONObject;

public class WebAppActivity extends Activity {
    private WebView web;
    private ProgressBar progress;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        );
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);
        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setDatabaseEnabled(true);
        web.getSettings().setLoadsImagesAutomatically(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (getSharedPreferences("kermy_apps", MODE_PRIVATE).getBoolean("adblock_enabled", false) &&
                    Blocker.isBlocked(WebAppActivity.this, request.getUrl().getHost())) {
                    return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }
        });
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(255,190,40)));
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Color.rgb(255,190,40)));
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        root.addView(progress, new FrameLayout.LayoutParams(-1, dp(3), android.view.Gravity.TOP));
        setContentView(root);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int value) {
                progress.setProgress(value);
                progress.setVisibility(value >= 100 ? View.GONE : View.VISIBLE);
            }
            @Override public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.isEmpty()) setTitle(title);
            }
            @Override public void onReceivedIcon(WebView view, Bitmap icon) {
                if (icon == null) return;
                String url = view.getUrl();
                if (url == null) return;
                try {
                    Bitmap scaled = Bitmap.createScaledBitmap(icon, 96, 96, true);
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    scaled.compress(Bitmap.CompressFormat.PNG, 100, out);
                    String encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
                    getSharedPreferences("kermy_apps", MODE_PRIVATE).edit().putString("favicon_" + url.hashCode(), encoded).apply();
                    saveFaviconToAppFile(url, encoded);
                } catch (Exception ignored) {}
            }
        });
        String url = getIntent().getStringExtra("url");
        if (url != null) web.loadUrl(url);
    }


    private void saveFaviconToAppFile(String pageUrl, String encoded) {
        try {
            File file = new File(getFilesDir(), "webapps.json");
            if (!file.exists()) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            StringBuilder raw = new StringBuilder(); String line;
            while ((line = reader.readLine()) != null) raw.append(line);
            reader.close();
            JSONArray apps = new JSONArray(raw.toString());
            for (int i = 0; i < apps.length(); i++) {
                JSONObject app = apps.optJSONObject(i);
                if (app == null) continue;
                String savedUrl = app.optString("url", "");
                if (savedUrl.equals(pageUrl) || sameSite(savedUrl, pageUrl)) {
                    // A user-selected icon always takes precedence over the website favicon.
                    if (app.optString("customIcon", "").isEmpty() && app.optString("icon", "").isEmpty())
                        app.put("favicon", encoded);
                    break;
                }
            }
            File temp = new File(getFilesDir(), "webapps.json.tmp");
            OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(temp), "UTF-8");
            writer.write(apps.toString(2)); writer.flush(); writer.close();
            if (file.exists()) file.delete();
            temp.renameTo(file);
        } catch (Exception ignored) {}
    }

    private boolean sameSite(String first, String second) {
        try {
            String a = android.net.Uri.parse(first).getHost();
            String b = android.net.Uri.parse(second).getHost();
            return a != null && b != null && a.equalsIgnoreCase(b);
        } catch (Exception e) { return false; }
    }

    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        if (web != null) { web.stopLoading(); web.destroy(); web = null; }
        super.onDestroy();
    }
}

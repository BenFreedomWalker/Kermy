package com.benfreedomwalker.kermy;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;

import android.content.Intent;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.Manifest;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.os.Environment;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.util.Base64;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.webkit.WebChromeClient;
import android.webkit.DownloadListener;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.URLUtil;
import android.webkit.PermissionRequest;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.io.OutputStreamWriter;
import java.net.URLEncoder;
import org.json.JSONArray;
import org.json.JSONObject;

public class WebAppActivity extends Activity {
    private WebView web;
    private FrameLayout webContainer;
    private final java.util.ArrayList<WebView> tabs = new java.util.ArrayList<WebView>();
    private int activeTab = -1;
    private TextView tabsButton;
    private ProgressBar progress;
    private EditText addressBar;
    private LinearLayout toolbar;
    private TextView barToggle;
    private Handler barHandler;
    private Runnable hideBarRunnable;
    private boolean barExpanded = true;
    private PopupWindow drawer;
    private String currentIconBase64 = "";
    private String searchEngine = "Google";
    private boolean webAppMode;
    private static final int REQUEST_DOWNLOAD_PERMISSION = 8201;
    private String pendingDownloadUrl;
    private String pendingDownloadAgent;
    private String pendingDownloadDisposition;
    private String pendingDownloadMime;
    private String pendingBlobData;
    private String pendingBlobName;
    private String pendingBlobMime;
    private long lastWebTouchTime;
    private ValueCallback<Uri[]> pendingFileChooser;
    private static final int REQUEST_FILE_CHOOSER = 8202;
    private static final int REQUEST_SANDBOX_MEDIA = 8210;
    private static final int REQUEST_SANDBOX_LOCATION = 8211;
    private boolean sandboxed, sandboxCamera, sandboxMicrophone, sandboxLocation, sandboxFileUpload, sandboxDownloads;
    private String sandboxProfile;
    private CookieManager activeCookieManager;
    private PermissionRequest pendingWebPermissionRequest;
    private String[] pendingWebPermissionNames;
    private android.webkit.GeolocationPermissions.Callback pendingGeoCallback;
    private String pendingGeoOrigin;
    private String pendingNotificationPermissionCallback;
    private static final int REQUEST_NOTIFICATION_PERMISSION = 8204;

    private void loadSandboxSettingsFromAppList() {
        String launchUrl = getIntent().getStringExtra("url");
        String launchId = getIntent().getStringExtra("sandbox_id");
        if (launchUrl == null) return;
        File file = new File(getFilesDir(), "webapps.json");
        if (!file.exists()) return;
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            StringBuilder raw = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) raw.append(line);
            reader.close();
            JSONArray saved = new JSONArray(raw.toString());
            for (int i = 0; i < saved.length(); i++) {
                JSONObject item = saved.optJSONObject(i);
                if (item == null) continue;
                if (launchId != null && !launchId.isEmpty()) {
                    if (!item.optString("sandboxId", "").equals(launchId)) continue;
                } else if (!item.optString("url", "").equalsIgnoreCase(launchUrl)) continue;
                sandboxed = item.optBoolean("sandboxed", false);
                sandboxCamera = item.optBoolean("sandboxCamera", false);
                sandboxMicrophone = item.optBoolean("sandboxMicrophone", false);
                sandboxLocation = item.optBoolean("sandboxLocation", false);
                sandboxFileUpload = item.optBoolean("sandboxFileUpload", false);
                sandboxDownloads = item.optBoolean("sandboxDownloads", false);
                if (sandboxed) {
                    String id = item.optString("sandboxId", "");
                    if (id.isEmpty()) id = Integer.toHexString(launchUrl.hashCode());
                    sandboxProfile = "kermy_" + id.replaceAll("[^A-Za-z0-9_]", "");
                }
                return;
            }
        } catch (Exception ignored) {}
    }

    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView menuItem(String label) {
        TextView item = new TextView(this);
        item.setText(label);
        item.setTextSize(16);
        item.setTextColor(Color.rgb(35,35,35));
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(20), dp(15), dp(16), dp(15));
        return item;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] { "android.permission.POST_NOTIFICATIONS" }, 8203);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(true);
        boolean darkMode = getSharedPreferences("kermy_apps", MODE_PRIVATE).getBoolean("dark_mode", false);
        int surface = darkMode ? Color.rgb(18,18,18) : Color.WHITE;
        getWindow().setStatusBarColor(surface);
        getWindow().setNavigationBarColor(surface);
        getWindow().getDecorView().setSystemUiVisibility(darkMode ? 0 :
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        searchEngine = getSharedPreferences("kermy_apps", MODE_PRIVATE).getString("search_engine", "Google");
        webAppMode = getIntent().hasExtra("name") && getIntent().hasExtra("url");
        sandboxed = webAppMode && getIntent().getBooleanExtra("sandboxed", false);
        sandboxCamera = getIntent().getBooleanExtra("sandbox_camera", false);
        sandboxMicrophone = getIntent().getBooleanExtra("sandbox_microphone", false);
        sandboxLocation = getIntent().getBooleanExtra("sandbox_location", false);
        sandboxFileUpload = getIntent().getBooleanExtra("sandbox_file_upload", false);
        sandboxDownloads = getIntent().getBooleanExtra("sandbox_downloads", false);
        sandboxProfile = getIntent().getStringExtra("sandbox_profile");
        if (webAppMode) loadSandboxSettingsFromAppList();
        if (sandboxed && (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) || sandboxProfile == null || sandboxProfile.isEmpty())) {
            Toast.makeText(this, "Sandboxing needs a newer Android System WebView. Update WebView and try again.", Toast.LENGTH_LONG).show();
            finish(); return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(surface);
        root.setPadding(0, dp(6), 0, dp(4));
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(View view, android.view.WindowInsets insets) {
                view.setPadding(insets.getSystemWindowInsetLeft(),
                    dp(6) + insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),
                    dp(4) + insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
        barHandler = new Handler();
        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(7), dp(3), dp(5), dp(3));
        toolbar.setBackground(rounded(darkMode ? Color.rgb(38,38,38) : Color.rgb(245,245,245), 14));

        addressBar = new EditText(this);
        addressBar.setSingleLine(true);
        addressBar.setTextSize(15);
        addressBar.setTextColor(darkMode ? Color.WHITE : Color.rgb(25,25,25));
        addressBar.setHintTextColor(darkMode ? Color.LTGRAY : Color.GRAY);
        addressBar.setHint("Search or enter address");
        addressBar.setSelectAllOnFocus(true);
        addressBar.setImeOptions(EditorInfo.IME_ACTION_GO);
        addressBar.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        addressBar.setBackgroundColor(Color.TRANSPARENT);
        addressBar.setPadding(dp(8), dp(7), dp(4), dp(7));
        toolbar.addView(addressBar, new LinearLayout.LayoutParams(0, -2, 1));

        tabsButton = new TextView(this);
        tabsButton.setText("1");
        tabsButton.setTextSize(15);
        tabsButton.setTextColor(darkMode ? Color.WHITE : Color.rgb(55,55,55));
        tabsButton.setGravity(Gravity.CENTER);
        tabsButton.setPadding(dp(9),0,dp(9),0);
        toolbar.addView(tabsButton,new LinearLayout.LayoutParams(-2,dp(42)));
        tabsButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTabs(); }
        });

        {
            TextView menu = new TextView(this);
            menu.setText("⋮");
            menu.setTextSize(27);
            menu.setTextColor(darkMode ? Color.WHITE : Color.rgb(55,55,55));
            menu.setGravity(Gravity.CENTER);
            menu.setPadding(dp(12), 0, dp(9), 0);
            toolbar.addView(menu, new LinearLayout.LayoutParams(-2, dp(42)));
            menu.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showDrawer(); }
            });
        }
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(255,190,40)));
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Color.rgb(255,190,40)));
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(-1, dp(3));
        progressLp.topMargin = dp(3);
        root.addView(progress, progressLp);

        barToggle = new TextView(this);
        barToggle.setText("˄");
        barToggle.setTextSize(23);
        barToggle.setTextColor(darkMode ? Color.LTGRAY : Color.rgb(30,30,30));
        barToggle.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        barToggle.setPadding(0, 0, dp(12), 0);
        barToggle.setBackgroundColor(Color.TRANSPARENT);
        root.addView(barToggle, new LinearLayout.LayoutParams(-1, dp(19)));
        barToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (barExpanded) collapseAddressBar();
                else expandAddressBar();
            }
        });

        hideBarRunnable = new Runnable() {
            @Override public void run() {
                if (addressBar != null && addressBar.hasFocus()) return;
                collapseAddressBar();
            }
        };

        webContainer = new FrameLayout(this);
        LinearLayout.LayoutParams webLp = new LinearLayout.LayoutParams(-1, 0, 1);
        webLp.topMargin = dp(5);
        webLp.bottomMargin = dp(5);
        root.addView(webContainer, webLp);
        setContentView(root);
        root.requestApplyInsets();

        addTab(null);
        // WebView container and first tab are created above.

        if (addressBar != null) addressBar.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView view, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH ||
                    (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    navigateFromAddress(view.getText().toString());
                    scheduleAddressBarHide();
                    return true;
                }
                return false;
            }
        });

        String url = getIntent().getStringExtra("url");
        String query = getIntent().getStringExtra("query");
        if (query != null && !query.trim().isEmpty()) {
            if (addressBar != null) addressBar.setText(query);
            navigateFromAddress(query);
        } else if (url != null && !url.isEmpty()) {
            if (addressBar != null) addressBar.setText(url);
            web.loadUrl(url);
        }
    }


    private WebView createTabView() {
            final WebView target = new WebView(this);
            target.addJavascriptInterface(new PageClipboardBridge(), "KermyPageClipboard");
            if (sandboxed) {
                try {
                    WebViewCompat.setProfile(target, sandboxProfile);
                    activeCookieManager = WebViewCompat.getProfile(target).getCookieManager();
                } catch (Exception e) {
                    Toast.makeText(this, "Could not create isolated WebApp storage: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    finish(); return target;
                }
            } else activeCookieManager = CookieManager.getInstance();
            target.setBackgroundColor(Color.WHITE);
            target.getSettings().setSupportMultipleWindows(true);
            target.getSettings().setJavaScriptEnabled(true);
            if (!sandboxed || sandboxDownloads) target.addJavascriptInterface(new DownloadBridge(), "KermyDownloads");
            target.addJavascriptInterface(new WebNotificationBridge(), "KermyNotifications");
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(target, telegramPushCompatibilityScript(),
                    java.util.Collections.singleton("https://web.telegram.org/*"));
            }
            activeCookieManager.setAcceptCookie(true);
            activeCookieManager.setAcceptThirdPartyCookies(target, true);
            if (sandboxed) {
                target.getSettings().setAllowFileAccess(false);
                target.getSettings().setAllowContentAccess(sandboxFileUpload);
                target.getSettings().setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            }
            target.getSettings().setDomStorageEnabled(true);
            target.getSettings().setDatabaseEnabled(true);
            target.getSettings().setLoadsImagesAutomatically(true);
            target.getSettings().setMediaPlaybackRequiresUserGesture(true);
            target.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View view, android.view.MotionEvent event) {
                    if (event.getAction() == android.view.MotionEvent.ACTION_DOWN)
                        lastWebTouchTime = SystemClock.elapsedRealtime();
                    else if (event.getAction() == android.view.MotionEvent.ACTION_UP && barExpanded)
                        scheduleAddressBarHide();
                    return false;
                }
            });
            target.setDownloadListener(new DownloadListener() {
                @Override public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                                       String mimeType, long contentLength) {
                    enqueueDownload(url, userAgent, contentDisposition, mimeType);
                }
            });
            final float[] longPressPoint = new float[] { 0f, 0f };
            target.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View view, android.view.MotionEvent event) {
                    if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                        longPressPoint[0] = event.getX();
                        longPressPoint[1] = event.getY();
                        lastWebTouchTime = SystemClock.elapsedRealtime();
                    } else if (event.getAction() == android.view.MotionEvent.ACTION_UP && barExpanded) {
                        scheduleAddressBarHide();
                    }
                    return false;
                }
            });
            target.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View view) {
                    final WebView.HitTestResult hit = target.getHitTestResult();
                    if (hit != null && hit.getType() == WebView.HitTestResult.IMAGE_TYPE &&
                        hit.getExtra() != null && !hit.getExtra().trim().isEmpty()) {
                        final String imageUrl = hit.getExtra();
                        new AlertDialog.Builder(WebAppActivity.this)
                            .setItems(new String[] { "Save image" }, new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface dialog, int which) {
                                    enqueueDownload(imageUrl, target.getSettings().getUserAgentString(), null, null);
                                }
                            }).show();
                        return true;
                    }
                    // Resolve the actual DOM anchor at the touch point. HitTestResult is
                    // unreliable for text links in several current Android WebView builds.
                    float density = getResources().getDisplayMetrics().density;
                    final float x = longPressPoint[0] / density;
                    final float y = longPressPoint[1] / density;
                    String script = "(function(){var e=document.elementFromPoint(" + x + "," + y +
                        ");if(!e)return '';var a=e.closest?e.closest('a'):null;" +
                        "if(!a){while(e&&e.tagName!=='A')e=e.parentElement;a=e;}" +
                        "return a?(a.href||''):'';})()";
                    target.evaluateJavascript(script, new android.webkit.ValueCallback<String>() {
                        @Override public void onReceiveValue(String value) {
                            if (value == null || value.length() < 3 || "null".equals(value)) return;
                            try {
                                String href = (String) new org.json.JSONTokener(value).nextValue();
                                if (href != null && !href.trim().isEmpty()) showLinkOptions(target, href);
                            } catch (Exception ignored) { }
                        }
                    });
                    return true;
                }
            });
            target.setWebViewClient(new WebViewClient() {
                @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                    if (getSharedPreferences("kermy_apps", MODE_PRIVATE).getBoolean("adblock_enabled", false) &&
                        Blocker.isBlocked(WebAppActivity.this, request.getUrl().getHost())) {
                        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                    }
                    return super.shouldInterceptRequest(view, request);
                }
                @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
                    super.onPageStarted(view, url, favicon);
                    if (web == target && addressBar != null && !addressBar.hasFocus()) addressBar.setText(url);
                    if (web == target) currentIconBase64 = "";
                }
                @Override public void onPageFinished(WebView view, String url) {
                    super.onPageFinished(view, url);
                    if (web == target && addressBar != null && !addressBar.hasFocus()) addressBar.setText(url);
                    if (web == target) {
                        applyDarkReader();
                        installDownloadHooks();
                        installNotificationBridge(target);
                        String focusScript = "(function(){if(window.__kermyFocusHook)return;window.__kermyFocusHook=true;" +
                            "document.addEventListener('focusin',function(e){window.__kermyLastFocused=e.target;},true);" +
                            "document.addEventListener('focusout',function(e){window.__kermyLastFocused=e.target;},true);})();";
                        if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(focusScript, null);
                        else web.loadUrl("javascript:" + focusScript);
                    }
                    if (web == target) scheduleAddressBarHide();
                }
            });
    
            target.setWebChromeClient(new WebChromeClient() {
                @Override public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, android.os.Message resultMsg) {
                    if (!isUserGesture) return false;
                    final WebView child = createTabView();
                    tabs.add(child);
                    WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                    transport.setWebView(child);
                    resultMsg.sendToTarget();
                    new Handler().post(new Runnable() {
                        @Override public void run() { switchToTab(tabs.indexOf(child)); }
                    });
                    return true;
                }
                @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                        FileChooserParams params) {
                    if (sandboxed && !sandboxFileUpload) {
                        callback.onReceiveValue(null);
                        Toast.makeText(WebAppActivity.this, "File uploads are disabled for this WebApp", Toast.LENGTH_SHORT).show();
                        return true;
                    }
                    if (pendingFileChooser != null) pendingFileChooser.onReceiveValue(null);
                    pendingFileChooser = callback;
                    try {
                        Intent content = new Intent(Intent.ACTION_GET_CONTENT);
                        content.addCategory(Intent.CATEGORY_OPENABLE);
                        content.setType("*/*");
                        String[] accept = params == null ? null : params.getAcceptTypes();
                        if (accept != null && accept.length == 1 && accept[0] != null &&
                            !accept[0].trim().isEmpty() && !accept[0].equals("*/*")) content.setType(accept[0]);
                        content.putExtra(Intent.EXTRA_MIME_TYPES, accept);
                        content.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,
                            params != null && params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
                        Intent chooser = Intent.createChooser(content, "Choose file");
                        startActivityForResult(chooser, REQUEST_FILE_CHOOSER);
                        return true;
                    } catch (Exception e) {
                        pendingFileChooser = null;
                        callback.onReceiveValue(null);
                        Toast.makeText(WebAppActivity.this, "No file picker available", Toast.LENGTH_LONG).show();
                        return false;
                    }
                }
                @Override public void onPermissionRequest(PermissionRequest request) {
                    if (!sandboxed) return;
                    java.util.ArrayList<String> resources = new java.util.ArrayList<String>();
                    java.util.ArrayList<String> androidPermissions = new java.util.ArrayList<String>();
                    for (String resource : request.getResources()) {
                        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource) && sandboxCamera) {
                            resources.add(resource);
                            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) androidPermissions.add(Manifest.permission.CAMERA);
                        } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource) && sandboxMicrophone) {
                            resources.add(resource);
                            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) androidPermissions.add(Manifest.permission.RECORD_AUDIO);
                        }
                    }
                    if (resources.isEmpty()) { request.deny(); return; }
                    if (androidPermissions.isEmpty()) request.grant(resources.toArray(new String[resources.size()]));
                    else if (pendingWebPermissionRequest == null) {
                        pendingWebPermissionRequest = request;
                        pendingWebPermissionNames = resources.toArray(new String[resources.size()]);
                        requestPermissions(androidPermissions.toArray(new String[androidPermissions.size()]), REQUEST_SANDBOX_MEDIA);
                    } else request.deny();
                }
                @Override public void onGeolocationPermissionsShowPrompt(String origin, android.webkit.GeolocationPermissions.Callback callback) {
                    if (!sandboxed || !sandboxLocation) { callback.invoke(origin, false, false); return; }
                    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) callback.invoke(origin, true, false);
                    else if (pendingGeoCallback == null) {
                        pendingGeoCallback = callback; pendingGeoOrigin = origin;
                        requestPermissions(new String[] { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }, REQUEST_SANDBOX_LOCATION);
                    } else callback.invoke(origin, false, false);
                }
                @Override public void onProgressChanged(WebView view, int value) {
                    if (web == target) { progress.setProgress(value); progress.setVisibility(value >= 100 ? View.GONE : View.VISIBLE); }
                }
                @Override public void onReceivedTitle(WebView view, String title) {
                    if (web == target && title != null && !title.isEmpty()) setTitle(title);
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
                        if (web == target) currentIconBase64 = encoded;
                        getSharedPreferences("kermy_apps", MODE_PRIVATE).edit().putString("favicon_" + url.hashCode(), encoded).apply();
                        saveFaviconToAppFile(url, encoded);
                    } catch (Exception ignored) {}
                }
            });
    
            return target;
        }
    
    
    private void addTab(String url) {
        WebView view = createTabView();
        tabs.add(view);
        switchToTab(tabs.size()-1);
        if (url != null && !url.isEmpty()) view.loadUrl(url);
    }

    private void switchToTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        activeTab = index;
        web = tabs.get(index);
        webContainer.removeAllViews();
        webContainer.addView(web, new FrameLayout.LayoutParams(-1,-1));
        if (addressBar != null && !addressBar.hasFocus()) addressBar.setText(web.getUrl() == null ? "" : web.getUrl());
        if (tabsButton != null) tabsButton.setText(String.valueOf(tabs.size()));
    }

    private void showLinkOptions(final WebView target, final String linkUrl) {
        new AlertDialog.Builder(WebAppActivity.this)
            .setItems(new String[] { "Open link in new tab", "Open link here" },
                new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface dialog, int which) {
                        if (which == 0) addTab(linkUrl);
                        else target.loadUrl(linkUrl);
                    }
                }).show();
    }

    private void closeTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        WebView removed = tabs.remove(index);
        removed.stopLoading();
        removed.destroy();
        if (tabs.isEmpty()) {
            addTab("about:blank");
            return;
        }
        int next = index == activeTab ? Math.max(0,index-1) : (index < activeTab ? activeTab-1 : activeTab);
        switchToTab(next);
    }

    private void showTabs() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12),dp(10),dp(12),dp(10));
        TextView add = menuItem("＋  New tab");
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addTab("about:blank"); }
        });
        panel.addView(add);
        for (int i=0;i<tabs.size();i++) {
            final int index=i;
            String label=tabs.get(i).getTitle();
            if(label==null || label.trim().isEmpty()) label=tabs.get(i).getUrl();
            if(label==null || label.trim().isEmpty()) label="New tab";
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView item = menuItem((i==activeTab ? "●  " : "   ")+label);
            item.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { switchToTab(index); }
            });
            TextView close = menuItem("×");
            close.setGravity(Gravity.CENTER);
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { closeTab(index); }
            });
            row.addView(item);
            row.addView(close,new LinearLayout.LayoutParams(dp(42),-2));
            panel.addView(row);
        }
        PopupWindow popup=new PopupWindow(panel,dp(300),-2,true);
        popup.setBackgroundDrawable(rounded(Color.WHITE,12));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(14));
        popup.showAtLocation(getWindow().getDecorView(),Gravity.TOP|Gravity.RIGHT,dp(8),dp(70));
    }

    private String sanitizeFilename(String filename) {
        return filename.replace('/', '_').replace('\\', '_').replace(':', '_')
            .replace('*', '_').replace('?', '_').replace('\"', '_')
            .replace('<', '_').replace('>', '_').replace('|', '_').trim();
    }

    private void saveStreamToDownloads(InputStream input, String filename, String mimeType) throws Exception {
        String cleanName = filename == null ? "download" : sanitizeFilename(filename);
        if (cleanName.isEmpty()) cleanName = "download";
        String type = mimeType == null || mimeType.isEmpty() ? "application/octet-stream" : mimeType;
        try {
            OutputStream output;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, cleanName);
                values.put(MediaStore.Downloads.MIME_TYPE, type);
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                values.put(MediaStore.Downloads.IS_PENDING, 1);
                Uri item = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (item == null) throw new Exception("Couldn't create download file");
                output = getContentResolver().openOutputStream(item);
                if (output == null) throw new Exception("Couldn't open download file");
                copyStream(input, output);
                ContentValues ready = new ContentValues();
                ready.put(MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(item, ready, null, null);
            } else {
                File directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!directory.exists() && !directory.mkdirs()) throw new Exception("Couldn't create Downloads folder");
                output = new FileOutputStream(new File(directory, cleanName));
                copyStream(input, output);
            }
            final String savedName = cleanName;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    Toast.makeText(WebAppActivity.this, "Saved to Downloads: " + savedName, Toast.LENGTH_LONG).show();
                    showDownloadNotification(savedName);
                }
            });
        } finally {
            try { input.close(); } catch (Exception ignored) {}
        }
    }

    private void copyStream(InputStream input, OutputStream output) throws Exception {
        try {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
        } finally {
            try { output.close(); } catch (Exception ignored) {}
        }
    }

    private void installDownloadHooks() {
        String script = "(function(){if(window.__kermyDownloadHooks)return;window.__kermyDownloadHooks=true;" +
            "document.addEventListener('click',function(event){" +
            "var node=event.target;var a=node&&node.closest?node.closest('a'):null;if(!a)return;" +
            "var href=a.href||a.getAttribute('href')||'';if(!/^(blob:|data:)/i.test(href))return;" +
            "event.preventDefault();event.stopPropagation();if(event.stopImmediatePropagation)event.stopImmediatePropagation();" +
            "function fileName(u,cd){var m=cd&&cd.match(/filename\\*=UTF-8''([^;]+)/i);if(m){try{return decodeURIComponent(m[1]);}catch(e){}}m=cd&&cd.match(/filename=[\\\"']?([^\\\"';]+)/i);if(m)return m[1];try{var p=new URL(u).pathname.split('/').pop();return p?decodeURIComponent(p.split('?')[0]):'download';}catch(e){return 'download';}}" +
            "var name=a.getAttribute('download');if(!name){var image=node&&node.closest?node.closest('img'):null;name=image&&image.src?fileName(image.src,'') : fileName(href,'');}" +
            "if(/^data:/i.test(href)){window.KermyDownloads.saveDataUrl(href,name,'');return;}" +
            "fetch(href).then(function(response){if(!response.ok)throw new Error('Fetch failed');var cd=response.headers.get('Content-Disposition')||'';return response.blob().then(function(blob){return {blob:blob,name:fileName(href,cd)};});})" +
            ".then(function(result){var reader=new FileReader();reader.onloadend=function(){window.KermyDownloads.saveDataUrl(reader.result,result.name||name,result.blob.type||'application/octet-stream');};reader.readAsDataURL(result.blob);})" +
            ".catch(function(){window.KermyDownloads.failed('Could not prepare this download');});" +
            "},true);})();";
        if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(script, null);
        else web.loadUrl("javascript:" + script);
    }

    private String telegramPushCompatibilityScript() {
        return "(function(){try{" +
            "if(location.origin!=='https://web.telegram.org'||window.__kermyTelegramPushShim)return;" +
            "window.__kermyTelegramPushShim=true;" +
            "var callbacks={},nativeApi=window.KermyNotifications;" +
            "window.__kermyNotificationCallbacks=callbacks;" +
            "function NativeNotification(title,options){options=options||{};if(nativeApi)nativeApi.show(String(title||''),String(options.body||''),String(options.tag||''));}" +
            "NativeNotification.permission=nativeApi?nativeApi.permission():'denied';" +
            "NativeNotification.requestPermission=function(callback){return new Promise(function(resolve){" +
            "var id=String(Date.now())+String(Math.random());callbacks[id]=function(value){NativeNotification.permission=value;" +
            "if(typeof callback==='function')callback(value);resolve(value);};" +
            "if(nativeApi)nativeApi.requestPermission(id);else callbacks[id]('denied');});};" +
            "NativeNotification.prototype.close=function(){};" +
            "try{Object.defineProperty(window,'Notification',{value:NativeNotification,writable:true,configurable:true});}catch(e){window.Notification=NativeNotification;}" +
            "if(!('PushManager' in window))window.PushManager=function(){};" +
            "function makeSubscription(){return new Promise(function(resolve,reject){" +
            "var raw=nativeApi?nativeApi.pushSubscription():'';if(!raw){reject(new Error('UnifiedPush endpoint is not registered'));return;}" +
            "var data;try{data=JSON.parse(raw);}catch(e){reject(e);return;}" +
            "if(!data.endpoint||!data.keys||!data.keys.p256dh||!data.keys.auth){reject(new Error('Invalid UnifiedPush endpoint'));return;}" +
            "var sub={endpoint:data.endpoint,expirationTime:null,options:{applicationServerKey:null,userVisibleOnly:true}," +
            "toJSON:function(){return {endpoint:data.endpoint,expirationTime:null,keys:data.keys};}," +
            "getKey:function(name){var value=data.keys[name==='p256dh'?'p256dh':'auth'];var bin=atob(value.replace(/-/g,'+').replace(/_/g,'/'));var out=new Uint8Array(bin.length);for(var i=0;i<bin.length;i++)out[i]=bin.charCodeAt(i);return out.buffer;}," +
            "unsubscribe:function(){return Promise.resolve(true);}};resolve(sub);});}" +
            "var registration={scope:'https://web.telegram.org/',active:{state:'activated',scriptURL:'https://web.telegram.org/sw.js'}," +
            "pushManager:{getSubscription:makeSubscription,subscribe:makeSubscription}};" +
            "var sw={ready:Promise.resolve(registration),register:function(){return Promise.resolve(registration);}," +
            "getRegistration:function(){return Promise.resolve(registration);},getRegistrations:function(){return Promise.resolve([registration]);}," +
            "controller:null,addEventListener:function(){},removeEventListener:function(){}};" +
            "try{Object.defineProperty(navigator,'serviceWorker',{value:sw,writable:false,configurable:true});}catch(e){navigator.serviceWorker=sw;}" +
            "}catch(e){}})();";
    }

    private void installNotificationBridge(WebView target) {
        String script = "(function(){try{if(window.__kermyNotificationBridge)return;" +
            "window.__kermyNotificationBridge=true;" +
            "var callbacks={};window.__kermyNotificationCallbacks=callbacks;" +
            "function NativeNotification(title,options){options=options||{};" +
            "if(window.KermyNotifications)window.KermyNotifications.show(String(title||''),String(options.body||''),String(options.tag||''));}" +
            "NativeNotification.permission=window.KermyNotifications?window.KermyNotifications.permission():'denied';" +
            "NativeNotification.requestPermission=function(callback){return new Promise(function(resolve){" +
            "var id=String(Date.now())+String(Math.random());callbacks[id]=function(value){NativeNotification.permission=value;" +
            "if(typeof callback==='function')callback(value);resolve(value);};" +
            "if(window.KermyNotifications)window.KermyNotifications.requestPermission(id);" +
            "else callbacks[id]('denied');});};" +
            "NativeNotification.prototype.close=function(){};" +
            "try{Object.defineProperty(window,'Notification',{value:NativeNotification,writable:true,configurable:true});}" +
            "catch(e){window.Notification=NativeNotification;}" +
            "}catch(e){}})();";
        if (Build.VERSION.SDK_INT >= 19) target.evaluateJavascript(script, null);
        else target.loadUrl("javascript:" + script);
    }

    private boolean notificationsAllowed() {
        NotificationManager manager = (NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        return Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void finishNotificationPermissionRequest(boolean granted) {
        final String callback = pendingNotificationPermissionCallback;
        pendingNotificationPermissionCallback = null;
        if (callback == null || web == null) return;
        String value = granted ? "granted" : "denied";
        String script = "(function(){var c=window.__kermyNotificationCallbacks&&window.__kermyNotificationCallbacks[" +
            JSONObject.quote(callback) + "];if(c){delete window.__kermyNotificationCallbacks[" +
            JSONObject.quote(callback) + "];c(" + JSONObject.quote(value) + ");}})();";
        if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(script, null);
        else web.loadUrl("javascript:" + script);
    }

    private final class WebNotificationBridge {
        @JavascriptInterface public String permission() {
            return notificationsAllowed() ? "granted" : "denied";
        }

        @JavascriptInterface public String pushSubscription() {
            android.content.SharedPreferences push = getSharedPreferences("kermy_push", MODE_PRIVATE);
            String endpoint = push.getString("endpoint", "");
            String publicKey = push.getString("public_key", "");
            String auth = push.getString("auth_secret", "");
            if (endpoint.isEmpty() || publicKey.isEmpty() || auth.isEmpty()) return "";
            try {
                JSONObject result = new JSONObject();
                result.put("endpoint", endpoint);
                JSONObject keys = new JSONObject();
                keys.put("p256dh", publicKey);
                keys.put("auth", auth);
                result.put("keys", keys);
                return result.toString();
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface public void requestPermission(final String callback) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (notificationsAllowed()) {
                        finishNotificationPermissionFor(callback, true);
                    } else if (Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        pendingNotificationPermissionCallback = callback;
                        requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS },
                            REQUEST_NOTIFICATION_PERMISSION);
                    } else {
                        finishNotificationPermissionFor(callback, false);
                        Toast.makeText(WebAppActivity.this,
                            "Enable notifications for Kermy in Android settings", Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        @JavascriptInterface public void show(final String title, final String body, final String tag) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (!notificationsAllowed()) return;
                    NotificationManager manager = (NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
                    if (manager == null) return;
                    final String channel = "web_notifications";
                    if (Build.VERSION.SDK_INT >= 26) {
                        NotificationChannel notificationChannel = new NotificationChannel(
                            channel, "Website notifications", NotificationManager.IMPORTANCE_DEFAULT);
                        manager.createNotificationChannel(notificationChannel);
                    }
                    Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                        ? new Notification.Builder(WebAppActivity.this, channel)
                        : new Notification.Builder(WebAppActivity.this);
                    String safeTitle = title == null || title.trim().isEmpty() ? "Website notification" : title;
                    String safeBody = body == null ? "" : body;
                    builder.setSmallIcon(android.R.drawable.stat_notify_chat)
                        .setContentTitle(safeTitle).setContentText(safeBody)
                        .setStyle(new Notification.BigTextStyle().bigText(safeBody))
                        .setAutoCancel(true);
                    int id = tag == null || tag.isEmpty() ? (int)(System.currentTimeMillis() & 0x7fffffff) : tag.hashCode();
                    manager.notify(id, builder.build());
                }
            });
        }
    }

    private void finishNotificationPermissionFor(final String callback, final boolean granted) {
        if (callback == null || web == null) return;
        String value = granted ? "granted" : "denied";
        String script = "(function(){var c=window.__kermyNotificationCallbacks&&window.__kermyNotificationCallbacks[" +
            JSONObject.quote(callback) + "];if(c){delete window.__kermyNotificationCallbacks[" +
            JSONObject.quote(callback) + "];c(" + JSONObject.quote(value) + ");}})();";
        if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(script, null);
        else web.loadUrl("javascript:" + script);
    }

    private final class DownloadBridge {
        @JavascriptInterface public void saveDataUrl(String dataUrl, String filename, String mimeType) {
            if (SystemClock.elapsedRealtime() - lastWebTouchTime > 30000) {
                failed("Tap the website's download button first");
                return;
            }
            if (dataUrl == null || dataUrl.length() < 10) return;
            final String safeName = filename == null || filename.trim().isEmpty() ? "download" : filename;
            final String safeMime = mimeType == null ? "" : mimeType;
            if (Build.VERSION.SDK_INT <= 28 &&
                checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                pendingBlobData = dataUrl;
                pendingBlobName = safeName;
                pendingBlobMime = safeMime;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        requestPermissions(new String[] { Manifest.permission.WRITE_EXTERNAL_STORAGE }, REQUEST_DOWNLOAD_PERMISSION);
                    }
                });
                return;
            }
            saveDataUrlNow(dataUrl, safeName, safeMime);
        }

        @JavascriptInterface public void failed(final String message) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    Toast.makeText(WebAppActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    private void saveDataUrlNow(String dataUrl, String filename, String mimeType) {
        try {
            int comma = dataUrl.indexOf(',');
            if (comma < 0) throw new Exception("Invalid download data");
            String header = dataUrl.substring(0, comma);
            String payload = dataUrl.substring(comma + 1);
            String type = mimeType;
            if (type == null || type.isEmpty()) {
                int start = header.indexOf(':');
                int end = header.indexOf(';');
                if (start >= 0 && end > start) type = header.substring(start + 1, end);
            }
            if (type == null || type.isEmpty()) type = "application/octet-stream";
            byte[] bytes = Base64.decode(payload, Base64.DEFAULT);
            String cleanName = sanitizeFilename(filename);
            if (cleanName.isEmpty()) cleanName = "download";
            if (!cleanName.contains(".") && type.startsWith("image/")) {
                String extension = type.substring(6).replace("jpeg", "jpg");
                if (extension.matches("[a-zA-Z0-9]+")) cleanName += "." + extension;
            }
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, cleanName);
                values.put(MediaStore.Downloads.MIME_TYPE, type);
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                values.put(MediaStore.Downloads.IS_PENDING, 1);
                ContentResolver resolver = getContentResolver();
                Uri item = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (item == null) throw new Exception("Couldn't create download file");
                OutputStream output = resolver.openOutputStream(item);
                if (output == null) throw new Exception("Couldn't open download file");
                output.write(bytes); output.flush(); output.close();
                ContentValues ready = new ContentValues();
                ready.put(MediaStore.Downloads.IS_PENDING, 0);
                resolver.update(item, ready, null, null);
            } else {
                File directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!directory.exists() && !directory.mkdirs()) throw new Exception("Couldn't create Downloads folder");
                File outputFile = new File(directory, cleanName);
                FileOutputStream output = new FileOutputStream(outputFile);
                output.write(bytes); output.flush(); output.close();
            }
            final String savedName = cleanName;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    Toast.makeText(WebAppActivity.this, "Saved to Downloads: " + savedName, Toast.LENGTH_LONG).show();
                    showDownloadNotification(savedName);
                }
            });
        } catch (Exception e) {
            final String failure = e.getMessage();
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    Toast.makeText(WebAppActivity.this, "Download failed: " + failure, Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    private void enqueueDownload(String url, String userAgent, String contentDisposition, String mimeType) {
        if (sandboxed && !sandboxDownloads) {
            Toast.makeText(this, "Downloads are disabled for this WebApp", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT <= 28 &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingDownloadUrl = url;
            pendingDownloadAgent = userAgent;
            pendingDownloadDisposition = contentDisposition;
            pendingDownloadMime = mimeType;
            requestPermissions(new String[] { Manifest.permission.WRITE_EXTERNAL_STORAGE }, REQUEST_DOWNLOAD_PERMISSION);
            return;
        }
        try {
            Uri uri = Uri.parse(url);
            String scheme = uri.getScheme();
            if (scheme == null) throw new Exception("Invalid download address");
            if (scheme.equalsIgnoreCase("blob")) {
                String script = "fetch(" + JSONObject.quote(url) + ").then(function(r){if(!r.ok)throw new Error();return r.blob();})" +
                    ".then(function(b){var f=new FileReader();f.onloadend=function(){window.KermyDownloads.saveDataUrl(f.result,'download',b.type||'application/octet-stream');};f.readAsDataURL(b);})" +
                    ".catch(function(){window.KermyDownloads.failed('Could not download this blob');});";
                if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(script, null);
                else web.loadUrl("javascript:" + script);
                return;
            }
            if (scheme.equalsIgnoreCase("data")) {
                saveDataUrlNow(url, "download", mimeType);
                return;
            }
            if (scheme.equalsIgnoreCase("content")) {
                String name = URLUtil.guessFileName(url, contentDisposition, mimeType);
                InputStream input = getContentResolver().openInputStream(uri);
                if (input == null) throw new Exception("Cannot read this file");
                saveStreamToDownloads(input, name, mimeType);
                return;
            }
            if (scheme.equalsIgnoreCase("file")) {
                File source = new File(uri.getPath());
                if (!source.isFile()) throw new Exception("File not found");
                InputStream input = new FileInputStream(source);
                saveStreamToDownloads(input, source.getName(), mimeType);
                return;
            }
            if (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https")) {
                Toast.makeText(this, "This download protocol isn't supported", Toast.LENGTH_LONG).show();
                return;
            }
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new Exception("Download service unavailable");
            String filename = URLUtil.guessFileName(url, contentDisposition, mimeType);
            if (filename == null || filename.trim().isEmpty()) filename = "download";
            DownloadManager.Request request = new DownloadManager.Request(uri);
            request.setTitle(filename);
            request.setDescription("Downloading with Kermy");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename);
            if (mimeType != null && !mimeType.trim().isEmpty()) request.setMimeType(mimeType);
            if (userAgent != null && !userAgent.isEmpty()) request.addRequestHeader("User-Agent", userAgent);
            String cookie = activeCookieManager == null ? null : activeCookieManager.getCookie(url);
            if (cookie != null && !cookie.isEmpty()) request.addRequestHeader("Cookie", cookie);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(true);
            manager.enqueue(request);
            Toast.makeText(this, "Downloading to Downloads: " + filename, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't start download: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_FILE_CHOOSER) return;
        if (pendingFileChooser == null) return;
        Uri[] results = null;
        if (resultCode == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                android.content.ClipData clip = data.getClipData();
                results = new Uri[clip.getItemCount()];
                for (int i = 0; i < clip.getItemCount(); i++) results[i] = clip.getItemAt(i).getUri();
            } else if (data.getData() != null) results = new Uri[] { data.getData() };
        }
        pendingFileChooser.onReceiveValue(results);
        pendingFileChooser = null;
    }

    private void showDownloadNotification(String filename) {
        try {
            NotificationManager manager = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            if (manager == null) return;
            String channelId = "kermy_downloads";
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel = new NotificationChannel(channelId, "Downloads", NotificationManager.IMPORTANCE_DEFAULT);
                channel.setDescription("Completed downloads from Kermy");
                manager.createNotificationChannel(channel);
            }




            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, channelId) : new Notification.Builder(this);
            builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Download complete")
                .setContentText(filename)
                .setAutoCancel(true);
            manager.notify((int)(System.currentTimeMillis() & 0x7fffffff), builder.build());
        } catch (Exception ignored) {}
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 8203) return;
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION) {
            finishNotificationPermissionRequest(grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED);
            return;
        }
        if (requestCode == REQUEST_DOWNLOAD_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (pendingBlobData != null) {
                    String data = pendingBlobData, name = pendingBlobName, mime = pendingBlobMime;
                    pendingBlobData = null; pendingBlobName = null; pendingBlobMime = null;
                    saveDataUrlNow(data, name, mime);
                } else if (pendingDownloadUrl != null) {
                    String url = pendingDownloadUrl;
                    String agent = pendingDownloadAgent;
                    String disposition = pendingDownloadDisposition;
                    String mime = pendingDownloadMime;
                    pendingDownloadUrl = null;
                    enqueueDownload(url, agent, disposition, mime);
                }
            } else {
                pendingBlobData = null; pendingBlobName = null; pendingBlobMime = null;
                Toast.makeText(this, "Storage permission is needed to save downloads", Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQUEST_SANDBOX_MEDIA && pendingWebPermissionRequest != null) {
            boolean allowed = grantResults.length > 0;
            for (int result : grantResults) if (result != PackageManager.PERMISSION_GRANTED) allowed = false;
            PermissionRequest request = pendingWebPermissionRequest;
            String[] resources = pendingWebPermissionNames;
            pendingWebPermissionRequest = null; pendingWebPermissionNames = null;
            if (allowed) request.grant(resources); else request.deny();
        } else if (requestCode == REQUEST_SANDBOX_LOCATION && pendingGeoCallback != null) {
            boolean allowed = false;
            for (int i = 0; i < permissions.length; i++) if ((Manifest.permission.ACCESS_FINE_LOCATION.equals(permissions[i]) || Manifest.permission.ACCESS_COARSE_LOCATION.equals(permissions[i])) && grantResults[i] == PackageManager.PERMISSION_GRANTED) allowed = true;
            pendingGeoCallback.invoke(pendingGeoOrigin, allowed, false);
            pendingGeoCallback = null; pendingGeoOrigin = null;
        }
    }

    private void scheduleAddressBarHide() {
        if (barHandler == null || hideBarRunnable == null || !barExpanded) return;
        barHandler.removeCallbacks(hideBarRunnable);
        barHandler.postDelayed(hideBarRunnable, 2800);
    }

    private void expandAddressBar() {
        if (barHandler != null && hideBarRunnable != null) barHandler.removeCallbacks(hideBarRunnable);
        barExpanded = true;
        toolbar.setVisibility(View.VISIBLE);
        progress.setVisibility(progress.getProgress() >= 100 ? View.GONE : View.VISIBLE);
        barToggle.setText("˄");
        toolbar.setTranslationY(-toolbar.getHeight());
        toolbar.setAlpha(0f);
        toolbar.animate().translationY(0).alpha(1f).setDuration(180).start();
        if (progress.getProgress() >= 100) progress.setVisibility(View.GONE);
        scheduleAddressBarHide();
    }

    private void collapseAddressBar() {
        if (!barExpanded) return;
        if (barHandler != null && hideBarRunnable != null) barHandler.removeCallbacks(hideBarRunnable);
        barExpanded = false;
        toolbar.animate().translationY(-toolbar.getHeight()).alpha(0f).setDuration(180)
            .withEndAction(new Runnable() {
                @Override public void run() {
                    toolbar.setVisibility(View.GONE);
                    toolbar.setTranslationY(0);
                    toolbar.setAlpha(1f);
                }
            }).start();
        progress.setVisibility(View.GONE);
        barToggle.setText("˅");
    }

    private void navigateFromAddress(String input) {
        String value = input == null ? "" : input.trim();
        if (value.isEmpty()) return;
        if (addressBar != null) {
            ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(addressBar.getWindowToken(), 0);
            addressBar.clearFocus();
        }
        String destination;
        if (value.matches("(?i)^https?://.*")) {
            destination = value;
        } else if (value.matches("(?i)^[a-z0-9.-]+\\.[a-z]{2,}([/:?#].*)?$") || value.startsWith("localhost")) {
            destination = "https://" + value;
        } else {
            try {
                String query = URLEncoder.encode(value, "UTF-8");
                destination = searchEngine.equals("DuckDuckGo")
                    ? "https://duckduckgo.com/?q=" + query
                    : "https://www.google.com/search?q=" + query;
            } catch (Exception e) { return; }
        }
        web.loadUrl(destination);
    }

    private class PageClipboardBridge {
        @JavascriptInterface
        public void copyPage(String text) {
            final String value = text == null ? "" : text;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    android.content.ClipboardManager clipboard =
                        (android.content.ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("Web page", value));
                        Toast.makeText(WebAppActivity.this, "Page copied", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
    }

    private void copyWholePage() {
        if (web == null) return;
        // The bridge is registered when the WebView is created, before page scripts run.
        // Read rendered page text directly; no text selection is required.
        String script = "(function(){var root=document.body||document.documentElement;" +
            "var text=root?(root.innerText||root.textContent||''):'';" +
            "if(window.KermyPageClipboard)window.KermyPageClipboard.copyPage(text);" +
            "else if(window.console)console.log('Kermy: clipboard bridge unavailable');})()";
        if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(script, null);
        else web.loadUrl("javascript:" + script);
    }

    private void pasteClipboard() {
        if (web == null) return;
        android.content.ClipboardManager clipboard =
            (android.content.ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip() || clipboard.getPrimaryClip() == null ||
            clipboard.getPrimaryClip().getItemCount() == 0) {
            Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        CharSequence copied = clipboard.getPrimaryClip().getItemAt(0).coerceToText(this);
        final String value = copied == null ? "" : copied.toString();
        String script = "(function(t){var e=document.activeElement;" +
            "if(!e||e===document.body||e===document.documentElement)e=window.__kermyLastFocused||e;" +
            "if(e&&(e.tagName==='INPUT'||e.tagName==='TEXTAREA')){" +
            "var s=e.selectionStart==null?e.value.length:e.selectionStart;" +
            "var z=e.selectionEnd==null?s:e.selectionEnd;" +
            "if(e.setRangeText)e.setRangeText(t,s,z,'end');" +
            "else{e.value=e.value.slice(0,s)+t+e.value.slice(z);}" +
            "e.dispatchEvent(new Event('input',{bubbles:true}));" +
            "}else if(e&&e.isContentEditable){" +
            "document.execCommand('insertText',false,t);" +
            "}else{document.execCommand('insertText',false,t);}" +
            "})( " + JSONObject.quote(value) + " )";
        if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(script, null);
        else web.loadUrl("javascript:" + script);
        Toast.makeText(this, "Clipboard pasted", Toast.LENGTH_SHORT).show();
    }

    private void showDrawer() {
        if (drawer != null && drawer.isShowing()) { drawer.dismiss(); return; }
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Color.WHITE);
        panel.setElevation(dp(12));

        TextView heading = menuItem("Kermy browser");
        heading.setTextSize(19);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        panel.addView(heading);
        View line = new View(this);
        line.setBackgroundColor(Color.rgb(230,230,230));
        panel.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));

        TextView install = menuItem("＋  Install current website as WebApp");
        install.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (drawer != null) drawer.dismiss(); installCurrentWebsite(); }
        });
        panel.addView(install);

        TextView darkReader = menuItem("Dark Reader: " +
            (getSharedPreferences("kermy_apps", MODE_PRIVATE).getBoolean("dark_reader", false) ? "On" : "Off"));
        darkReader.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean enabled = !getSharedPreferences("kermy_apps", MODE_PRIVATE).getBoolean("dark_reader", false);
                getSharedPreferences("kermy_apps", MODE_PRIVATE).edit().putBoolean("dark_reader", enabled).apply();
                darkReader.setText("Dark Reader: " + (enabled ? "On" : "Off"));
                applyDarkReader();
            }
        });
        panel.addView(darkReader);

        TextView reload = menuItem("↻  Reload page");
        reload.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (drawer != null) drawer.dismiss(); web.reload(); }
        });
        panel.addView(reload);

        TextView copyPage = menuItem("Copy whole page");
        copyPage.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (drawer != null) drawer.dismiss();
                copyWholePage();
            }
        });
        panel.addView(copyPage);

        TextView paste = menuItem("Paste clipboard");
        paste.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (drawer != null) drawer.dismiss();
                pasteClipboard();
            }
        });
        panel.addView(paste);

        TextView engine = menuItem("Search engine: " + searchEngine);
        engine.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                searchEngine = searchEngine.equals("Google") ? "DuckDuckGo" : "Google";
                getSharedPreferences("kermy_apps", MODE_PRIVATE).edit().putString("search_engine", searchEngine).apply();
                engine.setText("Search engine: " + searchEngine);
            }
        });
        panel.addView(engine);

        TextView external = menuItem("Open in external browser");
        external.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (drawer != null) drawer.dismiss();
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(web.getUrl()));
                    startActivity(intent);
                } catch (Exception e) { Toast.makeText(WebAppActivity.this, "No browser found", Toast.LENGTH_SHORT).show(); }
            }
        });
        panel.addView(external);

        TextView home = menuItem("Home — WebApps");
        home.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (drawer != null) drawer.dismiss();
                finish();
            }
        });
        panel.addView(home);

        drawer = new PopupWindow(panel, dp(290), -1, true);
        drawer.setBackgroundDrawable(rounded(Color.WHITE, 0));
        drawer.setOutsideTouchable(true);
        drawer.setElevation(dp(16));
        drawer.showAtLocation(getWindow().getDecorView(), Gravity.RIGHT | Gravity.TOP, 0, 0);
    }

    private void applyDarkReader() {
        if (web == null) return;
        boolean enabled = getSharedPreferences("kermy_apps", MODE_PRIVATE).getBoolean("dark_reader", false);
        String css = enabled
            ? "html{background:#181818!important;filter:invert(1) hue-rotate(180deg)!important}img,video,canvas,picture,svg{filter:invert(1) hue-rotate(180deg)!important}"
            : "html{filter:none!important;background:initial!important}img,video,canvas,picture,svg{filter:none!important}";
        String script = "(function(){var id='kermy-dark-reader';var old=document.getElementById(id);if(old)old.remove();var s=document.createElement('style');s.id=id;s.textContent=" +
            JSONObject.quote(css) + ";(document.head||document.documentElement).appendChild(s);})();";
        if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(script, null);
        else web.loadUrl("javascript:" + script);
    }



    @Override protected void onPause() {
        super.onPause();
        if (activeCookieManager != null) activeCookieManager.flush();
    }

    private void installCurrentWebsite() {
        String url = web.getUrl();
        if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) {
            Toast.makeText(this, "Open a website first", Toast.LENGTH_SHORT).show();
            return;
        }
        String title = web.getTitle();
        if (title == null || title.trim().isEmpty()) title = Uri.parse(url).getHost();
        try {
            File file = new File(getFilesDir(), "webapps.json");
            JSONArray apps = new JSONArray();
            if (file.exists()) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
                StringBuilder raw = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) raw.append(line);
                reader.close();
                apps = new JSONArray(raw.toString());
            }
            JSONObject target = null;
            for (int i = 0; i < apps.length(); i++) {
                JSONObject app = apps.optJSONObject(i);
                if (app != null && app.optString("url", "").equals(url)) { target = app; break; }
            }
            boolean added = target == null;
            if (target == null) target = new JSONObject();
            target.put("name", title);
            target.put("url", url);
            if (!currentIconBase64.isEmpty() && target.optString("customIcon", "").isEmpty()) {
                target.put("favicon", currentIconBase64);
            }
            if (added) apps.put(target);

            File temp = new File(getFilesDir(), "webapps.json.tmp");
            OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(temp), "UTF-8");
            writer.write(apps.toString(2));
            writer.flush();
            writer.close();
            if (file.exists()) file.delete();
            if (!temp.renameTo(file)) throw new Exception("Could not save WebApp");

            Toast.makeText(this, added ? "Website installed as a WebApp" : "WebApp updated", Toast.LENGTH_LONG).show();
            fetchHighResolutionFavicon(url);
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't install website: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void fetchHighResolutionFavicon(final String pageUrl) {
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap bitmap = FaviconFetcher.fetch(pageUrl);
                if (bitmap == null) return;
                try {
                    File directory = new File(getFilesDir(), "icons");
                    if (!directory.exists()) directory.mkdirs();
                    String filename = "browser_" + System.currentTimeMillis() + ".png";
                    FileOutputStream iconOut = new FileOutputStream(new File(directory, filename));
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, iconOut);
                    iconOut.flush(); iconOut.close();
                    File file = new File(getFilesDir(), "webapps.json");
                    if (!file.exists()) return;
                    BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
                    StringBuilder raw = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) raw.append(line);
                    reader.close();
                    JSONArray apps = new JSONArray(raw.toString());
                    for (int i = 0; i < apps.length(); i++) {
                        JSONObject item = apps.optJSONObject(i);
                        if (item != null && item.optString("url", "").equals(pageUrl) &&
                            item.optString("customIcon", "").isEmpty()) {
                            item.put("websiteIcon", "icons/" + filename);
                            File temp = new File(getFilesDir(), "webapps.json.tmp");
                            OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(temp), "UTF-8");
                            writer.write(apps.toString(2)); writer.flush(); writer.close();
                            if (file.exists()) file.delete();
                            temp.renameTo(file);
                            break;
                        }
                    }
                } catch (Exception ignored) {}
            }
        }, "Kermy-Browser-Favicon").start();
    }

    private void saveFaviconToAppFile(String pageUrl, String encoded) {
        try {
            File file = new File(getFilesDir(), "webapps.json");
            if (!file.exists()) return;
            BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            StringBuilder raw = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) raw.append(line);
            reader.close();
            JSONArray apps = new JSONArray(raw.toString());
            for (int i = 0; i < apps.length(); i++) {
                JSONObject app = apps.optJSONObject(i);
                if (app == null) continue;
                String savedUrl = app.optString("url", "");
                if (savedUrl.equals(pageUrl) || sameSite(savedUrl, pageUrl)) {
                    if (app.optString("customIcon", "").isEmpty() && app.optString("icon", "").isEmpty())
                        app.put("favicon", encoded);
                    break;
                }
            }
            File temp = new File(getFilesDir(), "webapps.json.tmp");
            OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(temp), "UTF-8");
            writer.write(apps.toString(2));
            writer.flush();
            writer.close();
            if (file.exists()) file.delete();
            temp.renameTo(file);
        } catch (Exception ignored) {}
    }

    private boolean sameSite(String first, String second) {
        try {
            String a = Uri.parse(first).getHost();
            String b = Uri.parse(second).getHost();
            return a != null && b != null && a.equalsIgnoreCase(b);
        } catch (Exception e) { return false; }
    }

    @Override public void onBackPressed() {
        if (drawer != null && drawer.isShowing()) { drawer.dismiss(); return; }
        if (web != null && web.canGoBack()) web.goBack();
        else if (tabs.size() > 1) closeTab(activeTab);
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (pendingFileChooser != null) { pendingFileChooser.onReceiveValue(null); pendingFileChooser = null; }
        if (drawer != null) drawer.dismiss();
        for (WebView tab : tabs) { tab.stopLoading(); tab.destroy(); }
        tabs.clear(); web = null;
        super.onDestroy();
    }
}

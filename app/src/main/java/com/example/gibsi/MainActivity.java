package com.example.gibsi;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Build;
import android.Manifest;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.webkit.*;
import android.webkit.JavascriptInterface;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.widget.TextView;
import android.os.Handler;
import android.os.Looper;
import android.widget.Switch;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.jetbrains.annotations.NotNull;

public class MainActivity extends AppCompatActivity {
    private WebView webView;
    private static final String TAG = "GIBSI";
    private String homeUrl = "https://trade.gibsi.online/";
    private String backendBaseUrl = "https://trade.gibsi.online/";
    private boolean wasOnline = true;
    private TextView networkBanner;
    private Handler networkHandler;
    private Runnable networkPoll;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private boolean isNavigatingToSplash = false;
    private static final int REQ_NOTIFICATIONS = 2001;
    private static final String JS_BRIDGE_NAME = "GibsiBridge";
    private static final boolean ENABLE_CONSTRUCTION_DETECTION = true;

    private boolean isWorkInProgressVisible = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout frameLayout = new FrameLayout(this);

        // WebView setup
        webView = new WebView(this);
        FrameLayout.LayoutParams webViewParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        );
        webView.setLayoutParams(webViewParams);

        // FloatingActionButton setup
        FloatingActionButton fab = new FloatingActionButton(this);
        fab.setImageResource(R.drawable.ic_trading);
        fab.setContentDescription("Navigate to Intra Gainers");
        FrameLayout.LayoutParams fabParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        fabParams.gravity = Gravity.BOTTOM | Gravity.END;
        fabParams.setMargins(32, 32, 32, 32);
        fab.setLayoutParams(fabParams);

        // Network banner
        networkBanner = new TextView(this);
        networkBanner.setText("No Internet, waiting for Network");
        networkBanner.setBackgroundColor(0xCCB00020);
        networkBanner.setTextColor(0xFFFFFFFF);
        networkBanner.setPadding(24, 16, 24, 16);
        FrameLayout.LayoutParams bannerParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        bannerParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        bannerParams.setMargins(16, 32, 16, 0);
        networkBanner.setLayoutParams(bannerParams);
        networkBanner.setVisibility(View.GONE);

        // Notification toggle (UI only, no background service now)
        Switch notifSwitch = new Switch(this);
        notifSwitch.setText("Alerts");
        notifSwitch.setTextColor(0xFFFFFFFF);
        notifSwitch.setChecked(PreferenceManager.areNotificationsEnabled(this));
        FrameLayout.LayoutParams switchParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        switchParams.gravity = Gravity.BOTTOM | Gravity.END;
        switchParams.setMargins(16, 16, 16, 160);
        notifSwitch.setLayoutParams(switchParams);
        notifSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            PreferenceManager.setNotificationsEnabled(MainActivity.this, isChecked);
            String message = isChecked ? "Alerts ON" : "Alerts OFF";
            Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
        });

        // FAB click
        fab.setOnClickListener(v -> {
            String intraGainersUrl = "https://trade.gibsi.online/intra-gainers";
            loadReactAppWithRetry(intraGainersUrl);
            Toast.makeText(MainActivity.this, "Navigating to Intra Gainers", Toast.LENGTH_SHORT).show();
        });

        // Long press FAB -> Work in progress
        fab.setOnLongClickListener(v -> {
            showWorkInProgressPage();
            Toast.makeText(MainActivity.this, "Showing Work in Progress Page", Toast.LENGTH_SHORT).show();
            return true;
        });

        frameLayout.addView(webView);
        frameLayout.addView(networkBanner);
        frameLayout.addView(notifSwitch);
        frameLayout.addView(fab);
        setContentView(frameLayout);

        // Place toggle above FAB
        frameLayout.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                FrameLayout.LayoutParams fabParamsCurrent = (FrameLayout.LayoutParams) fab.getLayoutParams();
                FrameLayout.LayoutParams switchParamsCurrent = (FrameLayout.LayoutParams) notifSwitch.getLayoutParams();
                int bottom = fabParamsCurrent.bottomMargin + fab.getHeight() + dpToPx(12);
                switchParamsCurrent.setMargins(
                        switchParamsCurrent.leftMargin,
                        switchParamsCurrent.topMargin,
                        switchParamsCurrent.rightMargin,
                        bottom
                );
                notifSwitch.setLayoutParams(switchParamsCurrent);
                frameLayout.getViewTreeObserver().removeOnGlobalLayoutListener(this);
            }
        });

        requestNotificationPermissionIfNeeded();

        // Check login
        if (!PreferenceManager.isUserLoggedIn(this)) {
            Log.d(TAG, "User not logged in, redirecting to login");
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        // WebView settings
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        webView.addJavascriptInterface(new NotificationBridge(), JS_BRIDGE_NAME);
        settings.setDomStorageEnabled(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setDatabaseEnabled(true);
        settings.setSaveFormData(true);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        // Clients
        webView.setWebViewClient(new CustomWebViewClient());
        webView.setWebChromeClient(new CustomWebChromeClient());

        // Kick network check
        wasOnline = NetworkUtils.isNetworkAvailable(this);
        networkBanner.setVisibility(wasOnline ? View.GONE : View.VISIBLE);

        networkHandler = new Handler(Looper.getMainLooper());
        networkPoll = new Runnable() {
            @Override
            public void run() {
                boolean online = NetworkUtils.isNetworkAvailable(MainActivity.this);
                networkBanner.setVisibility(online ? View.GONE : View.VISIBLE);
                if (wasOnline && !online) {
                    navigateToSplash();
                    return;
                }
                wasOnline = online;
                networkHandler.postDelayed(this, 60_000);
            }
        };
        networkHandler.post(networkPoll);

        try {
            connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (connectivityManager != null) {
                NetworkRequest request = new NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build();
                networkCallback = new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onLost(Network network) {
                        runOnUiThread(() -> navigateToSplash());
                    }
                };
                connectivityManager.registerNetworkCallback(request, networkCallback);
            }
        } catch (Exception e) {
            Log.w(TAG, "NetworkCallback registration failed", e);
        }

        loadReactAppWithRetry(homeUrl);
    }

    private class NotificationBridge {
        @JavascriptInterface
        public void notify(String title, String message) {
            if (PreferenceManager.areNotificationsEnabled(MainActivity.this)) {
                NotificationHelper.notifyAlert(MainActivity.this,
                        (title != null && !title.isEmpty()) ? title : "GIBSI Alert",
                        message != null ? message : "");
            }
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (networkHandler != null && networkPoll != null) networkHandler.removeCallbacks(networkPoll);
        if (connectivityManager != null && networkCallback != null) {
            try { connectivityManager.unregisterNetworkCallback(networkCallback); } catch (Exception ignored) {}
        }
    }

    private void navigateToSplash() {
        if (isFinishing() || isNavigatingToSplash) return;
        isNavigatingToSplash = true;
        Intent intent = new Intent(MainActivity.this, SplashActivity.class);
        startActivity(intent);
        finish();
    }

    private void loadReactAppWithRetry(String url) {
        webView.loadUrl(url);
        webView.postDelayed(() -> {
            if (webView.getUrl() == null || webView.getUrl().isEmpty()) {
                webView.loadUrl(url);
            }
        }, 5000);
    }

    private void showWorkInProgressPage() {
        /*if (isWorkInProgressVisible) return;
        isWorkInProgressVisible = true;
        try {
            Intent intent = new Intent(MainActivity.this, WorkInProgressActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            isWorkInProgressVisible = false;
            Toast.makeText(this, "Error showing work in progress page", Toast.LENGTH_SHORT).show();
        }*/
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    // --- Custom WebViewClient ---
    private class CustomWebViewClient extends WebViewClient {
        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            if (ENABLE_CONSTRUCTION_DETECTION && url.contains("trade.gibsi.online")) {
                view.postDelayed(() -> showWorkInProgressPage(), 2000);
            }
        }
    }

    // --- Custom WebChromeClient ---
    private class CustomWebChromeClient extends WebChromeClient {
        @Override
        public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
            if (PreferenceManager.areNotificationsEnabled(MainActivity.this)) {
                NotificationHelper.notifyAlert(MainActivity.this, "GIBSI Alert", message);
            }
            result.confirm();
            return true;
        }
    }
}


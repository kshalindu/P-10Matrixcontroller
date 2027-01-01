package com.p10matrix.controller;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient.FileChooserParams;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private static final String ESP_SSID = "ESP32";
    private static final String ESP_PASSWORD = "esp32pass";
    private static final String ESP_URL = "http://192.168.4.1/";

    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private ValueCallback<Uri[]> filePathCallback;
    private WebView webView;
    private LinearLayout homeScreen, mainArea, bottomBar;
    private ImageView wifiIcon;
    private TextView status, connectionTitle, connectionDetail;
    private Button connectButton, startButton;
    private ProgressBar progress;
    private boolean espConnected = false;
    private boolean controllerOpen = false;
    private boolean awaitingWifiSettings = false;
    private ScrollView homeScroll;

    private final int BG = Color.rgb(5, 5, 16);
    private final int PANEL = Color.rgb(13, 10, 29);
    private final int PURPLE = Color.rgb(190, 45, 255);
    private final int CYAN = Color.rgb(0, 215, 255);
    private final int MUTED = Color.rgb(180, 176, 205);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        buildScreen();
        showHome();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        mainArea = new LinearLayout(this);
        mainArea.setOrientation(LinearLayout.VERTICAL);
        root.addView(mainArea, new LinearLayout.LayoutParams(-1, 0, 1f));

        homeScreen = new LinearLayout(this);
        homeScreen.setOrientation(LinearLayout.VERTICAL);
        homeScreen.setGravity(Gravity.CENTER_HORIZONTAL);
        homeScreen.setPadding(dp(25), dp(24), dp(25), dp(18));

        LinearLayout brand = new LinearLayout(this);
        brand.setGravity(Gravity.CENTER);
        TextView matrix = text("▦", 38, CYAN, true);
        matrix.setPadding(0, 0, dp(12), 0);
        brand.addView(matrix);
        TextView brandText = text("P10\nMatrix Controller", 22, Color.WHITE, true);
        brandText.setLineSpacing(dp(1), 1f);
        brand.addView(brandText);
        homeScreen.addView(brand, new LinearLayout.LayoutParams(-1, dp(88)));

        wifiIcon = new ImageView(this);
        wifiIcon.setImageResource(R.drawable.ic_wifi_off);
        wifiIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        wifiIcon.setPadding(0, dp(10), 0, dp(10));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(-1, dp(145));
        iconLp.topMargin = dp(20);
        homeScreen.addView(wifiIcon, iconLp);

        connectionTitle = text("Not Connected", 23, Color.WHITE, true);
        connectionTitle.setGravity(Gravity.CENTER);
        homeScreen.addView(connectionTitle, new LinearLayout.LayoutParams(-1, -2));

        status = text("Please connect to the ESP32 Wi-Fi\nto use your matrix controller.", 14, MUTED, false);
        status.setGravity(Gravity.CENTER);
        status.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.topMargin = dp(12);
        homeScreen.addView(status, statusLp);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(18), dp(14), dp(18), dp(14));
        info.setBackground(shape(PANEL, 0xFF6C2A9B, 16));
        String[] rows = {"Wi-Fi Name       ESP32"};
        for (String row : rows) {
            TextView line = text(row, 14, Color.WHITE, false);
            line.setPadding(0, dp(4), 0, dp(4));
            info.addView(line);
        }
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(-1, -2);
        infoLp.topMargin = dp(24);
        homeScreen.addView(info, infoLp);

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(-2, dp(38));
        progressLp.topMargin = dp(14);
        homeScreen.addView(progress, progressLp);

        connectButton = new Button(this);
        connectButton.setText("⌁  CONNECT TO ESP32");
        connectButton.setTextColor(Color.WHITE);
        connectButton.setTextSize(15);
        connectButton.setAllCaps(false);
        connectButton.setBackground(shape(0xFF17102D, PURPLE, 28));
        connectButton.setOnClickListener(v -> connectToEsp());
        LinearLayout.LayoutParams connectLp = new LinearLayout.LayoutParams(-1, dp(58));
        connectLp.topMargin = dp(20);
        homeScreen.addView(connectButton, connectLp);

        startButton = new Button(this);
        startButton.setText("▶   Start");
        startButton.setTextColor(Color.WHITE);
        startButton.setTextSize(17);
        startButton.setAllCaps(false);
        startButton.setBackground(shape(0xFF10152C, CYAN, 28));
        startButton.setOnClickListener(v -> loadController());
        LinearLayout.LayoutParams startLp = new LinearLayout.LayoutParams(-1, dp(58));
        startLp.topMargin = dp(24);
        homeScreen.addView(startButton, startLp);

        homeScroll = new ScrollView(this);
        homeScroll.setFillViewport(true);
        homeScroll.addView(homeScreen, new ScrollView.LayoutParams(-1, -2));

        webView = new WebView(this);
        webView.setVisibility(View.GONE);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setLoadsImagesAutomatically(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "Unable to open file picker", Toast.LENGTH_LONG).show();
                    return false;
                }
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                return !url.startsWith("http://192.168.4.1") && !url.startsWith("https://192.168.4.1");
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request,
                    android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) runOnUiThread(() -> {
                    showHome();
                    status.setText("Couldn't load the ESP32 page. Check the connection and tap Start again.");
                });
            }
        });

        bottomBar = new LinearLayout(this);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setBackground(shape(0xFF0C091A, 0xFF64218D, 22));
        bottomBar.setPadding(dp(8), dp(8), dp(8), dp(8));
        addNavItem("⌂", "Home", () -> showHome());
        addNavItem("⟳", "Refresh", () -> refreshController());
        addNavItem("ⓘ", "About", () -> showAbout());

        root.addView(bottomBar, new LinearLayout.LayoutParams(-1, dp(76)));
        setContentView(root);
    }

    private void addNavItem(String symbol, String label, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        TextView icon = text(symbol, 25, PURPLE, true);
        icon.setGravity(Gravity.CENTER);
        TextView caption = text(label, 12, Color.WHITE, false);
        caption.setGravity(Gravity.CENTER);
        item.addView(icon);
        item.addView(caption);
        item.setOnClickListener(v -> action.run());
        bottomBar.addView(item, new LinearLayout.LayoutParams(0, -1, 1f));
    }

    private void showHome() {
        controllerOpen = false;
        mainArea.removeAllViews();
        mainArea.addView(homeScroll, new LinearLayout.LayoutParams(-1, -1));
        homeScreen.setVisibility(View.VISIBLE);
        if (webView.getParent() != null) ((LinearLayout) webView.getParent()).removeView(webView);
        homeScreen.setVisibility(View.VISIBLE);
        if (espConnected) {
            wifiIcon.setImageResource(R.drawable.ic_wifi_connected);
            wifiIcon.setContentDescription("Connected");
            connectionTitle.setText("Connected!");
            connectionTitle.setTextColor(CYAN);
            status.setText("Connected to ESP32");
            connectButton.setVisibility(View.GONE);
            progress.setVisibility(View.GONE);
            startButton.setVisibility(View.VISIBLE);
        } else {
            wifiIcon.setImageResource(R.drawable.ic_wifi_off);
            wifiIcon.setContentDescription("Not connected");
            connectionTitle.setText("Not Connected");
            connectionTitle.setTextColor(Color.WHITE);
            status.setText("Please connect to the ESP32 Wi-Fi\nto use your matrix controller.");
            connectButton.setVisibility(View.VISIBLE);
            progress.setVisibility(View.GONE);
            startButton.setVisibility(View.GONE);
        }
    }

    private void refreshController() {
        if (!espConnected) {
            showHome();
            connectToEsp();
        } else if (controllerOpen) {
            webView.reload();
        } else {
            showHome();
            Toast.makeText(this, "ESP32 connection is active", Toast.LENGTH_SHORT).show();
        }
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("P10 Matrix Controller")
                .setMessage("Control your P10 LED matrix through your ESP32 Wi-Fi connection.")
                .setPositiveButton("OK", null)
                .show();
    }

    private void connectToEsp() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            status.setText("Select the ESP32 network in Wi-Fi settings, then return here.");
            awaitingWifiSettings = true;
            startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.NEARBY_WIFI_DEVICES}, 44);
            return;
        }
        if (Build.VERSION.SDK_INT <= 32 &&
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 45);
            return;
        }
        try {
            if (networkCallback != null) {
                try { connectivityManager.unregisterNetworkCallback(networkCallback); } catch (Exception ignored) {}
            }
            WifiNetworkSpecifier specifier = new WifiNetworkSpecifier.Builder()
                    .setSsid(ESP_SSID).setWpa2Passphrase(ESP_PASSWORD).build();
            NetworkRequest request = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .setNetworkSpecifier(specifier).build();
            status.setText("Waiting for Android Wi-Fi approval…");
            progress.setVisibility(View.VISIBLE);
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) {
                    connectivityManager.bindProcessToNetwork(network);
                    runOnUiThread(() -> {
                        espConnected = true;
                        progress.setVisibility(View.GONE);
                        showHome();
                    });
                }
                @Override public void onUnavailable() {
                    runOnUiThread(() -> {
                        espConnected = false;
                        progress.setVisibility(View.GONE);
                        showHome();
                        status.setText("Connection cancelled or ESP32 not found. Try again.");
                    });
                }
                @Override public void onLost(Network network) {
                    connectivityManager.bindProcessToNetwork(null);
                    runOnUiThread(() -> {
                        espConnected = false;
                        showHome();
                        status.setText("ESP32 connection lost. Reconnect to continue.");
                    });
                }
            };
            connectivityManager.requestNetwork(request, networkCallback);
        } catch (Exception e) {
            progress.setVisibility(View.GONE);
            status.setText("Couldn't request Wi-Fi: " + e.getMessage());
            Toast.makeText(this, "Check Wi-Fi and try again", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (awaitingWifiSettings && !espConnected) checkManualConnection();
    }

    private void checkManualConnection() {
        status.setText("Checking for the ESP32…");
        progress.setVisibility(View.VISIBLE);
        new Thread(() -> {
            Network found = null;
            for (Network network : connectivityManager.getAllNetworks()) {
                NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(network);
                if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
                HttpURLConnection connection = null;
                try {
                    connection = (HttpURLConnection) network.openConnection(new URL(ESP_URL));
                    connection.setConnectTimeout(3000);
                    connection.setReadTimeout(3000);
                    connection.getResponseCode();
                    found = network;
                    break;
                } catch (IOException ignored) {
                } finally {
                    if (connection != null) connection.disconnect();
                }
            }
            final Network wifi = found;
            runOnUiThread(() -> {
                if (isDestroyed() || espConnected) return;
                progress.setVisibility(View.GONE);
                if (wifi == null) {
                    showHome();
                    status.setText("ESP32 not found. Connect to it in Wi-Fi settings, then return here.");
                    return;
                }
                awaitingWifiSettings = false;
                connectivityManager.bindProcessToNetwork(wifi);
                espConnected = true;
                watchManualConnection(wifi);
                showHome();
            });
        }).start();
    }

    private void watchManualConnection(Network wifi) {
        if (networkCallback != null) {
            try { connectivityManager.unregisterNetworkCallback(networkCallback); } catch (Exception ignored) {}
        }
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onLost(Network network) {
                if (!network.equals(wifi)) return;
                connectivityManager.bindProcessToNetwork(null);
                runOnUiThread(() -> {
                    espConnected = false;
                    showHome();
                    status.setText("ESP32 connection lost. Reconnect to continue.");
                });
            }
        };
        connectivityManager.registerNetworkCallback(new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build(), networkCallback);
    }

    private void loadController() {
        if (!espConnected) {
            showHome();
            Toast.makeText(this, "Connect to ESP32 first", Toast.LENGTH_SHORT).show();
            return;
        }
        controllerOpen = true;
        mainArea.removeAllViews();
        mainArea.addView(webView, new LinearLayout.LayoutParams(-1, -1));
        webView.setVisibility(View.VISIBLE);
        webView.loadUrl(ESP_URL);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) results[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) results = new Uri[]{data.getData()};
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if ((requestCode == 44 || requestCode == 45) && results.length > 0 &&
                results[0] == PackageManager.PERMISSION_GRANTED) connectToEsp();
        else if (requestCode == 44 || requestCode == 45) {
            awaitingWifiSettings = true;
            status.setText("Permission is needed to request ESP32 Wi-Fi. You can connect manually in Wi-Fi settings.");
        }
    }

    @Override public void onBackPressed() {
        if (controllerOpen) {
            if (webView.canGoBack()) webView.goBack();
            else showHome();
        } else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (filePathCallback != null) { filePathCallback.onReceiveValue(null); filePathCallback = null; }
        if (networkCallback != null) {
            try { connectivityManager.unregisterNetworkCallback(networkCallback); } catch (Exception ignored) {}
        }
        if (webView != null) webView.destroy();
        super.onDestroy();
    }
}
package com.p10matrix.controller;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiNetworkSpecifier;
import android.net.Uri;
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
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final String ESP_SSID = "ESP32";
    private static final String ESP_PASSWORD = "esp32pass";
    private static final String ESP_URL = "http://192.168.4.1/";

    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private ValueCallback<Uri[]> filePathCallback;
    private WebView webView;
    private TextView status;
    private Button connectButton;
    private ProgressBar progress;
    private LinearLayout controls;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        buildScreen();
        showConnectScreen("Connect to your ESP32 hotspot to open the controller.");
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B1018);

        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(24, 18, 24, 12);

        TextView title = new TextView(this);
        title.setText("P10 MATRIX CONTROLLER");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.06f);
        controls.addView(title, new LinearLayout.LayoutParams(-1, -2));

        status = new TextView(this);
        status.setTextColor(0xFFB7C3D2);
        status.setTextSize(14);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 14, 0, 14);
        controls.addView(status, new LinearLayout.LayoutParams(-1, -2));

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        controls.addView(progress);

        connectButton = new Button(this);
        connectButton.setText("CONNECT TO ESP32");
        connectButton.setOnClickListener(v -> connectToEsp());
        controls.addView(connectButton, new LinearLayout.LayoutParams(-1, -2));

        Button retry = new Button(this);
        retry.setText("OPEN CONTROLLER / RETRY");
        retry.setOnClickListener(v -> loadController());
        controls.addView(retry, new LinearLayout.LayoutParams(-1, -2));

        root.addView(controls, new LinearLayout.LayoutParams(-1, -2));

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
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams) {
                if (MainActivity.this.filePathCallback != null) {
                    MainActivity.this.filePathCallback.onReceiveValue(null);
                }
                MainActivity.this.filePathCallback = filePathCallback;
                try {
                    Intent intent = fileChooserParams.createIntent();
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    MainActivity.this.filePathCallback = null;
                    Toast.makeText(MainActivity.this, "Unable to open file picker", Toast.LENGTH_LONG).show();
                    return false;
                }
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                return !url.startsWith("http://192.168.4.1") &&
                       !url.startsWith("https://192.168.4.1");
            }
            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                controls.setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
                connectButton.setText("RECONNECT TO ESP32");
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request,
                    android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    webView.setVisibility(View.GONE);
                    controls.setVisibility(View.VISIBLE);
                    progress.setVisibility(View.GONE);
                    status.setText("Can't reach 192.168.4.1. Check that the ESP32 hotspot is connected.");
                }
            }
        });
        root.addView(webView, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    private void showConnectScreen(String message) {
        controls.setVisibility(View.VISIBLE);
        webView.setVisibility(View.GONE);
        status.setText(message + "\n\nWi-Fi: " + ESP_SSID);
        connectButton.setText("CONNECT TO ESP32");
    }

    private void connectToEsp() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            status.setText("Select ESP32 in Wi-Fi settings and connect with password esp32pass, then return here.");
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
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 45);
            return;
        }
        try {
            if (networkCallback != null) {
                try { connectivityManager.unregisterNetworkCallback(networkCallback); } catch (Exception ignored) {}
            }
            WifiNetworkSpecifier specifier = new WifiNetworkSpecifier.Builder()
                    .setSsid(ESP_SSID)
                    .setWpa2Passphrase(ESP_PASSWORD)
                    .build();
            NetworkRequest request = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .setNetworkSpecifier(specifier)
                    .build();

            status.setText("Waiting for Android's Wi-Fi approval…");
            progress.setVisibility(View.VISIBLE);
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) {
                    connectivityManager.bindProcessToNetwork(network);
                    runOnUiThread(() -> {
                        progress.setVisibility(View.GONE);
                        status.setText("Connected. Opening controller…");
                        loadController();
                    });
                }
                @Override public void onUnavailable() {
                    runOnUiThread(() -> {
                        progress.setVisibility(View.GONE);
                        showConnectScreen("Connection cancelled or ESP32 not found. Try again.");
                    });
                }
                @Override public void onLost(Network network) {
                    connectivityManager.bindProcessToNetwork(null);
                    runOnUiThread(() -> showConnectScreen("ESP32 connection lost. Reconnect to continue."));
                }
            };
            connectivityManager.requestNetwork(request, networkCallback);
        } catch (Exception e) {
            progress.setVisibility(View.GONE);
            status.setText("Couldn't request Wi-Fi: " + e.getMessage());
            Toast.makeText(this, "Check Wi-Fi and try again", Toast.LENGTH_LONG).show();
        }
    }

    private void loadController() {
        webView.setVisibility(View.VISIBLE);
        webView.loadUrl(ESP_URL);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (filePathCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && data != null) {
                    if (data.getClipData() != null) {
                        int count = data.getClipData().getItemCount();
                        results = new Uri[count];
                        for (int i = 0; i < count; i++) {
                            results[i] = data.getClipData().getItemAt(i).getUri();
                        }
                    } else if (data.getData() != null) {
                        results = new Uri[]{data.getData()};
                    }
                }
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if ((requestCode == 44 || requestCode == 45) && results.length > 0 &&
                results[0] == PackageManager.PERMISSION_GRANTED) {
            connectToEsp();
        } else if (requestCode == 44 || requestCode == 45) {
            status.setText("Permission is needed to request ESP32 Wi-Fi. You can also connect manually in Wi-Fi settings.");
        }
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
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

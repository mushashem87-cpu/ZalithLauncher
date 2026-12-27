package com.movtery.zalithlauncher.feature.theme;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Displays the bundled Cloud Launcher interactive HTML UI preview
 * (assets/cloud_ui/cloud_launcher_ui.html) inside a hardware-accelerated WebView dialog.
 * Does not replace the real Minecraft launching pipeline.
 */
public final class CloudUiPreviewHelper {
    private static final String ASSET_URL = "file:///android_asset/cloud_ui/cloud_launcher_ui.html";

    private CloudUiPreviewHelper() {}

    @SuppressLint("SetJavaScriptEnabled")
    public static Dialog show(Activity activity) {
        Dialog dialog = new Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        WebView webView = new WebView(activity);
        webView.setBackgroundColor(Color.parseColor("#02050C"));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        webView.setWebViewClient(new WebViewClient());
        webView.loadUrl(ASSET_URL);

        dialog.setContentView(webView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        Window window = dialog.getWindow();
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        dialog.setOnDismissListener(d -> {
            webView.stopLoading();
            webView.destroy();
        });

        dialog.show();
        return dialog;
    }
}

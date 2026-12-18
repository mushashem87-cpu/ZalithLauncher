package net.kdt.pojavlaunch.fragments;

import android.annotation.SuppressLint;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.databinding.FragmentMicrosoftLoginBinding;
import com.movtery.zalithlauncher.event.value.MicrosoftLoginEvent;
import com.movtery.zalithlauncher.feature.log.Logging;
import com.movtery.zalithlauncher.ui.fragment.BaseFragment;

import org.greenrobot.eventbus.EventBus;

public class MicrosoftLoginFragment extends BaseFragment {
    public static final String TAG = "MICROSOFT_LOGIN_FRAGMENT";
    private FragmentMicrosoftLoginBinding binding;
    // Technically the client is blank (or there is none) when the fragment is initialized
    private boolean mBlankClient = true;
    private boolean mAuthHandled = false;

    public MicrosoftLoginFragment() {
        super(R.layout.fragment_microsoft_login);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentMicrosoftLoginBinding.inflate(getLayoutInflater());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.returnButton.setOnClickListener(v -> forceBack());

        setWebViewSettings();
        if(savedInstanceState == null) startNewSession();
        else restoreWebViewState(savedInstanceState);
    }

    // WebView.restoreState() does not restore the WebSettings or the client, so set them there
    // separately. Note that general state should not be altered here (aka no loading pages, no manipulating back/front lists),
    // to avoid "undesirable side-effects"
    @SuppressLint("SetJavaScriptEnabled")
    private void setWebViewSettings() {
        WebSettings settings = binding.webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        binding.webView.setWebViewClient(new WebViewTrackClient());
        mBlankClient = false;
    }

    private void startNewSession() {
        mAuthHandled = false;
        CookieManager.getInstance().removeAllCookies((b)->{
            binding.webView.clearHistory();
            binding.webView.clearCache(true);
            binding.webView.clearFormData();
            binding.webView.loadUrl("https://login.live.com/oauth20_authorize.srf" +
                    "?client_id=00000000402b5328" +
                    "&response_type=code" +
                    "&scope=service%3A%3Auser.auth.xboxlive.com%3A%3AMBI_SSL" +
                    "&redirect_uri=https%3A%2F%2Flogin.live.com%2Foauth20_desktop.srf");
        });
    }

    private void restoreWebViewState(Bundle savedInstanceState) {
        Logging.i("MSAuthFragment","Restoring state...");
        if(binding.webView.restoreState(savedInstanceState) == null) {
            Logging.w("MSAuthFragment", "Failed to restore state, starting afresh");
            // if, for some reason, we failed to restore our session,
            // just start afresh
            startNewSession();
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        // If we have switched to a blank client and haven't fully gone though the lifecycle callbacks to restore it,
        // restore it here.
        if(mBlankClient) binding.webView.setWebViewClient(new WebViewTrackClient());
    }

    @Override
    public boolean onBackPressed() {
        if (canGoBack()) {
            goBack();
            return false;
        }
        return super.onBackPressed();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        // Since the value cannot be null, just create a "blank" client. This is done to not let Android
        // kill us if something happens after the state gets saved, when we can't do fragment transitions
        binding.webView.setWebViewClient(new WebViewClient());
        // For some dumb reason state is saved even when Android won't actually destroy the activity.
        // Let the fragment know that the client is blank so that we can restore it in onStart()
        // (it was the earliest lifecycle call actually invoked in this case)
        mBlankClient = true;
        super.onSaveInstanceState(outState);
        binding.webView.saveState(outState);
    }

    /* Expose webview actions to others */
    public boolean canGoBack() {
        return binding.webView.canGoBack();
    }

    public void goBack() {
        binding.webView.goBack();
    }

    /** Client to track when to sent the data to the launcher */
    class WebViewTrackClient extends WebViewClient {
        private boolean handleUrl(WebView view, String url) {
            if (url == null) return false;
            if (mAuthHandled) return true;

            if (url.startsWith("ms-xal-00000000402b5328")
                    || (url.startsWith("https://login.live.com/oauth20_desktop.srf") && url.contains("code="))) {
                Uri uri = Uri.parse(url);
                if (uri.getQueryParameter("code") != null) {
                    mAuthHandled = true;
                    EventBus.getDefault().post(new MicrosoftLoginEvent(uri));
                    Toast.makeText(view.getContext(), getString(R.string.account_login_start), Toast.LENGTH_SHORT).show();
                    forceBack();
                    return true;
                }
            }

            // Sometimes, the user just clicked cancel or an error occurred
            if (url.contains("res=cancel")
                    || (url.startsWith("https://login.live.com/oauth20_desktop.srf") && url.contains("error="))) {
                mAuthHandled = true;
                forceBack();
                return true;
            }

            return false;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (handleUrl(view, request.getUrl().toString())) return true;
            return super.shouldOverrideUrlLoading(view, request);
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            if (handleUrl(view, url)) return true;
            return super.shouldOverrideUrlLoading(view, url);
        }

        @Override
        public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            if (handleUrl(view, url)) return;
            super.onPageStarted(view, url, favicon);
        }
    }
}

package com.videozone.premium;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

public class MainActivity extends Activity {
    // ===== AD UNIT IDs =====
    // Real ad unit IDs. Do not tap your own ads while testing (AdMob can ban the account).
    private static final String BANNER_ID       = "ca-app-pub-4608859826605309/5272039674";
    private static final String REWARDED_ID     = "ca-app-pub-4608859826605309/9267125001";
    // TODO: replace with the real Full Screen (interstitial) ad unit ID when available.
    // Until then this is Google's test interstitial.
    private static final String INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712";

    private WebView webView;
    private AdView topBanner;
    private AdView bottomBanner;
    private RewardedAd rewardedAd;
    private InterstitialAd interstitialAd;
    private boolean loadingRewarded = false;
    private boolean loadingInterstitial = false;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF080D1C);
        // targetSdk 35 forces edge-to-edge on Android 15: keep the top banner
        // out from under the status bar and the bottom banner above the nav bar.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars()
                                | android.view.WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return android.view.WindowInsets.CONSUMED;
            }
            return insets;
        });

        topBanner = createBanner();
        root.addView(topBanner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        webView = new WebView(this);
        webView.setBackgroundColor(0xFF080D1C);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new AdBridge(), "AndroidAds");
        root.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bottomBanner = createBanner();
        root.addView(bottomBanner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        root.requestApplyInsets();
        webView.loadUrl("file:///android_asset/index.html");

        MobileAds.initialize(this, status -> runOnUiThread(() -> {
            topBanner.loadAd(new AdRequest.Builder().build());
            bottomBanner.loadAd(new AdRequest.Builder().build());
            loadRewardedAd();
            loadInterstitialAd();
        }));
    }

    private AdView createBanner() {
        AdView adView = new AdView(this);
        adView.setAdUnitId(BANNER_ID);
        int widthDp = (int) (getResources().getDisplayMetrics().widthPixels /
                getResources().getDisplayMetrics().density);
        adView.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, widthDp));
        return adView;
    }

    private void loadRewardedAd() {
        if (loadingRewarded || rewardedAd != null) return;
        loadingRewarded = true;
        RewardedAd.load(this, REWARDED_ID, new AdRequest.Builder().build(),
                new RewardedAdLoadCallback() {
                    @Override public void onAdLoaded(RewardedAd ad) {
                        rewardedAd = ad;
                        loadingRewarded = false;
                    }
                    @Override public void onAdFailedToLoad(LoadAdError error) {
                        rewardedAd = null;
                        loadingRewarded = false;
                    }
                });
    }

    private void loadInterstitialAd() {
        if (loadingInterstitial || interstitialAd != null) return;
        loadingInterstitial = true;
        InterstitialAd.load(this, INTERSTITIAL_ID, new AdRequest.Builder().build(),
                new InterstitialAdLoadCallback() {
                    @Override public void onAdLoaded(InterstitialAd ad) {
                        interstitialAd = ad;
                        loadingInterstitial = false;
                    }
                    @Override public void onAdFailedToLoad(LoadAdError error) {
                        interstitialAd = null;
                        loadingInterstitial = false;
                    }
                });
    }

    private class AdBridge {
        @JavascriptInterface public void showRewardedAd() {
            runOnUiThread(() -> {
                if (rewardedAd == null) {
                    Toast.makeText(MainActivity.this,
                            "Ad is loading. Please try again in a moment.", Toast.LENGTH_SHORT).show();
                    loadRewardedAd();
                    return;
                }
                RewardedAd adToShow = rewardedAd;
                rewardedAd = null;
                // Load the next ad only after this one is closed (or fails to show).
                adToShow.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override public void onAdDismissedFullScreenContent() { loadRewardedAd(); }
                    @Override public void onAdFailedToShowFullScreenContent(AdError e) { loadRewardedAd(); }
                });
                adToShow.show(MainActivity.this, rewardItem ->
                        Toast.makeText(MainActivity.this,
                                "Reward earned: " + rewardItem.getAmount(), Toast.LENGTH_LONG).show());
            });
        }

        @JavascriptInterface public void showInterstitialAd() {
            runOnUiThread(() -> {
                if (interstitialAd == null) {
                    Toast.makeText(MainActivity.this,
                            "Ad is loading. Please try again in a moment.", Toast.LENGTH_SHORT).show();
                    loadInterstitialAd();
                    return;
                }
                InterstitialAd adToShow = interstitialAd;
                interstitialAd = null;
                adToShow.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override public void onAdDismissedFullScreenContent() { loadInterstitialAd(); }
                    @Override public void onAdFailedToShowFullScreenContent(AdError e) { loadInterstitialAd(); }
                });
                adToShow.show(MainActivity.this);
            });
        }
    }

    @Override protected void onPause() {
        if (topBanner != null) topBanner.pause();
        if (bottomBanner != null) bottomBanner.pause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (topBanner != null) topBanner.resume();
        if (bottomBanner != null) bottomBanner.resume();
    }

    @Override protected void onDestroy() {
        if (topBanner != null) topBanner.destroy();
        if (bottomBanner != null) bottomBanner.destroy();
        if (webView != null) webView.destroy();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}

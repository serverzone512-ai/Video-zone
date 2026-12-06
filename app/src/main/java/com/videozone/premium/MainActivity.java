package com.videozone.premium;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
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
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

public class MainActivity extends Activity {
    // ===== AD UNIT IDs =====
    // Real ad unit IDs. Do not tap your own ads while testing (AdMob can ban the account).
    // 3 banner ad units (home screen shows all 3; category screens show 2).
    private static final String[] BANNER_IDS = {
        "ca-app-pub-4608859826605309/5272039674",
        "ca-app-pub-4608859826605309/5857141841",
        "ca-app-pub-4608859826605309/1715938048"
    };
    // 5 rewarded ad units: Demo Video 1..5 in the Reward Ads folder use these in order.
    private static final String[] REWARDED_IDS = {
        "ca-app-pub-4608859826605309/9292330683",
        "ca-app-pub-4608859826605309/5627262891",
        "ca-app-pub-4608859826605309/3179007615",
        "ca-app-pub-4608859826605309/2262732955",
        "ca-app-pub-4608859826605309/9267125001"
    };
    // App Open ad: shown once when the app starts.
    private static final String APP_OPEN_ID = "ca-app-pub-4608859826605309/5318260806";
    // TODO: replace with the real Full Screen (interstitial) ad unit ID when available.
    // Until then this is Google's test interstitial.
    private static final String INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712";

    private WebView webView;
    private AdView topBanner;
    private AdView homeBanner;
    private AdView bottomBanner;
    private final RewardedAd[] rewardedAds = new RewardedAd[5];
    private final boolean[] loadingRewarded = new boolean[5];
    private final String[] lastError = new String[5];
    private boolean initDone = false;
    private InterstitialAd interstitialAd;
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

        topBanner = createBanner(BANNER_IDS[0]);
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

        homeBanner = createBanner(BANNER_IDS[1]);
        root.addView(homeBanner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bottomBanner = createBanner(BANNER_IDS[2]);
        root.addView(bottomBanner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        root.requestApplyInsets();
        webView.loadUrl("file:///android_asset/index.html");

        // Start loading right away; do not wait for the init callback.
        for (int i = 0; i < REWARDED_IDS.length; i++) loadRewardedAd(i);
        MobileAds.initialize(this, status -> runOnUiThread(() -> {
            initDone = true;
            topBanner.loadAd(new AdRequest.Builder().build());
            homeBanner.loadAd(new AdRequest.Builder().build());
            bottomBanner.loadAd(new AdRequest.Builder().build());
            for (int i = 0; i < REWARDED_IDS.length; i++) loadRewardedAd(i);
            loadAndShowAppOpenAd();
            loadInterstitialAd();
        }));
    }

    private AdView createBanner(String unitId) {
        AdView adView = new AdView(this);
        adView.setAdUnitId(unitId);
        int widthDp = (int) (getResources().getDisplayMetrics().widthPixels /
                getResources().getDisplayMetrics().density);
        adView.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, widthDp));
        return adView;
    }

    private void loadRewardedAd(final int i) {
        if (loadingRewarded[i] || rewardedAds[i] != null) return;
        loadingRewarded[i] = true;
        RewardedAd.load(this, REWARDED_IDS[i], new AdRequest.Builder().build(),
                new RewardedAdLoadCallback() {
                    @Override public void onAdLoaded(RewardedAd ad) {
                        rewardedAds[i] = ad;
                        lastError[i] = null;
                        loadingRewarded[i] = false;
                    }
                    @Override public void onAdFailedToLoad(LoadAdError error) {
                        rewardedAds[i] = null;
                        lastError[i] = "code " + error.getCode() + ": " + error.getMessage();
                        loadingRewarded[i] = false;
                    }
                });
    }

    private void loadAndShowAppOpenAd() {
        AppOpenAd.load(this, APP_OPEN_ID, new AdRequest.Builder().build(),
                new AppOpenAd.AppOpenAdLoadCallback() {
                    @Override public void onAdLoaded(AppOpenAd ad) {
                        if (!isFinishing() && !isDestroyed()) ad.show(MainActivity.this);
                    }
                    @Override public void onAdFailedToLoad(LoadAdError error) { }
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
        @JavascriptInterface public void setHome(final boolean home) {
            runOnUiThread(() -> homeBanner.setVisibility(home ? View.VISIBLE : View.GONE));
        }

        @JavascriptInterface public void showRewardedAd(final int index) {
            runOnUiThread(() -> {
                final int i = Math.max(0, Math.min(index, REWARDED_IDS.length - 1));
                if (rewardedAds[i] == null) {
                    String msg = lastError[i] != null
                            ? "Reward ad " + (i + 1) + " failed to load (" + lastError[i] + ")"
                            : "Ad not ready yet (v1.1, loading=" + loadingRewarded[i] + ", sdkInit=" + initDone + ")";
                    Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
                    loadRewardedAd(i);
                    return;
                }
                RewardedAd adToShow = rewardedAds[i];
                rewardedAds[i] = null;
                adToShow.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override public void onAdDismissedFullScreenContent() { loadRewardedAd(i); }
                    @Override public void onAdFailedToShowFullScreenContent(AdError e) { loadRewardedAd(i); }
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
        if (homeBanner != null) homeBanner.pause();
        if (bottomBanner != null) bottomBanner.pause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (topBanner != null) topBanner.resume();
        if (homeBanner != null) homeBanner.resume();
        if (bottomBanner != null) bottomBanner.resume();
    }

    @Override protected void onDestroy() {
        if (topBanner != null) topBanner.destroy();
        if (homeBanner != null) homeBanner.destroy();
        if (bottomBanner != null) bottomBanner.destroy();
        if (webView != null) webView.destroy();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}

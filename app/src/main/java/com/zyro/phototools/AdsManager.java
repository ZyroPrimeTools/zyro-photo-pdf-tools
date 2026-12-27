package com.zyro.phototools;

import android.content.Context;
import android.view.View;

/**
 * Single ads abstraction. Every ad placement in the app goes through here,
 * so integrating the Google Mobile Ads SDK later touches only this file.
 *
 * Placement rules (product promise, do not break):
 * - NEVER mid-task and never on a core tool screen before completion.
 * - Banner only AFTER a result is saved (result card area), or a small
 *   banner at the bottom of Home that never covers the tab bar.
 * - Rewarded only as an explicit user choice (e.g. "watch an ad to unlock
 *   a premium trial"), never forced.
 *
 * Current state: SDK not integrated and no AdMob account exists, so every
 * method is a safe no-op returning null/false. INTERNET permission exists
 * for GitHub app updates only; no ad traffic runs until the owner adds
 * his AdMob IDs + SDK. See MonetizationConfig for owner steps + test IDs.
 */
public final class AdsManager {
    private AdsManager() {}

    public enum Placement {
        HOME_BOTTOM,        // small banner under Home content, above tab bar
        AFTER_RESULT        // banner under a saved result card
    }

    public interface RewardCallback {
        void onRewardEarned();
        void onUnavailable(String reason);
    }

    public static boolean adsActive() {
        return MonetizationConfig.ADS_SDK_INTEGRATED;
    }

    /**
     * Returns a banner view for the placement, or null when ads are not
     * active (current build). Callers must handle null by showing nothing:
     * never a fake/placeholder ad.
     */
    public static View bannerView(Context context, Placement placement) {
        if (!adsActive()) return null;
        // SDK integration point (owner step 6 in MonetizationConfig):
        //   MobileAds.initialize(context);
        //   AdView ad = new AdView(context);
        //   ad.setAdUnitId(MonetizationConfig.bannerAdUnitId());
        //   ad.setAdSize(AdSize.BANNER);
        //   ad.loadAd(new AdRequest.Builder().build());
        //   return ad;
        return null;
    }

    /** Rewarded ad for an explicit premium-trial unlock. No-op until SDK + IDs exist. */
    public static void showRewarded(Context context, RewardCallback callback) {
        if (callback == null) return;
        if (!adsActive()) {
            callback.onUnavailable(
                    "Ads are not connected yet. Premium trial unlocks after the owner adds AdMob.");
            return;
        }
        // SDK integration point: load RewardedAd with
        // MonetizationConfig.rewardedAdUnitId(), show it, and call
        // callback.onRewardEarned() from OnUserEarnedRewardListener.
        callback.onUnavailable("Rewarded ad is not ready yet.");
    }
}

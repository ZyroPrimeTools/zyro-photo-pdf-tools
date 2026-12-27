package com.zyro.phototools;

/**
 * Monetization wiring point (v2.0.0).
 *
 * HONEST STATE: no AdMob account exists yet, so NO real ads run and nothing
 * earns. Creating an AdMob account needs the owner's own Google account,
 * identity/tax details, bank details and the address PIN Google posts to
 * him - nobody else can create it for him. The app is fully AdMob-READY:
 * placements (AdsManager), test IDs and this single config file are in place.
 *
 * OWNER SETUP (exact steps, ~15 minutes + Google verification time):
 * 1. Go to admob.google.com, sign in with YOUR Google account, accept terms.
 * 2. Apps -> Add app -> Android -> package com.zyro.phototools
 *    (choose "No" if it is not on a store yet; link the store listing later).
 * 3. Copy the App ID (ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY).
 * 4. Ad units -> Add ad unit -> Banner   -> copy its ID (.../ZZZZZZZZZZ).
 *    Ad units -> Add ad unit -> Rewarded -> copy its ID (.../WWWWWWWWWW).
 * 5. Paste the three real IDs into REAL_* below and set USE_TEST_ADS=false.
 * 6. Add the Google Mobile Ads SDK (play-services-ads) to the build and
 *    the manifest meta-data com.google.android.gms.ads.APPLICATION_ID =
 *    your App ID. (INTERNET + ACCESS_NETWORK_STATE are already declared,
 *    for GitHub app updates only.)
 *    (The current build has no Gradle, so the SDK is integrated at that
 *    point; AdsManager is the only file that changes.)
 * 7. Host PRIVACY.md at a public URL; add it in AdMob and the store listing.
 * 8. Complete AdMob identity, tax and payment profile; Google posts an
 *    address PIN after ~$10 earned; payout is monthly after $100.
 *
 * Until then the code carries Google's official TEST ad unit IDs only -
 * test ads never earn money and must never be clicked by the owner.
 * Premium purchase likewise needs his Play Console / Galaxy Store merchant
 * account; there is no fake purchase flow in this build.
 */
public final class MonetizationConfig {
    private MonetizationConfig() {}

    /** Flip to false only after pasting real IDs AND integrating the SDK. */
    public static final boolean USE_TEST_ADS = true;
    public static final boolean ADS_SDK_INTEGRATED = false;
    public static final boolean PREMIUM_PURCHASE_ENABLED = false;

    // Google's official TEST IDs (developers.google.com/admob/android/test-ads).
    // These show test ads only and earn nothing.
    public static final String TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713";
    public static final String TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111";
    public static final String TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917";

    // Paste the owner's REAL AdMob IDs here. Empty = no real ads.
    public static final String REAL_APP_ID = "";
    public static final String REAL_BANNER_AD_UNIT_ID = "";
    public static final String REAL_REWARDED_AD_UNIT_ID = "";

    public static String appId() {
        return USE_TEST_ADS ? TEST_APP_ID : REAL_APP_ID;
    }

    public static String bannerAdUnitId() {
        return USE_TEST_ADS ? TEST_BANNER_AD_UNIT_ID : REAL_BANNER_AD_UNIT_ID;
    }

    public static String rewardedAdUnitId() {
        return USE_TEST_ADS ? TEST_REWARDED_AD_UNIT_ID : REAL_REWARDED_AD_UNIT_ID;
    }

    /** True only when real ads could actually serve. */
    public static boolean realAdsReady() {
        return ADS_SDK_INTEGRATED && !USE_TEST_ADS
                && REAL_APP_ID.length() > 0
                && REAL_BANNER_AD_UNIT_ID.length() > 0;
    }

    // Store product id to create later in Play Console / Galaxy Store.
    public static final String PREMIUM_PRODUCT_ID = "zyro_premium";
}

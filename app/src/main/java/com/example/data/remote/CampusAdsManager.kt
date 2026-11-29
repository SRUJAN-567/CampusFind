package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.example.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

object CampusAdsManager {
    private const val TAG = "CampusAdsManager"
    private const val INTERSTITIAL_COOLDOWN_MS = 90_000L

    private val isInitialized = AtomicBoolean(false)
    private var lastInterstitialShownAt = 0L

    private var interstitialAd: InterstitialAd? = null
    private var isLoadingInterstitial = false

    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewarded = false

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        if (isInitialized.compareAndSet(false, true)) {
            try {
                MobileAds.initialize(appContext) {
                    Log.d(TAG, "Google Mobile Ads SDK initialized.")
                    preloadInterstitial(appContext)
                    preloadRewarded(appContext)
                }
            } catch (e: Exception) {
                isInitialized.set(false)
                Log.e(TAG, "Failed to initialize MobileAds", e)
            }
        } else {
            if (interstitialAd == null) preloadInterstitial(appContext)
            if (rewardedAd == null) preloadRewarded(appContext)
        }
    }

    fun preloadInterstitial(context: Context) {
        if (interstitialAd != null || isLoadingInterstitial) return
        val appContext = context.applicationContext
        val adUnitId = appContext.getString(R.string.admob_interstitial_unit_id)
        if (adUnitId.isBlank()) return

        isLoadingInterstitial = true
        InterstitialAd.load(
            appContext,
            adUnitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoadingInterstitial = false
                    Log.d(TAG, "Interstitial ad loaded.")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isLoadingInterstitial = false
                    Log.w(TAG, "Interstitial failed to load: ${error.message}")
                }
            }
        )
    }

    fun showInterstitialIfReady(activity: Activity, onFinished: () -> Unit = {}) {
        val now = SystemClock.elapsedRealtime()
        val ad = interstitialAd
        if (ad == null || (now - lastInterstitialShownAt) < INTERSTITIAL_COOLDOWN_MS) {
            preloadInterstitial(activity)
            onFinished()
            return
        }

        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                lastInterstitialShownAt = SystemClock.elapsedRealtime()
                preloadInterstitial(activity)
                onFinished()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${error.message}")
                preloadInterstitial(activity)
                onFinished()
            }
        }
        ad.show(activity)
    }

    fun preloadRewarded(context: Context) {
        if (rewardedAd != null || isLoadingRewarded) return
        val appContext = context.applicationContext
        val adUnitId = appContext.getString(R.string.admob_rewarded_unit_id)
        if (adUnitId.isBlank()) return

        isLoadingRewarded = true
        RewardedAd.load(
            appContext,
            adUnitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    isLoadingRewarded = false
                    _isRewardedReady.value = true
                    Log.d(TAG, "Rewarded ad loaded.")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                    isLoadingRewarded = false
                    _isRewardedReady.value = false
                    Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: (Int) -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        val ad = rewardedAd
        if (ad == null) {
            _isRewardedReady.value = false
            preloadRewarded(activity)
            onUnavailable("Ad is loading—please try again in a few seconds.")
            return
        }

        rewardedAd = null
        _isRewardedReady.value = false
        var earnedAmount = 0

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadRewarded(activity)
                if (earnedAmount > 0) {
                    onRewardEarned(earnedAmount)
                }
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Rewarded ad failed to show: ${error.message}")
                preloadRewarded(activity)
                onUnavailable("Could not display sponsored video right now.")
            }
        }

        ad.show(activity) { rewardItem ->
            earnedAmount = rewardItem.amount.coerceAtLeast(25)
        }
    }
}

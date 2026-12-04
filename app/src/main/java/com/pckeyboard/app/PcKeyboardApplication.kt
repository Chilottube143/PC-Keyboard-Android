package com.pckeyboard.app

import android.app.Activity
import android.app.Application
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdPreloader
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig

/**
 * Google Mobile Ads is initialized only from the launcher activity, not when
 * Android starts the keyboard IME service. Typing remains offline and ad-free.
 */
class PcKeyboardApplication : Application() {
    @Volatile
    private var adsInitializationStarted = false
    @Volatile
    private var adsReady = false
    private var isAppOpenAdShowing = false

    fun initializeAds() {
        synchronized(this) {
            if (adsInitializationStarted) return
            adsInitializationStarted = true
        }

        // Google recommends initializing the SDK away from the main thread.
        Thread {
            MobileAds.initialize(
                this,
                InitializationConfig.Builder(ADMOB_APP_ID).build()
            ) {
                val adUnitId = BuildConfig.APP_OPEN_AD_UNIT_ID
                val request = AdRequest.Builder(adUnitId).build()
                AppOpenAdPreloader.start(
                    adUnitId,
                    PreloadConfiguration(request)
                )
                adsReady = true
            }
        }.start()
    }

    fun showAppOpenAdIfAvailable(activity: Activity) {
        if (!adsReady || isAppOpenAdShowing || activity.isFinishing || activity.isDestroyed) return

        val adUnitId = BuildConfig.APP_OPEN_AD_UNIT_ID
        val ad = AppOpenAdPreloader.pollAd(adUnitId) ?: return

        isAppOpenAdShowing = true
        ad.adEventCallback = object : AppOpenAdEventCallback {
            override fun onAdDismissedFullScreenContent() {
                isAppOpenAdShowing = false
            }

            override fun onAdFailedToShowFullScreenContent(
                fullScreenContentError: FullScreenContentError
            ) {
                isAppOpenAdShowing = false
            }
        }
        ad.show(activity)
    }

    private companion object {
        const val ADMOB_APP_ID = "ca-app-pub-6309598243644896~5178199581"
    }
}

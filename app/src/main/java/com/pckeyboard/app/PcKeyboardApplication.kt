package com.pckeyboard.app

import android.app.Activity
import android.app.Application
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.adloader.AdRequest
import com.google.android.libraries.ads.mobile.sdk.adpreload.AppOpenAdPreloader
import com.google.android.libraries.ads.mobile.sdk.adpreload.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig

/**
 * Initializes Google Mobile Ads once per process and keeps App Open ads preloaded.
 * Debug builds always use Google's test ad unit; release builds use the publisher's unit.
 */
class PcKeyboardApplication : Application() {

    override fun onCreate() {
        super.onCreate()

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
            }
        }.start()
    }

    fun showAppOpenAdIfAvailable(activity: Activity) {
        val ad = AppOpenAdPreloader.pollAd(BuildConfig.APP_OPEN_AD_UNIT_ID) ?: return
        ad.show(activity)
    }

    private companion object {
        const val ADMOB_APP_ID = "ca-app-pub-6309598243644896~5178199581"
    }
}

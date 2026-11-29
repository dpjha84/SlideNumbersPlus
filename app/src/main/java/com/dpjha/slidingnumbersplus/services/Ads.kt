package com.dpjha.slidingnumbersplus.services

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dpjha.slidingnumbersplus.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.security.MessageDigest
import kotlin.concurrent.thread

/**
 * Banner, rewarded and between-level ads, behind the consent form. Debug builds use Google's test units.
 * A release build with no ad unit ids shows no ads and never starts the ad SDK.
 */
class Ads(private val activity: Activity) {
    val hasBanner = BuildConfig.ADS_BANNER.isNotBlank()
    private val enabled = hasBanner || BuildConfig.ADS_REWARDED.isNotBlank() || BuildConfig.ADS_INTERSTITIAL.isNotBlank()
    private var started = false
    private var rewarded: RewardedAd? = null
    private var interstitial: InterstitialAd? = null

    var rewardedReady by mutableStateOf(false)
        private set
    val hasRewarded = BuildConfig.ADS_REWARDED.isNotBlank()
    private var loadingRewarded = false
    private var loadingInterstitial = false
    private val handler = Handler(Looper.getMainLooper())
    private var rewardedRetries = 0
    private var interstitialRetries = 0
    /** What the last consent check and ad loads said, for the hidden ad status panel. */
    private var consentNote = "not checked"
    private val loads = mutableStateMapOf<String, String>()

    fun note(unit: String, error: LoadAdError?) {
        loads[unit] = if (error == null) "loaded" else "error ${error.code}: ${error.message}"
    }

    /** Goes up when the banner has to be built again. */
    var generation by mutableIntStateOf(0)
        private set

    /**
     * Marks this phone, and only this phone, as a test device until the app is closed, then asks for
     * all ads again. The SDK knows a phone by the MD5 of its Android id.
     */
    @SuppressLint("HardwareIds")
    fun enableTestMode() {
        if (!ready) return
        val id = Settings.Secure.getString(activity.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        val hash = MessageDigest.getInstance("MD5").digest(id.toByteArray()).joinToString("") { "%02X".format(it) }
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder().setTestDeviceIds(listOf(hash)).build(),
        )
        handler.removeCallbacksAndMessages(null)
        loads.clear()
        rewarded = null
        rewardedReady = false
        interstitial = null
        loadingRewarded = false
        loadingInterstitial = false
        rewardedRetries = 0
        interstitialRetries = 0
        generation++
        loadRewarded()
        loadInterstitial()
    }

    fun status(): String {
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        return listOf(
            "Version: ${BuildConfig.VERSION_CODE}",
            "Consent: $consentNote",
            "Can request ads: ${consent.canRequestAds()}",
            "Ad SDK ready: $ready",
            "Test mode: ${AdRequest.Builder().build().isTestDevice(activity)}",
            "Banner: ${loads["banner"] ?: "no answer yet"}",
            "Interstitial: ${loads["interstitial"] ?: "no answer yet"}",
            "Rewarded: ${loads["rewarded"] ?: "no answer yet"}",
        ).joinToString("\n")
    }

    /** Google's Ad Inspector. It opens only on phones registered as test devices in AdMob. */
    fun openInspector(onError: (String) -> Unit) = MobileAds.openAdInspector(activity) { error ->
        if (error != null) onError("error ${error.code}: ${error.message}")
    }
    /** True once consent is settled and the ad SDK has started. */
    var ready by mutableStateOf(false)
        private set
    /** True where the law asks for a way to change the consent choice later. */
    var privacyChoicesNeeded by mutableStateOf(false)
        private set

    fun start() {
        if (!enabled) return
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    consentNote = formError?.let { "form error ${it.errorCode}: ${it.message}" } ?: "ok"
                    privacyChoicesNeeded = consent.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    if (consent.canRequestAds()) load()
                }
            },
            { error ->
                consentNote = "error ${error.errorCode}: ${error.message}"
                if (consent.canRequestAds()) load()
            },
        )
        if (consent.canRequestAds()) load()
    }

    private fun load() {
        if (started) return
        started = true
        // starting the ad SDK is slow, so keep it off the main thread
        thread {
            MobileAds.initialize(activity.applicationContext)
            activity.runOnUiThread {
                ready = true
                loadRewarded()
                loadInterstitial()
            }
        }
    }

    fun showPrivacyChoices() = UserMessagingPlatform.showPrivacyOptionsForm(activity) {}

    private fun loadRewarded() {
        if (!hasRewarded || rewarded != null || loadingRewarded) return
        loadingRewarded = true
        RewardedAd.load(activity, BuildConfig.ADS_REWARDED, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                loadingRewarded = false
                rewardedRetries = 0
                note("rewarded", null)
                rewarded = ad
                rewardedReady = true
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                loadingRewarded = false
                rewardedReady = false
                note("rewarded", error)
                retryLater(rewardedRetries++) { loadRewarded() }
            }
        })
    }

    private fun loadInterstitial() {
        if (BuildConfig.ADS_INTERSTITIAL.isBlank() || interstitial != null || loadingInterstitial) return
        loadingInterstitial = true
        InterstitialAd.load(activity, BuildConfig.ADS_INTERSTITIAL, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                loadingInterstitial = false
                interstitialRetries = 0
                note("interstitial", null)
                interstitial = ad
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                loadingInterstitial = false
                note("interstitial", error)
                retryLater(interstitialRetries++) { loadInterstitial() }
            }
        })
    }

    /** A few spaced-out retries after an empty answer: after 30 s, 1 min and 2 min, then no more. */
    private fun retryLater(attempt: Int, load: () -> Unit) {
        if (attempt >= 3) return
        handler.postDelayed({ if (!activity.isDestroyed) load() }, 30_000L shl attempt)
    }

    /** Tries again after a load that failed, for example while offline. */
    fun retryRewarded() {
        if (ready) loadRewarded()
    }

    fun showRewarded(onReward: () -> Unit) {
        val ad = rewarded ?: return
        rewarded = null
        rewardedReady = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = loadRewarded()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = loadRewarded()
        }
        ad.show(activity) { onReward() }
    }

    /** Shows a between-level ad if one is ready, then continues. */
    fun showInterstitial(then: () -> Unit) {
        val ad = interstitial ?: run {
            if (started) loadInterstitial()
            return then()
        }
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadInterstitial()
                then()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadInterstitial()
                then()
            }
        }
        ad.show(activity)
    }
}

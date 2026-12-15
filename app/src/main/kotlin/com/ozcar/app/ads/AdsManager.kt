package com.ozcar.app.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.ozcar.app.BuildConfig
import com.ozcar.core.domain.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * الإعلانات (على شاشات الهاتف فقط، لا على شاشة السيارة أبدًا):
 * نأخذ الموافقة عبر UMP أولًا، ثم نضبط إعدادات العائلة (موجّه للأطفال، تصنيف G، بلا تخصيص)
 * قبل تهيئة الحزمة. لا يوجد طلب إعلان قبل ذلك.
 */
@Singleton
class AdsManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val started = AtomicBoolean(false)
    private val _ready = MutableStateFlow(false)

    /** true بعد الموافقة وتهيئة الحزمة. */
    val ready: StateFlow<Boolean> = _ready

    // تُستدعى من النشاط لأن نموذج الموافقة يحتاج Activity
    fun gatherConsent(activity: Activity) {
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(true).build()
        consent.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    if (consent.canRequestAds()) startSdk()
                }
            },
            { if (consent.canRequestAds()) startSdk() },
        )
        if (consent.canRequestAds()) startSdk()
    }

    /** نموذج تغيير الموافقة في أي وقت. */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
    }

    private fun startSdk() {
        if (!started.compareAndSet(false, true)) return
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder()
                .setTagForChildDirectedTreatment(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE)
                .setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE)
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                .build(),
        )
        // التهيئة في خيط خلفي حتى لا تبطئ البدء
        scope.launch {
            MobileAds.initialize(context) { _ready.value = true }
        }
    }

    val bannerUnitId: String get() = BuildConfig.ADMOB_BANNER_ID

    fun request(): AdRequest = AdRequest.Builder().build()

    /** يحمّل ويعرض إعلانًا اختياريًا بمكافأة. يعيد true فقط إن شاهده المستخدم حتى المكافأة. */
    suspend fun showRewarded(activity: Activity): Boolean {
        if (!_ready.value) return false
        val ad = suspendCancellableCoroutine<RewardedAd?> { cont ->
            RewardedAd.load(
                activity,
                BuildConfig.ADMOB_REWARDED_ID,
                request(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) = cont.resume(ad)
                    override fun onAdFailedToLoad(error: LoadAdError) = cont.resume(null)
                },
            )
        } ?: return false
        return suspendCancellableCoroutine { cont ->
            var earned = false
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    if (cont.isActive) cont.resume(earned)
                }

                override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                    if (cont.isActive) cont.resume(false)
                }
            }
            ad.show(activity) { earned = true }
        }
    }
}

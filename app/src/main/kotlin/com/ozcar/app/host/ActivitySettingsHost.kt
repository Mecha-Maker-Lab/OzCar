package com.ozcar.app.host

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.android.gms.oss.licenses.OssLicensesMenuActivity
import com.ozcar.app.BuildConfig
import com.ozcar.app.R
import com.ozcar.app.ads.AdsManager
import com.ozcar.app.auth.DriveAuth
import com.ozcar.feature.settings.common.SettingsHost
import kotlinx.coroutines.CompletableDeferred

/**
 * تنفيذ إجراءات الإعدادات التي تحتاج Activity. يجب إنشاؤه في onCreate
 * لأن مسجّلات النتائج تُسجَّل قبل أن يبدأ النشاط.
 */
class ActivitySettingsHost(
    private val activity: ComponentActivity,
    private val ads: AdsManager,
    private val driveAuth: DriveAuth,
) : SettingsHost {
    private var micResult: CompletableDeferred<Boolean>? = null
    private var consentResult: CompletableDeferred<ActivityResult>? = null

    private val micLauncher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        micResult?.complete(it)
    }
    private val consentLauncher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        consentResult?.complete(it)
    }

    override val versionName: String = BuildConfig.VERSION_NAME

    // ربط Drive: رمز مباشر إن سبق الموافقة، وإلا نعرض شاشة الموافقة من Google
    override suspend fun connectDrive(): Boolean = when (val step = driveAuth.authorize()) {
        is DriveAuth.Step.Token -> true
        is DriveAuth.Step.NeedsConsent -> {
            val deferred = CompletableDeferred<ActivityResult>().also { consentResult = it }
            consentLauncher.launch(IntentSenderRequest.Builder(step.intent.intentSender).build())
            driveAuth.tokenFromConsent(deferred.await().data) != null
        }
        DriveAuth.Step.Failed -> false
    }

    override fun shareApp() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, activity.getString(R.string.share_text) + "\n" + BuildConfig.DOWNLOAD_URL)
        open(Intent.createChooser(send, activity.getString(R.string.share_title)))
    }

    // التواصل: بريد إن ضُبط عنوان، وإلا صفحة البلاغات على GitHub. سجل الأعطال تقني فقط ويُرفق بموافقة
    override fun contact(crashLog: String?) {
        val info = activity.getString(R.string.contact_body_info, BuildConfig.VERSION_NAME, Build.VERSION.RELEASE, "${Build.MANUFACTURER} ${Build.MODEL}")
        val body = info + crashLog.orEmpty()
        if (BuildConfig.CONTACT_EMAIL.isNotEmpty()) {
            open(
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                    .putExtra(Intent.EXTRA_EMAIL, arrayOf(BuildConfig.CONTACT_EMAIL))
                    .putExtra(Intent.EXTRA_SUBJECT, activity.getString(R.string.contact_subject))
                    .putExtra(Intent.EXTRA_TEXT, body),
            )
        } else {
            openUrl(BuildConfig.ISSUES_URL)
        }
    }

    override fun openMoreApps() = openUrl(BuildConfig.MORE_APPS_URL)

    override fun openPrivacyPolicy() = openUrl(BuildConfig.PRIVACY_URL)

    override fun openLicenses() = open(Intent(activity, OssLicensesMenuActivity::class.java))

    override fun openAdPrivacyOptions() = ads.showPrivacyOptions(activity)

    override suspend fun showRewardedAd(): Boolean = ads.showRewarded(activity)

    override suspend fun requestMicPermission(): Boolean {
        if (hasMicPermission()) return true
        val deferred = CompletableDeferred<Boolean>().also { micResult = it }
        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        return deferred.await()
    }

    override fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun openUrl(url: String) = open(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun open(intent: Intent) {
        try {
            activity.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.no_app_to_open, Toast.LENGTH_LONG).show()
        }
    }
}

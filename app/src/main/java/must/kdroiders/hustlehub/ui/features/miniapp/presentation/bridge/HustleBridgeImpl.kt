package must.kdroiders.hustlehub.ui.features.miniapp.presentation.bridge

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import must.kdroiders.hustlehub.ui.features.miniapp.presentation.view.MiniAppCapability
import timber.log.Timber

data class MiniAppPaymentRequest(
    val appId: String,
    val amount: Double,
    val memo: String,
    val reference: String,
    val callbackId: String,
)

/**
 * JavaScript-to-Native bridge injected into the mini-app [android.webkit.WebView] under
 * the global name `window.HustleBridge`.
 *
 * Security contract:
 * - NEVER expose Firebase ID tokens, raw JWTs, or passwords to the JavaScript context.
 * - Payments are only initiated through [onPaymentRequested]; the mini-app never touches
 *   Safaricom Daraja credentials.
 * - All callbacks to JavaScript MUST be dispatched on the main thread.
 *
 * @param appId              The mini-app identifier (from [MiniApp] NavKey).
 * @param onPaymentRequested Called on the main thread when the mini-app requests a payment.
 * @param getPublicProfile   Lambda that returns a JSON string of the student's public info.
 */
class HustleBridgeImpl(
    private val appId: String,
    private val onPaymentRequested: (MiniAppPaymentRequest) -> Unit,
    private val getPublicProfile: () -> String,
    private val onClose: () -> Unit = {},
    private val isOriginAllowed: () -> Boolean = { true },
    private val checkPermission: (String) -> Boolean = { false },
    private val isCapabilityAllowed: (MiniAppCapability) -> Boolean = { true },
    private val onAuthCodeRequested: (callbackId: String) -> Unit = {},
) {
    @JavascriptInterface
    fun getStudentProfile(): String {
        if (!isOriginAllowed() || !isCapabilityAllowed(MiniAppCapability.PROFILE)) {
            Timber.tag("HustleBridge").w("[$appId] Blocked getStudentProfile (origin/policy)")
            return "{}"
        }
        Timber.tag("HustleBridge").d("[$appId] getStudentProfile called")
        return getPublicProfile()
    }

    @JavascriptInterface
    fun requestAuthCode(callbackId: String) {
        if (!isOriginAllowed() || !isCapabilityAllowed(MiniAppCapability.AUTH_CODE)) {
            Timber.tag("HustleBridge").w("[$appId] Blocked requestAuthCode (origin/policy)")
            return
        }
        Timber.tag("HustleBridge").d("[$appId] requestAuthCode called")
        Handler(Looper.getMainLooper()).post {
            onAuthCodeRequested(callbackId)
        }
    }

    @JavascriptInterface
    fun hasPermission(permissionType: String): Boolean {
        if (!isOriginAllowed()) {
            Timber.tag("HustleBridge").w("[$appId] Blocked hasPermission from untrusted origin")
            return false
        }
        return checkPermission(permissionType)
    }

    @JavascriptInterface
    fun requestPayment(
        amount: Double,
        memo: String,
        reference: String,
        callbackId: String,
    ) {
        if (!isOriginAllowed() || !isCapabilityAllowed(MiniAppCapability.PAYMENT)) {
            Timber.tag("HustleBridge").w("[$appId] Blocked requestPayment (origin/policy)")
            return
        }
        Timber.tag("HustleBridge").d("[$appId] requestPayment: KES $amount for '$memo'")
        Handler(Looper.getMainLooper()).post {
            onPaymentRequested(
                MiniAppPaymentRequest(
                    appId = appId,
                    amount = amount,
                    memo = memo,
                    reference = reference,
                    callbackId = callbackId,
                ),
            )
        }
    }

    @JavascriptInterface
    fun close() {
        if (!isOriginAllowed() || !isCapabilityAllowed(MiniAppCapability.CLOSE)) {
            Timber.tag("HustleBridge").w("[$appId] Blocked close() (origin/policy)")
            return
        }
        Timber.tag("HustleBridge").d("[$appId] close() called by mini-app")
        Handler(Looper.getMainLooper()).post {
            onClose()
        }
    }

    companion object {
        fun isSameOrigin(
            currentUrl: String?,
            allowedUrl: String?,
        ): Boolean {
            if (currentUrl.isNullOrBlank() || allowedUrl.isNullOrBlank()) return false
            val current = Uri.parse(currentUrl)
            val allowed = Uri.parse(allowedUrl)
            val currentScheme = current.scheme?.lowercase() ?: return false
            val allowedScheme = allowed.scheme?.lowercase() ?: return false
            val currentHost = current.host?.lowercase() ?: return false
            val allowedHost = allowed.host?.lowercase() ?: return false
            return currentScheme == allowedScheme &&
                currentHost == allowedHost &&
                current.port == allowed.port
        }
        fun dispatchAuthCodeResult(
            webView: android.webkit.WebView,
            callbackId: String,
            success: Boolean,
            code: String? = null,
            errorMessage: String? = null,
        ) {
            val script = """
                window.dispatchEvent(new CustomEvent('HustleAuthComplete', {
                    detail: {
                        callbackId: '$callbackId',
                        success: $success,
                        code: '${code ?: ""}',
                        errorMessage: '${errorMessage ?: ""}'
                    }
                }));
            """.trimIndent()
            Handler(Looper.getMainLooper()).post {
                webView.evaluateJavascript(script, null)
            }
        }

        fun dispatchPaymentResult(
            webView: android.webkit.WebView,
            callbackId: String,
            success: Boolean,
            receiptNumber: String? = null,
            errorMessage: String? = null,
        ) {
            val script = """
                window.dispatchEvent(new CustomEvent('HustlePaymentComplete', {
                    detail: {
                        callbackId: '$callbackId',
                        success: $success,
                        receipt: '${receiptNumber ?: ""}',
                        errorMessage: '${errorMessage ?: ""}'
                    }
                }));
            """.trimIndent()
            Handler(Looper.getMainLooper()).post {
                webView.evaluateJavascript(script, null)
            }
        }
    }
}

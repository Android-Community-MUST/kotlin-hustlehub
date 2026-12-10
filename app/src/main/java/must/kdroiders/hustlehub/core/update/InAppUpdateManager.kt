package must.kdroiders.hustlehub.core.update

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/**
 * Coordinates Google Play In-App Updates.
 *
 * - Normal releases use the **Flexible** flow (background download + restart banner).
 * - High-priority (`>= 4`) or stale (`>= 7 days`) releases use the **Immediate** flow.
 * - Gracefully no-ops on sideloaded / debug builds where Play Store is unavailable.
 */
class InAppUpdateManager(
    context: Context,
) {
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)

    private val _isUpdateDownloaded = MutableStateFlow(false)
    val isUpdateDownloaded: StateFlow<Boolean> = _isUpdateDownloaded.asStateFlow()

    private val installStateListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) {
            Timber.d("Play in-app update downloaded and ready to install")
            _isUpdateDownloaded.value = true
        }
    }

    init {
        runCatching { appUpdateManager.registerListener(installStateListener) }
    }

    fun checkForUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    _isUpdateDownloaded.value = true
                    return@addOnSuccessListener
                }

                if (info.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE) return@addOnSuccessListener

                val stalenessDays = info.clientVersionStalenessDays() ?: 0
                val isCritical = info.updatePriority() >= IMMEDIATE_PRIORITY_THRESHOLD ||
                    stalenessDays >= IMMEDIATE_STALENESS_DAYS

                val preferredType = when {
                    isCritical && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                    info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
                    info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                    else -> return@addOnSuccessListener
                }

                runCatching {
                    appUpdateManager.startUpdateFlowForResult(
                        info,
                        launcher,
                        AppUpdateOptions.newBuilder(preferredType).build(),
                    )
                }.onFailure { e ->
                    Timber.w(e, "Failed to start Play in-app update flow")
                }
            }.addOnFailureListener { e ->
                // Expected on debug / sideloaded builds not installed from Play Store
                Timber.d(e, "Play in-app update check skipped")
            }
    }

    fun resumeUpdateIfNeeded(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    _isUpdateDownloaded.value = true
                } else if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                    runCatching {
                        appUpdateManager.startUpdateFlowForResult(
                            info,
                            launcher,
                            AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build(),
                        )
                    }.onFailure { e ->
                        Timber.w(e, "Failed to resume immediate Play update")
                    }
                }
            }
    }

    fun completeUpdate() {
        _isUpdateDownloaded.value = false
        runCatching { appUpdateManager.completeUpdate() }
            .onFailure { e -> Timber.w(e, "Failed to complete Play in-app update") }
    }

    fun unregister() {
        runCatching { appUpdateManager.unregisterListener(installStateListener) }
    }

    companion object {
        private const val IMMEDIATE_PRIORITY_THRESHOLD = 4
        private const val IMMEDIATE_STALENESS_DAYS = 7
    }
}

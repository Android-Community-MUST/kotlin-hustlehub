package must.kdroiders.hustlehub.ui.features.miniapp.presentation.view

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import must.kdroiders.hustlehub.R

enum class MiniAppPermissionType {
    CAMERA,
    MICROPHONE,
    LOCATION,
    PROTECTED_MEDIA,
    MIDI,
}

sealed interface PendingMiniAppPermission {
    val types: List<MiniAppPermissionType>

    data class WebResources(
        val request: PermissionRequest,
        override val types: List<MiniAppPermissionType>,
    ) : PendingMiniAppPermission

    data class Geolocation(
        val origin: String,
        val callback: GeolocationPermissions.Callback,
        override val types: List<MiniAppPermissionType> = listOf(MiniAppPermissionType.LOCATION),
    ) : PendingMiniAppPermission
}

/**
 * Persists granted [MiniAppPermissionType]s per mini-app `appId` so users are not
 * prompted on every re-entry once they have allowed a capability.
 */
internal class MiniAppPermissionStore(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun isGranted(
        appId: String,
        types: List<MiniAppPermissionType>,
    ): Boolean {
        if (types.isEmpty()) return false
        val granted = prefs.getStringSet(keyFor(appId), emptySet()).orEmpty()
        return types.all { it.name in granted }
    }

    fun grant(
        appId: String,
        types: List<MiniAppPermissionType>,
    ) {
        if (types.isEmpty()) return
        val updated = prefs.getStringSet(keyFor(appId), emptySet()).orEmpty().toMutableSet()
        types.forEach { updated.add(it.name) }
        prefs.edit().putStringSet(keyFor(appId), updated).apply()
    }

    fun revokeAll(appId: String) {
        prefs.edit().remove(keyFor(appId)).apply()
    }

    private fun keyFor(appId: String): String = "granted_$appId"

    companion object {
        private const val PREFS_NAME = "miniapp_permissions"
    }
}

internal fun mapWebResourcesToAndroidPermissions(resources: Array<String>): List<String> =
    buildList {
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in resources) {
            add(Manifest.permission.CAMERA)
        }
        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in resources) {
            add(Manifest.permission.RECORD_AUDIO)
        }
    }.distinct()

internal fun mapWebResourcesToPermissionTypes(resources: Array<String>): List<MiniAppPermissionType> =
    buildList {
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in resources) {
            add(MiniAppPermissionType.CAMERA)
        }
        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in resources) {
            add(MiniAppPermissionType.MICROPHONE)
        }
        if (PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID in resources) {
            add(MiniAppPermissionType.PROTECTED_MEDIA)
        }
        if (PermissionRequest.RESOURCE_MIDI_SYSEX in resources) {
            add(MiniAppPermissionType.MIDI)
        }
    }.distinct()

internal fun filterGrantedWebResources(
    requestedResources: Array<String>,
    isPermissionGranted: (String) -> Boolean,
): Array<String> =
    requestedResources
        .filter { resource ->
            when (resource) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> isPermissionGranted(Manifest.permission.CAMERA)
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> isPermissionGranted(Manifest.permission.RECORD_AUDIO)
                PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID,
                PermissionRequest.RESOURCE_MIDI_SYSEX,
                -> true
                else -> false
            }
        }.toTypedArray()

internal fun extractFileChooserUris(
    resultCode: Int,
    data: Intent?,
): Array<Uri>? {
    if (resultCode != Activity.RESULT_OK || data == null) return null

    val clipData = data.clipData
    if (clipData != null && clipData.itemCount > 0) {
        val uris =
            (0 until clipData.itemCount)
                .mapNotNull { index -> clipData.getItemAt(index).uri }
                .toTypedArray()
        if (uris.isNotEmpty()) return uris
    }

    return WebChromeClient.FileChooserParams.parseResult(resultCode, data)
}

@Composable
internal fun MiniAppPermissionDialog(
    appTitle: String,
    permissionTypes: List<MiniAppPermissionType>,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val permissionLabels =
        permissionTypes
            .map { type ->
                when (type) {
                    MiniAppPermissionType.CAMERA -> stringResource(R.string.miniapp_permission_camera)
                    MiniAppPermissionType.MICROPHONE -> stringResource(R.string.miniapp_permission_microphone)
                    MiniAppPermissionType.LOCATION -> stringResource(R.string.miniapp_permission_location)
                    MiniAppPermissionType.PROTECTED_MEDIA -> stringResource(R.string.miniapp_permission_protected_media)
                    MiniAppPermissionType.MIDI -> stringResource(R.string.miniapp_permission_midi)
                }
            }.joinToString(", ")

    AlertDialog(
        onDismissRequest = onDeny,
        modifier = modifier,
        title = {
            Text(
                text = stringResource(R.string.miniapp_permission_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.miniapp_permission_dialog_body, appTitle, permissionLabels),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onAllow) {
                Text(text = stringResource(R.string.miniapp_permission_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onDeny) {
                Text(text = stringResource(R.string.miniapp_permission_deny))
            }
        },
    )
}

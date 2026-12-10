package must.kdroiders.hustlehub.ui.features.miniapp.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import must.kdroiders.hustlehub.ui.features.media.domain.repository.StorageRepository
import must.kdroiders.hustlehub.ui.features.media.domain.repository.UploadResult
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.MiniAppApiService
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.CreateMiniAppRequestDto
import must.kdroiders.hustlehub.ui.features.miniapp.data.remote.dto.UpdateMiniAppRequestDto
import javax.inject.Inject

enum class MiniAppImageTarget {
    ICON,
    COVER,
}

data class SubmitMiniAppUiState(
    val title: String = "",
    val titleError: String? = null,
    val appId: String = "",
    val appIdError: String? = null,
    val entryUrl: String = "",
    val entryUrlError: String? = null,
    val description: String = "",
    val descriptionError: String? = null,
    val category: String = "SERVICES",
    val iconUrl: String = "",
    val iconUrlError: String? = null,
    val isUploadingIcon: Boolean = false,
    val coverPhotoUrl: String = "",
    val coverPhotoUrlError: String? = null,
    val isUploadingCover: Boolean = false,
    val isAppIdManuallyEdited: Boolean = false,
    val isEditMode: Boolean = false,
    val editingId: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
) {
    val isFormValid: Boolean
        get() = title.trim().length >= 2 &&
            titleError == null &&
            appId.trim().matches(Regex("^[a-z0-9-]+$")) &&
            appIdError == null &&
            entryUrl.trim().startsWith("https://") &&
            entryUrlError == null &&
            description.trim().length >= 10 &&
            descriptionError == null &&
            iconUrlError == null &&
            coverPhotoUrlError == null &&
            !isUploadingIcon &&
            !isUploadingCover
}

@HiltViewModel
class SubmitMiniAppViewModel
    @Inject
    constructor(
        private val apiService: MiniAppApiService,
        private val storageRepository: StorageRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(SubmitMiniAppUiState())
        val uiState: StateFlow<SubmitMiniAppUiState> = _uiState.asStateFlow()

        fun loadForEdit(appId: String) {
            _uiState.update { it.copy(isLoading = true, isEditMode = true, error = null) }
            viewModelScope.launch {
                try {
                    val response = apiService.getMiniApp(appId)
                    val data = response.data
                    if (response.success && data != null) {
                        _uiState.update {
                            it.copy(
                                title = data.title,
                                appId = data.appId,
                                entryUrl = data.entryUrl,
                                description = data.description,
                                category = data.category,
                                iconUrl = data.iconUrl.orEmpty(),
                                coverPhotoUrl = data.coverPhotoUrl.orEmpty(),
                                isAppIdManuallyEdited = true,
                                isEditMode = true,
                                editingId = data.id,
                                isLoading = false,
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = response.message.ifBlank { "Could not load mini-app" },
                            )
                        }
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = e.localizedMessage ?: "Network error loading mini-app",
                        )
                    }
                }
            }
        }

        fun onTitleChange(newTitle: String) {
            if (newTitle.length > 50) return
            _uiState.update { current ->
                val updatedAppId = if (!current.isAppIdManuallyEdited) {
                    slugify(newTitle)
                } else {
                    current.appId
                }
                val titleErr = when {
                    newTitle.isBlank() -> null
                    newTitle.trim().length < 2 -> "Name must be at least 2 characters"
                    else -> null
                }
                val appIdErr = if (!current.isAppIdManuallyEdited && updatedAppId.isNotEmpty()) {
                    validateAppId(updatedAppId)
                } else {
                    current.appIdError
                }
                current.copy(
                    title = newTitle,
                    titleError = titleErr,
                    appId = updatedAppId,
                    appIdError = appIdErr,
                    error = null,
                )
            }
        }

        fun onAppIdChange(newAppId: String) {
            if (_uiState.value.isEditMode || newAppId.length > 40) return
            val sanitized = newAppId.lowercase().replace(" ", "-")
            _uiState.update { current ->
                current.copy(
                    appId = sanitized,
                    appIdError = validateAppId(sanitized),
                    isAppIdManuallyEdited = true,
                    error = null,
                )
            }
        }

        fun onEntryUrlChange(newUrl: String) {
            val normalized = newUrl.lowercase().filterNot { it.isWhitespace() }
            _uiState.update { current ->
                val urlErr = when {
                    normalized.isBlank() -> null
                    !normalized.startsWith("https://") -> "Must be a secure HTTPS URL (https://...)"
                    normalized.length < 10 -> "Please enter a valid URL"
                    else -> null
                }
                current.copy(
                    entryUrl = normalized,
                    entryUrlError = urlErr,
                    error = null,
                )
            }
        }

        fun onDescriptionChange(newDescription: String) {
            if (newDescription.length > 300) return
            _uiState.update { current ->
                val descErr = when {
                    newDescription.isBlank() -> null
                    newDescription.trim().length < 10 -> "Description must be at least 10 characters"
                    else -> null
                }
                current.copy(
                    description = newDescription,
                    descriptionError = descErr,
                    error = null,
                )
            }
        }

        fun onCategoryChange(newCategory: String) {
            _uiState.update { it.copy(category = newCategory) }
        }

        fun onIconUrlChange(newIconUrl: String) {
            val normalized = normalizeOptionalImageUrl(newIconUrl)
            _uiState.update { current ->
                val iconErr = when {
                    normalized.isBlank() -> null
                    !normalized.startsWith("https://") -> "Must be a valid HTTPS image URL"
                    else -> null
                }
                current.copy(
                    iconUrl = normalized,
                    iconUrlError = iconErr,
                )
            }
        }

        fun onCoverPhotoUrlChange(newCoverUrl: String) {
            val normalized = normalizeOptionalImageUrl(newCoverUrl)
            _uiState.update { current ->
                val coverErr = when {
                    normalized.isBlank() -> null
                    !normalized.startsWith("https://") -> "Must be a valid HTTPS image URL"
                    else -> null
                }
                current.copy(
                    coverPhotoUrl = normalized,
                    coverPhotoUrlError = coverErr,
                )
            }
        }

        fun uploadMiniAppImage(
            target: MiniAppImageTarget,
            imageBytes: ByteArray,
        ) {
            val entitySlug =
                _uiState.value.appId
                    .trim()
                    .ifBlank { "draft" }
            viewModelScope.launch {
                storageRepository.uploadMiniAppImage(entitySlug, imageBytes).collect { result ->
                    when (result) {
                        is UploadResult.Idle -> Unit
                        is UploadResult.Progress -> updateUploadingState(target, isUploading = true, error = null)
                        is UploadResult.Success -> {
                            _uiState.update { current ->
                                when (target) {
                                    MiniAppImageTarget.ICON ->
                                        current.copy(iconUrl = result.url, iconUrlError = null, isUploadingIcon = false)
                                    MiniAppImageTarget.COVER ->
                                        current.copy(coverPhotoUrl = result.url, coverPhotoUrlError = null, isUploadingCover = false)
                                }
                            }
                        }
                        is UploadResult.Error -> updateUploadingState(target, isUploading = false, error = result.message)
                    }
                }
            }
        }

        private fun updateUploadingState(
            target: MiniAppImageTarget,
            isUploading: Boolean,
            error: String?,
        ) {
            _uiState.update { current ->
                when (target) {
                    MiniAppImageTarget.ICON -> current.copy(isUploadingIcon = isUploading, iconUrlError = error)
                    MiniAppImageTarget.COVER -> current.copy(isUploadingCover = isUploading, coverPhotoUrlError = error)
                }
            }
        }

        fun clearError() {
            _uiState.update { it.copy(error = null) }
        }

        fun submit() {
            val state = _uiState.value
            val trimmedTitle = state.title.trim()
            val trimmedAppId = state.appId.trim()
            val trimmedUrl = state.entryUrl.trim()
            val trimmedDesc = state.description.trim()

            val titleErr = when {
                trimmedTitle.isBlank() -> "Mini-app name is required"
                trimmedTitle.length < 2 -> "Name must be at least 2 characters"
                else -> null
            }
            val appIdErr = validateAppId(trimmedAppId)
            val urlErr = when {
                trimmedUrl.isBlank() -> "Website URL is required"
                !trimmedUrl.startsWith("https://") -> "Must be a secure HTTPS URL (https://...)"
                trimmedUrl.length < 10 -> "Please enter a valid URL"
                else -> null
            }
            val descErr = when {
                trimmedDesc.isBlank() -> "Description is required"
                trimmedDesc.length < 10 -> "Description must be at least 10 characters"
                else -> null
            }

            if (titleErr != null || appIdErr != null || urlErr != null || descErr != null) {
                _uiState.update {
                    it.copy(
                        titleError = titleErr,
                        appIdError = appIdErr,
                        entryUrlError = urlErr,
                        descriptionError = descErr,
                    )
                }
                return
            }

            _uiState.update { it.copy(isLoading = true, error = null) }

            viewModelScope.launch {
                try {
                    if (state.isEditMode && state.editingId != null) {
                        val updateRequest = UpdateMiniAppRequestDto(
                            title = trimmedTitle,
                            description = trimmedDesc,
                            entryUrl = trimmedUrl,
                            iconUrl = state.iconUrl.trim().ifBlank { null },
                            coverPhotoUrl = state.coverPhotoUrl.trim().ifBlank { null },
                            category = state.category,
                        )
                        val response = apiService.updateMiniApp(state.editingId, updateRequest)
                        if (response.success && response.data != null) {
                            _uiState.update { it.copy(isLoading = false, isSuccess = true) }
                        } else {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    error = response.message.ifBlank { "Failed to update mini-app" },
                                )
                            }
                        }
                    } else {
                        val request = CreateMiniAppRequestDto(
                            appId = trimmedAppId,
                            title = trimmedTitle,
                            description = trimmedDesc,
                            entryUrl = trimmedUrl,
                            iconUrl = state.iconUrl.trim().ifBlank { null },
                            coverPhotoUrl = state.coverPhotoUrl.trim().ifBlank { null },
                            category = state.category,
                        )
                        val response = apiService.applyForMiniApp(request)
                        if (response.success && response.data != null) {
                            _uiState.update { it.copy(isLoading = false, isSuccess = true) }
                        } else {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    error = response.message.ifBlank { "Failed to submit mini-app" },
                                )
                            }
                        }
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = e.localizedMessage ?: "Network error submitting application",
                        )
                    }
                }
            }
        }

        private fun validateAppId(id: String): String? {
            return when {
                id.isBlank() -> "Unique App ID is required"
                id.length < 3 -> "App ID must be at least 3 characters"
                !id.matches(Regex("^[a-z0-9-]+$")) -> "Only lowercase letters, numbers, and hyphens allowed"
                else -> null
            }
        }

        private fun normalizeOptionalImageUrl(raw: String): String {
            val cleaned = raw.filterNot { it.isWhitespace() }
            val schemeEnd = cleaned.indexOf("://")
            if (schemeEnd < 0) return cleaned.lowercase()
            val scheme = cleaned.substring(0, schemeEnd + 3).lowercase()
            val rest = cleaned.substring(schemeEnd + 3)
            val slashIdx = rest.indexOf('/')
            return if (slashIdx < 0) {
                scheme + rest.lowercase()
            } else {
                scheme + rest.substring(0, slashIdx).lowercase() + rest.substring(slashIdx)
            }
        }

        private fun slugify(input: String): String {
            return input
                .lowercase()
                .trim()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
        }
    }

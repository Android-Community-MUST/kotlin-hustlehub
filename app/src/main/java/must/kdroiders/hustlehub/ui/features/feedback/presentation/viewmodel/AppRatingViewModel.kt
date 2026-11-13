package must.kdroiders.hustlehub.ui.features.feedback.presentation.viewmodel

import android.app.Activity
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import must.kdroiders.hustlehub.BuildConfig
import must.kdroiders.hustlehub.core.review.AppReviewManager
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.CreateAppFeedbackRequestDto
import must.kdroiders.hustlehub.ui.features.feedback.domain.repository.AppFeedbackRepository
import javax.inject.Inject

data class AppRatingUiState(
    val isSubmitting: Boolean = false,
    val isSuccess: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class AppRatingViewModel
    @Inject
    constructor(
        private val feedbackRepository: AppFeedbackRepository,
        private val appReviewManager: AppReviewManager,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(AppRatingUiState())
        val uiState: StateFlow<AppRatingUiState> = _uiState.asStateFlow()

        fun submitFeedback(
            rating: Int,
            category: String,
            comment: String,
            onComplete: () -> Unit,
        ) {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            viewModelScope.launch {
                val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
                val appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

                val request = CreateAppFeedbackRequestDto(
                    rating = rating,
                    category = category,
                    comment = comment.ifBlank { null },
                    appVersion = appVersion,
                    deviceInfo = deviceInfo,
                )

                feedbackRepository.submitFeedback(request).fold(
                    onSuccess = {
                        _uiState.update { it.copy(isSubmitting = false, isSuccess = true) }
                        onComplete()
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                error = err.message ?: "Failed to submit feedback. Please try again.",
                            )
                        }
                    },
                )
            }
        }

        fun launchPlayStoreReview(activity: Activity) {
            viewModelScope.launch {
                val launched = appReviewManager.launchDirectReview(activity)
                if (!launched) {
                    appReviewManager.openPlayStorePage(activity)
                }
            }
        }

        fun openPlayStoreDirectly(activity: Activity) {
            appReviewManager.openPlayStorePage(activity)
        }

        fun clearState() {
            _uiState.value = AppRatingUiState()
        }
    }


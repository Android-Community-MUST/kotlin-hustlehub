package must.kdroiders.hustlehub.ui.features.feedback.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.AppFeedbackApiService
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.AppFeedbackRemoteDto
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.CreateAppFeedbackRequestDto
import must.kdroiders.hustlehub.ui.features.feedback.domain.repository.AppFeedbackRepository
import javax.inject.Inject

class AppFeedbackRepositoryImpl
    @Inject
    constructor(
        private val apiService: AppFeedbackApiService,
    ) : AppFeedbackRepository {
        override suspend fun submitFeedback(request: CreateAppFeedbackRequestDto): Result<AppFeedbackRemoteDto> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val response = apiService.submitFeedback(request)
                    response.data ?: throw IllegalStateException(response.message)
                }.onFailure { e ->
                    if (e is CancellationException) throw e
                }
            }
    }

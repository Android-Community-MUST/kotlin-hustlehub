package must.kdroiders.hustlehub.ui.features.feedback.domain.repository

import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.AppFeedbackRemoteDto
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.CreateAppFeedbackRequestDto

interface AppFeedbackRepository {
    suspend fun submitFeedback(request: CreateAppFeedbackRequestDto): Result<AppFeedbackRemoteDto>
}


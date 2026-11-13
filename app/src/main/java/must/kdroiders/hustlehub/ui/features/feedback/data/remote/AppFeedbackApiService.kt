package must.kdroiders.hustlehub.ui.features.feedback.data.remote

import must.kdroiders.hustlehub.core.api.ApiResponse
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.AppFeedbackRemoteDto
import must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto.CreateAppFeedbackRequestDto
import retrofit2.http.Body
import retrofit2.http.POST

interface AppFeedbackApiService {
    @POST("/api/v1/feedback/app")
    suspend fun submitFeedback(
        @Body body: CreateAppFeedbackRequestDto,
    ): ApiResponse<AppFeedbackRemoteDto>
}


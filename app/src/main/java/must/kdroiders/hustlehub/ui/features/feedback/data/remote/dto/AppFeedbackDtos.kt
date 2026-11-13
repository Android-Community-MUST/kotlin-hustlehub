package must.kdroiders.hustlehub.ui.features.feedback.data.remote.dto

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

@Keep
data class AppFeedbackRemoteDto(
    @SerializedName("id")
    val id: String,
    @SerializedName("userId")
    val userId: String,
    @SerializedName("userName")
    val userName: String? = null,
    @SerializedName("userEmail")
    val userEmail: String? = null,
    @SerializedName("rating")
    val rating: Int,
    @SerializedName("category")
    val category: String,
    @SerializedName("comment")
    val comment: String? = null,
    @SerializedName("appVersion")
    val appVersion: String? = null,
    @SerializedName("deviceInfo")
    val deviceInfo: String? = null,
    @SerializedName("status")
    val status: String,
    @SerializedName("adminNotes")
    val adminNotes: String? = null,
    @SerializedName("createdAt")
    val createdAt: String,
)

@Keep
data class CreateAppFeedbackRequestDto(
    @SerializedName("rating")
    val rating: Int,
    @SerializedName("category")
    val category: String,
    @SerializedName("comment")
    val comment: String? = null,
    @SerializedName("appVersion")
    val appVersion: String? = null,
    @SerializedName("deviceInfo")
    val deviceInfo: String? = null,
)

@Keep
data class UpdateFeedbackStatusRequestDto(
    @SerializedName("status")
    val status: String,
    @SerializedName("adminNotes")
    val adminNotes: String? = null,
)


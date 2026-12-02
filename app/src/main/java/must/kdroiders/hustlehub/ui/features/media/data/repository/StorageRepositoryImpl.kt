package must.kdroiders.hustlehub.ui.features.media.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import must.kdroiders.hustlehub.ui.features.media.data.remote.MediaApiService
import must.kdroiders.hustlehub.ui.features.media.domain.repository.StorageRepository
import must.kdroiders.hustlehub.ui.features.media.domain.repository.UploadResult
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StorageRepositoryImpl
    @Inject
    constructor(
        private val mediaApiService: MediaApiService,
        private val uploadManager: must.kdroiders.hustlehub.core.worker.UploadManager,
    ) : StorageRepository {
        private companion object {
            private const val MIME_JPEG = "image/jpeg"
            private const val UPLOAD_TYPE_PORTFOLIO = "service"
            private const val UPLOAD_TYPE_MINIAPP = "miniapp"
            private const val FILENAME_PREFIX_PORTFOLIO = "portfolio_"
            private const val FILENAME_PREFIX_MINIAPP = "miniapp_"
            private const val FILENAME_SUFFIX = ".jpg"
            private const val TAG = "StorageRepositoryImpl"
        }

        override fun enqueueResumableUpload(filePath: String): java.util.UUID {
            return uploadManager.enqueueUpload(filePath)
        }

        override fun uploadPortfolioImage(
            serviceId: String,
            imageBytes: ByteArray,
        ): Flow<UploadResult> =
            uploadTypedImage(
                type = UPLOAD_TYPE_PORTFOLIO,
                entityId = serviceId.ifBlank { "unknown" },
                filenamePrefix = FILENAME_PREFIX_PORTFOLIO,
                imageBytes = imageBytes,
            )

        override fun uploadMiniAppImage(
            miniAppId: String,
            imageBytes: ByteArray,
        ): Flow<UploadResult> =
            uploadTypedImage(
                type = UPLOAD_TYPE_MINIAPP,
                entityId = miniAppId.ifBlank { "draft" },
                filenamePrefix = FILENAME_PREFIX_MINIAPP,
                imageBytes = imageBytes,
            )

        private fun uploadTypedImage(
            type: String,
            entityId: String,
            filenamePrefix: String,
            imageBytes: ByteArray,
        ): Flow<UploadResult> =
            flow {
                emit(UploadResult.Progress(0f))

                try {
                    val requestFile = imageBytes.toRequestBody(MIME_JPEG.toMediaTypeOrNull())
                    val fileName = "$filenamePrefix${System.currentTimeMillis()}$FILENAME_SUFFIX"
                    val body = MultipartBody.Part.createFormData("file", fileName, requestFile)

                    val typeBody = MultipartBody.Part.createFormData("type", type)
                    val entityIdBody = MultipartBody.Part.createFormData("entityId", entityId)

                    emit(UploadResult.Progress(0.5f))

                    val response = mediaApiService.uploadImage(body, typeBody, entityIdBody)
                    if (response.success && response.data != null) {
                        Timber.d("$TAG: upload success → ${response.data.url}")
                        emit(UploadResult.Success(response.data.url))
                    } else {
                        Timber.w("$TAG: upload rejected → ${response.message}")
                        emit(UploadResult.Error(response.message))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "$TAG: upload failed")
                    emit(UploadResult.Error(e.message ?: "Unknown error during upload"))
                }
            }
    }

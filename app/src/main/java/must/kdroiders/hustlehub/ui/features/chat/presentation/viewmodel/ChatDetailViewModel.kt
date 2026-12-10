package must.kdroiders.hustlehub.ui.features.chat.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.Gson
import com.google.gson.JsonObject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import must.kdroiders.hustlehub.core.api.userFriendlyMessage
import must.kdroiders.hustlehub.core.network.ConnectivityObserver
import must.kdroiders.hustlehub.core.notification.NotificationHelper
import must.kdroiders.hustlehub.core.security.KeyExchangeHandler
import must.kdroiders.hustlehub.core.telemetry.HustleAnalytics
import must.kdroiders.hustlehub.core.telemetry.HustleCrashlytics
import must.kdroiders.hustlehub.ui.features.chat.data.local.dao.ConversationDao
import must.kdroiders.hustlehub.ui.features.chat.data.remote.ChatWebSocketService
import must.kdroiders.hustlehub.ui.features.chat.domain.model.Message
import must.kdroiders.hustlehub.ui.features.chat.domain.model.MessageType
import must.kdroiders.hustlehub.ui.features.chat.domain.model.TypingIndicator
import must.kdroiders.hustlehub.ui.features.chat.domain.repository.ChatRepository
import must.kdroiders.hustlehub.ui.features.chat.presentation.audio.PlayerState
import must.kdroiders.hustlehub.ui.features.chat.presentation.audio.VoicePlayer
import must.kdroiders.hustlehub.ui.features.media.data.remote.MediaApiService
import must.kdroiders.hustlehub.ui.features.profile.domain.repository.UserRepository
import must.kdroiders.hustlehub.ui.features.service.domain.repository.ServiceRepository
import must.kdroiders.hustlehub.ui.features.service.domain.usecase.CheckDuplicateReviewUseCase
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber
import java.io.File
import javax.inject.Inject

data class ChatDetailUiState(
    val messages: List<Message> = emptyList(),
    val currentUserId: String = "",
    val otherUserId: String = "",
    val otherUserName: String = "",
    val otherUserAvatar: String? = null,
    val isTyping: Boolean = false,
    val isOtherUserOnline: Boolean = false,
    /** ISO-8601 string; null when user is currently online. */
    val otherUserLastSeenAt: String? = null,
    val isLoading: Boolean = false,
    val playerState: PlayerState = PlayerState(),
    val error: String? = null,
    /** True when the signed-in user is the service provider of this conversation. */
    val isCurrentUserProvider: Boolean = false,
    /** Service linked to this conversation (resolved from nav args or Room/API). */
    val resolvedServiceId: String? = null,
    val resolvedServiceTitle: String? = null,
    /** Prevents the auto-generated service card from being re-sent on every re-open. */
    val serviceCardSent: Boolean = false,
    val replyingToMessage: Message? = null,
    val isServiceCompleted: Boolean = false,
    val hasReviewedService: Boolean = false,
    val isEncryptionReady: Boolean = false,
    val currentHistoryPage: Int = 0,
    val isLoadingOlderMessages: Boolean = false,
    val hasMoreHistory: Boolean = true,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<Int> = emptyList(),
    val searchResultIndex: Int = 0,
)

@OptIn(kotlinx.coroutines.FlowPreview::class)
@HiltViewModel
class ChatDetailViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val chatRepository: ChatRepository,
        private val chatWebSocketService: ChatWebSocketService,
        private val mediaApiService: MediaApiService,
        private val conversationDao: ConversationDao,
        private val serviceRepository: ServiceRepository,
        private val checkDuplicateReviewUseCase: CheckDuplicateReviewUseCase,
        private val firebaseAuth: FirebaseAuth?,
        private val userRepository: UserRepository,
        private val keyExchangeHandler: KeyExchangeHandler,
        private val connectivityObserver: ConnectivityObserver,
        private val hustleAnalytics: HustleAnalytics,
        private val hustleCrashlytics: HustleCrashlytics,
    ) : ViewModel() {
        internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        private val _uiState = MutableStateFlow(ChatDetailUiState())
        val uiState: StateFlow<ChatDetailUiState> = _uiState.asStateFlow()

        fun blockUser(onSuccess: () -> Unit) {
            val targetId = _uiState.value.otherUserId.ifEmpty { conversationId ?: "" }
            if (targetId.isBlank()) return
            viewModelScope.launch {
                userRepository
                    .blockUser(targetId)
                    .onSuccess {
                        withContext(Dispatchers.Main) {
                            onSuccess()
                        }
                    }.onFailure { e ->
                        Timber.e(e, "Failed to block user $targetId")
                    }
            }
        }

        fun onRetryMessage(messageId: String) {
            viewModelScope.launch {
                chatRepository.retryMessage(messageId)
            }
        }

        private var conversationId: String? = null
        private val voicePlayer = VoicePlayer(context)
        private val gson = Gson()

        // Raw typing events from the keyboard — debounced before sending over WebSocket
        private val typingEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)

        private var typingClearJob: Job? = null

        private var messagesJob: Job? = null
        private var webSocketJob: Job? = null
        private var presenceJob: Job? = null
        private var initializeJob: Job? = null

        private val networkSyncJob: Job? = null

        init {
            viewModelScope.launch {
                connectivityObserver.isConnected.collect { isOnline ->
                    if (isOnline) {
                        chatRepository.resendUnsyncedMessages()
                    }
                }
            }

            // Observe voice player state changes
            viewModelScope.launch {
                voicePlayer.playerState.collect { pState ->
                    _uiState.update { it.copy(playerState = pState) }
                }
            }

            // Debounce raw typing events before sending over WebSocket
            typingEvents
                .debounce(TYPING_DEBOUNCE_MS)
                .onEach { isTyping ->
                    sendTypingIndicator(isTyping)
                }.launchIn(viewModelScope)
        }

        /**
         * Initialises the chat conversation.
         *
         * The optional [serviceId] / [serviceTitle] / [serviceCategory] / [servicePriceRange] /
         * [providerName] fields are non-null only when the screen is opened from a service listing.
         * When present and the conversation is brand new (empty history), a SERVICE_CARD message
         * is auto-sent once so the provider sees the request context at a glance.
         */
        fun initialize(
            conversationId: String,
            serviceId: String? = null,
            serviceTitle: String? = null,
            serviceCategory: String? = null,
            servicePriceRange: String? = null,
            providerName: String? = null,
        ) {
            if (this.conversationId == conversationId) return
            this.conversationId = conversationId

            messagesJob?.cancel()
            webSocketJob?.cancel()
            presenceJob?.cancel()
            initializeJob?.cancel()

            val currentUid = firebaseAuth?.currentUser?.uid ?: ""
            _uiState.update { it.copy(currentUserId = currentUid, messages = emptyList(), replyingToMessage = null) }

            initializeJob = viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, error = null) }

                // 1. Resolve conversation ID FIRST (the input could be a conversation ID or a provider/user ID)
                val cached = withContext(ioDispatcher) { conversationDao.getById(conversationId) }
                var resolvedTargetUserId: String = conversationId
                val resolvedId = if (cached != null) {
                    conversationId
                } else {
                    val isUuid = conversationId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))
                    val targetUserId = if (isUuid) {
                        conversationId
                    } else {
                        val profile = userRepository.getProviderProfile(conversationId).getOrNull()
                        profile?.uuid?.ifBlank { null } ?: conversationId
                    }
                    resolvedTargetUserId = targetUserId

                    val result = chatRepository.getOrCreateConversation(
                        otherUserId = targetUserId,
                        serviceId = serviceId,
                    )
                    result.fold(
                        onSuccess = { conversation ->
                            this@ChatDetailViewModel.conversationId = conversation.id
                            conversation.id
                        },
                        onFailure = { e ->
                            Timber.e(e, "Failed to resolve conversation")
                            _uiState.update { it.copy(isLoading = false, error = e.userFriendlyMessage("Could not open conversation")) }
                            return@launch
                        },
                    )
                }

                chatRepository.setActiveConversation(resolvedId)

                // 2. Load cached conversation details to show other user's info in header instantly
                val finalCached = withContext(ioDispatcher) { conversationDao.getById(resolvedId) }
                val activeSvcId = finalCached?.serviceId ?: serviceId
                val (isProvider, resolvedSvcTitle) = resolveServiceOwnership(activeSvcId, currentUid)
                if (finalCached != null) {
                    _uiState.update {
                        it.copy(
                            otherUserId = finalCached.otherUserId,
                            otherUserName = finalCached.otherUserName,
                            otherUserAvatar = finalCached.otherUserAvatar,
                            isCurrentUserProvider = isProvider,
                            resolvedServiceId = activeSvcId,
                            resolvedServiceTitle = resolvedSvcTitle ?: serviceTitle,
                        )
                    }
                } else {
                    // Fallback to providerName if conversation isn't cached yet
                    _uiState.update {
                        it.copy(
                            otherUserId = resolvedTargetUserId,
                            otherUserName = providerName ?: "User",
                            otherUserAvatar = null,
                            isCurrentUserProvider = isProvider,
                            resolvedServiceId = activeSvcId,
                            resolvedServiceTitle = resolvedSvcTitle ?: serviceTitle,
                        )
                    }
                }

                val otherUid = finalCached?.otherUserId
                    ?: _uiState.value.otherUserId.takeIf { it.isNotBlank() }
                    ?: if (resolvedId != conversationId) resolvedTargetUserId else null

                // 3. Initiate E2EE key exchange AFTER resolving real conversation ID and other user ID
                val secretKey = keyExchangeHandler.ensureKeysExchanged(resolvedId, otherUid)
                _uiState.update { it.copy(isEncryptionReady = secretKey != null) }

                // 3. Cancel the notification for this conversation
                withContext(ioDispatcher) {
                    NotificationHelper.cancelConversationNotification(context, resolvedId)
                }

                // 4. Observe local database messages & completion status
                messagesJob = launch {
                    chatRepository.getMessages(resolvedId).collect { messageList ->
                        val hasCompletionMsg = messageList.any { it.type == MessageType.SERVICE_COMPLETED }
                        _uiState.update { state ->
                            state.copy(
                                messages = messageList,
                                isServiceCompleted = state.isServiceCompleted || hasCompletionMsg,
                            )
                        }
                    }
                }

                if (!activeSvcId.isNullOrBlank()) {
                    launch {
                        val hasReviewed = checkDuplicateReviewUseCase(activeSvcId).getOrDefault(false)
                        _uiState.update { it.copy(hasReviewedService = hasReviewed) }
                    }
                }

                // 5. Connect WebSocket and collect incoming messages with structured auto-reconnection
                webSocketJob = launch {
                    var attempt = 0
                    while (isActive) {
                        try {
                            chatWebSocketService.connect()
                            attempt = 0 // Reset attempt count on successful connection
                            Timber.tag("CHAT_WS").d("[CHAT_WS] WebSocket connected on attempt #%d for convId=%s", attempt, resolvedId)

                            coroutineScope {
                                chatRepository
                                    .connectWebSocket(resolvedId)
                                    .onEach { msg ->
                                        if (msg.senderId == _uiState.value.otherUserId) {
                                            _uiState.update { it.copy(isOtherUserOnline = true, otherUserLastSeenAt = null) }
                                        }
                                    }.catch { e ->
                                        Timber.tag("CHAT_WS").e(e, "[CHAT_WS] Fatal error in messages flow")
                                        throw e
                                    }.launchIn(this)

                                chatWebSocketService
                                    .subscribeToTyping(resolvedId)
                                    .onEach { typingIndicator ->
                                        _uiState.update {
                                            it.copy(
                                                isTyping = typingIndicator.isTyping,
                                                isOtherUserOnline = if (typingIndicator.isTyping) true else it.isOtherUserOnline,
                                                otherUserLastSeenAt = if (typingIndicator.isTyping) null else it.otherUserLastSeenAt,
                                            )
                                        }
                                    }.catch { e ->
                                        Timber.tag("CHAT_WS").e(e, "[CHAT_WS] Fatal error in typing flow")
                                        throw e
                                    }.launchIn(this)

                                val otherUid = finalCached?.otherUserId
                                    ?: _uiState.value.otherUserId.takeIf { it.isNotBlank() }
                                    ?: if (resolvedId != conversationId) conversationId else null

                                if (otherUid != null) {
                                    chatRepository
                                        .subscribeToPresence(otherUid)
                                        .onEach { presence ->
                                            Timber.tag("CHAT_PRESENCE").d(
                                                "[CHAT_PRESENCE] Party B (%s) status changed -> %s (lastSeen=%s)",
                                                otherUid,
                                                if (presence.online) "ONLINE" else "OFFLINE",
                                                presence.lastSeenAt,
                                            )
                                            _uiState.update {
                                                it.copy(
                                                    isOtherUserOnline = presence.online,
                                                    otherUserLastSeenAt = if (presence.online) null else presence.lastSeenAt,
                                                )
                                            }
                                        }.catch { e ->
                                            Timber.tag("CHAT_PRESENCE").e(e, "[CHAT_PRESENCE] Fatal error in presence flow for otherUid=%s", otherUid)
                                            throw e
                                        }.launchIn(this)
                                }
                                awaitCancellation()
                            }
                        } catch (e: Exception) {
                            Timber.tag("CHAT_WS").e(e, "[CHAT_WS] WebSocket dropped (attempt #%d) — reconnecting", attempt + 1)
                            chatWebSocketService.invalidateSession()
                            chatRepository.clearInFlightIds()
                            attempt++
                            val backoffMs = minOf(2000L * attempt, 10_000L)
                            delay(backoffMs)
                        }
                    }
                }

                // 6. Load REST history page 0, then auto-send service card if this is a brand-new thread
                chatRepository
                    .loadMessageHistory(resolvedId, 0)
                    .onSuccess {
                        _uiState.update { it.copy(isLoading = false) }
                        val noMessages = _uiState.value.messages.isEmpty()
                        val cardNotYetSent = !_uiState.value.serviceCardSent
                        if (noMessages && !serviceId.isNullOrBlank() && !serviceTitle.isNullOrBlank() && cardNotYetSent) {
                            _uiState.update { it.copy(serviceCardSent = true) }
                            sendServiceCardMessage(
                                serviceId = serviceId,
                                title = serviceTitle,
                                priceRange = "KES ${servicePriceRange ?: ""}",
                                providerName = providerName ?: "",
                                category = serviceCategory ?: "",
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update { it.copy(isLoading = false, error = error.message) }
                    }

                // 7. Mark as read on entry
                chatRepository.markAsRead(resolvedId)
            }
        }

        private fun loadHistoryAndAutoCard(
            serviceId: String? = null,
            serviceTitle: String? = null,
            serviceCategory: String? = null,
            servicePriceRange: String? = null,
            providerName: String? = null,
        ) {
            val id = conversationId ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, error = null) }
                chatRepository
                    .loadMessageHistory(id, 0)
                    .onSuccess {
                        _uiState.update { it.copy(isLoading = false) }
                        val noMessages = _uiState.value.messages.isEmpty()
                        val cardNotYetSent = !_uiState.value.serviceCardSent
                        if (noMessages && !serviceId.isNullOrBlank() && !serviceTitle.isNullOrBlank() && cardNotYetSent) {
                            _uiState.update { it.copy(serviceCardSent = true) }
                            sendServiceCardMessage(
                                serviceId = serviceId,
                                title = serviceTitle,
                                priceRange = "KES ${servicePriceRange ?: ""}",
                                providerName = providerName ?: "",
                                category = serviceCategory ?: "",
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update { it.copy(isLoading = false, error = error.message) }
                    }
            }
        }

        fun loadHistory() {
            loadHistoryAndAutoCard()
        }

        fun loadOlderMessages() {
            val state = _uiState.value
            if (state.isLoadingOlderMessages || !state.hasMoreHistory) return
            val id = conversationId ?: return
            val nextPage = state.currentHistoryPage + 1
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingOlderMessages = true) }
                val result = chatRepository.loadMessageHistory(id, nextPage)
                _uiState.update { s ->
                    s.copy(
                        isLoadingOlderMessages = false,
                        currentHistoryPage = if (result.isSuccess) nextPage else s.currentHistoryPage,
                        hasMoreHistory = result.getOrDefault(true),
                    )
                }
            }
        }

        private fun markAsRead() {
            val id = conversationId ?: return
            viewModelScope.launch {
                chatRepository.markAsRead(id)
            }
        }

        fun startReplying(message: Message) {
            _uiState.update { it.copy(replyingToMessage = message) }
        }

        fun cancelReplying() {
            _uiState.update { it.copy(replyingToMessage = null) }
        }

        fun deleteMessageForMe(messageId: String) {
            _uiState.update { state ->
                state.copy(messages = state.messages.filterNot { it.id == messageId })
            }
            viewModelScope.launch {
                chatRepository
                    .deleteMessageForMe(messageId)
                    .onFailure { error ->
                        _uiState.update { it.copy(error = error.message) }
                    }
            }
        }

        fun deleteMessageForEveryone(messageId: String) {
            val gson = Gson()
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map { msg ->
                        if (msg.id == messageId) {
                            val metaObj = runCatching {
                                if (!msg.metadata.isNullOrBlank()) {
                                    gson.fromJson(msg.metadata, JsonObject::class.java)
                                } else {
                                    JsonObject()
                                }
                            }.getOrElse { JsonObject() }
                            metaObj.addProperty("isDeleted", true)
                            msg.copy(
                                content = "This message was deleted",
                                mediaUrl = null,
                                thumbnailUrl = null,
                                metadata = gson.toJson(metaObj),
                            )
                        } else {
                            msg
                        }
                    },
                )
            }
            viewModelScope.launch {
                chatRepository
                    .deleteMessageForEveryone(messageId)
                    .onFailure { error ->
                        _uiState.update { it.copy(error = error.message) }
                    }
            }
        }

        fun sendTextMessage(content: String) {
            val id = conversationId ?: return
            if (content.isBlank()) return
            val partyBStatus = if (_uiState.value.isOtherUserOnline) {
                "ONLINE"
            } else {
                "OFFLINE (lastSeen=${_uiState.value.otherUserLastSeenAt ?: "unknown"})"
            }
            Timber.tag("CHAT_UI").d(
                "[CHAT_UI] sendTextMessage initiated: convId=%s, otherUserId=%s, Party B status=[%s], isEncryptionReady=%b, content='%s'",
                id,
                _uiState.value.otherUserId,
                partyBStatus,
                _uiState.value.isEncryptionReady,
                content,
            )
            val currentReply = uiState.value.replyingToMessage
            viewModelScope.launch {
                // Clear the typing indicator immediately when the message is sent
                sendTypingIndicator(false)
                typingClearJob?.cancel()

                if (!_uiState.value.isEncryptionReady) {
                    val otherUid = _uiState.value.otherUserId.takeIf { it.isNotBlank() }
                    Timber.tag("CHAT_UI").d(
                        "[CHAT_UI] Encryption not marked ready. Calling ensureKeysExchanged for convId=%s, otherUid=%s",
                        id,
                        otherUid,
                    )
                    val secretKey = keyExchangeHandler.ensureKeysExchanged(id, otherUid)
                    if (secretKey != null) {
                        Timber.tag("CHAT_UI").d("[CHAT_UI] Keys exchanged successfully for convId=%s. Setting isEncryptionReady=true", id)
                        _uiState.update { it.copy(isEncryptionReady = true) }
                    } else {
                        Timber.tag("CHAT_UI").w("[CHAT_UI] Keys exchange returned NULL for convId=%s", id)
                    }
                }

                val metadata = if (currentReply != null) {
                    val replyText = when (currentReply.type) {
                        MessageType.VOICE -> "[Voice note]"
                        MessageType.IMAGE -> "[Image]"
                        MessageType.LOCATION -> "[Location]"
                        MessageType.SERVICE_CARD -> "[Service Card]"
                        else -> currentReply.content
                    }
                    val senderName = if (currentReply.senderId == uiState.value.currentUserId) {
                        "You"
                    } else {
                        uiState.value.otherUserName
                    }
                    gson.toJson(
                        mapOf(
                            "replyToId" to currentReply.id,
                            "replyToContent" to replyText,
                            "replyToSenderName" to senderName,
                        ),
                    )
                } else {
                    null
                }

                Timber.tag("CHAT_UI").d("[CHAT_UI] Dispatching to chatRepository.sendMessage: convId=%s, type=TEXT", id)
                chatRepository.sendMessage(
                    conversationId = id,
                    type = MessageType.TEXT,
                    content = content,
                    mediaUrl = null,
                    metadata = metadata,
                )
                hustleAnalytics.logMessageSent(id, "TEXT")
                cancelReplying()
            }
        }

        private suspend fun resolveServiceOwnership(
            serviceId: String?,
            currentUid: String,
        ): Pair<Boolean, String?> {
            if (serviceId.isNullOrBlank() || currentUid.isBlank()) return false to null
            val svc = serviceRepository.getServiceById(serviceId).getOrNull() ?: return false to null
            if (svc.providerId == currentUid) {
                return true to svc.title
            }
            val currentUser = runCatching { userRepository.getUserProfile(currentUid).getOrNull() }.getOrNull()
            if (currentUser != null && currentUser.uuid.isNotBlank() && svc.providerId == currentUser.uuid) {
                return true to svc.title
            }
            val providerProfile = runCatching { userRepository.getProviderProfile(svc.providerId).getOrNull() }.getOrNull()
            val isOwner = providerProfile != null && (providerProfile.id == currentUid || providerProfile.uuid == currentUid)
            return isOwner to svc.title
        }

        fun markServiceCompleted() {
            val id = conversationId ?: return
            if (_uiState.value.isServiceCompleted) return
            viewModelScope.launch {
                chatRepository
                    .completeService(id)
                    .onSuccess {
                        _uiState.update { it.copy(isServiceCompleted = true, error = null) }
                    }.onFailure { e ->
                        Timber.e(e, "Failed to mark service complete for convId=%s", id)
                        _uiState.update { it.copy(error = e.userFriendlyMessage("Failed to mark service as complete.")) }
                    }
            }
        }

        fun sendVoiceNote(
            file: File,
            durationSeconds: Int,
        ) {
            val id = conversationId ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true) }
                try {
                    val response = withContext(ioDispatcher) {
                        val requestFile = file.readBytes().toRequestBody("audio/m4a".toMediaTypeOrNull())
                        val body = MultipartBody.Part.createFormData("file", file.name, requestFile)
                        val convIdBody = MultipartBody.Part.createFormData("conversationId", id)
                        mediaApiService.uploadVoiceNote(body, convIdBody)
                    }

                    if (response.success && response.data != null) {
                        val url = response.data.url
                        val metadata = gson.toJson(mapOf("durationSeconds" to durationSeconds))
                        chatRepository.sendMessage(id, MessageType.VOICE, "Voice note", url, metadata)
                        hustleAnalytics.logVoiceNoteSent(id, durationSeconds)
                        file.delete()
                    } else {
                        _uiState.update { it.copy(error = response.message) }
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Failed to upload voice note")
                    _uiState.update { it.copy(error = e.userFriendlyMessage("Failed to upload voice note")) }
                } finally {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }

        fun sendImageMessage(imageBytes: ByteArray) {
            val id = conversationId ?: return
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true) }
                try {
                    val response = withContext(ioDispatcher) {
                        val requestFile = imageBytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
                        val fileName = "chat_img_${System.currentTimeMillis()}.jpg"
                        val body = MultipartBody.Part.createFormData("file", fileName, requestFile)
                        val typeBody = MultipartBody.Part.createFormData("type", "chat")
                        val entityIdBody = MultipartBody.Part.createFormData("entityId", id)
                        mediaApiService.uploadImage(body, typeBody, entityIdBody)
                    }

                    if (response.success && response.data != null) {
                        val url = response.data.url
                        chatRepository.sendMessage(id, MessageType.IMAGE, "", url)
                    } else {
                        _uiState.update { it.copy(error = response.message) }
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Failed to upload chat image")
                    _uiState.update { it.copy(error = e.userFriendlyMessage("Failed to upload chat image")) }
                } finally {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }

        fun sendLocationMessage(
            lat: Double,
            lng: Double,
            label: String,
        ) {
            val id = conversationId ?: return
            viewModelScope.launch {
                val metadata = gson.toJson(mapOf("lat" to lat, "lng" to lng, "label" to label))
                chatRepository.sendMessage(
                    conversationId = id,
                    type = MessageType.LOCATION,
                    content = "Location: $label",
                    mediaUrl = null,
                    metadata = metadata,
                )
            }
        }

        fun sendServiceCardMessage(
            serviceId: String,
            title: String,
            priceRange: String,
            category: String = "",
            providerName: String = "",
        ) {
            val id = conversationId ?: return
            viewModelScope.launch {
                val metadata = gson.toJson(
                    mapOf(
                        "serviceId" to serviceId,
                        "title" to title,
                        "priceRange" to priceRange,
                        "category" to category,
                        "providerName" to providerName,
                    ),
                )
                chatRepository.sendMessage(
                    conversationId = id,
                    type = MessageType.SERVICE_CARD,
                    content = title,
                    mediaUrl = null,
                    metadata = metadata,
                )
            }
        }

        /**
         * Called from the screen whenever the text input changes.
         * Emits to the debounce pipeline — 500ms after the last keystroke it sends
         * isTyping=true. A 3-second auto-clear is also scheduled.
         */
        fun onTypingChanged(text: String) {
            val isTyping = text.isNotBlank()
            typingClearJob?.cancel()
            viewModelScope.launch {
                typingEvents.emit(isTyping)
            }
            if (isTyping) {
                typingClearJob = viewModelScope.launch {
                    delay(TYPING_CLEAR_TIMEOUT_MS)
                    sendTypingIndicator(false)
                }
            }
        }

        fun sendTypingIndicator(isTyping: Boolean) {
            val id = conversationId ?: return
            viewModelScope.launch {
                try {
                    chatWebSocketService.sendTypingIndicator(
                        TypingIndicator(
                            conversationId = id,
                            senderId = "", // Filled by server
                            isTyping = isTyping,
                        ),
                    )
                } catch (e: Exception) {
                    // Ignore WebSocket typing errors
                }
            }
        }

        fun playVoice(url: String) {
            voicePlayer.play(url)
        }

        /** Cycles the playback speed: 1.0x → 1.5x → 2.0x → 1.0x. */
        fun toggleVoicePlaybackSpeed() {
            voicePlayer.toggleSpeed()
        }

        fun clearError() {
            _uiState.update { it.copy(error = null) }
        }

        public override fun onCleared() {
            super.onCleared()
            initializeJob?.cancel()
            messagesJob?.cancel()
            webSocketJob?.cancel()
            presenceJob?.cancel()
            typingClearJob?.cancel()
            viewModelScope.coroutineContext.cancelChildren()

            try {
                chatRepository.setActiveConversation(null)
                voicePlayer.release()
            } catch (e: Throwable) {
                // Ignore in test environment
            }
        }

        fun toggleSearch() {
            _uiState.update { state ->
                if (state.isSearchActive) {
                    state.copy(
                        isSearchActive = false,
                        searchQuery = "",
                        searchResults = emptyList(),
                        searchResultIndex = 0,
                    )
                } else {
                    state.copy(isSearchActive = true)
                }
            }
        }

        fun onChatSearchQueryChanged(query: String) {
            _uiState.update { state ->
                val trimmed = query.trim()
                val results = if (trimmed.isBlank()) {
                    emptyList()
                } else {
                    state.messages.reversed().mapIndexedNotNull { idx, msg ->
                        if (msg.content.contains(trimmed, ignoreCase = true)) idx else null
                    }
                }
                state.copy(
                    searchQuery = query,
                    searchResults = results,
                    searchResultIndex = 0,
                )
            }
        }

        fun searchNavigate(direction: Int) {
            _uiState.update { state ->
                if (state.searchResults.isEmpty()) return@update state
                val newIdx = (state.searchResultIndex + direction)
                    .coerceIn(0, state.searchResults.size - 1)
                state.copy(searchResultIndex = newIdx)
            }
        }

        private companion object {
            /** Minimum quiet period before a typing=true event is sent to the server. */
            const val TYPING_DEBOUNCE_MS = 500L

            /** How long after the last keystroke the typing indicator is auto-cleared. */
            const val TYPING_CLEAR_TIMEOUT_MS = 3_000L
        }
    }

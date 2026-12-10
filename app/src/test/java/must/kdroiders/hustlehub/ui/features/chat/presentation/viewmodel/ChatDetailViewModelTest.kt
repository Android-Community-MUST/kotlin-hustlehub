package must.kdroiders.hustlehub.ui.features.chat.presentation.viewmodel

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import must.kdroiders.hustlehub.core.network.ConnectivityObserver
import must.kdroiders.hustlehub.core.security.KeyExchangeHandler
import must.kdroiders.hustlehub.core.telemetry.HustleAnalytics
import must.kdroiders.hustlehub.core.telemetry.HustleCrashlytics
import must.kdroiders.hustlehub.ui.features.chat.data.local.dao.ConversationDao
import must.kdroiders.hustlehub.ui.features.chat.data.remote.ChatWebSocketService
import must.kdroiders.hustlehub.ui.features.chat.domain.model.Conversation
import must.kdroiders.hustlehub.ui.features.chat.domain.repository.ChatRepository
import must.kdroiders.hustlehub.ui.features.media.data.remote.MediaApiService
import must.kdroiders.hustlehub.ui.features.profile.domain.model.User
import must.kdroiders.hustlehub.ui.features.profile.domain.repository.UserRepository
import must.kdroiders.hustlehub.ui.features.service.domain.repository.ServiceRepository
import must.kdroiders.hustlehub.ui.features.service.domain.usecase.CheckDuplicateReviewUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ChatDetailViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var context: Context
    private lateinit var chatRepository: ChatRepository
    private lateinit var chatWebSocketService: ChatWebSocketService
    private lateinit var mediaApiService: MediaApiService
    private lateinit var conversationDao: ConversationDao
    private lateinit var serviceRepository: ServiceRepository
    private lateinit var checkDuplicateReviewUseCase: CheckDuplicateReviewUseCase
    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var firebaseUser: FirebaseUser
    private lateinit var userRepository: UserRepository
    private lateinit var keyExchangeHandler: KeyExchangeHandler
    private lateinit var connectivityObserver: ConnectivityObserver
    private lateinit var hustleAnalytics: HustleAnalytics
    private lateinit var hustleCrashlytics: HustleCrashlytics
    private lateinit var viewModel: ChatDetailViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        context = mockk(relaxed = true)
        chatRepository = mockk(relaxed = true)
        coEvery { chatRepository.loadMessageHistory(any(), any()) } returns Result.success(true)
        coEvery { chatRepository.getOrCreateConversation(any(), any()) } returns Result.failure(RuntimeException("Not stubbed"))
        coEvery { chatRepository.resendUnsyncedMessages() } returns Result.success(Unit)
        chatWebSocketService = mockk(relaxed = true)
        mediaApiService = mockk(relaxed = true)
        conversationDao = mockk(relaxed = true)
        serviceRepository = mockk(relaxed = true)
        coEvery { serviceRepository.getServiceById(any()) } returns Result.failure(RuntimeException("Not stubbed"))
        checkDuplicateReviewUseCase = mockk(relaxed = true)
        coEvery { checkDuplicateReviewUseCase(any()) } returns Result.success(false)
        firebaseAuth = mockk(relaxed = true)
        firebaseUser = mockk(relaxed = true) {
            every { uid } returns "current-user-1"
        }
        every { firebaseAuth.currentUser } returns firebaseUser
        userRepository = mockk(relaxed = true)
        keyExchangeHandler = mockk(relaxed = true)
        connectivityObserver = mockk(relaxed = true) {
            every { isConnected } returns flowOf(true)
        }
        hustleAnalytics = mockk(relaxed = true)
        hustleCrashlytics = mockk(relaxed = true)

        viewModel = ChatDetailViewModel(
            context = context,
            chatRepository = chatRepository,
            chatWebSocketService = chatWebSocketService,
            mediaApiService = mediaApiService,
            conversationDao = conversationDao,
            serviceRepository = serviceRepository,
            checkDuplicateReviewUseCase = checkDuplicateReviewUseCase,
            firebaseAuth = firebaseAuth,
            userRepository = userRepository,
            keyExchangeHandler = keyExchangeHandler,
            connectivityObserver = connectivityObserver,
            hustleAnalytics = hustleAnalytics,
            hustleCrashlytics = hustleCrashlytics,
        ).apply {
            ioDispatcher = testDispatcher
        }
    }

    @After
    fun tearDown() {
        viewModel.onCleared()
        Dispatchers.resetMain()
    }

    @Test
    fun `initial uiState has default values`() =
        runTest {
            val state = viewModel.uiState.value
            assertTrue(state.messages.isEmpty())
            assertFalse(state.isTyping)
            assertFalse(state.isLoading)
        }

    @Test
    fun `sendTypingIndicator sends websocket event`() =
        runTest {
            viewModel.initialize(conversationId = "conv-1")
            testScheduler.advanceUntilIdle()
            viewModel.sendTypingIndicator(true)
            testScheduler.advanceUntilIdle()

            coVerify { chatWebSocketService.sendTypingIndicator(any()) }
        }

    @Test
    fun `blockUser delegates target user ID to userRepository`() =
        runTest {
            coEvery { userRepository.blockUser("conv-1") } returns Result.success(Unit)

            viewModel.initialize(
                conversationId = "conv-1",
            )
            testScheduler.advanceUntilIdle()

            var callbackCalled = false
            viewModel.blockUser {
                callbackCalled = true
            }
            testScheduler.advanceUntilIdle()

            coVerify { userRepository.blockUser("conv-1") }
            assertTrue(callbackCalled)
        }

    @Test
    fun `loadOlderMessages updates currentHistoryPage and hasMoreHistory`() =
        runTest {
            coEvery { chatRepository.loadMessageHistory("conv-1", 1) } returns Result.success(true)

            viewModel.initialize(conversationId = "conv-1")
            testScheduler.advanceUntilIdle()
            viewModel.loadOlderMessages()
            testScheduler.advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(1, state.currentHistoryPage)
            assertTrue(state.hasMoreHistory)
            assertFalse(state.isLoadingOlderMessages)
        }

    @Test
    fun `toggleSearch toggles search state and resets search fields`() =
        runTest {
            assertFalse(viewModel.uiState.value.isSearchActive)

            viewModel.toggleSearch()
            assertTrue(viewModel.uiState.value.isSearchActive)

            viewModel.onChatSearchQueryChanged("hello")
            assertEquals("hello", viewModel.uiState.value.searchQuery)

            viewModel.toggleSearch()
            assertFalse(viewModel.uiState.value.isSearchActive)
            assertEquals("", viewModel.uiState.value.searchQuery)
            assertTrue(
                viewModel.uiState.value.searchResults
                    .isEmpty(),
            )
        }

    @Test
    fun `searchNavigate clamps index within search results bounds`() =
        runTest {
            viewModel.toggleSearch()
            // When results are empty, searchNavigate does not crash
            viewModel.searchNavigate(1)
            assertEquals(0, viewModel.uiState.value.searchResultIndex)
        }

    @Test
    fun `markServiceCompleted calls completeService without sending duplicate websocket message`() =
        runTest {
            io.mockk.coEvery { chatRepository.completeService("conv-123") } returns Result.success(Unit)

            viewModel.initialize(conversationId = "conv-123")
            testScheduler.advanceUntilIdle()

            viewModel.markServiceCompleted()
            testScheduler.advanceUntilIdle()

            io.mockk.coVerify(exactly = 1) { chatRepository.completeService("conv-123") }
            io.mockk.coVerify(exactly = 0) {
                chatRepository.sendMessage(
                    conversationId = any(),
                    type = must.kdroiders.hustlehub.ui.features.chat.domain.model.MessageType.SERVICE_COMPLETED,
                    content = any(),
                    mediaUrl = any(),
                    metadata = any(),
                )
            }
            assertTrue(viewModel.uiState.value.isServiceCompleted)
        }

    @Test
    fun `initialize resolves isCurrentUserProvider via backend UUID when Firebase UID differs`() =
        runTest {
            val providerUuid = "577dff50-be93-4892-9472-2c60cd2d2016"
            val serviceId = "df4ef27f-5c03-4340-ac7b-07cc01c76c1c"
            val cachedConv = must.kdroiders.hustlehub.ui.features.chat.data.local.entity.ConversationEntity(
                id = "conv-provider-1",
                otherUserId = "customer-uuid-1",
                otherUserName = "Customer",
                otherUserAvatar = null,
                serviceId = serviceId,
                lastMessage = null,
                lastMessageType = null,
                lastMessageAt = null,
                unreadCount = 0,
                createdAt = "2026-10-19T00:00:00Z",
            )
            val service = must.kdroiders.hustlehub.ui.features.service.domain.model.Service(
                id = serviceId,
                providerId = providerUuid,
                title = "Wi-Fi Setup",
            )
            val currentUserProfile = User(
                id = "current-user-1",
                uuid = providerUuid,
                name = "Provider Aldo",
            )

            coEvery { conversationDao.getById("conv-provider-1") } returns cachedConv
            coEvery { serviceRepository.getServiceById(serviceId) } returns Result.success(service)
            coEvery { userRepository.getUserProfile("current-user-1") } returns Result.success(currentUserProfile)

            viewModel.initialize(conversationId = "conv-provider-1")
            testScheduler.advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isCurrentUserProvider)
            assertEquals(serviceId, viewModel.uiState.value.resolvedServiceId)
            assertEquals("Wi-Fi Setup", viewModel.uiState.value.resolvedServiceTitle)
        }

    @Test
    fun `initialize with firebaseUid resolves backend user UUID before calling getOrCreateConversation`() =
        runTest {
            val firebaseUid = "firebase-user-abc-123"
            val resolvedUuid = "123e4567-e89b-12d3-a456-426614174000"
            val mockUser = User(
                id = firebaseUid,
                uuid = resolvedUuid,
                name = "Test Provider",
            )
            val mockConversation = Conversation(
                id = "conv-resolved-123",
                otherUserId = resolvedUuid,
                otherUserName = "Test Provider",
                otherUserAvatar = null,
                serviceId = null,
                lastMessage = null,
                lastMessageType = null,
                lastMessageAt = null,
                unreadCount = 0,
                createdAt = "2026-10-19T00:00:00Z",
            )

            coEvery { conversationDao.getById(firebaseUid) } returns null
            coEvery { conversationDao.getById("conv-resolved-123") } returns null
            coEvery { userRepository.getProviderProfile(firebaseUid) } returns Result.success(mockUser)
            coEvery { chatRepository.getOrCreateConversation(resolvedUuid, null) } returns Result.success(mockConversation)

            viewModel.initialize(conversationId = firebaseUid)
            testScheduler.advanceUntilIdle()

            coVerify(exactly = 1) { userRepository.getProviderProfile(firebaseUid) }
            coVerify(exactly = 1) { chatRepository.getOrCreateConversation(resolvedUuid, null) }
            assertEquals(resolvedUuid, viewModel.uiState.value.otherUserId)
        }
}

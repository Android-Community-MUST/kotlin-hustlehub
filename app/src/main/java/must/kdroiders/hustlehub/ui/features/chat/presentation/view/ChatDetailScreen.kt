package must.kdroiders.hustlehub.ui.features.chat.presentation.view

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import must.kdroiders.hustlehub.R
import must.kdroiders.hustlehub.core.notification.ActiveConversationTracker
import must.kdroiders.hustlehub.core.ui.TestTags
import must.kdroiders.hustlehub.core.utils.ImageCompressor
import must.kdroiders.hustlehub.core.utils.createTempCameraFile
import must.kdroiders.hustlehub.core.utils.saveImageToGallery
import must.kdroiders.hustlehub.sharedComposables.HustleBackButton
import must.kdroiders.hustlehub.sharedComposables.HustleScaffold
import must.kdroiders.hustlehub.ui.features.chat.domain.model.Message
import must.kdroiders.hustlehub.ui.features.chat.domain.model.MessageType
import must.kdroiders.hustlehub.ui.features.chat.presentation.audio.VoiceRecorder
import must.kdroiders.hustlehub.ui.features.chat.presentation.components.ChatEncryptionBanner
import must.kdroiders.hustlehub.ui.features.chat.presentation.components.ChatLocationPickerSheet
import must.kdroiders.hustlehub.ui.features.chat.presentation.components.DateSeparator
import must.kdroiders.hustlehub.ui.features.chat.presentation.components.MessageBubble
import must.kdroiders.hustlehub.ui.features.chat.presentation.components.ServiceCompletionCard
import must.kdroiders.hustlehub.ui.features.chat.presentation.viewmodel.ChatDetailViewModel
import must.kdroiders.hustlehub.ui.features.report.presentation.ReportDialog
import must.kdroiders.hustlehub.ui.features.service.presentation.view.components.FullScreenImageViewer
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private data class MessageDisplayMeta(
    val showDateSeparator: Boolean,
    val isGroupedWithNext: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatDetailScreen(
    conversationId: String,
    onBackClick: () -> Unit,
    onNavigateToServiceDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
    serviceId: String? = null,
    serviceTitle: String? = null,
    serviceCategory: String? = null,
    servicePriceRange: String? = null,
    providerName: String? = null,
    onNavigateToWriteReview: ((serviceId: String, providerId: String) -> Unit)? = null,
    chatDetailViewModel: ChatDetailViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val state by chatDetailViewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var textInput by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var recordingDurationSeconds by remember { mutableIntStateOf(0) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var showLocationPickerSheet by remember { mutableStateOf(false) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    // Fullscreen image viewer
    var selectedImageUrl by remember { mutableStateOf<String?>(null) }
    // Save-to-gallery bottom sheet
    var imageToSave by remember { mutableStateOf<String?>(null) }
    var messageToReport by remember { mutableStateOf<Message?>(null) }
    var showCompleteConfirmDialog by remember { mutableStateOf(false) }

    val voiceRecorder = remember { VoiceRecorder(context) }

    DisposableEffect(conversationId) {
        ActiveConversationTracker.activeConversationId = conversationId
        onDispose {
            if (ActiveConversationTracker.activeConversationId == conversationId) {
                ActiveConversationTracker.activeConversationId = null
            }
        }
    }

    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    var currentUserLocation by remember { mutableStateOf<Location?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            showLocationPickerSheet = true
        } else {
            Toast.makeText(context, "Location permission denied. Cannot share location.", Toast.LENGTH_SHORT).show()
        }
    }

    val requestLocationAndShare: () -> Unit = {
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFineLocation || hasCoarseLocation) {
            showLocationPickerSheet = true
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    LaunchedEffect(Unit) {
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFineLocation || hasCoarseLocation) {
            try {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        currentUserLocation = location
                    }
                }
            } catch (e: SecurityException) {
                // Ignore
            }
        }
    }

    // Initialize the conversation when screen loads or ID changes
    LaunchedEffect(conversationId) {
        chatDetailViewModel.initialize(
            conversationId = conversationId,
            serviceId = serviceId,
            serviceTitle = serviceTitle,
            serviceCategory = serviceCategory,
            servicePriceRange = servicePriceRange,
            providerName = providerName,
        )
    }

    // Show errors in snackbar
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            chatDetailViewModel.clearError()
        }
    }

    val reversedMessages = remember(state.messages) { state.messages.reversed() }
    var prevMessageCount by remember { mutableIntStateOf(0) }
    var unreadCountWhileScrolledUp by remember { mutableIntStateOf(0) }

    val isNearBottom by remember {
        derivedStateOf { listState.firstVisibleItemIndex <= 1 }
    }

    LaunchedEffect(isNearBottom) {
        if (isNearBottom) {
            unreadCountWhileScrolledUp = 0
        }
    }

    // Smart auto-scroll: instantly snap on initial load; smooth scroll if near bottom or sent by current user
    LaunchedEffect(state.messages.size) {
        val currentCount = state.messages.size
        if (currentCount == 0) return@LaunchedEffect

        if (prevMessageCount == 0) {
            listState.scrollToItem(0)
        } else if (currentCount > prevMessageCount) {
            val newCount = currentCount - prevMessageCount
            val latestMessage = reversedMessages.firstOrNull()
            val isSentByMe = latestMessage != null &&
                (latestMessage.senderId != state.otherUserId || latestMessage.id.startsWith("temp_"))

            if (isSentByMe || isNearBottom) {
                unreadCountWhileScrolledUp = 0
                listState.animateScrollToItem(0)
            } else {
                unreadCountWhileScrolledUp += newCount
            }
        }
        prevMessageCount = currentCount
    }

    val shouldLoadOlderMessages by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 5 && state.hasMoreHistory && !state.isLoadingOlderMessages
        }
    }

    LaunchedEffect(shouldLoadOlderMessages) {
        if (shouldLoadOlderMessages) {
            chatDetailViewModel.loadOlderMessages()
        }
    }

    LaunchedEffect(state.searchResultIndex, state.searchResults) {
        val targetIdx = state.searchResults.getOrNull(state.searchResultIndex)
        if (targetIdx != null) {
            listState.animateScrollToItem(targetIdx)
        }
    }

    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(state.isSearchActive) {
        if (state.isSearchActive) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    // Typing indicator: delegate to ViewModel which owns debounce + auto-clear logic
    // (no LaunchedEffect needed — the screen just forwards raw onChange events)

    val compressAndSendImage: (Uri) -> Unit = { uri ->
        scope.launch {
            try {
                val bytes = ImageCompressor.compressImage(context, uri)
                if (bytes != null) {
                    chatDetailViewModel.sendImageMessage(bytes)
                } else {
                    Toast.makeText(context, "Failed to compress image", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Gallery image picker — compresses before upload
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        uri?.let(compressAndSendImage)
    }

    // Camera capture state — holds the temp file URI until capture completes
    var cameraImageUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        if (success) {
            cameraImageUri?.let(compressAndSendImage)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val tempFile = createTempCameraFile(context)
            if (tempFile != null) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    tempFile,
                )
                cameraImageUri = uri
                cameraLauncher.launch(uri)
            }
        } else {
            Toast.makeText(context, "Camera permission is required", Toast.LENGTH_SHORT).show()
        }
    }

    // Audio permission launcher
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            isRecording = true
            recordingDurationSeconds = 0
            recordingFile = voiceRecorder.startRecording(conversationId)
        } else {
            Toast.makeText(context, "Microphone permission is required to record voice notes", Toast.LENGTH_SHORT).show()
        }
    }

    // Timer for voice note recording
    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                delay(1000)
                recordingDurationSeconds++
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) {
                voiceRecorder.cancelRecording()
            }
        }
    }

    // Location picker sheet (WhatsApp style)
    if (showLocationPickerSheet) {
        ChatLocationPickerSheet(
            onDismiss = { showLocationPickerSheet = false },
            onLocationSelected = { lat, lng, label ->
                chatDetailViewModel.sendLocationMessage(lat, lng, label)
                showLocationPickerSheet = false
            },
        )
    }

    // Fullscreen image viewer — opens when user taps a chat image bubble
    selectedImageUrl?.let { url ->
        FullScreenImageViewer(
            imageUrls = listOf(url),
            initialIndex = 0,
            onDismiss = { selectedImageUrl = null },
        )
    }

    // Save-to-gallery bottom sheet — opens on long-press of a chat image bubble
    imageToSave?.let { url ->
        ModalBottomSheet(
            onDismissRequest = { imageToSave = null },
            sheetState = rememberModalBottomSheetState(),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp),
            ) {
                Text(
                    text = stringResource(R.string.chat_image_options_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            imageToSave = null
                            scope.launch { saveImageToGallery(context, url) }
                        }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = stringResource(R.string.chat_save_to_gallery),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(stringResource(R.string.chat_save_to_gallery), fontWeight = FontWeight.Medium)
                        Text(
                            text = stringResource(R.string.chat_save_to_gallery_desc),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    HustleScaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (state.isSearchActive) {
                        TextField(
                            value = state.searchQuery,
                            onValueChange = chatDetailViewModel::onChatSearchQueryChanged,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.chat_search_in_conversation),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (state.searchResults.isNotEmpty()) {
                                        chatDetailViewModel.searchNavigate(1)
                                    }
                                },
                            ),
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { chatDetailViewModel.onChatSearchQueryChanged("") }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.cd_close_search),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            textStyle = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester),
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { heading() },
                        ) {
                            // User Avatar with online indicator dot
                            Box {
                                if (!state.otherUserAvatar.isNullOrBlank()) {
                                    AsyncImage(
                                        model = state.otherUserAvatar,
                                        contentDescription = stringResource(R.string.cd_avatar_format, state.otherUserName),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                            .clearAndSetSemantics { },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val firstLetter = state.otherUserName.firstOrNull()?.uppercase() ?: "?"
                                        Text(
                                            text = firstLetter,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                // Online presence dot
                                if (state.isOtherUserOnline) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.background)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.tertiary),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Name and typing/presence status line
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = state.otherUserName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                val lastSeenAt = state.otherUserLastSeenAt
                                val subtitle = when {
                                    state.isTyping -> stringResource(R.string.chat_status_typing)
                                    state.isOtherUserOnline -> stringResource(R.string.chat_status_online)
                                    lastSeenAt != null ->
                                        stringResource(R.string.chat_status_last_seen_format, formatLastSeen(lastSeenAt))
                                    else -> stringResource(R.string.chat_status_offline)
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (state.isTyping || state.isOtherUserOnline) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    },
                                    fontWeight = if (state.isTyping || state.isOtherUserOnline) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    if (state.isSearchActive) {
                        IconButton(onClick = { chatDetailViewModel.toggleSearch() }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_close_search),
                            )
                        }
                    } else {
                        HustleBackButton(onClick = onBackClick)
                    }
                },
                actions = {
                    if (!state.isSearchActive) {
                        IconButton(onClick = { chatDetailViewModel.toggleSearch() }) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.cd_open_search),
                            )
                        }
                    } else if (state.searchResults.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.chat_search_result_format,
                                state.searchResultIndex + 1,
                                state.searchResults.size,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        IconButton(
                            onClick = { chatDetailViewModel.searchNavigate(-1) },
                            enabled = state.searchResultIndex > 0,
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_search_prev_result),
                            )
                        }
                        IconButton(
                            onClick = { chatDetailViewModel.searchNavigate(1) },
                            enabled = state.searchResultIndex < state.searchResults.size - 1,
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_search_next_result),
                                modifier = Modifier.scale(-1f),
                            )
                        }
                    }

                    if (!state.isSearchActive && state.isCurrentUserProvider && !state.isServiceCompleted) {
                        IconButton(onClick = { showCompleteConfirmDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = stringResource(R.string.chat_mark_as_complete),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    var showMenu by remember { mutableStateOf(false) }
                    var showBlockDialog by remember { mutableStateOf(false) }
                    var showReportDialog by remember { mutableStateOf(false) }

                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_report_user)) },
                                onClick = {
                                    showMenu = false
                                    showReportDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_block_user), color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMenu = false
                                    showBlockDialog = true
                                },
                            )
                        }
                    }

                    if (showReportDialog) {
                        ReportDialog(
                            targetId = state.otherUserId,
                            targetType = "user",
                            onDismiss = { showReportDialog = false },
                        )
                    }

                    if (showBlockDialog) {
                        val blockedUserName = state.otherUserName.ifBlank { "User" }
                        val userBlockedToast = stringResource(R.string.chat_user_blocked_toast)
                        AlertDialog(
                            onDismissRequest = { showBlockDialog = false },
                            title = { Text(stringResource(R.string.chat_block_user_title_format, blockedUserName)) },
                            text = { Text(stringResource(R.string.chat_block_user_desc)) },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        showBlockDialog = false
                                        chatDetailViewModel.blockUser {
                                            Toast.makeText(context, userBlockedToast, Toast.LENGTH_SHORT).show()
                                            onBackClick()
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.action_block), color = MaterialTheme.colorScheme.error)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showBlockDialog = false }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier,
    ) { innerPadding ->
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val navBottom = innerPadding.calculateBottomPadding()
        val effectiveBottomPadding = maxOf(navBottom, imeBottom)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    bottom = effectiveBottomPadding,
                ),
        ) {
            // Mark as complete banner for provider when service not yet marked complete
            if (state.isCurrentUserProvider && !state.isServiceCompleted) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                        .clickable(role = Role.Button) { showCompleteConfirmDialog = true }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null, // decorative
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.chat_service_finished_prompt),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = stringResource(R.string.chat_mark_as_complete),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (showCompleteConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showCompleteConfirmDialog = false },
                    title = { Text(stringResource(R.string.chat_mark_complete_confirm_title)) },
                    text = { Text(stringResource(R.string.chat_mark_complete_confirm_body)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showCompleteConfirmDialog = false
                                chatDetailViewModel.markServiceCompleted()
                            },
                        ) {
                            Text(stringResource(R.string.chat_mark_as_complete))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCompleteConfirmDialog = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                )
            }

            // Service completion review prompt card for customer
            val activeServiceId = state.resolvedServiceId ?: serviceId
            val activeServiceTitle = state.resolvedServiceTitle ?: serviceTitle
            val activeProviderId = state.otherUserId
            if (!state.isCurrentUserProvider &&
                state.isServiceCompleted &&
                !state.hasReviewedService &&
                !activeServiceId.isNullOrBlank() &&
                onNavigateToWriteReview != null
            ) {
                ServiceCompletionCard(
                    providerName = state.otherUserName,
                    serviceTitle = activeServiceTitle,
                    onWriteReviewClick = { onNavigateToWriteReview(activeServiceId, activeProviderId) },
                    modifier = Modifier.padding(16.dp),
                )
            }

            // Messages list (reversed so it starts at the bottom)
            val cannotOpenMapToast = stringResource(R.string.chat_cannot_open_map)

            // Precompute date separators and grouping once per list update to keep fling scrolling at 120fps
            val messageDisplayMetaList = remember(reversedMessages) {
                reversedMessages.mapIndexed { index, message ->
                    val prevMessage = if (index < reversedMessages.size - 1) reversedMessages[index + 1] else null
                    val showDateSeparator = if (prevMessage == null) {
                        true
                    } else {
                        try {
                            val currentInstant = Instant.parse(message.timestamp)
                            val prevInstant = Instant.parse(prevMessage.timestamp)
                            val currentDate = currentInstant.atZone(ZoneId.systemDefault()).toLocalDate()
                            val prevDate = prevInstant.atZone(ZoneId.systemDefault()).toLocalDate()
                            ChronoUnit.DAYS.between(prevDate, currentDate) > 0
                        } catch (_: Exception) {
                            false
                        }
                    }

                    val nextMessage = if (index > 0) reversedMessages[index - 1] else null
                    val isGroupedWithNext = nextMessage != null &&
                        nextMessage.senderId == message.senderId &&
                        try {
                            val currentInstant = Instant.parse(message.timestamp)
                            val nextInstant = Instant.parse(nextMessage.timestamp)
                            Duration.between(currentInstant, nextInstant).abs().toMinutes() < 2
                        } catch (_: Exception) {
                            false
                        }

                    MessageDisplayMeta(
                        showDateSeparator = showDateSeparator,
                        isGroupedWithNext = isGroupedWithNext,
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    itemsIndexed(
                        items = reversedMessages,
                        key = { _, msg -> msg.id },
                        contentType = { _, msg -> msg.type },
                    ) { index, message ->
                        val isSelf = message.senderId != state.otherUserId || message.id.startsWith("temp_")
                        val meta = messageDisplayMetaList.getOrNull(index)
                        val showDateSeparator = meta?.showDateSeparator ?: false
                        val isGroupedWithNext = meta?.isGroupedWithNext ?: false
                        val currentMatchIndex = state.searchResults.getOrNull(state.searchResultIndex)
                        val isSearchMatch = state.isSearchActive && currentMatchIndex == index

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (showDateSeparator) {
                                DateSeparator(dateString = message.timestamp)
                            }

                            MessageBubble(
                                message = message,
                                isCurrentUser = isSelf,
                                playerState = state.playerState,
                                currentUserLocation = currentUserLocation,
                                onVoicePlayClick = chatDetailViewModel::playVoice,
                                onVoiceSpeedToggle = chatDetailViewModel::toggleVoicePlaybackSpeed,
                                modifier = Modifier.testTag(TestTags.MESSAGE_BUBBLE),
                                onLocationClick = { lat, lng, label ->
                                    val mapUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($label)")
                                    val intent = Intent(Intent.ACTION_VIEW, mapUri)
                                    try {
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, cannotOpenMapToast, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onServiceCardClick = onNavigateToServiceDetail,
                                onImageClick = { url -> selectedImageUrl = url },
                                onImageLongClick = { url -> imageToSave = url },
                                onReply = chatDetailViewModel::startReplying,
                                onDeleteForMe = { msg -> chatDetailViewModel.deleteMessageForMe(msg.id) },
                                onDeleteForEveryone = { msg -> chatDetailViewModel.deleteMessageForEveryone(msg.id) },
                                onReportMessage = { msg -> messageToReport = msg },
                                onRetry = { msgId -> chatDetailViewModel.onRetryMessage(msgId) },
                                isOtherUserOnline = state.isOtherUserOnline,
                                isGroupedWithNext = isGroupedWithNext,
                                isSearchMatch = isSearchMatch,
                            )
                        }
                    }

                    if (state.isLoadingOlderMessages) {
                        item(key = "load_older_indicator") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                LinearWavyProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(0.35f),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    item(key = "chat_e2ee_security_banner") {
                        ChatEncryptionBanner()
                    }
                }

                if (state.isLoading) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    )
                }

                // Floating "Scroll to Bottom" button (WhatsApp / Telegram style)
                val showScrollToBottom by remember {
                    derivedStateOf { listState.firstVisibleItemIndex > 1 }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToBottom,
                    enter = scaleIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = scaleOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp),
                ) {
                    Box {
                        Surface(
                            onClick = {
                                unreadCountWhileScrolledUp = 0
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.95f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.chat_scroll_to_bottom),
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        if (unreadCountWhileScrolledUp > 0) {
                            Badge(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 1.dp, end = 1.dp),
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ) {
                                Text(
                                    text = if (unreadCountWhileScrolledUp > 99) "99+" else unreadCountWhileScrolledUp.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }

            val chatMotionScheme = MaterialTheme.motionScheme
            AnimatedVisibility(
                visible = state.isTyping,
                enter = expandVertically(chatMotionScheme.fastSpatialSpec()) + fadeIn(chatMotionScheme.fastEffectsSpec()),
                exit = shrinkVertically(chatMotionScheme.fastSpatialSpec()) + fadeOut(chatMotionScheme.fastEffectsSpec()),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(
                                RoundedCornerShape(
                                    topStart = 20.dp,
                                    topEnd = 20.dp,
                                    bottomStart = 4.dp,
                                    bottomEnd = 20.dp,
                                ),
                            ).background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        TypingIndicatorDots(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            AnimatedVisibility(
                visible = showAttachmentMenu,
                enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(vertical = 12.dp, horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    AttachmentOption(
                        icon = Icons.Default.Image,
                        label = stringResource(R.string.chat_attach_gallery),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            showAttachmentMenu = false
                        },
                    )
                    AttachmentOption(
                        icon = Icons.Filled.CameraAlt,
                        label = stringResource(R.string.chat_attach_camera),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = {
                            showAttachmentMenu = false
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                val tempFile = createTempCameraFile(context)
                                if (tempFile != null) {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        tempFile,
                                    )
                                    cameraImageUri = uri
                                    cameraLauncher.launch(uri)
                                }
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                    )
                    AttachmentOption(
                        icon = Icons.Default.LocationOn,
                        label = stringResource(R.string.chat_attach_location),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = {
                            showAttachmentMenu = false
                            requestLocationAndShare()
                        },
                    )
                }
            }

            AnimatedVisibility(
                visible = state.isCurrentUserProvider,
                enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                val quickReplies = listOf(
                    "Hi! I'm available",
                    "Can we schedule a time?",
                    "What style do you prefer?",
                    "I'm currently busy, back later",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickReplies.forEach { reply ->
                        SuggestionChip(
                            onClick = {
                                chatDetailViewModel.sendTextMessage(reply)
                            },
                            label = {
                                Text(
                                    text = reply,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            border = SuggestionChipDefaults.suggestionChipBorder(
                                enabled = true,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                            ),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state.replyingToMessage != null,
                enter = slideInVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { -it } + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { -it } + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                val replyingTo = state.replyingToMessage
                if (replyingTo != null) {
                    val replyText = when (replyingTo.type) {
                        MessageType.VOICE -> stringResource(R.string.chat_type_voice_note)
                        MessageType.IMAGE -> stringResource(R.string.chat_type_photo)
                        MessageType.LOCATION -> stringResource(R.string.chat_type_location)
                        MessageType.SERVICE_CARD -> stringResource(R.string.chat_type_service_shared)
                        else -> replyingTo.content
                    }
                    val senderName = if (replyingTo.senderId == state.currentUserId) {
                        stringResource(R.string.chat_you)
                    } else {
                        state.otherUserName
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Left vertical accent line
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(36.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.chat_replying_to_format, senderName),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = replyText ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                            )
                        }
                        IconButton(
                            onClick = chatDetailViewModel::cancelReplying,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_cancel_reply),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Bottom input bar — flush against keyboard
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isRecording) {
                    // Recording voice note layout
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.Red),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.chat_recording_format, formatSeconds(recordingDurationSeconds)),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                        }

                        Row {
                            IconButton(
                                onClick = {
                                    voiceRecorder.cancelRecording()
                                    isRecording = false
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cancel,
                                    contentDescription = stringResource(R.string.action_cancel),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    val file = voiceRecorder.stopRecording()
                                    if (file != null && file.exists()) {
                                        chatDetailViewModel.sendVoiceNote(file, recordingDurationSeconds)
                                    }
                                    isRecording = false
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = stringResource(R.string.action_send),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                } else {
                    // Standard message typing layout
                    IconButton(
                        onClick = { showAttachmentMenu = !showAttachmentMenu },
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = stringResource(R.string.cd_attach),
                        )
                    }

                    TextField(
                        value = textInput,
                        onValueChange = { newText ->
                            textInput = newText
                            chatDetailViewModel.onTypingChanged(newText)
                        },
                        placeholder = { Text(stringResource(R.string.chat_type_message_hint)) },
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .testTag(TestTags.CHAT_INPUT_FIELD),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        singleLine = false,
                        maxLines = 5,
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    if (textInput.isBlank()) {
                        // Mic button
                        IconButton(
                            onClick = {
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED

                                if (hasPermission) {
                                    isRecording = true
                                    recordingDurationSeconds = 0
                                    recordingFile = voiceRecorder.startRecording(conversationId)
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = stringResource(R.string.cd_record_voice_note),
                            )
                        }
                    } else {
                        // Send text button
                        val sendInteractionSource = remember { MutableInteractionSource() }
                        val isSendPressed by sendInteractionSource.collectIsPressedAsState()
                        val sendScale by animateFloatAsState(
                            targetValue = if (isSendPressed) 0.8f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "send_scale",
                        )

                        IconButton(
                            onClick = {
                                chatDetailViewModel.sendTextMessage(textInput)
                                textInput = ""
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                            interactionSource = sendInteractionSource,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .scale(sendScale)
                                .testTag(TestTags.SEND_MESSAGE_BUTTON),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.action_send),
                            )
                        }
                    }
                }
            }

            messageToReport?.let { message ->
                ReportDialog(
                    targetId = message.id,
                    targetType = "message",
                    onDismiss = { messageToReport = null },
                )
            }
        }
    }
}

@Composable
private fun AttachmentOption(
    icon: ImageVector,
    label: String,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null, // decorative since label announces it
                tint = contentColor,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatSeconds(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
}

/**
 * Converts an ISO-8601 last-seen timestamp into a human-readable relative string.
 * Examples: "just now", "5 min ago", "2 hours ago", "3 days ago".
 */
private fun formatLastSeen(isoString: String): String {
    return try {
        val then = Instant.parse(isoString)
        val duration = Duration.between(then, Instant.now())
        when {
            duration.toMinutes() < 1L -> "just now"
            duration.toMinutes() < 60L -> "${duration.toMinutes()} min ago"
            duration.toHours() < 24L -> "${duration.toHours()} hour${if (duration.toHours() > 1L) "s" else ""} ago"
            else -> "${duration.toDays()} day${if (duration.toDays() > 1L) "s" else ""} ago"
        }
    } catch (e: Exception) {
        "a while ago"
    }
}

private const val TYPING_DOT_CYCLE_MS = 600
private const val TYPING_DOT_STAGGER_MS = 200

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TypingIndicatorDots(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val infiniteTransition = androidx.compose.animation.core
        .rememberInfiniteTransition(label = "typing_dots")
    val dotCount = 3

    val dotAnimations = (0 until dotCount).map { index ->
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = tween(durationMillis = TYPING_DOT_CYCLE_MS, delayMillis = index * TYPING_DOT_STAGGER_MS),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "dot_alpha_$index",
        )
    }

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        dotAnimations.forEach { anim ->
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.3f + (0.7f * anim.value)))
                    .offset(y = (-4).dp * anim.value),
            )
        }
    }
}

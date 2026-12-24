@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.md3chat.ui.chat

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.md3chat.AppViewModel
import com.md3chat.Draft
import com.md3chat.ModelsState
import com.md3chat.R
import com.md3chat.data.local.entity.ChatSessionEntity
import com.md3chat.data.local.entity.MessageEntity
import com.md3chat.data.local.entity.MessageRole
import com.md3chat.data.settings.AppSettings
import com.md3chat.data.settings.Pricing
import com.md3chat.ui.components.MarkdownContent
import com.md3chat.ui.components.ModelPicker
import com.md3chat.ui.components.TypingText
import com.md3chat.ui.components.liquidGlass
import com.md3chat.ui.components.parseMarkdown
import com.md3chat.data.ImageAttachments
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PICK_MIME_TYPES = arrayOf("text/*", "application/json", "application/octet-stream")
private const val MAX_ATTACHMENT_CHARS = 60_000

private data class Attachment(val name: String, val content: String)

@Composable
fun ChatScreen(
    viewModel: AppViewModel,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sessions by viewModel.sessions.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val activeId by viewModel.activeSessionId.collectAsState()
    val streaming by viewModel.streaming.collectAsState()
    val streamingMessageId by viewModel.streamingMessageId.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val models by viewModel.availableModels.collectAsState()
    val modelsState by viewModel.modelsState.collectAsState()
    val favorites by viewModel.favoriteModels.collectAsState()
    val draft by viewModel.draft.collectAsState()

    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val modelSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var attachment by remember { mutableStateOf<Attachment?>(null) }
    var imageDataUrl by remember { mutableStateOf<String?>(null) }
    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    var showModelSheet by rememberSaveable { mutableStateOf(false) }
    var modelQuery by rememberSaveable { mutableStateOf("") }
    var modelFilter by rememberSaveable { mutableStateOf("") }

    val settingsValue = settings ?: AppSettings()
    val glass = settingsValue.liquidGlassEnabled
    val totalCost = remember(messages) { messages.sumOf { it.cost } }
    val copiedMessage = stringResource(R.string.chat_copied)
    val shareSubject = stringResource(R.string.chat_share_subject)
    val exportSubject = sessions.firstOrNull { it.id == activeId }?.title ?: "MD3Chat"

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (content != null) {
                attachment = Attachment(displayName(context, uri), content.take(MAX_ATTACHMENT_CHARS))
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ImageAttachments.dataUrlFromUri(context, uri)?.let { imageDataUrl = it }
        }
    }

    val cameraPicker = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingPhotoFile
        pendingPhotoFile = null
        if (success && file != null) {
            ImageAttachments.dataUrlFromUri(context, Uri.fromFile(file))?.let { imageDataUrl = it }
            file.delete()
        } else {
            file?.delete()
        }
    }

    val takePhoto: () -> Unit = {
        val file = createCapturedPhotoFile(context)
        pendingPhotoFile = file
        cameraPicker.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
    }

    val scrollToBottom: () -> Unit = {
        if (messages.isNotEmpty()) scope.launch { listState.scrollToItem(messages.lastIndex) }
    }

    LaunchedEffect(messages.size, streamingMessageId) { scrollToBottom() }

    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                ChatDrawerContent(
                    sessions = sessions,
                    activeId = activeId,
                    totalCostLabel = formatCost(totalCost, settingsValue.currency),
                    onNewChat = {
                        viewModel.startNewChat()
                        scope.launch { drawerState.close() }
                    },
                    onSelectSession = { id ->
                        viewModel.openSession(id)
                        scope.launch { drawerState.close() }
                    },
                    onTogglePin = viewModel::togglePin,
                    onRename = viewModel::renameSession,
                    onDelete = viewModel::deleteSession,
                    onSettings = {
                        onOpenSettings()
                        scope.launch { drawerState.close() }
                    },
                    onAbout = {
                        onOpenAbout()
                        scope.launch { drawerState.close() }
                    },
                )
            }
        },
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    modifier = Modifier.liquidGlass(
                        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                        enabled = glass,
                    ),
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = if (glass) Color.Transparent else MaterialTheme.colorScheme.surface,
                    ),
                    title = {
                        ModelSelector(
                            current = settingsValue.model,
                            onClick = {
                                if (models.isEmpty() && modelsState != ModelsState.Loading) viewModel.loadModels()
                                showModelSheet = true
                            },
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = stringResource(R.string.cd_menu),
                            )
                        }
                    },
                    actions = {
                        if (totalCost > 0.0) {
                            Text(
                                text = formatCost(totalCost, settingsValue.currency),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.exportChat { markdown ->
                                    if (markdown.isNotBlank()) shareText(context, markdown, exportSubject, "text/markdown")
                                }
                            },
                            enabled = activeId != null && messages.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = stringResource(R.string.chat_export),
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = stringResource(R.string.chat_settings),
                            )
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (messages.isEmpty()) {
                    EmptyState(modifier = Modifier.weight(1f))
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = messages,
                            key = { it.id },
                            contentType = { it.role },
                        ) { message ->
                            MessageRow(
                                message = message,
                                isActiveStream = message.id == streamingMessageId,
                                streamingTextFlow = viewModel.streamingText,
                                currency = settingsValue.currency,
                                onCopyCode = { scope.launch { snackbarHostState.showSnackbar(copiedMessage) } },
                                onCopied = { scope.launch { snackbarHostState.showSnackbar(copiedMessage) } },
                                onShare = { shareText(context, it, shareSubject) },
                                onRegenerate = { viewModel.regenerate(message.id) },
                                onEdit = { viewModel.editAndResend(message.id) },
                                onContinue = { viewModel.continueGeneration() },
                                onStreamGrow = scrollToBottom,
                            )
                        }
                    }
                }

                InputBar(
                    isStreaming = streaming,
                    attachment = attachment,
                    imageDataUrl = imageDataUrl,
                    incomingDraft = draft,
                    glass = glass,
                    onSend = { text ->
                        viewModel.send(text, attachment?.name, attachment?.content, imageDataUrl)
                        attachment = null
                        imageDataUrl = null
                    },
                    onStop = viewModel::stopStreaming,
                    onTakePhoto = takePhoto,
                    onPickPhoto = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onPickFile = { filePicker.launch(PICK_MIME_TYPES) },
                    onClearAttachment = { attachment = null },
                    onClearImage = { imageDataUrl = null },
                    onDraftConsumed = viewModel::consumeDraft,
                )
            }
        }
    }

    if (showModelSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModelSheet = false },
            sheetState = modelSheetState,
        ) {
            ModelPicker(
                models = models,
                favorites = favorites,
                loading = modelsState == ModelsState.Loading,
                query = modelQuery,
                onQueryChange = { modelQuery = it },
                filter = modelFilter,
                onFilterChange = { modelFilter = it },
                onToggleFavorite = viewModel::toggleFavorite,
                onSelect = { id ->
                    viewModel.selectModel(id)
                    showModelSheet = false
                },
                onLoad = { viewModel.loadModels() },
                title = stringResource(R.string.chat_quick_model),
            )
        }
    }
}

@Composable
private fun MessageRow(
    message: MessageEntity,
    isActiveStream: Boolean,
    streamingTextFlow: StateFlow<String>,
    currency: String,
    onCopyCode: (String) -> Unit,
    onCopied: () -> Unit,
    onShare: (String) -> Unit,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit,
    onContinue: () -> Unit,
    onStreamGrow: () -> Unit,
) {
    val isUser = message.role == MessageRole.USER
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }

    val shape = if (isUser) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box {
            Surface(
                shape = shape,
                color = if (isUser) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuOpen = true
                        },
                    ),
            ) {
                when {
                    isUser -> Column(modifier = Modifier.padding(14.dp)) {
                        message.imageDataUrl?.let { url ->
                            val thumb by produceState<ImageBitmap?>(null, message.id) {
                                value = withContext(Dispatchers.Default) { ImageAttachments.thumbnail(url) }
                            }
                            thumb?.let { image ->
                                Image(
                                    bitmap = image,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .widthIn(max = 240.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                if (message.content.isNotBlank()) Spacer(Modifier.height(8.dp))
                            }
                        }
                        if (message.content.isNotBlank()) {
                            Text(
                                text = message.content,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    isActiveStream -> {
                        val streamingText by streamingTextFlow.collectAsState()
                        LaunchedEffect(streamingText) { onStreamGrow() }
                        TypingText(text = streamingText, modifier = Modifier.padding(14.dp))
                    }

                    else -> {
                        val blocks = remember(message.id, message.content) { parseMarkdown(message.content) }
                        Column(modifier = Modifier.padding(14.dp)) {
                            MarkdownContent(blocks = blocks, onCopyCode = onCopyCode)
                            if (message.truncated) {
                                TextButton(
                                    onClick = onContinue,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.chat_continue))
                                }
                            }
                            if (message.completionTokens > 0) {
                                UsageFooter(
                                    promptTokens = message.promptTokens,
                                    completionTokens = message.completionTokens,
                                    cost = message.cost,
                                    currency = currency,
                                )
                            }
                        }
                    }
                }
            }

            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_copy)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        clipboard.setText(AnnotatedString(message.content))
                        menuOpen = false
                        onCopied()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.chat_action_share)) },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onShare(message.content)
                    },
                )
                if (!isUser && !isActiveStream) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chat_action_regenerate)) },
                        leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRegenerate()
                        },
                    )
                }
                if (isUser) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chat_action_edit)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageFooter(
    promptTokens: Int,
    completionTokens: Int,
    cost: Double,
    currency: String,
) {
    Text(
        text = stringResource(
            R.string.chat_usage_tokens,
            promptTokens,
            completionTokens,
            formatCost(cost, currency),
        ),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    )
}

private fun formatCost(cost: Double, currency: String): String {
    val symbol = Pricing.symbol(currency)
    val decimals = when {
        cost >= 1.0 -> 2
        cost >= 0.01 -> 3
        else -> 4
    }
    return "~" + String.format(Locale.US, "%.${decimals}f", cost) + " " + symbol
}

@Composable
private fun ModelSelector(
    current: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(text = current.ifBlank { stringResource(R.string.settings_model_hint) }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
        trailingIcon = { Icon(imageVector = Icons.Outlined.ArrowDropDown, contentDescription = null) },
    )
}

@Composable
private fun ChatDrawerContent(
    sessions: List<ChatSessionEntity>,
    activeId: Long?,
    totalCostLabel: String,
    onNewChat: () -> Unit,
    onSelectSession: (Long) -> Unit,
    onTogglePin: (ChatSessionEntity) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ChatSessionEntity?>(null) }
    val filtered = remember(sessions, query) {
        if (query.isBlank()) sessions else sessions.filter { it.title.contains(query.trim(), ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.chat_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 28.dp, top = 24.dp, bottom = 2.dp),
        )
        Text(
            text = stringResource(R.string.chat_total_cost, totalCostLabel),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 28.dp, bottom = 12.dp),
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text(stringResource(R.string.chat_search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
        )

        Spacer(Modifier.width(8.dp))

        NavigationDrawerItem(
            label = { Text(stringResource(R.string.chat_new)) },
            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            selected = false,
            onClick = onNewChat,
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(top = 8.dp),
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    Text(
                        text = stringResource(
                            if (query.isBlank()) R.string.chat_no_sessions else R.string.chat_no_results,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(filtered, key = { it.id }) { session ->
                SessionRow(
                    session = session,
                    active = session.id == activeId,
                    onClick = { onSelectSession(session.id) },
                    onTogglePin = { onTogglePin(session) },
                    onRename = { renameTarget = session },
                    onDelete = { onDelete(session.id) },
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        NavigationDrawerItem(
            label = { Text(stringResource(R.string.chat_settings)) },
            icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
            selected = false,
            onClick = onSettings,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        NavigationDrawerItem(
            label = { Text(stringResource(R.string.chat_about)) },
            icon = { Icon(Icons.Outlined.Info, contentDescription = null) },
            selected = false,
            onClick = onAbout,
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
        )
    }

    renameTarget?.let { target ->
        RenameDialog(
            initial = target.title,
            onConfirm = { newTitle ->
                onRename(target.id, newTitle)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }
}

@Composable
private fun SessionRow(
    session: ChatSessionEntity,
    active: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        Surface(
            color = if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuOpen = true
                    },
                ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (session.isPinned) Icons.Filled.PushPin else Icons.Outlined.ChatBubbleOutline,
                    contentDescription = if (session.isPinned) stringResource(R.string.cd_pinned) else null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (session.isPinned) R.string.chat_unpin else R.string.chat_pin,
                        ),
                    )
                },
                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onTogglePin()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_rename)) },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_delete)) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun RenameDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_rename_title)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(stringResource(R.string.chat_rename_hint)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.chat_cancel)) }
        },
    )
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(R.string.chat_empty_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = stringResource(R.string.chat_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun InputBar(
    isStreaming: Boolean,
    attachment: Attachment?,
    imageDataUrl: String?,
    incomingDraft: Draft?,
    glass: Boolean,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickFile: () -> Unit,
    onClearAttachment: () -> Unit,
    onClearImage: () -> Unit,
    onDraftConsumed: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var attachMenuOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val voicePrompt = stringResource(R.string.chat_voice_prompt)
    val voiceUnavailable = stringResource(R.string.chat_voice_unavailable)

    LaunchedEffect(incomingDraft?.id) {
        val draft = incomingDraft ?: return@LaunchedEffect
        text = draft.text
        onDraftConsumed()
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                text = if (text.isBlank()) spoken else "$text $spoken"
            }
        }
    }

    val startVoice: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt)
        }
        runCatching { voiceLauncher.launch(intent) }
            .onFailure { Toast.makeText(context, voiceUnavailable, Toast.LENGTH_SHORT).show() }
    }

    val shape = if (glass) RoundedCornerShape(28.dp) else RectangleShape
    Surface(
        color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surface,
        tonalElevation = if (glass) 0.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(if (glass) 8.dp else 0.dp)
            .liquidGlass(shape = shape, enabled = glass),
    ) {
        Column {
            imageDataUrl?.let { url ->
                val thumb by produceState<ImageBitmap?>(null, url) {
                    value = withContext(Dispatchers.Default) { ImageAttachments.thumbnail(url) }
                }
                thumb?.let { image ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            bitmap = image,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = onClearImage) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.chat_photo_remove),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            attachment?.let { file ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClearAttachment) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.chat_attachment_remove),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box {
                    IconButton(onClick = { attachMenuOpen = true }) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = stringResource(R.string.chat_attach),
                        )
                    }
                    DropdownMenu(expanded = attachMenuOpen, onDismissRequest = { attachMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_take_photo)) },
                            leadingIcon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
                            onClick = {
                                attachMenuOpen = false
                                onTakePhoto()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_pick_photo)) },
                            leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                            onClick = {
                                attachMenuOpen = false
                                onPickPhoto()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_attach_file)) },
                            leadingIcon = { Icon(Icons.Outlined.AttachFile, contentDescription = null) },
                            onClick = {
                                attachMenuOpen = false
                                onPickFile()
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                    shape = RoundedCornerShape(28.dp),
                    maxLines = 6,
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = startVoice) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = stringResource(R.string.chat_voice),
                    )
                }
                if (isStreaming) {
                    FilledIconButton(onClick = onStop, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Stop,
                            contentDescription = stringResource(R.string.chat_stop),
                        )
                    }
                } else {
                    FilledIconButton(
                        onClick = {
                            val outgoing = text
                            onSend(outgoing)
                            text = ""
                        },
                        enabled = text.isNotBlank() || attachment != null || imageDataUrl != null,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = stringResource(R.string.action_send),
                        )
                    }
                }
            }
        }
    }
}

private fun shareText(context: Context, text: String, subject: String, mime: String = "text/plain") {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_SUBJECT, subject)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

private fun displayName(context: Context, uri: Uri): String =
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        ?: uri.lastPathSegment
        ?: "file"

private fun createCapturedPhotoFile(context: Context): File {
    val directory = File(context.cacheDir, "images").apply { mkdirs() }
    return File.createTempFile("capture_", ".jpg", directory)
}

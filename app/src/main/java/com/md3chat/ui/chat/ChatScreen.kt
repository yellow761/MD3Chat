@file:OptIn(ExperimentalMaterial3Api::class)

package com.md3chat.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.md3chat.AppViewModel
import com.md3chat.R
import com.md3chat.data.local.entity.ChatSessionEntity
import com.md3chat.data.local.entity.MessageEntity
import com.md3chat.data.local.entity.MessageRole
import com.md3chat.data.settings.AppSettings
import com.md3chat.data.settings.Pricing
import com.md3chat.ui.components.MarkdownContent
import com.md3chat.ui.components.TypingText
import com.md3chat.ui.components.parseMarkdown
import java.util.Locale
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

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
    val availableModels by viewModel.availableModels.collectAsState()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val settingsValue = settings ?: AppSettings()
    val model = settingsValue.model
    val currencySymbol = Pricing.symbol(settingsValue.currency)
    val totalCost = remember(messages) { messages.sumOf { it.cost } }
    val copiedMessage = stringResource(R.string.chat_copied)

    val scrollToBottom: () -> Unit = {
        if (messages.isNotEmpty()) {
            scope.launch { listState.scrollToItem(messages.lastIndex) }
        }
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
                    title = {
                        ModelSelector(
                            current = model,
                            models = availableModels,
                            onSelect = viewModel::setModel,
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
                                onCopyCode = {
                                    scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                                },
                                onStreamGrow = scrollToBottom,
                            )
                        }
                    }
                }

                InputBar(
                    enabled = !streaming,
                    onSend = viewModel::send,
                )
            }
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
    onStreamGrow: () -> Unit,
) {
    val isUser = message.role == MessageRole.USER
    val shape = if (isUser) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            shape = shape,
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            when {
                isUser -> Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(14.dp),
                )

                isActiveStream -> {
                    val streamingText by streamingTextFlow.collectAsState()
                    LaunchedEffect(streamingText) { onStreamGrow() }
                    TypingText(
                        text = streamingText,
                        modifier = Modifier.padding(14.dp),
                    )
                }

                else -> {
                    val blocks = remember(message.id, message.content) {
                        parseMarkdown(message.content)
                    }
                    Column(modifier = Modifier.padding(14.dp)) {
                        MarkdownContent(blocks = blocks, onCopyCode = onCopyCode)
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
    models: List<String>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val options = remember(current, models) {
        (listOf(current) + models).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    Box {
        FilterChip(
            selected = false,
            onClick = { expanded = true },
            label = {
                Text(
                    text = current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingIcon = {
                Icon(imageVector = Icons.Outlined.ArrowDropDown, contentDescription = null)
            },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                    leadingIcon = if (option == current) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun ChatDrawerContent(
    sessions: List<ChatSessionEntity>,
    activeId: Long?,
    totalCostLabel: String,
    onNewChat: () -> Unit,
    onSelectSession: (Long) -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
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

        NavigationDrawerItem(
            label = { Text(stringResource(R.string.chat_new)) },
            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            selected = false,
            onClick = onNewChat,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (sessions.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.chat_no_sessions),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(sessions, key = { it.id }) { session ->
                NavigationDrawerItem(
                    label = {
                        Text(session.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    icon = { Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null) },
                    selected = session.id == activeId,
                    onClick = { onSelectSession(session.id) },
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
    enabled: Boolean,
    onSend: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }

    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                enabled = enabled,
                placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                shape = RoundedCornerShape(28.dp),
                maxLines = 6,
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    val outgoing = text
                    onSend(outgoing)
                    text = ""
                },
                enabled = enabled && text.isNotBlank(),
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

package com.md3chat

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.md3chat.data.local.AppDatabase
import com.md3chat.data.local.entity.ChatSessionEntity
import com.md3chat.data.local.entity.MessageEntity
import com.md3chat.data.local.entity.MessageRole
import com.md3chat.data.remote.OpenAIClient
import com.md3chat.data.remote.dto.ChatMessage
import com.md3chat.data.remote.dto.TokenUsage
import com.md3chat.data.settings.AppSettings
import com.md3chat.data.settings.SettingsRepository
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ModelsState {
    data object Idle : ModelsState
    data object Loading : ModelsState
    data class Loaded(val count: Int) : ModelsState
    data object Error : ModelsState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val database = AppDatabase.getInstance(application)
    private val sessionDao = database.chatSessionDao()
    private val messageDao = database.messageDao()

    @Volatile
    private var currentSettings = AppSettings()

    val settings: StateFlow<AppSettings?> = settingsRepository.settings
        .onEach { currentSettings = it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val openAiClient = OpenAIClient(
        baseUrlProvider = { currentSettings.baseUrl },
        apiKeyProvider = { currentSettings.apiKey },
    )

    val sessions: StateFlow<List<ChatSessionEntity>> = sessionDao.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    val messages: StateFlow<List<MessageEntity>> = _activeSessionId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else messageDao.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _streaming = MutableStateFlow(false)
    val streaming: StateFlow<Boolean> = _streaming.asStateFlow()

    private val _streamingMessageId = MutableStateFlow<Long?>(null)
    val streamingMessageId: StateFlow<Long?> = _streamingMessageId.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _availableModels = MutableStateFlow<List<String>>(emptyList())
    val availableModels: StateFlow<List<String>> = _availableModels.asStateFlow()

    private val _modelsState = MutableStateFlow<ModelsState>(ModelsState.Idle)
    val modelsState: StateFlow<ModelsState> = _modelsState.asStateFlow()

    fun startNewChat() {
        _activeSessionId.value = null
    }

    fun openSession(id: Long) {
        _activeSessionId.value = id
    }

    fun send(text: String) {
        val content = text.trim()
        if (content.isEmpty() || _streaming.value) return
        val snapshot = currentSettings

        viewModelScope.launch {
            val sessionId = _activeSessionId.value ?: run {
                val newId = sessionDao.insert(
                    ChatSessionEntity(
                        title = content.take(48),
                        model = snapshot.model,
                        systemPrompt = snapshot.systemPrompt,
                    ),
                )
                _activeSessionId.value = newId
                newId
            }

            messageDao.insert(
                MessageEntity(sessionId = sessionId, role = MessageRole.USER, content = content),
            )
            val assistantId = messageDao.insert(
                MessageEntity(
                    sessionId = sessionId,
                    role = MessageRole.ASSISTANT,
                    content = "",
                    isStreaming = true,
                ),
            )
            sessionDao.touchUpdatedAt(sessionId)

            val history = messageDao.getMessages(sessionId)
                .filter { it.id != assistantId }
                .map { ChatMessage(role = it.role.name.lowercase(), content = it.content) }

            val payload = buildList {
                add(ChatMessage(ChatMessage.ROLE_SYSTEM, systemPromptFor(snapshot.model, snapshot.systemPrompt)))
                addAll(history)
            }
            val promptTokensFallback = estimateTokens(payload.joinToString("\n") { it.content })

            _streaming.value = true
            _streamingMessageId.value = assistantId
            _streamingText.value = ""

            val builder = StringBuilder()
            var usage: TokenUsage? = null
            var lastEmit = 0L

            try {
                openAiClient.streamChat(payload, snapshot.model).collect { event ->
                    if (event.usage != null) usage = event.usage
                    if (event.delta.isEmpty()) return@collect
                    builder.append(event.delta)
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= STREAM_THROTTLE_MS) {
                        _streamingText.value = builder.toString()
                        lastEmit = now
                    }
                }
                _streamingText.value = builder.toString()
                persistAssistant(snapshot, assistantId, builder.toString(), usage, promptTokensFallback)
            } catch (e: Exception) {
                val prefix = if (builder.isEmpty()) "" else "\n\n"
                val errorText = builder.toString() + prefix + "\u26A0\uFE0F " +
                    (e.message ?: e::class.simpleName)
                _streamingText.value = errorText
                persistAssistant(snapshot, assistantId, errorText, usage, promptTokensFallback)
            } finally {
                _streaming.value = false
                _streamingMessageId.value = null
                _streamingText.value = ""
            }
        }
    }

    private suspend fun persistAssistant(
        settings: AppSettings,
        assistantId: Long,
        content: String,
        usage: TokenUsage?,
        promptTokensFallback: Int,
    ) {
        val promptTokens = usage?.promptTokens ?: promptTokensFallback
        val completionTokens = usage?.completionTokens ?: estimateTokens(content)
        val cost = settings.costOf(promptTokens, completionTokens)
        messageDao.finalize(
            id = assistantId,
            content = content,
            isStreaming = false,
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            cost = cost,
        )
    }

    private fun systemPromptFor(model: String, userPrompt: String): String {
        val directive = "You are running as model: $model. " +
            "If the user asks which model you are, state this exact model ID."
        return if (userPrompt.isBlank()) directive else "$directive\n\n$userPrompt"
    }

    private fun estimateTokens(text: String): Int = ceil(text.length / CHARS_PER_TOKEN).toInt()

    fun loadModels() {
        if (_modelsState.value == ModelsState.Loading) return
        _modelsState.value = ModelsState.Loading
        viewModelScope.launch {
            runCatching { openAiClient.listModels().map { it.id }.sorted() }
                .onSuccess { list ->
                    _availableModels.value = list
                    _modelsState.value = if (list.isEmpty()) ModelsState.Error else ModelsState.Loaded(list.size)
                }
                .onFailure { _modelsState.value = ModelsState.Error }
        }
    }

    fun setBaseUrl(value: String) = viewModelScope.launch { settingsRepository.setBaseUrl(value) }

    fun setApiKey(value: String) = viewModelScope.launch { settingsRepository.setApiKey(value) }

    fun setSystemPrompt(value: String) = viewModelScope.launch { settingsRepository.setSystemPrompt(value) }

    fun setModel(value: String) = viewModelScope.launch { settingsRepository.setModel(value) }

    fun setCurrency(value: String) = viewModelScope.launch { settingsRepository.setCurrency(value) }

    fun setPriceInput(value: Double) = viewModelScope.launch { settingsRepository.setPriceInput(value) }

    fun setPriceOutput(value: Double) = viewModelScope.launch { settingsRepository.setPriceOutput(value) }

    fun completeOnboarding() = viewModelScope.launch { settingsRepository.setOnboardingCompleted(true) }

    fun replayOnboarding() = viewModelScope.launch { settingsRepository.setOnboardingCompleted(false) }

    fun setLanguage(languageTag: String) {
        viewModelScope.launch(Dispatchers.Main) {
            val locales = if (languageTag.isBlank()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(languageTag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    companion object {
        private const val STREAM_THROTTLE_MS = 70L
        private const val CHARS_PER_TOKEN = 3.5

        val Factory = viewModelFactory {
            initializer { AppViewModel(this[APPLICATION_KEY] as Application) }
        }
    }
}

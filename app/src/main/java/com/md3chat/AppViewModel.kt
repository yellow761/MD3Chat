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
import com.md3chat.data.remote.dto.ModelInfo
import com.md3chat.data.remote.dto.TokenUsage
import com.md3chat.data.settings.AppSettings
import com.md3chat.data.settings.ModelCatalog
import com.md3chat.data.settings.SettingsRepository
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ModelsState {
    data object Idle : ModelsState
    data object Loading : ModelsState
    data class Loaded(val count: Int) : ModelsState
    data object Error : ModelsState
}

data class Draft(val id: Long, val text: String)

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

    private val _availableModels = MutableStateFlow<List<ModelInfo>>(emptyList())
    val availableModels: StateFlow<List<ModelInfo>> = _availableModels.asStateFlow()

    private val _modelsState = MutableStateFlow<ModelsState>(ModelsState.Idle)
    val modelsState: StateFlow<ModelsState> = _modelsState.asStateFlow()

    val favoriteModels: StateFlow<Set<String>> = settingsRepository.favoriteModels
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _draft = MutableStateFlow<Draft?>(null)
    val draft: StateFlow<Draft?> = _draft.asStateFlow()

    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            val cached = settingsRepository.cachedModels.first()
            if (cached.isNotEmpty()) {
                _availableModels.value = cached.sortedBy { it.id }
                _modelsState.value = ModelsState.Loaded(cached.size)
            }
        }
    }

    fun startNewChat() {
        _activeSessionId.value = null
    }

    fun openSession(id: Long) {
        _activeSessionId.value = id
    }

    fun send(
        text: String,
        attachmentName: String? = null,
        attachmentBody: String? = null,
        imageDataUrl: String? = null,
    ) {
        val question = text.trim()
        if (_streaming.value) return
        if (question.isEmpty() && attachmentBody.isNullOrBlank() && imageDataUrl.isNullOrBlank()) return
        val settings = currentSettings

        streamJob = viewModelScope.launch {
            val content = composeUserContent(question, attachmentName, attachmentBody)
            val sessionId = _activeSessionId.value ?: run {
                val newId = sessionDao.insert(
                    ChatSessionEntity(
                        title = buildTitle(question.ifBlank { attachmentName.orEmpty() }),
                        model = settings.model,
                        systemPrompt = settings.systemPrompt,
                    ),
                )
                _activeSessionId.value = newId
                newId
            }

            messageDao.insert(
                MessageEntity(
                    sessionId = sessionId,
                    role = MessageRole.USER,
                    content = content,
                    imageDataUrl = imageDataUrl,
                ),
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

            val history = buildHistory(sessionId, assistantId, settings)
            runStream(sessionId, assistantId, history, prefix = "", settings = settings)
        }
    }

    fun continueGeneration() {
        if (_streaming.value) return
        val sessionId = _activeSessionId.value ?: return
        val settings = currentSettings

        streamJob = viewModelScope.launch {
            val all = messageDao.getMessages(sessionId)
            val last = all.lastOrNull { it.role == MessageRole.ASSISTANT && it.content.isNotBlank() } ?: return@launch
            sessionDao.touchUpdatedAt(sessionId)
            val history = buildHistory(sessionId, last.id, settings).toMutableList()
            history += ChatMessage(ChatMessage.ROLE_ASSISTANT, last.content)
            history += ChatMessage(ChatMessage.ROLE_USER, CONTINUE_INSTRUCTION)
            runStream(sessionId, last.id, history, prefix = last.content + "\n\n", settings = settings)
        }
    }

    fun regenerate(messageId: Long) {
        if (_streaming.value) return
        val sessionId = _activeSessionId.value ?: return
        val settings = currentSettings

        streamJob = viewModelScope.launch {
            val target = messageDao.getMessages(sessionId).firstOrNull { it.id == messageId } ?: return@launch
            if (target.role != MessageRole.ASSISTANT) return@launch
            messageDao.deleteFrom(sessionId, messageId)
            val assistantId = messageDao.insert(
                MessageEntity(
                    sessionId = sessionId,
                    role = MessageRole.ASSISTANT,
                    content = "",
                    isStreaming = true,
                ),
            )
            sessionDao.touchUpdatedAt(sessionId)
            val history = buildHistory(sessionId, assistantId, settings)
            runStream(sessionId, assistantId, history, prefix = "", settings = settings)
        }
    }

    fun editAndResend(messageId: Long) {
        if (_streaming.value) return
        val sessionId = _activeSessionId.value ?: return
        viewModelScope.launch {
            val target = messageDao.getMessages(sessionId).firstOrNull { it.id == messageId } ?: return@launch
            if (target.role != MessageRole.USER) return@launch
            messageDao.deleteFrom(sessionId, messageId)
            _draft.value = Draft(System.nanoTime(), target.content)
        }
    }

    fun consumeDraft() {
        _draft.value = null
    }

    fun stopStreaming() {
        streamJob?.cancel()
    }

    private suspend fun runStream(
        sessionId: Long,
        assistantId: Long,
        history: List<ChatMessage>,
        prefix: String,
        settings: AppSettings,
    ) {
        val payload = buildList {
            add(ChatMessage(ChatMessage.ROLE_SYSTEM, systemPromptFor(settings.model, settings.systemPrompt)))
            addAll(history)
        }
        val promptTokensFallback = estimateTokens(payload.joinToString("\n") { it.content })

        _streaming.value = true
        _streamingMessageId.value = assistantId
        _streamingText.value = prefix

        val builder = StringBuilder(prefix)
        var usage: TokenUsage? = null
        var finishReason: String? = null
        var lastEmit = System.currentTimeMillis()

        try {
            openAiClient.streamChat(payload, settings.model, settings.maxTokens).collect { event ->
                if (event.usage != null) usage = event.usage
                if (event.finishReason != null) finishReason = event.finishReason
                if (event.delta.isEmpty()) return@collect
                builder.append(event.delta)
                val now = System.currentTimeMillis()
                if (now - lastEmit >= STREAM_THROTTLE_MS) {
                    _streamingText.value = builder.toString()
                    lastEmit = now
                }
            }
            _streamingText.value = builder.toString()
            persist(sessionId, assistantId, builder.toString(), usage, promptTokensFallback, settings, truncated = finishReason == "length")
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                persist(sessionId, assistantId, builder.toString(), usage, promptTokensFallback, settings, truncated = true)
            }
            throw e
        } catch (e: Exception) {
            val separator = if (builder.isEmpty()) "" else "\n\n"
            val errorText = builder.toString() + separator + "\u26A0\uFE0F " + (e.message ?: e::class.simpleName)
            _streamingText.value = errorText
            persist(sessionId, assistantId, errorText, usage, promptTokensFallback, settings, truncated = false)
        } finally {
            _streaming.value = false
            _streamingMessageId.value = null
            _streamingText.value = ""
        }
    }

    private suspend fun persist(
        sessionId: Long,
        assistantId: Long,
        content: String,
        usage: TokenUsage?,
        promptTokensFallback: Int,
        settings: AppSettings,
        truncated: Boolean,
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
            truncated = truncated,
        )
        sessionDao.touchUpdatedAt(sessionId)
    }

    private suspend fun buildHistory(
        sessionId: Long,
        excludeId: Long,
        settings: AppSettings,
    ): List<ChatMessage> {
        var history = messageDao.getMessages(sessionId).filter { it.id != excludeId }
        if (settings.contextDepth > 0) history = history.takeLast(settings.contextDepth)
        return history.map { ChatMessage(it.role.name.lowercase(), it.content, it.imageDataUrl) }
    }

    private fun composeUserContent(question: String, attachmentName: String?, attachmentBody: String?): String {
        if (attachmentBody.isNullOrBlank()) return question
        return buildString {
            if (question.isNotEmpty()) {
                append(question)
                append("\n\n")
            }
            append("\uD83D\uDCCE ").append(attachmentName ?: "attachment").append('\n')
            append("```\n").append(attachmentBody).append("\n```")
        }
    }

    private fun buildTitle(text: String): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return DEFAULT_TITLE
        return clean.split(' ').take(8).joinToString(" ").take(60).trimEnd()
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
            runCatching { openAiClient.listModels().sortedBy { it.id } }
                .onSuccess { list ->
                    _availableModels.value = list
                    _modelsState.value = if (list.isEmpty()) ModelsState.Error else ModelsState.Loaded(list.size)
                    if (list.isNotEmpty()) {
                        settingsRepository.setCachedModels(list)
                        applyModelPrices(currentSettings.model, currentSettings.currency)
                    }
                }
                .onFailure { _modelsState.value = ModelsState.Error }
        }
    }

    fun selectModel(modelId: String) = viewModelScope.launch {
        settingsRepository.setModel(modelId)
        applyModelPrices(modelId, currentSettings.currency)
    }

    fun toggleFavorite(modelId: String) = viewModelScope.launch {
        settingsRepository.toggleFavorite(modelId)
    }

    private suspend fun applyModelPrices(
        modelId: String,
        currency: String,
        baseUrl: String = currentSettings.baseUrl,
    ) {
        val info = _availableModels.value.firstOrNull { it.id == modelId }
        val (input, output) = ModelCatalog.pricesPerMillion(info, modelId, currency, baseUrl)
        settingsRepository.setPriceInput(input)
        settingsRepository.setPriceOutput(output)
    }

    fun setCurrency(currency: String) = viewModelScope.launch {
        settingsRepository.setCurrency(currency)
        applyModelPrices(currentSettings.model, currency)
    }

    fun setMaxTokens(value: Int) = viewModelScope.launch { settingsRepository.setMaxTokens(value) }

    fun setContextDepth(value: Int) = viewModelScope.launch { settingsRepository.setContextDepth(value) }

    fun setLiquidGlass(value: Boolean) = viewModelScope.launch { settingsRepository.setLiquidGlass(value) }

    fun setBaseUrl(value: String) = viewModelScope.launch {
        settingsRepository.setBaseUrl(value)
        applyModelPrices(currentSettings.model, currentSettings.currency, value)
    }

    fun setApiKey(value: String) = viewModelScope.launch { settingsRepository.setApiKey(value) }

    fun setSystemPrompt(value: String) = viewModelScope.launch { settingsRepository.setSystemPrompt(value) }

    fun setPriceInput(value: Double) = viewModelScope.launch { settingsRepository.setPriceInput(value) }

    fun setPriceOutput(value: Double) = viewModelScope.launch { settingsRepository.setPriceOutput(value) }

    fun deleteSession(id: Long) = viewModelScope.launch {
        if (_activeSessionId.value == id) _activeSessionId.value = null
        sessionDao.delete(id)
    }

    fun renameSession(id: Long, title: String) = viewModelScope.launch {
        val clean = title.trim()
        if (clean.isNotEmpty()) sessionDao.rename(id, clean)
    }

    fun togglePin(session: ChatSessionEntity) = viewModelScope.launch {
        sessionDao.setPinned(session.id, !session.isPinned)
    }

    fun exportChat(onReady: (String) -> Unit) = viewModelScope.launch {
        val sessionId = _activeSessionId.value
        if (sessionId == null) {
            onReady("")
            return@launch
        }
        onReady(buildExport(sessionId))
    }

    private suspend fun buildExport(sessionId: Long): String {
        val session = sessions.value.firstOrNull { it.id == sessionId }
        val items = messageDao.getMessages(sessionId)
        return buildString {
            append("# ").append(session?.title ?: DEFAULT_TITLE).append("\n\n")
            if (session != null) append("_Model: ").append(session.model).append("_\n\n")
            items.forEach { message ->
                if (message.content.isBlank()) return@forEach
                val who = if (message.role == MessageRole.USER) "You" else "Assistant"
                append("### ").append(who).append("\n\n")
                append(message.content).append("\n\n")
            }
            append("---\n\n_Exported from MD3Chat_\n")
        }
    }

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
        private const val DEFAULT_TITLE = "New chat"
        private const val CONTINUE_INSTRUCTION =
            "Continue exactly from where the previous message stopped. Do not repeat any text."

        val Factory = viewModelFactory {
            initializer { AppViewModel(this[APPLICATION_KEY] as Application) }
        }
    }
}

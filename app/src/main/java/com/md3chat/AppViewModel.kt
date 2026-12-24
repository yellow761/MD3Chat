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
import com.md3chat.data.settings.AppSettings
import com.md3chat.data.settings.SettingsRepository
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
                if (snapshot.systemPrompt.isNotBlank()) {
                    add(ChatMessage(ChatMessage.ROLE_SYSTEM, snapshot.systemPrompt))
                }
                addAll(history)
            }

            _streaming.value = true
            val builder = StringBuilder()
            try {
                openAiClient.streamChat(payload, snapshot.model).collect { chunk ->
                    builder.append(chunk)
                    messageDao.updateContent(assistantId, builder.toString(), true)
                }
                messageDao.updateContent(assistantId, builder.toString(), false)
            } catch (e: Exception) {
                val prefix = if (builder.isEmpty()) "" else "\n\n"
                messageDao.updateContent(
                    assistantId,
                    builder.toString() + prefix + "⚠️ " + (e.message ?: e::class.simpleName),
                    false,
                )
            } finally {
                _streaming.value = false
            }
        }
    }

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
        val Factory = viewModelFactory {
            initializer { AppViewModel(this[APPLICATION_KEY] as Application) }
        }
    }
}

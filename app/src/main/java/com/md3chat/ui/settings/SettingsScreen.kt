@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.md3chat.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.md3chat.AppViewModel
import com.md3chat.ModelsState
import com.md3chat.R
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsState()
    val availableModels by viewModel.availableModels.collectAsState()
    val modelsState by viewModel.modelsState.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var baseUrl by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var systemPrompt by rememberSaveable { mutableStateOf("") }
    var apiKeyVisible by rememberSaveable { mutableStateOf(false) }
    var initialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(settings) {
        val current = settings ?: return@LaunchedEffect
        if (!initialized) {
            baseUrl = current.baseUrl
            apiKey = current.apiKey
            model = current.model
            systemPrompt = current.systemPrompt
            initialized = true
        }
    }

    val savedMessage = stringResource(R.string.settings_saved)
    val languageTag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val languageIndex = when {
        languageTag.startsWith("en") -> 1
        languageTag.startsWith("ru") -> 2
        else -> 0
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    TextButton(onClick = {
                        viewModel.setBaseUrl(baseUrl)
                        viewModel.setApiKey(apiKey)
                        viewModel.setModel(model)
                        viewModel.setSystemPrompt(systemPrompt)
                        scope.launch { snackbarHostState.showSnackbar(savedMessage) }
                    }) {
                        Text(stringResource(R.string.action_save))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_section_connection))

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_base_url)) },
                placeholder = { Text(stringResource(R.string.settings_base_url_hint)) },
                singleLine = true,
            )

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_api_key)) },
                placeholder = { Text(stringResource(R.string.settings_api_key_hint)) },
                singleLine = true,
                visualTransformation = if (apiKeyVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                        Icon(
                            imageVector = if (apiKeyVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = null,
                        )
                    }
                },
            )

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_model)) },
                placeholder = { Text(stringResource(R.string.settings_model_hint)) },
                singleLine = true,
                trailingIcon = {
                    if (modelsState == ModelsState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(12.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        IconButton(onClick = { viewModel.loadModels() }) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = stringResource(R.string.settings_load_models),
                            )
                        }
                    }
                },
                supportingText = when (val state = modelsState) {
                    is ModelsState.Loaded -> {
                        { Text(stringResource(R.string.settings_models_loaded, state.count)) }
                    }

                    ModelsState.Error -> {
                        { Text(stringResource(R.string.settings_models_error)) }
                    }

                    ModelsState.Loading -> {
                        { Text(stringResource(R.string.settings_loading_models)) }
                    }

                    else -> null
                },
            )

            if (availableModels.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableModels.forEach { option ->
                        FilterChip(
                            selected = option == model,
                            onClick = { model = option },
                            label = { Text(option) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.settings_section_generation))

            OutlinedTextField(
                value = systemPrompt,
                onValueChange = { systemPrompt = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_system_prompt)) },
                placeholder = { Text(stringResource(R.string.settings_system_prompt_hint)) },
                minLines = 2,
                maxLines = 5,
            )

            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.settings_section_language))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = languageIndex == 0,
                    onClick = { viewModel.setLanguage("") },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    label = { Text(stringResource(R.string.settings_language_system), maxLines = 1) },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                SegmentedButton(
                    selected = languageIndex == 1,
                    onClick = { viewModel.setLanguage("en") },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    label = { Text(stringResource(R.string.settings_language_en)) },
                    icon = {
                        Image(
                            painter = painterResource(R.drawable.ic_flag_uk),
                            contentDescription = null,
                            modifier = Modifier
                                .width(18.dp)
                                .height(12.dp),
                        )
                    },
                )
                SegmentedButton(
                    selected = languageIndex == 2,
                    onClick = { viewModel.setLanguage("ru") },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    label = { Text(stringResource(R.string.settings_language_ru)) },
                    icon = {
                        Image(
                            painter = painterResource(R.drawable.ic_flag_ru),
                            contentDescription = null,
                            modifier = Modifier
                                .width(18.dp)
                                .height(12.dp),
                        )
                    },
                )
            }

            Button(
                onClick = {
                    viewModel.setBaseUrl(baseUrl)
                    viewModel.setApiKey(apiKey)
                    viewModel.setModel(model)
                    viewModel.setSystemPrompt(systemPrompt)
                    scope.launch { snackbarHostState.showSnackbar(savedMessage) }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    )
}

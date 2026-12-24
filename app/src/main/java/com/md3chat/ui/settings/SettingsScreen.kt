@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.md3chat.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ArrowDropUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.md3chat.AppViewModel
import com.md3chat.ModelsState
import com.md3chat.R
import com.md3chat.data.settings.Pricing
import com.md3chat.ui.components.ModelPicker
import com.md3chat.ui.components.liquidGlass
import java.util.Locale
import kotlinx.coroutines.launch

private val MAX_TOKEN_OPTIONS = listOf(0, 512, 1024, 2048, 4096)
private val CONTEXT_OPTIONS = listOf(6, 12, 24, 0)

@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsState()
    val availableModels by viewModel.availableModels.collectAsState()
    val modelsState by viewModel.modelsState.collectAsState()
    val favorites by viewModel.favoriteModels.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var baseUrl by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var systemPrompt by rememberSaveable { mutableStateOf("") }
    var apiKeyVisible by rememberSaveable { mutableStateOf(false) }
    var initialized by rememberSaveable { mutableStateOf(false) }

    var currency by rememberSaveable { mutableStateOf(Pricing.USD) }
    var priceInput by rememberSaveable { mutableStateOf("") }
    var priceOutput by rememberSaveable { mutableStateOf("") }
    var maxTokens by rememberSaveable { mutableStateOf(0) }
    var contextDepth by rememberSaveable { mutableStateOf(0) }
    var billingExpanded by rememberSaveable { mutableStateOf(false) }

    var showSheet by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(settings) {
        val current = settings ?: return@LaunchedEffect
        if (!initialized) {
            baseUrl = current.baseUrl
            apiKey = current.apiKey
            model = current.model
            systemPrompt = current.systemPrompt
            currency = current.currency
            priceInput = formatPrice(current.priceInputPerMillion)
            priceOutput = formatPrice(current.priceOutputPerMillion)
            maxTokens = current.maxTokens
            contextDepth = current.contextDepth
            initialized = true
        }
    }

    LaunchedEffect(settings?.model, settings?.currency) {
        val current = settings ?: return@LaunchedEffect
        if (initialized) {
            model = current.model
            priceInput = formatPrice(current.priceInputPerMillion)
            priceOutput = formatPrice(current.priceOutputPerMillion)
        }
    }

    val savedMessage = stringResource(R.string.settings_saved)
    val languageTag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val languageIndex = when {
        languageTag.startsWith("en") -> 1
        languageTag.startsWith("ru") -> 2
        else -> 0
    }
    val glassEnabled = settings?.liquidGlassEnabled == true

    val save: () -> Unit = {
        viewModel.setBaseUrl(baseUrl)
        viewModel.setApiKey(apiKey)
        viewModel.setSystemPrompt(systemPrompt)
        viewModel.setMaxTokens(maxTokens)
        viewModel.setContextDepth(contextDepth)
        priceInput.toDoubleOrNull()?.let(viewModel::setPriceInput)
        priceOutput.toDoubleOrNull()?.let(viewModel::setPriceOutput)
        scope.launch { snackbarHostState.showSnackbar(savedMessage) }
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
                actions = { TextButton(onClick = save) { Text(stringResource(R.string.action_save)) } },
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

            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.settings_section_model))

            ModelCard(
                model = model,
                currency = currency,
                priceInput = priceInput,
                priceOutput = priceOutput,
                loading = modelsState == ModelsState.Loading,
                glass = glassEnabled,
                onClick = {
                    if (availableModels.isEmpty() && modelsState != ModelsState.Loading) viewModel.loadModels()
                    showSheet = true
                },
            )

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

            Text(
                text = stringResource(R.string.settings_section_presets),
                style = MaterialTheme.typography.labelLarge,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val presets = listOf(
                    R.string.settings_preset_default to R.string.preset_default_text,
                    R.string.settings_preset_programmer to R.string.preset_programmer_text,
                    R.string.settings_preset_translator to R.string.preset_translator_text,
                    R.string.settings_preset_analyst to R.string.preset_analyst_text,
                )
                presets.forEach { (labelRes, textRes) ->
                    val presetText = stringResource(textRes)
                    FilterChip(
                        selected = systemPrompt == presetText,
                        onClick = { systemPrompt = presetText },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.settings_section_limits))

            Text(
                text = stringResource(R.string.settings_max_tokens),
                style = MaterialTheme.typography.labelLarge,
            )

            ChoiceChips(
                options = MAX_TOKEN_OPTIONS,
                selected = maxTokens,
                onSelect = { maxTokens = it },
                label = { option ->
                    if (option == 0) stringResource(R.string.settings_max_tokens_unlimited) else option.toString()
                },
            )

            Text(
                text = stringResource(R.string.settings_context_depth),
                style = MaterialTheme.typography.labelLarge,
            )

            ChoiceChips(
                options = CONTEXT_OPTIONS,
                selected = contextDepth,
                onSelect = { contextDepth = it },
                label = { option ->
                    if (option == 0) stringResource(R.string.settings_context_all) else option.toString()
                },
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

            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.settings_section_appearance))

            SettingSwitchRow(
                title = stringResource(R.string.settings_liquid_glass),
                description = stringResource(R.string.settings_liquid_glass_desc),
                checked = glassEnabled,
                onCheckedChange = viewModel::setLiquidGlass,
                glass = glassEnabled,
            )

            Spacer(Modifier.height(4.dp))
            SectionTitle(stringResource(R.string.settings_section_billing))

            BillingCard(
                expanded = billingExpanded,
                currency = currency,
                priceInput = priceInput,
                priceOutput = priceOutput,
                glass = glassEnabled,
                onToggle = { billingExpanded = !billingExpanded },
                onCurrencyChange = { selected ->
                    currency = selected
                    viewModel.setCurrency(selected)
                },
                onPriceInputChange = { priceInput = it.filterPriceInput() },
                onPriceOutputChange = { priceOutput = it.filterPriceInput() },
            )

            Button(onClick = save, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_save))
            }
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
        ) {
            ModelPicker(
                models = availableModels,
                favorites = favorites,
                loading = modelsState == ModelsState.Loading,
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                filter = filter,
                onFilterChange = { filter = it },
                onToggleFavorite = viewModel::toggleFavorite,
                onSelect = { id ->
                    model = id
                    viewModel.selectModel(id)
                    showSheet = false
                },
                onLoad = { viewModel.loadModels() },
                title = stringResource(R.string.settings_model_choose),
            )
        }
    }
}

@Composable
private fun BillingCard(
    expanded: Boolean,
    currency: String,
    priceInput: String,
    priceOutput: String,
    glass: Boolean,
    onToggle: () -> Unit,
    onCurrencyChange: (String) -> Unit,
    onPriceInputChange: (String) -> Unit,
    onPriceOutputChange: (String) -> Unit,
) {
    val summary = stringResource(
        R.string.settings_billing_summary,
        Pricing.symbol(currency),
        priceInput.ifBlank { "-" },
        priceOutput.ifBlank { "-" },
    )

    Surface(
        color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(16.dp), enabled = glass)
            .animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Payments,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_section_billing),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ArrowDropUp else Icons.Outlined.ArrowDropDown,
                    contentDescription = null,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = currency == Pricing.RUB,
                            onClick = { onCurrencyChange(Pricing.RUB) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            label = { Text(stringResource(R.string.settings_currency_rub)) },
                        )
                        SegmentedButton(
                            selected = currency == Pricing.USD,
                            onClick = { onCurrencyChange(Pricing.USD) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            label = { Text(stringResource(R.string.settings_currency_usd)) },
                        )
                    }

                    OutlinedTextField(
                        value = priceInput,
                        onValueChange = onPriceInputChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.settings_price_input)) },
                        placeholder = { Text(stringResource(R.string.settings_price_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )

                    OutlinedTextField(
                        value = priceOutput,
                        onValueChange = onPriceOutputChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.settings_price_output)) },
                        placeholder = { Text(stringResource(R.string.settings_price_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )

                    Text(
                        text = stringResource(R.string.settings_billing_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelCard(
    model: String,
    currency: String,
    priceInput: String,
    priceOutput: String,
    loading: Boolean,
    glass: Boolean,
    onClick: () -> Unit,
) {
    val name = model.ifBlank { stringResource(R.string.settings_model_hint) }
    val tariff = stringResource(
        R.string.settings_model_tariff,
        money(priceInput, currency),
        money(priceOutput, currency),
    )

    Surface(
        color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(16.dp), enabled = glass)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tariff,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(imageVector = Icons.Outlined.ArrowDropDown, contentDescription = null)
            }
        }
    }
}

@Composable
private fun ChoiceChips(
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    label: @Composable (Int) -> String,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
            )
        }
    }
}

private fun money(value: String, currency: String): String =
    if (value.isBlank()) "-" else "$value ${Pricing.symbol(currency)}"

private fun formatPrice(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

private fun String.filterPriceInput(): String {
    val filtered = filter { it.isDigit() || it == '.' || it == ',' }
    val normalized = filtered.replace(',', '.')
    val firstDot = normalized.indexOf('.')
    return if (firstDot >= 0) {
        normalized.substring(0, firstDot + 1) + normalized.substring(firstDot + 1).filter { it.isDigit() }
    } else {
        normalized
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    glass: Boolean,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = shape, enabled = glass),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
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

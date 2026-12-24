package com.md3chat.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.md3chat.R
import com.md3chat.data.remote.dto.ModelInfo

const val FILTER_FAVORITES = "favorites"

private val MODEL_FILTERS = listOf("", FILTER_FAVORITES, "deepseek", "claude", "gpt", "gemini", "qwen")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelPicker(
    models: List<ModelInfo>,
    favorites: Set<String>,
    loading: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    filter: String,
    onFilterChange: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSelect: (String) -> Unit,
    onLoad: () -> Unit,
    title: String,
) {
    val sorted = remember(models, favorites) {
        models.sortedWith(compareByDescending<ModelInfo> { it.id in favorites }.thenBy { it.id })
    }
    val filtered = remember(sorted, query, filter, favorites) {
        sorted
            .filter { it.matchesFilter(filter, favorites) }
            .filter { query.isBlank() || it.id.contains(query.trim(), ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.settings_model_search)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onLoad, enabled = !loading) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.settings_models_refresh),
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MODEL_FILTERS.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { onFilterChange(option) },
                    label = { Text(stringResource(filterLabel(option))) },
                )
            }
        }

        if (models.isEmpty()) {
            Button(onClick = onLoad, modifier = Modifier.fillMaxWidth(), enabled = !loading) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_load_models))
                }
            }
        }

        LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
            items(filtered, key = { it.id }) { item ->
                val favorite = item.id in favorites
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(item.id) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.id,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 12.dp),
                    )
                    IconButton(onClick = { onToggleFavorite(item.id) }) {
                        Icon(
                            imageVector = if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(
                                if (favorite) R.string.settings_favorite_remove else R.string.settings_favorite_add,
                            ),
                            tint = if (favorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun ModelInfo.matchesFilter(filter: String, favorites: Set<String>): Boolean {
    val id = this.id.lowercase()
    return when (filter) {
        "" -> true
        FILTER_FAVORITES -> this.id in favorites
        "claude" -> id.contains("claude") || id.contains("anthropic")
        "gpt" -> id.contains("gpt") || id.contains("o1") || id.contains("o3")
        else -> id.contains(filter)
    }
}

private fun filterLabel(filter: String): Int = when (filter) {
    FILTER_FAVORITES -> R.string.settings_filter_favorites
    "deepseek" -> R.string.settings_filter_deepseek
    "claude" -> R.string.settings_filter_claude
    "gpt" -> R.string.settings_filter_gpt
    "gemini" -> R.string.settings_filter_gemini
    "qwen" -> R.string.settings_filter_qwen
    else -> R.string.settings_filter_all
}

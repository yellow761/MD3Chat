package com.md3chat.ui.components

import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.md3chat.R

@Composable
fun LanguageFlagToggle(
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val selected = when {
        current.startsWith("ru") -> "ru"
        current.startsWith("en") -> "en"
        else -> ""
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlagButton(R.drawable.ic_flag_uk, stringResource(R.string.settings_language_en), selected == "en") {
                onSelect("en")
            }
            FlagButton(R.drawable.ic_flag_ru, stringResource(R.string.settings_language_ru), selected == "ru") {
                onSelect("ru")
            }
        }
    }
}

@Composable
private fun FlagButton(
    @DrawableRes flag: Int,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "flagBackground",
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(flag),
            contentDescription = contentDescription,
            modifier = Modifier
                .width(24.dp)
                .height(16.dp),
        )
    }
}

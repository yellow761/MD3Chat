package com.md3chat.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.md3chat.AppViewModel
import com.md3chat.ui.about.AboutScreen
import com.md3chat.ui.chat.ChatScreen
import com.md3chat.ui.onboarding.OnboardingScreen
import com.md3chat.ui.settings.SettingsScreen
import com.md3chat.ui.theme.MD3ChatTheme

private enum class Screen { Chat, Settings, About }

@Composable
fun MD3ChatApp(viewModel: AppViewModel = viewModel(factory = AppViewModel.Factory)) {
    MD3ChatTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val settings by viewModel.settings.collectAsState()
            var screen by rememberSaveable { mutableStateOf(Screen.Chat) }
            val current = settings

            when {
                current == null -> Unit

                !current.onboardingCompleted -> OnboardingScreen(
                    onSelectLanguage = viewModel::setLanguage,
                    onSkip = {
                        viewModel.completeOnboarding()
                        screen = Screen.Chat
                    },
                    onGetStarted = {
                        viewModel.completeOnboarding()
                        screen = Screen.Settings
                    },
                )

                else -> when (screen) {
                    Screen.Chat -> ChatScreen(
                        viewModel = viewModel,
                        onOpenSettings = { screen = Screen.Settings },
                        onOpenAbout = { screen = Screen.About },
                    )

                    Screen.Settings -> SettingsScreen(
                        viewModel = viewModel,
                        onBack = { screen = Screen.Chat },
                    )

                    Screen.About -> AboutScreen(
                        onBack = { screen = Screen.Chat },
                        onReplayOnboarding = viewModel::replayOnboarding,
                    )
                }
            }
        }
    }
}

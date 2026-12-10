package com.samirmariotti.cassaforte.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samirmariotti.cassaforte.data.ThemeMode
import com.samirmariotti.cassaforte.ui.theme.CassaforteTheme

private enum class RootScreen { ONBOARDING, LOCK, MAIN }

@Composable
fun CassaforteRoot(vm: VaultViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val darkTheme = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    CassaforteTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> vm.onAppBackgrounded()
                    Lifecycle.Event.ON_START -> vm.onAppForegrounded()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val screen = when {
                !state.configured -> RootScreen.ONBOARDING
                !state.unlocked -> RootScreen.LOCK
                else -> RootScreen.MAIN
            }

            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    (
                        fadeIn(tween(320)) +
                            scaleIn(tween(320), initialScale = 0.97f)
                        ) togetherWith (
                        fadeOut(tween(180)) +
                            scaleOut(tween(180), targetScale = 1.02f)
                        )
                },
                label = "root-screen"
            ) { target ->
                when (target) {
                    RootScreen.ONBOARDING -> OnboardingScreen(vm)
                    RootScreen.LOCK -> LockScreen(vm)
                    RootScreen.MAIN -> MainScreen(vm, settings)
                }
            }
        }

        if (state.justConfigured) {
            EnableBiometricDialog(vm)
        }
    }
}

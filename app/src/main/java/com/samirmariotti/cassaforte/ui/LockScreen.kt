package com.samirmariotti.cassaforte.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samirmariotti.cassaforte.ui.components.BrandButton
import com.samirmariotti.cassaforte.ui.components.NumericPad
import com.samirmariotti.cassaforte.ui.components.PinDots
import com.samirmariotti.cassaforte.ui.theme.BrandGradient
import kotlinx.coroutines.delay

@Composable
fun LockScreen(vm: VaultViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val biometric = LocalBiometric.current
    var pin by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.lockUntil) {
        while (true) {
            now = System.currentTimeMillis()
            if (state.lockUntil <= now) break
            delay(500)
        }
    }

    val lockedOut = state.lockUntil > now
    val lockSeconds = ((state.lockUntil - now) / 1000L).coerceAtLeast(0L)
    val canBiometric = state.biometricEnrolled && biometric.isAvailable()
    val shownError = localError ?: state.error

    val shake = remember { Animatable(0f) }
    LaunchedEffect(shownError) {
        if (shownError != null) {
            shake.animateTo(-14f, tween(55))
            shake.animateTo(14f, tween(65))
            shake.animateTo(-9f, tween(55))
            shake.animateTo(9f, tween(55))
            shake.animateTo(0f, tween(70))
        }
    }

    val pulse = rememberInfiniteTransition(label = "lock-pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lock-ring"
    )

    val startBiometric: () -> Unit = {
        if (!state.busy) {
            val cipher = vm.biometricDecryptCipher()
            if (cipher == null) {
                localError = "Impronta non disponibile, usa il PIN"
            } else {
                biometric.prompt(
                    cipher = cipher,
                    title = "Sblocca Scrigno",
                    subtitle = "Conferma la tua impronta",
                    onSuccess = { vm.completeBiometricUnlock(it) },
                    onCancel = {},
                    onError = { localError = it }
                )
            }
        }
    }

    var autoTried by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!autoTried) {
            autoTried = true
            if (canBiometric && !lockedOut) startBiometric()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF5B4BFF).copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.6f))

            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(132.dp)
                        .graphicsLayer {
                            scaleX = ringScale
                            scaleY = ringScale
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF5B4BFF).copy(alpha = 0.22f),
                                    Color(0xFF8A5CFF).copy(alpha = 0.16f),
                                    Color(0xFF2AC7E8).copy(alpha = 0.18f)
                                )
                            )
                        )
                )
                Box(
                    Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(BrandGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(42.dp),
                        tint = Color.White
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("Scrigno", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            Text(
                if (lockedOut) "Troppi tentativi. Riprova tra ${lockSeconds}s."
                else "Inserisci il PIN per sbloccare",
                style = MaterialTheme.typography.bodyMedium,
                color = if (lockedOut) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(26.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer { translationX = shake.value }
            ) {
                PinDots(count = pin.length)
                Spacer(Modifier.height(10.dp))
                Text(
                    shownError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.height(20.dp),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                NumericPad(
                    enabled = !state.busy && !lockedOut,
                    onDigit = {
                        localError = null
                        vm.clearError()
                        if (pin.length < 12) pin += it
                    },
                    onBackspace = { pin = pin.dropLast(1) }
                )
            }

            Spacer(Modifier.height(14.dp))
            if (canBiometric) {
                TextButton(onClick = startBiometric, enabled = !state.busy && !lockedOut) {
                    Icon(
                        Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("Sblocca con impronta")
                }
            }

            Spacer(Modifier.weight(1f))
            BrandButton(
                text = "Sblocca",
                onClick = {
                    if (pin.length < 6) {
                        localError = "Il PIN ha almeno 6 cifre"
                    } else {
                        vm.unlock(pin)
                    }
                },
                enabled = !state.busy && !lockedOut,
                loading = state.busy
            )
        }
    }
}

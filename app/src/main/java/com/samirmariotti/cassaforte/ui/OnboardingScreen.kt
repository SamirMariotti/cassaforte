package com.samirmariotti.cassaforte.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samirmariotti.cassaforte.ui.components.BrandButton
import com.samirmariotti.cassaforte.ui.components.NumericPad
import com.samirmariotti.cassaforte.ui.components.PinDots
import com.samirmariotti.cassaforte.ui.theme.BrandGradient

@Composable
fun OnboardingScreen(vm: VaultViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var firstPin by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state.error) {
        val err = state.error
        if (err != null) {
            localError = err
            vm.clearError()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(430.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF5B4BFF).copy(alpha = 0.20f),
                            Color(0xFF8A5CFF).copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    )
                )
        )

        AnimatedContent(
            targetState = stage,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val forward = targetState > initialState
                val enter = slideInHorizontally(
                    animationSpec = androidx.compose.animation.core.tween(320),
                    initialOffsetX = { if (forward) it / 5 else -it / 5 }
                ) + fadeIn(androidx.compose.animation.core.tween(260))
                val exit = slideOutHorizontally(
                    animationSpec = androidx.compose.animation.core.tween(260),
                    targetOffsetX = { if (forward) -it / 6 else it / 6 }
                ) + fadeOut(androidx.compose.animation.core.tween(180))
                enter togetherWith exit
            },
            label = "onboarding-stage"
        ) { current ->
            when (current) {
                0 -> IntroStage(onStart = { stage = 1 })

                1 -> PinStage(
                    title = "Scegli un PIN",
                    subtitle = "Almeno 6 cifre. Il PIN cifra password e documenti: non viene mai salvato.",
                    pin = pin,
                    error = localError,
                    busy = state.busy,
                    buttonText = "Continua",
                    onDigit = {
                        localError = null
                        if (pin.length < 12) pin += it
                    },
                    onBackspace = { pin = pin.dropLast(1) },
                    onBack = null,
                    onSubmit = {
                        if (pin.length < 6) {
                            localError = "Serve un PIN di almeno 6 cifre"
                        } else {
                            firstPin = pin
                            pin = ""
                            localError = null
                            stage = 2
                        }
                    }
                )

                else -> PinStage(
                    title = "Conferma il PIN",
                    subtitle = "Ripeti le stesse cifre per evitare errori.",
                    pin = pin,
                    error = localError,
                    busy = state.busy,
                    buttonText = "Crea scrigno",
                    onDigit = {
                        localError = null
                        if (pin.length < 12) pin += it
                    },
                    onBackspace = { pin = pin.dropLast(1) },
                    onBack = {
                        pin = ""
                        localError = null
                        stage = 1
                    },
                    onSubmit = {
                        if (pin != firstPin) {
                            localError = "I PIN non coincidono"
                            pin = ""
                        } else {
                            vm.setup(pin)
                        }
                    },
                    submitEnabled = pin.length >= 6
                )
            }
        }
    }
}

@Composable
private fun IntroStage(onStart: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.7f))

        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF5B4BFF).copy(alpha = 0.16f),
                                Color(0xFF8A5CFF).copy(alpha = 0.10f),
                                Color(0xFF2AC7E8).copy(alpha = 0.14f)
                            )
                        )
                    )
            )
            Box(
                Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .background(BrandGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = Color.White
                )
            }
        }

        Spacer(Modifier.height(26.dp))
        Text(
            "Scrigno",
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Password, foto e documenti al sicuro.\nSolo sul tuo telefono, senza cloud.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(
                Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FeatureRow(Icons.Rounded.Key, "Password e note", "Cifrate AES-256")
                FeatureRow(Icons.Rounded.Description, "Foto e documenti", "Protetti e offline")
                FeatureRow(Icons.Rounded.Fingerprint, "PIN o impronta", "Sblocco veloce")
            }
        }

        Spacer(Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                "Se dimentichi il PIN, i dati non possono essere recuperati.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
        Spacer(Modifier.height(14.dp))
        BrandButton(
            text = "Inizia",
            onClick = onStart,
            icon = Icons.Rounded.ArrowForward
        )
    }
}

@Composable
private fun PinStage(
    title: String,
    subtitle: String,
    pin: String,
    error: String?,
    busy: Boolean,
    buttonText: String,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBack: (() -> Unit)?,
    onSubmit: () -> Unit,
    submitEnabled: Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.5f))
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(BrandGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Key,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = Color.White
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(26.dp))
        PinDots(count = pin.length)
        Spacer(Modifier.height(10.dp))
        Text(
            error.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.height(20.dp),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        NumericPad(
            enabled = !busy,
            onDigit = onDigit,
            onBackspace = onBackspace
        )
        Spacer(Modifier.weight(1f))
        if (onBack != null) {
            TextButton(onClick = onBack, enabled = !busy) {
                Text("Indietro")
            }
            Spacer(Modifier.height(6.dp))
        }
        BrandButton(
            text = buttonText,
            onClick = onSubmit,
            enabled = submitEnabled,
            loading = busy
        )
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.size(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

package com.samirmariotti.cassaforte.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samirmariotti.cassaforte.ui.components.NumericPad
import com.samirmariotti.cassaforte.ui.components.PinDots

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (stage) {
            0 -> IntroContent(onStart = { stage = 1 })

            1 -> {
                Spacer(Modifier.weight(1f))
                Text("Scegli un PIN", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Almeno 6 cifre. Il PIN cifra codici e documenti: non viene mai salvato.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(32.dp))
                PinDots(count = pin.length)
                Spacer(Modifier.height(12.dp))
                Text(
                    localError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.height(20.dp)
                )
                Spacer(Modifier.height(24.dp))
                NumericPad(
                    enabled = !state.busy,
                    onDigit = {
                        localError = null
                        if (pin.length < 12) pin += it
                    },
                    onBackspace = { pin = pin.dropLast(1) }
                )
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (pin.length < 6) {
                            localError = "Serve un PIN di almeno 6 cifre"
                        } else {
                            firstPin = pin
                            pin = ""
                            localError = null
                            stage = 2
                        }
                    },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Continua")
                }
            }

            else -> {
                Spacer(Modifier.weight(1f))
                Text("Conferma il PIN", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Ripeti le stesse cifre per evitare errori.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(32.dp))
                PinDots(count = pin.length)
                Spacer(Modifier.height(12.dp))
                Text(
                    localError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.height(20.dp)
                )
                Spacer(Modifier.height(24.dp))
                NumericPad(
                    enabled = !state.busy,
                    onDigit = {
                        localError = null
                        if (pin.length < 12) pin += it
                    },
                    onBackspace = { pin = pin.dropLast(1) }
                )
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (pin != firstPin) {
                            localError = "I PIN non coincidono"
                            pin = ""
                        } else {
                            vm.setup(pin)
                        }
                    },
                    enabled = !state.busy && pin.length >= 6 && pin.length >= firstPin.length,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Crea cassaforte")
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.IntroContent(onStart: () -> Unit) {
    Spacer(Modifier.weight(1f))
    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.Security,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
    Spacer(Modifier.height(24.dp))
    Text(
        "La tua cassaforte",
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(12.dp))
    Text(
        "Codici 2FA e documenti, cifrati e solo sul tuo telefono. Nessun account, nessun cloud.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(32.dp))
    FeatureRow(Icons.Rounded.Key, "Codici TOTP sempre offline")
    FeatureRow(Icons.Rounded.Description, "Foto, PDF e file cifrati AES-256")
    FeatureRow(Icons.Rounded.Fingerprint, "Sblocco con PIN o impronta")
    Spacer(Modifier.weight(1f))
    Text(
        "Se dimentichi il PIN, i dati non possono essere recuperati.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(16.dp))
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
        Text("Inizia")
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

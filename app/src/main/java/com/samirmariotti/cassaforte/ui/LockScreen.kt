package com.samirmariotti.cassaforte.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samirmariotti.cassaforte.ui.components.NumericPad
import com.samirmariotti.cassaforte.ui.components.PinDots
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

    val startBiometric: () -> Unit = {
        if (!state.busy) {
            val cipher = vm.biometricDecryptCipher()
            if (cipher == null) {
                localError = "Impronta non disponibile, usa il PIN"
            } else {
                biometric.prompt(
                    cipher = cipher,
                    title = "Sblocca Cassaforte",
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("Cassaforte", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            if (lockedOut) "Troppi tentativi. Riprova tra ${lockSeconds}s."
            else "Inserisci il PIN per sbloccare",
            style = MaterialTheme.typography.bodyMedium,
            color = if (lockedOut) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        PinDots(count = pin.length)
        Spacer(Modifier.height(12.dp))
        Text(
            shownError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.height(20.dp),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        NumericPad(
            enabled = !state.busy && !lockedOut,
            onDigit = {
                localError = null
                vm.clearError()
                if (pin.length < 12) pin += it
            },
            onBackspace = { pin = pin.dropLast(1) }
        )
        Spacer(Modifier.height(16.dp))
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
        Button(
            onClick = {
                if (pin.length < 6) {
                    localError = "Il PIN ha almeno 6 cifre"
                } else {
                    vm.unlock(pin)
                }
            },
            enabled = !state.busy && !lockedOut,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text("Sblocca")
            }
        }
    }
}

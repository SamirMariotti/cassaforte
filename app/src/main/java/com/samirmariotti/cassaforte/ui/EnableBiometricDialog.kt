package com.samirmariotti.cassaforte.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Composable
fun EnableBiometricDialog(vm: VaultViewModel) {
    val biometric = LocalBiometric.current
    val available = remember { biometric.isAvailable() }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { vm.dismissJustConfigured() },
        icon = {
            Icon(
                Icons.Rounded.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(if (available) "Sblocco con impronta?" else "Impronta non disponibile")
        },
        text = {
            Column {
                Text(
                    if (available) {
                        "Puoi sbloccare la cassaforte con la tua impronta. Il PIN resta sempre necessario come riserva."
                    } else {
                        "Questo telefono non ha un sensore di impronte utilizzabile. Puoi sbloccare la cassaforte con il PIN."
                    }
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            if (available) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        val cipher = vm.biometricEncryptCipher()
                        if (cipher == null) {
                            error = "Impossibile usare il sensore. Riprova dalle impostazioni."
                        } else {
                            busy = true
                            biometric.prompt(
                                cipher = cipher,
                                title = "Attiva impronta",
                                subtitle = "Conferma per proteggere la cassaforte",
                                onSuccess = { result ->
                                    val ok = vm.completeBiometricEnrollment(result)
                                    busy = false
                                    if (ok) vm.dismissJustConfigured()
                                    else error = "Attivazione non riuscita"
                                },
                                onCancel = { busy = false },
                                onError = {
                                    busy = false
                                    error = it
                                }
                            )
                        }
                    }
                ) {
                    Text(if (busy) "Attendi..." else "Attiva")
                }
            } else {
                TextButton(onClick = { vm.dismissJustConfigured() }) {
                    Text("OK")
                }
            }
        },
        dismissButton = {
            if (available) {
                TextButton(onClick = { vm.dismissJustConfigured() }) {
                    Text("Non ora")
                }
            }
        }
    )
}

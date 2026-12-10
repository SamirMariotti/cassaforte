package com.samirmariotti.cassaforte.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samirmariotti.cassaforte.BuildConfig
import com.samirmariotti.cassaforte.data.AppSettings
import com.samirmariotti.cassaforte.data.ThemeMode

private val AUTO_LOCK_OPTIONS = listOf(
    0 to "Immediato",
    15 to "15 secondi",
    30 to "30 secondi",
    60 to "1 minuto",
    300 to "5 minuti"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: VaultViewModel, settings: AppSettings) {
    val state by vm.state.collectAsStateWithLifecycle()
    val biometric = LocalBiometric.current
    val biometricAvailable = remember { biometric.isAvailable() }
    var showPinDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text("Impostazioni", style = MaterialTheme.typography.headlineMedium)
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionTitle("Sicurezza") }
            item {
                Card {
                    Column {
                        SettingRow(
                            icon = Icons.Rounded.Timer,
                            title = "Blocco automatico",
                            subtitle = "Dopo ${autoLockLabel(settings.autoLockSeconds).lowercase()} in background"
                        ) {
                            AutoLockSelector(
                                current = settings.autoLockSeconds,
                                onSelect = vm::setAutoLockSeconds
                            )
                        }
                        HorizontalDivider()
                        SettingRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = "Sblocco con impronta",
                            subtitle = when {
                                state.biometricEnrolled -> "Attivo"
                                !biometricAvailable -> "Non disponibile su questo telefono"
                                else -> "Disattivato"
                            }
                        ) {
                            Switch(
                                checked = state.biometricEnrolled,
                                enabled = biometricAvailable,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        val cipher = vm.biometricEncryptCipher()
                                        if (cipher == null) {
                                            vm.notifyError("Sensore non disponibile")
                                        } else {
                                            biometric.prompt(
                                                cipher = cipher,
                                                title = "Attiva impronta",
                                                subtitle = "Conferma per sbloccare lo scrigno",
                                                onSuccess = { result ->
                                                    if (!vm.completeBiometricEnrollment(result)) {
                                                        vm.notifyError("Attivazione non riuscita")
                                                    }
                                                },
                                                onCancel = {},
                                                onError = { vm.notifyError(it) }
                                            )
                                        }
                                    } else {
                                        vm.disableBiometric()
                                    }
                                }
                            )
                        }
                        HorizontalDivider()
                        SettingRow(
                            icon = Icons.Rounded.Key,
                            title = "Cambia PIN",
                            subtitle = "Aggiorna il codice di sblocco"
                        ) {
                            TextButton(onClick = { showPinDialog = true }) {
                                Text("Modifica")
                            }
                        }
                        HorizontalDivider()
                        SettingRow(
                            icon = Icons.Rounded.Lock,
                            title = "Blocca ora",
                            subtitle = "Richiedi subito PIN o impronta"
                        ) {
                            TextButton(onClick = { vm.lock() }) {
                                Text("Blocca")
                            }
                        }
                    }
                }
            }

            item { SectionTitle("Aspetto") }
            item {
                Card {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.size(12.dp))
                            Text("Tema", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(12.dp))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = settings.theme == mode,
                                    onClick = { vm.setTheme(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ThemeMode.entries.size
                                    ),
                                    label = { Text(themeLabel(mode)) }
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Colori dinamici",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                                        "Segue lo sfondo del telefono"
                                    else
                                        "Richiede Android 12 o successivo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.dynamicColor,
                                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                                onCheckedChange = vm::setDynamicColor
                            )
                        }
                    }
                }
            }

            item { SectionTitle("Informazioni") }
            item {
                Card {
                    Column(Modifier.padding(16.dp)) {
                        InfoRow("Versione", BuildConfig.VERSION_NAME)
                        InfoRow("Crittografia", "AES-256-GCM · PBKDF2")
                        InfoRow("Rete", "Nessun permesso Internet")
                        InfoRow("Backup", "Nessun cloud")
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                "I dati restano sul telefono. Se lo perdi o dimentichi il PIN non è possibile recuperarli: conserva i codici di recupero dei tuoi servizi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showPinDialog) {
        ChangePinDialog(vm = vm, onDismiss = { showPinDialog = false })
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 12.dp)
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing()
    }
}

@Composable
private fun AutoLockSelector(current: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(autoLockLabel(current))
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AUTO_LOCK_OPTIONS.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ChangePinDialog(vm: VaultViewModel, onDismiss: () -> Unit) {
    var currentPin by rememberSaveable { mutableStateOf("") }
    var newPin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cambia PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { currentPin = it.filter(Char::isDigit) },
                    label = { Text("PIN attuale") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit) },
                    label = { Text("Nuovo PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter(Char::isDigit) },
                    label = { Text("Conferma nuovo PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                enabled = !busy,
                onClick = {
                    when {
                        newPin.length < 6 -> error = "Il nuovo PIN ha almeno 6 cifre"
                        newPin != confirmPin -> error = "I PIN non coincidono"
                        currentPin.length < 6 -> error = "Inserisci il PIN attuale"
                        else -> {
                            busy = true
                            vm.changePin(currentPin, newPin) { result ->
                                busy = false
                                if (result == null) onDismiss() else error = result
                            }
                        }
                    }
                }
            ) { Text(if (busy) "Salvataggio..." else "Salva") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}

private fun autoLockLabel(seconds: Int): String =
    AUTO_LOCK_OPTIONS.firstOrNull { it.first == seconds }?.second ?: "$seconds s"

private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "Sistema"
    ThemeMode.LIGHT -> "Chiaro"
    ThemeMode.DARK -> "Scuro"
}

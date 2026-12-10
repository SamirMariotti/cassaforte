package com.samirmariotti.cassaforte.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.samirmariotti.cassaforte.totp.Totp

@Composable
fun AddAccountDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, Int, Int) -> Boolean
) {
    var issuer by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }
    var secret by rememberSaveable { mutableStateOf("") }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var algorithm by rememberSaveable { mutableStateOf("SHA1") }
    var digits by rememberSaveable { mutableIntStateOf(6) }
    var period by rememberSaveable { mutableIntStateOf(30) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            val parsed = Totp.parseOtpauth(contents)
            if (parsed == null) {
                error = "QR non riconosciuto come account TOTP"
            } else {
                issuer = parsed.issuer
                label = parsed.label
                secret = parsed.secret
                algorithm = parsed.algorithm
                digits = parsed.digits
                period = parsed.period
                error = null
            }
        }
    }

    val submit: () -> Unit = {
        val trimmed = secret.trim()
        val parsed = if (trimmed.startsWith("otpauth", ignoreCase = true)) {
            Totp.parseOtpauth(trimmed)
        } else null

        val finalSecret = parsed?.secret ?: Totp.normalizeSecret(trimmed)
        val finalIssuer = parsed?.issuer ?: issuer.trim()
        val finalLabel = parsed?.label ?: label.trim()
        val finalAlgorithm = parsed?.algorithm ?: algorithm
        val finalDigits = parsed?.digits ?: digits
        val finalPeriod = parsed?.period ?: period

        when {
            finalSecret.isEmpty() -> error = "Inserisci la chiave segreta"
            !Totp.isValidSecret(finalSecret) ->
                error = "Chiave Base32 non valida (A-Z e 2-7)"

            else -> {
                val ok = onAdd(
                    finalIssuer,
                    finalLabel,
                    finalSecret,
                    finalAlgorithm,
                    finalDigits,
                    finalPeriod
                )
                if (!ok) error = "Impossibile aggiungere il codice"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuovo codice") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        scanLauncher.launch(
                            ScanOptions().apply {
                                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                setPrompt("Inquadra il QR del servizio")
                                setBeepEnabled(false)
                                setOrientationLocked(false)
                            }
                        )
                    }
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                    Text("  Scansiona QR")
                }

                OutlinedTextField(
                    value = issuer,
                    onValueChange = { issuer = it },
                    label = { Text("Servizio (es. GitHub)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Account (es. tu@email.it)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text("Chiave segreta o link otpauth://") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("Incolla la chiave Base32 mostrata dal servizio") }
                )

                TextButton(onClick = { advanced = !advanced }) {
                    Text(if (advanced) "Nascondi opzioni avanzate" else "Opzioni avanzate")
                }

                if (advanced) {
                    Text("Algoritmo", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SHA1", "SHA256", "SHA512").forEach { value ->
                            FilterChip(
                                selected = algorithm == value,
                                onClick = { algorithm = value },
                                label = { Text(value) }
                            )
                        }
                    }
                    Text("Cifre", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6, 8).forEach { value ->
                            FilterChip(
                                selected = digits == value,
                                onClick = { digits = value },
                                label = { Text("$value") }
                            )
                        }
                    }
                    Text("Periodo", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 60).forEach { value ->
                            FilterChip(
                                selected = period == value,
                                onClick = { period = value },
                                label = { Text("${value}s") }
                            )
                        }
                    }
                }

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
            TextButton(onClick = submit) { Text("Aggiungi") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}

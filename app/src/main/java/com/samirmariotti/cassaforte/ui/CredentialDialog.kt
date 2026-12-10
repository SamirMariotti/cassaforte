package com.samirmariotti.cassaforte.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.samirmariotti.cassaforte.data.Credential
import java.security.SecureRandom

private const val PASSWORD_CHARS =
    "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#\$%&*+-=?"

@Composable
fun CredentialDialog(
    initial: Credential?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Boolean
) {
    val key = initial?.id ?: "new"
    var title by rememberSaveable(key) { mutableStateOf(initial?.title ?: "") }
    var username by rememberSaveable(key) { mutableStateOf(initial?.username ?: "") }
    var password by rememberSaveable(key) { mutableStateOf(initial?.password ?: "") }
    var notes by rememberSaveable(key) { mutableStateOf(initial?.notes ?: "") }
    var visible by rememberSaveable(key) { mutableStateOf(false) }
    var error by rememberSaveable(key) { mutableStateOf<String?>(null) }

    val submit: () -> Unit = {
        if (title.isBlank()) {
            error = "Dai un nome a questo accesso"
        } else if (!onSave(title, username, password, notes)) {
            error = "Salvataggio non riuscito"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuova password" else "Modifica") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text("Nome (es. Posta, Banca, Netflix)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Utente o email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                    },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Rounded.VisibilityOff
                                else Icons.Rounded.Visibility,
                                contentDescription = if (visible) "Nascondi" else "Mostra"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = {
                    password = generatePassword()
                    visible = true
                    error = null
                }) {
                    Icon(
                        Icons.Rounded.Autorenew,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("  Genera password sicura")
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note (facoltative)") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = submit) { Text("Salva") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}

private fun generatePassword(): String {
    val random = SecureRandom()
    return buildString {
        repeat(18) {
            append(PASSWORD_CHARS[random.nextInt(PASSWORD_CHARS.length)])
        }
    }
}

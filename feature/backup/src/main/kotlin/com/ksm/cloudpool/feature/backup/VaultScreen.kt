package com.ksm.cloudpool.feature.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.domain.model.VaultItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    items: List<VaultItem>,
    isUnlocked: Boolean,
    isVaultConfigured: Boolean,
    hasRecoveryKey: Boolean = false,
    generatedRecoveryKey: String? = null,
    warningAccepted: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    hasConnectedAccounts: Boolean,
    onBack: () -> Unit,
    onAcceptWarning: () -> Unit,
    onCreatePassphrase: (String) -> Unit,
    onUnlockPassphrase: (String, (Boolean) -> Unit) -> Unit,
    onRecoverWithKey: (String, (Boolean) -> Unit) -> Unit = { _, done -> done(false) },
    onGenerateRecoveryKey: () -> Unit = {},
    onDismissGeneratedRecoveryKey: () -> Unit = {},
    onLockVault: () -> Unit,
    onUploadEncryptedFile: () -> Unit,
    onViewItem: (VaultItem) -> Unit,
    onDeleteItem: (VaultItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var passphraseInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<VaultItem?>(null) }
    var showRecoveryUnlockDialog by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Encrypted Vault")
                        Text(
                            text = "Client-side AES-256-GCM · FLAG_SECURE active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isUnlocked) {
                        IconButton(onClick = onLockVault) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Lock Vault")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (isUnlocked && hasConnectedAccounts) {
                FloatingActionButton(
                    onClick = onUploadEncryptedFile,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Encrypt and upload file")
                }
            }
        },
    ) { innerPadding ->
        if (!isUnlocked) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.EnhancedEncryption,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (isVaultConfigured) "Unlock Vault" else "Create Vault Passphrase",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Files are encrypted on-device with AES-256-GCM and obfuscated filenames before upload to CloudPool Backup/Vault/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = passphraseInput,
                    onValueChange = {
                        passphraseInput = it
                        errorText = null
                    },
                    label = { Text("Vault passphrase") },
                    singleLine = true,
                    enabled = !isVerifying,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!isVaultConfigured) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = {
                            confirmInput = it
                            errorText = null
                        },
                        label = { Text("Confirm passphrase") },
                        singleLine = true,
                        enabled = !isVerifying,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                errorText?.takeIf { it.isNotBlank() }?.let { err ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    enabled = !isVerifying,
                    onClick = {
                        if (!isVaultConfigured) {
                            when {
                                passphraseInput.length < 6 ->
                                    errorText = "Use at least 6 characters for your Vault passphrase."
                                passphraseInput != confirmInput ->
                                    errorText = "Passphrases do not match."
                                else -> {
                                    onCreatePassphrase(passphraseInput)
                                    passphraseInput = ""
                                    confirmInput = ""
                                }
                            }
                        } else {
                            isVerifying = true
                            val candidate = passphraseInput
                            onUnlockPassphrase(candidate) { ok ->
                                isVerifying = false
                                if (ok) {
                                    passphraseInput = ""
                                    errorText = null
                                } else {
                                    errorText = "Incorrect Vault passphrase."
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            isVerifying -> "Unlocking…"
                            isVaultConfigured -> "Unlock Vault"
                            else -> "Create & Open Vault"
                        },
                    )
                }

                if (isVaultConfigured && hasRecoveryKey) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(onClick = { showRecoveryUnlockDialog = true }) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Forgot passphrase? Use Recovery Key")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!hasRecoveryKey) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Protect your Vault", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Generate a Master Recovery Key in case you forget your passphrase.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                TextButton(onClick = onGenerateRecoveryKey) {
                                    Text("Generate")
                                }
                            }
                        }
                    }
                }
                if (isBusy) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = statusMessage ?: "Processing encrypted file…",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                } else if (!statusMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                if (items.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.EnhancedEncryption,
                            title = "Your Vault is empty",
                            subtitle = "Tap + to encrypt IDs, private documents, or photos with AES-256-GCM before uploading to Google Drive.",
                        )
                    }
                } else {
                    items(items = items, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EnhancedEncryption,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${ByteFormat.format(item.originalSizeBytes)} · ${item.driveAccountEmail}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Stored on Drive as: ${item.obfuscatedName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onViewItem(item) }, enabled = !isBusy) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = "Decrypt and view")
                                }
                                IconButton(onClick = { pendingDelete = item }, enabled = !isBusy) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete from Vault",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // One-time zero-knowledge warning dialog
    if (!warningAccepted) {
        AlertDialog(
            onDismissRequest = {},
            icon = {
                Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("Zero-Knowledge Warning") },
            text = {
                Text(
                    "CloudPool encrypts Vault files strictly on your device using AES-256-GCM and your Vault passphrase. " +
                        "Neither CloudPool nor Google stores your passphrase or recovery key.\n\n" +
                        "If you forget your Vault passphrase, your encrypted Vault files CANNOT be recovered.",
                )
            },
            confirmButton = {
                TextButton(onClick = onAcceptWarning) {
                    Text("I Understand")
                }
            },
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete \"${item.displayName}\"?") },
            text = {
                Text("This removes the local Vault entry and moves the encrypted Drive file (${item.obfuscatedName}) to Trash.")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDeleteItem(item)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    // One-time Master Recovery Key display dialog (ONLY while Vault is unlocked!)
    if (isUnlocked) {
        generatedRecoveryKey?.let { key ->
            var savedConfirmed by remember(key) { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = {},
                icon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text("Save Your Recovery Key") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Write this key down or save it somewhere safe. CloudPool does NOT store it. " +
                                "If you ever forget your Vault passphrase, this key is the ONLY way to recover your files.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                )
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = ClipData.newPlainText("CloudPool Vault Recovery Key", key)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        clip.description.extras = PersistableBundle().apply {
                                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                        }
                                    }
                                    cm?.setPrimaryClip(clip)
                                    Toast.makeText(context, "Recovery Key copied", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy key")
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = savedConfirmed, onCheckedChange = { savedConfirmed = it })
                            Text("I have saved this Recovery Key safely", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = onDismissGeneratedRecoveryKey, enabled = savedConfirmed) {
                        Text("Done")
                    }
                },
            )
        }
    }

    // Unlock Vault using saved Master Recovery Key
    if (showRecoveryUnlockDialog) {
        var keyInput by remember { mutableStateOf("") }
        var keyError by remember { mutableStateOf<String?>(null) }
        var recovering by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!recovering) showRecoveryUnlockDialog = false },
            title = { Text("Recover Vault Access") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter your saved 16-character Master Recovery Key (e.g., XXXX-XXXX-XXXX-XXXX).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it.uppercase(); keyError = null },
                        label = { Text("Recovery Key") },
                        singleLine = true,
                        enabled = !recovering,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    keyError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                OutlinedButton(
                    enabled = !recovering && keyInput.isNotBlank(),
                    onClick = {
                        recovering = true
                        onRecoverWithKey(keyInput) { ok ->
                            recovering = false
                            if (ok) {
                                errorText = null
                                showRecoveryUnlockDialog = false
                            } else {
                                keyError = "Invalid Recovery Key. Check every character."
                            }
                        }
                    },
                ) {
                    Text(if (recovering) "Recovering…" else "Unlock Vault")
                }
            },
            dismissButton = {
                TextButton(enabled = !recovering, onClick = { showRecoveryUnlockDialog = false }) { Text("Cancel") }
            },
        )
    }
}

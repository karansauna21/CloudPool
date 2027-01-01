package com.ksm.cloudpool.feature.settings

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.ksm.cloudpool.core.common.PinAttemptThrottle
import com.ksm.cloudpool.core.common.PinSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppLockScreen(
    activity: FragmentActivity,
    pinHash: String?,
    subtitle: String = "Unlock CloudPool to continue",
    initialFailedAttempts: Int = 0,
    initialLockedUntilMillis: Long = 0L,
    onAttemptStateChanged: (failedAttempts: Int, lockedUntilMillis: Long) -> Unit = { _, _ -> },
    onResetPin: (String, onComplete: () -> Unit) -> Unit = { _, done -> done() },
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    // Persisted 5-try brute-force cooldown (30s lock after 5 consecutive wrong PIN attempts)
    var failedAttempts by remember(initialFailedAttempts) { mutableIntStateOf(initialFailedAttempts) }
    var lockedUntilMillis by remember(initialLockedUntilMillis) { mutableLongStateOf(initialLockedUntilMillis) }
    var cooldownSeconds by remember { mutableIntStateOf(0) }

    // Forgot PIN / Reset dialogs
    var showForgotPinDialog by remember { mutableStateOf(false) }
    var showSetNewPinDialog by remember { mutableStateOf(false) }

    LaunchedEffect(lockedUntilMillis) {
        while (lockedUntilMillis > System.currentTimeMillis()) {
            cooldownSeconds = PinAttemptThrottle.remainingCooldownSeconds(
                lockedUntilMillis = lockedUntilMillis,
                nowMillis = System.currentTimeMillis(),
            )
            delay(500L)
        }
        cooldownSeconds = 0
        if (lockedUntilMillis > 0L) {
            lockedUntilMillis = 0L
            onAttemptStateChanged(failedAttempts, 0L)
        }
    }

    val keyguardManager = remember(context) {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }
    val deviceCredentialAvailable = remember(context, keyguardManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.from(context).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            ) == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            keyguardManager?.isDeviceSecure == true
        }
    }

    val biometricAvailable = remember(context) {
        val manager = BiometricManager.from(context)
        manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK,
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val resetCooldownAndOpenNewPin: () -> Unit = {
        errorText = null
        failedAttempts = 0
        lockedUntilMillis = 0L
        cooldownSeconds = 0
        onAttemptStateChanged(0, 0L)
        showForgotPinDialog = false
        showSetNewPinDialog = true
    }

    val legacyCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            resetCooldownAndOpenNewPin()
        }
    }

    val launchDeviceCredentialForReset: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val executor = ContextCompat.getMainExecutor(context)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        resetCooldownAndOpenNewPin()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                        ) {
                            errorText = errString.toString()
                        }
                    }
                },
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Verify identity to reset PIN")
                .setSubtitle("Confirm your device lock (biometric, PIN, pattern, or password)")
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                )
                .build()
            prompt.authenticate(info)
        } else {
            @Suppress("DEPRECATION")
            val intent = keyguardManager?.createConfirmDeviceCredentialIntent(
                "Verify identity to reset PIN",
                "Confirm your device lock to set a new CloudPool PIN",
            )
            if (intent != null) {
                runCatching { legacyCredentialLauncher.launch(intent) }
                    .onFailure { errorText = "Unable to launch device lock verification." }
            }
        }
    }

    val launchBiometric: (forPinReset: Boolean) -> Unit = { forPinReset ->
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (forPinReset) {
                        resetCooldownAndOpenNewPin()
                    } else {
                        errorText = null
                        failedAttempts = 0
                        lockedUntilMillis = 0L
                        cooldownSeconds = 0
                        onAttemptStateChanged(0, 0L)
                        onUnlocked()
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        errorText = errString.toString()
                    }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (forPinReset) "Verify identity to reset PIN" else "Unlock CloudPool")
            .setSubtitle(if (forPinReset) "Confirm fingerprint or face to set a new PIN" else subtitle)
            .setNegativeButtonText("Cancel")
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable) {
            launchBiometric(false)
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "App locked",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "CloudPool Locked",
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (!pinHash.isNullOrBlank()) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter(Char::isDigit).take(8)
                        errorText = null
                    },
                    label = { Text("Enter PIN") },
                    enabled = cooldownSeconds == 0,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (cooldownSeconds > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Too many wrong attempts. Try again in ${cooldownSeconds}s.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    errorText?.takeIf { it.isNotBlank() }?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        val candidatePin = pin
                        isVerifying = true
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                PinSecurity.verifyPin(candidatePin, pinHash)
                            }
                            isVerifying = false
                            if (ok) {
                                pin = ""
                                errorText = null
                                failedAttempts = 0
                                lockedUntilMillis = 0L
                                onAttemptStateChanged(0, 0L)
                                onUnlocked()
                            } else {
                                pin = ""
                                failedAttempts++
                                val now = System.currentTimeMillis()
                                val nextLock = PinAttemptThrottle.nextLockoutUntilMillis(failedAttempts, now)
                                if (nextLock > 0L) {
                                    lockedUntilMillis = nextLock
                                    failedAttempts = 0
                                    errorText = null
                                    onAttemptStateChanged(0, nextLock)
                                } else {
                                    onAttemptStateChanged(failedAttempts, 0L)
                                    val left = PinAttemptThrottle.MAX_FREE_ATTEMPTS - failedAttempts
                                    errorText = "Incorrect PIN ($left attempt${if (left == 1) "" else "s"} left before 30s wait)."
                                }
                            }
                        }
                    },
                    enabled = pin.length >= 4 && cooldownSeconds == 0 && !isVerifying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        when {
                            isVerifying -> "Checking…"
                            cooldownSeconds > 0 -> "Wait ${cooldownSeconds}s"
                            else -> "Unlock with PIN"
                        },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (biometricAvailable) {
                OutlinedButton(
                    onClick = { launchBiometric(false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unlock with Biometrics")
                }
            }

            if (deviceCredentialAvailable || biometricAvailable) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = { showForgotPinDialog = true }) {
                    Text("Forgot PIN?")
                }
            }
        }
    }

    if (showForgotPinDialog) {
        AlertDialog(
            onDismissRequest = { showForgotPinDialog = false },
            icon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null) },
            title = { Text("Reset App Lock PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Verify your device lock (biometric, PIN, pattern, or password) to set a new CloudPool PIN. Your Google Drive files and Encrypted Vault are never touched.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (deviceCredentialAvailable) {
                        Button(
                            onClick = {
                                showForgotPinDialog = false
                                launchDeviceCredentialForReset()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Verify with Device Lock")
                        }
                    }
                    if (biometricAvailable) {
                        OutlinedButton(
                            onClick = { launchBiometric(true) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verify with Fingerprint / Face")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showForgotPinDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showSetNewPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }
        var saving by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!saving) showSetNewPinDialog = false },
            title = { Text("Set New PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter(Char::isDigit).take(8); dialogError = null },
                        label = { Text("New PIN (4–8 digits)") },
                        singleLine = true,
                        enabled = !saving,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { confirmPin = it.filter(Char::isDigit).take(8); dialogError = null },
                        label = { Text("Confirm new PIN") },
                        singleLine = true,
                        enabled = !saving,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    dialogError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        enabled = !saving,
                        onClick = {
                            when {
                                newPin.length < 4 -> dialogError = "Enter at least 4 digits."
                                newPin != confirmPin -> dialogError = "PINs do not match."
                                else -> {
                                    saving = true
                                    onResetPin(newPin) {
                                        saving = false
                                        showSetNewPinDialog = false
                                        onUnlocked()
                                    }
                                }
                            }
                        },
                    ) {
                        Text(if (saving) "Saving…" else "Save & Unlock")
                    }
                }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { showSetNewPinDialog = false }) { Text("Cancel") }
            },
        )
    }
}

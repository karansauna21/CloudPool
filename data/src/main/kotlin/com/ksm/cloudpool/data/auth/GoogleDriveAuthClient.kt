package com.ksm.cloudpool.data.auth

import android.accounts.Account
import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.AccountPicker
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

/**
 * Handles Google Drive OAuth2 authorization directly via Google Play Services
 * Identity Authorization API with no backend server required.
 *
 * Uses [AccountPicker.newChooseAccountIntent] with alwaysShowAccountPicker=true
 * and binds each [AuthorizationRequest] to the selected [Account] so adding a
 * second Google account never silently reuses the first one.
 */
class GoogleDriveAuthClient(
    private val appContext: Context,
    val tokenCache: AccessTokenCache,
) {
    /**
     * Builds an Intent that always displays the system Google account picker,
     * allowing the user to choose an existing account or add a new one.
     */
    fun createAccountPickerIntent(selectedAccountEmail: String? = null): Intent {
        val builder = AccountPicker.AccountChooserOptions.Builder()
            .setAllowableAccountsTypes(listOf(GOOGLE_ACCOUNT_TYPE))
            .setAlwaysShowAccountPicker(true)
        if (!selectedAccountEmail.isNullOrBlank()) {
            builder.setSelectedAccount(Account(selectedAccountEmail, GOOGLE_ACCOUNT_TYPE))
        }
        return AccountPicker.newChooseAccountIntent(builder.build())
    }

    /**
     * Extracts the chosen Google [Account] from the system account picker result.
     */
    fun extractAccountFromPickerResult(data: Intent?): Account? {
        val name = data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME) ?: return null
        val type = data.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE) ?: GOOGLE_ACCOUNT_TYPE
        return if (name.isNotBlank()) Account(name, type) else null
    }

    /**
     * Initiates Google Identity Authorization directly with the Drive scope.
     * When [account] is provided, authorization is strictly scoped to that account.
     */
    suspend fun authorize(
        activity: Activity,
        account: Account? = null,
    ): GoogleAuthOutcome = runCatching {
        val request = buildRequest(account)
        val result = Identity.getAuthorizationClient(activity)
            .authorize(request)
            .await()

        val pendingIntent = result.pendingIntent
        val accessToken = result.accessToken
        when {
            result.hasResolution() && pendingIntent != null -> {
                GoogleAuthOutcome.NeedsResolution(
                    pendingIntent = pendingIntent,
                    account = account,
                )
            }

            !accessToken.isNullOrBlank() -> {
                if (account != null) {
                    tokenCache.put(account.name, accessToken)
                }
                GoogleAuthOutcome.Authorized(
                    accessToken = accessToken,
                    account = account,
                )
            }

            else -> GoogleAuthOutcome.Failure("Google did not return an access token.")
        }
    }.getOrElse { error ->
        GoogleAuthOutcome.Failure(
            message = formatError(error),
            cause = error,
        )
    }

    /**
     * Parses the result returned after the user completes Google's consent PendingIntent.
     */
    fun parseResolutionResult(
        activity: Activity,
        data: Intent?,
        expectedAccount: Account? = null,
    ): GoogleAuthOutcome = runCatching {
        if (data == null) {
            return GoogleAuthOutcome.Failure("Authorization cancelled.")
        }
        val result = Identity.getAuthorizationClient(activity)
            .getAuthorizationResultFromIntent(data)
        val token = result.accessToken
        if (!token.isNullOrBlank()) {
            if (expectedAccount != null) {
                tokenCache.put(expectedAccount.name, token)
            }
            GoogleAuthOutcome.Authorized(
                accessToken = token,
                account = expectedAccount,
            )
        } else {
            GoogleAuthOutcome.Failure("Authorization completed without an access token.")
        }
    }.getOrElse { error ->
        GoogleAuthOutcome.Failure(
            message = formatError(error),
            cause = error,
        )
    }

    /**
     * Returns a cached access token or silently requests a fresh one for [email].
     * Returns null if interactive user consent/re-authentication is required.
     */
    suspend fun getOrRefreshAccessToken(email: String): String? {
        tokenCache.get(email)?.let { return it }
        return runCatching {
            val account = Account(email, GOOGLE_ACCOUNT_TYPE)
            val result = Identity.getAuthorizationClient(appContext)
                .authorize(buildRequest(account))
                .await()
            val token = result.accessToken
            if (!result.hasResolution() && !token.isNullOrBlank()) {
                tokenCache.put(email, token)
                token
            } else {
                null
            }
        }.getOrNull()
    }

    private fun buildRequest(account: Account?): AuthorizationRequest {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_SCOPE)))
        if (account != null) {
            builder.setAccount(account)
        }
        return builder.build()
    }

    private fun formatError(error: Throwable): String = when (error) {
        is ApiException -> "Google authorization failed (code ${error.statusCode})."
        else -> error.localizedMessage ?: "Google authorization failed."
    }

    companion object {
        const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive"
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
    }
}

package com.ksm.cloudpool.data.auth

import android.accounts.Account
import android.app.PendingIntent

sealed interface GoogleAuthOutcome {
    data class Authorized(
        val accessToken: String,
        val account: Account? = null,
    ) : GoogleAuthOutcome

    data class NeedsResolution(
        val pendingIntent: PendingIntent,
        val account: Account? = null,
    ) : GoogleAuthOutcome

    data class Failure(
        val message: String,
        val cause: Throwable? = null,
    ) : GoogleAuthOutcome
}

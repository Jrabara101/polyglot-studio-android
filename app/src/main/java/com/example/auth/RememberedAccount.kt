package com.example.auth

import android.content.Context

/**
 * The last account that can be signed back into, shown as "Continue as …" on the sign-in screen.
 * Holds display details only: no passwords, ID tokens or refresh tokens are ever stored here.
 */
data class RememberedAccount(
    val uid: String,
    val displayName: String,
    val email: String?
) {
    /** One letter for the avatar circle. */
    val initial: String
        get() = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
}

/**
 * Builds the account to remember, or null when the user cannot sign back in after signing out.
 * Username-only (anonymous) accounts have no login, so remembering them would offer a
 * "Continue as …" button that can never work.
 */
fun rememberableAccount(
    uid: String,
    isAnonymous: Boolean,
    displayName: String?,
    email: String?
): RememberedAccount? {
    if (uid.isBlank() || isAnonymous) return null
    val name = displayName?.trim().orEmpty()
        .ifBlank { email?.substringBefore('@')?.trim().orEmpty() }
        .ifBlank { "Polyglot Learner" }
    return RememberedAccount(uid = uid, displayName = name, email = email?.trim()?.ifBlank { null })
}

/** Keeps one [RememberedAccount] on this phone. Survives sign-out; cleared by "Forget". */
class RememberedAccountStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): RememberedAccount? {
        val uid = prefs.getString(KEY_UID, null)?.takeIf { it.isNotBlank() } ?: return null
        val name = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() } ?: return null
        return RememberedAccount(uid = uid, displayName = name, email = prefs.getString(KEY_EMAIL, null))
    }

    fun save(account: RememberedAccount) {
        prefs.edit()
            .putString(KEY_UID, account.uid)
            .putString(KEY_NAME, account.displayName)
            .putString(KEY_EMAIL, account.email)
            .apply()
    }

    fun forget() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "polyglot_remembered_account"
        const val KEY_UID = "uid"
        const val KEY_NAME = "displayName"
        const val KEY_EMAIL = "email"
    }
}

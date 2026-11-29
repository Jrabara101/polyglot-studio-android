package com.example.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        Log.w(TAG, "default_web_client_id unavailable for silent sign-in", e)
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(context, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                Firebase.auth.signInWithCredential(authCredential).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in skipped: ${e.message}")
            onUnauthenticated()
        }
    }
}

/**
 * Turns a Google sign-in failure into something a learner can act on. Google reports an
 * app whose signing fingerprint is not registered in Firebase as error 28444 / "Developer
 * console is not set up correctly", which otherwise reaches the screen as gibberish.
 */
internal fun googleSignInErrorMessage(raw: String?): String {
    val msg = raw.orEmpty()
    return when {
        isGoogleConfigFailure(msg) ->
            "Google sign-in isn't set up for this version of the app yet. " +
                "(Its SHA-1 fingerprint is missing in Firebase project settings.)"
        "ERROR_CREDENTIAL_ALREADY_IN_USE" in msg || "already associated" in msg ||
            "already in use" in msg ->
            "That Google account already has its own Polyglot Studio account. " +
                "Choose a different Google account to save this one."
        msg.isBlank() -> "Google sign-in failed. Please try again."
        else -> msg
    }
}

/**
 * True when Google refused the app itself rather than the learner backing out. An unregistered
 * signing fingerprint shows up as 28444 / DEVELOPER_ERROR, or — after an account is picked — as
 * "[16] Account reauth failed", which Android reports as a *cancellation*.
 */
internal fun isGoogleConfigFailure(raw: String?): Boolean {
    val msg = raw.orEmpty()
    return "28444" in msg || "Developer console" in msg || "DEVELOPER_ERROR" in msg ||
        "reauth failed" in msg
}

/** Shows Google's account picker and returns a Firebase credential for the chosen account. */
private suspend fun requestGoogleCredential(
    activity: Activity,
    credentialManager: CredentialManager,
    clientId: String,
    onlyPreviouslyUsedAccounts: Boolean
): AuthCredential {
    val option = if (onlyPreviouslyUsedAccounts) {
        GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(false)
            .build()
    } else {
        GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    }
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = credentialManager.getCredential(activity, request).credential
    if (credential !is CustomCredential || credential.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        error("Unexpected credential type returned.")
    }
    val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
    return GoogleAuthProvider.getCredential(googleIdToken, null)
}

private fun webClientIdOrNull(context: Context): String? = try {
    context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
} catch (e: Exception) {
    null
}

/**
 * Signs in with Google. With [preferPreviousAccount] (the "Continue as …" button) it first
 * offers only accounts that already used this app, so the learner usually just taps once; if
 * none is found it falls back to the full Google account picker.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    preferPreviousAccount: Boolean = false
) {
    val clientId = webClientIdOrNull(context)
    if (clientId == null) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }

    val activity = context as? Activity
    if (activity == null) {
        onAuthError("Unable to start Google Sign-In from non-activity context")
        return
    }

    scope.launch {
        try {
            val authCredential = if (preferPreviousAccount) {
                try {
                    requestGoogleCredential(activity, credentialManager, clientId, onlyPreviouslyUsedAccounts = true)
                } catch (e: NoCredentialException) {
                    requestGoogleCredential(activity, credentialManager, clientId, onlyPreviouslyUsedAccounts = false)
                }
            } else {
                requestGoogleCredential(activity, credentialManager, clientId, onlyPreviouslyUsedAccounts = false)
            }
            Firebase.auth.signInWithCredential(authCredential).await()
            onAuthSuccess()
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            if (isGoogleConfigFailure(e.message)) onAuthError(googleSignInErrorMessage(e.message))
            else onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(googleSignInErrorMessage(e.localizedMessage))
        }
    }
}

/**
 * Attaches a Google login to the current username-only (anonymous) account. The user ID stays
 * the same, so XP, streak, mastery and saved phrases are kept, and afterwards the learner can
 * sign out and back in with Google.
 */
fun linkCurrentAccountWithGoogle(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onLinked: (FirebaseUser) -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit = {}
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("You're not signed in.")
        return
    }
    val clientId = webClientIdOrNull(context)
    val activity = context as? Activity
    if (clientId == null || activity == null) {
        onError("Google Sign-In isn't available on this screen.")
        return
    }

    scope.launch {
        try {
            val authCredential = requestGoogleCredential(
                activity, credentialManager, clientId, onlyPreviouslyUsedAccounts = false
            )
            val linked = user.linkWithCredential(authCredential).await().user ?: user
            onLinked(linked)
        } catch (e: GetCredentialCancellationException) {
            if (isGoogleConfigFailure(e.message)) onError(googleSignInErrorMessage(e.message))
            else onCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthUserCollisionException) {
            Log.w(TAG, "Google account already belongs to another user", e)
            onError(googleSignInErrorMessage("ERROR_CREDENTIAL_ALREADY_IN_USE"))
        } catch (e: Exception) {
            Log.e(TAG, "Linking account with Google failed", e)
            onError(googleSignInErrorMessage(e.localizedMessage))
        }
    }
}

/** Minimum age allowed to use the app. */
const val MINIMUM_AGE = 13

private val USERNAME_PATTERN = Regex("^[A-Za-z0-9_.]{3,20}$")

/** Returns an error message for an invalid username, or null when it is valid. */
fun validateUsername(raw: String): String? {
    val name = raw.trim()
    return when {
        name.length < 3 -> "Username must be at least 3 characters."
        name.length > 20 -> "Username must be 20 characters or fewer."
        !USERNAME_PATTERN.matches(name) -> "Use only letters, numbers, dots, and underscores."
        else -> null
    }
}

/**
 * Age in whole years for a birthday given as UTC-midnight millis (what the Material3 DatePicker
 * returns), measured against today's local date. Uses Calendar because minSdk is 24 (no java.time).
 */
fun ageFromBirthdayMillis(birthdayUtcMillis: Long, now: Calendar = Calendar.getInstance()): Int {
    val birth = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = birthdayUtcMillis
    }
    var age = now.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
    val nowMonth = now.get(Calendar.MONTH)
    val birthMonth = birth.get(Calendar.MONTH)
    if (nowMonth < birthMonth ||
        (nowMonth == birthMonth && now.get(Calendar.DAY_OF_MONTH) < birth.get(Calendar.DAY_OF_MONTH))
    ) {
        age--
    }
    return age
}

/**
 * True while a new account is being created. Anonymous sign-in flips the auth state before the
 * username is attached, so the app root keeps showing the auth screen until this clears —
 * otherwise the profile would be created with the default "Polyglot Learner" name.
 */
object AccountSetupGate {
    val isPending = MutableStateFlow(false)
}

/**
 * Creates an account backed by an anonymous Firebase user and attaches [username] as its display
 * name. The birthday is checked on-device only and is never stored. Requires the "Anonymous"
 * provider in Firebase Console → Authentication → Sign-in method. The account can later be
 * upgraded to Google (or another provider) with linkWithCredential() without losing progress.
 */
fun onCreateAccountClicked(
    username: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        AccountSetupGate.isPending.value = true
        try {
            val user = Firebase.auth.signInAnonymously().await().user
                ?: error("Account creation returned no user.")
            try {
                user.updateProfile(
                    userProfileChangeRequest { displayName = username.trim() }
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The account exists; it just falls back to the default name.
                Log.w(TAG, "Account created but saving the username failed", e)
            }
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Account creation failed", e)
            val msg = e.localizedMessage.orEmpty()
            onAuthError(
                if ("ADMIN_ONLY_OPERATION" in msg || "OPERATION_NOT_ALLOWED" in msg || "restricted" in msg)
                    "Account creation is not enabled. Turn on the Anonymous provider in Firebase Console → Authentication → Sign-in method."
                else msg.ifBlank { "Could not create your account. Please try again." }
            )
        } finally {
            AccountSetupGate.isPending.value = false
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

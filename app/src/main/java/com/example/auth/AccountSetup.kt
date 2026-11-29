package com.example.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.data.repository.ProgressRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AccountSetup"

/** A message for the sign-in screen after the app signed someone out on its own. */
object SignInNotice {
    val message = MutableStateFlow<String?>(null)
}

const val UNDER_AGE_MESSAGE =
    "Sorry, you're not able to use Polyglot Studio right now. It's for learners aged $MINIMUM_AGE and up."

/**
 * Whether a signed-in learner still has to pick a username and pass the age check.
 *
 * Username accounts did both when they were created. A Google account arrives with the person's
 * real Google name and no age check, so it needs setup until its name is a valid username that
 * differs from the Google name. [markedDone] covers the rare case where someone deliberately
 * picks a username equal to their Google name.
 */
internal fun needsAccountSetup(
    isAnonymous: Boolean,
    displayName: String?,
    googleName: String?,
    markedDone: Boolean
): Boolean {
    if (isAnonymous || markedDone) return false
    val name = displayName?.trim().orEmpty()
    if (validateUsername(name) != null) return true
    return googleName != null && name == googleName.trim()
}

fun FirebaseUser.needsAccountSetup(store: AccountSetupStore): Boolean = needsAccountSetup(
    isAnonymous = isAnonymous,
    displayName = displayName,
    googleName = providerData.firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID }?.displayName,
    markedDone = store.isDone(uid)
)

/** Remembers on this phone which accounts finished setup. Holds user IDs only. */
class AccountSetupStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("polyglot_account_setup", Context.MODE_PRIVATE)

    fun isDone(uid: String): Boolean = prefs.getBoolean(uid, false)

    fun markDone(uid: String) {
        prefs.edit().putBoolean(uid, true).apply()
    }
}

/**
 * Saves the chosen [username] as the account's name (in Firebase Auth and, if it already
 * exists, the learner's profile) so the real Google name is no longer shown in the app.
 */
fun completeAccountSetup(
    context: Context,
    user: FirebaseUser,
    username: String,
    scope: CoroutineScope,
    onDone: () -> Unit,
    onError: (String) -> Unit
) {
    val name = username.trim()
    scope.launch {
        try {
            user.updateProfile(userProfileChangeRequest { displayName = name }).await()
            try {
                ProgressRepository(context).renameProfileIfExists(name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The login name is saved; the profile picks it up on the next rename or write.
                Log.w(TAG, "Saved username but could not rename the existing profile", e)
            }
            AccountSetupStore(context).markDone(user.uid)
            onDone()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Saving the username failed", e)
            onError(e.localizedMessage?.ifBlank { null } ?: "Couldn't save your username. Please try again.")
        }
    }
}

/**
 * The learner is under [MINIMUM_AGE]: remove the just-created login (nothing else has been
 * stored for it yet), forget it on this phone, and return to the sign-in screen with a message.
 */
fun declineUnderAgeAccount(
    context: Context,
    user: FirebaseUser,
    credentialManager: CredentialManager,
    scope: CoroutineScope
) {
    SignInNotice.message.value = UNDER_AGE_MESSAGE
    val remembered = RememberedAccountStore(context)
    if (remembered.read()?.uid == user.uid) remembered.forget()
    scope.launch {
        // Deleting the login closes this screen, which cancels its scope: finish regardless.
        withContext(NonCancellable) {
            try {
                user.delete().await()
            } catch (e: Exception) {
                Log.w(TAG, "Could not delete the under-age login; signing out instead", e)
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            }
            Firebase.auth.signOut()
        }
    }
}

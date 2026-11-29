package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import com.example.auth.completeAccountSetup
import com.example.auth.declineUnderAgeAccount
import com.example.auth.signOut
import com.google.firebase.auth.FirebaseUser

/**
 * One-time step after a first Google sign-in: pick a username (replacing the real Google name),
 * confirm age, and agree to the Terms. Backing out signs the learner out again.
 */
@Composable
fun FinishAccountSetupScreen(
    user: FirebaseUser,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    )

    CreateAccountDialog(
        isSubmitting = isSaving,
        errorMessage = error,
        title = "Finish setting up",
        confirmLabel = "Continue",
        submittingLabel = "Saving…",
        dismissLabel = "Sign out",
        consentText = "Your username is what others see instead of your Google name. By continuing " +
            "you agree to the Terms and Conditions and Privacy Policy. If you're under 18, a parent " +
            "or guardian must agree too.",
        onDismiss = { signOut(credentialManager, scope) },
        onUnderAge = { declineUnderAgeAccount(context, user, credentialManager, scope) },
        onSubmit = { username ->
            error = null
            isSaving = true
            completeAccountSetup(
                context = context,
                user = user,
                username = username,
                scope = scope,
                onDone = {
                    isSaving = false
                    onFinished()
                },
                onError = { msg ->
                    isSaving = false
                    error = msg
                }
            )
        }
    )
}

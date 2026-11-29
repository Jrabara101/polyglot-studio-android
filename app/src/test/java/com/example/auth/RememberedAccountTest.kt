package com.example.auth

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RememberedAccountTest {

    @Test fun usernameOnlyAccount_isNeverRemembered() =
        assertNull(rememberableAccount("uid1", isAnonymous = true, displayName = "JohnrickRabara", email = null))

    @Test fun blankUid_isNeverRemembered() =
        assertNull(rememberableAccount("", isAnonymous = false, displayName = "A", email = null))

    @Test fun googleAccount_keepsNameAndEmail() {
        val acc = rememberableAccount("uid1", false, " JohnrickRabara ", "jr@example.com")!!
        assertEquals("JohnrickRabara", acc.displayName)
        assertEquals("jr@example.com", acc.email)
        assertEquals("J", acc.initial)
    }

    @Test fun missingName_fallsBackToEmailThenDefault() {
        assertEquals("learner", rememberableAccount("u", false, "  ", "learner@example.com")!!.displayName)
        assertEquals("Polyglot Learner", rememberableAccount("u", false, null, null)!!.displayName)
    }

    @Test fun store_survivesReadsAndForgets() {
        val store = RememberedAccountStore(ApplicationProvider.getApplicationContext())
        store.forget()
        assertNull(store.read())

        store.save(RememberedAccount("uid9", "Ana", null))
        assertEquals(RememberedAccount("uid9", "Ana", null), store.read())

        store.forget()
        assertNull(store.read())
    }

    @Test fun unregisteredFingerprint_getsActionableMessage() {
        val msg = googleSignInErrorMessage("[28444] Developer console is not set up correctly.")
        assertTrue(msg.contains("SHA-1"))
    }

    @Test fun reauthFailedAfterPickingAccount_isConfigFailureNotCancel() {
        assertTrue(isGoogleConfigFailure("[16] Account reauth failed."))
        assertTrue(googleSignInErrorMessage("[16] Account reauth failed.").contains("SHA-1"))
        // A learner closing the picker is still a plain cancel.
        assertTrue(!isGoogleConfigFailure("[16] activity is cancelled by the user."))
    }

    @Test fun googleAccountAlreadyUsed_explainsChoice() {
        val msg = googleSignInErrorMessage("ERROR_CREDENTIAL_ALREADY_IN_USE")
        assertTrue(msg.contains("already has its own Polyglot Studio account"))
    }

    @Test fun otherErrors_passThrough() {
        assertEquals("Network error", googleSignInErrorMessage("Network error"))
        assertEquals("Google sign-in failed. Please try again.", googleSignInErrorMessage(null))
    }
}

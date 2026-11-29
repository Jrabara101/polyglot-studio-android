package com.example.auth

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountSetupTest {

    @Test fun newGoogleAccountWithFullName_needsSetup() =
        assertTrue(needsAccountSetup(false, "JOHNRICK RABARA", "JOHNRICK RABARA", markedDone = false))

    @Test fun singleWordGoogleName_stillNeedsSetup_forTheAgeCheck() =
        assertTrue(needsAccountSetup(false, "Johnrick", "Johnrick", markedDone = false))

    @Test fun missingName_needsSetup() =
        assertTrue(needsAccountSetup(false, null, null, markedDone = false))

    @Test fun afterPickingUsername_noSetup() =
        assertFalse(needsAccountSetup(false, "jr_polyglot", "JOHNRICK RABARA", markedDone = false))

    @Test fun usernameAccountSavedWithGoogle_noSetup() =
        // Created with a username (age-checked then), later linked to Google.
        assertFalse(needsAccountSetup(false, "JohnrickRabara", "JOHNRICK RABARA", markedDone = false))

    @Test fun usernameOnlyAccount_neverNeedsSetup() =
        assertFalse(needsAccountSetup(true, "JohnrickRabara", null, markedDone = false))

    @Test fun usernameEqualToGoogleName_acceptedOnceMarkedDone() =
        assertFalse(needsAccountSetup(false, "Johnrick", "Johnrick", markedDone = true))

    @Test fun store_remembersPerUser() {
        val store = AccountSetupStore(ApplicationProvider.getApplicationContext())
        assertFalse(store.isDone("uidA"))
        store.markDone("uidA")
        assertTrue(store.isDone("uidA"))
        assertFalse(store.isDone("uidB"))
    }
}

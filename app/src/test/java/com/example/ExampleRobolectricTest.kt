package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.CrmViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("StitchCRM", appName)
  }

  @Test
  fun `register and login with credentials flow`() {
    val application = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = CrmViewModel(application)

    // User is initially null
    assertNull(viewModel.currentUserRole.value)
    assertNull(viewModel.currentUserName.value)

    // Register a brand new Merchandiser user
    val registerSuccess = viewModel.registerUser("Aman", "secret123", "Merchandiser")
    assertTrue(registerSuccess)

    // Registering the exact same username again should fail
    val duplicateSuccess = viewModel.registerUser("Aman", "other_pass", "Admin")
    assertFalse(duplicateSuccess)

    // Login with incorrect password should return an error message
    val failureMessage = viewModel.loginWithCredentials("Aman", "wrong_password")
    assertEquals("Incorrect password. Please try again.", failureMessage)

    // Login with wrong user should return an unregistered message
    val notFoundMessage = viewModel.loginWithCredentials("NotRegistered", "pass")
    assertEquals("Username is not registered. Please sign up.", notFoundMessage)

    // Successful login should return null error and update active viewModel states
    val successMessage = viewModel.loginWithCredentials("Aman", "secret123")
    assertNull(successMessage)
    assertEquals("Merchandiser", viewModel.currentUserRole.value)
    assertEquals("Aman", viewModel.currentUserName.value)
  }
}

package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.model.UserRole
import com.example.ui.auth.LoginScreen
import com.example.ui.theme.PilingNotesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h900dp-xhdpi")
class LoginScreenTest {
  @get:Rule val composeRule = createComposeRule()

  private fun setLoginScreen(onSignIn: (String, UserRole) -> Unit = { _, _ -> }) {
    composeRule.setContent {
      PilingNotesTheme(language = "ar") {
        LoginScreen(
          language = "ar",
          onToggleLanguage = {},
          onSignIn = onSignIn,
        )
      }
    }
  }

  @Test
  fun `all three roles are offered and a role is required`() {
    var signedIn: Pair<String, UserRole>? = null
    setLoginScreen { name, role -> signedIn = name to role }

    composeRule.onNodeWithTag("login_screen").assertExists()
    composeRule.onNodeWithTag("login_role_technician").assertExists()
    composeRule.onNodeWithTag("login_role_supervisor").assertExists()
    composeRule.onNodeWithTag("login_role_engineer").assertExists()

    composeRule.onNodeWithTag("login_submit").performScrollTo().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("login_error").assertExists()
    assertNull(signedIn)
  }

  @Test
  fun `supervisor sign-in passes name and role`() {
    var signedIn: Pair<String, UserRole>? = null
    setLoginScreen { name, role -> signedIn = name to role }

    composeRule.onNodeWithTag("login_role_supervisor").performClick()
    composeRule.onNodeWithTag("login_name").performTextInput("سالم العتيبي")
    composeRule.onNodeWithTag("login_password").performScrollTo().performTextInput("1234")
    composeRule.onNodeWithTag("login_submit").performScrollTo().performClick()

    composeRule.waitUntil(timeoutMillis = 3_000) { signedIn != null }
    composeRule.waitForIdle()

    assertEquals("سالم العتيبي", signedIn?.first)
    assertEquals(UserRole.SUPERVISOR, signedIn?.second)
  }
}
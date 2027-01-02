package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `main activity navigates from cover to map select to 3d world cleanly`() {
    composeRule.onNodeWithTag("game_cover_root").assertIsDisplayed()
    composeRule.onNodeWithTag("cover_start_game_button").assertIsDisplayed()
    composeRule.onNodeWithTag("cover_start_game_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("map_selection_root").assertIsDisplayed()
    composeRule.onNodeWithTag("map_select_launch_button").assertIsDisplayed()
    composeRule.onNodeWithTag("map_select_launch_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("anno_diorama_root").assertIsDisplayed()
    composeRule.onNodeWithTag("native_opengl_view").assertIsDisplayed()

    composeRule.onNodeWithTag("return_to_map_select_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("map_selection_root").assertIsDisplayed()
  }
}

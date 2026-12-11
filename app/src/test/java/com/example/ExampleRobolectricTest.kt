package com.example

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.BillItemDraft
import com.example.core.model.PublicSettings
import com.example.core.model.SyncStatus
import com.example.core.model.UserProfile
import com.example.ui.theme.MolviCncTheme
import com.example.ui.user.BillFormState
import com.example.ui.user.UserHomeScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `app name string is MOLVI CNC`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("MOLVI CNC", appName)
  }

  @Test
  fun `user home screen renders roman urdu sections and live calculation`() {
    var addItemClicked = false
    var generateClicked = false
    val state = BillFormState(
      customerName = "Usman Steel",
      customerMobile = "03001234567",
      items = listOf(
        BillItemDraft(
          designNo = "11855",
          heightText = "12",
          lengthText = "24",
          gauge = "16",
          qtyText = "2",
          rateText = "50"
        )
      ),
      advanceText = "50"
    )

    composeTestRule.setContent {
      MolviCncTheme {
        UserHomeScreen(
          formState = state,
          settings = PublicSettings.DEFAULT,
          userProfile = UserProfile(uid = "u1", email = "user@gmail.com"),
          syncStatus = SyncStatus.SAVED,
          canOpenModerator = false,
          onOpenDashboard = {},
          onOpenModerator = {},
          onLogoutClick = {},
          onRequestStaffAccess = {},
          onCustomerNameChange = {},
          onCustomerMobileChange = {},
          onBillDateChange = {},
          onAdvanceChange = {},
          onUpdateItemField = { _, _, _, _, _, _, _, _ -> },
          onAddItem = { addItemClicked = true },
          onCopyItem = {},
          onRemoveItem = {},
          onRemoveItemPhoto = {},
          onPhotosSelected = { _, _, _ -> },
          onGenerateBill = { generateClicked = true }
        )
      }
    }

    composeTestRule.waitForIdle()

    // Verify manual Item 1 card & live computed totals (12*24/144 = 2.00 FT, *2 = 4.00 T.FIT, *50 = Rs. 200, -50 = Rs. 150)
    composeTestRule.onNodeWithTag("item_card_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("2.00").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("4.00").assertCountEquals(2)
    composeTestRule.onAllNodesWithText("Rs. 200").assertCountEquals(2)
    composeTestRule.onNodeWithText("Rs. 150").performScrollTo().assertIsDisplayed()

    // Click "+ Aur item jodein" and "Bill Banayein"
    composeTestRule.onNodeWithTag("add_item_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(addItemClicked)

    composeTestRule.onNodeWithTag("generate_bill_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(generateClicked)
  }
}

package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.BillingConnectionStatus
import com.example.model.CloudSyncManager
import com.example.model.PlayBillingManager
import com.example.model.PlayBillingUiState
import com.example.model.PrivacyPolicyCatalog
import com.example.model.ProMemberRecord
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.ProUpgradeDialog
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProMemberDatabaseAndPrivacyTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `pro member username validation and purchase token sha256 digest work correctly`() {
    assertTrue(CloudSyncManager.isValidProUsername("tuner_alex"))
    assertTrue(CloudSyncManager.isValidProUsername("ls1.pro-99"))
    assertFalse(CloudSyncManager.isValidProUsername("ab"))
    assertFalse(CloudSyncManager.isValidProUsername("bad user name!"))

    val digest = PlayBillingManager.sha256Hex("sample_play_token")
    assertEquals(64, digest.length)
    assertTrue(digest.matches(Regex("^[a-f0-9]{64}$")))
  }

  @Test
  fun `privacy policy catalog enforces safe http or https URLs and blocks unsafe schemes`() {
    assertNotNull(PrivacyPolicyCatalog.sanitizeHttpUrl(PrivacyPolicyCatalog.DEFAULT_PRIVACY_POLICY_URL))
    assertEquals(
      "https://example.org/privacy.html",
      PrivacyPolicyCatalog.sanitizeHttpUrl("  https://example.org/privacy.html  ")
    )
    assertNull(PrivacyPolicyCatalog.sanitizeHttpUrl("javascript:alert(1)"))
    assertNull(PrivacyPolicyCatalog.sanitizeHttpUrl("data:text/html,hi"))
    assertNull(PrivacyPolicyCatalog.sanitizeHttpUrl("ftp://example.org/privacy"))
    assertNull(PrivacyPolicyCatalog.sanitizeHttpUrl("not_a_url"))
  }

  @Test
  fun `proUpgradeDialog renders Pro Member Database card, admin roster, and Privacy Policy link`() {
    var privacyClicked = false
    composeTestRule.setContent {
      MyApplicationTheme {
        ProUpgradeDialog(
          billingState = PlayBillingUiState(
            connectionStatus = BillingConnectionStatus.CONNECTED,
            isProUnlocked = true,
            purchaseOrderId = "GPA.3388-1122-4455-99887",
            purchaseTokenHash = "a".repeat(64),
          ),
          onPurchasePro = {},
          onRestorePurchase = {},
          onRefreshCatalog = {},
          onDismiss = {},
          cloudUserEmail = "troymarchant127@gmail.com",
          proMemberRecord = ProMemberRecord(
            id = "admin_uid",
            userId = "admin_uid",
            username = "troy_admin",
            email = "troymarchant127@gmail.com",
            orderId = "GPA.3388-1122-4455-99887",
            purchaseTokenHash = "a".repeat(64),
            proActive = true,
          ),
          proMemberRoster = listOf(
            ProMemberRecord(
              id = "u2",
              userId = "u2",
              username = "payer_bob",
              email = "bob@example.com",
              orderId = "GPA.1111-2222-3333-44444",
              purchaseTokenHash = "b".repeat(64),
              proActive = true,
            )
          ),
          isCurrentUserAdmin = true,
          onOpenPrivacyPolicy = { privacyClicked = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("card_pro_member_database").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("input_pro_member_username").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("card_admin_pro_roster").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("ADMIN PRO MEMBERS ROSTER (1)").assertExists()
    composeTestRule.onNodeWithTag("button_pro_privacy_policy").performScrollTo().performClick()
    assertTrue(privacyClicked)
  }

  @Test
  fun `privacyPolicyDialog shows hosted URL and triggers copy and open callbacks`() {
    var openedUrl: String? = null
    var copiedUrl: String? = null
    composeTestRule.setContent {
      MyApplicationTheme {
        PrivacyPolicyDialog(
          privacyPolicyUrl = "https://gen-lang-client-0528524260.web.app/privacy-policy.html",
          onOpenUrlInBrowser = { openedUrl = it },
          onCopyUrl = { copiedUrl = it },
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("dialog_privacy_policy").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_privacy_policy_url").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_open_privacy_url").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("button_copy_privacy_url").performScrollTo().performClick()
    assertEquals("https://gen-lang-client-0528524260.web.app/privacy-policy.html", openedUrl)
    assertEquals("https://gen-lang-client-0528524260.web.app/privacy-policy.html", copiedUrl)
  }

  @Test
  fun `mainActivity launches and initializes compose UI cleanly`() {
    androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        assertNotNull(activity)
      }
      composeTestRule.waitForIdle()
    }
  }
}

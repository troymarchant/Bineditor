package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.android.billingclient.api.Purchase
import com.example.model.BillingConnectionStatus
import com.example.model.PlayBillingManager
import com.example.model.PlayBillingUiState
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
class PlayBillingTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun createFakePlayPurchaseJson(
    productId: String,
    purchaseStateCode: Int,
    acknowledged: Boolean,
    orderId: String = "GPA.3388-1122-4455-99887",
    token: String = "tok_test_1234567890",
  ): Purchase {
    val json = """
      {
        "orderId": "$orderId",
        "packageName": "com.aistudio.bineditor.zqmvxr",
        "productId": "$productId",
        "purchaseTime": 1763800000000,
        "purchaseState": $purchaseStateCode,
        "purchaseToken": "$token",
        "acknowledged": $acknowledged
      }
    """.trimIndent()
    return Purchase(json, "sig_test")
  }

  @Test
  fun `evaluatePurchases unlocks pro only on PURCHASED target product and flags unacknowledged`() {
    // Billing library Purchase JSON purchaseState: 0 == PURCHASED, 1 == CANCELED, 2/4 == PENDING
    val unackedPurchased = createFakePlayPurchaseJson(
      productId = PlayBillingManager.PRO_PRODUCT_ID,
      purchaseStateCode = 0,
      acknowledged = false,
    )
    val evalUnacked = PlayBillingManager.evaluatePurchases(listOf(unackedPurchased))
    assertTrue("PURCHASED state must unlock Pro", evalUnacked.isUnlocked)
    assertFalse("PURCHASED must not report pending", evalUnacked.isPending)
    assertNotNull(evalUnacked.activePurchase)
    assertEquals(1, evalUnacked.purchasesNeedingAck.size)

    val ackedPurchased = createFakePlayPurchaseJson(
      productId = PlayBillingManager.PRO_PRODUCT_ID,
      purchaseStateCode = 0,
      acknowledged = true,
    )
    val evalAcked = PlayBillingManager.evaluatePurchases(listOf(ackedPurchased))
    assertTrue(evalAcked.isUnlocked)
    assertTrue(evalAcked.purchasesNeedingAck.isEmpty())
  }

  @Test
  fun `evaluatePurchases does not unlock on pending or unrelated product`() {
    // Google Play JSON purchaseState: 4 maps to Purchase.PurchaseState.PENDING
    val pendingPurchase = createFakePlayPurchaseJson(
      productId = PlayBillingManager.PRO_PRODUCT_ID,
      purchaseStateCode = 4,
      acknowledged = false,
    )
    val evalPending = PlayBillingManager.evaluatePurchases(listOf(pendingPurchase))
    assertFalse("PENDING purchase must NOT grant entitlement yet", evalPending.isUnlocked)
    assertTrue("PENDING purchase must set isPending", evalPending.isPending)
    assertNull(evalPending.activePurchase)

    val otherProduct = createFakePlayPurchaseJson(
      productId = "unrelated_other_sku",
      purchaseStateCode = 0,
      acknowledged = true,
    )
    val evalOther = PlayBillingManager.evaluatePurchases(listOf(otherProduct))
    assertFalse(evalOther.isUnlocked)
    assertFalse(evalOther.isPending)
  }

  @Test
  fun `proUpgradeDialog renders price checkout button and console setup info`() {
    composeTestRule.setContent {
      MyApplicationTheme {
        ProUpgradeDialog(
          billingState = PlayBillingUiState(
            connectionStatus = BillingConnectionStatus.CONNECTED,
            productAvailableInPlayStore = true,
            formattedPrice = "$10.00",
            statusMessage = "Ready to unlock HexBin Pro for $10.00",
          ),
          onPurchasePro = {},
          onRestorePurchase = {},
          onRefreshCatalog = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("dialog_pro_upgrade").assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_purchase_pro").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Unlock Pro via Google Play ($10.00)").assertExists()
    composeTestRule.onNodeWithTag("button_restore_purchase").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("button_refresh_billing").performScrollTo().assertIsDisplayed()
  }
}

package com.example.model

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BillingConnectionStatus(val label: String) {
  DISCONNECTED("Disconnected"),
  CONNECTING("Connecting to Google Play..."),
  CONNECTED("Connected to Google Play"),
  UNAVAILABLE("Play Store Unavailable"),
}

data class PlayBillingUiState(
  val productId: String = PlayBillingManager.PRO_PRODUCT_ID,
  val connectionStatus: BillingConnectionStatus = BillingConnectionStatus.DISCONNECTED,
  val isProUnlocked: Boolean = false,
  val isPurchasePending: Boolean = false,
  val isBusy: Boolean = false,
  val productAvailableInPlayStore: Boolean = false,
  val productTitle: String = "HexBin Pro Unlock",
  val productDescription: String = "Full Pro ECU Workbench, Windows Desktop Export & Batch Macro Automation",
  val formattedPrice: String? = null,
  val purchaseOrderId: String? = null,
  val purchaseTimeMs: Long? = null,
  val purchaseTokenHash: String? = null,
  val isAcknowledged: Boolean = false,
  val statusMessage: String = "Ready to connect with Google Play Billing",
  val lastError: String? = null,
)

data class EvaluatedPurchases(
  val isUnlocked: Boolean,
  val isPending: Boolean,
  val activePurchase: Purchase?,
  val purchasesNeedingAck: List<Purchase>,
)

class PlayBillingManager(
  context: Context,
  private val scope: CoroutineScope,
  private val onUserFeedback: (message: String, isError: Boolean) -> Unit = { _, _ -> },
) {

  companion object {
    const val PRO_PRODUCT_ID = "hexbin_pro_unlock"
    const val TARGET_DISPLAY_PRICE = "$10.00"
    private const val PREFS_NAME = "hexbin_play_billing_prefs"
    private const val KEY_IS_PRO = "verified_pro_unlocked"
    private const val KEY_ORDER_ID = "verified_pro_order_id"
    private const val KEY_PURCHASE_TIME = "verified_pro_purchase_time"
    private const val KEY_TOKEN_HASH = "verified_pro_token_hash"
    private const val KEY_ACKNOWLEDGED = "verified_pro_acknowledged"

    fun sha256Hex(raw: String): String {
      val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(raw.toByteArray(Charsets.UTF_8))
      return digest.joinToString("") { "%02x".format(it) }
    }

    fun evaluatePurchases(
      purchases: List<Purchase>,
      targetProductId: String = PRO_PRODUCT_ID,
    ): EvaluatedPurchases {
      val matching = purchases.filter { purchase ->
        purchase.products.contains(targetProductId)
      }
      val purchased = matching.firstOrNull {
        it.purchaseState == Purchase.PurchaseState.PURCHASED
      }
      val pending = matching.any {
        it.purchaseState == Purchase.PurchaseState.PENDING
      }
      val needingAck = matching.filter {
        it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged
      }
      return EvaluatedPurchases(
        isUnlocked = purchased != null,
        isPending = purchased == null && pending,
        activePurchase = purchased,
        purchasesNeedingAck = needingAck,
      )
    }
  }

  private val appContext = context.applicationContext
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _state = MutableStateFlow(loadInitialState())
  val state: StateFlow<PlayBillingUiState> = _state.asStateFlow()

  private var latestProductDetails: ProductDetails? = null
  private var billingClient: BillingClient? = null

  private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
    when (billingResult.responseCode) {
      BillingClient.BillingResponseCode.OK -> {
        if (purchases != null) {
          scope.launch {
            processPurchases(purchases, revokeIfMissing = false, showSuccessToast = true)
          }
        }
      }
      BillingClient.BillingResponseCode.USER_CANCELED -> {
        _state.update {
          it.copy(
            isBusy = false,
            statusMessage = "Purchase canceled by user.",
            lastError = null,
          )
        }
        onUserFeedback("Purchase canceled", false)
      }
      BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
        scope.launch { queryExistingPurchases(showFeedback = true) }
      }
      else -> {
        val msg = formatBillingError("Purchase failed", billingResult)
        _state.update {
          it.copy(isBusy = false, statusMessage = msg, lastError = msg)
        }
        onUserFeedback(msg, true)
      }
    }
  }

  private fun loadInitialState(): PlayBillingUiState {
    val cachedUnlocked = prefs.getBoolean(KEY_IS_PRO, false)
    val cachedOrderId = prefs.getString(KEY_ORDER_ID, null)
    val cachedTime = prefs.getLong(KEY_PURCHASE_TIME, 0L).takeIf { it > 0L }
    val cachedTokenHash = prefs.getString(KEY_TOKEN_HASH, null)
    val cachedAck = prefs.getBoolean(KEY_ACKNOWLEDGED, false)
    return PlayBillingUiState(
      isProUnlocked = cachedUnlocked,
      purchaseOrderId = cachedOrderId,
      purchaseTimeMs = cachedTime,
      purchaseTokenHash = cachedTokenHash,
      isAcknowledged = cachedAck,
      statusMessage = if (cachedUnlocked) {
        "Pro License active — verifying with Google Play..."
      } else {
        "Connecting to Google Play Store ($PRO_PRODUCT_ID)..."
      },
    )
  }

  private fun ensureClient(): BillingClient? {
    billingClient?.let { return it }
    val created = runCatching {
      BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
          PendingPurchasesParams.newBuilder()
            .enableOneTimeProducts()
            .build()
        )
        .enableAutoServiceReconnection()
        .build()
    }.getOrNull()
    billingClient = created
    return created
  }

  fun initializeAndRefresh() {
    val client = ensureClient()
    if (client == null) {
      _state.update {
        it.copy(
          connectionStatus = BillingConnectionStatus.UNAVAILABLE,
          isBusy = false,
          statusMessage = "Google Play Billing service unavailable on this device.",
        )
      }
      return
    }
    if (client.isReady) {
      scope.launch {
        queryProductAndPurchases()
      }
      return
    }

    _state.update {
      it.copy(
        connectionStatus = BillingConnectionStatus.CONNECTING,
        isBusy = true,
        lastError = null,
        statusMessage = "Connecting to Google Play Billing...",
      )
    }

    runCatching {
      client.startConnection(object : BillingClientStateListener {
        override fun onBillingSetupFinished(billingResult: BillingResult) {
          if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            _state.update {
              it.copy(
                connectionStatus = BillingConnectionStatus.CONNECTED,
                statusMessage = "Connected to Google Play Store. Checking product '$PRO_PRODUCT_ID'...",
              )
            }
            scope.launch {
              queryProductAndPurchases()
            }
          } else {
            val err = formatBillingError("Google Play Billing unavailable", billingResult)
            _state.update {
              it.copy(
                connectionStatus = BillingConnectionStatus.UNAVAILABLE,
                isBusy = false,
                statusMessage = err,
                lastError = err,
              )
            }
          }
        }

        override fun onBillingServiceDisconnected() {
          _state.update {
            it.copy(
              connectionStatus = BillingConnectionStatus.DISCONNECTED,
              isBusy = false,
              statusMessage = "Google Play service disconnected. Will reconnect automatically on next request.",
            )
          }
        }
      })
    }.onFailure { err ->
      _state.update {
        it.copy(
          connectionStatus = BillingConnectionStatus.UNAVAILABLE,
          isBusy = false,
          lastError = err.message,
          statusMessage = "Google Play Store not available in this environment.",
        )
      }
    }
  }

  fun refreshPurchasesAndCatalog(showFeedback: Boolean = false) {
    val client = ensureClient() ?: return
    if (!client.isReady) {
      initializeAndRefresh()
      return
    }
    scope.launch {
      queryProductAndPurchases(showFeedback = showFeedback)
    }
  }

  private suspend fun queryProductAndPurchases(showFeedback: Boolean = false) {
    _state.update { it.copy(isBusy = true, lastError = null) }
    queryProProductDetails()
    queryExistingPurchases(showFeedback = showFeedback)
  }

  private suspend fun queryProProductDetails(): ProductDetails? {
    val client = billingClient ?: return null
    val product = QueryProductDetailsParams.Product.newBuilder()
      .setProductId(PRO_PRODUCT_ID)
      .setProductType(BillingClient.ProductType.INAPP)
      .build()
    val params = QueryProductDetailsParams.newBuilder()
      .setProductList(listOf(product))
      .build()

    val result = withContext(Dispatchers.IO) {
      runCatching { client.queryProductDetails(params) }.getOrNull()
    } ?: return null

    if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
      val details = result.productDetailsList?.firstOrNull { it.productId == PRO_PRODUCT_ID }
      latestProductDetails = details
      if (details != null) {
        val offer = details.oneTimePurchaseOfferDetailsList?.firstOrNull()
          ?: @Suppress("DEPRECATION") details.oneTimePurchaseOfferDetails
        val priceText = offer?.formattedPrice
        _state.update {
          it.copy(
            productAvailableInPlayStore = true,
            productTitle = details.name.ifBlank { details.title.ifBlank { it.productTitle } },
            productDescription = details.description.ifBlank { it.productDescription },
            formattedPrice = priceText,
            statusMessage = if (it.isProUnlocked) {
              "HexBin Pro unlocked via Google Play (${priceText ?: TARGET_DISPLAY_PRICE})"
            } else {
              "Ready to unlock HexBin Pro for ${priceText ?: TARGET_DISPLAY_PRICE}"
            },
          )
        }
      } else {
        _state.update {
          it.copy(
            productAvailableInPlayStore = false,
            formattedPrice = null,
            statusMessage = "Product '$PRO_PRODUCT_ID' was not found on Google Play Console yet. Create it as a $TARGET_DISPLAY_PRICE one-time in-app product under com.aistudio.bineditor.zqmvxr.",
          )
        }
      }
      return details
    } else {
      val msg = formatBillingError("Could not load Play Store catalog", result.billingResult)
      _state.update {
        it.copy(
          productAvailableInPlayStore = false,
          statusMessage = msg,
          lastError = msg,
        )
      }
      return null
    }
  }

  private suspend fun queryExistingPurchases(showFeedback: Boolean) {
    val client = billingClient ?: return
    val params = QueryPurchasesParams.newBuilder()
      .setProductType(BillingClient.ProductType.INAPP)
      .build()

    val result = withContext(Dispatchers.IO) {
      runCatching { client.queryPurchasesAsync(params) }.getOrNull()
    }

    if (result == null) {
      _state.update { it.copy(isBusy = false) }
      return
    }

    if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
      processPurchases(
        purchases = result.purchasesList,
        revokeIfMissing = true,
        showSuccessToast = showFeedback,
      )
      if (showFeedback) {
        val current = _state.value
        val msg = when {
          current.isProUnlocked -> "Pro License verified via Google Play."
          current.isPurchasePending -> "Purchase is currently pending settlement in Google Play."
          else -> "No prior '$PRO_PRODUCT_ID' purchase found for this Google account."
        }
        onUserFeedback(msg, false)
      }
    } else {
      val msg = formatBillingError("Purchase restore failed", result.billingResult)
      _state.update {
        it.copy(isBusy = false, lastError = msg, statusMessage = msg)
      }
      if (showFeedback) onUserFeedback(msg, true)
    }
  }

  private suspend fun processPurchases(
    purchases: List<Purchase>,
    revokeIfMissing: Boolean,
    showSuccessToast: Boolean,
  ) {
    val client = billingClient
    val eval = evaluatePurchases(purchases, PRO_PRODUCT_ID)

    var allAcknowledged = eval.activePurchase?.isAcknowledged ?: false
    if (client != null && eval.purchasesNeedingAck.isNotEmpty()) {
      for (purchase in eval.purchasesNeedingAck) {
        val ackParams = AcknowledgePurchaseParams.newBuilder()
          .setPurchaseToken(purchase.purchaseToken)
          .build()
        val ackResult = withContext(Dispatchers.IO) {
          runCatching { client.acknowledgePurchase(ackParams) }.getOrNull()
        }
        if (ackResult?.responseCode == BillingClient.BillingResponseCode.OK) {
          allAcknowledged = true
        }
      }
    }

    if (eval.isUnlocked && eval.activePurchase != null) {
      val p = eval.activePurchase
      val tokenHash = p.purchaseToken.takeIf { it.isNotBlank() }?.let { sha256Hex(it) }
      prefs.edit()
        .putBoolean(KEY_IS_PRO, true)
        .putString(KEY_ORDER_ID, p.orderId)
        .putLong(KEY_PURCHASE_TIME, p.purchaseTime)
        .putString(KEY_TOKEN_HASH, tokenHash)
        .putBoolean(KEY_ACKNOWLEDGED, allAcknowledged)
        .apply()

      _state.update {
        it.copy(
          isProUnlocked = true,
          isPurchasePending = false,
          isBusy = false,
          purchaseOrderId = p.orderId,
          purchaseTimeMs = p.purchaseTime,
          purchaseTokenHash = tokenHash,
          isAcknowledged = allAcknowledged,
          lastError = null,
          statusMessage = "HexBin Pro Unlocked (${p.orderId ?: "Google Play Verified"})",
        )
      }
      if (showSuccessToast) {
        onUserFeedback("Thank you! HexBin Pro is now unlocked.", false)
      }
    } else if (eval.isPending) {
      _state.update {
        it.copy(
          isProUnlocked = false,
          isPurchasePending = true,
          isBusy = false,
          statusMessage = "Payment pending in Google Play. Pro unlocks automatically once payment completes.",
        )
      }
      if (showSuccessToast) {
        onUserFeedback("Purchase is pending payment completion in Google Play.", false)
      }
    } else {
      if (revokeIfMissing) {
        prefs.edit()
          .putBoolean(KEY_IS_PRO, false)
          .remove(KEY_ORDER_ID)
          .remove(KEY_PURCHASE_TIME)
          .remove(KEY_TOKEN_HASH)
          .putBoolean(KEY_ACKNOWLEDGED, false)
          .apply()
      }
      _state.update { st ->
        val stillUnlocked = if (revokeIfMissing) false else st.isProUnlocked
        st.copy(
          isProUnlocked = stillUnlocked,
          isPurchasePending = false,
          isBusy = false,
          purchaseOrderId = if (stillUnlocked) st.purchaseOrderId else null,
          purchaseTimeMs = if (stillUnlocked) st.purchaseTimeMs else null,
          purchaseTokenHash = if (stillUnlocked) st.purchaseTokenHash else null,
          isAcknowledged = if (stillUnlocked) st.isAcknowledged else false,
        )
      }
    }
  }

  fun launchProPurchase(activity: Activity) {
    val client = ensureClient()
    if (client == null || !client.isReady) {
      initializeAndRefresh()
      val msg = "Google Play Store is not ready yet. Ensure Play Store is signed in and try again."
      _state.update { it.copy(statusMessage = msg, lastError = msg) }
      onUserFeedback(msg, true)
      return
    }

    scope.launch {
      _state.update { it.copy(isBusy = true, lastError = null) }
      val details = queryProProductDetails() ?: latestProductDetails
      if (details == null) {
        val msg = "Product '$PRO_PRODUCT_ID' ($TARGET_DISPLAY_PRICE) is not published in Google Play Console yet."
        _state.update {
          it.copy(isBusy = false, statusMessage = msg, lastError = msg)
        }
        onUserFeedback(msg, true)
        return@launch
      }

      val offerToken = details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
        ?: @Suppress("DEPRECATION") details.oneTimePurchaseOfferDetails?.offerToken

      val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
        .setProductDetails(details)
      if (!offerToken.isNullOrBlank()) {
        productParamsBuilder.setOfferToken(offerToken)
      }

      val flowParams = BillingFlowParams.newBuilder()
        .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
        .build()

      val launchResult = withContext(Dispatchers.Main) {
        client.launchBillingFlow(activity, flowParams)
      }
      if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
        val msg = formatBillingError("Unable to open Google Play checkout", launchResult)
        _state.update { it.copy(isBusy = false, statusMessage = msg, lastError = msg) }
        onUserFeedback(msg, true)
      }
    }
  }

  fun endConnection() {
    runCatching { billingClient?.endConnection() }
    billingClient = null
  }

  private fun formatBillingError(prefix: String, result: BillingResult): String {
    val codeLabel = when (result.responseCode) {
      BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> "Billing unavailable on this device"
      BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE -> "Network or Play service unavailable"
      BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> "Product '$PRO_PRODUCT_ID' not yet published on Play Console"
      BillingClient.BillingResponseCode.DEVELOPER_ERROR -> "Play Console configuration mismatch"
      BillingClient.BillingResponseCode.USER_CANCELED -> "Canceled"
      BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED -> "Feature not supported by installed Play Store"
      else -> result.debugMessage.ifBlank { "Error code ${result.responseCode}" }
    }
    return "$prefix: $codeLabel"
  }
}

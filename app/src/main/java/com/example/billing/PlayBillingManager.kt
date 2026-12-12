package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import com.example.model.EffectCatalogs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface BillingFlowStatus {
  data object Idle : BillingFlowStatus
  data class Connecting(val message: String = "Connecting to Google Play Billing...") : BillingFlowStatus
  data class Ready(val productsFound: Int) : BillingFlowStatus
  data class PurchaseSubmittedForVerification(
    val productId: String,
    val orderId: String
  ) : BillingFlowStatus
  data class PendingPayment(val message: String) : BillingFlowStatus
  data class Failed(val message: String) : BillingFlowStatus
  data class Cancelled(val message: String) : BillingFlowStatus
}

private tailrec fun Context?.findHostActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findHostActivity()
  else -> null
}

class PlayBillingManager(
  private val context: Context,
  private val onPurchaseVerifiedPayload: (productId: String, orderId: String, purchaseToken: String) -> Unit
) : PurchasesUpdatedListener {

  private val _status = MutableStateFlow<BillingFlowStatus>(BillingFlowStatus.Idle)
  val status: StateFlow<BillingFlowStatus> = _status.asStateFlow()

  private val _productDetailsMap = MutableStateFlow<Map<String, ProductDetails>>(emptyMap())
  val productDetailsMap: StateFlow<Map<String, ProductDetails>> = _productDetailsMap.asStateFlow()

  private var billingClient: BillingClient? = null

  fun startConnection() {
    if (billingClient?.isReady == true) {
      queryCatalog()
      return
    }
    _status.value = BillingFlowStatus.Connecting()
    try {
      val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
          PendingPurchasesParams.newBuilder()
            .enableOneTimeProducts()
            .enablePrepaidPlans()
            .build()
        )
        .build()
      billingClient = client

      client.startConnection(object : BillingClientStateListener {
        override fun onBillingSetupFinished(result: BillingResult) {
          if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            queryCatalog()
          } else {
            _status.value = BillingFlowStatus.Failed(
              "Google Play Billing unavailable (${result.responseCode}): ${result.debugMessage.ifBlank { "Play Store account or Play Console product IDs required." }}"
            )
          }
        }

        override fun onBillingServiceDisconnected() {
          _status.value = BillingFlowStatus.Failed("Play Billing service disconnected. Tap Retry to reconnect.")
        }
      })
    } catch (t: Throwable) {
      _status.value = BillingFlowStatus.Failed(
        "Google Play Billing is unavailable on this device: ${t.localizedMessage ?: "Play Services missing"}"
      )
    }
  }

  private fun queryCatalog() {
    val client = billingClient ?: return
    val subIds = EffectCatalogs.billingPlans.filter { it.isSubscription }.map {
      QueryProductDetailsParams.Product.newBuilder()
        .setProductId(it.productId)
        .setProductType(BillingClient.ProductType.SUBS)
        .build()
    }
    val inAppIds = EffectCatalogs.billingPlans.filter { !it.isSubscription }.map {
      QueryProductDetailsParams.Product.newBuilder()
        .setProductId(it.productId)
        .setProductType(BillingClient.ProductType.INAPP)
        .build()
    }

    val combined = mutableMapOf<String, ProductDetails>()
    client.queryProductDetailsAsync(
      QueryProductDetailsParams.newBuilder().setProductList(subIds).build()
    ) { res, details ->
      if (res.responseCode == BillingClient.BillingResponseCode.OK) {
        details.forEach { d -> combined[d.productId] = d }
      }
      client.queryProductDetailsAsync(
        QueryProductDetailsParams.newBuilder().setProductList(inAppIds).build()
      ) { res2, details2 ->
        if (res2.responseCode == BillingClient.BillingResponseCode.OK) {
          details2.forEach { d -> combined[d.productId] = d }
        }
        _productDetailsMap.value = combined.toMap()
        _status.value = BillingFlowStatus.Ready(combined.size)
      }
    }
  }

  fun launchPurchase(uiContext: Context, productId: String) {
    val client = billingClient
    if (client == null || !client.isReady) {
      _status.value = BillingFlowStatus.Failed(
        "Google Play Billing client is not connected. Install from Google Play Console test track to complete real purchases."
      )
      return
    }
    val activity = uiContext.findHostActivity()
    if (activity == null) {
      _status.value = BillingFlowStatus.Failed("Unable to locate host Activity for Play Billing sheet.")
      return
    }
    val details = _productDetailsMap.value[productId]
    if (details == null) {
      _status.value = BillingFlowStatus.Failed(
        "Product '$productId' is not yet configured in Google Play Console for this package."
      )
      return
    }

    val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
      .setProductDetails(details)

    val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
    if (offerToken != null) {
      productParamsBuilder.setOfferToken(offerToken)
    }

    val flowParams = BillingFlowParams.newBuilder()
      .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
      .build()

    val launchResult = client.launchBillingFlow(activity, flowParams)
    if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
      _status.value = BillingFlowStatus.Failed(
        "Unable to launch Play Billing (${launchResult.responseCode}): ${launchResult.debugMessage}"
      )
    }
  }

  fun restorePurchases() {
    val client = billingClient
    if (client == null || !client.isReady) {
      startConnection()
      return
    }
    client.queryPurchasesAsync(
      QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
    ) { res, subs ->
      if (res.responseCode == BillingClient.BillingResponseCode.OK) {
        subs.forEach(::handlePurchase)
      }
    }
    client.queryPurchasesAsync(
      QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
    ) { res, inApps ->
      if (res.responseCode == BillingClient.BillingResponseCode.OK) {
        inApps.forEach(::handlePurchase)
      }
    }
  }

  override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
    when (result.responseCode) {
      BillingClient.BillingResponseCode.OK -> {
        purchases?.forEach(::handlePurchase)
      }
      BillingClient.BillingResponseCode.USER_CANCELED -> {
        _status.value = BillingFlowStatus.Cancelled("Purchase cancelled by user.")
      }
      else -> {
        _status.value = BillingFlowStatus.Failed(
          "Payment failed (${result.responseCode}): ${result.debugMessage.ifBlank { "Please verify Play Store payment method." }}"
        )
      }
    }
  }

  private fun handlePurchase(purchase: Purchase) {
    when (purchase.purchaseState) {
      Purchase.PurchaseState.PURCHASED -> {
        if (!purchase.isAcknowledged) {
          val ackParams = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
          billingClient?.acknowledgePurchase(ackParams) { _ -> }
        }
        val productId = purchase.products.firstOrNull() ?: "vexora_pro_monthly"
        val orderId = purchase.orderId ?: "order_${System.currentTimeMillis()}"
        onPurchaseVerifiedPayload(productId, orderId, purchase.purchaseToken)
        _status.value = BillingFlowStatus.PurchaseSubmittedForVerification(productId, orderId)
      }
      Purchase.PurchaseState.PENDING -> {
        _status.value = BillingFlowStatus.PendingPayment(
          "Payment is pending in Google Play. Entitlement will activate after settlement and server verification."
        )
      }
      else -> Unit
    }
  }

  fun release() {
    billingClient?.endConnection()
    billingClient = null
  }
}

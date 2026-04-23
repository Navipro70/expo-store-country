package expo.modules.storecountry

import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.GetBillingConfigParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.PurchasesUpdatedListener
import expo.modules.kotlin.Promise
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.util.concurrent.atomic.AtomicBoolean

class StoreCountryModule : Module() {
  override fun definition() = ModuleDefinition {
    Name("StoreCountry")

    // Spins up a short-lived BillingClient, pulls the storefront country via
    // getBillingConfigAsync, and tears the connection back down. Independent
    // of any other BillingClient the app may have open (e.g. Adapty's).
    // Returns null for every failure mode (no Play Services, setup failure,
    // billing response error, unexpected exception) so JS can fall back.
    AsyncFunction("getStorefrontCountry") { promise: Promise ->
      val context = appContext.reactContext
      if (context == null) {
        promise.resolve(null)
        return@AsyncFunction
      }

      val settled = AtomicBoolean(false)
      val client = try {
        BillingClient.newBuilder(context)
          .setListener(PurchasesUpdatedListener { _, _ -> })
          .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
              .enableOneTimeProducts()
              .build()
          )
          .build()
      } catch (_: Throwable) {
        promise.resolve(null)
        return@AsyncFunction
      }

      fun finish(country: String?) {
        if (settled.compareAndSet(false, true)) {
          promise.resolve(country)
        }
        runCatching { client.endConnection() }
      }

      val listener = object : BillingClientStateListener {
        override fun onBillingSetupFinished(result: BillingResult) {
          if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            finish(null)
            return
          }
          runCatching {
            client.getBillingConfigAsync(
              GetBillingConfigParams.newBuilder().build()
            ) { configResult, config ->
              val country = if (configResult.responseCode == BillingClient.BillingResponseCode.OK) {
                config?.countryCode
              } else {
                null
              }
              finish(country)
            }
          }.onFailure { finish(null) }
        }

        override fun onBillingServiceDisconnected() {
          finish(null)
        }
      }

      runCatching { client.startConnection(listener) }.onFailure { finish(null) }
    }
  }
}

package ir.zertal.shadnex

import android.app.Activity
import android.content.Context
import android.util.Log
import ir.myket.billingclient.IabHelper
import ir.myket.billingclient.util.Purchase
import ir.myket.billingclient.util.Security
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class MyketVipBilling(private val activity: Activity) {
    private val helper = BuildConfig.IAB_PUBLIC_KEY.takeIf { it.isNotBlank() }?.let { publicKey ->
        runCatching { IabHelper(activity, publicKey) }
            .onFailure { Log.w(TAG, "Myket billing setup unavailable (${it.javaClass.simpleName})") }
            .getOrNull()
    }
    private val busy = AtomicBoolean(false)
    private var ready = false
    private var settingUp = false
    private val setupWaiters = mutableListOf<(Boolean) -> Unit>()
    @Volatile private var entitled = false
    @Volatile private var disposed = false

    fun checkVip(callback: (Boolean) -> Unit) {
        if (!begin(callback)) return
        ensureReady { setupOk ->
            if (!setupOk) {
                complete(false, callback)
                return@ensureReady
            }
            try {
                helper!!.queryInventoryAsync(true, listOf(SKU)) { result, inventory ->
                    val purchase = inventory?.getPurchase(SKU)
                    val verified = result.isSuccess && purchase != null &&
                        verifyPurchase(purchase, expectedPayload = null) &&
                        persistVerifiedPurchase(purchase)
                    complete(verified, callback)
                }
            } catch (error: Exception) {
                Log.w(TAG, "Myket inventory query failed (${error.javaClass.simpleName})")
                complete(false, callback)
            }
        }
    }

    fun buyVip(callback: (Boolean) -> Unit) {
        if (!begin(callback)) return
        ensureReady { setupOk ->
            if (!setupOk) {
                complete(false, callback)
                return@ensureReady
            }
            try {
                val payload = createPayload()
                helper!!.launchPurchaseFlow(
                    activity,
                    SKU,
                    { result, purchase ->
                        when {
                            result.isSuccess && purchase != null ->
                                complete(
                                    verifyPurchase(purchase, payload) && persistVerifiedPurchase(purchase),
                                    callback,
                                )
                            result.response == IabHelper.BILLING_RESPONSE_RESULT_ITEM_ALREADY_OWNED ->
                                queryOwnedPurchase(callback)
                            else -> complete(false, callback)
                        }
                    },
                    payload,
                )
            } catch (error: Exception) {
                Log.w(TAG, "Myket purchase flow failed (${error.javaClass.simpleName})")
                complete(false, callback)
            }
        }
    }

    fun hasEntitlement(): Boolean = entitled && !disposed

    fun dispose() {
        disposed = true
        entitled = false
        runCatching { helper?.dispose() }
    }

    private fun begin(callback: (Boolean) -> Unit): Boolean {
        if (disposed || !busy.compareAndSet(false, true)) {
            callback(false)
            return false
        }
        entitled = false
        if (!clearStoredReceipt()) {
            busy.set(false)
            stopServiceIfSessionExists()
            callback(false)
            return false
        }
        return true
    }

    private fun ensureReady(callback: (Boolean) -> Unit) {
        if (disposed || helper == null) {
            callback(false)
            return
        }
        if (ready) {
            callback(true)
            return
        }
        setupWaiters += callback
        if (settingUp) return
        settingUp = true
        try {
            helper.startSetup { result ->
                settingUp = false
                ready = result.isSuccess
                if (!ready) Log.w(TAG, "Myket setup failed (${result.response})")
                val waiters = setupWaiters.toList()
                setupWaiters.clear()
                waiters.forEach { it(ready && !disposed) }
            }
        } catch (error: Exception) {
            settingUp = false
            Log.w(TAG, "Myket setup failed (${error.javaClass.simpleName})")
            val waiters = setupWaiters.toList()
            setupWaiters.clear()
            waiters.forEach { it(false) }
        }
    }

    private fun queryOwnedPurchase(callback: (Boolean) -> Unit) {
        try {
            helper!!.queryInventoryAsync(true, listOf(SKU)) { result, inventory ->
                val purchase = inventory?.getPurchase(SKU)
                val verified = result.isSuccess && purchase != null &&
                    verifyPurchase(purchase, expectedPayload = null) &&
                    persistVerifiedPurchase(purchase)
                complete(verified, callback)
            }
        } catch (error: Exception) {
            Log.w(TAG, "Myket owned purchase query failed (${error.javaClass.simpleName})")
            complete(false, callback)
        }
    }

    private fun verifyPurchase(purchase: Purchase, expectedPayload: String?): Boolean {
        if (purchase.purchaseState != PURCHASED) return false
        if (purchase.packageName != activity.packageName || purchase.sku != SKU) return false
        if (purchase.token.isNullOrBlank()) return false
        val payload = purchase.developerPayload ?: return false
        if (expectedPayload != null && payload != expectedPayload) return false
        if (expectedPayload == null && !RESTORE_PAYLOAD.matches(payload)) return false
        if (purchase.originalJson.isNullOrBlank() || purchase.signature.isNullOrBlank()) return false
        return runCatching {
            Security.verifyPurchase(BuildConfig.IAB_PUBLIC_KEY, purchase.originalJson, purchase.signature)
        }.getOrDefault(false)
    }

    private fun persistVerifiedPurchase(purchase: Purchase): Boolean =
        try {
            savePurchase(activity, purchase)
        } catch (error: Exception) {
            Log.w(TAG, "Could not save verified Myket receipt (${error.javaClass.simpleName})")
            false
        }

    private fun clearStoredReceipt(): Boolean =
        try {
            clearSavedPurchase(activity)
        } catch (error: Exception) {
            Log.w(TAG, "Could not clear saved Myket receipt (${error.javaClass.simpleName})")
            false
        }

    private fun complete(success: Boolean, callback: (Boolean) -> Unit) {
        entitled = success && !disposed
        if (!entitled) {
            clearStoredReceipt()
            stopServiceIfSessionExists()
        }
        busy.set(false)
        callback(entitled)
    }

    private fun stopServiceIfSessionExists() {
        if (runCatching { SessionVault(activity).read() != null }.getOrDefault(false)) {
            runCatching { ShadService.stop(activity) }
                .onFailure { Log.w(TAG, "Could not stop service after VIP verification failure") }
        }
    }

    private fun createPayload(): String {
        val random = ByteArray(PAYLOAD_RANDOM_BYTES).also(secureRandom::nextBytes)
        val encoded = random.joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xff) }
        return "$PAYLOAD_PREFIX$SKU.$encoded".also {
            check(it.length <= MAX_PAYLOAD_LENGTH)
        }
    }

    companion object {
        private const val TAG = "SHADNEX-VIP"
        private const val SKU = "vip_lifetime"
        private const val PURCHASED = 0
        private const val PAYLOAD_RANDOM_BYTES = 32
        private const val MAX_PAYLOAD_LENGTH = 800
        private const val PAYLOAD_PREFIX = "zertal.vip."
        private val RESTORE_PAYLOAD = Regex(
            "^${Regex.escape(PAYLOAD_PREFIX)}${Regex.escape(SKU)}\\.[0-9a-f]{64}$",
        )
        private val secureRandom = SecureRandom()
        private const val PREFS = "verified_myket_purchase"
        private const val RECEIPT_KEY = "signed_receipt"
        private const val SIGNATURE_KEY = "receipt_signature"

        private fun savePurchase(context: Context, purchase: Purchase): Boolean {
            val receipt = purchase.originalJson ?: return false
            val signature = purchase.signature ?: return false
            return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(RECEIPT_KEY, receipt)
                .putString(SIGNATURE_KEY, signature)
                .commit()
        }

        private fun clearSavedPurchase(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(RECEIPT_KEY)
                .remove(SIGNATURE_KEY)
                .commit()

        @JvmStatic
        fun hasVerifiedSavedPurchase(context: Context): Boolean {
            if (BuildConfig.IAB_PUBLIC_KEY.isBlank()) return false
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val receipt = prefs.getString(RECEIPT_KEY, null) ?: return false
            val signature = prefs.getString(SIGNATURE_KEY, null) ?: return false
            return runCatching {
                val json = JSONObject(receipt)
                val product = json.optString("productId", json.optString("sku"))
                val payload = json.optString("developerPayload")
                val validFields = json.optString("packageName") == context.packageName &&
                    product == SKU &&
                    json.optInt("purchaseState", -1) == PURCHASED &&
                    !json.optString("purchaseToken").isNullOrBlank() &&
                    RESTORE_PAYLOAD.matches(payload)
                validFields && Security.verifyPurchase(BuildConfig.IAB_PUBLIC_KEY, receipt, signature)
            }.getOrDefault(false)
        }
    }
}

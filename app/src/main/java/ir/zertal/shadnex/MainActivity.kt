package ir.zertal.shadnex

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.app.Activity
import android.util.Log
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform as ChaquopyAndroidPlatform
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.io.ByteArrayInputStream

class MainActivity : Activity() {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val preferences by lazy { getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE) }
    private val vault by lazy { SessionVault(this) }
    private lateinit var vipBilling: MyketVipBilling
    private lateinit var webView: WebView
    @Volatile private var backend: PyObject? = null
    @Volatile private var destroyed = false
    @Volatile private var pendingPhone = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = AndroidColor.rgb(4, 7, 14)
        window.navigationBarColor = AndroidColor.rgb(4, 7, 14)
        vipBilling = MyketVipBilling(this)
        WebView.setWebContentsDebuggingEnabled(false)
        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.allowFileAccessFromFileURLs = false
            settings.allowUniversalAccessFromFileURLs = false
            settings.setSupportZoom(false)
            addJavascriptInterface(BackendBridge(), "AndroidBackend")
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.toString() != ASSET_URL

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                    url != ASSET_URL

                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse? =
                    if (request.url.toString().startsWith(ASSET_ROOT)) null
                    else WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        403,
                        "Blocked",
                        emptyMap(),
                        ByteArrayInputStream(ByteArray(0)),
                    )

                override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                    if (url != ASSET_URL) view.removeJavascriptInterface("AndroidBackend")
                    super.onPageStarted(view, url, favicon)
                }
            }
        }
        setContentView(webView)

        executor.execute {
            try {
                initializeBackend()
                mainHandler.post {
                    if (!destroyed) webView.loadUrl(ASSET_URL)
                }
            } catch (error: Exception) {
                Log.e(TAG, "Backend initialization failed (${error.javaClass.simpleName})")
                mainHandler.post {
                    if (!destroyed) webView.loadUrl(ASSET_URL)
                }
            }
        }

        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            mainHandler.postDelayed({
                if (!destroyed) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 501)
            }, INTRO_PERMISSION_DELAY_MS)
        }
    }

    private fun initializeBackend() {
        if (!Python.isStarted()) Python.start(ChaquopyAndroidPlatform(applicationContext))
        val module = Python.getInstance().getModule("shadnex_backend")
        module.callAttr("initialize", filesDir.resolve("shadnex").absolutePath)
        module.callAttr("set_name", preferences.getString("full_name", "") ?: "")
        module.callAttr("set_settings", settingsJson().toString())
        backend = module
    }

    private fun module(): PyObject =
        backend ?: throw IllegalStateException("ارتباط با هستهٔ برنامه آماده نیست.")

    private fun settingsJson(): JSONObject = JSONObject().apply {
        put("tired", preferences.getBoolean("tired", true))
        put("present", preferences.getBoolean("present", true))
        put("poll", preferences.getBoolean("poll", true))
        put("alert", preferences.getBoolean("alert", false))
    }

    private fun parseBackendJson(method: String, vararg args: Any?): JSONObject =
        JSONObject(module().callAttr(method, *args).toString())

    private fun requireBackendSuccess(response: JSONObject) {
        if (!response.optBoolean("ok")) {
            throw IllegalStateException(response.optString("error", "درخواست انجام نشد."))
        }
    }

    private fun requireVip() {
        check(vipBilling.hasEntitlement() && MyketVipBilling.hasVerifiedSavedPurchase(this)) {
            "برای ادامه، خرید VIP معتبر مایکت لازم است."
        }
    }

    private fun currentUser(): JSONObject? {
        if (vault.read() == null) return null
        return JSONObject().apply {
            put("name", preferences.getString("full_name", "") ?: "")
            put(
                "account",
                preferences.getString("account", preferences.getString("username", "")) ?: "",
            )
            put("username", preferences.getString("username", "") ?: "")
            put("id", preferences.getString("account_id", "") ?: "")
            put("phone", preferences.getString("phone", "") ?: "")
        }
    }

    private fun invokeBackend(method: String, args: JSONArray): JSONObject {
        requireVip()
        return when (method) {
            "getState" -> JSONObject().apply {
                put(
                    "seen",
                    preferences.getBoolean(
                        "seen",
                        preferences.getBoolean("tips_accepted", false),
                    ),
                )
                put("user", currentUser() ?: JSONObject.NULL)
            }
            "setSeen" -> {
                check(preferences.edit().putBoolean("seen", true).commit()) {
                    "ذخیرهٔ تنظیمات انجام نشد."
                }
                JSONObject().put("ok", true)
            }
            "sendPhone" -> {
                pendingPhone = args.getString(0)
                val response = parseBackendJson("request_login", pendingPhone, "")
                requireBackendSuccess(response)
                JSONObject().put("twoFactor", response.optBoolean("needs_password"))
            }
            "sendPassword" -> {
                check(pendingPhone.isNotBlank()) { "ابتدا شماره موبایل را وارد کنید." }
                val response = parseBackendJson("request_login", pendingPhone, args.getString(0))
                requireBackendSuccess(response)
                check(!response.optBoolean("needs_password")) {
                    "رمز دومرحله‌ای پذیرفته نشد. دوباره تلاش کنید."
                }
                JSONObject().put("ok", true)
            }
            "sendCode" -> {
                val code = args.getString(0)
                val name = args.getString(1).trim()
                val phone = args.getString(2)
                check(phone == pendingPhone && name.isNotBlank()) {
                    "اطلاعات ورود معتبر نیست. دوباره تلاش کنید."
                }
                module().callAttr("set_name", name)
                val response = parseBackendJson("verify_code", code)
                requireBackendSuccess(response)
                val session = response.getString("session")
                val user = JSONObject().apply {
                    put("name", name)
                    put("account", response.optString("account"))
                    put("username", response.optString("username"))
                    put("id", response.optString("id"))
                    put("phone", response.optString("phone", phone))
                }
                try {
                    vault.store(session)
                    check(
                        preferences.edit()
                            .putString("full_name", name)
                            .putString("phone", user.getString("phone"))
                            .putString("username", user.getString("username"))
                            .putString("account", user.getString("account"))
                            .putString("account_id", user.getString("id"))
                            .commit(),
                    ) { "اطلاعات حساب ذخیره نشد." }
                } catch (error: Exception) {
                    vault.clear()
                    throw error
                }
                pendingPhone = ""
                user
            }
            "rename" -> {
                val name = args.getString(0).trim()
                check(name.isNotBlank()) { "نام معتبر نیست." }
                module().callAttr("set_name", name)
                check(preferences.edit().putString("full_name", name).commit()) {
                    "ذخیرهٔ نام انجام نشد."
                }
                JSONObject().put("ok", true)
            }
            "logout" -> {
                module().callAttr("stop")
                stopService(Intent(this, ShadService::class.java))
                vault.clear()
                check(
                    preferences.edit()
                        .remove("phone")
                        .remove("username")
                        .remove("account")
                        .remove("account_id")
                        .commit(),
                ) { "اطلاعات حساب پاک نشد." }
                pendingPhone = ""
                JSONObject().put("ok", true)
            }
            "setOption" -> {
                val key = args.getString(0)
                val enabled = args.getBoolean(1)
                val pythonKey = OPTION_KEYS[key]
                    ?: throw IllegalArgumentException("گزینهٔ ناشناخته.")
                preferences.edit().putBoolean(pythonKey, enabled).apply()
                module().callAttr("update_setting", pythonKey, enabled)
                JSONObject().put("ok", true)
            }
            "getStatus" -> JSONObject(module().callAttr("status").toString())
            "start" -> {
                check(MyketVipBilling.hasVerifiedSavedPurchase(this)) {
                    "خرید VIP معتبر نیست."
                }
                ShadService.start(this)
                JSONObject().put("ok", true)
            }
            else -> throw IllegalArgumentException("درخواست ناشناخته.")
        }
    }

    private inner class BackendBridge {
        @JavascriptInterface
        fun bootstrap(): String = JSONObject().apply {
            put("options", JSONObject().apply {
                put("thanks", preferences.getBoolean("tired", true))
                put("textPresence", preferences.getBoolean("present", true))
                put("pollPresence", preferences.getBoolean("poll", true))
                put("alarm", preferences.getBoolean("alert", false))
            })
        }.toString()

        @JavascriptInterface
        fun call(id: Int, method: String, arguments: String) {
            if (method == "checkVip" || method == "buyVip") {
                mainHandler.post {
                    val callback: (Boolean) -> Unit = { allowed ->
                        completeBridge(id, true, allowed.toString())
                    }
                    if (method == "checkVip") vipBilling.checkVip(callback)
                    else vipBilling.buyVip(callback)
                }
                return
            }
            executor.execute {
                val (success, payload) = try {
                    true to invokeBackend(method, JSONArray(arguments)).toString()
                } catch (error: Exception) {
                    false to JSONObject()
                        .put("error", error.message ?: "درخواست انجام نشد.")
                        .toString()
                }
                mainHandler.post { completeBridge(id, success, payload) }
            }
        }
    }

    private fun completeBridge(id: Int, success: Boolean, payload: String) {
        if (destroyed) return
        webView.evaluateJavascript(
            "window.__backendComplete($id,$success,${JSONObject.quote(payload)})",
            null,
        )
    }

    override fun onPause() {
        webView.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        destroyed = true
        mainHandler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
        vipBilling.dispose()
        webView.removeJavascriptInterface("AndroidBackend")
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "SHADNEX"
        const val PREFERENCES = "shadnex"
        const val ASSET_URL = "file:///android_asset/zertal-ui.html"
        const val ASSET_ROOT = "file:///android_asset/"
        const val INTRO_PERMISSION_DELAY_MS = 8_500L
        val OPTION_KEYS = mapOf(
            "thanks" to "tired",
            "textPresence" to "present",
            "pollPresence" to "poll",
            "alarm" to "alert",
        )
    }
}

package ir.zertal.shadnex

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.chaquo.python.android.AndroidPlatform
import com.chaquo.python.Python
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

private val Ink = Color(0xFF05070B)
private val Cyan = Color(0xFF70D2FF)
private val Mint = Color(0xFF42D392)
private val Red = Color(0xFFFF6876)
private val Muted = Color(0xFF9CA8B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 7, 11)
        window.navigationBarColor = android.graphics.Color.rgb(5, 7, 11)
        setContent { ShadnexApp() }
    }
}

@Composable
private fun ShadnexApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("shadnex", 0) }
    val scope = rememberCoroutineScope()
    var initialized by remember { mutableStateOf(false) }
    var startupError by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf(preferences.getString("full_name", "") ?: "") }
    var hasSession by remember { mutableStateOf(false) }
    var welcomeSeen by remember { mutableStateOf(preferences.getBoolean("welcome_seen", false)) }
    var tipsAccepted by remember { mutableStateOf(preferences.getBoolean("tips_accepted", false)) }
    var nameInput by remember { mutableStateOf("") }
    var loginStep by remember { mutableStateOf("phone") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var loginSuccess by remember { mutableStateOf(false) }
    var loginSuccessChecked by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(1) }
    var showLogout by remember { mutableStateOf(false) }
    var showNameEditor by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(false) }
    var groupCount by remember { mutableIntStateOf(0) }
    var activityCount by remember { mutableIntStateOf(0) }
    var username by remember { mutableStateOf(preferences.getString("username", "") ?: "") }
    var terminal by remember { mutableStateOf(listOf<String>()) }
    var settings by remember {
        mutableStateOf(
            mapOf(
                "tired" to preferences.getBoolean("tired", true),
                "present" to preferences.getBoolean("present", true),
                "poll" to preferences.getBoolean("poll", true),
                "alert" to preferences.getBoolean("alert", false),
            ),
        )
    }
    var consentChecked by remember { mutableStateOf(false) }
    var splashFinished by remember { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    suspend fun backendCall(method: String, vararg args: Any?): String =
        withContext(Dispatchers.IO) {
            if (!Python.isStarted()) Python.start(AndroidPlatform(context.applicationContext))
            Python.getInstance().getModule("shadnex_backend")
                .callAttr(method, *args)
                .toString()
        }

    LaunchedEffect(Unit) {
        val splashStartedAt = System.currentTimeMillis()
        try {
            val session = withContext(Dispatchers.IO) {
                if (!Python.isStarted()) Python.start(AndroidPlatform(context.applicationContext))
                val module = Python.getInstance().getModule("shadnex_backend")
                module.callAttr("initialize", context.filesDir.resolve("shadnex").absolutePath)
                module.callAttr("set_name", fullName)
                module.callAttr("set_settings", settingsJson(settings))
                SessionVault(context).read()
            }
            hasSession = session != null
            if (session != null) ShadService.start(context)
            initialized = true
            if (
                Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } catch (error: Exception) {
            startupError = "راه‌اندازی امن برنامه ناموفق بود. اطلاعات ذخیره‌شده را بررسی کنید."
            initialized = true
        }
        delay((8_000 - (System.currentTimeMillis() - splashStartedAt)).coerceAtLeast(0))
        splashFinished = true
    }

    LaunchedEffect(initialized, hasSession) {
        if (!initialized || !hasSession) return@LaunchedEffect
        while (true) {
            try {
                val state = JSONObject(backendCall("status"))
                connected = state.optBoolean("connected")
                groupCount = state.optInt("group_count")
                activityCount = state.optInt("activity_count")
                username = state.optString("username", username)
                preferences.edit().putString("username", username).apply()
                val events = state.optJSONArray("events")
                if (events != null) {
                    terminal = (0 until events.length()).mapNotNull { index ->
                        events.optJSONObject(index)?.let { "[${it.optString("at")}] ${it.optString("text")}" }
                    }
                }
            } catch (_: Exception) {
                connected = false
            }
            delay(2_500)
        }
    }

    fun changeSetting(key: String, value: Boolean) {
        settings = settings.toMutableMap().also { it[key] = value }
        preferences.edit().putBoolean(key, value).apply()
        scope.launch {
            runCatching { backendCall("update_setting", key, value) }
        }
    }

    suspend fun loginRequest(secret: String = ""): Boolean {
        val response = JSONObject(backendCall("request_login", phone, secret))
        if (!response.optBoolean("ok")) {
            notice = response.optString("error", "درخواست ورود موفق نبود.")
            return false
        }
        if (response.optBoolean("needs_password")) {
            loginStep = "password"
            notice = response.optString("hint").takeIf { it.isNotBlank() }
                ?.let { "رمز دومرحله‌ای لازم است. راهنمای حساب: $it" }
                ?: "رمز دومرحله‌ای حساب را وارد کنید."
        } else {
            loginStep = "code"
            password = ""
            notice = "کد تأیید با سازوکار واقعی شاد درخواست شد."
        }
        return true
    }

    suspend fun submitCode() {
        val response = JSONObject(backendCall("verify_code", code))
        if (!response.optBoolean("ok")) {
            notice = response.optString("error", "ورود تأیید نشد.")
            if (response.optString("status") == "CodeIsExpired") loginStep = "phone"
            return
        }
        val session = response.getString("session")
        withContext(Dispatchers.IO) { SessionVault(context).store(session) }
        code = ""
        preferences.edit()
            .putString("phone", response.optString("phone"))
            .putString("username", response.optString("username"))
            .apply()
        username = response.optString("username")
        loginSuccess = true
        loginSuccessChecked = false
        notice = ""
        delay(3_000)
        loginSuccessChecked = true
        delay(3_000)
        ShadService.start(context)
        hasSession = true
        loginSuccess = false
    }

    MaterialTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Ink,
                contentColor = Color.White,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF0A1B2A), Ink),
                                radius = 950f,
                            ),
                        )
                        .windowInsetsPadding(WindowInsets.systemBars),
                ) {
                    when {
                        !splashFinished -> SplashScreen()
                        !initialized -> LoadingScreen("در حال آماده‌سازی برنامه")
                        loginSuccess -> LoginSuccessScreen(checked = loginSuccessChecked)
                        startupError.isNotBlank() -> MessageScreen(startupError)
                        !welcomeSeen ->
                            OnboardingCard(
                                "سلام کاربر عزیز، از اینکه یکی از محصول‌های کمپانی زرتال رو انتخاب کردی خیلی خوشحال هستیم.",
                                "رد کردن",
                            ) {
                                preferences.edit().putBoolean("welcome_seen", true).apply()
                                welcomeSeen = true
                            }
                        !tipsAccepted ->
                            TipsScreen(
                                checked = consentChecked,
                                onChecked = { consentChecked = it },
                                onNext = {
                                    preferences.edit().putBoolean("tips_accepted", true).apply()
                                    tipsAccepted = true
                                },
                            )
                        fullName.isBlank() ->
                            NameScreen(
                                value = nameInput,
                                onValue = { nameInput = it },
                                busy = busy,
                                onSubmit = {
                                    if (nameInput.trim().split(Regex("\\s+")).size < 2) {
                                        notice = "لطفاً نام و نام خانوادگی را کامل وارد کنید."
                                    } else {
                                        scope.launch {
                                            busy = true
                                            delay(2_000)
                                            fullName = nameInput.trim()
                                            preferences.edit().putString("full_name", fullName).apply()
                                            runCatching { backendCall("set_name", fullName) }
                                                .onFailure { notice = "ثبت نام در سرویس انجام نشد." }
                                            busy = false
                                        }
                                    }
                                },
                                notice = notice,
                            )
                        !hasSession ->
                            LoginScreen(
                                step = loginStep,
                                phone = phone,
                                onPhone = { phone = it },
                                password = password,
                                onPassword = { password = it },
                                code = code,
                                onCode = { code = it },
                                notice = notice,
                                busy = busy,
                                onBack = { loginStep = if (loginStep == "code") "phone" else "phone" },
                                onAction = {
                                    scope.launch {
                                        busy = true
                                        notice = ""
                                        try {
                                            when (loginStep) {
                                                "phone" -> loginRequest()
                                                "password" -> loginRequest(password)
                                                "code" -> submitCode()
                                            }
                                        } catch (_: Exception) {
                                            notice = "فرایند ورود با خطا روبه‌رو شد. اتصال و اطلاعات را بررسی کنید."
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                                onResend = {
                                    scope.launch {
                                        busy = true
                                        runCatching { loginRequest(password) }
                                        busy = false
                                    }
                                },
                            )
                        else -> MainDashboard(
                            name = fullName,
                            phone = preferences.getString("phone", "") ?: "",
                            username = username,
                            connected = connected,
                            groupCount = groupCount,
                            activityCount = activityCount,
                            terminal = terminal,
                            settings = settings,
                            selectedTab = selectedTab,
                            onTab = { selectedTab = it },
                            onSetting = ::changeSetting,
                            onEditName = {
                                editName = fullName
                                showNameEditor = true
                            },
                            onLogout = { showLogout = true },
                            onServiceToggle = {
                                if (connected) {
                                    ShadService.stop(context)
                                    connected = false
                                } else {
                                    ShadService.start(context)
                                }
                            },
                        )
                    }
                    if (notice.isNotBlank() && hasSession && splashFinished) {
                        Text(
                            notice,
                            color = Cyan,
                            fontSize = 13.sp,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    if (showNameEditor) {
        EditNameDialog(
            value = editName,
            onValue = { editName = it },
            onDismiss = { showNameEditor = false },
            onSave = {
                if (editName.trim().split(Regex("\\s+")).size >= 2) {
                    fullName = editName.trim()
                    preferences.edit().putString("full_name", fullName).apply()
                    scope.launch { runCatching { backendCall("set_name", fullName) } }
                    showNameEditor = false
                }
            },
        )
    }
    if (showLogout) {
        Dialog(
            onDismissRequest = { showLogout = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            GlassCard(Modifier.fillMaxWidth(0.9f)) {
                Text(
                    "مطمئنی که می‌خوای بری بیرون؟",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        "خروج از حساب",
                        Modifier.weight(1f),
                        onClick = {
                            showLogout = false
                            scope.launch {
                                busy = true
                                runCatching { backendCall("stop") }
                                ShadService.stop(context)
                                withContext(Dispatchers.IO) { SessionVault(context).clear() }
                                hasSession = false
                                username = ""
                                preferences.edit().remove("username").remove("phone").apply()
                                busy = false
                            }
                        },
                        destructive = true,
                    )
                    GlassButton("نه دستم خورد", Modifier.weight(1f), onClick = { showLogout = false })
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    val alphabet = remember { "!@#%&/0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ" }
    var frame by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableIntStateOf(0) }
    var glow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 5_000) {
            val elapsed = System.currentTimeMillis() - start
            frame++
            revealed = if (elapsed < 2_500) 0 else ((elapsed - 2_500) / (2_500f / 6)).toInt().coerceIn(0, 6)
            delay(55)
        }
        revealed = 6
        glow = true
        delay(3_000)
    }
    val shine by animateFloatAsState(if (glow) 1f else 0f, spring(stiffness = Spring.StiffnessLow), label = "logo-glow")
    Canvas(Modifier.fillMaxSize().background(Color.Black)) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            textSize = 38.sp.toPx()
        }
        val centerX = size.width / 2
        val centerY = size.height / 2
        val spacing = 29.dp.toPx()
        val startX = centerX - spacing * 2.5f
        "ZERTAL".forEachIndexed { index, letter ->
            val shown = index < revealed
            paint.color = if (shown) android.graphics.Color.WHITE else android.graphics.Color.rgb(142, 160, 179)
            paint.clearShadowLayer()
            if (shown && shine > 0f) {
                paint.setShadowLayer(22.dp.toPx() * shine, 0f, 0f, android.graphics.Color.rgb(112, 210, 255))
            }
            val character = if (shown) letter.toString()
            else alphabet[(frame * (index + 5) + index * 7) % alphabet.length].toString()
            drawContext.canvas.nativeCanvas.drawText(
                character,
                startX + index * spacing,
                centerY,
                paint,
            )
        }
        paint.clearShadowLayer()
        paint.color = android.graphics.Color.argb((shine * 210).toInt(), 112, 210, 255)
        paint.textSize = 12.sp.toPx()
        drawContext.canvas.nativeCanvas.drawText(
            "ZERTAL COMPANY",
            centerX,
            centerY + 34.dp.toPx(),
            paint,
        )
    }
}

@Composable
private fun LoadingScreen(message: String) {
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Cyan)
        Spacer(Modifier.height(14.dp))
        Text(message, color = Muted)
    }
}

@Composable
private fun LoginSuccessScreen(checked: Boolean) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(stiffness = 300f, dampingRatio = 0.68f),
        label = "login-success",
    )
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (progress < 0.95f) {
            CircularProgressIndicator(color = Cyan)
        } else {
            Text(
                "✓",
                color = Mint,
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.scale(progress),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(if (checked) "ورود موفق بود" else "در حال تأیید حساب شاد", color = Color.White)
    }
}

@Composable
private fun MessageScreen(message: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        GlassCard(Modifier.fillMaxWidth()) { Text(message, color = Color.White, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun OnboardingCard(message: String, button: String, onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(message, color = Color.White, fontSize = 17.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            GlassButton(button, Modifier.fillMaxWidth(), onContinue)
        }
    }
}

@Composable
private fun TipsScreen(checked: Boolean, onChecked: (Boolean) -> Unit, onNext: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("نکات مهم پیش از شروع", color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            listOf(
                "برای عملکرد درست، اتصال اینترنت پایدار لازم است.",
                "از اتصال ناپایدار و فیلترشکن استفاده نکنید.",
                "شماره و اطلاعات حساب را دقیق وارد کنید؛ کد و رمز فقط برای ورود به شاد استفاده می‌شوند.",
                "محدودیت‌های باتری و اجرای پس‌زمینهٔ اندروید ممکن است اتصال را متوقف کنند.",
                "برای هشدارها، اجازهٔ اعلان و صدای دستگاه را بررسی کنید.",
            ).forEach { item ->
                Text("•  $item", color = Color.White, fontSize = 14.sp, lineHeight = 23.sp)
                Spacer(Modifier.height(8.dp))
            }
            Row(
                Modifier.fillMaxWidth().clickable { onChecked(!checked) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = onChecked)
                Text("مطالب را مطالعه کردم", color = Color.White)
            }
            AnimatedVisibility(checked, enter = fadeIn() + slideInHorizontally { it / 5 }) {
                GlassButton("بعدی", Modifier.fillMaxWidth(), onNext)
            }
        }
    }
}

@Composable
private fun NameScreen(
    value: String,
    onValue: (String) -> Unit,
    busy: Boolean,
    onSubmit: () -> Unit,
    notice: String,
) {
    Column(
        Modifier.fillMaxSize().padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                "جهت ثبت اطلاعات لطفا بصورت دقیق نام و نام خانوادگی خودتون وارد کنید.",
                color = Color.White,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            GlassInput(value, onValue, "نام و نام خانوادگی")
            AnimatedVisibility(value.trim().split(Regex("\\s+")).size >= 2 && !busy) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    GlassButton("تأیید", Modifier.fillMaxWidth(), onSubmit)
                }
            }
            if (busy) {
                Spacer(Modifier.height(15.dp))
                CircularProgressIndicator(color = Cyan, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            if (notice.isNotBlank()) Text(notice, color = Red, fontSize = 13.sp)
        }
    }
}

@Composable
private fun LoginScreen(
    step: String,
    phone: String,
    onPhone: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    code: String,
    onCode: (String) -> Unit,
    notice: String,
    busy: Boolean,
    onBack: () -> Unit,
    onAction: () -> Unit,
    onResend: () -> Unit,
) {
    val title = when (step) {
        "password" -> "رمز دومرحله‌ای شاد"
        "code" -> "تأیید کد ورود"
        else -> "ورود به حساب شاد"
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(title, color = Cyan, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            when (step) {
                "password" -> GlassInput(
                    password,
                    onPassword,
                    "رمز دومرحله‌ای",
                    KeyboardType.Password,
                    mask = true,
                )
                "code" -> {
                    Text(
                        "توی شاد کد ارسال شد. لطفا کد رو وارد کنید. مدیریت ربات در همین برنامه امکان‌پذیر است.",
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassInput(code, onCode, "کد تأیید", KeyboardType.NumberPassword)
                }
                else -> GlassInput(phone, onPhone, "شماره موبایل", KeyboardType.Phone)
            }
            if (notice.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(notice, color = if (notice.contains("موفق")) Mint else Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(16.dp))
            if (busy) {
                CircularProgressIndicator(color = Cyan, modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                GlassButton(
                    when (step) {
                        "password" -> "تأیید رمز"
                        "code" -> "تأیید"
                        else -> "دریافت کد"
                    },
                    Modifier.fillMaxWidth(),
                    onAction,
                )
                if (step == "code") {
                    TextButton(onClick = onResend, modifier = Modifier.fillMaxWidth()) {
                        Text("ارسال دوبارهٔ کد", color = Cyan)
                    }
                }
                if (step != "phone") {
                    TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                        Text("بازگشت", color = Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun MainDashboard(
    name: String,
    phone: String,
    username: String,
    connected: Boolean,
    groupCount: Int,
    activityCount: Int,
    terminal: List<String>,
    settings: Map<String, Boolean>,
    selectedTab: Int,
    onTab: (Int) -> Unit,
    onSetting: (String, Boolean) -> Unit,
    onEditName: () -> Unit,
    onLogout: () -> Unit,
    onServiceToggle: () -> Unit,
) {
    val tabs = listOf("عملیات", "کنترول", "پروفایل")
    Column(Modifier.fillMaxSize().padding(horizontal = 17.dp, vertical = 12.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF17344A)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(name.take(1), color = Cyan, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(if (username.isBlank()) "نام کاربری در دسترس نیست" else "@$username", color = Muted, fontSize = 12.sp)
                }
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (connected) Mint else Red))
                Spacer(Modifier.width(7.dp))
                Text(if (connected) "متصل" else "قطع", color = if (connected) Mint else Red, fontSize = 12.sp)
            }
            Spacer(Modifier.height(11.dp))
            GlassButton(
                if (connected) "توقف فعالیت پس‌زمینه" else "شروع فعالیت پس‌زمینه",
                Modifier.fillMaxWidth(),
                onServiceToggle,
            )
        }
        Spacer(Modifier.height(14.dp))
        GlassTabs(tabs, selectedTab, onTab)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).fillMaxWidth()) {
            tabs.forEachIndexed { index, tab ->
                AnimatedVisibility(
                    visible = selectedTab == index,
                    enter = fadeIn() + slideInHorizontally { if (index == 0) it / 8 else -it / 8 },
                    exit = fadeOut() + slideOutHorizontally { if (index == 0) -it / 8 else it / 8 },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when (index) {
                        0 -> OperationsPage(groupCount, activityCount, settings, terminal)
                        1 -> ControlsPage(settings, onSetting)
                        else -> ProfilePage(name, phone, username, connected, groupCount, onEditName, onLogout)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var draggedPosition by remember { mutableStateOf<Float?>(null) }
    var dragStretch by remember { mutableStateOf(0f) }
    val restingPosition by animateFloatAsState(
        targetValue = (tabs.lastIndex - selected).toFloat(),
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.72f),
        label = "liquid-tab-spring",
    )
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
            .pointerInput(tabs, selected) {
                detectDragGestures(
                    onDragStart = { point ->
                        val segment = ((size.width - 8.dp.toPx()) / tabs.size).coerceAtLeast(1f)
                        draggedPosition = ((point.x - 4.dp.toPx()) / segment).coerceIn(0f, tabs.lastIndex.toFloat())
                        dragStretch = 1f
                    },
                    onDragEnd = {
                        draggedPosition?.let { onSelect(tabs.lastIndex - it.roundToInt()) }
                        draggedPosition = null
                        dragStretch = 0f
                    },
                    onDragCancel = {
                        draggedPosition = null
                        dragStretch = 0f
                    },
                    onDrag = { change, amount ->
                        val segment = ((size.width - 8.dp.toPx()) / tabs.size).coerceAtLeast(1f)
                        draggedPosition = ((draggedPosition ?: restingPosition) + amount.x / segment)
                            .coerceIn(0f, tabs.lastIndex.toFloat())
                        dragStretch = (abs(amount.x / segment) * 3f).coerceIn(0f, 0.35f)
                        change.consume()
                    },
                )
            },
    ) {
        val segment = (maxWidth - 8.dp) / tabs.size
        Box(
            Modifier
                .padding(4.dp)
                .width(segment)
                .fillMaxHeight()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.17f))
                .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(24.dp))
                .graphicsLayer {
                    val position = draggedPosition ?: restingPosition
                    translationX = segment.toPx() * position
                    val stretch = if (draggedPosition == null) 0f else dragStretch
                    scaleX = 1f + stretch * 0.12f
                    scaleY = 1f + stretch * 0.3f
                },
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, label ->
                Box(
                    Modifier.weight(1f).clickable { onSelect(index) }.padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (index == selected) Color.White else Muted, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun ControlsPage(settings: Map<String, Boolean>, onSetting: (String, Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("تنظیمات قابلیت‌ها", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Spacer(Modifier.height(6.dp))
            val rows = listOf(
                "tired" to "گفتن و پاسخ به خسته‌نباشید",
                "present" to "گفتن و اعلام حضور بصورت متنی",
                "poll" to "اعلام حضور بصورت نظرسنجی",
                "alert" to "فعال کردن صدای هشدار ناشی از فعالیت گروه",
            )
            rows.forEachIndexed { index, (key, label) ->
                if (index > 0) Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        Modifier.weight(1f),
                        color = if (settings[key] == true) Color.White else Muted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                    GlassSwitch(settings[key] == true, key == "alert") { onSetting(key, it) }
                }
                if (key == "alert") {
                    AnimatedVisibility(settings[key] == true, enter = fadeIn(), exit = fadeOut()) {
                        Text(
                            "حتما بعد روشن کردن این گزینه صدای گوشی رو بالا ببر تا هنگام فعالیت متوجه بشی.",
                            Modifier.fillMaxWidth().padding(top = 9.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x33FFCE55)).padding(12.dp),
                            color = Color(0xFFFFD873),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OperationsPage(
    groupCount: Int,
    activityCount: Int,
    settings: Map<String, Boolean>,
    terminal: List<String>,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("رویدادهای واقعی برنامه", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF030609)).padding(12.dp).verticalScroll(rememberScrollState()),
            ) {
                if (terminal.isEmpty()) {
                    Text("در انتظار رویدادهای اتصال…", color = Muted, fontSize = 12.sp)
                } else {
                    terminal.takeLast(50).forEach {
                        Text(it, color = Color(0xFF91E8B5), fontSize = 11.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("تعداد گروه‌های شناسایی‌شده", color = Muted, fontSize = 13.sp)
            Text(groupCount.toString(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("فعالیت گروهی دریافت‌شده: $activityCount", color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("وضعیت تنظیمات فعال", color = Cyan, fontWeight = FontWeight.Bold)
            listOf(
                "tired" to "پاسخ خسته‌نباشید",
                "present" to "اعلام حضور متنی",
                "poll" to "اعلام حضور در نظرسنجی",
                "alert" to "صدای هشدار گروه",
            ).forEach { (key, label) ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(9.dp).clip(CircleShape)
                            .background(if (settings[key] == true) Mint else Red),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(label, color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun ProfilePage(
    name: String,
    phone: String,
    username: String,
    connected: Boolean,
    groups: Int,
    onEdit: () -> Unit,
    onLogout: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("پروفایل حساب", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Spacer(Modifier.height(16.dp))
            ProfileRow("نام و نام خانوادگی", name)
            ProfileRow("نام کاربری حساب", if (username.isBlank()) "در دسترس نیست" else "@$username")
            ProfileRow("شماره حساب", if (phone.isBlank()) "در دسترس نیست" else phone)
            ProfileRow("گروه‌های شناسایی‌شده", groups.toString())
            ProfileRow("وضعیت اتصال", if (connected) "متصل" else "قطع")
            Spacer(Modifier.height(10.dp))
            GlassButton("ویرایش نام و نام خانوادگی", Modifier.fillMaxWidth(), onEdit)
            Spacer(Modifier.height(9.dp))
            GlassButton("خروج از حساب", Modifier.fillMaxWidth(), onLogout, destructive = true)
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Muted, fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 13.sp)
    }
}

@Composable
private fun GlassSwitch(checked: Boolean, alert: Boolean, onChecked: (Boolean) -> Unit) {
    val density = LocalDensity.current
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(stiffness = 260f, dampingRatio = 0.71f),
        label = "glass-switch",
    )
    val activeColor = if (alert) Color(0xFFFF9500) else Color(0xFF34C759)
    var draggedPosition by remember { mutableStateOf<Float?>(null) }
    var dragStretch by remember { mutableFloatStateOf(0f) }
    var fingerDown by remember { mutableStateOf(false) }
    var hotspot by remember { mutableStateOf(Offset.Zero) }
    val press by animateFloatAsState(
        targetValue = if (fingerDown) 1f else 0f,
        animationSpec = spring(stiffness = 380f, dampingRatio = 0.58f),
        label = "switch-press",
    )
    val offColor = Color(0xFF39393D)
    Box(
        Modifier
            .width(64.dp)
            .height(28.dp)
            .pointerInput(checked) {
                detectTapGestures(
                    onPress = { point ->
                        fingerDown = true
                        hotspot = point
                        val released = tryAwaitRelease()
                        fingerDown = false
                        if (released) onChecked(!checked)
                    },
                )
            }
            .pointerInput(checked) {
                detectDragGestures(
                    onDragStart = { point ->
                        fingerDown = true
                        hotspot = point
                        draggedPosition = if (checked) 1f else 0f
                    },
                    onDragEnd = {
                        val value = draggedPosition ?: if (checked) 1f else 0f
                        onChecked(value > 0.5f)
                        draggedPosition = null
                        dragStretch = 0f
                        fingerDown = false
                    },
                    onDragCancel = {
                        draggedPosition = null
                        dragStretch = 0f
                        fingerDown = false
                    },
                    onDrag = { change, amount ->
                        fingerDown = true
                        val delta = with(density) { amount.x / 21.dp.toPx() }
                        draggedPosition = ((draggedPosition ?: if (checked) 1f else 0f) + delta)
                            .let { if (it < 0f) it * 0.2f else if (it > 1f) 1f + (it - 1f) * 0.2f else it }
                        hotspot = change.position
                        dragStretch = (abs(delta) * 0.2f).coerceAtMost(0.25f)
                        change.consume()
                    },
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val position = (draggedPosition ?: progress).coerceIn(-0.2f, 1.2f)
            val currentTrack = lerp(offColor, activeColor, position.coerceIn(0f, 1f))
            val radius = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
            drawRoundRect(currentTrack, cornerRadius = radius)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.16f),
                cornerRadius = radius,
                style = Stroke(width = 1.dp.toPx()),
            )
            if (fingerDown) {
                drawCircle(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                        center = hotspot,
                        radius = 48.dp.toPx(),
                    ),
                    radius = 48.dp.toPx(),
                    center = hotspot,
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .absoluteOffset(x = 2.dp, y = 2.dp)
                .size(39.dp, 24.dp)
                .graphicsLayer {
                    val position = (draggedPosition ?: progress).coerceIn(-0.2f, 1.2f)
                    val stretch = dragStretch + abs(position - progress).coerceAtMost(0.18f)
                    translationX = 21.dp.toPx() * position
                    scaleX = 1f + press * 0.5f + stretch
                    scaleY = 1f + press * 0.62f - stretch * 0.45f
                }
                .shadow(5.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color.White, Color(0xFFF8FBFF), Color(0xFFDCE7EF)),
                    ),
                )
                .border(0.7.dp, Color.White.copy(alpha = 0.85f), CircleShape),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.54f), Color.Transparent, Color.Black.copy(alpha = 0.06f)),
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                )
            }
        }
    }
}

@Composable
private fun GlassInput(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    keyboard: KeyboardType = KeyboardType.Text,
    mask: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, color = Muted) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (mask) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Cyan,
            unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
            cursorColor = Cyan,
        ),
        shape = RoundedCornerShape(16.dp),
    )
}

@Composable
private fun GlassButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var hotspot by remember { mutableStateOf(Offset.Zero) }
    var dragOrigin by remember { mutableStateOf(Offset.Zero) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var rippleTrigger by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val buttonTranslationX by animateFloatAsState(
        targetValue = dragOffset.x,
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.45f),
        label = "glass-button-drag-x",
    )
    val buttonTranslationY by animateFloatAsState(
        targetValue = dragOffset.y,
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.45f),
        label = "glass-button-drag-y",
    )
    val buttonScale by animateFloatAsState(
        if (pressed) 1.14f else 1f,
        spring(stiffness = 380f, dampingRatio = 0.42f),
        label = "glass-button",
    )
    val ripple = remember { Animatable(1f) }
    val lightAlpha by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "glass-button-light",
    )
    LaunchedEffect(rippleTrigger) {
        if (rippleTrigger > 0) {
            ripple.snapTo(0f)
            ripple.animateTo(1f, animationSpec = tween(durationMillis = 700))
        }
    }
    val shape = RoundedCornerShape(99.dp)
    Box(
        modifier
            .graphicsLayer {
                this.scaleX = buttonScale
                this.scaleY = buttonScale
                this.translationX = buttonTranslationX
                this.translationY = buttonTranslationY
            }
            .clip(shape)
            .drawBehind {
                drawRoundRect(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.22f), Color(0xFF72CFFF).copy(alpha = 0.10f)),
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                )
                drawRoundRect(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.65f * lightAlpha), Color.Transparent),
                        center = hotspot,
                        radius = 90.dp.toPx(),
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                )
                val waveProgress = ripple.value
                if (waveProgress < 1f) {
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - waveProgress) * 0.7f),
                        radius = 15.dp.toPx() * (1f + waveProgress * 8f),
                        center = hotspot,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.54f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    hotspot = down.position
                    dragOrigin = down.position
                    rippleTrigger++
                    var pointerPressed = true
                    while (pointerPressed) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        hotspot = change.position
                        pointerPressed = change.pressed
                    }
                }
            }
            .pointerInput(density) {
                detectDragGestures(
                    onDragStart = { point ->
                        hotspot = point
                        dragOrigin = point
                        rippleTrigger++
                    },
                    onDragEnd = { dragOffset = Offset.Zero },
                    onDragCancel = { dragOffset = Offset.Zero },
                    onDrag = { change, _ ->
                        hotspot = change.position
                        val maxDrag = with(density) { 14.dp.toPx() }
                        dragOffset = Offset(
                            ((change.position.x - dragOrigin.x) * 0.15f).coerceIn(-maxDrag, maxDrag),
                            ((change.position.y - dragOrigin.y) * 0.15f).coerceIn(-maxDrag, maxDrag),
                        )
                        change.consume()
                    },
                )
            }
            .padding(horizontal = 17.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (destructive) Red else Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.075f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
            .padding(17.dp),
        content = content,
    )
}

@Composable
private fun EditNameDialog(value: String, onValue: (String) -> Unit, onDismiss: () -> Unit, onSave: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassCard(Modifier.fillMaxWidth(0.9f)) {
            Text("ویرایش نام و نام خانوادگی", color = Color.White, fontSize = 18.sp)
            Spacer(Modifier.height(14.dp))
            GlassInput(value, onValue, "نام و نام خانوادگی")
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("تأیید", Modifier.weight(1f), onSave)
                GlassButton("انصراف", Modifier.weight(1f), onDismiss)
            }
        }
    }
}

private fun settingsJson(settings: Map<String, Boolean>): String =
    JSONObject().apply { settings.forEach { (key, value) -> put(key, value) } }.toString()

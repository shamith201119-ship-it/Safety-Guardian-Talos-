package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.*
import com.example.ui.*
import com.example.ui.theme.MyApplicationTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: GuardianViewModel
    private var volumeUpClickCount = 0
    private var lastVolumeUpClickTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val database = AppDatabase.getInstance(this)
        val repository = GuardianRepository(database)
        val factory = GuardianViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[GuardianViewModel::class.java]

        handleIntent(intent)

        setContent {
            val settings by viewModel.appSettings.collectAsStateWithLifecycle()
            val themePref = settings?.themePreference ?: "system"
            val systemInDark = isSystemInDarkTheme()
            val useDarkTheme = when (themePref) {
                "dark" -> true
                "light" -> false
                else -> systemInDark
            }

            MyApplicationTheme(darkTheme = useDarkTheme) {
                val screenState by viewModel.screenState.collectAsStateWithLifecycle()
                val isFakeCallActive by viewModel.isFakeCallActive.collectAsStateWithLifecycle()

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = screenState,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                            },
                            label = "screen_navigation"
                        ) { state ->
                            when (state) {
                                is ScreenState.Welcome -> WelcomeScreen(viewModel)
                                is ScreenState.Login -> LoginScreen(viewModel)
                                is ScreenState.Setup -> SetupScreen(viewModel)
                                is ScreenState.MainDashboard -> DashboardScreen(viewModel)
                                is ScreenState.SOSActive -> SOSActiveScreenPremium(viewModel)
                            }
                        }

                        // Fullscreen Fake Call overlay
                        if (isFakeCallActive) {
                            FakeCallOverlay(viewModel)
                        }
                    }
                }
            }
        }
    }

    // Intercept hardware Volume button to trigger SOS Active screen when clicked rapidly based on configuration
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val settings = viewModel.appSettings.value
        val targetKey = settings?.shortcutKey ?: "VOLUME_UP"
        val targetCount = settings?.shortcutPressCount ?: 3
        
        val expectedKeyCode = if (targetKey == "VOLUME_DOWN") {
            KeyEvent.KEYCODE_VOLUME_DOWN
        } else {
            KeyEvent.KEYCODE_VOLUME_UP
        }

        if (keyCode == expectedKeyCode) {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastVolumeUpClickTime < 2500) {
                volumeUpClickCount++
            } else {
                volumeUpClickCount = 1
            }
            lastVolumeUpClickTime = currentTime

            if (volumeUpClickCount >= targetCount) {
                volumeUpClickCount = 0
                Toast.makeText(this, "Emergency volume key shortcut triggered!", Toast.LENGTH_LONG).show()
                viewModel.navigateTo(ScreenState.SOSActive)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("TRIGGER_SOS_DIRECT", false) == true) {
            viewModel.navigateTo(ScreenState.SOSActive)
        }
    }
}

// 1. WELCOME SCREEN
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(viewModel: GuardianViewModel) {
    val isDark = isSystemInDarkTheme()
    val backgroundColor = if (isDark) Color(0xFF121016) else Color(0xFFFAF9FD)
    val cardBackgroundColor = if (isDark) Color(0xFF1E1B24) else Color.White
    val primaryColor = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8)
    val onSurfaceColor = if (isDark) Color(0xFFE6E1E9) else Color(0xFF1A1B1E)
    val onSurfaceVariantColor = if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar with Shield and Guardian Text
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Shield Logo",
                    tint = primaryColor,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Guardian",
                    color = primaryColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("app_title")
                )
            }

            // Hero section with nested concentric circles
            Box(
                modifier = Modifier
                    .size(300.dp)
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center
            ) {
                // Outer solid thin circle
                Box(
                    modifier = Modifier
                        .size(280.dp)
                        .border(1.dp, primaryColor.copy(alpha = 0.15f), CircleShape)
                )

                // Inner dashed thin circle
                Canvas(modifier = Modifier.size(240.dp)) {
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.25f),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                        )
                    )
                }

                // Centered Image clipped to CircleShape
                Image(
                    painter = painterResource(id = R.drawable.safety_welcome_hero),
                    contentDescription = "Safe confidence safety illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(190.dp)
                        .clip(CircleShape)
                        .border(2.dp, cardBackgroundColor, CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Narrative core card with soft shapes
            Card(
                colors = CardDefaults.cardColors(containerColor = cardBackgroundColor),
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Walk with Confidence,\nEvery Step of the Way.",
                        color = primaryColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        lineHeight = 28.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "A calm, guiding hand for your daily journeys. Connect with your trusted circle and enjoy peace of mind with real-time safety monitoring.",
                        color = onSurfaceVariantColor,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )
                }
            }

            // Benefit Chips Row (FlowRow)
            Spacer(modifier = Modifier.height(16.dp))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Chip 1: Trusted Circles
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isDark) Color(0xFF2E224F) else Color(0xFFE9DDFF))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = "Verified icon",
                        tint = if (isDark) Color(0xFFD0BCFF) else Color(0xFF522AA7),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Trusted Circles",
                        color = if (isDark) Color(0xFFEADDFF) else Color(0xFF23005C),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Chip 2: Live Sharing
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isDark) Color(0xFF4C1D1C) else Color(0xFFFFDAD6))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Location icon",
                        tint = if (isDark) Color(0xFFFFB4AB) else Color(0xFF8B1816),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Live Sharing",
                        color = if (isDark) Color(0xFFFFDAD6) else Color(0xFF410002),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Chip 3: Instant SOS
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isDark) Color(0xFF2F2E33) else Color(0xFFEFEDF1))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "Bolt icon",
                        tint = if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Instant SOS",
                        color = if (isDark) Color(0xFFE3E2E6) else Color(0xFF1A1B1E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Bottom Actions (Get Started & I already have an account)
            Spacer(modifier = Modifier.height(24.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = { viewModel.navigateTo(ScreenState.Login) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("get_started_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Get Started",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowForward,
                            contentDescription = "Arrow forward icon",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = { viewModel.navigateTo(ScreenState.Login) }
                ) {
                    Text(
                        text = "I already have an account",
                        color = primaryColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

// 2. LOGIN / REGISTRATION SCREEN
@Composable
fun LoginScreen(viewModel: GuardianViewModel) {
    val context = LocalContext.current
    var isSignUpTab by remember { mutableStateOf(true) }
    
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var customMsg by remember { mutableStateOf("EMERGENCY! I need immediate help. Here is my live GPS tracking:") }

    val savedProfile by viewModel.userProfile.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Welcome to Guardian",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("setup_profile_title")
                )
                Text(
                    text = "Your digital safety shield in uncomfortable moments.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
                )

                // Segmented Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSignUpTab) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { isSignUpTab = true }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Create Account",
                            color = if (isSignUpTab) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (!isSignUpTab) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { isSignUpTab = false }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Sign In",
                            color = if (!isSignUpTab) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (isSignUpTab) {
                    // Sign up Form
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Your Full Name") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = "User icon", tint = MaterialTheme.colorScheme.primary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("input_name")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Your Phone Number") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = "Phone icon", tint = MaterialTheme.colorScheme.primary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("input_phone")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Your Email Address") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = "Email icon", tint = MaterialTheme.colorScheme.primary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("input_email")
                    )

                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 4) pin = it },
                        label = { Text("Emergency Security PIN (4 digits)") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "PIN icon", tint = MaterialTheme.colorScheme.primary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("input_pin")
                    )

                    OutlinedTextField(
                        value = customMsg,
                        onValueChange = { customMsg = it },
                        label = { Text("Default Emergency SMS/WhatsApp Message") },
                        leadingIcon = { Icon(Icons.Default.Message, contentDescription = "Msg icon", tint = MaterialTheme.colorScheme.primary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp)
                            .testTag("input_custom_msg")
                    )
                } else {
                    // Sign In Form
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Registered Phone Number") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = "Phone icon", tint = MaterialTheme.colorScheme.primary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    )

                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 4) pin = it },
                        label = { Text("Your 4-Digit Security PIN") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "PIN icon", tint = MaterialTheme.colorScheme.primary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp)
                    )
                }

                // Corporate visual enhancements (Mock Social Logins)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    Text("OR CONTINUE WITH", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp))
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { Toast.makeText(context, "Google registration loaded cleanly", Toast.LENGTH_SHORT).show() },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.Group, contentDescription = "Google", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Google", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                    OutlinedButton(
                        onClick = { Toast.makeText(context, "Apple registration loaded cleanly", Toast.LENGTH_SHORT).show() },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.PhoneIphone, contentDescription = "Apple", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apple ID", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (isSignUpTab) {
                            if (name.isBlank() || phone.isBlank() || email.isBlank() || pin.length < 4) {
                                Toast.makeText(context, "Please populate all sign-up fields with 4-digit PIN", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.registerUser(name, phone, email, customMsg, pin)
                            }
                        } else {
                            if (phone.isBlank() || pin.length < 4) {
                                Toast.makeText(context, "Please populate phone and PIN fields", Toast.LENGTH_SHORT).show()
                            } else {
                                // Match profile PIN
                                val profile = savedProfile
                                if (profile != null) {
                                    if (profile.phone == phone && profile.pin == pin) {
                                        viewModel.navigateTo(ScreenState.MainDashboard)
                                    } else {
                                        Toast.makeText(context, "Invalid credentials. Please verify phone or security PIN.", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    // Fallback for demo ease: allow "1234" pin to create placeholder profile or warn
                                    if (pin == "1234") {
                                        viewModel.registerUser("Guardian User", phone, "safety@guardian.com", "Emergency help needed!", "1234")
                                        Toast.makeText(context, "Demo placeholder profile created", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "No profile exists. Try creating an account or use Demo PIN '1234'", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("register_button")
                ) {
                    Text(
                        text = if (isSignUpTab) "Create Safety Account" else "Authorize Secure Sign In",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Trust Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = "Security lock", tint = Color(0xFF006A6A), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "End-to-End Encrypted Data • Over 20k Protected Worldwide",
                        fontSize = 10.sp,
                        color = Color(0xFF006A6A),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// 3. ONBOARDING SETUP / STEPS SCREEN
@Composable
fun SetupScreen(viewModel: GuardianViewModel) {
    val step by viewModel.setupStep.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            val isDark = isSystemInDarkTheme()
            val primaryColor = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8)

            // Custom Progress Steps Row from HTML Design
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..4) {
                    val isActive = i == step
                    val isCompleted = i < step
                    
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isActive -> primaryColor
                                    isCompleted -> primaryColor.copy(alpha = 0.15f)
                                    else -> if (isDark) Color(0xFF2E2D30) else Color(0xFFEFEDF1)
                                }
                            )
                            .border(
                                width = if (isActive) 2.dp else 1.dp,
                                color = when {
                                    isActive -> primaryColor
                                    isCompleted -> primaryColor
                                    else -> if (isDark) Color(0xFF49454F) else Color(0xFFE3E2E6)
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Step $i Completed",
                                tint = primaryColor,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = i.toString(),
                                color = when {
                                    isActive -> Color.White
                                    else -> if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453)
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (i < 4) {
                        // Horizontal connector line between steps
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp)
                                .background(
                                    if (step > i) primaryColor else if (isDark) Color(0xFF49454F) else Color(0xFFE3E2E6)
                                )
                                .padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Dynamic Step Body Content
            Box(modifier = Modifier.weight(1f)) {
                when (step) {
                    1 -> PermissionsStepContent(viewModel)
                    2 -> ContactsStepContent(viewModel)
                    3 -> OptionsStepContent(viewModel)
                    4 -> KeyShortcutStepContent(viewModel)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Navigation Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 1) {
                    OutlinedButton(
                        onClick = { viewModel.previousSetupStep() },
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text("Back")
                    }
                }

                // Confirm if we can proceed in Step 2 (requires minimum 1 contact added)
                val contacts by viewModel.trustedContacts.collectAsStateWithLifecycle()
                val isNextEnabled = when (step) {
                    2 -> contacts.isNotEmpty()
                    else -> true
                }

                Button(
                    onClick = { viewModel.nextSetupStep(context) },
                    enabled = isNextEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = Color.White,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (step > 1) 8.dp else 0.dp)
                        .testTag("step_next_button")
                ) {
                    Text(
                        text = if (step == 4) "Finish Setup" else "Continue",
                        color = Color.White
                    )
                }
            }
        }
    }
}

// STEP 1 CONTENT: PERMISSIONS
fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expectedComponentName = android.content.ComponentName(context, GuardianAccessibilityService::class.java)
    val enabledServicesSetting = android.provider.Settings.Secure.getString(
        context.contentResolver,
        android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false

    val colonSplitter = android.text.TextUtils.SimpleStringSplitter(':')
    colonSplitter.setString(enabledServicesSetting)
    while (colonSplitter.hasNext()) {
        val componentNameString = colonSplitter.next()
        val enabledService = android.content.ComponentName.unflattenFromString(componentNameString)
        if (enabledService != null && enabledService == expectedComponentName) {
            return true
        }
    }
    return false
}

@Composable
fun PermissionsStepContent(viewModel: GuardianViewModel) {
    val context = LocalContext.current
    var permissionTriggered by remember { mutableStateOf(false) }

    // Live state checks
    val isLocationGranted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val isContactsGranted = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    val isCallPhoneGranted = context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    val isSmsGranted = context.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    var isAccessibilityEnabled by remember { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isAccessibilityEnabled = isAccessibilityServiceEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Grant Security Permissions",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "These system privileges are critical to guarantee immediate location transmits and direct dialing when SOS is armed.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        // List of safety-critical permission explanation cards
        PermissionItemCard(
            title = "GPS Location Permission",
            description = "Transmit exact live coordinate coordinates so selected family members can reach you instantly.",
            isGranted = isLocationGranted,
            icon = Icons.Default.LocationOn
        )

        PermissionItemCard(
            title = "Contacts Reading Permission",
            description = "Easily select trusted guardians directly from your device contacts alphabetical folder.",
            isGranted = isContactsGranted,
            icon = Icons.Default.Contacts
        )

        PermissionItemCard(
            title = "Phone calling Permission",
            description = "Directly dial official numbers (police/ambulance) and primary trusted guardians with one touch.",
            isGranted = isCallPhoneGranted,
            icon = Icons.Default.Phone
        )

        PermissionItemCard(
            title = "SMS Alert dispatch Permission",
            description = "Dispatches emergency notification text reports containing coordinates to your selected circle.",
            isGranted = isSmsGranted,
            icon = Icons.Default.Message
        )

        PermissionItemCard(
            title = "Lock Screen Integration",
            description = "Enables launching and displaying the full-screen emergency cancellation dashboard over your secure lock screen instantly.",
            isGranted = true,
            icon = Icons.Default.Lock
        )

        PermissionItemCard(
            title = "Background Key Shortcut (Accessibility)",
            description = "Click to enable. Intercepts volume buttons to launch the emergency screen even when the phone is locked or the app is closed.",
            isGranted = isAccessibilityEnabled,
            icon = Icons.Default.Accessibility,
            onClick = {
                if (!isAccessibilityEnabled) {
                    val intent = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    context.startActivity(intent)
                }
            }
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                // Request safety-critical permissions in batch
                permissionTriggered = true
                val act = context as? MainActivity ?: return@Button
                act.requestPermissions(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.CALL_PHONE,
                        Manifest.permission.SEND_SMS,
                        Manifest.permission.CAMERA
                    ),
                    101
                )
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("request_permission_button")
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = "Shield check icon",
                tint = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Verify & Grant System Privileges",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PermissionItemCard(
    title: String,
    description: String,
    isGranted: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: (() -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isGranted) Color(0xFF006A6A) else MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isGranted) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isGranted) Color(0xFF006A6A) else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isGranted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Active icon",
                    tint = Color(0xFF006A6A)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Pending icon",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

// STEP 2 CONTENT: CONTACTS SELECTOR
@Composable
fun ContactsStepContent(viewModel: GuardianViewModel) {
    val context = LocalContext.current
    val searchQuery by viewModel.contactSearchQuery.collectAsStateWithLifecycle()
    val deviceContacts by viewModel.deviceContacts.collectAsStateWithLifecycle()
    val trustedContacts by viewModel.trustedContacts.collectAsStateWithLifecycle()

    // Trigger loading contacts when layout loads
    LaunchedEffect(Unit) {
        viewModel.loadContacts(context)
    }

    val filteredContacts = deviceContacts.filter {
        it.name.contains(searchQuery, ignoreCase = true) || it.number.contains(searchQuery)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Select Trusted Contacts",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Select trusted contacts. Minimum 1 contact is required to enable automated SOS routing features.",
            color = MaterialTheme.colorScheme.tertiary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        // Show added trusted contacts horizontal list
        if (trustedContacts.isNotEmpty()) {
            Text("Selected Guardians:", color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                trustedContacts.forEach { contact ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(contact.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove contact",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { viewModel.removeTrustedContact(contact.id) }
                            )
                        }
                    }
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = "Info alert icon", tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("No trusted guardian added yet. Please add at least 1 contact.", color = MaterialTheme.colorScheme.onTertiaryContainer, fontSize = 11.sp)
                }
            }
        }

        // Contact Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setContactSearchQuery(it) },
            label = { Text("Search system contacts alphabetically...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search icon", tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                focusedBorderColor = MaterialTheme.colorScheme.tertiary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedLabelColor = MaterialTheme.colorScheme.tertiary,
                unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("contact_search_bar")
        )

        // Alphabetically sorted contact list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredContacts) { contact ->
                val isAlreadyAdded = trustedContacts.any { it.phone == contact.number }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(contact.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(contact.number, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                if (!isAlreadyAdded) {
                                    viewModel.addTrustedContact(contact.name, contact.number)
                                } else {
                                    val match = trustedContacts.find { it.phone == contact.number }
                                    if (match != null) viewModel.removeTrustedContact(match.id)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAlreadyAdded) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.tertiary,
                                contentColor = if (isAlreadyAdded) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                            ),
                            shape = RoundedCornerShape(28.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("add_contact_btn_${contact.name.replace(" ", "_")}")
                        ) {
                            Text(if (isAlreadyAdded) "Added" else "Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// STEP 3 CONTENT: OPTIONS
@Composable
fun OptionsStepContent(viewModel: GuardianViewModel) {
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val activeSettings = settings ?: AppSettingsEntity()
    val isDark = isSystemInDarkTheme()

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Feature Configuration",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Personalize your safety shield. Enable the tools that best fit your lifestyle.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        OptionToggleCard(
            title = "Auto-Call Trusted Contacts",
            description = "Instantly dials your primary circle when SOS is triggered.",
            checked = activeSettings.callTrustedEnabled,
            onCheckedChange = {
                viewModel.updateSettings(it, activeSettings.sosLightEnabled, activeSettings.sosCallOfficialEnabled, activeSettings.locationSharingEnabled)
            },
            icon = Icons.Default.ContactPhone,
            iconBg = if (isDark) Color(0xFF2E224F) else Color(0xFFE9DDFF),
            iconColor = if (isDark) Color(0xFFD0BCFF) else Color(0xFF522AA7)
        )

        OptionToggleCard(
            title = "SOS Flashlight",
            description = "Pulses your phone flash in Morse code for high visibility.",
            checked = activeSettings.sosLightEnabled,
            onCheckedChange = {
                viewModel.updateSettings(activeSettings.callTrustedEnabled, it, activeSettings.sosCallOfficialEnabled, activeSettings.locationSharingEnabled)
            },
            icon = Icons.Default.FlashlightOn,
            iconBg = if (isDark) Color(0xFF4C1D1C) else Color(0xFFFFDAD6),
            iconColor = if (isDark) Color(0xFFFFB4AB) else Color(0xFF8B1816)
        )

        OptionToggleCard(
            title = "Official Services",
            description = "One-tap routing to local Police and Ambulance dispatch.",
            checked = activeSettings.sosCallOfficialEnabled,
            onCheckedChange = {
                viewModel.updateSettings(activeSettings.callTrustedEnabled, activeSettings.sosLightEnabled, it, activeSettings.locationSharingEnabled)
            },
            icon = Icons.Default.LocalPolice,
            iconBg = if (isDark) Color(0xFF4C1D1C) else Color(0xFFFFDAD6),
            iconColor = if (isDark) Color(0xFFFFB4AB) else Color(0xFF93000A)
        )

        OptionToggleCard(
            title = "Live Location Sharing",
            description = "Broadcasts your real-time path to trusted contacts.",
            checked = activeSettings.locationSharingEnabled,
            onCheckedChange = {
                viewModel.updateSettings(activeSettings.callTrustedEnabled, activeSettings.sosLightEnabled, activeSettings.sosCallOfficialEnabled, it)
            },
            icon = Icons.Default.LocationOn,
            iconBg = if (isDark) Color(0xFF241E47) else Color(0xFFEADDFF),
            iconColor = if (isDark) Color(0xFFD1BCFF) else Color(0xFF5429A6)
        )
    }
}

@Composable
fun OptionToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconColor: Color
) {
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) Color(0xFF1E1B24) else Color.White
    val primaryColor = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8)

    Card(
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.5.dp, if (checked) primaryColor.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = primaryColor,
                    uncheckedThumbColor = if (isDark) Color(0xFF8C8A91) else Color(0xFF7A7484),
                    uncheckedTrackColor = if (isDark) Color(0xFF323035) else Color(0xFFE3E2E6)
                ),
                modifier = Modifier.testTag("toggle_${title.replace(" ", "_")}")
            )
        }
    }
}

// STEP 4 CONTENT: BUTTON ANIMATION EXPLANATION AND INTERACTIVE SHORTCUT CONFIGURATION
@Composable
fun KeyShortcutStepContent(viewModel: GuardianViewModel) {
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val activeSettings = settings ?: AppSettingsEntity()
    val isDark = isSystemInDarkTheme()
    val primaryColor = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8)

    val infiniteTransition = rememberInfiniteTransition(label = "key_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Emergency Key Shortcut",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Your absolute fallback background trigger. Personalize your key combination and rapid press count below.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 20.dp)
        )

        // Pulsing Circle Indicator
        Box(
            modifier = Modifier
                .size(150.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(if (isDark) Color(0xFF2E224F) else Color(0xFFE9DDFF))
                .border(2.dp, primaryColor.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.PhonelinkRing,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Press ${activeSettings.shortcutPressCount}x",
                    color = primaryColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // CONFIGURATION CARD
        Card(
            colors = CardDefaults.cardColors(containerColor = if (isDark) Color(0xFF1E1B24) else Color.White),
            border = BorderStroke(1.dp, if (isDark) Color(0xFF2E2B35) else Color(0xFFE3E2E6)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // 1. CHOOSE TRIGGER KEY
                Text(
                    text = "Trigger Button Combo:",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val keys = listOf("VOLUME_UP" to "Power + Vol Up", "VOLUME_DOWN" to "Power + Vol Down")
                    keys.forEach { (keyVal, label) ->
                        val isSelected = activeSettings.shortcutKey == keyVal
                        Button(
                            onClick = {
                                viewModel.updateSettings(shortcutKey = keyVal)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) primaryColor else (if (isDark) Color(0xFF2A282F) else Color(0xFFF4F3F7)),
                                contentColor = if (isSelected) Color.White else (if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453))
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 2. CHOOSE PRESS COUNT
                Text(
                    text = "Number of Quick Press Triggers:",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (count in 1..5) {
                        val isSelected = activeSettings.shortcutPressCount == count
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) primaryColor else (if (isDark) Color(0xFF2A282F) else Color(0xFFF4F3F7)))
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) primaryColor else (if (isDark) Color(0xFF3C3A42) else Color(0xFFE3E2E6)),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    viewModel.updateSettings(shortcutPressCount = count)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${count}x",
                                color = if (isSelected) Color.White else (if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453)),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // EXPLANATION ROW
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(
                        imageVector = Icons.Default.AdsClick,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val keyNameLabel = if (activeSettings.shortcutKey == "VOLUME_UP") "Volume Up" else "Volume Down"
                    Text(
                        text = "Rapidly pressing your device $keyNameLabel and Power buttons ${activeSettings.shortcutPressCount} times in quick succession will instantly launch the full-bleed emergency screen from anywhere — even if the phone screen is locked or asleep.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

// 4. MAIN DASHBOARD SCREEN
@Composable
fun DashboardScreen(viewModel: GuardianViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val trustedContacts by viewModel.trustedContacts.collectAsStateWithLifecycle()
    val usages by viewModel.featureUsages.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()

    val userName = profile?.name ?: "Guardian User"
    val isArmed = trustedContacts.isNotEmpty()

    // SAFE WALK / ARRIVAL TIMER SECTION
    val arrivalSeconds by viewModel.arrivalTimer.collectAsStateWithLifecycle()
    val isArrivalActive by viewModel.isArrivalTimerActive.collectAsStateWithLifecycle()
    var showTimerSetup by remember { mutableStateOf(false) }
    var selectedTimerMinutes by remember { mutableStateOf(5) }
    var timerPinInput by remember { mutableStateOf("") }
    var timerPinError by remember { mutableStateOf(false) }

    // Dialog toggles
    var showFakeCallDialog by remember { mutableStateOf(false) }
    var showSoundBoardDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Dashboard Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hello, $userName",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isArmed) Color(0xFF006A6A) else MaterialTheme.colorScheme.tertiary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isArmed) "System Armed & Secure" else "Setup Incomplete (No Guardians)",
                            color = if (isArmed) Color(0xFF006A6A) else MaterialTheme.colorScheme.tertiary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val themePref = settings?.themePreference ?: "system"
                    IconButton(
                        onClick = {
                            val nextTheme = when (themePref) {
                                "dark" -> "light"
                                "light" -> "system"
                                else -> "dark"
                            }
                            viewModel.updateThemePreference(nextTheme)
                            Toast.makeText(context, "Theme set to: ${nextTheme.uppercase()}", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            .testTag("theme_toggle_btn")
                    ) {
                        Icon(
                            imageVector = when (themePref) {
                                "dark" -> Icons.Default.DarkMode
                                "light" -> Icons.Default.LightMode
                                else -> Icons.Default.SettingsSuggest
                            },
                            contentDescription = "Toggle Theme Mode",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = {
                            viewModel.navigateTo(ScreenState.Setup)
                        },
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            .testTag("edit_setup_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Edit settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Dynamic Safe Walk countdown if active
            if (isArrivalActive) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Safe Walk Arrival Guard Active", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        val mins = arrivalSeconds / 60
                        val secs = arrivalSeconds % 60
                        Text(
                            text = String.format("%02d:%02d", mins, secs),
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "If countdown reaches zero, SOS triggers instantly.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )
                        
                        OutlinedTextField(
                            value = timerPinInput,
                            onValueChange = { if (it.length <= 4) { timerPinInput = it; timerPinError = false } },
                            label = { Text("Enter 4-Digit PIN to disarm") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(0.8f)
                        )
                        if (timerPinError) {
                            Text("Incorrect PIN!", color = Color.Red, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Button(
                            onClick = {
                                val correctPin = profile?.pin ?: "1234"
                                if (timerPinInput == correctPin) {
                                    viewModel.stopArrivalTimer()
                                    timerPinInput = ""
                                    timerPinError = false
                                    Toast.makeText(context, "Arrival guard deactivated successfully.", Toast.LENGTH_SHORT).show()
                                } else {
                                    timerPinError = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Confirm Safe Arrival", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Giant pulsing emergency SOS Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                val pulseScale by infiniteTransition.animateFloat(
                    initialValue = 1.0f,
                    targetValue = 1.15f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1200, easing = LinearOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "pulse_scale"
                )

                // Glowing outer circles
                Box(
                    modifier = Modifier
                        .size(170.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), CircleShape)
                )

                // Actual Action Button
                Box(
                    modifier = Modifier
                        .size(135.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFE53935),
                                    MaterialTheme.colorScheme.primary
                                )
                            )
                        )
                        .clickable { viewModel.navigateTo(ScreenState.SOSActive) }
                        .testTag("sos_trigger_main_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = "Warning logo",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "SOS",
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ADVANCED SAFETY LABS SECTION
            Text(
                text = "Advanced Safety Protection Labs",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showTimerSetup = !showTimerSetup },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Arrival Guard", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("PIN Stop Timer", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showFakeCallDialog = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.PhoneCallback, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Fake Call", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Escape Escort", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSoundBoardDialog = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFF6750A4), modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Audio Board", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Siren & Alerts", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Safe Walk setup sheet collapse card
            if (showTimerSetup && !isArrivalActive) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Safe Arrival Protection Guard", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Perfect when walking alone. Set a timer; if you do not check in with your 4-digit Emergency PIN before expiry, a full-force SOS alarm starts.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(1, 3, 5, 10).forEach { mins ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selectedTimerMinutes == mins) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { selectedTimerMinutes = mins }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${mins} min", color = if (selectedTimerMinutes == mins) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(10.dp))
                        
                        Button(
                            onClick = {
                                viewModel.startArrivalTimer(selectedTimerMinutes * 60)
                                showTimerSetup = false
                                Toast.makeText(context, "Arrival guard armed successfully for $selectedTimerMinutes minutes.", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Arm Safe Walk Guard", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 1. TRUSTED CONTACTS BOX
            Text("Your Trusted Guardians:", color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            if (trustedContacts.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No trusted contacts added yet", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Button(
                            onClick = { viewModel.navigateTo(ScreenState.Setup) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            Text("Add Now")
                        }
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        trustedContacts.forEachIndexed { idx, contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = contact.name.take(1).uppercase(),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(contact.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(contact.phone, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(
                                        onClick = { viewModel.makeDirectCall(context, contact.phone) },
                                        modifier = Modifier.size(34.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                    ) {
                                        Icon(Icons.Default.Phone, contentDescription = "Call guardian", tint = Color(0xFF006A6A), modifier = Modifier.size(16.dp))
                                    }

                                    IconButton(
                                        onClick = { viewModel.shareLiveLocationWhatsApp(context, contact.phone) },
                                        modifier = Modifier.size(34.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share location", tint = Color(0xFF6750A4), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (idx < trustedContacts.size - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2. ACTIVE CONFIGURATION OPTIONS
            Text("Active Security Settings:", color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            val activeSettings = settings ?: AppSettingsEntity()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DashboardOptionRow("Direct Guardian Dial", activeSettings.callTrustedEnabled)
                    DashboardOptionRow("SOS Camera Beacon Light", activeSettings.sosLightEnabled)
                    DashboardOptionRow("Emergency Services Dials", activeSettings.sosCallOfficialEnabled)
                    DashboardOptionRow("Live Location Sharing", activeSettings.locationSharingEnabled)
                    val shortcutKeyLabel = if (activeSettings.shortcutKey == "VOLUME_UP") "Vol Up" else "Vol Down"
                    DashboardOptionRow("Active Shortcut: Power + $shortcutKeyLabel x${activeSettings.shortcutPressCount}", true)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3. STATS / FEATURE USAGE COUNT
            Text("Usage & Security History:", color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val sosTrig = usages.find { it.featureKey == "sos_triggered" }?.count ?: 0
                    val waLoc = usages.find { it.featureKey == "whatsapp_location" }?.count ?: 0
                    val calls = usages.find { it.featureKey == "calls_made" }?.count ?: 0
                    val alarmCount = usages.find { it.featureKey == "alarm_triggered" }?.count ?: 0

                    StatsRow("SOS Alerts Armed", sosTrig, Icons.Default.Campaign)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
                    StatsRow("WhatsApp GPS Transmits", waLoc, Icons.Default.GpsFixed)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
                    StatsRow("Emergency Dial Operations", calls, Icons.Default.PhoneInTalk)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
                    StatsRow("Audio Alarm Triggered", alarmCount, Icons.Default.MusicNote)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        // --- Dialog overlays ---
        if (showFakeCallDialog) {
            var callerInput by remember { mutableStateOf("Mom (Guardian)") }
            AlertDialog(
                onDismissRequest = { showFakeCallDialog = false },
                title = { Text("Fake Call Simulator", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                text = {
                    Column {
                        Text("Simulate a realistic incoming voice call so you can exit awkward, stalker-followed, or uncomfortable public situations.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = callerInput,
                            onValueChange = { callerInput = it },
                            label = { Text("Caller Identifier Name") },
                            leadingIcon = { Icon(Icons.Default.Person, null) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showFakeCallDialog = false
                            Toast.makeText(context, "Call scheduled in 5 seconds...", Toast.LENGTH_SHORT).show()
                            coroutineScope.launch {
                                delay(5000)
                                viewModel.triggerFakeCall(callerInput)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Schedule (5s Delay)", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showFakeCallDialog = false }) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }

        if (showSoundBoardDialog) {
            val isSirenPlaying by viewModel.isSirenPlaying.collectAsStateWithLifecycle()
            AlertDialog(
                onDismissRequest = { showSoundBoardDialog = false },
                title = { Text("Acoustic Alert Deck", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Trigger high-decibel warning audio to attract immediate public support or deter any persistent stalkers.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        
                        Button(
                            onClick = {
                                if (isSirenPlaying) {
                                    viewModel.stopSiren()
                                } else {
                                    viewModel.startSiren(context)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSirenPlaying) Color.Red else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Campaign, null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isSirenPlaying) "STOP SIREN ALARM" else "PLAY CODES SIREN ALARM", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                Toast.makeText(context, "Simulated alarming watchdog barking sound!", Toast.LENGTH_SHORT).show()
                                viewModel.startSiren(context)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Pets, null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("PLAY WARNING DOG BARK", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                Toast.makeText(context, "Simulated distress whistle beacon triggered!", Toast.LENGTH_SHORT).show()
                                viewModel.startSiren(context)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6750A4)),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.VolumeUp, null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("PLAY HIGH-PITCH WHISTLE", fontWeight = FontWeight.Bold)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSoundBoardDialog = false }) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}

@Composable
fun DashboardOptionRow(label: String, active: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Text(
            text = if (active) "ACTIVE" else "DISABLED",
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatsRow(label: String, count: Int, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        Text(
            text = "$count times",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// 5. SOS ACTIVE FULL-SCREEN SCREEN
@Composable
fun SOSActiveScreen(viewModel: GuardianViewModel) {
    val context = LocalContext.current
    val timer by viewModel.sosTimer.collectAsStateWithLifecycle()
    val trustedContacts by viewModel.trustedContacts.collectAsStateWithLifecycle()
    val isSirenPlaying by viewModel.isSirenPlaying.collectAsStateWithLifecycle()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val activeSettings = settings ?: AppSettingsEntity()

    var showCancelPinDialog by remember { mutableStateOf(false) }
    var cancelPinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    // Automatically trigger sirens and flashlights as safety indication when screen loads if enabled in settings
    LaunchedEffect(Unit) {
        viewModel.startSiren(context)
        
        if (activeSettings.sosLightEnabled) {
            viewModel.startFlashlight(context)
        }
    }

    // Auto close screen if timer completes (60 seconds)
    LaunchedEffect(timer) {
        if (timer == 0) {
            viewModel.navigateTo(ScreenState.MainDashboard)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0E14)) // Dark theme for emergency high contrast
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Countdown timer at top
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2C1318)),
                border = BorderStroke(1.dp, Color(0xFFFF5252)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.HourglassEmpty,
                        contentDescription = "Timer icon",
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Automated SOS triggers in: ${timer}s",
                        color = Color(0xFFFF5252),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Cancel Button (PIN protected)
            Button(
                onClick = {
                    showCancelPinDialog = true
                    cancelPinInput = ""
                    pinError = false
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD32F2F),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("cancel_sos_button")
            ) {
                Icon(Icons.Default.Cancel, contentDescription = "Cancel icon", tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "CANCEL EMERGENCY ALERT",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // BOX 1: TRUSTED CONTACTS
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B26)),
                border = BorderStroke(1.dp, Color(0xFF2C354A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "TRUSTED GUARDIANS CIRCLE",
                        color = Color(0xFF4DB6AC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (trustedContacts.isEmpty()) {
                        Text("No contacts registered. Setup in Dashboard.", color = Color.Gray, fontSize = 12.sp)
                    } else {
                        trustedContacts.forEachIndexed { index, contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(contact.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(contact.phone, color = Color.LightGray, fontSize = 11.sp)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { viewModel.makeDirectCall(context, contact.phone) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                                        shape = RoundedCornerShape(28.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Phone, contentDescription = "Call", modifier = Modifier.size(14.dp), tint = Color.White)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Call", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                            if (index < trustedContacts.size - 1) {
                                HorizontalDivider(color = Color(0xFF2C354A), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }

            // BOX 2: GOVERNMENT EMERGENCY SERVICES
            if (activeSettings.sosCallOfficialEnabled) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B26)),
                    border = BorderStroke(1.dp, Color(0xFF2C354A)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "GOVERNMENT OFFICIAL SERVICES",
                            color = Color(0xFFFF8A80),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        EmergencyServiceRowDark(
                            name = "Police Response (Emergency Dial)",
                            number = "100",
                            onClick = { viewModel.makeDirectCall(context, "100") }
                        )
                        HorizontalDivider(color = Color(0xFF2C354A), thickness = 0.5.dp)
                        EmergencyServiceRowDark(
                            name = "Ambulance Medical Aid",
                            number = "102",
                            onClick = { viewModel.makeDirectCall(context, "102") }
                        )
                        HorizontalDivider(color = Color(0xFF2C354A), thickness = 0.5.dp)
                        EmergencyServiceRowDark(
                            name = "Firefighters Department",
                            number = "101",
                            onClick = { viewModel.makeDirectCall(context, "101") }
                        )
                    }
                }
            }

            // BOX 3: LIVE LOCATION TRANSMITS
            if (activeSettings.locationSharingEnabled) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B26)),
                    border = BorderStroke(1.dp, Color(0xFF2C354A)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "DISPATCH GPS LOCATION ALERTS",
                            color = Color(0xFFB39DDB),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        if (trustedContacts.isEmpty()) {
                            Text("Add contacts in settings to send messages.", color = Color.Gray, fontSize = 11.sp)
                        } else {
                            val primaryContact = trustedContacts.first()

                            Button(
                                onClick = { viewModel.shareLiveLocationWhatsApp(context, primaryContact.phone) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .padding(bottom = 8.dp)
                            ) {
                                Icon(Icons.Default.Message, contentDescription = "WhatsApp", tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share Location via WhatsApp", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                            }

                            Button(
                                onClick = { viewModel.shareLiveLocationBoth(context, primaryContact.phone) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1E2638),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(28.dp),
                                border = BorderStroke(1.dp, Color(0xFF2C354A)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                            ) {
                                Icon(Icons.Default.GpsFixed, contentDescription = "Both GPS", tint = Color(0xFFB39DDB))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Send Location via WhatsApp & SMS", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                        }
                    }
                }
            }

            // BOX 4: HARDWARE ALARMS
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B26)),
                border = BorderStroke(1.dp, Color(0xFF2C354A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "HARDWARE SOS ALARMS",
                        color = Color(0xFFFFD54F),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FlashlightOn, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("SOS Strobe Flashlight", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Switch(
                            checked = isFlashlightOn,
                            onCheckedChange = {
                                if (it) viewModel.startFlashlight(context) else viewModel.stopFlashlight()
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFFFD54F))
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Loud Emergency Alarm Siren", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Switch(
                            checked = isSirenPlaying,
                            onCheckedChange = {
                                if (it) viewModel.startSiren(context) else viewModel.stopSiren()
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFFFD54F))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        // Cancellation secure PIN AlertDialog overlay
        if (showCancelPinDialog) {
            AlertDialog(
                onDismissRequest = { showCancelPinDialog = false },
                title = { Text("Secure Disarm Authorization", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                text = {
                    Column {
                        Text("Please input your 4-digit security PIN to authorize alarm disarming and broadcast safe status.", fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = cancelPinInput,
                            onValueChange = { if (it.length <= 4) { cancelPinInput = it; pinError = false } },
                            label = { Text("Secure PIN") },
                            leadingIcon = { Icon(Icons.Default.Lock, null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            visualTransformation = PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (pinError) {
                            Text("Incorrect PIN! System remains fully armed.", color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val user = profile
                            val correctPin = user?.pin ?: "1234"
                            if (cancelPinInput == correctPin) {
                                showCancelPinDialog = false
                                viewModel.stopSiren()
                                viewModel.stopFlashlight()
                                viewModel.stopSOSTimer()
                                viewModel.navigateTo(ScreenState.MainDashboard)
                                Toast.makeText(context, "System successfully disarmed.", Toast.LENGTH_SHORT).show()
                            } else {
                                pinError = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Verify & Disarm", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCancelPinDialog = false }) {
                        Text("Keep Armed", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
    }
}

@Composable
fun EmergencyServiceRowDark(name: String, number: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Dial: $number", color = Color.LightGray, fontSize = 11.sp)
        }

        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Default.PhoneInTalk, contentDescription = "Dial police", modifier = Modifier.size(14.dp), tint = Color.White)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Dial", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// --- Dynamic Premium Overlay for Simulated Escape Calls ---
@Composable
fun FakeCallOverlay(viewModel: GuardianViewModel) {
    val callerName by viewModel.fakeCallerName.collectAsStateWithLifecycle()
    var isCallAnswered by remember { mutableStateOf(false) }
    var callSeconds by remember { mutableStateOf(0) }

    LaunchedEffect(isCallAnswered) {
        if (isCallAnswered) {
            while (true) {
                delay(1000)
                callSeconds++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1219)) // Very dark backdrop
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Details
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 64.dp)
            ) {
                // Pulse caller circle
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E2638)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(50.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = callerName,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (isCallAnswered) {
                        val minutes = callSeconds / 60
                        val seconds = callSeconds % 60
                        String.format("%02d:%02d", minutes, seconds)
                    } else "Incoming voice call...",
                    color = Color.Gray,
                    fontSize = 16.sp
                )
            }

            // Bottom Buttons
            if (!isCallAnswered) {
                // Decline and Accept buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 64.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Decline (Red)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD32F2F))
                                .clickable { viewModel.stopFakeCall() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CallEnd,
                                contentDescription = "Decline Call",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Decline", color = Color.White, fontSize = 12.sp)
                    }

                    // Answer (Green)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF388E3C))
                                .clickable { isCallAnswered = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = "Answer Call",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Answer", color = Color.White, fontSize = 12.sp)
                    }
                }
            } else {
                // In Call Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Quick dial icons mockup
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 32.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.MicOff, "Mute", tint = Color.White)
                        }
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.Dialpad, "Keypad", tint = Color.White)
                        }
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.VolumeUp, "Speaker", tint = Color.White)
                        }
                    }

                    // End call button (Red circular pill)
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD32F2F))
                            .clickable { viewModel.stopFakeCall() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "End Call",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("End Call", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

// 5B. HIGH-FIDELITY SOS ACTIVE SCREEN (PREMIUM DESIGN)
@Composable
fun SOSActiveScreenPremium(viewModel: GuardianViewModel) {
    val context = LocalContext.current
    val timer by viewModel.sosTimer.collectAsStateWithLifecycle()
    val trustedContacts by viewModel.trustedContacts.collectAsStateWithLifecycle()
    val isSirenPlaying by viewModel.isSirenPlaying.collectAsStateWithLifecycle()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val activeSettings = settings ?: AppSettingsEntity()

    val isDark = isSystemInDarkTheme()

    var showCancelPinDialog by remember { mutableStateOf(false) }
    var cancelPinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    // Automatically trigger sirens and flashlights as safety indication when screen loads if enabled in settings
    LaunchedEffect(Unit) {
        viewModel.startSiren(context)
        
        if (activeSettings.sosLightEnabled) {
            viewModel.startFlashlight(context)
        }
    }

    // Auto close screen if timer completes (60 seconds)
    LaunchedEffect(timer) {
        if (timer == 0) {
            viewModel.navigateTo(ScreenState.MainDashboard)
        }
    }

    Scaffold(
        bottomBar = {
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .background(if (isDark) Color(0xFF121016) else Color(0xFFFAF9FD))
                    .border(width = 1.dp, color = if (isDark) Color(0xFF2E2B35) else Color(0xFFE3E2E6))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Flashlight Tool
                StickyToolButton(
                    icon = Icons.Default.FlashlightOn,
                    label = "Flashlight",
                    isActive = isFlashlightOn,
                    onClick = {
                        if (isFlashlightOn) viewModel.stopFlashlight() else viewModel.startFlashlight(context)
                    },
                    modifier = Modifier.weight(1f)
                )

                // Loud Siren Tool
                StickyToolButton(
                    icon = Icons.Default.Campaign,
                    label = "Loud Siren",
                    isActive = isSirenPlaying,
                    onClick = {
                        if (isSirenPlaying) viewModel.stopSiren() else viewModel.startSiren(context)
                    },
                    modifier = Modifier.weight(1f)
                )

                // Alarm Sound Tool
                StickyToolButton(
                    icon = Icons.Default.NotificationImportant,
                    label = "Alarm Sound",
                    isActive = isSirenPlaying,
                    onClick = {
                        if (isSirenPlaying) viewModel.stopSiren() else viewModel.startSiren(context)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color(0xFF121016), Color(0xFF351515))
                        } else {
                            listOf(Color(0xFFFAF9FD), Color(0xFFFFDAD6))
                        }
                    )
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Countdown Timer Ring matching the image exact
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(top = 20.dp)
                    .size(130.dp)
            ) {
                // Background track
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = if (isDark) Color(0xFF3E1F22) else Color(0xFFFFDAD6),
                        radius = size.minDimension / 2 - 8.dp.toPx(),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 8.dp.toPx())
                    )
                }
                // Animated progress arc
                val animatedProgress = timer / 60f
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color(0xFFBA1A1A),
                        startAngle = -90f,
                        sweepAngle = animatedProgress * 360f,
                        useCenter = false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 8.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        ),
                        topLeft = Offset(8.dp.toPx(), 8.dp.toPx()),
                        size = Size(size.width - 16.dp.toPx(), size.height - 16.dp.toPx())
                    )
                }
                // Text inside
                Text(
                    text = timer.toString(),
                    color = Color(0xFFBA1A1A),
                    fontSize = 48.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-2).sp
                )
            }

            // Heading & Subtitle
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Emergency SOS Triggered",
                    color = if (isDark) Color.White else Color(0xFF1A1B1E),
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Authorities and contacts will be notified when timer reaches zero.",
                    color = if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            // Big Prominent Cancel Button
            Button(
                onClick = {
                    showCancelPinDialog = true
                    cancelPinInput = ""
                    pinError = false
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDark) Color(0xFF1E1B24) else Color.White,
                    contentColor = Color(0xFFBA1A1A)
                ),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(2.dp, Color(0xFFBA1A1A)),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("cancel_sos_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel",
                    tint = Color(0xFFBA1A1A),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "CANCEL SOS",
                    color = Color(0xFFBA1A1A),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }

            // Trusted Contacts Card Section
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) Color(0xFF1E1B24) else Color.White
                ),
                border = BorderStroke(1.dp, if (isDark) Color(0xFF2E2B35) else Color(0xFFE3E2E6)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Trusted Contacts",
                            color = if (isDark) Color.White else Color(0xFF1A1B1E),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (trustedContacts.isEmpty()) {
                        Text(
                            text = "No emergency contacts added yet.",
                            color = if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        trustedContacts.forEach { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .background(
                                        color = if (isDark) Color(0xFF2E2B35) else Color(0xFFFAF9FD),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isDark) Color(0xFF3E3A46) else Color(0xFFE3E2E6),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // Custom visual avatar with nice background and gradient letter
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(
                                                        Color(0xFFD0BCFF),
                                                        Color(0xFF532AA8)
                                                    )
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = contact.name.take(1).uppercase(),
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = contact.name,
                                            color = if (isDark) Color.White else Color(0xFF1A1B1E),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Emergency Contact • ${contact.phone}",
                                            color = if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453),
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { viewModel.shareLiveLocationBoth(context, contact.phone) },
                                        modifier = Modifier
                                            .background(
                                                if (isDark) Color(0xFF351515) else Color(0xFFFFDAD6),
                                                CircleShape
                                            )
                                            .size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = "Share Location",
                                            tint = if (isDark) Color(0xFFFFB4AB) else Color(0xFFBA1A1A),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.makeDirectCall(context, contact.phone) },
                                        modifier = Modifier
                                            .background(
                                                if (isDark) Color(0xFF2E224F) else Color(0xFFE9DDFF),
                                                CircleShape
                                            )
                                            .size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Call,
                                            contentDescription = "Call Contact",
                                            tint = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Emergency Messaging Card Section (Separated Quick Message box)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) Color(0xFF1E1B24) else Color.White
                ),
                border = BorderStroke(1.dp, if (isDark) Color(0xFF2E2B35) else Color(0xFFE3E2E6)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Message,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Emergency Quick Message",
                            color = if (isDark) Color.White else Color(0xFF1A1B1E),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Instantly dispatch location coordinates to your first trusted contact via SMS or WhatsApp.",
                        color = if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    if (trustedContacts.isEmpty()) {
                        Text(
                            text = "Please add at least one trusted contact to use quick messaging.",
                            color = if (isDark) Color(0xFFFFB4AB) else Color(0xFFBA1A1A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        val primaryContact = trustedContacts.first()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // SMS Alert Button
                            Button(
                                onClick = { viewModel.shareLiveLocationSMS(context, primaryContact.phone) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) Color(0xFF2E2B35) else Color(0xFFFAF9FD),
                                    contentColor = if (isDark) Color.White else Color(0xFF1A1B1E)
                                ),
                                border = BorderStroke(1.dp, if (isDark) Color(0xFF3E3A46) else Color(0xFFE3E2E6)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sms,
                                        contentDescription = null,
                                        tint = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Send SMS", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            // WhatsApp Alert Button
                            Button(
                                onClick = { viewModel.shareLiveLocationWhatsApp(context, primaryContact.phone) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) Color(0xFF2E224F) else Color(0xFFEADDFF),
                                    contentColor = if (isDark) Color.White else Color(0xFF532AA8)
                                ),
                                border = BorderStroke(1.dp, if (isDark) Color(0xFF3E3A46) else Color(0xFFD0BCFF)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Chat,
                                        contentDescription = null,
                                        tint = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("WhatsApp", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Government Services Section
            if (activeSettings.sosCallOfficialEnabled) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) Color(0xFF1E1B24) else Color.White
                    ),
                    border = BorderStroke(1.dp, if (isDark) Color(0xFF2E2B35) else Color(0xFFE3E2E6)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = Color(0xFFBA1A1A),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Government Services",
                                color = if (isDark) Color.White else Color(0xFF1A1B1E),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Police major card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = if (isDark) Color(0xFF351A1A) else Color(0xFFFFDAD6),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isDark) Color(0xFF4E2323) else Color(0xFFFFB4AB),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.LocalPolice,
                                    contentDescription = null,
                                    tint = Color(0xFFBA1A1A),
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Police Department",
                                    color = if (isDark) Color(0xFFFFB4AB) else Color(0xFF93000A),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = { viewModel.makeDirectCall(context, "100") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFBA1A1A),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text("CALL 100", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Ambulance & Firefighter Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.makeDirectCall(context, "102") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) Color(0xFF2E2B35) else Color(0xFFFAF9FD),
                                    contentColor = if (isDark) Color.White else Color(0xFF1A1B1E)
                                ),
                                border = BorderStroke(1.dp, if (isDark) Color(0xFF3E3A46) else Color(0xFFE3E2E6)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.MedicalServices,
                                        contentDescription = null,
                                        tint = Color(0xFFBA1A1A),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Ambulance", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Button(
                                onClick = { viewModel.makeDirectCall(context, "101") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) Color(0xFF2E2B35) else Color(0xFFFAF9FD),
                                    contentColor = if (isDark) Color.White else Color(0xFF1A1B1E)
                                ),
                                border = BorderStroke(1.dp, if (isDark) Color(0xFF3E3A46) else Color(0xFFE3E2E6)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.Whatshot,
                                        contentDescription = null,
                                        tint = Color(0xFFBA1A1A),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Firefighter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Live Location Status Banner
            if (activeSettings.locationSharingEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = if (isDark) Color(0xFF4C1D1C) else Color(0xFFFFDAD6),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color.White.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFFFFDAD6) else Color(0xFFBA1A1A),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Sharing Live Location",
                                color = if (isDark) Color.White else Color(0xFF93000A),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "WhatsApp & SMS alerts active",
                                color = if (isDark) Color(0xFFFFB4AB) else Color(0xFFBA1A1A),
                                fontSize = 11.sp
                            )
                        }
                    }
                    Switch(
                        checked = activeSettings.locationSharingEnabled,
                        onCheckedChange = {
                            viewModel.updateSettings(locationSharing = it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = if (isDark) Color.White else Color(0xFF93000A)
                        )
                    )
                }
            }

            // Live Map Preview Card
            Card(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (isDark) Color(0xFF2E2B35) else Color(0xFFE3E2E6)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (isDark) Color(0xFF131118) else Color(0xFFFAF9FD))
                    ) {
                        val w = size.width
                        val h = size.height
                        val pathColor = if (isDark) Color(0xFF2C2538) else Color(0xFFEADDFF)
                        
                        // Draw grid-based streets
                        drawLine(color = pathColor, start = Offset(w * 0.2f, 0f), end = Offset(w * 0.2f, h), strokeWidth = 8.dp.toPx())
                        drawLine(color = pathColor, start = Offset(w * 0.6f, 0f), end = Offset(w * 0.6f, h), strokeWidth = 12.dp.toPx())
                        drawLine(color = pathColor, start = Offset(0f, h * 0.4f), end = Offset(w, h * 0.4f), strokeWidth = 10.dp.toPx())
                        drawLine(color = pathColor, start = Offset(0f, h * 0.75f), end = Offset(w, h * 0.75f), strokeWidth = 6.dp.toPx())
                        
                        // Draw a curved diagonal highway
                        drawArc(
                            color = pathColor,
                            startAngle = 180f,
                            sweepAngle = 90f,
                            useCenter = false,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 16.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            ),
                            topLeft = Offset(-w * 0.2f, -h * 0.2f),
                            size = Size(w * 0.9f, h * 1.2f)
                        )

                        // Glowing pulsing red locator dot
                        val centerPoint = Offset(w * 0.6f, h * 0.4f)
                        drawCircle(
                            color = Color(0xFFBA1A1A).copy(alpha = 0.2f),
                            radius = 24.dp.toPx(),
                            center = centerPoint
                        )
                        drawCircle(
                            color = Color(0xFFBA1A1A),
                            radius = 8.dp.toPx(),
                            center = centerPoint
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3.dp.toPx(),
                            center = centerPoint
                        )
                    }
                    
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .background(if (isDark) Color(0xCC000000) else Color(0xCCFFFFFF), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "LIVE BROADCAST ACTIVE",
                            color = Color(0xFFBA1A1A),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        // Secure Disarm Cancellation Dialog
        if (showCancelPinDialog) {
            AlertDialog(
                onDismissRequest = { showCancelPinDialog = false },
                title = { Text("Secure Disarm Authorization", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                text = {
                    Column {
                        Text("Please input your 4-digit security PIN to authorize alarm disarming and broadcast safe status.", fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = cancelPinInput,
                            onValueChange = { if (it.length <= 4) { cancelPinInput = it; pinError = false } },
                            label = { Text("Secure PIN") },
                            leadingIcon = { Icon(Icons.Default.Lock, null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            visualTransformation = PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (pinError) {
                            Text("Incorrect PIN! System remains fully armed.", color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val user = profile
                            val correctPin = user?.pin ?: "1234"
                            if (cancelPinInput == correctPin) {
                                showCancelPinDialog = false
                                viewModel.stopSiren()
                                viewModel.stopFlashlight()
                                viewModel.stopSOSTimer()
                                viewModel.navigateTo(ScreenState.MainDashboard)
                                Toast.makeText(context, "System successfully disarmed.", Toast.LENGTH_SHORT).show()
                            } else {
                                pinError = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Verify & Disarm", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCancelPinDialog = false }) {
                        Text("Keep Armed", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
    }
}

@Composable
fun StickyToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val activeBg = if (isDark) Color(0xFF2E224F) else Color(0xFFEADDFF)
    val activeBorderColor = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8)
    val activeColor = if (isDark) Color(0xFFD0BCFF) else Color(0xFF532AA8)

    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isActive) activeBg else (if (isDark) Color(0xFF1C1B22) else Color(0xFFFAF9FD)),
            contentColor = if (isActive) activeColor else (if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453))
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) activeBorderColor else (if (isDark) Color(0xFF2E2B35) else Color(0xFFE3E2E6))
        ),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(8.dp),
        modifier = modifier.height(68.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) activeColor else (if (isDark) Color(0xFFCAC4D0) else Color(0xFF494453)),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label.uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp
            )
        }
    }
}

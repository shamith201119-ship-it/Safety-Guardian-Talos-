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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.*
import com.example.ui.*
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: GuardianViewModel
    private var volumeUpClickCount = 0
    private var lastVolumeUpClickTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getInstance(this)
        val repository = GuardianRepository(database)
        val factory = GuardianViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[GuardianViewModel::class.java]

        setContent {
            MyApplicationTheme {
                val screenState by viewModel.screenState.collectAsStateWithLifecycle()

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
                                is ScreenState.SOSActive -> SOSActiveScreen(viewModel)
                            }
                        }
                    }
                }
            }
        }
    }

    // Intercept hardware Volume Up button to trigger SOS Active screen when clicked 3 times rapidly
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastVolumeUpClickTime < 2500) {
                volumeUpClickCount++
            } else {
                volumeUpClickCount = 1
            }
            lastVolumeUpClickTime = currentTime

            if (volumeUpClickCount >= 3) {
                volumeUpClickCount = 0
                Toast.makeText(this, "Emergency volume key shortcut triggered!", Toast.LENGTH_LONG).show()
                viewModel.navigateTo(ScreenState.SOSActive)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}

// 1. WELCOME SCREEN
@Composable
fun WelcomeScreen(viewModel: GuardianViewModel) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F0E17),
                        Color(0xFF1F1C2C)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Brand Typography
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "GUARDIAN SOS",
                    color = Color(0xFFFF4E60),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                    modifier = Modifier.testTag("app_title")
                )
                Text(
                    text = "Safety & Protection in Your Hands",
                    color = Color.LightGray,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Safety Illustration Banners
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0x1AFFFFFF))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.safety_welcome_hero),
                    contentDescription = "Safe confidence safety illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Tagline info
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x11FFFFFF)),
                border = BorderStroke(1.dp, Color(0x1AFFFFFF)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Designed for Women & Children Protection",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Instantly alert trusted contacts, sound loud decibel alarms, and transmit real-time GPS coordinate messages through automated WhatsApp & SMS integration.",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { viewModel.navigateTo(ScreenState.Login) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4E60)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("get_started_button")
            ) {
                Text(
                    text = "Get Started",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(imageVector = Icons.Default.ArrowForward, contentDescription = "Arrow forward icon")
            }
        }
    }
}

// 2. LOGIN / REGISTRATION SCREEN
@Composable
fun LoginScreen(viewModel: GuardianViewModel) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var customMsg by remember { mutableStateOf("EMERGENCY! I'm in danger. Please help me! Here is my live location:") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0B12))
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
                    text = "Setup Profile",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("setup_profile_title")
                )
                Text(
                    text = "Provide your emergency identity information to populate safety messages.",
                    color = Color.Gray,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your Full Name") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = "User icon") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFF4E60),
                        unfocusedBorderColor = Color.DarkGray,
                        focusedLabelColor = Color(0xFFFF4E60)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .testTag("input_name")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Your Phone Number") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = "Phone icon") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFF4E60),
                        unfocusedBorderColor = Color.DarkGray,
                        focusedLabelColor = Color(0xFFFF4E60)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .testTag("input_phone")
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Your Email Address") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = "Email icon") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFF4E60),
                        unfocusedBorderColor = Color.DarkGray,
                        focusedLabelColor = Color(0xFFFF4E60)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .testTag("input_email")
                )

                OutlinedTextField(
                    value = customMsg,
                    onValueChange = { customMsg = it },
                    label = { Text("Default Emergency Message") },
                    leadingIcon = { Icon(Icons.Default.Warning, contentDescription = "Warning icon") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFF4E60),
                        unfocusedBorderColor = Color.DarkGray,
                        focusedLabelColor = Color(0xFFFF4E60)
                    ),
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                        .testTag("input_custom_msg")
                )
            }

            Button(
                onClick = {
                    if (name.isBlank() || phone.isBlank() || email.isBlank()) {
                        // Show error or alert
                    } else {
                        viewModel.registerUser(name, phone, email, customMsg)
                    }
                },
                enabled = name.isNotBlank() && phone.isNotBlank() && email.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF4E60),
                    disabledContainerColor = Color.DarkGray
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("register_button")
            ) {
                Text(
                    text = "Save and Continue",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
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
            .background(Color(0xFF0C0B12))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            // Step Header Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step $step of 4",
                    color = Color(0xFFFF4E60),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when (step) {
                        1 -> "App Permissions"
                        2 -> "Trusted Contacts"
                        3 -> "Configure Options"
                        else -> "Volume Shortcut"
                    },
                    color = Color.LightGray,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Step Progress bar
            LinearProgressIndicator(
                progress = { step / 4.0f },
                color = Color(0xFFFF4E60),
                trackColor = Color(0x33FFFFFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .height(4.dp)
                    .clip(CircleShape)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Dynamic Step Body Content
            Box(modifier = Modifier.weight(1f)) {
                when (step) {
                    1 -> PermissionsStepContent(viewModel)
                    2 -> ContactsStepContent(viewModel)
                    3 -> OptionsStepContent(viewModel)
                    4 -> KeyShortcutStepContent()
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
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.Gray),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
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
                        containerColor = Color(0xFFFF4E60),
                        disabledContainerColor = Color.DarkGray
                    ),
                    shape = RoundedCornerShape(10.dp),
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
@Composable
fun PermissionsStepContent(viewModel: GuardianViewModel) {
    val context = LocalContext.current
    var permissionTriggered by remember { mutableStateOf(false) }

    // Live state checks
    val isLocationGranted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val isContactsGranted = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    val isCallPhoneGranted = context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    val isSmsGranted = context.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Grant Security Permissions",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "These system privileges are critical to guarantee immediate location transmits and direct dialing when SOS is armed.",
            color = Color.Gray,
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
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F1C2C)),
            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("request_permission_button")
        ) {
            Icon(Icons.Default.VerifiedUser, contentDescription = "Shield check icon", tint = Color(0xFFFF4E60))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Verify & Grant System Privileges", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun PermissionItemCard(title: String, description: String, isGranted: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0x0AFFFFFF)),
        border = BorderStroke(1.dp, if (isGranted) Color(0x2200FF00) else Color(0x11FFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isGranted) Color(0x1100FF00) else Color(0x11FF4E60)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isGranted) Color(0xFF00FF66) else Color(0xFFFF4E60),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(description, color = Color.LightGray, fontSize = 11.sp, lineHeight = 15.sp)
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isGranted) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Active icon", tint = Color(0xFF00FF66))
            } else {
                Icon(Icons.Default.ErrorOutline, contentDescription = "Pending icon", tint = Color(0xFFFF4E60))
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
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Select trusted contacts. Minimum 1 contact is required to enable automated SOS routing features.",
            color = Color(0xFFFF4E60),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        // Show added trusted contacts horizontal list
        if (trustedContacts.isNotEmpty()) {
            Text("Selected Guardians:", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                            .background(Color(0xFF1F1C2C))
                            .border(1.dp, Color(0xFFFF4E60), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(contact.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove contact",
                                tint = Color.LightGray,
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
                colors = CardDefaults.cardColors(containerColor = Color(0x19FF4E60)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = "Info alert icon", tint = Color(0xFFFF4E60))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("No trusted guardian added yet. Please add at least 1 contact.", color = Color.White, fontSize = 11.sp)
                }
            }
        }

        // Contact Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setContactSearchQuery(it) },
            label = { Text("Search system contacts alphabetically...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search icon") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFFFF4E60),
                unfocusedBorderColor = Color.DarkGray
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
                    colors = CardDefaults.cardColors(containerColor = Color(0x0AFFFFFF)),
                    border = BorderStroke(1.dp, Color(0x11FFFFFF))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(contact.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(contact.number, color = Color.Gray, fontSize = 11.sp)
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
                                containerColor = if (isAlreadyAdded) Color(0x33FF4E60) else Color(0xFFFF4E60)
                            ),
                            shape = RoundedCornerShape(8.dp),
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

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Enable Safety Options",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Select what security mechanisms trigger automatically when you authorize an SOS alarm.",
            color = Color.Gray,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        OptionToggleCard(
            title = "Call Trusted Guardian",
            description = "Auto dials your primary trusted contact when the SOS alert is initiated.",
            checked = activeSettings.callTrustedEnabled,
            onCheckedChange = {
                viewModel.updateSettings(it, activeSettings.sosLightEnabled, activeSettings.sosCallOfficialEnabled)
            },
            icon = Icons.Default.PhoneCallback
        )

        OptionToggleCard(
            title = "Emergency SOS Flashlight",
            description = "Flashes your hardware camera LED in a rapid blink pattern as a visual beacon.",
            checked = activeSettings.sosLightEnabled,
            onCheckedChange = {
                viewModel.updateSettings(activeSettings.callTrustedEnabled, it, activeSettings.sosCallOfficialEnabled)
            },
            icon = Icons.Default.FlashlightOn
        )

        OptionToggleCard(
            title = "Official Services Panel",
            description = "Enables rapid dials to Police, Ambulance, and Firefighters inside active panels.",
            checked = activeSettings.sosCallOfficialEnabled,
            onCheckedChange = {
                viewModel.updateSettings(activeSettings.callTrustedEnabled, activeSettings.sosLightEnabled, it)
            },
            icon = Icons.Default.LocalPolice
        )
    }
}

@Composable
fun OptionToggleCard(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0x0AFFFFFF)),
        border = BorderStroke(1.dp, Color(0x11FFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) Color(0xFFFF4E60) else Color.Gray,
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(description, color = Color.LightGray, fontSize = 11.sp, lineHeight = 15.sp)
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(0xFFFF4E60),
                    uncheckedThumbColor = Color.LightGray,
                    uncheckedTrackColor = Color.DarkGray
                ),
                modifier = Modifier.testTag("toggle_${title.replace(" ", "_")}")
            )
        }
    }
}

// STEP 4 CONTENT: BUTTON ANIMATION EXPLANATION
@Composable
fun KeyShortcutStepContent() {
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
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Emergency Key Shortcut",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Your absolute fallback background trigger. Memorize this emergency key sequence:",
            color = Color.Gray,
            fontSize = 13.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 32.dp)
        )

        Box(
            modifier = Modifier
                .size(180.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(Color(0x19FF4E60))
                .border(2.dp, Color(0x4DFF4E60), CircleShape),
            contentAlignment = Alignment.Center
            ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.PhonelinkRing,
                    contentDescription = null,
                    tint = Color(0xFFFF4E60),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Press 3x",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0x0DFFFFFF)),
            border = BorderStroke(1.dp, Color(0x1AFFFFFF)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AdsClick, contentDescription = null, tint = Color(0xFFFF4E60))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Volume Up & Power button", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Pressing your device volume up and power keys 3 times in quick succession launches the full-bleed emergency screen instantly from anywhere — even if the phone screen is locked or asleep.",
                    color = Color.LightGray,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

// 4. MAIN DASHBOARD SCREEN
@Composable
fun DashboardScreen(viewModel: GuardianViewModel) {
    val context = LocalContext.current
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val trustedContacts by viewModel.trustedContacts.collectAsStateWithLifecycle()
    val usages by viewModel.featureUsages.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()

    val userName = profile?.name ?: "Guardian User"
    val isArmed = trustedContacts.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07060B))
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
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isArmed) Color(0xFF00FF66) else Color(0xFFFF4E60))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isArmed) "System Armed & Secure" else "Setup Incomplete (No Guardians)",
                            color = if (isArmed) Color(0xFF00FF66) else Color(0xFFFF4E60),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                IconButton(
                    onClick = {
                        viewModel.navigateTo(ScreenState.Setup)
                    },
                    modifier = Modifier
                        .background(Color(0x19FFFFFF), CircleShape)
                        .testTag("edit_setup_btn")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Edit settings", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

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
                        .background(Color(0x19FF4E60))
                        .border(1.dp, Color(0x33FF4E60), CircleShape)
                )

                // Actual Action Button
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFF2E56),
                                    Color(0xFFCC0E35)
                                )
                            )
                        )
                        .clickable { viewModel.navigateTo(ScreenState.SOSActive) }
                        .testTag("sos_trigger_main_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Warning logo",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "SOS",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // 1. TRUSTED CONTACTS BOX
            Text("Your Trusted Guardians:", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            if (trustedContacts.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0x0AFFFFFF)),
                    border = BorderStroke(1.dp, Color(0x11FFFFFF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No trusted contacts added yet", color = Color.Gray, fontSize = 13.sp)
                        Button(
                            onClick = { viewModel.navigateTo(ScreenState.Setup) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4E60)),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            Text("Add Now")
                        }
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0x0DFFFFFF)),
                    border = BorderStroke(1.dp, Color(0x1AFFFFFF)),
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
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1F1C2C)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = contact.name.take(1).uppercase(),
                                            color = Color(0xFFFF4E60),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(contact.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(contact.phone, color = Color.Gray, fontSize = 11.sp)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(
                                        onClick = { viewModel.makeDirectCall(context, contact.phone) },
                                        modifier = Modifier.size(34.dp).background(Color(0x11FFFFFF), CircleShape)
                                    ) {
                                        Icon(Icons.Default.Phone, contentDescription = "Call guardian", tint = Color(0xFF00FF66), modifier = Modifier.size(16.dp))
                                    }

                                    IconButton(
                                        onClick = { viewModel.shareLiveLocationWhatsApp(context, contact.phone) },
                                        modifier = Modifier.size(34.dp).background(Color(0x11FFFFFF), CircleShape)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share location", tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (idx < trustedContacts.size - 1) {
                                HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2. ACTIVE CONFIGURATION OPTIONS
            Text("Active Security Settings:", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            val activeSettings = settings ?: AppSettingsEntity()
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x0DFFFFFF)),
                border = BorderStroke(1.dp, Color(0x1AFFFFFF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DashboardOptionRow("Direct Guardian Dial", activeSettings.callTrustedEnabled)
                    DashboardOptionRow("SOS Camera Beacon Light", activeSettings.sosLightEnabled)
                    DashboardOptionRow("Emergency Services Dials", activeSettings.sosCallOfficialEnabled)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3. STATS / FEATURE USAGE COUNT
            Text("Usage & Security History:", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x0DFFFFFF)),
                border = BorderStroke(1.dp, Color(0x1AFFFFFF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val sosTrig = usages.find { it.featureKey == "sos_triggered" }?.count ?: 0
                    val waLoc = usages.find { it.featureKey == "whatsapp_location" }?.count ?: 0
                    val calls = usages.find { it.featureKey == "calls_made" }?.count ?: 0
                    val alarmCount = usages.find { it.featureKey == "alarm_triggered" }?.count ?: 0

                    StatsRow("SOS Alerts Armed", sosTrig, Icons.Default.Campaign)
                    HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
                    StatsRow("WhatsApp GPS Transmits", waLoc, Icons.Default.GpsFixed)
                    HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
                    StatsRow("Emergency Dial Operations", calls, Icons.Default.PhoneInTalk)
                    HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
                    StatsRow("Audio Alarm Triggered", alarmCount, Icons.Default.MusicNote)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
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
                    .background(if (active) Color(0xFFFF4E60) else Color.Gray)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Text(
            text = if (active) "ACTIVE" else "DISABLED",
            color = if (active) Color(0xFFFF4E60) else Color.Gray,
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
            Icon(imageVector = icon, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(label, color = Color.LightGray, fontSize = 13.sp)
        }
        Text(
            text = "$count times",
            color = Color.White,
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

    // Automatically trigger sirens and flashlights as safety indication when screen loads
    LaunchedEffect(Unit) {
        viewModel.startSiren(context)
        viewModel.startFlashlight(context)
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
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF33000E),
                        Color(0xFF140005)
                    )
                )
            )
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
                colors = CardDefaults.cardColors(containerColor = Color(0x33FF0000)),
                border = BorderStroke(1.dp, Color(0x66FF4E60)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.HourglassEmpty, contentDescription = "Timer icon", tint = Color(0xFFFF4E60), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Automated SOS triggers in: ${timer}s",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Cancel Button (Touch safe)
            Button(
                onClick = {
                    viewModel.navigateTo(ScreenState.MainDashboard)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Color.White),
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
                colors = CardDefaults.cardColors(containerColor = Color(0x19FFFFFF)),
                border = BorderStroke(1.dp, Color(0x26FFFFFF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "TRUSTED GUARDIANS CIRCLE",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (trustedContacts.isEmpty()) {
                        Text("No contacts registered. Setup in Dashboard.", color = Color.LightGray, fontSize = 12.sp)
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
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Phone, contentDescription = "Call", modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Call", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (index < trustedContacts.size - 1) {
                                HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }

            // BOX 2: GOVERNMENT EMERGENCY SERVICES
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x19FFFFFF)),
                border = BorderStroke(1.dp, Color(0x26FFFFFF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "GOVERNMENT OFFICIAL SERVICES",
                        color = Color(0xFFFBBF24),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    EmergencyServiceRow(
                        name = "Police Response (Emergency Dial)",
                        number = "100",
                        onClick = { viewModel.makeDirectCall(context, "100") }
                    )
                    HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp)
                    EmergencyServiceRow(
                        name = "Ambulance Medical Aid",
                        number = "102",
                        onClick = { viewModel.makeDirectCall(context, "102") }
                    )
                    HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp)
                    EmergencyServiceRow(
                        name = "Firefighters Department",
                        number = "101",
                        onClick = { viewModel.makeDirectCall(context, "101") }
                    )
                }
            }

            // BOX 3: LIVE LOCATION TRANSMITS
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x19FFFFFF)),
                border = BorderStroke(1.dp, Color(0x26FFFFFF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "DISPATCH GPS LOCATION ALERTS",
                        color = Color(0xFFA855F7),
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
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .padding(bottom = 8.dp)
                        ) {
                            Icon(Icons.Default.Message, contentDescription = "WhatsApp")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Share Location via WhatsApp", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        Button(
                            onClick = { viewModel.shareLiveLocationBoth(context, primaryContact.phone) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A8A)),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0x4DFFFFFF)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            Icon(Icons.Default.GpsFixed, contentDescription = "Both GPS")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send Location via WhatsApp & SMS", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // BOX 4: HARDWARE ALARMS
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x19FFFFFF)),
                border = BorderStroke(1.dp, Color(0x26FFFFFF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "HARDWARE SOS ALARMS",
                        color = Color(0xFFE11D48),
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
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFE11D48))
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
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFE11D48))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun EmergencyServiceRow(name: String, number: String, onClick: () -> Unit) {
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
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Default.PhoneInTalk, contentDescription = "Dial police", modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Dial", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

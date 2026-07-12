package com.example.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telephony.SmsManager
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class ContactItem(val name: String, val number: String)

sealed class ScreenState {
    object Welcome : ScreenState()
    object Login : ScreenState()
    object Setup : ScreenState()
    object MainDashboard : ScreenState()
    object SOSActive : ScreenState()
}

class GuardianViewModel(private val repository: GuardianRepository) : ViewModel() {

    // Current app navigation state
    private val _screenState = MutableStateFlow<ScreenState>(ScreenState.Welcome)
    val screenState: StateFlow<ScreenState> = _screenState.asStateFlow()

    // Setup Steps: 1 -> Permissions, 2 -> Contacts, 3 -> Options, 4 -> Key triggers animation
    private val _setupStep = MutableStateFlow(1)
    val setupStep: StateFlow<Int> = _setupStep.asStateFlow()

    // User profile state
    val userProfile: StateFlow<UserEntity?> = repository.userProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Trusted contacts state
    val trustedContacts: StateFlow<List<TrustedContactEntity>> = repository.trustedContacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Feature usage states
    val featureUsages: StateFlow<List<FeatureUsageEntity>> = repository.featureUsages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Settings state
    val appSettings: StateFlow<AppSettingsEntity?> = repository.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Contacts available on the device (or default fallback)
    private val _deviceContacts = MutableStateFlow<List<ContactItem>>(emptyList())
    val deviceContacts: StateFlow<List<ContactItem>> = _deviceContacts.asStateFlow()

    // Contact search query
    private val _contactSearchQuery = MutableStateFlow("")
    val contactSearchQuery: StateFlow<String> = _contactSearchQuery.asStateFlow()

    // SOS active countdown timer state
    private val _sosTimer = MutableStateFlow(60)
    val sosTimer: StateFlow<Int> = _sosTimer.asStateFlow()

    private var sosTimerJob: Job? = null

    // Siren and flashlight active states
    private val _isSirenPlaying = MutableStateFlow(false)
    val isSirenPlaying: StateFlow<Boolean> = _isSirenPlaying.asStateFlow()

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var flashlightJob: Job? = null

    // Safe Walk / Arrival Timer states
    private val _arrivalTimer = MutableStateFlow(0)
    val arrivalTimer: StateFlow<Int> = _arrivalTimer.asStateFlow()

    private val _isArrivalTimerActive = MutableStateFlow(false)
    val isArrivalTimerActive: StateFlow<Boolean> = _isArrivalTimerActive.asStateFlow()

    private var arrivalTimerJob: Job? = null

    // Fake Call Simulator states
    private val _isFakeCallActive = MutableStateFlow(false)
    val isFakeCallActive: StateFlow<Boolean> = _isFakeCallActive.asStateFlow()

    private val _fakeCallerName = MutableStateFlow("Mom (Guardian)")
    val fakeCallerName: StateFlow<String> = _fakeCallerName.asStateFlow()

    init {
        // Observe user profile to determine initial screen state
        viewModelScope.launch {
            repository.userProfile.collect { user ->
                if (user != null) {
                    if (user.isSetupCompleted) {
                        if (_screenState.value is ScreenState.Welcome || _screenState.value is ScreenState.Login) {
                            _screenState.value = ScreenState.MainDashboard
                        }
                    } else {
                        if (_screenState.value is ScreenState.Welcome) {
                            _screenState.value = ScreenState.Login
                        }
                    }
                }
            }
        }
        // Initialize default settings if empty
        viewModelScope.launch {
            val settings = repository.getSettingsDirect()
            if (settings == null) {
                repository.saveSettings(AppSettingsEntity())
            }
        }
    }

    fun navigateTo(state: ScreenState) {
        _screenState.value = state
        if (state == ScreenState.SOSActive) {
            startSOSTimer()
        } else {
            stopSOSTimer()
            // Stop alarm & flashlights if leaving SOS
            stopSiren()
            stopFlashlight()
        }
    }

    fun nextSetupStep(context: Context) {
        val current = _setupStep.value
        if (current < 4) {
            _setupStep.value = current + 1
        } else {
            // Completed all steps
            viewModelScope.launch {
                repository.updateSetupCompleted(true)
                _screenState.value = ScreenState.MainDashboard
            }
        }
    }

    fun previousSetupStep() {
        val current = _setupStep.value
        if (current > 1) {
            _setupStep.value = current - 1
        }
    }

    fun registerUser(name: String, phone: String, email: String, message: String, pin: String) {
        viewModelScope.launch {
            val user = UserEntity(
                name = name,
                phone = phone,
                email = email,
                emergencyMessage = message,
                pin = pin,
                isSetupCompleted = false
            )
            repository.saveUserProfile(user)
            _screenState.value = ScreenState.Setup
            _setupStep.value = 1
        }
    }

    // Load device contacts or fallback to dummy safety contacts
    fun loadContacts(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val list = mutableListOf<ContactItem>()
            val hasPermission = context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                val contentResolver = context.contentResolver
                val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                try {
                    val cursor = contentResolver.query(uri, projection, null, null, null)
                    cursor?.use {
                        val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        while (it.moveToNext()) {
                            val name = if (nameIndex >= 0) it.getString(nameIndex) else "Unknown"
                            val number = if (numberIndex >= 0) it.getString(numberIndex) else ""
                            if (number.isNotBlank()) {
                                list.add(ContactItem(name, number))
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            // Fallback list of intuitive contacts for testing / offline
            if (list.isEmpty()) {
                list.add(ContactItem("Mom (Trusted)", "+15551234567"))
                list.add(ContactItem("Dad (Trusted)", "+15557654321"))
                list.add(ContactItem("Sibling (Trusted)", "+15551112222"))
                list.add(ContactItem("Best Friend (Trusted)", "+15553334444"))
                list.add(ContactItem("Guardian Angel (Trusted)", "+15559998888"))
                list.add(ContactItem("Neighbor (Trusted)", "+15558887777"))
            }

            _deviceContacts.value = list.distinctBy { it.number }.sortedBy { it.name.lowercase() }
        }
    }

    fun setContactSearchQuery(query: String) {
        _contactSearchQuery.value = query
    }

    fun addTrustedContact(name: String, phone: String) {
        viewModelScope.launch {
            repository.addTrustedContact(TrustedContactEntity(name = name, phone = phone))
        }
    }

    fun removeTrustedContact(id: Int) {
        viewModelScope.launch {
            repository.removeTrustedContactById(id)
        }
    }

    fun updateSettings(
        callTrusted: Boolean = appSettings.value?.callTrustedEnabled ?: true,
        sosLight: Boolean = appSettings.value?.sosLightEnabled ?: true,
        officialCall: Boolean = appSettings.value?.sosCallOfficialEnabled ?: true,
        locationSharing: Boolean = appSettings.value?.locationSharingEnabled ?: true,
        shortcutKey: String = appSettings.value?.shortcutKey ?: "VOLUME_UP",
        shortcutPressCount: Int = appSettings.value?.shortcutPressCount ?: 3
    ) {
        viewModelScope.launch {
            val currentSettings = appSettings.value ?: AppSettingsEntity()
            repository.saveSettings(
                currentSettings.copy(
                    callTrustedEnabled = callTrusted,
                    sosLightEnabled = sosLight,
                    sosCallOfficialEnabled = officialCall,
                    locationSharingEnabled = locationSharing,
                    shortcutKey = shortcutKey,
                    shortcutPressCount = shortcutPressCount
                )
            )
        }
    }

    fun updateThemePreference(themePref: String) {
        viewModelScope.launch {
            val currentSettings = appSettings.value ?: AppSettingsEntity()
            repository.saveSettings(
                currentSettings.copy(themePreference = themePref)
            )
        }
    }

    fun incrementFeatureCount(key: String) {
        viewModelScope.launch {
            repository.incrementUsage(key)
        }
    }

    // --- SOS Actions ---

    private fun startSOSTimer() {
        _sosTimer.value = 60
        sosTimerJob?.cancel()
        sosTimerJob = viewModelScope.launch {
            while (_sosTimer.value > 0) {
                delay(1000)
                _sosTimer.value -= 1
            }
            // Auto trigger everything if countdown finishes without cancellation!
            triggerAllSOSAutomated()
        }
    }

    fun stopSOSTimer() {
        sosTimerJob?.cancel()
        sosTimerJob = null
    }

    private fun triggerAllSOSAutomated() {
        // Automated action loop:
        // Automatically sound siren, trigger flashlight, dispatch text alerts.
        // We will start siren and flashlight as safety indicators!
        // We can check user settings for what is enabled.
        viewModelScope.launch {
            val settings = repository.getSettingsDirect() ?: AppSettingsEntity()
            if (settings.sosLightEnabled) {
                startFlashlight()
            }
            // By default, let's start the sound alarm
            startSiren()
            
            // Increment statistics
            repository.incrementUsage("sos_triggered")
        }
    }

    fun startSiren(context: Context? = null) {
        if (_isSirenPlaying.value) return
        _isSirenPlaying.value = true
        incrementFeatureCount("alarm_triggered")

        if (context == null) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(context, alertUri)
                    setAudioStreamType(AudioManager.STREAM_ALARM)
                    isLooping = true
                    prepare()
                    start()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun stopSiren() {
        _isSirenPlaying.value = false
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun startFlashlight(context: Context? = null) {
        if (_isFlashlightOn.value) return
        _isFlashlightOn.value = true
        incrementFeatureCount("flashlight_triggered")

        if (context == null) return
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        flashlightJob?.cancel()
        flashlightJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val cameraId = cameraManager.cameraIdList.getOrNull(0) ?: return@launch
                while (isActive && _isFlashlightOn.value) {
                    cameraManager.setTorchMode(cameraId, true)
                    delay(250)
                    cameraManager.setTorchMode(cameraId, false)
                    delay(250)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun stopFlashlight() {
        _isFlashlightOn.value = false
        flashlightJob?.cancel()
        flashlightJob = null
    }

    // Share live location through WhatsApp
    fun shareLiveLocationWhatsApp(context: Context, contactPhone: String) {
        incrementFeatureCount("whatsapp_location")
        // Get user profile message
        viewModelScope.launch {
            val user = repository.getUserProfileDirect()
            val customMsg = user?.emergencyMessage ?: "I am in danger! Please help me!"
            
            getCurrentLocation(context) { lat, lng ->
                val mapsUrl = "https://maps.google.com/?q=$lat,$lng"
                val finalMessage = "$customMsg\nMy Live Location: $mapsUrl"
                
                // Format phone number (remove spaces, symbols)
                val cleanPhone = contactPhone.replace(Regex("[^0-9+]"), "")
                try {
                    val uri = Uri.parse("https://api.whatsapp.com/send?phone=$cleanPhone&text=${Uri.encode(finalMessage)}")
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (e: Exception) {
                    // Fallback to general share chooser
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, finalMessage)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Live Location via").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                }
            }
        }
    }

    // Share to both WhatsApp and SMS
    fun shareLiveLocationBoth(context: Context, contactPhone: String) {
        incrementFeatureCount("both_sms_whatsapp")
        viewModelScope.launch {
            val user = repository.getUserProfileDirect()
            val customMsg = user?.emergencyMessage ?: "Emergency SOS! Help me!"
            
            getCurrentLocation(context) { lat, lng ->
                val mapsUrl = "https://maps.google.com/?q=$lat,$lng"
                val finalMessage = "$customMsg\nMy Location: $mapsUrl"
                
                // 1. Send SMS
                sendSmsDirect(context, contactPhone, finalMessage)
                
                // 2. Open WhatsApp
                val cleanPhone = contactPhone.replace(Regex("[^0-9+]"), "")
                try {
                    val uri = Uri.parse("https://api.whatsapp.com/send?phone=$cleanPhone&text=${Uri.encode(finalMessage)}")
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    // Share live location through SMS specifically
    fun shareLiveLocationSMS(context: Context, contactPhone: String) {
        incrementFeatureCount("sms_location_only")
        viewModelScope.launch {
            val user = repository.getUserProfileDirect()
            val customMsg = user?.emergencyMessage ?: "Emergency SOS! Help me!"
            
            getCurrentLocation(context) { lat, lng ->
                val mapsUrl = "https://maps.google.com/?q=$lat,$lng"
                val finalMessage = "$customMsg\nMy Location: $mapsUrl"
                sendSmsDirect(context, contactPhone, finalMessage)
            }
        }
    }

    private fun sendSmsDirect(context: Context, phone: String, message: String) {
        try {
            if (context.checkSelfPermission(android.Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                val smsManager = context.getSystemService(SmsManager::class.java)
                smsManager.sendTextMessage(phone, null, message, null, null)
                Toast.makeText(context, "Emergency SMS dispatched!", Toast.LENGTH_SHORT).show()
            } else {
                // Fallback to SMS Intent
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("smsto:$phone")
                    putExtra("sms_body", message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        } catch (e: Exception) {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$phone")
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun makeDirectCall(context: Context, phone: String) {
        incrementFeatureCount("calls_made")
        try {
            val intent = if (context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                Intent(Intent.ACTION_CALL, Uri.parse("tel:$phone"))
            } else {
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    // Get live location coordinates
    fun getCurrentLocation(context: Context, callback: (Double, Double) -> Unit) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (locationManager == null) {
            callback(37.7749, -122.4194)
            return
        }
        try {
            val hasFine = context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            
            if (hasFine || hasCoarse) {
                val provider = if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    LocationManager.GPS_PROVIDER
                } else {
                    LocationManager.NETWORK_PROVIDER
                }
                val location = locationManager.getLastKnownLocation(provider)
                if (location != null) {
                    callback(location.latitude, location.longitude)
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        locationManager.getCurrentLocation(
                            provider,
                            null,
                            context.mainExecutor
                        ) { loc ->
                            if (loc != null) {
                                callback(loc.latitude, loc.longitude)
                            } else {
                                callback(37.7749, -122.4194) // Default fallback
                            }
                        }
                    } else {
                        callback(37.7749, -122.4194) // Default fallback
                    }
                }
            } else {
                callback(37.7749, -122.4194)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            callback(37.7749, -122.4194)
        }
    }

    // --- Safe Walk / Arrival Timer ---
    fun startArrivalTimer(seconds: Int) {
        _arrivalTimer.value = seconds
        _isArrivalTimerActive.value = true
        arrivalTimerJob?.cancel()
        arrivalTimerJob = viewModelScope.launch {
            while (_arrivalTimer.value > 0 && _isArrivalTimerActive.value) {
                delay(1000)
                _arrivalTimer.value -= 1
            }
            if (_arrivalTimer.value == 0 && _isArrivalTimerActive.value) {
                _isArrivalTimerActive.value = false
                // Automatically trigger SOS Active screen!
                navigateTo(ScreenState.SOSActive)
            }
        }
    }

    fun stopArrivalTimer() {
        _isArrivalTimerActive.value = false
        arrivalTimerJob?.cancel()
        arrivalTimerJob = null
    }

    suspend fun verifyPin(enteredPin: String): Boolean {
        val user = repository.getUserProfileDirect()
        val savedPin = user?.pin ?: "1234"
        return enteredPin == savedPin
    }

    // --- Fake Call Simulator ---
    fun triggerFakeCall(callerName: String = "Mom") {
        _fakeCallerName.value = callerName
        _isFakeCallActive.value = true
        incrementFeatureCount("fake_call_triggered")
    }

    fun stopFakeCall() {
        _isFakeCallActive.value = false
    }

    override fun onCleared() {
        super.onCleared()
        stopSiren()
        stopFlashlight()
        stopSOSTimer()
        stopArrivalTimer()
        stopFakeCall()
    }
}

class GuardianViewModelFactory(private val repository: GuardianRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GuardianViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GuardianViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

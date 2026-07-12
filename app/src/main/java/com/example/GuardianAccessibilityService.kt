package com.example

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import com.example.data.database.AppDatabase
import com.example.data.database.GuardianRepository
import com.example.data.database.AppSettingsEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GuardianAccessibilityService : AccessibilityService() {

    private var volumeUpClickCount = 0
    private var lastVolumeUpClickTime = 0L
    private val serviceScope = CoroutineScope(Dispatchers.Main)

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val action = event.action
        val keyCode = event.keyCode

        // We only want to handle key down events
        if (action != KeyEvent.ACTION_DOWN) {
            return super.onKeyEvent(event)
        }

        val database = AppDatabase.getInstance(this)
        val repository = GuardianRepository(database)

        serviceScope.launch {
            val settings = repository.getSettingsDirect() ?: AppSettingsEntity()
            val targetKey = settings.shortcutKey
            val targetCount = settings.shortcutPressCount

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
                    
                    // Launch MainActivity to trigger SOS Active screen
                    val intent = Intent(this@GuardianAccessibilityService, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra("TRIGGER_SOS_DIRECT", true)
                    }
                    startActivity(intent)
                }
            }
        }

        // Return false so we don't consume the key completely
        return super.onKeyEvent(event)
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {}

    override fun onInterrupt() {}
}

package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserEntity(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val phone: String,
    val email: String,
    val emergencyMessage: String,
    val pin: String = "1234",
    val isSetupCompleted: Boolean = false
)

@Entity(tableName = "trusted_contacts")
data class TrustedContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String
)

@Entity(tableName = "feature_usage")
data class FeatureUsageEntity(
    @PrimaryKey val featureKey: String,
    val count: Int = 0
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val callTrustedEnabled: Boolean = true,
    val sosLightEnabled: Boolean = true,
    val sosCallOfficialEnabled: Boolean = true,
    val themePreference: String = "system",
    val locationSharingEnabled: Boolean = true,
    val shortcutKey: String = "VOLUME_UP",
    val shortcutPressCount: Int = 3
)

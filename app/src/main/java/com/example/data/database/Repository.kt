package com.example.data.database

import kotlinx.coroutines.flow.Flow

class GuardianRepository(private val db: AppDatabase) {
    val userProfile: Flow<UserEntity?> = db.userDao().getUserProfileFlow()
    val trustedContacts: Flow<List<TrustedContactEntity>> = db.trustedContactDao().getTrustedContactsFlow()
    val featureUsages: Flow<List<FeatureUsageEntity>> = db.featureUsageDao().getAllFeatureUsagesFlow()
    val appSettings: Flow<AppSettingsEntity?> = db.appSettingsDao().getSettingsFlow()

    suspend fun getUserProfileDirect(): UserEntity? {
        return db.userDao().getUserProfile()
    }

    suspend fun saveUserProfile(user: UserEntity) {
        db.userDao().insertOrUpdateUser(user)
    }

    suspend fun updateSetupCompleted(completed: Boolean) {
        db.userDao().updateSetupCompleted(completed)
    }

    suspend fun getTrustedContactsDirect(): List<TrustedContactEntity> {
        return db.trustedContactDao().getTrustedContacts()
    }

    suspend fun addTrustedContact(contact: TrustedContactEntity) {
        db.trustedContactDao().insertContact(contact)
    }

    suspend fun removeTrustedContactByPhone(phone: String) {
        db.trustedContactDao().deleteContactByPhone(phone)
    }

    suspend fun removeTrustedContactById(id: Int) {
        db.trustedContactDao().deleteContactById(id)
    }

    suspend fun getSettingsDirect(): AppSettingsEntity? {
        return db.appSettingsDao().getSettings()
    }

    suspend fun saveSettings(settings: AppSettingsEntity) {
        db.appSettingsDao().insertOrUpdateSettings(settings)
    }

    suspend fun incrementUsage(key: String) {
        db.featureUsageDao().incrementUsage(key)
    }
}

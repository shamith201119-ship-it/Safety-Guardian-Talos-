package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun getUserProfileFlow(): Flow<UserEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getUserProfile(): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateUser(user: UserEntity)

    @Query("UPDATE user_profile SET isSetupCompleted = :completed WHERE id = 1")
    suspend fun updateSetupCompleted(completed: Boolean)
}

@Dao
interface TrustedContactDao {
    @Query("SELECT * FROM trusted_contacts ORDER BY name ASC")
    fun getTrustedContactsFlow(): Flow<List<TrustedContactEntity>>

    @Query("SELECT * FROM trusted_contacts ORDER BY name ASC")
    suspend fun getTrustedContacts(): List<TrustedContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: TrustedContactEntity)

    @Query("DELETE FROM trusted_contacts WHERE phone = :phone")
    suspend fun deleteContactByPhone(phone: String)

    @Query("DELETE FROM trusted_contacts WHERE id = :id")
    suspend fun deleteContactById(id: Int)
}

@Dao
interface FeatureUsageDao {
    @Query("SELECT * FROM feature_usage")
    fun getAllFeatureUsagesFlow(): Flow<List<FeatureUsageEntity>>

    @Query("SELECT * FROM feature_usage WHERE featureKey = :key")
    suspend fun getUsageByKey(key: String): FeatureUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsage(usage: FeatureUsageEntity)

    @Transaction
    suspend fun incrementUsage(key: String) {
        val current = getUsageByKey(key)
        val newCount = (current?.count ?: 0) + 1
        insertUsage(FeatureUsageEntity(key, newCount))
    }
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun getSettingsFlow(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateSettings(settings: AppSettingsEntity)
}

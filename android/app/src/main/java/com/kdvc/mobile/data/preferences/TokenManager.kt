package com.kdvc.mobile.data.preferences

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kdvc.mobile.domain.model.Role
import com.kdvc.mobile.domain.model.User
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "kdvc_session")

@Singleton
class TokenManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_ROLE = stringPreferencesKey("user_role")
        val USER_ENROLLMENT = stringPreferencesKey("user_enrollment_id")
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val USER_PICTURE = stringPreferencesKey("user_profile_picture")
    }

    private val pictureFile = File(context.filesDir, "profile_picture.jpg")

    @Volatile
    var accessToken: String? = null
        private set

    val sessionFlow: Flow<User?> = context.dataStore.data.map { prefs ->
        val id = prefs[Keys.USER_ID] ?: return@map null
        val role = prefs[Keys.USER_ROLE]?.let { runCatching { Role.valueOf(it) }.getOrNull() }
            ?: return@map null
        User(
            id = id,
            name = prefs[Keys.USER_NAME].orEmpty(),
            email = prefs[Keys.USER_EMAIL].orEmpty(),
            role = role,
            enrollmentId = prefs[Keys.USER_ENROLLMENT],
            displayName = prefs[Keys.USER_DISPLAY_NAME],
            profilePicture = prefs[Keys.USER_PICTURE],
        )
    }

    suspend fun loadIntoMemory() {
        accessToken = context.dataStore.data.first()[Keys.ACCESS_TOKEN]
    }

    suspend fun profilePictureDataUri(): String? {
        val stored = context.dataStore.data.first()[Keys.USER_PICTURE] ?: return null
        return withContext(Dispatchers.IO) { toDataUri(stored) }
    }

    fun dataUriFromPath(path: String): String? {
        if (path.startsWith("data:")) return path
        return toDataUri(path)
    }

    suspend fun saveSession(user: User, accessToken: String, refreshToken: String?) {
        this.accessToken = accessToken
        val picture = persistPicture(user.profilePicture)
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            refreshToken?.let { prefs[Keys.REFRESH_TOKEN] = it }
            prefs[Keys.USER_ID] = user.id
            prefs[Keys.USER_NAME] = user.name
            prefs[Keys.USER_EMAIL] = user.email
            prefs[Keys.USER_ROLE] = user.role.name
            user.enrollmentId?.let { prefs[Keys.USER_ENROLLMENT] = it } ?: prefs.remove(Keys.USER_ENROLLMENT)
            user.displayName?.let { prefs[Keys.USER_DISPLAY_NAME] = it } ?: prefs.remove(Keys.USER_DISPLAY_NAME)
            picture?.let { prefs[Keys.USER_PICTURE] = it } ?: prefs.remove(Keys.USER_PICTURE)
        }
    }

    suspend fun updateCachedUser(user: User) {
        val picture = persistPicture(user.profilePicture)
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_ID] = user.id
            prefs[Keys.USER_NAME] = user.name
            prefs[Keys.USER_EMAIL] = user.email
            prefs[Keys.USER_ROLE] = user.role.name
            user.enrollmentId?.let { prefs[Keys.USER_ENROLLMENT] = it } ?: prefs.remove(Keys.USER_ENROLLMENT)
            user.displayName?.let { prefs[Keys.USER_DISPLAY_NAME] = it } ?: prefs.remove(Keys.USER_DISPLAY_NAME)
            picture?.let { prefs[Keys.USER_PICTURE] = it } ?: prefs.remove(Keys.USER_PICTURE)
        }
    }

    suspend fun saveAccessToken(token: String) {
        accessToken = token
        context.dataStore.edit { it[Keys.ACCESS_TOKEN] = token }
    }

    suspend fun getRefreshToken(): String? =
        context.dataStore.data.first()[Keys.REFRESH_TOKEN]

    suspend fun clear() {
        accessToken = null
        withContext(Dispatchers.IO) { pictureFile.delete() }
        context.dataStore.edit { it.clear() }
    }

    private suspend fun persistPicture(value: String?): String? {
        if (value.isNullOrBlank()) {
            withContext(Dispatchers.IO) { pictureFile.delete() }
            return null
        }
        if (!value.startsWith("data:")) return value
        val base64 = value.substringAfter("base64,", missingDelimiterValue = "")
        if (base64.isEmpty()) return null
        return withContext(Dispatchers.IO) {
            try {
                pictureFile.writeBytes(Base64.decode(base64, Base64.DEFAULT))
                pictureFile.absolutePath
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }

    private fun toDataUri(stored: String): String? {
        if (stored.startsWith("data:")) return stored
        val file = File(stored)
        if (!file.exists()) return null
        return "data:image/jpeg;base64," +
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
    }
}

package com.kdvc.mobile.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.kdvc.mobile.data.preferences.TokenManager
import com.kdvc.mobile.data.remote.ApiClient
import com.kdvc.mobile.data.remote.ApiException
import com.kdvc.mobile.data.remote.apiCall
import com.kdvc.mobile.data.remote.dto.GoogleLoginRequest
import com.kdvc.mobile.data.remote.dto.RefreshRequest
import com.kdvc.mobile.data.remote.dto.UpdateUserRequest
import com.kdvc.mobile.data.remote.dto.toDomain
import com.kdvc.mobile.domain.model.User
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiClient: ApiClient,
    private val tokenManager: TokenManager,
    private val courseRepository: CourseRepository,
) {
    val sessionFlow: Flow<User?> = tokenManager.sessionFlow

    suspend fun currentUser(): User? = tokenManager.sessionFlow.first()

    suspend fun loginWithGoogleIdToken(idToken: String): User = apiCall {
        val response = apiClient.api.googleLogin(
            body = GoogleLoginRequest(idToken = idToken, deviceId = deviceId()),
            bearer = "Bearer $idToken",
        )
        val user = response.user.toDomain()
        tokenManager.saveSession(user, response.accessToken, response.refreshToken)
        user
    }

    // Stable per app signing key + phone; changes only on factory reset.
    @SuppressLint("HardwareIds")
    private fun deviceId(): String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)

    suspend fun restoreSession(): User? {
        tokenManager.loadIntoMemory()
        if (tokenManager.accessToken == null) return null
        val cached = tokenManager.sessionFlow.first()
        return try {
            val user = apiCall { apiClient.api.me() }.toDomain()
            tokenManager.updateCachedUser(user)
            user
        } catch (e: Exception) {
            if (e is ApiException && (e.code == 401 || e.code == 403)) {
                val refreshed = refreshSession()
                if (refreshed != null) refreshed else {
                    logout()
                    null
                }
            } else {
                cached
            }
        }
    }

    suspend fun refreshSession(): User? {
        val refreshToken = tokenManager.getRefreshToken() ?: return null
        val cached = tokenManager.sessionFlow.first()
        return try {
            val response = apiCall {
                apiClient.api.refresh(RefreshRequest(refreshToken = refreshToken))
            }
            tokenManager.saveAccessToken(response.accessToken)
            val user = apiCall { apiClient.api.me() }.toDomain()
            tokenManager.updateCachedUser(user)
            user
        } catch (e: Exception) {
            if (e is ApiException && (e.code == 401 || e.code == 403)) {
                null
            } else {
                cached
            }
        }
    }

    suspend fun updateProfile(
        name: String? = null,
        displayName: String? = null,
        enrollmentId: String? = null,
        profilePicture: String? = null,
    ): User {
        val current = currentUser() ?: throw IllegalStateException("Not logged in")
        val picture = when {
            profilePicture == null -> tokenManager.profilePictureDataUri() ?: current.profilePicture
            profilePicture.startsWith("data:") -> profilePicture
            else -> tokenManager.dataUriFromPath(profilePicture) ?: profilePicture
        }
        val updated = apiCall {
            apiClient.api.updateUser(
                id = current.id,
                body = UpdateUserRequest(
                    name = name ?: current.name,
                    displayName = displayName ?: current.displayName,
                    enrollmentId = enrollmentId ?: current.enrollmentId,
                    profilePicture = picture,
                ),
            )
        }.toDomain()
        tokenManager.updateCachedUser(updated)
        return updated
    }

    suspend fun logout() {
        tokenManager.clear()
        courseRepository.clearCache()
    }
}

package com.kdvc.mobile.data.remote

import com.kdvc.mobile.data.preferences.TokenManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val tokenManager: TokenManager,
) : Interceptor {

    private val skipPaths = listOf("auth/login", "auth/google", "auth/refresh")

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenManager.accessToken ?: runBlocking { tokenManager.loadIntoMemory() ; tokenManager.accessToken }

        val isSkipPath = original.url.encodedPath.split('/').let { parts ->
            val path = parts.drop(1).joinToString("/")
            skipPaths.any { path.startsWith(it) }
        }

        val request = if (token != null && !isSkipPath) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

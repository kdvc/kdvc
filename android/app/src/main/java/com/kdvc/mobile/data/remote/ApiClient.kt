package com.kdvc.mobile.data.remote

import com.kdvc.mobile.BuildConfig
import com.kdvc.mobile.data.remote.dto.ErrorBody
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

class ApiException(
    val code: Int,
    message: String,
) : Exception(message)

internal val apiJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = true
}

@Singleton
class ApiClient @Inject constructor(
    authInterceptor: AuthInterceptor,
) {
    val api: ApiService = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
        .let { client ->
            Retrofit.Builder()
                .baseUrl(BuildConfig.API_URL)
                .client(client)
                .addConverterFactory(apiJson.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ApiService::class.java)
        }
}

suspend fun <T> apiCall(block: suspend () -> T): T = try {
    block()
} catch (e: HttpException) {
    val message = e.response()?.errorBody()?.use { body ->
        runCatching { apiJson.decodeFromString<ErrorBody>(body.string()) }.getOrNull()
    }?.let { it.message ?: it.error }
    throw ApiException(e.code(), message ?: "Erro ${e.code()}")
} catch (e: IOException) {
    throw ApiException(0, "Sem conexão com o servidor")
}

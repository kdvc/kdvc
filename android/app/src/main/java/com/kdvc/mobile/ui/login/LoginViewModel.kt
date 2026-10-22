package com.kdvc.mobile.ui.login

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.kdvc.mobile.BuildConfig
import com.kdvc.mobile.data.repository.AuthRepository
import com.kdvc.mobile.data.remote.ApiException
import com.kdvc.mobile.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val loggedInUser: User? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun signIn() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            try {
                val credentialManager = CredentialManager.create(context)
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                val result = credentialManager.getCredential(context, request)
                val credential = result.credential
                val idToken = if (
                    credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    GoogleIdTokenCredential.createFrom(credential.data).idToken
                } else {
                    throw ApiException(0, "Credencial Google inválida")
                }
                val user = authRepository.loginWithGoogleIdToken(idToken)
                _uiState.value = LoginUiState(loggedInUser = user)
            } catch (e: GetCredentialCancellationException) {
                _uiState.value = LoginUiState(
                    error = "Login cancelado pelo usuário",
                )
            } catch (e: GetCredentialException) {
                _uiState.value = LoginUiState(
                    error = "Não foi possível fazer login com o Google. Tente novamente.",
                )
            } catch (e: ApiException) {
                _uiState.value = LoginUiState(
                    error = when {
                        e.code == 403 ->
                            "Apenas emails @ccc.ufcg.edu.br (Aluno) ou @computacao/@dsc (Professor) são permitidos."
                        e.code == 401 ->
                            "Falha na autenticação com o Google. Tente novamente em instantes."
                        else -> e.message
                    },
                )
            } catch (e: Exception) {
                _uiState.value = LoginUiState(error = e.message ?: "Erro desconhecido no login")
            }
        }
    }

    fun consumeLoginError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun consumeLogin() {
        _uiState.value = _uiState.value.copy(loggedInUser = null)
    }
}

package com.example.stumart

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.example.stumart.data.repository.CartRepository
import com.example.stumart.data.repository.ProfileRepository
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.ui.screens.auth.ForgotPasswordScreen
import com.example.stumart.ui.screens.auth.LoginScreen
import com.example.stumart.ui.screens.auth.RegisterScreen
import com.example.stumart.ui.screens.onboarding.OnboardingScreen
import com.example.stumart.ui.screens.splash.SplashScreen
import com.example.stumart.ui.theme.StuMartLightBackground
import com.example.stumart.ui.theme.StuMartTheme
import io.github.jan.supabase.gotrue.SessionStatus
import io.github.jan.supabase.gotrue.auth
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

enum class Screen {
    Splash,
    Onboarding,
    Login,
    Register,
    ForgotPassword,
    Home
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.stumart.data.repository.UserPreferenceRepository.init(applicationContext)
        com.example.stumart.util.ImageEmbeddingUtils.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            StuMartTheme(darkTheme = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = StuMartLightBackground
                ) {
                    var currentScreen by rememberSaveable { mutableStateOf(Screen.Splash) }
                    var userName by rememberSaveable { mutableStateOf("Sinh viên StuMart") }
                    var userUniversity by rememberSaveable { mutableStateOf("ĐH Bách Khoa TP.HCM (ĐHQG-HCM)") }
                    var shouldShowSurvey by rememberSaveable { mutableStateOf(false) }
                    val coroutineScope = rememberCoroutineScope()

                    when (currentScreen) {
                        Screen.Splash -> SplashScreen(
                            onSplashFinished = {
                                coroutineScope.launch {
                                    // Chờ Supabase Auth khôi phục session đã lưu từ SharedPreferences
                                    SupabaseClient.client.auth.awaitInitialization()
                                    val status = SupabaseClient.client.auth.sessionStatus.value
                                    val cachedSession = SupabaseClient.client.auth.currentSessionOrNull()
                                    val hasValidSession = status is SessionStatus.Authenticated ||
                                        (status is SessionStatus.NetworkError && cachedSession != null)

                                    if (hasValidSession) {
                                        val currentUser = cachedSession?.user
                                            ?: SupabaseClient.client.auth.currentUserOrNull()
                                        var resolvedName = userName
                                        var resolvedUni = userUniversity

                                        val metadata = currentUser?.userMetadata
                                        val metaName = metadata?.get("full_name")?.jsonPrimitive?.contentOrNull
                                        val metaUni = metadata?.get("university")?.jsonPrimitive?.contentOrNull
                                        if (!metaName.isNullOrBlank()) resolvedName = metaName
                                        if (!metaUni.isNullOrBlank()) resolvedUni = metaUni

                                        val profile = currentUser?.id?.let { ProfileRepository.getProfile(it) }
                                        if (profile?.isBanned == true) {
                                            try {
                                                SupabaseClient.client.auth.signOut()
                                            } catch (_: Exception) {
                                            }
                                            ProfileRepository.clearCurrentProfile()
                                            CartRepository.clearCart()
                                            currentScreen = Screen.Login
                                        } else {
                                            if (!profile?.fullName.isNullOrBlank()) resolvedName = profile.fullName
                                            if (!profile?.university.isNullOrBlank()) resolvedUni = profile.university
                                            userName = resolvedName
                                            userUniversity = resolvedUni
                                            shouldShowSurvey = false
                                            currentScreen = Screen.Home
                                        }
                                    } else {
                                        currentScreen = Screen.Onboarding
                                    }
                                }
                            }
                        )
                        Screen.Onboarding -> OnboardingScreen(onFinish = { currentScreen = Screen.Login })
                        Screen.Login -> LoginScreen(
                            onLoginSuccess = { name, uni ->
                                userName = name
                                userUniversity = uni
                                shouldShowSurvey = true
                                currentScreen = Screen.Home
                            },
                            onNavigateToRegister = { currentScreen = Screen.Register },
                            onNavigateToForgotPassword = { currentScreen = Screen.ForgotPassword }
                        )
                        Screen.Register -> RegisterScreen(
                            onRegisterSuccess = { name, uni ->
                                userName = name
                                userUniversity = uni
                                shouldShowSurvey = true
                                currentScreen = Screen.Home
                            },
                            onNavigateToLogin = { currentScreen = Screen.Login }
                        )
                        Screen.ForgotPassword -> ForgotPasswordScreen(
                            onBackToLogin = { currentScreen = Screen.Login },
                            onSubmit = { currentScreen = Screen.Login }
                        )
                        Screen.Home -> {
                            com.example.stumart.ui.screens.home.HomeScreen(
                                userName = userName,
                                userUniversity = userUniversity,
                                shouldShowSurvey = shouldShowSurvey,
                                onSurveyDismissed = { shouldShowSurvey = false },
                                onProfileChange = { name, uni ->
                                    userName = name
                                    userUniversity = uni
                                },
                                onLogout = {
                                    coroutineScope.launch {
                                        try {
                                            SupabaseClient.client.auth.signOut()
                                        } catch (_: Exception) {
                                        } finally {
                                            userName = "Sinh viên StuMart"
                                            userUniversity = "ĐH Bách Khoa TP.HCM (ĐHQG-HCM)"
                                            shouldShowSurvey = false
                                            currentScreen = Screen.Login
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

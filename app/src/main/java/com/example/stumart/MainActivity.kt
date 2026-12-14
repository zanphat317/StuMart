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
import androidx.lifecycle.lifecycleScope
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.ui.screens.auth.ForgotPasswordScreen
import com.example.stumart.ui.screens.auth.LoginScreen
import com.example.stumart.ui.screens.auth.RegisterScreen
import com.example.stumart.ui.screens.onboarding.OnboardingScreen
import com.example.stumart.ui.screens.splash.SplashScreen
import com.example.stumart.ui.theme.StuMartLightBackground
import com.example.stumart.ui.theme.StuMartTheme
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.Email
import kotlinx.coroutines.launch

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

        // Tự động đăng nhập tài khoản mặc định (24520817@gm.uit.edu.vn) cho quá trình dev/test đồ án
        lifecycleScope.launch {
            try {
                if (SupabaseClient.client.auth.currentUserOrNull() == null) {
                    SupabaseClient.client.auth.signInWith(Email) {
                        email = "24520817@gm.uit.edu.vn"
                        password = "M@1234567"
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        setContent {
            StuMartTheme(darkTheme = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = StuMartLightBackground
                ) {
                    // Bỏ qua màn hình đăng nhập, vào thẳng Home để test đồ án cực nhanh
                    var currentScreen by rememberSaveable { mutableStateOf(Screen.Home) }
                    var userName by rememberSaveable { mutableStateOf("Khoa Mai Dang") }
                    var userUniversity by rememberSaveable { mutableStateOf("Trường Đại học Công nghệ Thông tin (ĐHQG-HCM)") }
                    var shouldShowSurvey by rememberSaveable { mutableStateOf(false) }
                    val coroutineScope = rememberCoroutineScope()

                    when (currentScreen) {
                        Screen.Splash, Screen.Onboarding, Screen.Login, Screen.Register, Screen.ForgotPassword -> {
                            currentScreen = Screen.Home
                        }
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
                                        } catch (_: Exception) {}
                                    }
                                    currentScreen = Screen.Login
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

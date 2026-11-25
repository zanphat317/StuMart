package com.example.stumart.data.repository

import android.util.Log
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.UserProfile
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ProfileRepository {
    private val _currentProfile = MutableStateFlow<UserProfile?>(null)
    val currentProfile: StateFlow<UserProfile?> = _currentProfile.asStateFlow()

    suspend fun getProfile(userId: String): UserProfile? {
        return try {
            val profile = SupabaseClient.client.postgrest["profiles"]
                .select { filter { eq("id", userId) } }
                .decodeSingleOrNull<UserProfile>()
            if (userId == SupabaseClient.client.auth.currentUserOrNull()?.id) {
                _currentProfile.value = profile
            }
            profile
        } catch (e: Exception) {
            Log.e("PROFILE_REPO", "Lỗi lấy thông tin hồ sơ user $userId: ${e.message}", e)
            null
        }
    }

    suspend fun updateProfile(profile: UserProfile): Result<Unit> {
        return try {
            SupabaseClient.client.postgrest["profiles"].upsert(profile)
            if (profile.id == SupabaseClient.client.auth.currentUserOrNull()?.id) {
                _currentProfile.value = profile
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("PROFILE_REPO", "Lỗi cập nhật hồ sơ: ${e.message}", e)
            Result.failure(e)
        }
    }
}

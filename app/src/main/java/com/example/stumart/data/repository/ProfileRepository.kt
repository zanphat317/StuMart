package com.example.stumart.data.repository

import android.util.Log
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.UserProfile
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ProfileRepository {
    private val _currentProfile = MutableStateFlow<UserProfile?>(null)
    val currentProfile: StateFlow<UserProfile?> = _currentProfile.asStateFlow()

    fun setCurrentProfile(profile: UserProfile?) {
        _currentProfile.value = profile
    }

    fun clearCurrentProfile() {
        _currentProfile.value = null
    }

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

    suspend fun uploadAvatar(bytes: ByteArray, userId: String): Result<String> {
        return try {
            val fileName = "avatar_${userId}_${System.currentTimeMillis()}.jpg"
            val bucket = SupabaseClient.client.storage.from("post-image")
            bucket.upload(path = fileName, data = bytes, upsert = true)
            val publicUrl = bucket.publicUrl(path = fileName)
            Result.success(publicUrl)
        } catch (e: Exception) {
            Log.e("PROFILE_REPO", "Lỗi upload ảnh đại diện: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getAllProfiles(): Result<List<UserProfile>> {
        return try {
            val profiles = SupabaseClient.client.postgrest["profiles"]
                .select()
                .decodeList<UserProfile>()
                .sortedWith(
                    compareByDescending<UserProfile> { it.role.equals("ADMIN", ignoreCase = true) }
                        .thenBy { (it.fullName ?: it.email ?: "").lowercase() }
                )
            Result.success(profiles)
        } catch (e: Exception) {
            Log.e("PROFILE_REPO", "Lỗi tải danh sách người dùng: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun setUserBannedStatus(userId: String, banned: Boolean): Result<Unit> {
        return try {
            val updated = SupabaseClient.client.postgrest["profiles"].update({
                set("is_banned", banned)
            }) {
                select()
                filter { eq("id", userId) }
            }.decodeList<UserProfile>()

            if (updated.isEmpty()) {
                return Result.failure(
                    Exception("Không thể cập nhật trạng thái tài khoản (kiểm tra quyền RLS trên Supabase).")
                )
            }

            if (userId == _currentProfile.value?.id) {
                _currentProfile.value = updated.first()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("PROFILE_REPO", "Lỗi cập nhật trạng thái khóa user $userId: ${e.message}", e)
            Result.failure(e)
        }
    }
}

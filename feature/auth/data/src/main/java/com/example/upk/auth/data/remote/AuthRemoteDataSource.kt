package com.example.upk.auth.data.remote

interface AuthRemoteDataSource {
    suspend fun refreshToken(refreshToken: String): Result<RefreshTokenDto>
}

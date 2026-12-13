package com.example.data.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit contract matching /backend/api/openapi.v1.yaml (/api/v1/).
 * Used when AMAL backend base URL is configured for PostgreSQL/Neon sync.
 */
interface AmalApiService {
  @GET("api/v1/public/m/{slug}")
  suspend fun getPublicStorefront(
    @Path("slug") slug: String,
    @Query("lang") languageCode: String,
  ): Response<Map<String, Any?>>

  @POST("api/v1/auth/login")
  suspend fun login(@Body payload: Map<String, String>): Response<Map<String, Any?>>

  @POST("api/v1/auth/register")
  suspend fun register(@Body payload: Map<String, String>): Response<Map<String, Any?>>

  @PATCH("api/v1/businesses/me/profile")
  suspend fun updateBusinessProfile(
    @Header("Authorization") bearer: String,
    @Body payload: Map<String, Any?>,
  ): Response<Map<String, Any?>>

  @POST("api/v1/businesses/me/subscriptions/bank-submissions")
  suspend fun submitBankTransfer(
    @Header("Authorization") bearer: String,
    @Header("Idempotency-Key") idempotencyKey: String,
    @Body payload: Map<String, Any?>,
  ): Response<Map<String, Any?>>
}

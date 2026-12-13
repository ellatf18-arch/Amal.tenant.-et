package com.example

import android.content.Context
import com.example.data.local.AmalDatabase
import com.example.data.local.AmalPreferences
import com.example.data.network.AmalApiService
import com.example.data.repository.AmalRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
  val database: AmalDatabase = AmalDatabase.createPersistent(context)
  val preferences: AmalPreferences = AmalPreferences(context)
  val repository: AmalRepository = AmalRepository(database.amalDao(), preferences)

  /**
   * Retrofit service aligned with /backend/api/openapi.v1.yaml.
   * Defaults to amal.et API origin and stays dormant unless remote sync is triggered.
   */
  val apiService: AmalApiService by lazy {
    val okHttp = OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build()
    val moshi = Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
    Retrofit.Builder()
      .baseUrl("https://api.amal.et/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AmalApiService::class.java)
  }

  companion object {
    @Volatile
    private var INSTANCE: AppContainer? = null

    fun getInstance(context: Context): AppContainer =
      INSTANCE ?: synchronized(this) {
        INSTANCE ?: AppContainer(context.applicationContext).also { INSTANCE = it }
      }
  }
}

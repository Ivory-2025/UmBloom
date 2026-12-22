package com.umbloom.app.data.remote

import com.umbloom.app.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest

/**
 * Singleton provider for SupabaseClient configured from BuildConfig.
 * Safe fallback if SUPABASE_URL or SUPABASE_ANON_KEY are empty in local.properties.
 */
object SupabaseClientProvider {
    val client: SupabaseClient? by lazy {
        val url = BuildConfig.SUPABASE_URL
        val key = BuildConfig.SUPABASE_ANON_KEY
        if (url.isNotBlank() && key.isNotBlank()) {
            try {
                createSupabaseClient(
                    supabaseUrl = url,
                    supabaseKey = key
                ) {
                    install(Auth) {
                        // Email links open the app at umbloom://auth-callback
                        // (same values as the intent-filter in AndroidManifest.xml).
                        scheme = "umbloom"
                        host = "auth-callback"
                    }
                    install(Postgrest)
                    install(Functions)
                }
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
    }
}

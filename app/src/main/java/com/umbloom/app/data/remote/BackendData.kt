package com.umbloom.app.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth

fun requireBackend(): SupabaseClient =
    SupabaseClientProvider.client ?: error("Supabase is not configured.")

fun SupabaseClient.requireUserId(): String =
    auth.currentUserOrNull()?.id ?: error("A Supabase session is required to load your data.")

# ── Retrofit & OkHttp ────────────────────────────────────────────────────────
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes Signature
-keepattributes *Annotation*
-keep class retrofit2.** { *; }
-keepclassmembernames interface * {
    @retrofit2.http.* <methods>;
}

# ── Gson & API models ─────────────────────────────────────────────────────────
# Keep all data classes in the api package so Gson can deserialize them
-keep class com.foleyit.itflow.data.api.** { *; }
-keepclassmembers class com.foleyit.itflow.data.api.** { *; }
# What the app stores on the phone. Anything read by Gson must live in data.api or data.local
# (StoredAndReadClassesTest checks), so new classes are covered too.
-keep class com.foleyit.itflow.data.local.** { *; }

# ── AndroidX Security (EncryptedSharedPreferences) ───────────────────────────
-keep class androidx.security.crypto.** { *; }

# ── Biometric ─────────────────────────────────────────────────────────────────
-keep class androidx.biometric.** { *; }

# ── Kotlin coroutines ─────────────────────────────────────────────────────────
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# ── Compose ──────────────────────────────────────────────────────────────────
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

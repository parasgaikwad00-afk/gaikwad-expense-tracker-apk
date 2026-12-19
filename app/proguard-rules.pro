# Production R8 / ProGuard rules for Gaikwad Expense Tracker

# Preserve line numbers for de-obfuscating crash reports while hiding original filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Kotlin metadata for Moshi/reflection adapters
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Room database entities and generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class com.gaikwad.expensetracker.data.model.** { *; }
-keep class com.gaikwad.expensetracker.data.dao.** { *; }

# Moshi generated adapters & custom theme serialization models
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keep @com.squareup.moshi.JsonClass class com.gaikwad.expensetracker.** { *; }
-keep class com.gaikwad.expensetracker.**JsonAdapter { *; }
-keep class com.gaikwad.expensetracker.ui.theme.CustomThemeDefinition { *; }
-keep enum com.gaikwad.expensetracker.ui.theme.** { *; }

# Cloud Sync models (mapped manually to Firestore documents)
-keep class com.gaikwad.expensetracker.data.sync.** { *; }

# Firebase Auth & Cloud Firestore
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# AndroidX Biometric & Credential Manager
-keep class androidx.biometric.** { *; }
-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Kotlin Coroutines
-dontwarn kotlinx.coroutines.**

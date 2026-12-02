# Project-specific R8 / ProGuard keep rules for Polyglot Studio

# Preserve stack trace line numbers for crash triage
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Required by Firestore reflective deserialization and Kotlinx Serialization
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep Firestore data models (fields, getters/setters, no-arg constructors for DocumentSnapshot.toObject)
-keep class com.example.data.model.** { *; }

# Keep Navigation Compose @Serializable route objects and generated serializers
-keep class com.example.ui.navigation.** { *; }
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
    *** INSTANCE;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# WorkManager (pulled in by ML Kit) builds its Room database by reflection on the generated
# WorkDatabase_Impl. R8 strips that class's constructor in release, and the app then crashes at
# startup with "Failed to create an instance of androidx.work.impl.WorkDatabase".
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }

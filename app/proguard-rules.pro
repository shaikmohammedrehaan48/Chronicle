# Chronicle R8 / ProGuard rules

# Preserve Room generated database & entity classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class com.example.data.local.** { *; }
-keepclassmembers class com.example.data.model.** { *; }

# Keep enum entries used by Room TypeConverters and backup serialization
-keepclassmembers enum com.example.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve SQLCipher JNI classes, constructors, fields, and native methods
-keep class net.zetetic.database.sqlcipher.** {
    native <methods>;
    <fields>;
    <constructors>;
}
-keep,includedescriptorclasses class net.zetetic.database.sqlcipher.** { *; }
-keep,includedescriptorclasses interface net.zetetic.database.sqlcipher.** { *; }

# Preserve line numbers for clean crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep line numbers so field crash reports stay readable.
-keepattributes SourceFile,LineNumberTable

# Room: generated implementations and entities are referenced reflectively by name
# in a few places (schema identity, TypeConverters). Room ships consumer rules,
# these are defensive for the release build.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-keep class * extends androidx.room.RoomDatabase_Impl { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public static ** INSTANCE;
}

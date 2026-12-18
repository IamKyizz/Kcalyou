# Règles R8 de Kcalyou

# Garder les numéros de ligne pour des stack traces lisibles
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room : entités et DAO générés (kapt)
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# OkHttp / Okio (règles consommateur déjà embarquées, on masque juste les warnings optionnels)
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Reglas de R8 (compacta y optimiza la app al publicarla).

# Los nombres se quedan como están: el código es público y así el informe de un cierre se entiende.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# El almacén de claves (EncryptedSharedPreferences) usa Tink, que lee sus datos por reflexión. Entero y sin tocar: si no
# se pudiera abrir, TokenStore lo rehace vacío y habría que volver a meter todas las claves.
-keep class com.google.crypto.tink.** { *; }
-keep class androidx.security.crypto.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.api.client.http.**
-dontwarn org.joda.time.**

# Decodificadores que se cargan por su nombre o que el código nativo llama desde fuera.
-keep class androidx.media3.decoder.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }

# Clases que WorkManager y Room crean por su nombre: sus propias reglas conservan la clase, pero no el constructor, y sin
# él la app se cierra al arrancar (WorkDatabase_Impl).
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }

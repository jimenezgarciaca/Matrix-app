# Librerías nativas por JNI: vodozemac (cifrado) y sqlitenity (SQLite cifrado).
# Sus clases se resuelven por nombre desde el código nativo.
-keep class de.connect2x.trixnity.vodozemac.** { *; }
-keep class de.connect2x.sqlitenity.** { *; }

# Base de datos Room de Trixnity: la implementación generada se instancia por reflexión.
-keep class * extends androidx.room3.RoomDatabase { <init>(); }
-keep class de.connect2x.trixnity.client.store.repository.room.** { *; }

# Avisos de clases de la JVM de escritorio que no existen en Android.
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn javax.naming.**

# En release no se registra por android.util.Log por debajo de aviso.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

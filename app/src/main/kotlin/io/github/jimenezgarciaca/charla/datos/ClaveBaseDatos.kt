package io.github.jimenezgarciaca.charla.datos

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Clave de la base de datos de Trixnity (sesión, claves de cifrado y mensajes).
 *
 * Se genera al azar la primera vez y se guarda cifrada con una clave AES del
 * almacén de claves de Android, que no sale del dispositivo. Las preferencias
 * quedan fuera de las copias de seguridad (allowBackup=false y reglas de extracción).
 */
object ClaveBaseDatos {
    private const val ALIAS = "charla_bd"
    private const val PREFS = "charla_clave"
    private const val CAMPO = "clave_cifrada"
    private const val TAMANO = 32
    private const val IV = 12

    fun obtener(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val guardada = prefs.getString(CAMPO, null)
        if (guardada != null) return descifrar(Base64.decode(guardada, Base64.NO_WRAP))
        val clave = ByteArray(TAMANO).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(CAMPO, Base64.encodeToString(cifrar(clave), Base64.NO_WRAP)).commit()
        return clave
    }

    /** Borra la clave guardada y la del almacén. La base de datos deja de poder abrirse. */
    fun borrar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (almacen.containsAlias(ALIAS)) almacen.deleteEntry(ALIAS)
    }

    private fun claveAlmacen(): SecretKey {
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (almacen.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generador.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generador.generateKey()
    }

    private fun cifrar(datos: ByteArray): ByteArray {
        val cifrador = Cipher.getInstance("AES/GCM/NoPadding")
        cifrador.init(Cipher.ENCRYPT_MODE, claveAlmacen())
        return cifrador.iv + cifrador.doFinal(datos)
    }

    private fun descifrar(datos: ByteArray): ByteArray {
        val cifrador = Cipher.getInstance("AES/GCM/NoPadding")
        cifrador.init(Cipher.DECRYPT_MODE, claveAlmacen(), GCMParameterSpec(128, datos, 0, IV))
        return cifrador.doFinal(datos, IV, datos.size - IV)
    }
}

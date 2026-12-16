package ru.csho.diary.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Обёртка шифрования чувствительных полей профиля на базе Android Keystore.
 *
 * AES-256-GCM используется для `guid`, `apikey`, `sid` и `sessionId`.
 * Формат зашифрованного значения: `enc:v1:` + Base64(IV || ciphertext).
 * Значения без префикса считаются унаследованным plaintext и прозрачно
 * мигрируют при первом чтении (см. [AccountStore]).
 *
 * Для поиска профиля по исходному `guid` хранится отдельный ключевой хэш
 * HMAC-SHA256: он не раскрывает идентификатор и не требует расшифровки всех
 * строк при каждом запросе.
 */
object AccountCrypto {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val AES_ALIAS = "csho_accounts_aes_v1"
    private const val HMAC_ALIAS = "csho_accounts_hmac_v1"
    private const val PREFIX = "enc:v1:"
    private const val IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128

    fun isEncrypted(value: String): Boolean = value.startsWith(PREFIX)

    fun encrypt(value: String): String {
        if (value.isEmpty() || isEncrypted(value)) return value
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, payload, 0, iv.size)
        System.arraycopy(ciphertext, 0, payload, iv.size, ciphertext.size)
        return PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    fun decrypt(value: String): String {
        if (value.isEmpty() || !isEncrypted(value)) return value
        return runCatching {
            val payload = Base64.decode(value.removePrefix(PREFIX), Base64.NO_WRAP)
            require(payload.size > IV_LENGTH)
            val iv = payload.copyOfRange(0, IV_LENGTH)
            val ciphertext = payload.copyOfRange(IV_LENGTH, payload.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, aesKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrElse {
            // Повреждённое значение или ключ недоступен: не роняем приложение
            // и не используем ciphertext как токен.
            ""
        }
    }

    /** Ключевой хэш исходного `guid` для поиска строки в таблице accounts. */
    fun guidHash(guid: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(hmacKey())
        return Base64.encodeToString(
            mac.doFinal(guid.toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP,
        )
    }

    private fun aesKey(): SecretKey = synchronized(this) {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(AES_ALIAS, null) as? SecretKey) ?: run {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    AES_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generator.generateKey()
        }
    }

    private fun hmacKey(): SecretKey = synchronized(this) {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(HMAC_ALIAS, null) as? SecretKey) ?: run {
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                KEYSTORE,
            )
            generator.init(
                KeyGenParameterSpec.Builder(HMAC_ALIAS, KeyProperties.PURPOSE_SIGN).build(),
            )
            generator.generateKey()
        }
    }
}

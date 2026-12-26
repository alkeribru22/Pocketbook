package local.pocket

import java.security.SecureRandom
import javax.crypto.*
import javax.crypto.spec.*

object Vault {
    fun salt() = ByteArray(16).also { SecureRandom().nextBytes(it) }
    fun derive(password: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, 600000, 256)
        return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    }

    // Each record has a fresh 12-byte nonce and a 128-bit authentication tag.
    fun seal(key: SecretKey, bytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        check(cipher.iv.size == 12)
        return cipher.iv + cipher.doFinal(bytes)
    }

    fun open(key: SecretKey, bytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, 12))
        return cipher.doFinal(bytes, 12, bytes.size - 12)
    }
}

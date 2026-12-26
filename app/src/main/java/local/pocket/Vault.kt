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

// Legacy folders begin with a 16-byte salt. New folders keep a random
// content key so adding a password never requires rewriting attachments.
class FolderKey(val header: ByteArray, val key: SecretKey) {
    val unlockedByDefault get() = isOpen(header)
    fun protect(password:String):FolderKey {
        require(password.isNotBlank())
        val salt = Vault.salt()
        return FolderKey(lockedMarker + salt + Vault.seal(Vault.derive(password,salt),key.encoded),key)
    }
    fun encode(data:ByteArray) = header + Vault.seal(key,data)

    companion object {
        private val openMarker = "PBK11-OPEN".toByteArray()
        private val lockedMarker = "PBK11-LOCK".toByteArray()
        fun isOpen(bytes:ByteArray) = bytes.copyOf(openMarker.size).contentEquals(openMarker)
        fun create():FolderKey {
            val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
            return FolderKey(openMarker + raw,SecretKeySpec(raw,"AES"))
        }
        fun read(bytes:ByteArray,password:String):Pair<FolderKey,ByteArray> {
            val offset = openMarker.size
            val folder = when {
                isOpen(bytes) -> FolderKey(bytes.copyOf(offset+32),SecretKeySpec(bytes,offset,32,"AES"))
                bytes.copyOf(offset).contentEquals(lockedMarker) -> {
                    val end = offset+16+60
                    val wrapping = Vault.derive(password,bytes.copyOfRange(offset,offset+16))
                    val raw = Vault.open(wrapping,bytes.copyOfRange(offset+16,end))
                    FolderKey(bytes.copyOf(end),SecretKeySpec(raw,"AES"))
                }
                else -> FolderKey(bytes.copyOf(16),Vault.derive(password,bytes.copyOf(16)))
            }
            return folder to Vault.open(folder.key,bytes.copyOfRange(folder.header.size,bytes.size))
        }
    }
}

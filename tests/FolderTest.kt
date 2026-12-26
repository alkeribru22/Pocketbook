import local.pocket.*

fun main() {
    val data = "കുറിപ്പ്".toByteArray()
    val password = "example pass"
    val fresh = FolderKey.create()
    val attachment = Vault.seal(fresh.key,data)
    val (opened,notes) = FolderKey.read(fresh.encode(data),"")
    check(opened.unlockedByDefault && notes.contentEquals(data))
    val locked = opened.protect(password).encode(data)
    check(runCatching { FolderKey.read(locked,"incorrect") }.isFailure)
    val (keys,records) = FolderKey.read(locked,password)
    check(!keys.unlockedByDefault && records.contentEquals(data))
    check(Vault.open(keys.key,attachment).contentEquals(data))
    check(FolderKey.read(keys.encode(data),password).second.contentEquals(data))
    val salt = Vault.salt()
    val legacy = salt + Vault.seal(Vault.derive(password,salt),data)
    check(FolderKey.read(legacy,password).second.contentEquals(data))
    println("Folder tests passed")
}

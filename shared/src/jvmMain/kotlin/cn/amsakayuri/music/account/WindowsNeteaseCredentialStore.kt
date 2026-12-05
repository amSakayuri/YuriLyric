package cn.amsakayuri.music.account

import com.sun.jna.platform.win32.Crypt32Util
import com.sun.jna.platform.win32.WinCrypt.CRYPTPROTECT_UI_FORBIDDEN
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal class WindowsNeteaseCredentialStore(private val file: Path) {
    fun read(): String? {
        val protected = try {
            Files.readAllBytes(file)
        } catch (_: NoSuchFileException) {
            return null
        }
        val plaintext = Crypt32Util.cryptUnprotectData(protected, CRYPTPROTECT_UI_FORBIDDEN)
        return try {
            plaintext.decodeToString().takeIf(String::isNotBlank)
        } finally {
            plaintext.fill(0)
        }
    }

    fun save(cookie: String) {
        require(cookie.isNotBlank())
        val plaintext = cookie.encodeToByteArray()
        val protected = try {
            Crypt32Util.cryptProtectData(plaintext, CRYPTPROTECT_UI_FORBIDDEN)
        } finally {
            plaintext.fill(0)
        }
        Files.createDirectories(file.parent)
        val pending = Files.createTempFile(file.parent, "netease-", ".tmp")
        try {
            Files.write(pending, protected)
            Files.move(pending, file, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(pending)
        }
    }

    fun clear() {
        Files.deleteIfExists(file)
    }
}

internal fun defaultNeteaseCredentialStore(): WindowsNeteaseCredentialStore {
    val localAppData = System.getenv("LOCALAPPDATA")?.takeIf(String::isNotBlank)?.let(Path::of)
        ?: Path.of(System.getProperty("user.home"), "AppData", "Local")
    return WindowsNeteaseCredentialStore(localAppData.resolve("YuriLyric").resolve("netease-session.dat"))
}

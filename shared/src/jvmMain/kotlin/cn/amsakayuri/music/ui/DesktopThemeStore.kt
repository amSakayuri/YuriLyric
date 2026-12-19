package cn.amsakayuri.music.ui

import cn.amsakayuri.music.ui.nowplaying.NowPlayingPreferences
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class DesktopThemeStore internal constructor(val directory: Path, private val previousFile: Path?) {
    constructor(applicationDirectory: Path) : this(
        applicationDirectory.resolve("theme"),
        (System.getenv("LOCALAPPDATA")?.takeIf(String::isNotBlank)?.let(Path::of)
            ?: Path.of(System.getProperty("user.home"), "AppData", "Local")).resolve("YuriLyric/themes.json"),
    )

    private val file = directory.resolve("themes.json")

    fun load(legacy: NowPlayingPreferences): PlayerThemeLibrary {
        if (!Files.notExists(file)) return readLibrary(file)
        if (previousFile != null && !Files.notExists(previousFile)) return readLibrary(previousFile).also(::save)
        val default = PlayerTheme().withDisplayColors(legacy.solidRgb, legacy.lyricRgb)
        return PlayerThemeLibrary(listOf(default)).also(::save)
    }

    private fun readLibrary(path: Path): PlayerThemeLibrary {
        val root = read(path)
        val themes = requireNotNull(root["themes"]).asJsonArray.map { decodeTheme(it.asJsonObject) }
        val activeIndex = requireNotNull(root["activeIndex"]).let {
            require(it.isJsonPrimitive && it.asJsonPrimitive.isNumber)
            requireNotNull(it.asString.toIntOrNull())
        }
        val library = PlayerThemeLibrary(themes, activeIndex)
        val original = themes.first()
        val updated = original.upgradeMintDefault()
        return if (updated === original) library else library.update(0, updated)
    }

    fun save(library: PlayerThemeLibrary) {
        val root = JsonObject().apply {
            addProperty("version", formatVersion)
            addProperty("activeIndex", library.activeIndex)
            add("themes", JsonArray().apply {
                library.themes.forEach { add(encodeTheme(it)) }
            })
        }
        write(file, root)
    }

    fun importTheme(source: Path): PlayerTheme = decodeTheme(read(source))

    fun exportTheme(destination: Path, theme: PlayerTheme) {
        require(destination.toAbsolutePath().normalize() != file.toAbsolutePath().normalize())
        if (Files.exists(destination) && Files.exists(file)) require(!Files.isSameFile(destination, file))
        val root = encodeTheme(theme)
        root.addProperty("version", formatVersion)
        write(destination, root)
    }

    private fun read(path: Path): JsonObject = Files.newBufferedReader(path).use { reader ->
        JsonParser.parseReader(reader).asJsonObject.also { root ->
            val version = requireNotNull(root["version"])
            require(version.isJsonPrimitive && version.asJsonPrimitive.isNumber && version.asString == formatVersion.toString())
        }
    }

    private fun decodeTheme(root: JsonObject): PlayerTheme {
        val name = requireNotNull(root["name"])
        require(name.isJsonPrimitive && name.asJsonPrimitive.isString)
        val title = name.asString.trim()
        require(title.isNotEmpty() && title.length <= ThemeNameLimit && title.none(Char::isISOControl))
        fun palette(key: String): Map<ThemeColorRole, Int> {
            val colors = requireNotNull(root[key]).asJsonObject
            return buildMap {
                for (role in ThemeColorRole.entries) {
                    colors[role.jsonKey]?.let { put(role, decodeColor(it)) }
                }
            }
        }
        val immersive = root["nowPlaying"]?.asJsonObject
        return PlayerTheme(title, palette("light"), palette("dark"), buildMap {
            for (role in ImmersiveColorRole.entries) {
                immersive?.get(role.jsonKey)?.let { put(role, decodeColor(it)) }
            }
        })
    }

    private fun decodeColor(value: JsonElement): Int {
        require(value.isJsonPrimitive && value.asJsonPrimitive.isString)
        val hex = value.asString
        require(hex.length == 7 && hex.startsWith('#') && hex.drop(1).all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' })
        return hex.drop(1).toInt(16)
    }

    private fun encodeTheme(theme: PlayerTheme) = JsonObject().apply {
        addProperty("name", theme.name)
        for ((key, dark) in listOf("light" to false, "dark" to true)) {
            add(key, JsonObject().apply {
                for (role in ThemeColorRole.entries) addProperty(role.jsonKey, "#${themeHex(theme.rgb(role, dark))}")
            })
        }
        add("nowPlaying", JsonObject().apply {
            for (role in ImmersiveColorRole.entries) addProperty(role.jsonKey, "#${themeHex(theme.rgb(role))}")
        })
    }

    private fun write(destination: Path, root: JsonObject) {
        val path = destination.toAbsolutePath()
        Files.createDirectories(path.parent)
        val temp = Files.createTempFile(path.parent, ".theme-", ".tmp")
        try {
            Files.newBufferedWriter(temp).use { gson.toJson(root, it) }
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    private companion object {
        const val formatVersion = 1
        val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()
    }
}

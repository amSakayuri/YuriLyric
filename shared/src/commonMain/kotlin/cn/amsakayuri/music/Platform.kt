package cn.amsakayuri.music

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
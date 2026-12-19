package com.matrix.prismalfx.agsl

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

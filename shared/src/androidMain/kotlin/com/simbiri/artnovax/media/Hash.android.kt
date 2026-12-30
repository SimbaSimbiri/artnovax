package com.simbiri.artnovax.media

import java.security.MessageDigest

internal actual fun sha256Of(
    bytes: ByteArray,
): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }

internal actual fun temporaryFolder(): String = checkNotNull(System.getProperty("java.io.tmpdir")) + "/artnovax"

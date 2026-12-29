package com.simbiri.artnovax.storage

/**
 * Encrypts what is private to the user before it is written to a file. Both
 * functions throw when the device refuses.
 */
interface Vault {
    fun encrypt(bytes: ByteArray): ByteArray

    fun decrypt(bytes: ByteArray): ByteArray
}

package com.simbiri.artnovax.storage

import com.sun.jna.platform.win32.Crypt32Util

/**
 * Encrypts with the Windows account of the user, so other users and other
 * computers cannot read it.
 */
class WindowsVault : Vault {
    override fun encrypt(bytes: ByteArray): ByteArray = Crypt32Util.cryptProtectData(bytes)

    override fun decrypt(bytes: ByteArray): ByteArray = Crypt32Util.cryptUnprotectData(bytes)
}

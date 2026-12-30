package com.simbiri.artnovax.account

import com.simbiri.artnovax.storage.WindowsVault
import kotlinx.datetime.LocalDate
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountRulesTest {
    @Test
    fun `passwords count characters as people see them`() {
        assertFalse(AccountRules.isPassword("a".repeat(14)))
        assertTrue(AccountRules.isPassword("a".repeat(15)))
        assertFalse(AccountRules.isPassword("🎨".repeat(14)))
        assertFalse(AccountRules.isPassword(" ".repeat(20)))
        assertFalse(AccountRules.isPassword("a".repeat(129)))
    }

    @Test
    fun `birth dates must exist and be in the past`() {
        val today = LocalDate(2026, 12, 29)

        assertEquals(LocalDate(2000, 2, 29), AccountRules.birthDateOf("29022000", today))
        assertNull(AccountRules.birthDateOf("29022001", today))
        assertNull(AccountRules.birthDateOf("30122026", today))
        assertNull(AccountRules.birthDateOf("01011899", today))
        assertNull(AccountRules.birthDateOf("0101200", today))
    }

    @Test
    fun `users may join from their 18th birthday`() {
        val today = LocalDate(2026, 12, 30)

        assertTrue(AccountRules.hasAgeToJoin(LocalDate(2008, 12, 30), today))
        assertFalse(AccountRules.hasAgeToJoin(LocalDate(2008, 12, 31), today))
        assertFalse(AccountRules.hasAgeToJoin(LocalDate(2008, 2, 29), LocalDate(2026, 2, 28)))
        assertTrue(AccountRules.hasAgeToJoin(LocalDate(2008, 2, 29), LocalDate(2026, 3, 1)))
    }

    @Test
    fun `users may join until the day before their 31st birthday`() {
        val today = LocalDate(2026, 12, 30)

        assertTrue(AccountRules.hasAgeToJoin(LocalDate(1995, 12, 31), today))
        assertFalse(AccountRules.hasAgeToJoin(LocalDate(1995, 12, 30), today))
        assertTrue(AccountRules.hasAgeToJoin(LocalDate(1960, 1, 1), today, isStaff = true))
        assertFalse(AccountRules.hasAgeToJoin(LocalDate(2008, 12, 31), today, isStaff = true))
        assertTrue(AccountRules.hasAgeToJoin(LocalDate(1996, 2, 29), LocalDate(2027, 2, 28)))
        assertFalse(AccountRules.hasAgeToJoin(LocalDate(1996, 2, 29), LocalDate(2027, 3, 1)))
    }

    @Test
    fun `sessions are encrypted on Windows`() = runBlocking {
        if (!System.getProperty("os.name").startsWith("Windows")) return@runBlocking
        val folder = createTempDirectory("artnovax").toFile()

        try {
            val store = EncryptedSessionStore(folder.path, WindowsVault())
            assertNull(store.load())
            store.save(FakeServer.session(1))
            store.save(FakeServer.session(2))

            assertEquals("refresh-2", EncryptedSessionStore(folder.path, WindowsVault()).load()?.refreshToken)
            assertFalse("refresh-2" in File(folder, "session").readBytes().decodeToString())

            File(folder, "session").writeText("damaged")
            assertNull(store.load())
            store.save(FakeServer.session(3))
            store.clear()
            assertEquals(emptyList(), folder.list()?.toList())
        } finally {
            folder.deleteRecursively()
        }
    }
}

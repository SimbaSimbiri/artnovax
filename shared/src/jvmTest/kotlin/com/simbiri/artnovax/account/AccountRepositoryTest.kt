package com.simbiri.artnovax.account

import com.simbiri.artnovax.network.ApiError
import com.simbiri.artnovax.network.ApiResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class AccountRepositoryTest {
    private val server = FakeServer()
    private val store = MemorySessionStore()

    @Test
    fun `logging in keeps the user signed in after a restart`() = runTest {
        val accounts = server.services(store).accounts
        accounts.expect<AccountState.SignedOut>()

        assertEquals(ApiResult.Success(Unit), accounts.logIn("ada@example.org", FakeServer.PASSWORD))
        assertEquals("Ada", accounts.expect<AccountState.SignedIn>().account.firstName)

        val restarted = server.services(store).accounts.expect<AccountState.SignedIn>()
        assertEquals("Ada", restarted.account.firstName)
        assertEquals(false, restarted.isFresh)
    }

    @Test
    fun `a wrong password is explained and changes nothing`() = runTest {
        val accounts = server.services(store).accounts
        val result = accounts.logIn("ada@example.org", "wrong")

        val error = assertIs<ApiError.Rejected>(assertIs<ApiResult.Failure>(result).error)
        assertEquals("INVALID_CREDENTIALS", error.code)
        assertNull(store.load())
    }

    @Test
    fun `requests that expire together renew the session once`() = runTest {
        val accounts = signedIn()
        server.expireAccessToken()

        List(8) { async { accounts.updateAccount() } }.awaitAll()

        assertEquals(1, server.renewals)
        assertEquals("refresh-2", store.load()?.refreshToken)
        accounts.expect<AccountState.SignedIn>()
    }

    @Test
    fun `changing the password keeps this device logged in`() = runTest {
        val accounts = signedIn()
        val before = store.load()?.accessToken

        assertEquals(ApiResult.Success(Unit), accounts.changePassword(FakeServer.PASSWORD, "another quiet morning"))

        assertNotEquals(before, store.load()?.accessToken)
        accounts.updateAccount()
        accounts.expect<AccountState.SignedIn>()
        assertEquals(0, server.renewals)
    }

    @Test
    fun `the password can be changed with an expired token`() = runTest {
        val accounts = signedIn()
        server.expireAccessToken()

        assertEquals(ApiResult.Success(Unit), accounts.changePassword(FakeServer.PASSWORD, "another quiet morning"))
        assertEquals("another quiet morning", server.password)
        accounts.expect<AccountState.SignedIn>()
    }

    @Test
    fun `a changed password is explained when logging in again fails`() = runTest {
        val accounts = signedIn()
        server.isLoginBroken = true

        assertEquals(ApiResult.Success(Unit), accounts.changePassword(FakeServer.PASSWORD, "another quiet morning"))
        assertEquals(AccountState.SignedOut.Reason.PASSWORD_CHANGED, accounts.expect<AccountState.SignedOut>().reason)
        assertNull(store.load())
    }

    @Test
    fun `leaving a screen does not lose a renewed session`() = runTest {
        val accounts = signedIn()
        server.expireAccessToken()

        val request = async { accounts.updateAccount() }
        delay(20)
        request.cancel()
        delay(200)

        assertEquals("refresh-2", store.load()?.refreshToken)
    }

    @Test
    fun `a session ended by the server signs the user out`() = runTest {
        val accounts = signedIn()
        server.endSession()
        accounts.updateAccount()

        assertEquals(AccountState.SignedOut(AccountState.SignedOut.Reason.EXPIRED), accounts.expect<AccountState.SignedOut>())
        assertNull(store.load())
    }

    @Test
    fun `the user stays signed in offline`() = runTest {
        server.isOffline = true
        store.save(FakeServer.session())
        val accounts = server.services(store).accounts
        accounts.expect<AccountState.SignedIn>()

        assertEquals(ApiResult.Failure(ApiError.Offline), accounts.sendEmailCode())
        accounts.expect<AccountState.SignedIn>()
        assertEquals("refresh-1", store.load()?.refreshToken)
    }

    @Test
    fun `logging out works offline`() = runTest {
        val accounts = signedIn()
        server.isOffline = true
        accounts.logOut()

        assertEquals(AccountState.SignedOut(), accounts.expect<AccountState.SignedOut>())
        assertNull(store.load())
    }

    @Test
    fun `a session renewed by another window is used`() = runTest {
        val accounts = signedIn()
        server.expireAccessToken()
        server.services(store).accounts.updateAfterStart()
        assertEquals(1, server.renewals)

        accounts.updateAccount()
        assertEquals(1, server.renewals)
        accounts.expect<AccountState.SignedIn>()
    }

    private suspend fun AccountRepository.updateAfterStart() {
        expect<AccountState.SignedIn>()
        updateAccount()
    }

    private suspend fun signedIn(): AccountRepository {
        store.save(FakeServer.session())
        val accounts = server.services(store).accounts
        accounts.expect<AccountState.SignedIn>()
        // Waits for the update after the start.
        withTimeout(20_000) { while ("/me" !in server.requests) delay(5) }
        delay(50)
        return accounts
    }

    private suspend inline fun <reified T : AccountState> AccountRepository.expect(): T =
        withTimeout(20_000) { state.first { it is T } as T }

    private fun runTest(test: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) = runBlocking { test() }
}

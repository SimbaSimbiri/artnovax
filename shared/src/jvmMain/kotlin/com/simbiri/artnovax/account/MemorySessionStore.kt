package com.simbiri.artnovax.account

/** Forgets the session when the app closes. */
class MemorySessionStore(
    private var session: Session? = null,
) : SessionStore {
    override suspend fun load() = session

    override suspend fun save(session: Session) {
        this.session = session
    }

    override suspend fun clear() {
        session = null
    }
}

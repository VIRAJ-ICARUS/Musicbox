package com.musicbox.player

import android.app.Activity

data class Account(val name: String, val email: String, val photoUrl: String?)

/** The app only talks to this interface, so it builds and runs before Google sign-in is set up. */
interface AuthBackend {
    val configured: Boolean
    fun cached(): Account?
    suspend fun signIn(activity: Activity): Account?
    suspend fun signOut()
}

object NoAuth : AuthBackend {
    override val configured = false
    override fun cached(): Account? = null
    override suspend fun signIn(activity: Activity): Account? = null
    override suspend fun signOut() {}
}
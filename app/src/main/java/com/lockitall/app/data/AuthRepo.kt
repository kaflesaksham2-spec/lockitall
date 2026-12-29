package com.lockitall.app.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.datastore.preferences.core.edit
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.lockitall.app.R
import com.lockitall.app.service.ShieldService
import com.lockitall.app.util.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** A sign-in or account error with a short message that can be shown as-is. */
class SignInException(message: String) : Exception(message)

/**
 * Real sign-in for the app: email + password and Google, both through Firebase
 * Authentication. One email form handles both sign-in and sign-up.
 */
object AuthRepo {

    fun auth(): FirebaseAuth = FirebaseAuth.getInstance()

    fun currentUser(): FirebaseUser? = auth().currentUser

    /** Emits the signed-in user, or null when signed out. */
    val userFlow: Flow<FirebaseUser?> = callbackFlow {
        val a = auth()
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        a.addAuthStateListener(listener)
        awaitClose { a.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    private suspend fun setLastMethod(context: Context, method: String) {
        context.applicationContext.dataStore.edit { it[Keys.LAST_METHOD] = method }
    }

    suspend fun continueWithGoogle(context: Context) {
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val response = try {
            CredentialManager.create(context).getCredential(context, request)
        } catch (e: GetCredentialCancellationException) {
            throw SignInException("")
        } catch (e: NoCredentialException) {
            throw SignInException("Add a Google account on this phone first, or use email.")
        } catch (e: GetCredentialException) {
            throw SignInException("Google sign-in did not work. Try email instead.")
        }
        val credential = response.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw SignInException("Google sign-in did not work. Try again.")
        }
        val idToken = try {
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        } catch (e: GoogleIdTokenParsingException) {
            throw SignInException("Google sign-in did not work. Try again.")
        }
        val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
        try {
            auth().signInWithCredential(firebaseCredential).await()
        } catch (e: Exception) {
            throw SignInException("Google sign-in did not work. Check your connection and try again.")
        }
        setLastMethod(context, "google")
    }

    /**
     * One form for sign-in and sign-up. It tries to sign in. If that fails, it
     * tries to create the account with the same email and password. If the
     * account already exists, the password was wrong.
     */
    suspend fun continueWithEmail(context: Context, email: String, password: String) {
        val a = auth()
        try {
            a.signInWithEmailAndPassword(email, password).await()
            setLastMethod(context, "email")
            return
        } catch (_: Exception) {
            // Fall through: maybe this is a new account.
        }
        try {
            a.createUserWithEmailAndPassword(email, password).await()
            setLastMethod(context, "email")
        } catch (e: FirebaseAuthException) {
            throw SignInException(emailMessage(e.errorCode))
        } catch (e: Exception) {
            throw SignInException("No connection. Check your internet and try again.")
        }
    }

    /** Sends a password reset email. Unknown emails look the same as known ones. */
    suspend fun sendReset(email: String) {
        try {
            auth().sendPasswordResetEmail(email).await()
        } catch (e: FirebaseAuthException) {
            when (e.errorCode) {
                "ERROR_INVALID_EMAIL" -> throw SignInException("Enter a valid email address.")
                "ERROR_NETWORK_REQUEST_FAILED" -> throw SignInException("No connection. Check your internet and try again.")
                "ERROR_TOO_MANY_REQUESTS" -> throw SignInException("Too many tries. Wait a minute and try again.")
                else -> Unit // Do not reveal whether the email has an account.
            }
        }
    }

    /** Sends the email verification link to the signed-in user. Returns an error text or null. */
    suspend fun sendVerificationEmail(): String? {
        val user = auth().currentUser ?: return "Sign in first."
        return try {
            user.sendEmailVerification().await()
            null
        } catch (_: Exception) {
            "Could not send the email. Check your connection and try again."
        }
    }

    /** Removes the signed-in user's synced data from this phone. */
    private suspend fun clearLocalAccount(context: Context) {
        val app = context.applicationContext
        MinutesRepo.setTokens(0)
        MinutesRepo.setScreenMinutes(0)
        app.dataStore.edit { p ->
            p[Keys.BLOCKED] = emptySet()
            p[Keys.AGE_13] = false
            p.remove(Keys.PUSHUP_GOAL)
            p.remove(Keys.STEPS_GOAL)
            p.remove(Keys.STEPS_DAY)
            p.remove(Keys.STEPS_BASE)
            p.remove(Keys.STEPS_CLAIMED)
            p.remove(Keys.habitLast("pushups_paid"))
            Keys.HABIT_IDS.forEach { id -> p.remove(Keys.habitLast(id)) }
        }
        runCatching { UserData.clearLocal(app) }
    }

    suspend fun signOut(context: Context) {
        val app = context.applicationContext
        // Clear local account data first so it is never pushed for the next user.
        clearLocalAccount(app)
        auth().signOut()
        ShieldService.stop(app)
    }

    /** Deletes the synced record, all saved subcollections, and the sign-in account. */
    suspend fun deleteAccount(context: Context) {
        val app = context.applicationContext
        val user = auth().currentUser ?: return
        try {
            // Leave any study group first so no name or weekly count is left behind.
            runCatching { GroupRepo.leaveGroup(context) }
            UserData.deleteUserCloudData(user.uid)
            // Remove this user's own habit requests too.
            val db = FirebaseFirestore.getInstance()
            val requests = runCatching {
                db.collection("habitRequests").whereEqualTo("uid", user.uid).limit(100).get().await()
            }.getOrNull()
            if (requests != null && !requests.isEmpty) {
                val batch = db.batch()
                requests.documents.forEach { batch.delete(it.reference) }
                runCatching { batch.commit().await() }
            }
        } catch (_: Exception) {
            // If the record cannot be removed, still try to remove the account.
        }
        try {
            user.delete().await()
        } catch (e: FirebaseAuthException) {
            if (e.errorCode == "ERROR_REQUIRES_RECENT_LOGIN") {
                throw SignInException("Sign out, sign in again, then delete the account.")
            }
            throw SignInException("Could not delete the account. Check your connection and try again.")
        }
        clearLocalAccount(app)
        ShieldService.stop(app)
    }

    private fun emailMessage(code: String?): String = when (code) {
        "ERROR_EMAIL_ALREADY_IN_USE", "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "Wrong email or password."
        "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
        "ERROR_WEAK_PASSWORD" -> "Use at least 8 characters for the password."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many tries. Wait a minute and try again."
        "ERROR_NETWORK_REQUEST_FAILED" -> "No connection. Check your internet and try again."
        "ERROR_USER_DISABLED" -> "This account is switched off."
        else -> "Could not sign in. Check your email and password, then try again."
    }
}

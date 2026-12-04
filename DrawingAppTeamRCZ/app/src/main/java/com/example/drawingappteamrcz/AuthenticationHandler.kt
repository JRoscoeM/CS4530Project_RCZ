package com.example.drawingappteamrcz

import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

data class AuthState(
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null
)

class AuthenticationHandler
{
    private val auth: FirebaseAuth = Firebase.auth

    fun isSignedIn() = auth.currentUser != null

    fun signOutUser() {
        auth.signOut()
    }

    fun signUpUser(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    )
    {
        if (email.isBlank() || password.isBlank())
        {
            onFailure("Enter a valid email and a password that is at least 6 characters long.")
            return
        } else
        {
            auth.createUserWithEmailAndPassword(email.trim(), password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful)
                    {
                        onSuccess()
                    } else
                    {
                        onFailure(task.exception.toAuthMessage("Sign-up Failed!"))
                    }
                }
        }
    }

    fun signInUser(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    )
    {
        if (email.isBlank() || password.isBlank())
        {
            onFailure("Enter your email and password.")
            return
        } else
        {
            auth.signInWithEmailAndPassword(email.trim(), password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful)
                    {
                        onSuccess()
                    } else
                    {
                        onFailure(task.exception.toAuthMessage("Sign-in Failed!"))
                    }
                }
        }
    }

    private fun Exception?.toAuthMessage(fallback: String): String =
        if (this is FirebaseNetworkException)
        {
            "No internet connection. Check your connection and try again."
        } else
        {
            this?.localizedMessage ?: fallback
        }
}

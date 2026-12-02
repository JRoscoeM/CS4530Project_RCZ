package com.example.drawingappteamrcz

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class AuthenticationHandler
{
    private val auth: FirebaseAuth = Firebase.auth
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
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful)
                    {
                        val user = auth.currentUser
                        onSuccess()
                    } else
                    {
                        onFailure(task.exception?.localizedMessage ?: "Sign-up Failed!")
                    }
                }
        }
    }
}
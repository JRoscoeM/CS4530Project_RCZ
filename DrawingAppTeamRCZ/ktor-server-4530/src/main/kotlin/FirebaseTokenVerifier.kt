package com.example

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseToken
import java.io.FileInputStream

/** Verifies the Firebase ID token sent by the Android app with each protected request. */
object FirebaseTokenVerifier {
    private val auth: FirebaseAuth by lazy {
        if (FirebaseApp.getApps().isEmpty()) {
            val credentialsPath = System.getenv("GOOGLE_APPLICATION_CREDENTIALS")
                ?: error(
                    "GOOGLE_APPLICATION_CREDENTIALS must point to the Firebase service-account JSON file."
                )

            val options = FileInputStream(credentialsPath).use { stream ->
                FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(stream))
                    .build()
            }
            FirebaseApp.initializeApp(options)
        }
        FirebaseAuth.getInstance()
    }

    fun verify(idToken: String): FirebaseToken = auth.verifyIdToken(idToken)
}

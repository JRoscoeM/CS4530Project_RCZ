package com.example.drawingappteamrcz.composables

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.drawingappteamrcz.DrawingViewModel

private enum class AuthMode { Choose, SignIn, SignUp }

@Composable
fun AuthView(vm: DrawingViewModel, onAuthenticated: () -> Unit)
{
    var mode by remember { mutableStateOf(AuthMode.Choose) }
    val authState by vm.authState.collectAsState()
    LaunchedEffect(authState.isLoggedIn) {
        if (authState.isLoggedIn) onAuthenticated()
    }
    BackHandler(enabled = mode != AuthMode.Choose) {
        mode = AuthMode.Choose
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (mode)
        {
            AuthMode.Choose -> Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = {
                    mode = AuthMode.SignIn
                }) {
                    Text("Sign In")
                }
                Button({
                    mode = AuthMode.SignUp
                }) {
                    Text("Sign Up")
                }
            }

            AuthMode.SignIn -> Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val emailState = rememberTextFieldState()
                Text("Enter your Email address:")
                OutlinedTextField(
                    state = emailState,
                    placeholder = { Text("email") }
                )
                val passwordState = rememberTextFieldState()
                Text("Enter your password:")
                OutlinedSecureTextField(
                    state = passwordState,
                    placeholder = { Text("password") }
                )
                Button(
                    enabled = !authState.isLoading,
                    onClick = {
                        vm.signIn(
                            emailState.text.toString(),
                            passwordState.text.toString()
                        )
                    }) {
                    Text("Sign in")
                }
                TextButton(onClick = { mode = AuthMode.Choose }) {
                    Text("Back")
                }
            }

            AuthMode.SignUp -> Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val emailState = rememberTextFieldState()
                Text("Enter your Email address:")
                OutlinedTextField(
                    state = emailState,
                    placeholder = { Text("example@gmail.com") }
                )
                val passwordState = rememberTextFieldState()
                Text("Enter your password:")
                OutlinedSecureTextField(
                    state = passwordState,
                    placeholder = { Text("At least 6 characters") }
                )
                Button(
                    enabled = !authState.isLoading,
                    onClick = {
                        vm.signUp(
                            emailState.text.toString(),
                            passwordState.text.toString()
                        )
                    }) {
                    Text("Sign up")
                }
                TextButton(onClick = { mode = AuthMode.Choose }) {
                    Text("Back")
                }
            }
        }
        if (authState.isLoading) CircularProgressIndicator()
        authState.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

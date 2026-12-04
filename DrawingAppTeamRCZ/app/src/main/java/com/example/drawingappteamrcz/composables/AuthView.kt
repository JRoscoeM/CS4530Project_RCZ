package com.example.drawingappteamrcz.composables

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = when (mode)
            {
                AuthMode.Choose -> "Drawing App"
                AuthMode.SignIn -> "Sign in"
                AuthMode.SignUp -> "Create account"
            },
            style = MaterialTheme.typography.headlineMedium
        )

        // Keeps the form from stretching too wide on tablets
        val formModifier = Modifier
            .widthIn(max = 400.dp)
            .fillMaxWidth()

        when (mode)
        {
            AuthMode.Choose -> Column(
                modifier = formModifier,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { mode = AuthMode.SignIn },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign in")
                }
                OutlinedButton(
                    onClick = { mode = AuthMode.SignUp },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Create account")
                }
            }

            AuthMode.SignIn -> Column(
                modifier = formModifier,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val emailState = rememberTextFieldState()
                OutlinedTextField(
                    state = emailState,
                    label = { Text("Email") },
                    modifier = Modifier.fillMaxWidth()
                )
                val passwordState = rememberTextFieldState()
                OutlinedSecureTextField(
                    state = passwordState,
                    label = { Text("Password") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !authState.isLoading,
                    onClick = {
                        vm.signIn(
                            emailState.text.toString(),
                            passwordState.text.toString()
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign in")
                }
                TextButton(
                    onClick = { mode = AuthMode.Choose },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Back")
                }
            }

            AuthMode.SignUp -> Column(
                modifier = formModifier,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val emailState = rememberTextFieldState()
                OutlinedTextField(
                    state = emailState,
                    label = { Text("Email") },
                    placeholder = { Text("example@gmail.com") },
                    modifier = Modifier.fillMaxWidth()
                )
                val passwordState = rememberTextFieldState()
                OutlinedSecureTextField(
                    state = passwordState,
                    label = { Text("Password") },
                    placeholder = { Text("At least 6 characters") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !authState.isLoading,
                    onClick = {
                        vm.signUp(
                            emailState.text.toString(),
                            passwordState.text.toString()
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Create account")
                }
                TextButton(
                    onClick = { mode = AuthMode.Choose },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Back")
                }
            }
        }
        if (authState.isLoading) CircularProgressIndicator()
        authState.error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = formModifier
            )
        }
    }
}

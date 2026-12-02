package com.example.drawingappteamrcz.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.example.drawingappteamrcz.DrawingViewModel

@Composable
fun AuthView(vm: DrawingViewModel)
{
    var signInClicked by remember { mutableStateOf(false) }
    var signUpClicked by remember { mutableStateOf(false) }
    if (!signInClicked && !signUpClicked)
    {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = {
                signInClicked = true
            }) {
                Text("Sign In")
            }
            Button({
                signUpClicked = true
            }) {
                Text("Sign Up")
            }
        }
    } else if (signInClicked && !signUpClicked)
    {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val emailState = rememberTextFieldState()
            Text("Enter your Email address:")
            OutlinedTextField(
                state = emailState,
                placeholder = { Text("email") }
            )
            val passwordState = rememberTextFieldState()
            Text("Enter your Email address:")
            OutlinedTextField(
                state = passwordState,
                placeholder = { Text("password") }
            )
        }
    } else if (!signInClicked && signUpClicked)
    {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val emailState = rememberTextFieldState()
            Text("Enter your Email address:")
            OutlinedTextField(
                state = emailState,
                placeholder = { Text("example@gmail.com") }
            )
            val passwordState = rememberTextFieldState()
            Text("Enter your Email address:")
            OutlinedTextField(
                state = passwordState,
                placeholder = { Text("At least 6 characters") }
            )
            Button(onClick = {
                
            }) {

            }
        }
    } else
    {
        throw Exception("I shouldn't be possible.")
    }
}
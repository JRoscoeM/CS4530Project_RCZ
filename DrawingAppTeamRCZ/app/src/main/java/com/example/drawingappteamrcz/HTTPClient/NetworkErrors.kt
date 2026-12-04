package com.example.drawingappteamrcz.HTTPClient

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Turns a network failure into a short message that is safe to show the user. */
fun Throwable.toUserMessage(): String = when (this)
{
    is HttpRequestTimeoutException,
    is ConnectTimeoutException,
    is SocketTimeoutException -> "The request timed out. Please try again."

    is UnknownHostException,
    is ConnectException -> "No internet connection. Check your connection and try again."

    is ResponseException -> "Server error (${response.status.value}). Please try again later."
    is IOException -> "Network error. Please try again."
    else -> "Something went wrong. Please try again."
}

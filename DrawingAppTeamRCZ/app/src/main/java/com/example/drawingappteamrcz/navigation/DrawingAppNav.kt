package com.example.drawingappteamrcz.navigation

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.drawingappteamrcz.DrawingViewModel
import com.example.drawingappteamrcz.composables.DashboardView
import com.example.drawingappteamrcz.composables.SplashView
import androidx.compose.ui.Modifier
import com.example.drawingappteamrcz.composables.AIView
import com.example.drawingappteamrcz.composables.AI_IMPORTED_DRAWING_URI_KEY
import com.example.drawingappteamrcz.composables.AuthView
import com.example.drawingappteamrcz.composables.DrawingRoute
import com.example.drawingappteamrcz.composables.CloudView
import com.example.drawingappteamrcz.CloudViewModel
import com.example.drawingappteamrcz.CloudViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun DrawingAppNav(
    myVM: DrawingViewModel, myNavController: NavHostController, startDestination: String,
    modifier: Modifier = Modifier
)
{
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        myVM.messages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    NavHost(myNavController, startDestination, modifier = modifier) {
        composable("dashboard") {
            DashboardView(
                myVM = myVM,
                onOpenCloud = { myNavController.navigate("cloud") },
                onSignOut = {
                    myVM.signOut()
                    myNavController.navigate("auth") {
                        popUpTo("dashboard") { inclusive = true }
                    }
                },
                onNewDrawing = {
                    myVM.startNewDrawing()
                    myNavController.navigate("drawing")
                },
                onOpenDrawing = { drawing ->
                    myVM.loadDrawing(drawing)
                    myNavController.navigate("drawing")
                }
            )
        }
        composable("drawing") {
            DrawingRoute(
                viewModel = myVM,
                onFinished = {
                    myNavController.popBackStack()
                },
                myNavController
            )
        }
        composable("ai") {
            val drawingUri = myNavController.previousBackStackEntry
                ?.savedStateHandle
                ?.get<String>(AI_IMPORTED_DRAWING_URI_KEY)
                ?.let(Uri::parse)

            AIView(
                navController = myNavController,
                drawingUri = drawingUri,
                viewModel = myVM
            )
        }
        composable("splash") {
            SplashView {
                myNavController.navigate("auth") {
                    popUpTo("splash") { inclusive = true }
                }
            }
        }
        composable("auth") {
            AuthView(vm = myVM) {
                myNavController.navigate("dashboard") {
                    popUpTo("auth") { inclusive = true }
                }
            }
        }
        composable("cloud") {
            val cloudViewModel: CloudViewModel = viewModel(factory = CloudViewModelProvider.Factory)
            CloudView(
                viewModel = cloudViewModel,
                onOpenDrawing = { imagePath, title ->
                    myVM.openCloudImage(imagePath, title)
                    myNavController.navigate("drawing")
                },
                onFinished = {
                    myNavController.navigate("dashboard") {
                        popUpTo("dashboard") { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }
    }

}


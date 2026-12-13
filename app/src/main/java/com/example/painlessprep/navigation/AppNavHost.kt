package com.example.painlessprep.navigation

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.painlessprep.ui.ProjectDetailsScreen
import com.example.painlessprep.ui.AccountType
import com.example.painlessprep.ui.CameraScreen
import com.example.painlessprep.ui.JobsScreen
import com.example.painlessprep.ui.SignInScreen
import com.example.painlessprep.ui.SignupScreen
import com.example.painlessprep.ui.UserType
import com.example.painlessprep.ui.WelcomeScreen
import com.example.painlessprep.ui.theme.PainlessPrepTheme
import com.example.painlessprep.viewmodel.AuthViewModel
import com.example.painlessprep.viewmodel.DatabaseViewModel

@Composable
fun AppNavHost(authViewModel: AuthViewModel = viewModel(), dataVm: DatabaseViewModel = viewModel(), cameraContent: @Composable (onBackClicked: () -> Unit, roomId: Int) -> Unit) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val user by authViewModel.user.collectAsStateWithLifecycle()

    // remembers what the user picked on the Welcome screen (null = not picked yet)
    var selectedType by rememberSaveable { mutableStateOf<UserType?>(null) }

    // Goes to Jobs and clears Welcome/Sign In/Sign Up so Back doesn't return to them
    val goToJobs: () -> Unit = {
        navController.navigate(Routes.JOBS) {
            popUpTo(Routes.SIGN_IN) { inclusive = true }
        }
    }

    //If user has already signed in and leaves app, they will be sent to Jobs screen after reopening the app again.
    val startDestination = if (user != null) Routes.JOBS else Routes.SIGN_IN

    //Reacts to sign in and sign out
    LaunchedEffect(user){
        val route = navController.currentDestination?.route
        val onAuthScreen = route == Routes.SIGN_IN || route == Routes.WELCOME || route == Routes.SIGN_UP

        if (user != null && onAuthScreen){
            goToJobs()
        } else if (user == null && !onAuthScreen){
            navController.navigate(Routes.SIGN_IN){
                popUpTo(Routes.JOBS) { inclusive = true }
            }
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {

        composable(Routes.WELCOME) {
            WelcomeScreen(
                onContinue = { userType ->
                    selectedType = userType
                    navController.navigate(Routes.SIGN_UP)
                },
                onAlreadyHaveAccount = { navController.popBackStack(Routes.SIGN_IN, inclusive=false) }
            )
        }

        composable(Routes.SIGN_IN) {
            SignInScreen(
                onSignIn = {email,password -> authViewModel.signIn(email,password) {
                    success -> if (!success) {Toast.makeText(context, "Sign in failed", Toast.LENGTH_SHORT).show()}
                } },
                onCreateAccount = {
                      navController.navigate(Routes.WELCOME)
                }
            )
        }

        // NEW: sign-up screen
        composable(Routes.SIGN_UP) {
            PainlessPrepTheme {
                SignupScreen(
                    accountType = AccountType.valueOf((selectedType ?: UserType.HOMEOWNER).name),
                    onSignupClick = { form -> authViewModel.signUp(form) { success -> if (!success) {Toast.makeText(context, "Sign up failed", Toast.LENGTH_SHORT).show()}} }
                )
            }
        }

        composable(Routes.JOBS) {
            JobsScreen(
                databaseViewModel = dataVm,
                onProjectClick = {houseId -> navController.navigate(Routes.projectDetails(houseId))
                },
                onSignOut = { authViewModel.signOut() }
            )
        }

        composable(
            route = Routes.PROJECT_DETAILS,
            arguments = listOf(
                navArgument("houseId") {
                    type = NavType.IntType
                }
            )
        ) { backStackEntry ->

            val houseId = backStackEntry.arguments
                ?.getInt("houseId") ?: return@composable

            ProjectDetailsScreen(
                houseId = houseId,
                databaseViewModel = dataVm,
                // navigate back to JobsScreen
                onBack = {
                    navController.navigate(Routes.JOBS) {
                        popUpTo(Routes.JOBS) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }
                },
                onAddWindow = { roomId ->
                    navController.navigate(Routes.cameraScreen(roomId))
                }
            )
        }

        composable(Routes.CAMERA, arguments = listOf(navArgument("roomId") {type = NavType.IntType})) {
            entry ->
            cameraContent(
                {navController.popBackStack()},
                entry.arguments!!.getInt("roomId")
            )
        }
    }
}
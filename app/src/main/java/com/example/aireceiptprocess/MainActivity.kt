package com.example.aireceiptprocess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.aireceiptprocess.UIScreen.AIScannerScreen
import com.example.aireceiptprocess.UIScreen.ReceiptDetailScreen
import com.example.aireceiptprocess.ViewModel.ReceiptScannerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation()
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
fun AppNavigation() {
    val navController = rememberNavController()

    // One shared ViewModel for both screens — this is what lets the AI result
    // picked in "scanner" carry over to "detail" without re-fetching it.
    val receiptViewModel: ReceiptScannerViewModel = viewModel()

    NavHost(navController = navController, startDestination = "scanner") {

        composable("scanner") {
            AIScannerScreen(
                viewModel = receiptViewModel,
                onBack = { /* nothing to go back to yet — first screen */ },
                onScanned = { navController.navigate("detail") }
            )
        }

        composable(route = "detail") {
            ReceiptDetailScreen(
                viewModel = receiptViewModel,
                onBack = {
                    receiptViewModel.reset()
                    navController.popBackStack()
                },
                onSaved = { navController.navigate(route = "home") }
            )
        }

        // Placeholder — replace with whoever's building the home/expense screen
        composable("home") {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Receipt saved! (home screen goes here)")
            }
        }
    }
}
package com.example.aireceiptprocess.UIScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aireceiptprocess.Model.Receipt
import com.example.aireceiptprocess.Model.ReceiptItem
import com.example.aireceiptprocess.Model.ScanState
import com.example.aireceiptprocess.ViewModel.ReceiptScannerViewModel
import java.util.Locale

private val CreamBackground = Color(0xFFF6EFC9)
private val ButtonYellow = Color(0xFFE8D46A)
private val MaxContentWidth = 500.dp

@Composable
fun ReceiptDetailScreen(
    viewModel: ReceiptScannerViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val state = viewModel.state.value
    var hasSaved by remember { mutableStateOf(false) }

    // IMPORTANT: this is the fix. Do NOT derive the receipt to display directly
    // from `(state as? ScanState.Success)?.receipt` — as soon as Save is tapped,
    // state moves to ScanState.Saving, that cast becomes null, and the whole
    // screen loses its data mid-save (which is the "stuck loading forever" bug).
    // Instead, remember the receipt once we get it, and only ever UPDATE it on
    // a Success state — Saving/Error don't clear it.
    var receipt by remember { mutableStateOf<Receipt?>(null) }
    LaunchedEffect(state) {
        if (state is ScanState.Success) {
            receipt = state.receipt
        }
        if (state is ScanState.Success && hasSaved) {
            onSaved()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .windowInsetsPadding(WindowInsets.systemBars),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {

            // ---- Everything except the button lives in here and scrolls together ----
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text("Receipt detail", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.weight(1.4f))
                }

                Spacer(modifier = Modifier.height(16.dp))

                val currentReceipt = receipt
                if (currentReceipt == null) {
                    // Only shown before the FIRST successful scan result arrives —
                    // no longer shown again during Saving, since `receipt` now
                    // persists across state changes.
                    Box(
                        modifier = Modifier.fillMaxWidth().height(300.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    SummaryRow(label = "Store :", value = currentReceipt.storeName)
                    SummaryRow(label = "Date :", value = currentReceipt.date)
                    SummaryRow(label = "Total :", value = "RM${"%.2f".format(Locale.US, currentReceipt.totalAmount)}")

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Qty", modifier = Modifier.width(36.dp), fontWeight = FontWeight.SemiBold)
                        Text("Item", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Text("Amount(RM)", fontWeight = FontWeight.SemiBold)
                    }

                    Column {
                        currentReceipt.items.forEach { item -> ReceiptItemRow(item) }
                    }

                    if (state is ScanState.Error) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = state.message, color = MaterialTheme.colorScheme.error)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ---- Confirm & Save: outside the scrollable Column, always visible ----
            Button(
                onClick = {
                    hasSaved = true
                    viewModel.saveReceipt()
                },
                enabled = receipt != null && state !is ScanState.Saving,
                colors = ButtonDefaults.buttonColors(containerColor = ButtonYellow, contentColor = Color.Black),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state is ScanState.Saving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Confirm & Save")
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, modifier = Modifier.width(80.dp), fontWeight = FontWeight.SemiBold)
        Text(value)
    }
}

@Composable
private fun ReceiptItemRow(item: ReceiptItem) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("${item.qty}", modifier = Modifier.width(36.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name)
            if (item.description.isNotBlank()) {
                Text(item.description, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
            }
        }
        Text("%.2f".format(Locale.US, item.amount))
    }
}
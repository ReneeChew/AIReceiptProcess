package com.example.aireceiptprocess.Model

// One item line on the receipt, e.g. "2x Cheese Rabtokki - 18.90"
data class ReceiptItem(
    val name: String,
    val description: String = "",
    val qty: Int = 1,
    val amount: Double = 0.0
)

// The full receipt, filled in by the AI after scanning
data class Receipt(
    val id: String = "",
    val storeName: String = "",
    val date: String = "",       // format: yyyy-MM-dd
    val totalAmount: Double = 0.0,
    val imageUrl: String = "",
    val items: List<ReceiptItem> = emptyList()
)

// Tracks what stage the screen is in, so the UI knows what to show
sealed class ScanState {
    object Idle : ScanState()
    object Processing : ScanState()
    object Saving : ScanState()
    data class Success(val receipt: Receipt) : ScanState()
    data class Error(val message: String) : ScanState()
}


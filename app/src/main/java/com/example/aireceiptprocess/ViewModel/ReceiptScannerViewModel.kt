package com.example.aireceiptprocess.ViewModel

import com.example.aireceiptprocess.AI.ReceiptAIService
import com.example.aireceiptprocess.Model.ScanState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State
import com.example.aireceiptprocess.Data.ReceiptRepository

class ReceiptScannerViewModel : ViewModel() {

    // TODO: move this key somewhere safer (local.properties) before submitting
    private val aiService = ReceiptAIService(apiKey = "AQ.Ab8RN6IjADtLc1Y1ZMxAyfXeI_pbtJQVrPHtoIZ9V7uK5_LO9g")
    private val repository = ReceiptRepository()

    private val _state = mutableStateOf<ScanState>(ScanState.Idle)
    val state: State<ScanState> = _state

    private var imageBytes: ByteArray? = null

    fun setImage(bytes: ByteArray) {
        imageBytes = bytes
    }

    // Step 1: send the photo to the AI and show the result
    fun scanReceipt() {
        val bytes = imageBytes
        if (bytes == null) {
            _state.value = ScanState.Error("Please upload a receipt photo first")
            return
        }

        _state.value = ScanState.Processing
        viewModelScope.launch {
            try {
                val receipt = withContext(Dispatchers.IO) { aiService.scanReceipt(bytes) }
                _state.value = ScanState.Success(receipt)
            } catch (e: Exception) {
                _state.value = ScanState.Error(e.message ?: "Could not read this receipt")
            }
        }
    }

    // Step 2: once the user confirms the details look right, save to Supabase
    fun saveReceipt() {
        val currentState = _state.value
        if (currentState !is ScanState.Success) return
        val bytes = imageBytes ?: return

        _state.value = ScanState.Saving
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val imageUrl = repository.uploadImage(bytes)
                    repository.saveReceipt(currentState.receipt, imageUrl)
                }
                _state.value = ScanState.Success(currentState.receipt)
            } catch (e: Exception) {
                _state.value = ScanState.Error(e.message ?: "Could not save this receipt")
            }
        }
    }

    fun reset() {
        imageBytes = null
        _state.value = ScanState.Idle
    }
}
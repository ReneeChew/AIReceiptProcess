package com.example.aireceiptprocess.UIScreen

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.aireceiptprocess.Model.ScanState
import com.example.aireceiptprocess.ViewModel.ReceiptScannerViewModel
import java.io.ByteArrayOutputStream

private val CreamBackground = Color(0xFFF6EFC9)
private val ButtonYellow = Color(0xFFE8D46A)

// Content is capped at this width and centered, so it doesn't stretch edge-to-edge
// and look strange on a tablet — phones are narrower than this anyway, so nothing changes there.
private val MaxContentWidth = 500.dp

// Camera photos can be 4000x3000px+ (several MB). Sending that raw as Base64 to
// the AI can crash the app from memory pressure. Shrinking to this max dimension
// keeps text still perfectly readable for OCR while using a fraction of the memory.
private const val MAX_IMAGE_DIMENSION = 1600

@Composable
fun AIScannerScreen(
    viewModel: ReceiptScannerViewModel,
    onBack: () -> Unit,
    onScanned: () -> Unit
) {
    val context = LocalContext.current
    val state = viewModel.state.value
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val pickImage = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            val resizedBytes = loadAndResizeImage(context, uri)
            if (resizedBytes != null) viewModel.setImage(resizedBytes)
        }
    }

    // Move to the detail screen once the AI has finished reading the receipt
    LaunchedEffect(state) {
        if (state is ScanState.Success) onScanned()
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "AI scanner",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1.4f))
            }

            Spacer(modifier = Modifier.height(5.dp))

            // Upload box — tap to pick a photo, shows a preview once picked
            // NOTE: weight(1f) was here before, but weight() cannot be used inside a
            // verticalScroll column (it needs infinite height, weight needs a bounded one) —
            // that mismatch is what broke landscape. heightIn(min = ...) fixes it without
            // touching any of your Spacer values.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp)
                    .border(BorderStroke(1.dp, Color.Gray.copy(alpha = 0.3f)), RoundedCornerShape(16.dp))
                    .clickable { pickImage.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (selectedImageUri != null) {
                    Image(
                        painter = rememberAsyncImagePainter(selectedImageUri),
                        contentDescription = "Selected receipt",
                        modifier = Modifier.fillMaxWidth(0.85f).fillMaxHeight(0.85f),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(56.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Click to upload", style = MaterialTheme.typography.titleMedium)
                        Text("your receipt", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Supports JPG, PNG", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { viewModel.scanReceipt() },
                enabled = selectedImageUri != null && state !is ScanState.Processing,
                colors = ButtonDefaults.buttonColors(containerColor = ButtonYellow, contentColor = Color.Black),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(0.7f).height(48.dp)
            ) {
                if (state is ScanState.Processing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Process With AI")
                }
            }

            if (state is ScanState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            Spacer(modifier = Modifier.height(150.dp))
        }
    }
}

/**
 * Reads the picked photo and shrinks it to MAX_IMAGE_DIMENSION on its longest side,
 * then compresses to JPEG. This is what actually gets sent to the AI — it avoids
 * the out-of-memory crash that raw multi-megabyte camera photos can cause.
 */
private fun loadAndResizeImage(context: android.content.Context, uri: Uri): ByteArray? {
    return try {
        // Step 1: read just the image dimensions first, without loading full pixels into memory
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOptions)
        }

        val originalWidth = boundsOptions.outWidth
        val originalHeight = boundsOptions.outHeight
        if (originalWidth <= 0 || originalHeight <= 0) return null

        // Step 2: work out how much to downscale by (powers of 2 — fast and memory-safe)
        var sampleSize = 1
        while ((originalWidth / sampleSize) > MAX_IMAGE_DIMENSION ||
            (originalHeight / sampleSize) > MAX_IMAGE_DIMENSION
        ) {
            sampleSize *= 2
        }

        // Step 3: actually decode the image at that smaller size
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap: Bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: return null

        // Step 4: compress to JPEG bytes ready to send to the AI
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
        bitmap.recycle()

        outputStream.toByteArray()
    } catch (e: Exception) {
        null
    }
}
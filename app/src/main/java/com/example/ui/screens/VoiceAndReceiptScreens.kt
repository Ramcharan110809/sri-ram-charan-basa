package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.domain.ParsedExpenseDraft
import com.example.model.ExpenseCategory
import com.example.model.PaymentMethod
import com.example.model.currentDateKey
import com.example.ui.components.GlassCard
import com.example.ui.components.TrackStackTopBar
import com.example.ui.theme.LocalTrackStackColors
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.util.Locale

private const val TAG_OCR = "ReceiptOcr"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceEntryScreen(
    draft: ParsedExpenseDraft?,
    onParseTranscript: (String) -> Unit,
    onClearDraft: () -> Unit,
    onConfirmSave: (
        amount: Double,
        category: ExpenseCategory,
        paymentMethod: PaymentMethod,
        description: String,
        essential: Boolean,
    ) -> Unit,
    onBackHome: () -> Unit,
) {
    val context = LocalContext.current
    val extra = LocalTrackStackColors.current
    var transcriptInput by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf("Tap the microphone or type a phrase like \"I spent 120 rupees on food\"") }

    val speechAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    val speechRecognizer = remember(context) {
        if (speechAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    DisposableEffect(speechRecognizer) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                voiceStatus = "Listening... speak your expense now"
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                voiceStatus = "Voice input didn't catch that (code $error). Try again or use text fallback below."
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    transcriptInput = spoken
                    voiceStatus = "Captured: \"$spoken\""
                    onParseTranscript(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) transcriptInput = partial
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
        speechRecognizer?.setRecognitionListener(listener)
        onDispose { speechRecognizer?.destroy() }
    }

    fun startSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("en", "IN"))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer?.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (speechAvailable) startSpeech() else voiceStatus = "Speech recognition service unavailable on this device. Use manual text below."
        } else {
            voiceStatus = "Microphone permission denied. You can still type your expense phrase below."
        }
    }

    Scaffold(
        topBar = { TrackStackTopBar(title = "Voice Expense Entry", onBack = onBackHome) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Button(
                                onClick = {
                                    if (isListening) {
                                        speechRecognizer?.stopListening()
                                        isListening = false
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            if (speechAvailable) startSpeech()
                                            else voiceStatus = "Speech recognizer unavailable on emulator; use manual phrase or sample chips below."
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                shape = CircleShape,
                                modifier = Modifier.size(84.dp).testTag("voice_mic_button"),
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = if (isListening) "Stop listening" else "Start voice entry",
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = voiceStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isListening) extra.accentCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "I spent 120 rupees on food at canteen",
                                    "Paid 45 for metro ticket via UPI",
                                    "Bought textbooks for 650 rupees",
                                ).forEach { sample ->
                                    AssistChip(
                                        onClick = {
                                            transcriptInput = sample
                                            onParseTranscript(sample)
                                        },
                                        label = { Text(sample) },
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Manual / Edit Transcript", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = transcriptInput,
                            onValueChange = { transcriptInput = it },
                            label = { Text("e.g., I spent 100 rupees on food") },
                            modifier = Modifier.fillMaxWidth().testTag("voice_transcript_input"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onParseTranscript(transcriptInput) },
                            enabled = transcriptInput.isNotBlank(),
                            modifier = Modifier.testTag("voice_parse_button"),
                        ) {
                            Text("Extract Expense Details")
                        }
                    }
                }

                if (draft != null) {
                    item {
                        ExpenseConfirmationCard(
                            title = "Confirm Voice Expense",
                            initial = draft,
                            showMerchant = false,
                            onCancel = onClearDraft,
                            onSave = { _, amt, cat, pay, desc, _, ess ->
                                onConfirmSave(amt, cat, pay, desc, ess)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptScannerScreen(
    draft: ParsedExpenseDraft?,
    rawOcrText: String,
    imageUri: Uri?,
    onScanResult: (Uri?, String) -> Unit,
    onClearDraft: () -> Unit,
    onConfirmSave: (
        merchant: String,
        amount: Double,
        category: ExpenseCategory,
        paymentMethod: PaymentMethod,
        dateLabel: String,
        essential: Boolean,
    ) -> Unit,
    onBackHome: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showCameraPreview by remember { mutableStateOf(false) }
    var isProcessingOcr by remember { mutableStateOf(false) }
    var ocrStatus by remember { mutableStateOf<String?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    fun runMlKitOcr(uri: Uri) {
        isProcessingOcr = true
        ocrStatus = "Running Google ML Kit OCR..."
        try {
            val image = InputImage.fromFilePath(context, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    isProcessingOcr = false
                    val text = visionText.text
                    ocrStatus = if (text.isBlank()) "No readable text found. Enter details below." else "OCR extracted details!"
                    onScanResult(uri, text)
                }
                .addOnFailureListener { e ->
                    isProcessingOcr = false
                    Log.e(TAG_OCR, "ML Kit OCR failed", e)
                    ocrStatus = "OCR failed: ${e.localizedMessage}. You can enter details manually."
                    onScanResult(uri, "")
                }
        } catch (e: Exception) {
            isProcessingOcr = false
            ocrStatus = "Unable to open image for OCR: ${e.localizedMessage}"
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showCameraPreview = false
            runMlKitOcr(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showCameraPreview = true
        } else {
            ocrStatus = "Camera permission denied. Use 'Upload Receipt Image' via Android Photo Picker instead."
        }
    }

    Scaffold(
        topBar = { TrackStackTopBar(title = "Receipt Scanner (ML Kit)", onBack = onBackHome) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Capture or Upload Receipt", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "On-device Google ML Kit OCR detects merchant, amount, and date automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) showCameraPreview = !showCameraPreview
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                modifier = Modifier.weight(1f).testTag("receipt_camera_button"),
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (showCameraPreview) "Hide Camera" else "Camera")
                            }

                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("receipt_gallery_button"),
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload")
                            }
                        }
                        if (ocrStatus != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(ocrStatus.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (showCameraPreview) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black),
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        val previewView = PreviewView(ctx)
                                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                        cameraProviderFuture.addListener({
                                            val cameraProvider = cameraProviderFuture.get()
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            val capture = ImageCapture.Builder().build()
                                            imageCapture = capture
                                            try {
                                                cameraProvider.unbindAll()
                                                cameraProvider.bindToLifecycle(
                                                    lifecycleOwner,
                                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                                    preview,
                                                    capture,
                                                )
                                            } catch (e: Exception) {
                                                Log.e(TAG_OCR, "Camera bind failed", e)
                                            }
                                        }, ContextCompat.getMainExecutor(ctx))
                                        previewView
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val capture = imageCapture ?: return@Button
                                    val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
                                    val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
                                    val output = ImageCapture.OutputFileOptions.Builder(file).build()
                                    capture.takePicture(
                                        output,
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageSavedCallback {
                                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    file,
                                                )
                                                showCameraPreview = false
                                                runMlKitOcr(uri)
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                ocrStatus = "Capture failed: ${exception.localizedMessage}"
                                            }
                                        },
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("capture_receipt_photo_button"),
                            ) {
                                Text("Capture & Scan Receipt")
                            }
                        }
                    }
                }

                if (isProcessingOcr) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }

                if (imageUri != null) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Receipt Preview", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            AsyncImage(
                                model = imageUri,
                                contentDescription = "Scanned receipt preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            if (rawOcrText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Extracted OCR Text:", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = rawOcrText.take(350),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (draft != null) {
                    item {
                        ExpenseConfirmationCard(
                            title = "Review Extracted Receipt",
                            initial = draft,
                            showMerchant = true,
                            onCancel = onClearDraft,
                            onSave = { merchant, amt, cat, pay, _, dateLabel, ess ->
                                onConfirmSave(merchant, amt, cat, pay, dateLabel, ess)
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseConfirmationCard(
    title: String,
    initial: ParsedExpenseDraft,
    showMerchant: Boolean,
    onCancel: () -> Unit,
    onSave: (
        merchant: String,
        amount: Double,
        category: ExpenseCategory,
        paymentMethod: PaymentMethod,
        description: String,
        dateLabel: String,
        essential: Boolean,
    ) -> Unit,
) {
    var merchant by remember(initial) { mutableStateOf(initial.merchant) }
    var amountText by remember(initial) { mutableStateOf(if (initial.amount > 0) initial.amount.toString() else "") }
    var category by remember(initial) { mutableStateOf(initial.category) }
    var paymentMethod by remember(initial) { mutableStateOf(initial.paymentMethod) }
    var description by remember(initial) { mutableStateOf(initial.description) }
    var dateLabel by remember(initial) { mutableStateOf(initial.dateLabel.ifBlank { currentDateKey() }) }
    var essential by remember(initial) { mutableStateOf(initial.essential) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = LocalTrackStackColors.current.positive)
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (showMerchant) {
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text("Merchant") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("confirm_amount_input"),
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (showMerchant) {
            OutlinedTextField(
                value = dateLabel,
                onValueChange = { dateLabel = it },
                label = { Text("Receipt Date") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))

        Text("Category", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ExpenseCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = {
                        category = cat
                        essential = cat.essentialDefault
                    },
                    label = { Text(cat.label) },
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Payment Method", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PaymentMethod.entries.forEach { pm ->
                FilterChip(
                    selected = paymentMethod == pm,
                    onClick = { paymentMethod = pm },
                    label = { Text(pm.label) },
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Mark as Essential Expense", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = essential, onCheckedChange = { essential = it })
        }

        if (errorMsg != null) {
            Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text("Clear")
            }
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        errorMsg = "Enter a valid ₹ amount"
                        return@Button
                    }
                    onSave(merchant, amt, category, paymentMethod, description, dateLabel, essential)
                },
                modifier = Modifier.weight(1f).testTag("confirm_save_expense_button"),
            ) {
                Text("Confirm & Save")
            }
        }
    }
}

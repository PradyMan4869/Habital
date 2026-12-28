package com.habital.app.ui.sync

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.habital.app.data.backup.BackupValidationResult
import com.habital.app.data.sync.FrameAssemblyState
import com.habital.app.data.sync.QrBitmapGenerator
import com.habital.app.data.sync.QrFrameAssembler
import com.habital.app.data.sync.QrSyncCodec
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

private enum class QrSyncTab(val label: String) {
    SEND("Send"),
    SCAN("Scan"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrSyncSheet(
    onDismiss: () -> Unit,
    onExportBackupJson: suspend () -> String,
    onValidateImportJson: (String) -> BackupValidationResult,
    onValidBackupScanned: (BackupValidationResult.Valid) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        QrSyncContent(
            onDismiss = onDismiss,
            onExportBackupJson = onExportBackupJson,
            onValidateImportJson = onValidateImportJson,
            onValidBackupScanned = onValidBackupScanned,
        )
    }
}

@Composable
internal fun QrSyncContent(
    onDismiss: () -> Unit,
    onExportBackupJson: suspend () -> String,
    onValidateImportJson: (String) -> BackupValidationResult,
    onValidBackupScanned: (BackupValidationResult.Valid) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(QrSyncTab.SEND) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = "Offline QR sync",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Move your backup between devices with no internet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(12.dp))

        TabRow(
            selectedTabIndex = selectedTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            QrSyncTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    text = { Text(tab.label) },
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            when (selectedTab) {
                QrSyncTab.SEND -> QrSendTab(onExportBackupJson = onExportBackupJson)
                QrSyncTab.SCAN -> QrScanTab(
                    onValidateImportJson = onValidateImportJson,
                    onValidBackupScanned = onValidBackupScanned,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    }
}

@Composable
private fun QrSendTab(
    onExportBackupJson: suspend () -> String,
) {
    var frames by remember { mutableStateOf<List<String>>(emptyList()) }
    var bitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var frameDelayMs by remember { mutableLongStateOf(450L) }
    var useDenseQr by remember { mutableStateOf(true) }

    LaunchedEffect(useDenseQr) {
        isLoading = true
        errorText = null
        runCatching {
            val rawJson = onExportBackupJson()
            val chunkSize = if (useDenseQr) {
                QrSyncCodec.DENSE_MAX_CHUNK_CHARS
            } else {
                QrSyncCodec.DEFAULT_MAX_CHUNK_CHARS
            }
            val bitmapSize = if (useDenseQr) 1080 else 720
            val encodedFrames = withContext(Dispatchers.Default) {
                QrSyncCodec.encodeToFrames(rawJson, maxChunkChars = chunkSize)
            }
            val generatedBitmaps = withContext(Dispatchers.Default) {
                encodedFrames.map { frame ->
                    QrBitmapGenerator.generate(content = frame, sizePx = bitmapSize, quietZoneModules = 2)
                }
            }
            encodedFrames to generatedBitmaps
        }.onSuccess { (encodedFrames, generatedBitmaps) ->
            frames = encodedFrames
            bitmaps = generatedBitmaps
            currentIndex = 0
            isLoading = false
        }.onFailure { err ->
            errorText = err.message ?: "Could not prepare QR codes."
            isLoading = false
        }
    }

    LaunchedEffect(isPlaying, frameDelayMs, frames.size) {
        if (isPlaying && frames.size > 1) {
            while (true) {
                delay(frameDelayMs)
                currentIndex = (currentIndex + 1) % frames.size
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Open Scan on the other device and point its camera here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = useDenseQr,
                onClick = { useDenseQr = true },
                label = { Text("Dense QR") },
            )
            FilterChip(
                selected = !useDenseQr,
                onClick = { useDenseQr = false },
                label = { Text("Standard") },
            )
        }

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .size(260.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            errorText != null -> {
                Surface(
                    color = HabitalThemeTokens.colors.bossContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = HabitalThemeTokens.colors.onBossContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
            bitmaps.isNotEmpty() -> {
                val safeIndex = currentIndex.coerceIn(0, bitmaps.lastIndex)
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                ) {
                    Image(
                        bitmap = bitmaps[safeIndex].asImageBitmap(),
                        contentDescription = "QR sync frame ${safeIndex + 1} of ${bitmaps.size}",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .size(if (useDenseQr) 304.dp else 264.dp)
                            .padding(10.dp),
                    )
                }

                Text(
                    text = if (bitmaps.size == 1 && useDenseQr) {
                        "Single dense QR"
                    } else if (bitmaps.size == 1) {
                        "Single QR"
                    } else {
                        "Frame ${safeIndex + 1} / ${bitmaps.size}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (bitmaps.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(onClick = { isPlaying = !isPlaying }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPlaying) "Pause" else "Play")
                        }
                        FilterChip(
                            selected = frameDelayMs == 700L,
                            onClick = { frameDelayMs = 700L },
                            label = { Text("Slow") },
                        )
                        FilterChip(
                            selected = frameDelayMs == 450L,
                            onClick = { frameDelayMs = 450L },
                            label = { Text("Normal") },
                        )
                        FilterChip(
                            selected = frameDelayMs == 280L,
                            onClick = { frameDelayMs = 280L },
                            label = { Text("Fast") },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QrScanTab(
    onValidateImportJson: (String) -> BackupValidationResult,
    onValidBackupScanned: (BackupValidationResult.Valid) -> Unit,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val assembler = remember { QrFrameAssembler() }
    var assemblyState by remember { mutableStateOf<FrameAssemblyState>(FrameAssemblyState.Waiting) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var handledComplete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!hasCameraPermission) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = "Camera permission needed",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "The camera stays offline and scans QR codes only. You can also use file backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    ) {
                        Text("Allow camera")
                    }
                }
            }
            return@Column
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black),
        ) {
            CameraQrPreview(
                modifier = Modifier.fillMaxSize(),
                onQrDecoded = { raw ->
                    if (handledComplete) return@CameraQrPreview
                    val next = assembler.addFrame(raw)
                    assemblyState = next
                    if (next is FrameAssemblyState.Complete) {
                        handledComplete = true
                        when (val validation = onValidateImportJson(next.rawJson)) {
                            is BackupValidationResult.Valid -> {
                                validationError = null
                                onValidBackupScanned(validation)
                            }
                            is BackupValidationResult.Invalid -> {
                                validationError = validation.reason
                            }
                        }
                    }
                },
            )
        }

        when (val s = assemblyState) {
            FrameAssemblyState.Waiting -> {
                Text(
                    text = "Point the camera at the sending screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is FrameAssemblyState.InProgress -> {
                val progress = if (s.totalCount > 0) {
                    s.receivedCount.toFloat() / s.totalCount.toFloat()
                } else {
                    0f
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${s.receivedCount} / ${s.totalCount} chunks received",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                    )
                }
            }
            is FrameAssemblyState.Complete -> {
                if (validationError == null) {
                    Text(
                        text = "Scan complete. Checking backup...",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            is FrameAssemblyState.Error -> {
                Surface(
                    color = HabitalThemeTokens.colors.bossContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = s.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = HabitalThemeTokens.colors.onBossContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        validationError?.let { msg ->
            Surface(
                color = HabitalThemeTokens.colors.bossContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = HabitalThemeTokens.colors.onBossContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        OutlinedButton(
            onClick = {
                assembler.reset()
                assemblyState = FrameAssemblyState.Waiting
                validationError = null
                handledComplete = false
            },
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reset scan")
        }
    }
}

@Composable
private fun CameraQrPreview(
    onQrDecoded: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val reader = remember {
        MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true,
                ),
            )
        }
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val scope = rememberCoroutineScope()

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var cameraProvider: ProcessCameraProvider? = null

        providerFuture.addListener(
            {
                runCatching {
                    val provider = providerFuture.get()
                    cameraProvider = provider
                    val preview = CameraPreview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { useCase ->
                            useCase.setAnalyzer(analysisExecutor) { imageProxy ->
                                val decoded = decodeQrFromImage(reader, imageProxy)
                                if (decoded != null) {
                                    scope.launch(Dispatchers.Main) {
                                        onQrDecoded(decoded)
                                    }
                                }
                            }
                        }

                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                }
            },
            mainExecutor,
        )

        onDispose {
            cameraProvider?.unbindAll()
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

private fun decodeQrFromImage(
    reader: MultiFormatReader,
    imageProxy: ImageProxy,
): String? {
    return try {
        val yPlane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = yPlane.buffer
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = yPlane.rowStride
        val pixelStride = yPlane.pixelStride

        val yData = ByteArray(width * height)
        if (pixelStride == 1 && rowStride == width) {
            buffer.get(yData, 0, yData.size)
        } else {
            val rowBuffer = ByteArray(rowStride)
            for (row in 0 until height) {
                buffer.position(row * rowStride)
                val remaining = minOf(rowStride, buffer.remaining())
                buffer.get(rowBuffer, 0, remaining)
                var outIdx = row * width
                for (col in 0 until width) {
                    yData[outIdx++] = rowBuffer[col * pixelStride]
                }
            }
        }

        val source = PlanarYUVLuminanceSource(
            yData,
            width,
            height,
            0,
            0,
            width,
            height,
            false,
        )
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap).text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
        imageProxy.close()
    }
}

@Preview(showBackground = true, name = "QR Sync Light")
@Composable
private fun QrSyncLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            QrSyncContent(
                onDismiss = {},
                onExportBackupJson = { """{"schemaVersion":1,"habits":[]}""" },
                onValidateImportJson = { BackupValidationResult.Invalid("Sample") },
                onValidBackupScanned = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

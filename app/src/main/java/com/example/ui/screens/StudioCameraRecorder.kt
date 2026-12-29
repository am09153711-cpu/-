package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashOff
import androidx.camera.core.TorchState
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import com.example.model.StudioDraft
import com.example.model.VideoTemplate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.LocalAppStrings
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBlack
import java.io.File
import kotlinx.coroutines.delay

private const val TAG = "StudioCamera"

@Composable
fun StudioCameraRecorder(
    selectedTemplate: VideoTemplate? = null,
    drafts: List<StudioDraft> = emptyList(),
    onResumeDraft: (StudioDraft) -> Unit = {},
    onDeleteDraft: (String) -> Unit = {},
    onSelectTemplate: (VideoTemplate) -> Unit = {},
    onClearTemplate: () -> Unit = {},
    onVideoReady: (String) -> Unit,
    onGoLive: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPermissions = result[Manifest.permission.CAMERA] == true &&
            result[Manifest.permission.RECORD_AUDIO] == true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onVideoReady(uri.toString())
        }
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var isTorchOn by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showDraftsSheet by remember { mutableStateOf(false) }

    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val previewView = remember(context) { PreviewView(context) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            elapsedSeconds = 0
            while (isRecording) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    LaunchedEffect(hasPermissions, lensFacing) {
        if (!hasPermissions) return@LaunchedEffect
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD))
                    .build()
                val capture = VideoCapture.withOutput(recorder)
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                cameraProvider.unbindAll()
                val cam = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                boundCamera = cam
                videoCapture = capture
                cameraError = null
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
                cameraError = strings.cameraUnavailableError
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                activeRecording?.stop()
            } catch (_: Exception) {
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        if (hasPermissions && cameraError == null) {
            AndroidView(
                factory = {
                    previewView.apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Permission or Emulator-without-camera fallback card
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CarbonSurface)
                    .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = NeonMagenta,
                    modifier = Modifier.size(52.dp)
                )
                Text(
                    text = cameraError ?: strings.recordOrPickTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (cameraError == null) {
                        strings.grantPermissionsSubtitle
                    } else {
                        strings.pickFromGalleryFallbackSubtitle
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (!hasPermissions) {
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("grant_camera_button")
                    ) {
                        Text(strings.enableCameraMicBtn)
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pick_video_fallback_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = NeonCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.pickVideo, color = Color.White)
                }
                OutlinedButton(
                    onClick = { showTemplatesSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("browse_templates_fallback_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = NeonMagenta
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.templatesTitle, color = Color.White)
                }
                if (drafts.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showDraftsSheet = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("open_drafts_fallback_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Drafts,
                            contentDescription = null,
                            tint = NeonCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.draftsTitle} (${drafts.size})", color = Color.White)
                    }
                }
            }
        }

        // Top controls bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.backDesc,
                    tint = Color.White
                )
            }

            if (isRecording) {
                Surface(
                    color = NeonMagenta,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    val mins = elapsedSeconds / 60
                    val secs = elapsedSeconds % 60
                    Text(
                        text = String.format("● %02d:%02d", mins, secs),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            } else {
                Button(
                    onClick = onGoLive,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("studio_go_live_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.liveBadge,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }

            if (hasPermissions && cameraError == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            val nextTorch = !isTorchOn
                            isTorchOn = nextTorch
                            boundCamera?.cameraControl?.enableTorch(nextTorch)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = if (isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = strings.flashDesc,
                            tint = if (isTorchOn) NeonCyan else Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            if (!isRecording) {
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = strings.switchCameraDesc,
                            tint = Color.White
                        )
                    }
                }
            }
        }

        if (selectedTemplate != null) {
            ActiveTemplateBanner(
                template = selectedTemplate,
                onClear = onClearTemplate,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 68.dp, start = 20.dp, end = 20.dp)
                    .testTag("active_template_banner")
            )
        }

        // Bottom camera dock
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                    .padding(10.dp)
                    .testTag("gallery_picker_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarbonSurfaceElevated)
                        .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = strings.pickVideo,
                        tint = NeonCyan
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(strings.galleryShort, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }

            if (hasPermissions && cameraError == null) {
                RecordShutterButton(
                    isRecording = isRecording,
                    onClick = {
                        val capture = videoCapture ?: return@RecordShutterButton
                        if (isRecording) {
                            activeRecording?.stop()
                            isRecording = false
                        } else {
                            startCameraRecording(
                                context = context,
                                videoCapture = capture,
                                recordingErrorMessage = strings.recordingError,
                                onStarted = { rec ->
                                    activeRecording = rec
                                    isRecording = true
                                },
                                onFinalized = { uriString ->
                                    isRecording = false
                                    onVideoReady(uriString)
                                },
                                onError = { msg ->
                                    isRecording = false
                                    cameraError = msg
                                }
                            )
                        }
                    }
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showTemplatesSheet = true }
                    .padding(10.dp)
                    .testTag("templates_dock_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarbonSurfaceElevated)
                        .border(
                            1.dp,
                            if (selectedTemplate != null) NeonCyan else NeonMagenta.copy(alpha = 0.6f),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = strings.templatesLabel,
                        tint = if (selectedTemplate != null) NeonCyan else NeonMagenta
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(strings.templatesLabel, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
        }

        if (showTemplatesSheet) {
            StudioTemplatesSheet(
                selectedTemplate = selectedTemplate,
                onSelectTemplate = onSelectTemplate,
                onDismiss = { showTemplatesSheet = false }
            )
        }

        if (showDraftsSheet) {
            StudioDraftsSheet(
                drafts = drafts,
                onResumeDraft = onResumeDraft,
                onDeleteDraft = onDeleteDraft,
                onDismiss = { showDraftsSheet = false }
            )
        }
    }
}

@Composable
private fun RecordShutterButton(
    isRecording: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(82.dp)
            .clip(CircleShape)
            .border(4.dp, if (isRecording) NeonCyan else Color.White, CircleShape)
            .padding(7.dp)
            .clip(CircleShape)
            .background(if (isRecording) CarbonSurface else NeonMagenta)
            .clickable(onClick = onClick)
            .testTag("camera_record_button"),
        contentAlignment = Alignment.Center
    ) {
        if (isRecording) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = LocalAppStrings.current.stopRecordingDesc,
                tint = NeonMagenta,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

@SuppressLint("MissingPermission")
private fun startCameraRecording(
    context: android.content.Context,
    videoCapture: VideoCapture<Recorder>,
    recordingErrorMessage: String,
    onStarted: (Recording) -> Unit,
    onFinalized: (String) -> Unit,
    onError: (String) -> Unit
) {
    val recDir = File(context.filesDir, "recordings").apply { mkdirs() }
    val outFile = File(recDir, "nabd_rec_${System.currentTimeMillis()}.mp4")
    val outputOptions = FileOutputOptions.Builder(outFile).build()

    val recording = videoCapture.output
        .prepareRecording(context, outputOptions)
        .withAudioEnabled()
        .start(ContextCompat.getMainExecutor(context)) { event ->
            if (event is VideoRecordEvent.Finalize) {
                if (event.hasError()) {
                    Log.e(TAG, "Video recording error code=${event.error}")
                    onError(recordingErrorMessage)
                } else {
                    onFinalized(android.net.Uri.fromFile(outFile).toString())
                }
            }
        }
    onStarted(recording)
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UserProfile
import com.example.ui.viewmodel.StudioViewModel

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    userProfile: UserProfile?,
    onClose: () -> Unit,
    onGoLive: () -> Unit = {},
    onPublishedSuccess: () -> Unit
) {
    val context = LocalContext.current
    val editConfig by viewModel.editConfig.collectAsStateWithLifecycle()
    val caption by viewModel.caption.collectAsStateWithLifecycle()
    val hashtagsInput by viewModel.hashtagsInput.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val visibility by viewModel.visibility.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val publishState by viewModel.publishState.collectAsStateWithLifecycle()
    val selectedTemplate by viewModel.selectedTemplate.collectAsStateWithLifecycle()
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val draftMessage by viewModel.draftMessage.collectAsStateWithLifecycle()

    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.loadDrafts(context)
    }

    androidx.compose.runtime.LaunchedEffect(draftMessage) {
        val msg = draftMessage
        if (msg != null) {
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            viewModel.clearDraftMessage()
        }
    }

    if (editConfig.sourceUri.isBlank()) {
        BackHandler { onClose() }
        StudioCameraRecorder(
            selectedTemplate = selectedTemplate,
            drafts = drafts,
            onResumeDraft = { viewModel.resumeDraft(context, it) },
            onDeleteDraft = { viewModel.deleteDraft(context, it) },
            onSelectTemplate = { viewModel.selectTemplate(it) },
            onClearTemplate = { viewModel.clearSelectedTemplate() },
            onVideoReady = { uriString ->
                viewModel.loadSourceVideo(context, uriString)
            },
            onGoLive = onGoLive,
            onClose = onClose
        )
    } else {
        BackHandler { viewModel.clearSourceVideo() }
        StudioEditorWorkspace(
            viewModel = viewModel,
            config = editConfig,
            selectedTemplate = selectedTemplate,
            caption = caption,
            hashtagsInput = hashtagsInput,
            selectedCategory = selectedCategory,
            visibility = visibility,
            exportState = exportState,
            aiState = aiState,
            publishState = publishState,
            userProfile = userProfile,
            onBack = { viewModel.clearSourceVideo() },
            onSaveDraft = { viewModel.saveCurrentDraft(context) },
            onPublishedSuccess = {
                viewModel.clearSourceVideo()
                onPublishedSuccess()
            }
        )
    }
}

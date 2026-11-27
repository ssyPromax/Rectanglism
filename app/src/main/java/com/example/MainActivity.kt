package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.editor.EditorScreen
import com.example.ui.hub.DraftsHubScreen
import com.example.ui.theme.RectanglismTheme
import com.example.viewmodel.RectanglismViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: RectanglismViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            RectanglismTheme {
                val drafts by viewModel.drafts.collectAsStateWithLifecycle()
                val editorState by viewModel.editorState.collectAsStateWithLifecycle()

                Crossfade(
                    targetState = editorState.document != null,
                    animationSpec = tween(durationMillis = 220),
                    label = "root_screen_crossfade"
                ) { inEditor ->
                    if (inEditor) {
                        EditorScreen(
                            state = editorState,
                            viewModel = viewModel,
                            onNavigateBack = { viewModel.closeEditor() }
                        )
                    } else {
                        DraftsHubScreen(
                            drafts = drafts,
                            onCreateNewDraft = { title, w, h, bg, transparent ->
                                viewModel.createNewDraft(title, w, h, bg, transparent)
                            },
                            onOpenDraft = { viewModel.openDraft(it) },
                            onRenameDraft = { id, newTitle -> viewModel.renameDraftInHub(id, newTitle) },
                            onDuplicateDraft = { viewModel.duplicateDraftInHub(it) },
                            onDeleteDraft = { viewModel.deleteDraftInHub(it) }
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.saveOnLifecycleStop()
    }
}

package com.example.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.model.ScheduleSettings
import com.example.core.model.Task
import com.example.core.model.TaskStatus
import com.example.core.scheduling.IstTime
import com.example.core.scheduling.NaturalLanguageTaskParser
import com.example.core.scheduling.ParsedCommand
import com.example.data.cloud.FirestoreSettingsRepository
import com.example.data.cloud.FirestoreTaskRepository
import com.example.ui.theme.OffHoursAppTheme
import com.example.ui.theme.OffHoursTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private val DURATION_CHIPS = listOf(15, 20, 30, 45, 60, 90, 120)

class VoiceActionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sharedText = intent?.getStringExtra("task_text")
            ?: intent?.getStringExtra(Intent.EXTRA_TEXT)
            ?: ""

        setContent {
            OffHoursAppTheme {
                VoiceOverlayContent(
                    initialText = sharedText,
                    onClose = { finish() }
                )
            }
        }
    }
}

@Composable
private fun VoiceOverlayContent(
    initialText: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = OffHoursTheme.colors
    val user = Firebase.auth.currentUser

    var settings by remember { mutableStateOf(ScheduleSettings()) }
    var textInput by remember { mutableStateOf(initialText) }
    var isListening by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var selectedDuration by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(user?.uid) {
        if (user != null) {
            settings = FirestoreSettingsRepository(context).getSettingsOnce()
        }
    }

    val parsed = remember(textInput, settings) {
        if (textInput.isBlank()) null
        else NaturalLanguageTaskParser.parse(textInput, System.currentTimeMillis(), settings)
    }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) { isListening = false }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    textInput = spoken
                    selectedDuration = null
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!p.isNullOrBlank()) textInput = p
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { recognizer?.destroy() }
    }

    fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        try {
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            isListening = false
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, extras.hairline, RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Voice Quick Add",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            if (user == null) {
                Text(
                    text = "Sign in to OffHours first to save tasks to your cloud schedule.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) {
                    Text("Close")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (recognizer != null) {
                        IconButton(
                            onClick = {
                                if (isListening) {
                                    recognizer.stopListening()
                                    isListening = false
                                } else {
                                    val ok = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (ok) startListening() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isListening) extras.priorityHigh.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.primary
                                )
                                .testTag("voice_overlay_mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Listen",
                                tint = if (isListening) extras.priorityHigh else MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it; selectedDuration = null; statusMessage = null },
                        placeholder = { Text(if (isListening) "Listening…" else "Say or type a task…") },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (parsed is ParsedCommand.AddTask) {
                    val effectiveDuration = selectedDuration ?: parsed.durationMinutes
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, extras.hairline, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Is this the task?",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = parsed.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = listOfNotNull(
                                parsed.type.label,
                                effectiveDuration?.let { IstTime.formatDuration(it) },
                                parsed.preferredTime?.let { IstTime.formatHHmmTo12h(it) },
                                if (parsed.lockTime) "Pinned" else null
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (parsed.needsDurationPrompt) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "How long will this take?",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DURATION_CHIPS.forEach { mins ->
                                    val active = selectedDuration == mins
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (active) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            .clickable { selectedDuration = mins }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = IstTime.formatDuration(mins),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val canAdd = !isSaving && effectiveDuration != null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f), shape = RoundedCornerShape(50)) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val dur = effectiveDuration ?: return@Button
                                isSaving = true
                                scope.launch {
                                    val taskRepo = FirestoreTaskRepository(context)
                                    val existing = taskRepo.fetchAllTasksOnce().getOrNull().orEmpty()
                                    val date = IstTime.parseDateIso(parsed.dateIso) ?: IstTime.dateOf(System.currentTimeMillis())
                                    val prefMin = IstTime.parseHHmmToMinutes(parsed.preferredTime)
                                    val start = if (parsed.lockTime && prefMin != null) IstTime.atMillis(date, prefMin) else null
                                    val end = start?.let { it + dur * IstTime.MINUTE_MS }
                                    val task = Task(
                                        userId = user.uid,
                                        title = parsed.title,
                                        durationMinutes = dur,
                                        priority = parsed.priority,
                                        preferredTime = parsed.preferredTime,
                                        type = parsed.type,
                                        originalDate = parsed.dateIso,
                                        locked = parsed.lockTime && start != null,
                                        scheduledStart = start,
                                        scheduledEnd = end,
                                        status = if (start != null) TaskStatus.SCHEDULED else TaskStatus.PENDING
                                    )
                                    val res = taskRepo.addTask(task, settings, existing)
                                    isSaving = false
                                    if (res.isSuccess) onClose()
                                    else statusMessage = "Could not save task. Please try again."
                                }
                            },
                            enabled = canAdd,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_overlay_add_button"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Text("Add")
                            }
                        }
                    }
                } else if (parsed != null) {
                    Text(
                        text = "Detected command: ${parsed::class.simpleName}. Open the Assistant tab for full command confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (statusMessage != null) {
                    Text(statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = extras.priorityHigh)
                }
            }
        }
    }
}

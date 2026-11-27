package com.example.unsolvedvault.ui

import android.Manifest
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.unsolvedvault.data.QuestionEntity
import com.example.unsolvedvault.media.AudioHandler
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VaultApp(viewModel: QuestionViewModel) {
    val context = LocalContext.current
    val audioHandler = remember { AudioHandler(context) }
    DisposableEffect(Unit) { onDispose { audioHandler.stopPlaying() } }

    var activeTab by remember { mutableIntStateOf(0) }
    var selectedQuestion by remember { mutableStateOf<QuestionEntity?>(null) }

    val filteredQuestions by viewModel.filteredQuestions.collectAsState()
    val dueQuestions by viewModel.dueQuestions.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedSubject by viewModel.selectedSubject.collectAsState()
    val selectedStatus by viewModel.selectedStatus.collectAsState()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportBackup(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importBackup(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Unsolved Vault", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { exportLauncher.launch("unsolved_vault_backup.json") }) {
                        Icon(Icons.Default.Upload, contentDescription = "Export Backup")
                    }
                    IconButton(onClick = { importLauncher.launch(arrayOf("application/json")) }) {
                        Icon(Icons.Default.Download, contentDescription = "Import Backup")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0; selectedQuestion = null },
                    icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                    label = { Text("Vault (${filteredQuestions.size})") }
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1; selectedQuestion = null },
                    icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                    label = { Text("Revise (${dueQuestions.size})") }
                )
                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2; selectedQuestion = null },
                    icon = { Icon(Icons.Default.AddCircle, contentDescription = null) },
                    label = { Text("Quick Add") }
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWideScreen = maxWidth >= 600.dp

            when (activeTab) {
                2 -> AddQuestionForm(
                    audioHandler = audioHandler,
                    onSaved = { q ->
                        viewModel.saveQuestion(q)
                        activeTab = 0
                    }
                )
                else -> {
                    val listToShow = if (activeTab == 0) filteredQuestions else dueQuestions

                    if (isWideScreen) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                if (activeTab == 0) {
                                    FilterBar(searchQuery, viewModel::setSearchQuery, selectedSubject, viewModel::setSubjectFilter, selectedStatus, viewModel::setStatusFilter)
                                }
                                QuestionList(
                                    questions = listToShow,
                                    onSelect = { selectedQuestion = it }
                                )
                            }
                            VerticalDivider()
                            Box(modifier = Modifier.weight(1.2f).fillMaxHeight().padding(16.dp)) {
                                selectedQuestion?.let { q ->
                                    QuestionDetailPane(
                                        question = q,
                                        audioHandler = audioHandler,
                                        onReviewResult = { solved ->
                                            viewModel.advanceSpacedRepetition(q, solved)
                                            selectedQuestion = null
                                        },
                                        onDelete = {
                                            viewModel.deleteQuestion(q)
                                            selectedQuestion = null
                                        }
                                    )
                                } ?: Text(
                                    "Select a question to inspect notes, formulas, or voice memos.",
                                    modifier = Modifier.align(Alignment.Center),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    } else {
                        if (selectedQuestion != null) {
                            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                TextButton(onClick = { selectedQuestion = null }) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Back to List")
                                }
                                QuestionDetailPane(
                                    question = selectedQuestion!!,
                                    audioHandler = audioHandler,
                                    onReviewResult = { solved ->
                                        viewModel.advanceSpacedRepetition(selectedQuestion!!, solved)
                                        selectedQuestion = null
                                    },
                                    onDelete = {
                                        viewModel.deleteQuestion(selectedQuestion!!)
                                        selectedQuestion = null
                                    }
                                )
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (activeTab == 0) {
                                    FilterBar(searchQuery, viewModel::setSearchQuery, selectedSubject, viewModel::setSubjectFilter, selectedStatus, viewModel::setStatusFilter)
                                }
                                QuestionList(
                                    questions = listToShow,
                                    onSelect = { selectedQuestion = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    subject: String,
    onSubjectChange: (String) -> Unit,
    status: String,
    onStatusChange: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search question, chapter, or custom tag...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Physics", "Chemistry", "Maths", "Other").forEach { sub ->
                FilterChip(
                    selected = subject == sub,
                    onClick = { onSubjectChange(sub) },
                    label = { Text(sub) }
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Unsolved", "Reviewing", "Solved").forEach { st ->
                FilterChip(
                    selected = status == st,
                    onClick = { onStatusChange(st) },
                    label = { Text(st) }
                )
            }
        }
    }
}

@Composable
fun QuestionList(questions: List<QuestionEntity>, onSelect: (QuestionEntity) -> Unit) {
    if (questions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("No questions here yet. Tap 'Quick Add' below to log one!")
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(questions, key = { it.id }) { q ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(q) }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(q.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        AssistChip(onClick = {}, label = { Text(q.status) })
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${q.subject} • ${q.chapter.ifBlank { "General" }} • ${q.difficulty}", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SuggestionChip(onClick = {}, label = { Text("Stuck: ${q.stuckReason}") })
                        if (q.audioPath != null) Icon(Icons.Default.Mic, contentDescription = "Has Voice Note", modifier = Modifier.size(18.dp))
                        if (q.imagePath != null) Icon(Icons.Default.Image, contentDescription = "Has Photo", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun QuestionDetailPane(
    question: QuestionEntity,
    audioHandler: AudioHandler,
    onReviewResult: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(question.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Subject: ${question.subject} | Chapter: ${question.chapter} | Source: ${question.source}")
        Text("Why I Got Stuck: ${question.stuckReason} | Difficulty: ${question.difficulty}", fontWeight = FontWeight.Medium)

        if (question.customTags.isNotBlank()) {
            Text("Tags: ${question.customTags}", style = MaterialTheme.typography.bodySmall)
        }

        HorizontalDivider()
        Text(question.questionText, style = MaterialTheme.typography.bodyLarge)

        if (question.mathFormula.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = question.mathFormula,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        question.imagePath?.let { path ->
            val bitmap = remember(path) { BitmapFactory.decodeFile(path) }
            bitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = "Question Image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }

        question.audioPath?.let { path ->
            Button(
                onClick = {
                    if (isPlaying) {
                        audioHandler.stopPlaying()
                        isPlaying = false
                    } else {
                        isPlaying = true
                        audioHandler.playAudio(path) { isPlaying = false }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isPlaying) "Stop Voice Note" else "Play Voice Explanation")
            }
        }

        if (question.notes.isNotBlank()) {
            Text("My Hint / Notes:", fontWeight = FontWeight.Bold)
            Text(question.notes)
        }

        HorizontalDivider()
        Text("Revision Action (Stage ${question.reviewStage}):", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { onReviewResult(true) }, modifier = Modifier.weight(1f)) {
                Text("Solved It!")
            }
            OutlinedButton(onClick = { onReviewResult(false) }, modifier = Modifier.weight(1f)) {
                Text("Still Stuck (1d)")
            }
        }

        TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
            Icon(Icons.Default.Delete, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("Delete Question")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddQuestionForm(audioHandler: AudioHandler, onSaved: (QuestionEntity) -> Unit) {
    val context = LocalContext.current

    var title by remember { mutableStateOf("") }
    var questionText by remember { mutableStateOf("") }
    var mathFormula by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Physics") }
    var customSubject by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("Medium") }
    var stuckReason by remember { mutableStateOf("Concept Gap") }
    var customStuckReason by remember { mutableStateOf("") }
    var customTags by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var imagePath by remember { mutableStateOf<String?>(null) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var tempCameraFile by remember { mutableStateOf<File?>(null) }

    var isRecording by remember { mutableStateOf(false) }
    var audioPath by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            audioHandler.startRecording()
            isRecording = true
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val dir = File(context.filesDir, "question_images").apply { mkdirs() }
            val dest = File(dir, "img_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(it)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            imagePath = dest.absolutePath
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            imagePath = tempCameraFile?.absolutePath
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Log Unsolved Question", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val dir = File(context.filesDir, "question_images").apply { mkdirs() }
                    val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
                    tempCameraFile = file
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    tempCameraUri = uri
                    cameraLauncher.launch(uri)
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Snap")
            }

            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Image, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Gallery")
            }

            Button(
                onClick = {
                    if (isRecording) {
                        audioPath = audioHandler.stopRecording()
                        isRecording = false
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.weight(1f)
   

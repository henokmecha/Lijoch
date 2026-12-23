package com.children.biblestories.am.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.children.biblestories.am.R
import kotlinx.coroutines.delay
import org.json.JSONObject

data class StorySectionData(val heading: String, val body: String, val bullets: List<String>)
data class MoralData(val title: String, val text: String)
data class StoryData(
    val id: Int,
    val numberLabel: String,
    val reference: String,
    val title: String,
    val subtitle: String,
    val sections: List<StorySectionData>,
    val playPrompt: String,
    val morals: List<MoralData>,
    val illustrationKey: String?
)
data class LessonData(val id: Int, val title: String, val reference: String, val lesson: String)
data class QuizData(val id: Int, val question: String, val options: List<Pair<String, String>>, val correctIndex: Int)

data class BookBundle(
    val title: String,
    val subtitle: String,
    val ageNote: String,
    val stories: List<StoryData>,
    val lessons: List<LessonData>,
    val prayerTitle: String,
    val prayerText: String,
    val quiz: List<QuizData>
)

private enum class AppTab { STORIES, LESSONS, QUIZ, COLOR }

private data class DrawStroke(val path: Path, val color: Color, val width: Float)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorybookRoot() {
    val context = LocalContext.current
    val book = remember { loadBookBundle(context) }
    val prefs = remember { context.getSharedPreferences("bible_stories_prefs", Context.MODE_PRIVATE) }

    var showSplash by remember { mutableStateOf(true) }
    var currentTab by remember { mutableStateOf(AppTab.STORIES) }
    var activeStory by remember { mutableStateOf<StoryData?>(null) }
    var completedIds by remember {
        val saved = prefs.getStringSet("completed_stories", emptySet()) ?: emptySet()
        mutableStateOf(saved.mapNotNull { it.toIntOrNull() }.toSet())
    }

    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(1200)
            showSplash = false
        }
    }

    if (showSplash) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0xFF1E6B47)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.cover_story),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(160.dp).clip(RoundedCornerShape(24.dp))
                )
                Spacer(Modifier.height(20.dp))
                Text("የመጽሐፍ ቅዱስ ታሪኮች", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(book.ageNote, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }
        return
    }

    Scaffold(
        containerColor = Color(0xFFFFF8EC),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeStory?.numberLabel ?: "የመጽሐፍ ቅዱስ ታሪኮች",
                        maxLines = 1,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    if (activeStory != null) {
                        IconButton(onClick = { activeStory = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        bottomBar = {
            if (activeStory == null) {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(
                        selected = currentTab == AppTab.STORIES,
                        onClick = { currentTab = AppTab.STORIES },
                        icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                        label = { Text("ታሪኮች") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AppTab.LESSONS,
                        onClick = { currentTab = AppTab.LESSONS },
                        icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                        label = { Text("ትምህርቶች") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AppTab.QUIZ,
                        onClick = { currentTab = AppTab.QUIZ },
                        icon = { Icon(Icons.Default.Quiz, contentDescription = null) },
                        label = { Text("ጥያቄዎች") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AppTab.COLOR,
                        onClick = { currentTab = AppTab.COLOR },
                        icon = { Icon(Icons.Default.Palette, contentDescription = null) },
                        label = { Text("ቀለም") }
                    )
                }
            }
        }
    ) { padding ->
        val story = activeStory
        if (story != null) {
            StoryReaderView(
                story = story,
                modifier = Modifier.padding(padding),
                isDone = completedIds.contains(story.id),
                onToggleDone = {
                    val next = if (completedIds.contains(story.id)) completedIds - story.id else completedIds + story.id
                    completedIds = next
                    prefs.edit().putStringSet("completed_stories", next.map { it.toString() }.toSet()).apply()
                },
                onNextStory = {
                    val nextStory = book.stories.firstOrNull { it.id == story.id + 1 }
                    activeStory = nextStory
                }
            )
        } else {
            when (currentTab) {
                AppTab.STORIES -> StoryListView(book, completedIds, Modifier.padding(padding)) { activeStory = it }
                AppTab.LESSONS -> LessonsView(book, Modifier.padding(padding))
                AppTab.QUIZ -> QuizView(book.quiz, Modifier.padding(padding))
                AppTab.COLOR -> ColoringCanvasView(Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun StoryListView(
    book: BookBundle,
    completedIds: Set<Int>,
    modifier: Modifier,
    onSelect: (StoryData) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.cover_story),
                        contentDescription = book.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(175.dp)
                    )
                    Column(Modifier.padding(16.dp)) {
                        Text(book.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF14532D))
                        Spacer(Modifier.height(4.dp))
                        Text("${completedIds.size}/${book.stories.size} ታሪኮች ተነበዋል · ${book.ageNote}", fontSize = 12.sp, color = Color(0xFF64748B))
                    }
                }
            }
        }
        items(book.stories) { story ->
            val done = completedIds.contains(story.id)
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSelect(story) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (done) Color(0xFF1E6B47) else Color(0xFFEFF6F2)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                        } else {
                            Text("${story.id}", fontWeight = FontWeight.Bold, color = Color(0xFF1E6B47))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(story.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color(0xFF0F172A))
                        Text(story.reference, fontSize = 12.sp, color = Color(0xFF64748B))
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFF94A3B8))
                }
            }
        }
    }
}

@Composable
private fun StoryReaderView(
    story: StoryData,
    modifier: Modifier,
    isDone: Boolean,
    onToggleDone: () -> Unit,
    onNextStory: () -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(story.reference, fontSize = 13.sp, color = Color(0xFFB45309), fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(story.title, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
            Text(story.subtitle, fontSize = 14.sp, color = Color(0xFF475569))
        }
        if (story.illustrationKey != null) {
            item {
                val resId = if (story.illustrationKey == "noah_ark") R.drawable.noah_ark else R.drawable.cover_story
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = story.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp))
                )
            }
        }
        items(story.sections) { sec ->
            Column {
                Text(sec.heading, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E6B47))
                Spacer(Modifier.height(4.dp))
                Text(sec.body, fontSize = 15.sp, lineHeight = 24.sp, color = Color(0xFF1E293B))
                sec.bullets.forEach { bullet ->
                    Spacer(Modifier.height(4.dp))
                    Text("• $bullet", fontSize = 14.sp, lineHeight = 22.sp, color = Color(0xFF334155))
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFEF3C7), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Column {
                    Text("አብረን እንጫወት", fontWeight = FontWeight.Bold, color = Color(0xFF92400E), fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(story.playPrompt, color = Color(0xFF78350F), fontSize = 14.sp, lineHeight = 21.sp)
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFECFDF5), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ለልጅዎ የሚሆን አጭር መልእክት", fontWeight = FontWeight.Bold, color = Color(0xFF065F46), fontSize = 14.sp)
                    story.morals.forEach { m ->
                        Text("${m.title} ${m.text}", color = Color(0xFF064E3B), fontSize = 13.sp, lineHeight = 20.sp)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onToggleDone, modifier = Modifier.weight(1f)) {
                    Text(if (isDone) "ተነቧል ✓" else "አንብቤ ጨርሻለሁ")
                }
                if (story.id < 10) {
                    Button(onClick = onNextStory, modifier = Modifier.weight(1f)) {
                        Text("ቀጣይ ታሪክ")
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonsView(book: BookBundle, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("ወርቃማ ትምህርቶች", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF14532D))
        }
        items(book.lessons) { item ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text("${item.id}. ${item.title} (${item.reference})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1E6B47))
                    Spacer(Modifier.height(4.dp))
                    Text(item.lesson, fontSize = 14.sp, lineHeight = 21.sp, color = Color(0xFF334155))
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFEF3C7), RoundedCornerShape(14.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Text(book.prayerTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF92400E))
                    Spacer(Modifier.height(8.dp))
                    Text(book.prayerText, fontSize = 15.sp, lineHeight = 24.sp, color = Color(0xFF78350F))
                }
            }
        }
    }
}

@Composable
private fun QuizView(questions: List<QuizData>, modifier: Modifier) {
    var index by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }

    if (index >= questions.size) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("ጎበዝ! ጨዋታው ተጠናቀቀ!", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E6B47))
            Spacer(Modifier.height(8.dp))
            Text("ውጤት፦ $score / ${questions.size}", fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(20.dp))
            Button(onClick = { index = 0; score = 0; selected = null }) {
                Text("እንደገና ተጫወት")
            }
        }
        return
    }

    val q = questions[index]
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("ጥያቄ ${index + 1} ከ ${questions.size}", fontSize = 13.sp, color = Color(0xFF64748B))
        LinearProgressIndicator(progress = { (index + 1).toFloat() / questions.size }, modifier = Modifier.fillMaxWidth())
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
            Text(q.question, modifier = Modifier.padding(16.dp), fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
        }
        q.options.forEachIndexed { optIdx, pair ->
            val isChosen = selected == optIdx
            val isRight = optIdx == q.correctIndex
            val bg = when {
                selected == null -> Color.White
                isRight -> Color(0xFFDCFCE7)
                isChosen -> Color(0xFFFEE2E2)
                else -> Color.White
            }
            Card(
                modifier = Modifier.fillMaxWidth().clickable(enabled = selected == null) {
                    selected = optIdx
                    if (optIdx == q.correctIndex) score++
                },
                colors = CardDefaults.cardColors(containerColor = bg),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("${pair.first}) ${pair.second}", modifier = Modifier.padding(16.dp), fontSize = 15.sp)
            }
        }
        if (selected != null) {
            Button(
                onClick = { index++; selected = null },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (index + 1 < questions.size) "ቀጣይ ጥያቄ" else "ውጤት እይ")
            }
        }
    }
}

@Composable
private fun ColoringCanvasView(modifier: Modifier) {
    val palette = listOf(Color(0xFFDC2626), Color(0xFFEA580C), Color(0xFFEAB308), Color(0xFF16A34A), Color(0xFF0284C7), Color(0xFF7C3AED), Color(0xFF78350F))
    var activeColor by remember { mutableStateOf(palette[3]) }
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var currentPath by remember { mutableStateOf<Path?>(null) }

    Column(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("የልጆች የቀለም መቀቢያ ገጽ!", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF14532D))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.coloring_page),
                contentDescription = "Coloring page",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeColor) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val p = Path().apply { moveTo(offset.x, offset.y) }
                                currentPath = p
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentPath?.lineTo(change.position.x, change.position.y)
                            },
                            onDragEnd = {
                                currentPath?.let { strokes.add(DrawStroke(it, activeColor.copy(alpha = 0.65f), 26f)) }
                                currentPath = null
                            }
                        )
                    }
            ) {
                strokes.forEach { s ->
                    drawPath(s.path, s.color, style = Stroke(width = s.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                currentPath?.let { p ->
                    drawPath(p, activeColor.copy(alpha = 0.65f), style = Stroke(width = 26f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                palette.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(if (color == activeColor) 3.dp else 0.dp, Color.Black, CircleShape)
                            .clickable { activeColor = color }
                    )
                }
            }
            TextButton(onClick = { strokes.clear() }) { Text("አጽዳ") }
        }
    }
}

private fun loadBookBundle(context: Context): BookBundle {
    val raw = context.assets.open("book_data.json").bufferedReader().use { it.readText() }
    val root = JSONObject(raw)
    val meta = root.getJSONObject("meta")

    val storiesArr = root.getJSONArray("stories")
    val stories = buildList {
        for (i in 0 until storiesArr.length()) {
            val s = storiesArr.getJSONObject(i)
            val secArr = s.getJSONArray("sections")
            val sections = buildList {
                for (j in 0 until secArr.length()) {
                    val sec = secArr.getJSONObject(j)
                    val bullets = buildList {
                        val bArr = sec.optJSONArray("bullets")
                        if (bArr != null) {
                            for (k in 0 until bArr.length()) add(bArr.getString(k))
                        }
                    }
                    add(StorySectionData(sec.getString("heading"), sec.getString("body"), bullets))
                }
            }
            val morArr = s.getJSONArray("morals")
            val morals = buildList {
                for (j in 0 until morArr.length()) {
                    val m = morArr.getJSONObject(j)
                    add(MoralData(m.getString("title"), m.getString("text")))
                }
            }
            add(
                StoryData(
                    id = s.getInt("id"),
                    numberLabel = s.getString("numberLabel"),
                    reference = s.getString("reference"),
                    title = s.getString("title"),
                    subtitle = s.getString("subtitle"),
                    sections = sections,
                    playPrompt = s.getString("playPrompt"),
                    morals = morals,
                    illustrationKey = if (s.isNull("hasIllustration")) null else s.getString("hasIllustration")
                )
            )
        }
    }

    val lessonsArr = root.getJSONArray("goldenLessons")
    val lessons = buildList {
        for (i in 0 until lessonsArr.length()) {
            val l = lessonsArr.getJSONObject(i)
            add(LessonData(l.getInt("id"), l.getString("title"), l.getString("reference"), l.getString("lesson")))
        }
    }

    val quizArr = root.getJSONArray("quiz")
    val quiz = buildList {
        for (i in 0 until quizArr.length()) {
            val q = quizArr.getJSONObject(i)
            val oArr = q.getJSONArray("options")
            val options = buildList {
                for (j in 0 until oArr.length()) {
                    val o = oArr.getJSONObject(j)
                    add(o.getString("label") to o.getString("text"))
                }
            }
            add(QuizData(q.getInt("id"), q.getString("question"), options, q.getInt("correctIndex")))
        }
    }

    val prayer = root.getJSONObject("bedtimePrayer")
    return BookBundle(
        title = meta.getString("title"),
        subtitle = meta.getString("subtitle"),
        ageNote = meta.getString("ageNote"),
        stories = stories,
        lessons = lessons,
        prayerTitle = prayer.getString("title"),
        prayerText = prayer.getString("text"),
        quiz = quiz
    )
}

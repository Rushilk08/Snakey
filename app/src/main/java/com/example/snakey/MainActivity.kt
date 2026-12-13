package com.example.snakey

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlin.math.abs

// iOS-inspired Color Palette
private val AppleDarkBackground = Color(0xFF0C0E14)
private val AppleCardBackground = Color(0xCC181C26)
private val AppleCardBorder = Color(0x2BFFFFFF)
private val AppleSystemGreen = Color(0xFF34C759)
private val AppleSystemMint = Color(0xFF30D158)
private val AppleSystemRed = Color(0xFFFF3B30)
private val AppleSystemBlue = Color(0xFF0A84FF)
private val AppleTextPrimary = Color(0xFFF2F2F7)
private val AppleTextSecondary = Color(0xFF8E8E93)
private val AppleControlBg = Color(0xFF222734)

enum class Difficulty(val startingDelay: Long, val label: String) {
    EASY(400L, "Easy"),
    MEDIUM(300L, "Medium"),
    HARD(200L, "Hard")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SnakeGameScreen()
        }
    }
}

@Composable
fun SnakeGameScreen() {

    // Preserves engine state across configuration changes (screen rotation / process death)
    val engine = rememberSaveable(saver = SnakeGameEngine.Saver) { SnakeGameEngine() }

    val context = LocalContext.current
    val soundPlayer = remember {
        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 70)
        } catch (_: Exception) {
            null
        }
    }

    DisposableEffect(soundPlayer) {
        onDispose {
            soundPlayer?.release()
        }
    }

    // SharedPreferences for score and sound settings
    val preferences = remember {
        context.getSharedPreferences("SnakeGame", Context.MODE_PRIVATE)
    }

    var highScore by remember {
        mutableIntStateOf(preferences.getInt("high_score", 0))
    }

    var isSoundEnabled by rememberSaveable {
        mutableStateOf(preferences.getBoolean("sound_enabled", true))
    }

    fun playSound(tone: Int, durationMs: Int) {
        if (isSoundEnabled) {
            try {
                soundPlayer?.startTone(tone, durationMs)
            } catch (_: Exception) {}
        }
    }

    fun toggleSound() {
        val nextState = !isSoundEnabled
        isSoundEnabled = nextState
        preferences.edit().putBoolean("sound_enabled", nextState).apply()
    }

    var gameState by remember {
        mutableStateOf(engine.state)
    }

    var isPlaying by rememberSaveable { mutableStateOf(false) }
    var hasStarted by rememberSaveable { mutableStateOf(false) }
    var isPaused by rememberSaveable { mutableStateOf(false) }
    var difficulty by rememberSaveable { mutableStateOf(Difficulty.MEDIUM) }

    // Lifecycle observer to auto-pause game when app goes to background
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                if (isPlaying && !gameState.isGameOver) {
                    isPaused = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Back button handling: Pause game or return to main menu
    BackHandler(enabled = hasStarted) {
        if (isPlaying && !isPaused && !gameState.isGameOver) {
            isPaused = true
        } else {
            hasStarted = false
            isPlaying = false
            isPaused = false
            engine.reset()
            gameState = engine.state
        }
    }

    // Automatic movement coroutine loop
    LaunchedEffect(isPlaying, isPaused) {
        if (isPlaying && !isPaused) {
            var previousScore = engine.state.score

            while (true) {
                val speed = maxOf(
                    80L,
                    difficulty.startingDelay - engine.state.score * 2L
                )

                delay(speed)

                engine.move()
                gameState = engine.state

                // Play sound effect when food is eaten
                if (gameState.score > previousScore) {
                    previousScore = gameState.score
                    playSound(ToneGenerator.TONE_PROP_BEEP, 100)
                }

                // Update high score
                if (gameState.score > highScore) {
                    highScore = gameState.score
                    preferences.edit().putInt("high_score", highScore).apply()
                }

                if (gameState.isGameOver) {
                    playSound(
                        if (gameState.isGameWon) ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD else ToneGenerator.TONE_SUP_ERROR,
                        500
                    )
                    isPlaying = false
                    break
                }
            }
        }
    }

    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppleDarkBackground)
    ) {

        // Ambient Mesh Background Glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AppleSystemGreen.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.35f),
                    radius = size.width * 0.8f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Snake",
                        color = AppleTextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "Arcade Edition",
                        color = AppleTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Sound Toggle Button
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { toggleSound() },
                    color = AppleCardBackground,
                    border = BorderStroke(1.dp, AppleCardBorder)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isSoundEnabled) "🔊 Sound" else "🔇 Muted",
                            color = if (isSoundEnabled) AppleSystemGreen else AppleTextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Score Cards Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ScoreCard(
                    label = "SCORE",
                    value = "${gameState.score}",
                    valueColor = AppleTextPrimary,
                    modifier = Modifier.weight(1f)
                )

                ScoreCard(
                    label = "BEST",
                    value = "$highScore",
                    valueColor = AppleSystemGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Segmented Difficulty Switcher
            AppleSegmentedControl(
                options = Difficulty.entries,
                selected = difficulty,
                onSelect = { difficulty = it }
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Game Board Canvas with Frosted Glass Border and Gesture Sensitivity
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(18f / 21f)
                    .shadow(12.dp, shape = RoundedCornerShape(24.dp), ambientColor = Color.Black)
                    .clip(RoundedCornerShape(24.dp))
                    .background(AppleCardBackground)
                    .border(1.dp, AppleCardBorder, RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            var dragX = 0f
                            var dragY = 0f
                            var directionChanged = false

                            detectDragGestures(
                                onDragStart = {
                                    dragX = 0f
                                    dragY = 0f
                                    directionChanged = false
                                },
                                onDragEnd = {
                                    dragX = 0f
                                    dragY = 0f
                                },
                                onDragCancel = {
                                    dragX = 0f
                                    dragY = 0f
                                }
                            ) { change, dragAmount ->
                                change.consume()

                                if (!directionChanged) {
                                    dragX += dragAmount.x
                                    dragY += dragAmount.y

                                    if (abs(dragX) > 24f || abs(dragY) > 24f) {
                                        if (abs(dragX) > abs(dragY)) {
                                            if (dragX > 0) {
                                                engine.changeDirection(Direction.RIGHT)
                                            } else {
                                                engine.changeDirection(Direction.LEFT)
                                            }
                                        } else {
                                            if (dragY > 0) {
                                                engine.changeDirection(Direction.DOWN)
                                            } else {
                                                engine.changeDirection(Direction.UP)
                                            }
                                        }
                                        directionChanged = true
                                    }
                                }
                            }
                        }
                ) {
                    drawAppleBoard(gameState)
                }

                // Pause Overlay
                if (isPaused) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = AppleCardBackground,
                                border = BorderStroke(1.dp, AppleCardBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "PAUSED",
                                        color = AppleTextPrimary,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Tap Resume to continue",
                                        color = AppleTextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Game Status Badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = when {
                    gameState.isGameWon -> AppleSystemGreen.copy(alpha = 0.18f)
                    gameState.isGameOver -> AppleSystemRed.copy(alpha = 0.18f)
                    isPaused -> AppleSystemBlue.copy(alpha = 0.18f)
                    isPlaying -> AppleSystemGreen.copy(alpha = 0.15f)
                    else -> AppleControlBg
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        gameState.isGameWon -> AppleSystemGreen.copy(alpha = 0.4f)
                        gameState.isGameOver -> AppleSystemRed.copy(alpha = 0.4f)
                        isPaused -> AppleSystemBlue.copy(alpha = 0.4f)
                        isPlaying -> AppleSystemGreen.copy(alpha = 0.3f)
                        else -> AppleCardBorder
                    }
                )
            ) {
                Text(
                    text = when {
                        gameState.isGameWon -> "🎉 VICTORY! YOU WON!"
                        gameState.isGameOver -> "GAME OVER"
                        isPaused -> "PAUSED"
                        isPlaying -> "PLAYING"
                        else -> "READY TO PLAY"
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = when {
                        gameState.isGameWon -> AppleSystemGreen
                        gameState.isGameOver -> AppleSystemRed
                        isPaused -> AppleSystemBlue
                        isPlaying -> AppleSystemGreen
                        else -> AppleTextSecondary
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Non-interactive Gesture Hint Label
            Text(
                text = "☝️ Swipe anywhere on the board to move",
                color = AppleTextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Non-Directional Action Buttons Bar (Play / Pause / Reset)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppleActionButton(
                    text = if (isPlaying && !isPaused) "Pause" else "Play",
                    color = if (isPlaying && !isPaused) AppleSystemBlue else AppleSystemGreen,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        playSound(ToneGenerator.TONE_PROP_BEEP, 80)
                        if (gameState.isGameOver) {
                            engine.reset()
                            gameState = engine.state
                            isPlaying = true
                            isPaused = false
                        } else if (isPlaying) {
                            isPaused = !isPaused
                        } else {
                            isPlaying = true
                            isPaused = false
                        }
                    }
                )

                AppleActionButton(
                    text = "Reset",
                    color = AppleControlBg,
                    textColor = AppleTextPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        playSound(ToneGenerator.TONE_PROP_BEEP, 80)
                        engine.reset()
                        gameState = engine.state
                        isPlaying = false
                        isPaused = false
                    }
                )
            }
        }
    }

    // Start / Welcome Dialog Overlay
    AnimatedVisibility(
        visible = !hasStarted,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppleDarkBackground)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(16.dp, shape = RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp),
                color = AppleCardBackground,
                border = BorderStroke(1.dp, AppleCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Snake",
                        color = AppleTextPrimary,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1).sp
                    )

                    Text(
                        text = "Arcade Edition",
                        color = AppleSystemGreen,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Text(
                        text = "Difficulty",
                        color = AppleTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    AppleSegmentedControl(
                        options = Difficulty.entries,
                        selected = difficulty,
                        onSelect = { difficulty = it }
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Button(
                        onClick = {
                            engine.reset()
                            gameState = engine.state
                            hasStarted = true
                            isPlaying = true
                            isPaused = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppleSystemGreen,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(
                            text = "Play Game",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Swipe directly on the board to control snake",
                        color = AppleTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    // Game Over / Victory Dialog
    if (gameState.isGameOver) {
        val isNewHighScore = gameState.score > 0 && gameState.score >= highScore

        AlertDialog(
            onDismissRequest = {},
            containerColor = Color(0xFF1B1F2A),
            titleContentColor = AppleTextPrimary,
            textContentColor = AppleTextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = if (gameState.isGameWon) "🎉 Victory!" else "Game Over",
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "Final Score: ${gameState.score}",
                        fontSize = 17.sp,
                        color = AppleTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Best Score: $highScore",
                        fontSize = 15.sp,
                        color = AppleSystemGreen
                    )
                    if (isNewHighScore) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AppleSystemGreen.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "🏆 NEW HIGH SCORE!",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                fontSize = 12.sp,
                                color = AppleSystemGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        engine.reset()
                        gameState = engine.state
                        isPlaying = true
                        isPaused = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppleSystemGreen,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Play Again", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        engine.reset()
                        gameState = engine.state
                        hasStarted = false
                        isPlaying = false
                        isPaused = false
                    }
                ) {
                    Text("Main Menu", color = AppleTextSecondary)
                }
            }
        )
    }
}

// Draw Scope for Apple-Style Snake & Grid rendering
private fun DrawScope.drawAppleBoard(state: GameState) {
    val cellSize = size.width / SnakeGameEngine.COLUMNS

    // Board background
    drawRect(color = Color(0xFF141722))

    // Subtle grid lines
    for (i in 0..SnakeGameEngine.COLUMNS) {
        drawLine(
            color = Color(0xFF202636),
            start = Offset(i * cellSize, 0f),
            end = Offset(i * cellSize, size.height),
            strokeWidth = 1f
        )
    }
    for (i in 0..SnakeGameEngine.ROWS) {
        drawLine(
            color = Color(0xFF202636),
            start = Offset(0f, i * cellSize),
            end = Offset(size.width, i * cellSize),
            strokeWidth = 1f
        )
    }

    // Draw Snake Body
    state.snake.forEachIndexed { index, cell ->
        val isHead = (index == 0)
        drawRoundRect(
            color = if (isHead) AppleSystemMint else AppleSystemGreen,
            topLeft = Offset(cell.x * cellSize + 2.5f, cell.y * cellSize + 2.5f),
            size = Size(cellSize - 5f, cellSize - 5f),
            cornerRadius = CornerRadius(if (isHead) 10f else 6f)
        )
    }

    // Draw Food (Orb with glow)
    val foodCenter = Offset((state.food.x + 0.5f) * cellSize, (state.food.y + 0.5f) * cellSize)
    drawCircle(
        color = AppleSystemRed.copy(alpha = 0.25f),
        radius = cellSize * 0.55f,
        center = foodCenter
    )
    drawCircle(
        color = AppleSystemRed,
        radius = cellSize * 0.36f,
        center = foodCenter
    )
}

@Composable
private fun ScoreCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = AppleCardBackground,
        border = BorderStroke(1.dp, AppleCardBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = label,
                color = AppleTextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                color = valueColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AppleSegmentedControl(
    options: List<Difficulty>,
    selected: Difficulty,
    onSelect: (Difficulty) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = AppleCardBackground,
        border = BorderStroke(1.dp, AppleCardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val isSelected = (selected == option)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) AppleSystemGreen else Color.Transparent)
                        .clickable { onSelect(option) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        color = if (isSelected) Color.Black else AppleTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleActionButton(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    textColor: Color = Color.Black,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = textColor
        )
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

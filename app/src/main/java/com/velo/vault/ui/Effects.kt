package com.velo.vault.ui

import android.content.Context
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import android.view.Choreographer
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.awaitPointerEventScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.sin

private const val LIQUID_AGSL = """
uniform float2 u_resolution;
uniform float u_time;
uniform float u_progress;
half4 main(float2 fragCoord) {
  float2 uv = fragCoord / max(u_resolution, float2(1.0, 1.0));
  float flow = sin(uv.x * 7.0 + u_time * 1.2 + sin(uv.y * 5.0)) * 0.5 + 0.5;
  float center = 0.5 + 0.13 * sin(uv.x * 3.0 + u_time * 0.7);
  float band = smoothstep(0.0, 0.09, abs(uv.y - center));
  half3 cyan = half3(0.36, 0.95, 1.0);
  half3 violet = half3(0.65, 0.54, 0.98);
  half3 color = mix(violet, cyan, flow);
  float alpha = (1.0 - band) * (0.12 + 0.25 * u_progress);
  return half4(color, alpha);
}
"""

/** A real AGSL surface on API 33+, with a Canvas liquid fallback on older phones. */
class LiquidShaderView(context: Context, private val edge: Boolean = false) : View(context) {
    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
    }
    private var runtimeShader: RuntimeShader? = null
    private var wantedActive = false
    private var running = false
    private var startedAt = 0L
    private var duration = 0L
    private var time = 0f
    private var progress = 0.5f

    private val frameCallback = Choreographer.FrameCallback { frameTime ->
        if (!wantedActive || !isAttachedToWindow || windowVisibility != VISIBLE) {
            running = false
            return@FrameCallback
        }
        if (startedAt == 0L) startedAt = frameTime
        val elapsed = (frameTime - startedAt) / 1_000_000f
        time = elapsed / 1000f
        if (duration > 0L) progress = (elapsed / duration).coerceIn(0f, 1f)
        invalidate()
        if (duration <= 0L || elapsed < duration) {
            Choreographer.getInstance().postFrameCallback(frameCallback)
        } else {
            running = false
        }
    }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        setOnTouchListener { _, _ -> false }
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                runtimeShader = RuntimeShader(LIQUID_AGSL).also { shaderPaint.shader = it }
            } catch (_: Throwable) {
                runtimeShader = null
            }
        }
    }

    fun start(durationMillis: Long = 0L) {
        wantedActive = true
        duration = durationMillis
        startedAt = 0L
        if (!running && isAttachedToWindow && windowVisibility == VISIBLE) {
            running = true
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    fun stop() {
        wantedActive = false
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (wantedActive) start(duration)
    }

    override fun onDetachedFromWindow() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && wantedActive) start(duration)
        else if (visibility != VISIBLE) {
            running = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
    }

    override fun onDraw(canvas: AndroidCanvas) {
        super.onDraw(canvas)
        val shader = runtimeShader
        if (shader != null) {
            shader.setFloat2Uniform("u_resolution", width.toFloat(), height.toFloat())
            shader.setFloatUniform("u_time", time)
            shader.setFloatUniform("u_progress", progress)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), shaderPaint)
        } else {
            val alpha = ((0.12f + progress * 0.25f) * 255f).toInt().coerceIn(0, 255)
            fallbackPaint.color = VeloCyan.toArgb()
            fallbackPaint.alpha = alpha
            val y = height * (0.5f + 0.13f * sin(time * 0.7f))
            canvas.drawLine(0f, y, width.toFloat(), y + height * 0.08f, fallbackPaint)
            fallbackPaint.color = VeloViolet.toArgb()
            canvas.drawLine(0f, y + 5f, width.toFloat(), y - 5f, fallbackPaint)
        }
    }
}

@Composable
fun LiquidVeilOverlay(visible: Boolean, intensity: Float, reducedMotion: Boolean) {
    if (!visible || reducedMotion || intensity <= 0f) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = remember { LiquidShaderView(context) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> view.stop()
                Lifecycle.Event.ON_RESUME -> if (visible) view.start(900) else Unit
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            view.stop()
        }
    }
    LaunchedEffect(visible) { view.start(900) }
    AndroidView(
        factory = { view },
        modifier = Modifier.fillMaxSize(),
        update = { it.alpha = intensity.coerceIn(0f, 1f) }
    )
}

@Composable
fun LiquidEdge(active: Boolean, intensity: Float, reducedMotion: Boolean) {
    if (reducedMotion || intensity <= 0f) return
    val context = LocalContext.current
    val view = remember { LiquidShaderView(context, edge = true) }
    LaunchedEffect(active) {
        if (active) view.start() else view.stop()
    }
    DisposableEffect(Unit) { onDispose { view.stop() } }
    AndroidView(
        factory = { view },
        modifier = Modifier.fillMaxWidth().height(2.dp),
        update = { it.alpha = intensity.coerceIn(0f, 1f) }
    )
}

@Composable
fun VeilLogo(modifier: Modifier = Modifier, sizeDp: Int = 44) {
    Canvas(modifier.size(sizeDp.dp)) {
        val unit = size.minDimension / 108f
        val document = Path().apply {
            moveTo(31 * unit, 24 * unit)
            lineTo(69 * unit, 24 * unit)
            lineTo(80 * unit, 35 * unit)
            lineTo(80 * unit, 84 * unit)
            lineTo(31 * unit, 84 * unit)
            close()
        }
        drawPath(document, VeloSurface)
        drawPath(
            Path().apply {
                moveTo(69 * unit, 24 * unit)
                lineTo(80 * unit, 35 * unit)
                lineTo(69 * unit, 35 * unit)
                close()
            },
            VeloCyan
        )
        val veil = Path().apply {
            moveTo(22 * unit, 43 * unit)
            cubicTo(39 * unit, 22 * unit, 57 * unit, 59 * unit, 86 * unit, 36 * unit)
        }
        drawPath(veil, VeloViolet, style = Stroke(width = 2.5f * unit))
        val secondVeil = Path().apply {
            moveTo(22 * unit, 52 * unit)
            cubicTo(41 * unit, 33 * unit, 59 * unit, 66 * unit, 86 * unit, 45 * unit)
        }
        drawPath(secondVeil, VeloCyan, style = Stroke(width = 1.5f * unit))
        drawLine(VeloText, Offset(42 * unit, 61 * unit), Offset(67 * unit, 61 * unit), strokeWidth = 1.5f * unit)
        drawLine(VeloText, Offset(42 * unit, 70 * unit), Offset(59 * unit, 70 * unit), strokeWidth = 1.5f * unit)
    }
}

@Composable
fun CountdownRing(expiryDate: String?, modifier: Modifier = Modifier, sizeDp: Int = 44) {
    val days = expiryDate?.let { date ->
        try { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date)) } catch (_: Exception) { null }
    }
    val urgent = days != null && days <= 30
    val progress = days?.let { (it / 90f).coerceIn(0f, 1f) } ?: 0f
    Canvas(modifier.size(sizeDp.dp)) {
        val stroke = 3.dp.toPx()
        drawArc(
            color = VeloHairline,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke)
        )
        drawArc(
            color = if (urgent) VeloRose else VeloCyan,
            startAngle = -90f,
            sweepAngle = 360f * (1f - progress),
            useCenter = false,
            style = Stroke(width = stroke)
        )
    }
}

@Composable
fun MatchHighlight(text: String, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val reduced = LocalVeloSettings.current.reducedMotion
    LaunchedEffect(text, reduced) {
        if (reduced) progress.snapTo(1f) else progress.animateTo(1f, MotionTokens.decisive)
    }
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(
                color = VeloCyan.copy(alpha = 0.16f),
                size = Size(size.width * progress.value, size.height)
            )
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = VeloText)
    }
}

@Composable
fun PressScale(content: @Composable (Modifier) -> Unit) {
    var pointerPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pointerPressed) 0.97f else 1f, MotionTokens.quick, label = "press")
    val reduced = LocalVeloSettings.current.reducedMotion
    content(
        Modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        pointerPressed = event.changes.any { it.pressed }
                    }
                }
            }
            .scale(if (reduced) 1f else scale)
    )
}

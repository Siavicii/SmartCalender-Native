package com.smartcal.app

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Fonts & Localization Helper
// ---------------------------------------------------------------------------

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)
val Shabnam = FontFamily(
    Font(R.font.shabnam_regular, FontWeight.Normal),
    Font(R.font.shabnam_bold, FontWeight.Bold)
)
val IbmPlex = FontFamily(
    Font(R.font.ibmplex_regular, FontWeight.Normal),
    Font(R.font.ibmplex_bold, FontWeight.Bold)
)
val Sahel = FontFamily(
    Font(R.font.sahel_regular, FontWeight.Normal),
    Font(R.font.sahel_bold, FontWeight.Bold)
)
val NotoSansAr = FontFamily(
    Font(R.font.notosans_regular, FontWeight.Normal),
    Font(R.font.notosans_bold, FontWeight.Bold)
)
val NotoNaskh = FontFamily(
    Font(R.font.notonaskh_regular, FontWeight.Normal),
    Font(R.font.notonaskh_bold, FontWeight.Bold)
)
val Cairo = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_bold, FontWeight.Bold)
)

fun webFont(name: String): FontFamily = when (name) {
    "iransans" -> Shabnam
    "estedad" -> IbmPlex
    "sahel" -> Sahel
    "notosans" -> NotoSansAr
    "notonaskh" -> NotoNaskh
    "dastkhat" -> Cairo
    else -> Vazirmatn
}

fun tr(lang: String, fa: String, ku: String, en: String): String = when (lang) {
    "ku" -> ku
    "en" -> en
    else -> fa
}

// ---------------------------------------------------------------------------
// 21 Web UI Styles + Material You Dynamic Color + Weather Atmosphere
// ---------------------------------------------------------------------------

data class WebPalette(
    val bg: Color,
    val card: Color,
    val sub: Color,
    val pri: Color,
    val priBg: Color,
    val onPri: Color,
    val txt: Color,
    val sec: Color,
    val hol: Color,
    val holBg: Color,
    val rem: Color,
    val grn: Color,
    val brd: Color,
    val rad: Int,
    val dark: Boolean,
    val bgBrush: Brush? = null,
    val ui: String = "classic",
    val remBg: Color = Color(0x29F59E0B),
    val elev: Int = 4
)

val webUiStyleIds: List<String> = listOf(
    "ios26", "android17", "classic", "glass", "minimal", "bento",
    "neumorph", "cyber", "persian", "nordic", "amoled", "matcha",
    "sunset", "paper", "nowruz", "christmas", "yalda", "glassdark",
    "warmcream", "brutal", "birthday"
)

val accentPairs: List<Pair<Color, Color>> = listOf(
    Color(0xFF1B6EF3) to Color(0xFF6EA8FF),
    Color(0xFF0D9488) to Color(0xFF2DD4BF),
    Color(0xFF7C3AED) to Color(0xFFA78BFA),
    Color(0xFFE11D48) to Color(0xFFFB7185),
    Color(0xFFD97706) to Color(0xFFFBBF24),
    Color(0xFF16A34A) to Color(0xFF4ADE80)
)

fun webPalette(dark: Boolean, ui: String): WebPalette {
    var p = if (!dark) {
        WebPalette(
            Color(0xFFF4F6FA), Color.White, Color(0xFFEBF0F7), Color(0xFF1B6EF3),
            Color(0x241B6EF3), Color.White, Color(0xFF111827), Color(0xFF5B6475), Color(0xFFDC2626),
            Color(0xFFFEE2E2), Color(0xFFD97706), Color(0xFF059669), Color(0x14000000), 22, false, ui = ui
        )
    } else {
        WebPalette(
            Color(0xFF0C0F14), Color(0xFF151A23), Color(0xFF1E2532), Color(0xFF6EA8FF),
            Color(0x296EA8FF), Color(0xFF061836), Color(0xFFF3F4F6), Color(0xFF9CA3AF), Color(0xFFF87171),
            Color(0x26F87171), Color(0xFFFBBF24), Color(0xFF34D399), Color(0x14FFFFFF), 22, true, ui = ui,
            remBg = Color(0x29FBBF24)
        )
    }
    fun grad(vararg c: Long) = Brush.linearGradient(c.map { Color(it) })
    p = when (ui) {
        "glass" -> if (!dark) p.copy(card = Color(0xADFFFFFF), sub = Color(0x8CFFFFFF), brd = Color(0xBFFFFFFF), rad = 26,
            bgBrush = grad(0xFFE0E7FF, 0xFFF3E8FF, 0xFFE0F2FE), elev = 8)
        else p.copy(card = Color(0x9E181F30), sub = Color(0x8C242E46), brd = Color(0x21FFFFFF), rad = 26,
            bgBrush = grad(0xFF1E1B4B, 0xFF090D16, 0xFF042F2E), elev = 8)
        "ios26" -> if (!dark) p.copy(card = Color(0x8FFFFFFF), sub = Color(0x6BFFFFFF), brd = Color(0xC7FFFFFF), rad = 26,
            bgBrush = grad(0xFFE0ECFF, 0xFFF1E9FF, 0xFFFCE8F3, 0xFFE6F4FE), elev = 10)
        else p.copy(card = Color(0x851C2234), sub = Color(0x702C354E), brd = Color(0x2EFFFFFF), rad = 26,
            bgBrush = grad(0xFF1C1B3A, 0xFF0A0E1A, 0xFF071926), elev = 12)
        "android17" -> if (!dark) p.copy(bg = Color(0xFFF6F7FB), card = Color.White, sub = Color(0xFFECEFF7),
            brd = Color(0x171B6EF3), rad = 28, elev = 2)
        else p.copy(bg = Color(0xFF0F1218), card = Color(0xFF171C24), sub = Color(0xFF222936),
            brd = Color(0x1F94A3B8), rad = 28, elev = 2)
        "minimal" -> if (!dark) p.copy(bg = Color(0xFFFAFAFA), sub = Color(0xFFF3F4F6), brd = Color(0x24000000), rad = 10, elev = 0)
        else p.copy(bg = Color(0xFF09090B), card = Color(0xFF111113), sub = Color(0xFF18181B), brd = Color(0x24FFFFFF), rad = 10, elev = 0)
        "bento" -> if (!dark) p.copy(bg = Color(0xFFECEFF4), sub = Color(0xFFE5E9F0), rad = 30, elev = 6)
        else p.copy(bg = Color(0xFF0B0E14), card = Color(0xFF161B24), sub = Color(0xFF202734), rad = 30, elev = 6)
        "neumorph" -> if (!dark) p.copy(bg = Color(0xFFE6E9EF), card = Color(0xFFE6E9EF), sub = Color(0xFFDCE0E8),
            brd = Color(0xA6FFFFFF), rad = 24, elev = 6)
        else p.copy(bg = Color(0xFF161920), card = Color(0xFF161920), sub = Color(0xFF1E222B),
            brd = Color(0x0DFFFFFF), rad = 24, elev = 6)
        "cyber" -> p.copy(card = Color(0xDB130E26), sub = Color(0xBF221844), brd = Color(0x6B8B5CF6), rad = 16,
            txt = Color(0xFFF8FAFC), sec = Color(0xFFA5B4FC), dark = true,
            bgBrush = grad(0xFF090514, 0xFF13092D, 0xFF071A26), elev = 10)
        "persian" -> if (!dark) p.copy(card = Color(0xFFFCF9F2), sub = Color(0xFFF1E9DA), brd = Color(0x47B4823C), rad = 20,
            bgBrush = grad(0xFFF5EFE6, 0xFFE8DFD1))
        else p.copy(card = Color(0xFF1C1712), sub = Color(0xFF292119), brd = Color(0x3DD9A05B), rad = 20,
            bgBrush = grad(0xFF14110E, 0xFF1F1913))
        "nordic" -> if (!dark) p.copy(bg = Color(0xFFE8EEF2), card = Color(0xFFF8FAFC), sub = Color(0xFFE2E8F0),
            brd = Color(0x1A0F172A), rad = 18)
        else p.copy(bg = Color(0xFF0F172A), card = Color(0xFF1E293B), sub = Color(0xFF334155), brd = Color(0x2694A3B8), rad = 18)
        "amoled" -> p.copy(bg = Color.Black, card = Color(0xFF0A0A0C), sub = Color(0xFF121216),
            brd = Color(0x1FFFFFFF), rad = 20, txt = Color.White, sec = Color(0xFF9CA3AF), dark = true, elev = 0)
        "matcha" -> if (!dark) p.copy(card = Color(0xFFFBFDF9), sub = Color(0xFFEBF2E6), brd = Color(0x293F6212), rad = 22,
            txt = Color(0xFF1A2E1A), sec = Color(0xFF4B634B), bgBrush = grad(0xFFF2F5EE, 0xFFE4ECE0))
        else p.copy(card = Color(0xFF162219), sub = Color(0xFF1E2E22), brd = Color(0x2986EFAC), rad = 22,
            txt = Color(0xFFECFDF5), sec = Color(0xFF86EFAC), bgBrush = grad(0xFF0E1510, 0xFF141F17))
        "sunset" -> if (!dark) p.copy(card = Color(0xD1FFFFFF), sub = Color(0xBFFFFFE1), brd = Color(0x2EEA580C), rad = 24,
            txt = Color(0xFF2D1610), sec = Color(0xFF7C4A3A), bgBrush = grad(0xFFFFF1EB, 0xFFFFE4D6, 0xFFF5E6FF))
        else p.copy(card = Color(0xDB24141E), sub = Color(0xC7341C2A), brd = Color(0x3DFB923C), rad = 24,
            txt = Color(0xFFFFF7ED), sec = Color(0xFFFDBA74), bgBrush = grad(0xFF1C1018, 0xFF28141E, 0xFF181026))
        "paper" -> if (!dark) p.copy(bg = Color(0xFFF5F3EE), card = Color(0xFFFCFBF8), sub = Color(0xFFEAE6DC),
            brd = Color(0xFF262626), rad = 6, txt = Color(0xFF111111), sec = Color(0xFF44403C), elev = 0)
        else p.copy(bg = Color(0xFF141413), card = Color(0xFF1C1C1A), sub = Color(0xFF262623),
            brd = Color(0xFFA8A29E), rad = 6, txt = Color(0xFFF5F5F4), sec = Color(0xFFA8A29E), elev = 0)
        "nowruz" -> if (!dark) p.copy(card = Color(0xDBFFFFFF), sub = Color(0xD1ECFDF5), brd = Color(0x4210B981), rad = 24,
            pri = Color(0xFF059669), priBg = Color(0x26059669), txt = Color(0xFF064E3B), sec = Color(0xFF047857),
            bgBrush = grad(0xFFECFDF5, 0xFFFDF2F8, 0xFFFEF9C3))
        else p.copy(card = Color(0xD60C221B), sub = Color(0xC7143228), brd = Color(0x4234D399), rad = 24,
            pri = Color(0xFF34D399), priBg = Color(0x2E34D399), txt = Color(0xFFECFDF5), sec = Color(0xFFA7F3D0),
            bgBrush = grad(0xFF062018, 0xFF1F1020, 0xFF1C1908))
        "christmas" -> if (!dark) p.copy(card = Color(0xE0FFFFFF), sub = Color(0xB8FEF2F2), brd = Color(0x3DDC2626), rad = 24,
            pri = Color(0xFFDC2626), priBg = Color(0x24DC2626), txt = Color(0xFF1E293B), sec = Color(0xFF15803D),
            bgBrush = grad(0xFFFEF2F2, 0xFFF0FDF4, 0xFFEFF6FF))
        else p.copy(card = Color(0xDB181216), sub = Color(0xCC24181C), brd = Color(0x47F87171), rad = 24,
            pri = Color(0xFFF87171), priBg = Color(0x2EF87171), txt = Color(0xFFF8FAFC), sec = Color(0xFF86EFAC),
            bgBrush = grad(0xFF1C0A0C, 0xFF081F15, 0xFF0B1324))
        "yalda" -> p.copy(card = Color(0xDB260C16), sub = Color(0xC23A1220), brd = Color(0x57F43F5E), rad = 22,
            pri = Color(0xFFFB7185), priBg = Color(0x2EFB7185), txt = Color(0xFFFFF1F2), sec = Color(0xFFFDA4AF),
            dark = true, bgBrush = grad(0xFF2A0812, 0xFF140914, 0xFF0A1F18), elev = 10)
        "birthday" -> if (!dark) p.copy(card = Color(0xDBFFFFFF), sub = Color(0xD1FAF5FF), brd = Color(0x42D946EF), rad = 26,
            pri = Color(0xFFD946EF), priBg = Color(0x26D946EF), txt = Color(0xFF3B0764), sec = Color(0xFF9333EA),
            bgBrush = grad(0xFFFDF4FF, 0xFFFFF7ED, 0xFFEFF6FF))
        else p.copy(card = Color(0xDB20102E), sub = Color(0xC7301642), brd = Color(0x4DE879F9), rad = 26,
            pri = Color(0xFFE879F9), priBg = Color(0x2EE879F9), txt = Color(0xFFFAF5FF), sec = Color(0xFFF0ABFC),
            bgBrush = grad(0xFF1F0B2E, 0xFF26121A, 0xFF111834))
        "glassdark" -> p.copy(card = Color(0x14FFFFFF), sub = Color(0x0DFFFFFF), brd = Color(0x40C6FF00), rad = 22,
            pri = Color(0xFFC6FF00), priBg = Color(0x26C6FF00), onPri = Color.Black,
            txt = Color(0xFFF8FAFC), sec = Color(0xFFA7F3D0), dark = true,
            bgBrush = grad(0xFF0A0F1E, 0xFF123524), elev = 12)
        "warmcream" -> if (!dark) p.copy(card = Color(0xFFFFFDF8), sub = Color(0xFFF7E8D4), brd = Color(0x38B45309), rad = 20,
            pri = Color(0xFFC2410C), priBg = Color(0x1FC2410C), txt = Color(0xFF3B2314), sec = Color(0xFF92600F),
            bgBrush = grad(0xFFFFF8EE, 0xFFFBEEDD))
        else p.copy(card = Color(0xE63B2314), sub = Color(0xCC503219), brd = Color(0x4DF59E0B), rad = 20,
            pri = Color(0xFFF59E0B), priBg = Color(0x29F59E0B), txt = Color(0xFFFFF7ED), sec = Color(0xFFFCD34D),
            bgBrush = grad(0xFF241407, 0xFF33200E))
        "brutal" -> p.copy(bg = Color.Black, card = Color(0xFF0A0A0A), sub = Color(0xFF161616),
            brd = Color(0xFFC6FF00), rad = 4, pri = Color(0xFFC6FF00), priBg = Color(0x2EC6FF00),
            onPri = Color.Black, txt = Color.White, sec = Color(0xFFC6FF00), dark = true, elev = 0)
        else -> p
    }
    return p
}

fun resolveAppPalette(
    ctx: Context,
    sysDark: Boolean,
    themeMode: String,
    effectiveStyle: String,
    accentIdx: Int,
    systemSync: Boolean
): WebPalette {
    val darkOnly = effectiveStyle in listOf("cyber", "amoled", "yalda", "glassdark", "brutal")
    // An explicit Light/Dark choice by the user always wins, even for
    // dark-designed styles; otherwise the theme-mode control feels dead.
    val dark = when {
        themeMode == "dark" -> true
        themeMode == "light" -> false
        systemSync -> sysDark
        darkOnly -> true
        else -> sysDark
    }
    val festive = effectiveStyle in listOf("nowruz", "christmas", "yalda", "birthday", "glassdark", "brutal")
    val base = webPalette(dark, effectiveStyle)
    if (systemSync && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !festive) {
        val dyn = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        return base.copy(
            pri = dyn.primary,
            priBg = dyn.primary.copy(alpha = 0.16f),
            onPri = dyn.onPrimary
        )
    }
    // Accent choice applies on festive styles too (was silently ignored).
    val acc = accentPairs[accentIdx.coerceIn(0, 5)].let { if (base.dark) it.second else it.first }
    return base.copy(pri = acc, priBg = acc.copy(alpha = 0.15f))
}

// ---------------------------------------------------------------------------
// ZedSecure (com.zedsecure.vpn) Compose Motion Engine
// ---------------------------------------------------------------------------

object ZedMotion {
    val snappy = spring<Float>(dampingRatio = 0.86f, stiffness = 900f)
    val bouncy = spring<Float>(dampingRatio = 0.54f, stiffness = 380f)
    val spatial = spring<Float>(dampingRatio = 0.78f, stiffness = 360f)
    val liquidLead = spring<Float>(dampingRatio = 0.62f, stiffness = 520f)
    val liquidTrail = spring<Float>(dampingRatio = 0.70f, stiffness = 260f)
}

/**
 * ZedSecure `NoirKit.kt` tactile spring press modifier implemented as a zero-recomposition
 * [ModifierNodeElement] + [LayoutModifierNode] using `placeWithLayer` (Draw/Layer phase only).
 */
fun Modifier.zPress(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.94f
): Modifier = this then ZPressElement(interactionSource, pressedScale)

private data class ZPressElement(
    val interactionSource: InteractionSource,
    val pressedScale: Float
) : ModifierNodeElement<ZPressNode>() {
    override fun create(): ZPressNode = ZPressNode(interactionSource, pressedScale)
    override fun update(node: ZPressNode) {
        node.updateSource(interactionSource, pressedScale)
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "zPress"
        properties["pressedScale"] = pressedScale
    }
}

private class ZPressNode(
    private var interactionSource: InteractionSource,
    private var pressedScale: Float
) : Modifier.Node(), LayoutModifierNode {
    private val scale = Animatable(1f)
    private var observeJob: kotlinx.coroutines.Job? = null

    override fun onAttach() {
        startObserving()
    }

    fun updateSource(newSource: InteractionSource, newScale: Float) {
        pressedScale = newScale
        if (interactionSource !== newSource) {
            interactionSource = newSource
            if (isAttached) startObserving()
        }
    }

    private fun startObserving() {
        observeJob?.cancel()
        observeJob = coroutineScope.launch {
            var pressCount = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        pressCount++
                        launch { scale.animateTo(pressedScale, ZedMotion.snappy) }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        pressCount = (pressCount - 1).coerceAtLeast(0)
                        if (pressCount == 0) {
                            launch { scale.animateTo(1f, ZedMotion.bouncy) }
                        }
                    }
                }
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
        }
    }
}

/**
 * ZedSecure staggered waterfall card cascade implemented via [ModifierNodeElement] +
 * persistent [Animatable] on [Modifier.Node], evaluated exclusively in `placeWithLayer`.
 */
fun Modifier.zCascade(index: Int): Modifier = this then ZCascadeElement(index)

private data class ZCascadeElement(val index: Int) : ModifierNodeElement<ZCascadeNode>() {
    override fun create(): ZCascadeNode = ZCascadeNode(index)
    override fun update(node: ZCascadeNode) {
        node.index = index
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "zCascade"
        properties["index"] = index
    }
}

private class ZCascadeNode(var index: Int) : Modifier.Node(), LayoutModifierNode {
    private val progress = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            val staggerMs = (index.coerceIn(0, 8)) * 38L
            if (staggerMs > 0L) delay(staggerMs)
            progress.animateTo(1f, ZedMotion.spatial)
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val p = progress.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 18.dp.toPx()
                val s = 0.965f + 0.035f * p
                scaleX = s
                scaleY = s
            }
        }
    }
}

/**
 * ZedSecure `ScreenTransitions.kt` directional spatial tab transition (RTL-aware).
 */
fun <S : Comparable<S>> AnimatedContentTransitionScope<S>.zedSpatialTransition(isRtl: Boolean): ContentTransform {
    val forward = targetState > initialState
    val sign = (if (forward) 1 else -1) * (if (isRtl) -1 else 1)
    return (
        slideInHorizontally(tween(290, easing = FastOutSlowInEasing)) { sign * it / 4 } +
            scaleIn(spring(dampingRatio = 0.78f, stiffness = 380f), initialScale = 0.945f) +
            fadeIn(tween(210))
        ) togetherWith (
        slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -sign * it / 5 } +
            scaleOut(tween(200), targetScale = 0.955f) +
            fadeOut(tween(150))
        )
}

/**
 * Concentric radar pulse halo in `drawBehind` (for Today cell & running Pomodoro ring).
 */
@Composable
fun Modifier.zedRadarPulse(color: Color, active: Boolean = true): Modifier {
    if (!active) return this
    val inf = rememberInfiniteTransition(label = "zedRadar")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "radarPhase"
    )
    return this.drawBehind {
        val p = phase
        val baseR = size.minDimension * 0.46f
        val r = baseR * (1f + 0.34f * p)
        drawCircle(
            color = color.copy(alpha = (0.34f * (1f - p)).coerceIn(0f, 1f)),
            radius = r,
            style = Stroke(width = 1.8.dp.toPx())
        )
    }
}

// ---------------------------------------------------------------------------
// ZedSecure Stretching Liquid Dock (NoirDock.kt + GlassTabBar.kt Hold & Scrub)
// ---------------------------------------------------------------------------

data class DockNavItem(
    val icon: WebIcon,
    val label: String,
    val badgeCount: Int = 0
)

@Composable
fun ZedFloatingDock(
    pal: WebPalette,
    lang: String,
    items: List<DockNavItem>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onHaptic: () -> Unit
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val count = items.size.coerceAtLeast(1)
    fun visualSlot(tabIndex: Int): Int = if (isRtl) (count - 1 - tabIndex) else tabIndex

    val targetSlot = visualSlot(selectedTab.coerceIn(0, count - 1))
    val targetStart = targetSlot.toFloat() / count
    val targetEnd = (targetSlot + 1).toFloat() / count

    val leadStart = remember { Animatable(targetStart) }
    val leadEnd = remember { Animatable(targetEnd) }

    // Two-edge stretching caterpillar capsule (exact ZedSecure NoirDock.kt mechanics!)
    LaunchedEffect(targetSlot, isRtl) {
        val movingRight = targetStart >= leadStart.value
        if (movingRight) {
            launch { leadEnd.animateTo(targetEnd, ZedMotion.liquidLead) }
            launch {
                delay(65L)
                leadStart.animateTo(targetStart, ZedMotion.liquidTrail)
            }
        } else {
            launch { leadStart.animateTo(targetStart, ZedMotion.liquidLead) }
            launch {
                delay(65L)
                leadEnd.animateTo(targetEnd, ZedMotion.liquidTrail)
            }
        }
    }

    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var scrubbing by remember { mutableIntStateOf(0) } // 0 = idle, 1 = active scrub
    var scrubCenterFrac by remember { mutableFloatStateOf(0.5f) }
    val dockLift = remember { Animatable(1f) }

    LaunchedEffect(scrubbing) {
        dockLift.animateTo(
            if (scrubbing == 1) 1.028f else 1f,
            spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 436.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val s = dockLift.value
                    scaleX = s
                    scaleY = s
                }
                .shadow(14.dp, RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .background(pal.card.copy(alpha = if (pal.dark) 0.86f else 0.90f))
                .border(1.dp, pal.txt.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                .padding(5.dp)
                .onSizeChanged { sz ->
                    if (sz.width > 0) barWidthPx = sz.width.toFloat()
                }
                .pointerInput(count, isRtl) {
                    var lastHoveredTab = -1
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            scrubbing = 1
                            val frac = (offset.x / barWidthPx).coerceIn(0f, 0.999f)
                            scrubCenterFrac = frac
                            val vSlot = (frac * count).toInt().coerceIn(0, count - 1)
                            val tabIdx = if (isRtl) (count - 1 - vSlot) else vSlot
                            lastHoveredTab = tabIdx
                            if (tabIdx != selectedTab) {
                                onHaptic()
                                onSelectTab(tabIdx)
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / barWidthPx).coerceIn(0f, 0.999f)
                            scrubCenterFrac = frac
                            val vSlot = (frac * count).toInt().coerceIn(0, count - 1)
                            val tabIdx = if (isRtl) (count - 1 - vSlot) else vSlot
                            if (tabIdx != lastHoveredTab) {
                                lastHoveredTab = tabIdx
                                onHaptic()
                                onSelectTab(tabIdx)
                            }
                        },
                        onDragEnd = { scrubbing = 0 },
                        onDragCancel = { scrubbing = 0 }
                    )
                }
                .drawWithCache {
                    val pillFill = pal.pri.copy(alpha = if (pal.dark) 0.22f else 0.16f)
                    val pillBorder = pal.pri.copy(alpha = 0.34f)
                    val specular = Color.White.copy(alpha = if (pal.dark) 0.16f else 0.45f)
                    val lensFill = pal.pri.copy(alpha = 0.26f)
                    val cr = CornerRadius(999f, 999f)
                    val stroke = Stroke(width = 1.1.dp.toPx())
                    onDrawBehind {
                        val sFrac = leadStart.value.coerceIn(0f, 1f)
                        val eFrac = leadEnd.value.coerceIn(sFrac + 0.05f, 1f)
                        val left = sFrac * size.width
                        val w = (eFrac - sFrac) * size.width
                        drawRoundRect(
                            color = pillFill,
                            topLeft = Offset(left, 0f),
                            size = Size(w, size.height),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = pillBorder,
                            topLeft = Offset(left, 0f),
                            size = Size(w, size.height),
                            cornerRadius = cr,
                            style = stroke
                        )
                        // Specular top frosted sheen
                        drawLine(
                            color = specular,
                            start = Offset(left + w * 0.22f, 1.5f),
                            end = Offset(left + w * 0.78f, 1.5f),
                            strokeWidth = 1.4f
                        )
                        if (scrubbing == 1) {
                            val slotW = size.width / count
                            val lensLeft = (scrubCenterFrac * size.width - slotW * 0.54f)
                                .coerceIn(0f, (size.width - slotW * 1.08f).coerceAtLeast(0f))
                            drawRoundRect(
                                color = lensFill,
                                topLeft = Offset(lensLeft, 0f),
                                size = Size(slotW * 1.08f, size.height),
                                cornerRadius = cr
                            )
                        }
                    }
                }
        ) {
            items.forEachIndexed { idx, item ->
                val active = idx == selectedTab
                val fg = if (active) pal.pri else pal.sec
                val interaction = remember { MutableInteractionSource() }
                val iconLift by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = ZedMotion.bouncy,
                    label = "dockIconLift"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .zPress(interaction, pressedScale = 0.91f)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) {
                            if (selectedTab != idx) onHaptic()
                            onSelectTab(idx)
                        }
                        .semantics { contentDescription = item.label },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box {
                            WebSvgIcon(
                                icon = item.icon,
                                tint = fg,
                                size = 20.dp,
                                modifier = Modifier.graphicsLayer {
                                    val p = iconLift
                                    translationY = -1.8.dp.toPx() * p
                                    val s = 1f + 0.09f * p
                                    scaleX = s
                                    scaleY = s
                                }
                            )
                            if (item.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 13.dp, y = (-3).dp)
                                        .heightIn(min = 16.dp)
                                        .widthIn(min = 16.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(pal.hol)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = locNum(lang, item.badgeCount),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        lineHeight = 12.sp
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.label,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Continuous Cross-Tab Weather & Season Ambient Overlay (Lifecycle-Aware)
// ---------------------------------------------------------------------------

@Composable
fun WeatherAtmosphereOverlay(
    enabled: Boolean,
    weatherCode: Int,
    isDay: Boolean,
    jalaliMonth: Int,
    pal: WebPalette
) {
    if (!enabled) return
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (!lifecycleState.isAtLeast(Lifecycle.State.STARTED)) return

    val inf = rememberInfiniteTransition(label = "weatherAtm")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "atmTick"
    )

    // Determine ambient mode from live weather or current Jalali season
    val mode = when {
        weatherCode in 51..67 || weatherCode in 80..82 || weatherCode >= 95 -> "rain"
        weatherCode in 71..77 || weatherCode in 85..86 -> "snow"
        !isDay && weatherCode in 0..2 -> "stars"
        jalaliMonth in 1..3 -> "spring"
        jalaliMonth in 7..9 -> "autumn"
        jalaliMonth in 10..12 -> "winter"
        else -> "sun"
    }

    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val progress = t
                val w = size.width
                val h = size.height
                val baseColor = pal.pri
                when (mode) {
                    "rain" -> {
                        val dropCol = baseColor.copy(alpha = if (pal.dark) 0.16f else 0.12f)
                        for (i in 0 until 22) {
                            val seed = (i * 73 + 19) % 100 / 100f
                            val speed = 1f + (i % 3)
                            val y = ((progress * speed + seed) % 1f) * (h + 60f) - 30f
                            val x = ((seed * 1.37f) % 1f) * w
                            drawLine(
                                color = dropCol,
                                start = Offset(x, y),
                                end = Offset(x - 6f, y + 22f),
                                strokeWidth = 1.6f
                            )
                        }
                    }
                    "snow", "winter" -> {
                        val flakeCol = (if (pal.dark) Color.White else baseColor).copy(alpha = 0.15f)
                        for (i in 0 until 18) {
                            val seed = (i * 59 + 11) % 100 / 100f
                            val y = ((progress + seed) % 1f) * (h + 40f) - 20f
                            val drift = sin((progress + seed) * 2f * PI.toFloat()) * 18f
                            val x = (((i * 37) % 100) / 100f) * w + drift
                            drawCircle(flakeCol, radius = (2.2f + (i % 3) * 1.1f), center = Offset(x, y))
                        }
                    }
                    "stars" -> {
                        for (i in 0 until 20) {
                            val x = (((i * 43 + 7) % 100) / 100f) * w
                            val y = (((i * 29 + 3) % 100) / 100f) * (h * 0.55f)
                            val twinkle = 0.06f + 0.16f * ((sin((progress * 2f + i * 0.21f) * 2f * PI.toFloat()) + 1f) * 0.5f)
                            drawCircle(Color.White.copy(alpha = twinkle), radius = 1.8f + (i % 2), center = Offset(x, y))
                        }
                    }
                    else -> {
                        // Gentle breathing ZedSecure ambient aura orbs
                        val breathe = (sin(progress * 2f * PI.toFloat()) + 1f) * 0.5f
                        val auraAlpha = if (pal.dark) (0.07f + 0.04f * breathe) else (0.05f + 0.03f * breathe)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(baseColor.copy(alpha = auraAlpha), Color.Transparent),
                                center = Offset(w * 0.85f, h * 0.12f),
                                radius = w * (0.55f + 0.08f * breathe)
                            ),
                            radius = w * 0.65f,
                            center = Offset(w * 0.85f, h * 0.12f)
                        )
                    }
                }
            }
    )
}

// ---------------------------------------------------------------------------
// Polished Shared Components (WebCard, IBnt, Seg, FChip, WebSheet, WebField)
// ---------------------------------------------------------------------------

@Composable
fun WebCard(
    pal: WebPalette,
    modifier: Modifier = Modifier,
    pad: Int = 15,
    cascadeIndex: Int = 0,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(pal.rad.dp)
    val specular = Color.White.copy(alpha = if (pal.dark) 0.09f else 0.55f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zCascade(cascadeIndex)
            .shadow(pal.elev.dp, shape)
            .clip(shape)
            .background(pal.card)
            .border(if (pal.ui == "brutal") 2.dp else 1.dp, pal.brd, shape)
            .drawBehind {
                // Subtle frosted-glass top specular edge highlight
                drawLine(
                    color = specular,
                    start = Offset(size.width * 0.08f, 1f),
                    end = Offset(size.width * 0.92f, 1f),
                    strokeWidth = 1.2f
                )
            }
            .padding(pad.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
fun IBnt(
    pal: WebPalette,
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    icon: WebIcon? = null,
    bar: Boolean = false,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val hapticCtx = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val rad = when (pal.ui) {
        "ios26" -> 999
        "android17" -> 16
        "bento" -> 18
        "minimal" -> 7
        else -> if (bar) 12 else 11
    }
    val bg = when {
        primary -> pal.pri
        pal.ui == "android17" -> pal.sub
        else -> pal.card
    }
    val fg = if (primary) pal.onPri else pal.txt
    val shape = RoundedCornerShape(rad.dp)

    Row(
        modifier = modifier
            .height(if (bar) 36.dp else 33.dp)
            .zPress(interaction, pressedScale = 0.93f)
            .clip(shape)
            .background(bg)
            .then(
                if (pal.ui == "android17" && !primary) Modifier
                else Modifier.border(1.dp, if (primary) pal.pri else pal.brd, shape)
            )
            .clickable(interactionSource = interaction, indication = null) {
                Haptics.tick(hapticCtx, view)
                onClick()
            }
            .padding(horizontal = if (bar) 7.dp else 9.dp)
            .semantics { contentDescription = text.ifEmpty { icon?.name ?: "button" } },
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) WebSvgIcon(icon, fg, if (bar) 14.dp else 15.dp)
        if (text.isNotEmpty()) {
            Text(
                text = text,
                fontSize = if (bar) 10.8.sp else 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun Seg(
    pal: WebPalette,
    options: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    val view = LocalView.current
    val hapticCtx = LocalContext.current
    val pill = pal.ui in listOf("ios26", "android17")
    val outerShape = RoundedCornerShape(if (pill) 999.dp else 11.dp)
    Row(
        modifier = modifier
            .clip(outerShape)
            .background(pal.sub)
            .then(if (pal.ui == "ios26") Modifier.border(1.dp, pal.brd, outerShape) else Modifier)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { i, o ->
            val act = i == selected
            val bg = when {
                !act -> Color.Transparent
                pal.ui == "android17" -> pal.pri
                else -> pal.card
            }
            val fg = when {
                !act -> pal.sec
                pal.ui == "android17" -> pal.onPri
                else -> pal.pri
            }
            val interaction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .zPress(interaction, pressedScale = 0.94f)
                    .clip(RoundedCornerShape(if (pill) 999.dp else 8.dp))
                    .background(bg)
                    .clickable(interactionSource = interaction, indication = null) {
                        Haptics.tick(hapticCtx, view)
                        onSelect(i)
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .semantics { contentDescription = o },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = o,
                    fontSize = 11.8.sp,
                    fontWeight = if (pal.ui == "android17") FontWeight.ExtraBold else FontWeight.Bold,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun FChip(
    pal: WebPalette,
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val hapticCtx = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .zPress(interaction, pressedScale = 0.94f)
            .clip(RoundedCornerShape(99.dp))
            .background(if (active) pal.pri else pal.sub)
            .border(1.dp, if (active) pal.pri else pal.brd, RoundedCornerShape(99.dp))
            .clickable(interactionSource = interaction, indication = null) {
                Haptics.tick(hapticCtx, view)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 11.8.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) pal.onPri else pal.sec,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebSheet(
    pal: WebPalette,
    title: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val topRad = when (pal.ui) {
        "ios26" -> 34
        "android17" -> 32
        else -> 24
    }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = pal.card,
        shape = RoundedCornerShape(topStart = topRad.dp, topEnd = topRad.dp),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(38.dp)
                        .height(4.5.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(pal.sec.copy(alpha = 0.35f))
                )
            }
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = pal.txt,
                        modifier = Modifier.weight(1f)
                    )
                    IBnt(pal, "", icon = WebIcon.X) { onClose() }
                }
                HorizontalDivider(color = pal.brd)
            }
            content()
        }
    }
}

@Composable
fun WebField(
    pal: WebPalette,
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 12.sp) },
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = pal.pri,
            unfocusedBorderColor = pal.brd,
            focusedTextColor = pal.txt,
            unfocusedTextColor = pal.txt,
            focusedLabelColor = pal.pri,
            unfocusedLabelColor = pal.sec,
            focusedContainerColor = pal.sub,
            unfocusedContainerColor = pal.sub
        )
    )
}

@Composable
fun SmartToastBanner(
    message: String?,
    pal: WebPalette,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(180)) + slideInVertically(spring(0.72f, 420f)) { -it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .shadow(10.dp, RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .background(pal.card.copy(alpha = 0.96f))
                .border(1.dp, pal.pri.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                .clickable { onDismiss() }
                .padding(horizontal = 16.dp, vertical = 9.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(pal.pri))
                Text(
                    text = message.orEmpty(),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.txt,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

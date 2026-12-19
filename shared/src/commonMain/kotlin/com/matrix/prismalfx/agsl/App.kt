package com.matrix.prismalfx.agsl

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.matrix.prismalfx.FxPoint
import com.matrix.prismalfx.LiquidShape
import com.matrix.prismalfx.PrismalColors
import com.matrix.prismalfx.PrismalEffect
import com.matrix.prismalfx.PrismalFxHandle
import com.matrix.prismalfx.PrismalFxHost
import com.matrix.prismalfx.effects.AuroraEdge
import com.matrix.prismalfx.effects.BlobMerge
import com.matrix.prismalfx.effects.BreathingHalo
import com.matrix.prismalfx.effects.BubbleRise
import com.matrix.prismalfx.effects.CausticDrift
import com.matrix.prismalfx.effects.ChargeRipple
import com.matrix.prismalfx.effects.Condensation
import com.matrix.prismalfx.effects.CrackedGlass
import com.matrix.prismalfx.effects.CrystalFacets
import com.matrix.prismalfx.effects.EdgeComet
import com.matrix.prismalfx.effects.EdgePulse
import com.matrix.prismalfx.effects.EdgeSparkle
import com.matrix.prismalfx.effects.FlutedGlass
import com.matrix.prismalfx.effects.FrostedEdge
import com.matrix.prismalfx.effects.FrostedSweep
import com.matrix.prismalfx.effects.GlassBlocks
import com.matrix.prismalfx.effects.GlassPress
import com.matrix.prismalfx.effects.GlassSheen
import com.matrix.prismalfx.effects.GravityWell
import com.matrix.prismalfx.effects.HeatHaze
import com.matrix.prismalfx.effects.Holofoil
import com.matrix.prismalfx.effects.InkBloom
import com.matrix.prismalfx.effects.Jelly
import com.matrix.prismalfx.effects.LavaLamp
import com.matrix.prismalfx.effects.LiquidFill
import com.matrix.prismalfx.effects.LiquidLens
import com.matrix.prismalfx.effects.LiquidReveal
import com.matrix.prismalfx.effects.LiquidRim
import com.matrix.prismalfx.effects.MeltDown
import com.matrix.prismalfx.effects.PondRipples
import com.matrix.prismalfx.effects.PrismSplit
import com.matrix.prismalfx.effects.RainOnGlass
import com.matrix.prismalfx.effects.ScanBeam
import com.matrix.prismalfx.effects.Shockwave
import com.matrix.prismalfx.effects.Splash
import com.matrix.prismalfx.effects.Spotlight
import com.matrix.prismalfx.effects.TideWash
import com.matrix.prismalfx.effects.TouchRipple
import com.matrix.prismalfx.effects.Underwater
import com.matrix.prismalfx.effects.Vortex
import com.matrix.prismalfx.effects.liquidTransition
import com.matrix.prismalfx.followLiquid
import com.matrix.prismalfx.followWipe
import com.matrix.prismalfx.rememberPrismalFxState
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlassEffectProvider
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.components.LocalPrismalParentGlassLayer
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.styropyr0.prismal.components.PrismalGlassButton
import com.styropyr0.prismal.components.PrismalGlassSlider
import com.styropyr0.prismal.components.PrismalGlassToggle
import com.styropyr0.prismal.components.PrismalHorizontalSelector
import com.styropyr0.prismal.drawPlainPrismalGlass
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.Font
import prismalfxagsl.shared.generated.resources.Res
import prismalfxagsl.shared.generated.resources.inter_400
import prismalfxagsl.shared.generated.resources.inter_500
import prismalfxagsl.shared.generated.resources.inter_600
import prismalfxagsl.shared.generated.resources.inter_700

/** What the gallery controls feed into an effect. */
private class DemoParams(val intensity: Float, val colors: List<Color>, val point: FxPoint?)

/**
 * One gallery entry.
 *
 * @param touch what touching and dragging on the screen does.
 * @param trailSpacing for [Touch.Trail], how far the finger travels between two plays of the effect.
 * @param holdAt for [Touch.Hold], the progress at which the effect waits while the finger is down.
 */
private class Demo(
    val name: String,
    val hint: String,
    val touch: Touch = Touch.None,
    val trailSpacing: Dp = 40.dp,
    val holdAt: Float = 0.5f,
    val build: (DemoParams) -> PrismalEffect,
) {
    enum class Touch {
        None,

        /** Plays the effect again wherever the screen is touched. */
        Replay,

        /** Plays the effect at the touch and again along the path of a drag, like a finger through water. */
        Trail,

        /** Plays the effect at the touch, holds it at its peak under the finger, and lets it finish on release. */
        Hold,

        /** A body of liquid that follows the finger with inertia. */
        Liquid,

        /** The finger wipes fog off the glass. */
        Wipe,

        /** The height of the finger sets a level. */
        Level,
    }
}

private enum class TouchPhase { Down, Move, Up }

private class Palette(val name: String, val colors: List<Color>)

private val Palettes = listOf(
    Palette("Prismal", listOf(PrismalColors.Cyan, PrismalColors.Violet, PrismalColors.Pink, PrismalColors.Amber)),
    Palette("Lagoon", listOf(PrismalColors.Mint, PrismalColors.Cyan, Color(0xFF5B8CFF), Color(0xFF2EE6C5))),
    Palette("Ember", listOf(Color(0xFFFF8A3D), Color(0xFFFF4D6D), Color(0xFFFFD166), Color(0xFFFF5EA8))),
    Palette("Ice", listOf(Color.White, PrismalColors.Ice, Color(0xFFBFD9FF), Color.White)),
)

private val Demos = listOf(
    Demo("Aurora Edge", "Assistant invoke. Runs until stopped.") {
        AuroraEdge(colors = it.colors, intensity = it.intensity)
    },
    Demo("Liquid Rim", "Listening state. Runs until stopped.") {
        LiquidRim(tint = it.colors[0].copy(alpha = 0.2f), intensity = it.intensity)
    },
    Demo("Breathing Halo", "Idle state. Runs until stopped.") {
        BreathingHalo(color = it.colors[1], secondaryColor = it.colors[0], intensity = it.intensity)
    },
    Demo("Edge Comet", "Notification. Plays once.") {
        EdgeComet(tailColor = it.colors[0], intensity = it.intensity)
    },
    Demo("Caustic Drift", "Ambient light. Runs until stopped.") {
        CausticDrift(color = it.colors[0].copy(alpha = 1f), intensity = it.intensity)
    },
    Demo("Charge Ripple", "Charger connected. Touch, or drag to trail waves.", Demo.Touch.Trail, trailSpacing = 84.dp) {
        ChargeRipple(
            origin = it.point ?: FxPoint.BottomCenter,
            color = it.colors[0],
            farColor = it.colors[1],
            intensity = it.intensity,
        )
    },
    Demo("Touch Ripple", "Touch, or drag a finger through the water.", Demo.Touch.Trail, trailSpacing = 30.dp) {
        TouchRipple(origin = it.point ?: FxPoint.Center, color = it.colors[0], intensity = it.intensity)
    },
    Demo("Shockwave", "Send or confirm. Touch, or drag to trail blasts.", Demo.Touch.Trail, trailSpacing = 96.dp) {
        Shockwave(origin = it.point ?: FxPoint.Center, color = it.colors[0], intensity = it.intensity)
    },
    Demo("Liquid Fill", "Charging level. Drag up and down to set it.", Demo.Touch.Level) {
        LiquidFill(
            level = it.point?.let { p -> if (p.isFraction) 1f - p.y else 0.6f } ?: 0.6f,
            color = it.colors[0],
            deepColor = it.colors[1],
            intensity = it.intensity,
        )
    },
    Demo("Rain on Glass", "Ambient weather. Runs until stopped.") {
        RainOnGlass(fogColor = it.colors[0], intensity = it.intensity)
    },
    Demo("Liquid Lens", "Drag it: it lags, stretches and wobbles like liquid.", Demo.Touch.Liquid) {
        LiquidLens(
            center = it.point ?: FxPoint.Center,
            tint = it.colors[0].copy(alpha = 0.25f),
            intensity = it.intensity,
        )
    },
    Demo("Prism Split", "Unlock or mode change. Hold and drag the split.", Demo.Touch.Hold, holdAt = 0.14f) {
        PrismSplit(origin = it.point ?: FxPoint.Center, intensity = it.intensity)
    },
    Demo("Glass Sheen", "Success or refresh. Plays once.") {
        GlassSheen(color = it.colors[3], intensity = it.intensity)
    },
    Demo("Frosted Sweep", "Transition wipe. Plays once.") {
        FrostedSweep(tint = it.colors[0].copy(alpha = 0.22f), intensity = it.intensity)
    },
    Demo("Condensation", "Lock or focus mode. Wipe the fog with a finger.", Demo.Touch.Wipe) {
        Condensation(
            fog = it.colors[0].copy(alpha = 0.4f),
            intensity = it.intensity,
        )
    },
    Demo("Crystal Facets", "Theme switch. Plays once; scrub to hold it.") {
        CrystalFacets(tint = it.colors[0].copy(alpha = 0.5f), intensity = it.intensity)
    },
    Demo("Blob Merge", "Overlay entry. Drag the orb: it strings out and re-merges.", Demo.Touch.Liquid) {
        BlobMerge(center = it.point ?: FxPoint.Center, colors = it.colors, intensity = it.intensity)
    },
    Demo("Vortex", "Delete or close. Hold and drag the whirlpool.", Demo.Touch.Hold, holdAt = 0.5f) {
        Vortex(center = it.point ?: FxPoint.Center, color = it.colors[0].copy(alpha = 0.8f), intensity = it.intensity)
    },
    Demo("Liquid Reveal", "Screen transition. Touch to set where it opens.", Demo.Touch.Replay) {
        LiquidReveal(origin = it.point ?: FxPoint.Center, lipColor = it.colors[0], intensity = it.intensity)
    },
    Demo("Bubble Rise", "Fully charged. Plays for five seconds.") {
        BubbleRise(tint = it.colors[0].copy(alpha = 0.35f), intensity = it.intensity)
    },
    Demo("Edge Pulse", "Unlock or plug in. Touch to set where it starts.", Demo.Touch.Replay) {
        EdgePulse(origin = it.point ?: FxPoint.BottomCenter, color = it.colors[0], endColor = it.colors[1], intensity = it.intensity)
    },
    Demo("Edge Sparkle", "Success or reward. Runs until stopped.") {
        EdgeSparkle(colors = it.colors, intensity = it.intensity)
    },
    Demo("Scan Beam", "Scanning or search. Plays once.") {
        ScanBeam(color = it.colors[0], intensity = it.intensity)
    },
    Demo("Spotlight", "Onboarding focus. Drag the pool of light.", Demo.Touch.Liquid) {
        Spotlight(center = it.point ?: FxPoint.Center, intensity = it.intensity)
    },
    Demo("Holofoil", "Premium card sheen. Drag to tilt the foil.", Demo.Touch.Level) {
        Holofoil(
            tilt = it.point?.takeIf { p -> p.isFraction }?.let { p -> Offset(p.x * 2f - 1f, p.y * 2f - 1f) } ?: Offset.Zero,
            intensity = it.intensity,
        )
    },
    Demo("Splash", "Like or drop. Touch, or drag to splash along.", Demo.Touch.Trail, trailSpacing = 90.dp) {
        Splash(origin = it.point ?: FxPoint.Center, color = it.colors[0], intensity = it.intensity)
    },
    Demo("Pond Ripples", "Ambient rain on a pond. Runs until stopped.") {
        PondRipples(color = it.colors[0], intensity = it.intensity)
    },
    Demo("Underwater", "Focus or sleep mode. Runs until stopped.") {
        Underwater(intensity = it.intensity)
    },
    Demo("Tide Wash", "Refresh or clear. Plays once.") {
        TideWash(intensity = it.intensity)
    },
    Demo("Heat Haze", "Warning or fast charge. Runs until stopped.") {
        HeatHaze(intensity = it.intensity)
    },
    Demo("Fluted Glass", "Privacy screen. Runs until stopped.") {
        FlutedGlass(tint = it.colors[0].copy(alpha = 0.12f), intensity = it.intensity)
    },
    Demo("Glass Blocks", "Layout change. Plays once; scrub to hold it.") {
        GlassBlocks(tint = it.colors[0].copy(alpha = 0.2f), intensity = it.intensity)
    },
    Demo("Cracked Glass", "Error or hard hit. Touch to break it there.", Demo.Touch.Replay) {
        CrackedGlass(origin = it.point ?: FxPoint.Center, intensity = it.intensity)
    },
    Demo("Frosted Edge", "Focus or reading frame. Runs until stopped.") {
        FrostedEdge(tint = it.colors[0].copy(alpha = 0.14f), intensity = it.intensity)
    },
    Demo("Glass Press", "Press and hold. Drag the dent around.", Demo.Touch.Liquid) {
        GlassPress(center = it.point ?: FxPoint.Center, intensity = it.intensity)
    },
    Demo("Jelly", "Playful feedback. Touch to poke it.", Demo.Touch.Replay) {
        Jelly(origin = it.point ?: FxPoint.Center, color = it.colors[0].copy(alpha = 0.5f), intensity = it.intensity)
    },
    Demo("Melt Down", "Delete or game over. Plays once.") {
        MeltDown(intensity = it.intensity)
    },
    Demo("Ink Bloom", "Mark or mode change. Touch, or drag to trail ink.", Demo.Touch.Trail, trailSpacing = 120.dp) {
        InkBloom(origin = it.point ?: FxPoint.Center, color = it.colors[1], intensity = it.intensity)
    },
    Demo("Lava Lamp", "Ambient or music. Runs until stopped.") {
        LavaLamp(colors = it.colors, intensity = it.intensity)
    },
    Demo("Gravity Well", "Absorb or delete. Drag the black hole.", Demo.Touch.Liquid) {
        GravityWell(center = it.point ?: FxPoint.Center, color = it.colors[3], intensity = it.intensity)
    },
)

@Composable
@Preview
fun App() = Gallery()

/**
 * The effect gallery. [initialDemo] is the index of the effect that is selected first. [fixedTime] freezes
 * the clock, which keeps rendered pictures comparable; by default it shows the real time.
 */
@Composable
fun Gallery(initialDemo: Int = 0, fixedTime: WallTime? = null) {
    run {
        val fx = rememberPrismalFxState()
        val scope = rememberCoroutineScope()
        val density = LocalDensity.current
        var index by remember { mutableIntStateOf(initialDemo.coerceIn(0, Demos.lastIndex)) }
        var intensity by remember { mutableFloatStateOf(1f) }
        var speed by remember { mutableFloatStateOf(1f) }
        var palette by remember { mutableIntStateOf(0) }
        var point by remember { mutableStateOf<FxPoint?>(null) }
        // Where the finger is while it is on the screen, in pixels. The physics reads it every frame.
        var finger by remember { mutableStateOf<Offset?>(null) }
        var lastTrail by remember { mutableStateOf(Offset.Zero) }
        var handle by remember { mutableStateOf<PrismalFxHandle?>(null) }
        var scrub by remember { mutableFloatStateOf(0f) }
        var fallback by remember { mutableStateOf(false) }
        var page by remember { mutableIntStateOf(0) }
        var time by remember { mutableStateOf(fixedTime ?: currentWallTime()) }
        if (fixedTime == null) {
            LaunchedEffect(Unit) {
                while (true) {
                    delay(1000)
                    time = currentWallTime()
                }
            }
        }
        var background by remember { mutableStateOf<ImageBitmap?>(null) }
        val pickBackground = rememberImagePicker { background = it }
        val backdrop = rememberPrismalGlassLayer()
        var expanded by remember { mutableStateOf(true) }
        var section by remember { mutableIntStateOf(0) }

        val demo = Demos[index]
        val group = Groups.indexOfFirst { index in it.demos }
        // The tab bar keeps its droplet state per lambda instance, so it gets one stable lambda that reads
        // the current family, instead of a new lambda on every recomposition.
        val groupState = rememberUpdatedState(group)
        val selectedTab = remember { { groupState.value } }
        val active = handle?.isActive == true
        val runsUntilStopped = handle?.effect?.timing?.isInfinite == true

        // Every effect has its own blur, so the sliders start from the selected effect's defaults.
        fun defaults(i: Int) = Demos[i].build(DemoParams(1f, Palettes[palette].colors, null))
        var blur by remember { mutableFloatStateOf(defaults(index).blur.value) }
        var coverage by remember { mutableFloatStateOf(defaults(index).blurCoverage) }
        var chroma by remember { mutableFloatStateOf(defaults(index).chromaticAberration) }

        fun build(at: FxPoint? = point) =
            demo.build(DemoParams(intensity, Palettes[palette].colors, at)).withBlur(blur.dp, coverage)
                .withChromaticAberration(chroma)

        fun select(i: Int) {
            handle?.stop()
            handle = null
            point = null
            finger = null
            scrub = 0f
            index = i
            blur = defaults(i).blur.value
            coverage = defaults(i).blurCoverage
            chroma = defaults(i).chromaticAberration
        }

        fun start(at: FxPoint? = point) {
            handle?.cancel()
            val effect = build(at)
            if (effect is LiquidReveal) {
                // The transition helper plays the cover and the reveal itself.
                handle = null
                scope.launch { fx.liquidTransition(effect) { page++ } }
            } else {
                handle = fx.play(effect).also { it.speed = speed }
            }
        }

        // Push control changes into the running effect. What the physics owns (where a liquid body is and
        // how it is deformed, which parts of the fog are wiped) is kept from the effect as it is now.
        LaunchedEffect(intensity, palette, point, blur, coverage, chroma) {
            val running = handle?.takeIf { it.isActive } ?: return@LaunchedEffect
            val current = running.effect
            val next = build()
            running.update(
                when {
                    current is LiquidShape && next is LiquidShape -> next.moved(current.center, current.motion)
                    current is Condensation && next is Condensation -> next.copy(clearSpots = current.clearSpots)
                    else -> next
                },
            )
        }
        LaunchedEffect(speed, handle) { handle?.speed = speed }

        // The physics of the effects that are dragged. Each runs for as long as its effect is on screen.
        LaunchedEffect(handle) {
            val running = handle ?: return@LaunchedEffect
            when (demo.touch) {
                Demo.Touch.Liquid -> running.followLiquid { finger }
                Demo.Touch.Wipe -> running.followWipe { finger }
                else -> Unit
            }
        }
        // An effect that is held waits at its peak for as long as the finger is down.
        LaunchedEffect(handle, finger != null) {
            val running = handle ?: return@LaunchedEffect
            if (demo.touch == Demo.Touch.Hold && finger != null) {
                snapshotFlow { !running.isActive || running.progress >= demo.holdAt }.first { it }
                if (running.isActive) running.pause()
            }
        }

        val onTouch: (Offset, Offset, TouchPhase) -> Unit by rememberUpdatedState { position, size, phase ->
            val isDown = phase == TouchPhase.Down
            finger = if (phase == TouchPhase.Up) null else position
            when (demo.touch) {
                Demo.Touch.None -> Unit
                Demo.Touch.Replay -> if (isDown) {
                    val at = FxPoint.px(position)
                    point = at
                    start(at)
                }
                Demo.Touch.Trail -> {
                    val spacing = demo.trailSpacing.value * density.density
                    if (isDown || (phase == TouchPhase.Move && (position - lastTrail).getDistance() >= spacing)) {
                        lastTrail = position
                        val at = FxPoint.px(position)
                        point = at
                        // Along a drag the earlier plays are left to finish, so they overlap into a wake.
                        if (isDown) start(at) else handle = fx.play(build(at)).also { it.speed = speed }
                    }
                }
                Demo.Touch.Hold -> when (phase) {
                    TouchPhase.Down -> {
                        val at = FxPoint.px(position)
                        point = at
                        start(at)
                    }
                    TouchPhase.Move -> point = FxPoint.px(position)
                    TouchPhase.Up -> handle?.resume()
                }
                // The body appears under the first touch; after that the physics carries it to the finger.
                Demo.Touch.Liquid -> if (isDown && !active) {
                    val at = FxPoint.px(position)
                    point = at
                    start(at)
                }
                Demo.Touch.Wipe -> if (isDown && !active) start()
                Demo.Touch.Level -> if (phase != TouchPhase.Up) {
                    val at = FxPoint.fraction(position.x / size.x, position.y / size.y)
                    point = at
                    if (isDown && !active) start(at)
                }
            }
        }

        PrismalFxHost(fx, Modifier.fillMaxSize(), forceFallback = fallback) {
            DemoScreen(
                page,
                background,
                time,
                Modifier
                    .fillMaxSize()
                    // Recorded so the glass controls on top can refract it.
                    .prismalGlassLayer(backdrop)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val bounds = Offset(size.width.toFloat(), size.height.toFloat())
                            val down = awaitFirstDown(requireUnconsumed = false)
                            onTouch(down.position, bounds, TouchPhase.Down)
                            var last = down.position
                            do {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull()
                                if (change != null && change.pressed) {
                                    last = change.position
                                    onTouch(last, bounds, TouchPhase.Move)
                                }
                            } while (event.changes.any { it.pressed })
                            onTouch(last, bounds, TouchPhase.Up)
                        }
                    },
            )

            // Floating controls, laid out like an iOS sheet over a glass tab bar.
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    // Touches on the controls must not reach the demo screen underneath.
                    .pointerInput(Unit) {},
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassSheet(backdrop, Modifier.fillMaxWidth()) {
                    Column(Modifier.animateContentSize().padding(horizontal = 16.dp).padding(bottom = 14.dp)) {
                        Grabber(onToggle = { expanded = !expanded }, onDragged = { down -> expanded = !down })

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(demo.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(demo.hint, color = SecondaryLabel, fontSize = 13.sp, maxLines = 1)
                            }
                            RoundButton(backdrop, onClick = { handle?.let { if (it.isPaused) it.resume() else it.pause() } }) {
                                Glyph(if (handle?.isPaused == true) GlyphKind.Play else GlyphKind.Pause, dimmed = !active)
                            }
                            RoundButton(
                                backdrop,
                                tint = SystemBlue,
                                onClick = { if (active && runsUntilStopped) handle?.stop() else start() },
                            ) {
                                Glyph(if (active && runsUntilStopped) GlyphKind.Stop else GlyphKind.Play)
                            }
                        }

                        // Scroll or tap to bring an effect under the glass droplet.
                        key(group) {
                            PrismalHorizontalSelector(
                                itemCount = Groups[group].demos.size,
                                selectedIndex = Groups[group].demos.indexOf(index).coerceAtLeast(0),
                                onSelected = { n -> Groups[group].demos.getOrNull(n)?.let { if (it != index) select(it) } },
                                backdrop = backdrop,
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                chromaticAberration = 0.3f,
                            ) { n, focus ->
                                // As in the iOS camera, the label turns yellow as it slides under the droplet.
                                val inside = ((focus - 0.72f) / 0.2f).coerceIn(0f, 1f)
                                Text(
                                    Demos[Groups[group].demos[n]].name,
                                    color = lerp(Color.White, SelectorYellow, inside),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (expanded) {
                            // The same glass tab bar as at the bottom of the screen, at two thirds of its size.
                            // It is shrunk through the density, so every measure in it scales and its glass
                            // still samples what is really behind it, which a scaled layer would not.
                            // The bar washes itself with white in the light theme, which glares on this dark sheet.
                            DarkAppearance {
                                CompositionLocalProvider(
                                    LocalDensity provides Density(density.density * MiniTabsScale, density.fontScale),
                                ) {
                                    PrismalGlassBottomTabs(
                                        selectedTabIndex = { section },
                                        onTabSelected = { section = it },
                                        // This bar takes no notice of the glass it sits in, so it is handed the
                                        // sheet itself to bend, where the other controls find it on their own.
                                        backdrop = LocalPrismalParentGlassLayer.current ?: backdrop,
                                        tabsCount = Sections.size,
                                        // Narrower than the sheet, and centred in it.
                                        modifier = Modifier
                                            .padding(top = 20.dp, bottom = 14.dp)
                                            .fillMaxWidth()
                                            .wrapContentWidth()
                                            .width(MiniTabsWidth),
                                        dropletContentTint = SelectorYellow,
                                    ) {
                                        Sections.forEachIndexed { i, name ->
                                            PrismalGlassBottomTab(onClick = { section = i }) {
                                                Text(name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                            InsetGroup {
                                when (section) {
                                    0 -> {
                                        SliderRow("Intensity", backdrop, { intensity }, 0f..2f, percent(intensity)) { intensity = it }
                                        SliderRow("Speed", backdrop, { speed }, 0.1f..3f, "${tenths(speed)}×") { speed = it }
                                        SliderRow("Scrub", backdrop, { scrub }, 0f..1f, percent(scrub)) { value ->
                                            // Scrubbing takes the effect off its clock and drives it by hand.
                                            scrub = value
                                            val current = handle?.takeIf { it.isActive }
                                                ?: fx.play(build(), paused = true).also { handle = it }
                                            current.pause()
                                            current.seek(value)
                                        }
                                    }
                                    1 -> {
                                        SliderRow("Blur", backdrop, { blur }, 0f..40f, "${blur.roundToInt()} pt") { blur = it }
                                        SliderRow("Reach", backdrop, { coverage }, 0f..1f, percent(coverage)) { coverage = it }
                                        SliderRow("Fringe", backdrop, { chroma }, 0f..1.5f, percent(chroma)) { chroma = it }
                                    }
                                    else -> {
                                        Row(Modifier.height(RowHeight).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Colours", Modifier.weight(1f), fontSize = 16.sp)
                                            Palettes.forEachIndexed { i, item ->
                                                Swatch(item.colors, selected = i == palette) { palette = i }
                                            }
                                        }
                                        Row(Modifier.height(RowHeight).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Wallpaper", Modifier.weight(1f), fontSize = 16.sp)
                                            if (background != null) {
                                                TextButton("Remove", color = SystemRed) { background = null }
                                                Spacer(Modifier.width(18.dp))
                                            }
                                            TextButton("Choose Photo", onClick = pickBackground)
                                        }
                                        Row(Modifier.height(RowHeight).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("Android 12 Look", Modifier.weight(1f), fontSize = 16.sp)
                                            PrismalGlassToggle(selected = { fallback }, onSelect = { fallback = it }, backdrop = backdrop)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PrismalGlassBottomTabs(
                    selectedTabIndex = selectedTab,
                    onTabSelected = { g -> if (g != group) select(Groups[g].demos.first()) },
                    backdrop = backdrop,
                    tabsCount = Groups.size,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Groups.forEachIndexed { g, item ->
                        PrismalGlassBottomTab(onClick = { if (g != group) select(Groups[g].demos.first()) }) {
                            Glyph(item.glyph, filled = g == group)
                            Text(item.name, Modifier.padding(top = 3.dp), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

/** The effect families, shown as tabs. [demos] are indices into [Demos]. */
private class EffectGroup(val name: String, val glyph: GlyphKind, val demos: List<Int>)

private val Groups = listOf(
    EffectGroup("Edge", GlyphKind.Edge, listOf(0, 1, 2, 3, 20, 21, 22, 23)),
    EffectGroup("Ripple", GlyphKind.Ripple, listOf(5, 6, 7, 25, 26, 35)),
    EffectGroup("Water", GlyphKind.Drop, listOf(8, 9, 4, 27, 28, 29, 36)),
    EffectGroup("Glass", GlyphKind.Lens, listOf(10, 11, 12, 13, 14, 15, 30, 31, 32, 33, 24, 34)),
    EffectGroup("Liquid", GlyphKind.Bubbles, listOf(16, 17, 18, 19, 37, 38, 39)),
)

private val SheetShape = PrismalRoundedRectangle(30.dp)
private val GroupShape = PrismalRoundedRectangle(18.dp)
private val RowHeight = 46.dp

// iOS system colours for a dark surface.
private val SystemBlue = Color(0xFF0A84FF)
private val SystemRed = Color(0xFFFF453A)
private val SelectorYellow = Color(0xFFFFD60A)
private val SecondaryLabel = Color(0x99EBEBF5)
private val SeparatorColor = Color(0xA6545458)

private fun percent(value: Float): String = "${(value * 100f).roundToInt()}%"

private fun tenths(value: Float): String {
    val n = (value * 10f).roundToInt()
    return "${n / 10}.${n % 10}"
}

/** The handle at the top of the sheet: tap it, or drag it up or down, to show or hide the controls. */
@Composable
private fun Grabber(onToggle: () -> Unit, onDragged: (down: Boolean) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) { detectTapGestures { onToggle() } }
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (abs(total) > 12.dp.toPx()) onDragged(total > 0f) },
                ) { _, amount -> total += amount }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp, 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
    }
}

private val Sections = listOf("Effect", "Optics", "Display")

private const val MiniTabsScale = 0.66f

/** Width of the small tab bar, in its own shrunken measure: about 220 dp on screen. */
private val MiniTabsWidth = 330.dp

@Composable
private fun RoundButton(
    backdrop: PrismalBackdrop,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    PrismalGlassButton(
        onClick = onClick,
        backdrop = backdrop,
        modifier = Modifier.width(44.dp),
        height = 44.dp,
        tint = tint,
        tintAlpha = 0.85f,
        contentPadding = PaddingValues(0.dp),
    ) { content() }
}

/** A plain coloured text button, as in iOS lists. */
@Composable
private fun TextButton(label: String, color: Color = SystemBlue, onClick: () -> Unit) {
    val action by rememberUpdatedState(onClick)
    Text(
        label,
        Modifier.pointerInput(Unit) { detectTapGestures { action() } }.padding(vertical = 10.dp),
        color = color,
        fontSize = 16.sp,
    )
}

/**
 * An inset grouped list, like a section of an iOS settings screen.
 *
 * Its background is part of what the sliders and toggles inside it sit on, so it is drawn as a glass
 * surface nested in the sheet: it shows the sheet under it unchanged, adds its fill and separators, and
 * hands the result down as the layer its controls bend. A fill drawn as ordinary content would be missing
 * from that layer, and a thumb would then show the bare sheet through it.
 *
 * Every row has to be [RowHeight] tall, because the separators are drawn at that spacing.
 */
@Composable
private fun InsetGroup(content: @Composable ColumnScope.() -> Unit) {
    val sheet = LocalPrismalParentGlassLayer.current
    val base = Modifier.padding(top = 12.dp).fillMaxWidth()
    if (sheet == null) {
        Column(base.clip(GroupShape).drawBehind(DrawGroupSurface), content = content)
        return
    }
    val surface = rememberPrismalGlassLayer()
    Column(
        base.drawPlainPrismalGlass(
            backdrop = sheet,
            shape = { GroupShape },
            effects = NoGlassEffects,
            nestedGlassSource = surface,
            onDrawSurface = DrawGroupSurface,
        ),
    ) {
        CompositionLocalProvider(LocalPrismalParentGlassLayer provides surface) { content() }
    }
}

private val NoGlassEffects: PrismalGlassEffectProvider.() -> Unit = {}

/** The fill of an inset group and the hairlines between its rows. */
private val DrawGroupSurface: DrawScope.() -> Unit = {
    drawRect(Color.White.copy(alpha = 0.08f))
    val row = RowHeight.toPx()
    val inset = 16.dp.toPx()
    var y = row
    while (y < size.height - 1f) {
        drawLine(SeparatorColor, Offset(inset, y), Offset(size.width, y), 0.5.dp.toPx())
        y += row
    }
}

@Composable
private fun SliderRow(
    label: String,
    backdrop: PrismalBackdrop,
    value: () -> Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onChange: (Float) -> Unit,
) {
    Row(Modifier.height(RowHeight).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(78.dp), fontSize = 16.sp)
        PrismalGlassSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            visibilityThreshold = (range.endInclusive - range.start) / 500f,
            backdrop = backdrop,
            modifier = Modifier.weight(1f),
        )
        Text(valueText, Modifier.width(52.dp).padding(start = 12.dp), color = SecondaryLabel, fontSize = 14.sp, maxLines = 1)
    }
}

/** A palette choice: a disc of its colours with a ring around the selected one. */
@Composable
private fun Swatch(colors: List<Color>, selected: Boolean, onClick: () -> Unit) {
    val action by rememberUpdatedState(onClick)
    Box(
        Modifier
            .padding(start = 10.dp)
            .size(30.dp)
            .pointerInput(Unit) { detectTapGestures { action() } }
            .drawBehind {
                val r = size.minDimension / 2f
                drawCircle(Brush.sweepGradient(colors + colors.first()), r - 3.dp.toPx())
                if (selected) drawCircle(Color.White, r - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            },
    )
}

private enum class GlyphKind { Play, Pause, Stop, Edge, Ripple, Drop, Lens, Bubbles }

/**
 * Symbols drawn in the style of Apple's system icons: rounded shapes on a square grid, one even stroke
 * weight, and a filled form for the selected state. They are drawn here, so no icon font is needed.
 */
@Composable
private fun Glyph(kind: GlyphKind, dimmed: Boolean = false, filled: Boolean = false) {
    val color = Color.White.copy(alpha = if (dimmed) 0.35f else 1f)
    Box(
        Modifier.size(24.dp).drawBehind {
            val w = size.width
            val h = size.height
            val line = Stroke(w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun p(x: Float, y: Float) = Offset(w * x, h * y)
            when (kind) {
                // play.fill: a triangle with rounded corners.
                GlyphKind.Play -> {
                    val path = Path().apply {
                        moveTo(w * 0.36f, h * 0.27f)
                        lineTo(w * 0.74f, h * 0.5f)
                        lineTo(w * 0.36f, h * 0.73f)
                        close()
                    }
                    drawPath(path, color)
                    drawPath(path, color, style = Stroke(w * 0.12f, join = StrokeJoin.Round))
                }
                // pause.fill
                GlyphKind.Pause -> {
                    val bar = Size(w * 0.17f, h * 0.56f)
                    drawRoundRect(color, p(0.27f, 0.22f), bar, CornerRadius(w * 0.06f))
                    drawRoundRect(color, p(0.56f, 0.22f), bar, CornerRadius(w * 0.06f))
                }
                // stop.fill
                GlyphKind.Stop -> drawRoundRect(color, p(0.25f, 0.25f), Size(w * 0.5f, h * 0.5f), CornerRadius(w * 0.12f))
                // A phone outline with light along its edge: a thin frame, or a thick one when selected.
                GlyphKind.Edge -> {
                    val corner = CornerRadius(w * 0.2f)
                    if (filled) {
                        val frame = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRoundRect(RoundRect(w * 0.2f, h * 0.08f, w * 0.8f, h * 0.92f, corner))
                            addRoundRect(RoundRect(w * 0.36f, h * 0.24f, w * 0.64f, h * 0.76f, CornerRadius(w * 0.08f)))
                        }
                        drawPath(frame, color)
                    } else {
                        drawRoundRect(color, p(0.22f, 0.1f), Size(w * 0.56f, h * 0.8f), corner, style = line)
                        drawLine(color, p(0.43f, 0.22f), p(0.57f, 0.22f), line.width, StrokeCap.Round)
                    }
                }
                // A dot with two rings spreading from it.
                GlyphKind.Ripple -> {
                    val ring = if (filled) Stroke(w * 0.11f, cap = StrokeCap.Round) else line
                    drawCircle(color, w * (if (filled) 0.12f else 0.09f), p(0.5f, 0.5f))
                    drawCircle(color, w * 0.26f, p(0.5f, 0.5f), style = ring)
                    drawCircle(color.copy(alpha = color.alpha * 0.55f), w * 0.42f, p(0.5f, 0.5f), style = line)
                }
                // drop / drop.fill
                GlyphKind.Drop -> {
                    val path = Path().apply {
                        moveTo(w * 0.5f, h * 0.08f)
                        cubicTo(w * 0.5f, h * 0.26f, w * 0.82f, h * 0.44f, w * 0.82f, h * 0.63f)
                        cubicTo(w * 0.82f, h * 1.02f, w * 0.18f, h * 1.02f, w * 0.18f, h * 0.63f)
                        cubicTo(w * 0.18f, h * 0.44f, w * 0.5f, h * 0.26f, w * 0.5f, h * 0.08f)
                        close()
                    }
                    if (filled) drawPath(path, color)
                    drawPath(path, color, style = line)
                }
                // A glass lens: a circle with a highlight inside its upper left edge.
                GlyphKind.Lens -> {
                    if (filled) drawCircle(color.copy(alpha = color.alpha * 0.4f), w * 0.4f, p(0.5f, 0.5f))
                    drawCircle(color, w * 0.4f, p(0.5f, 0.5f), style = line)
                    drawArc(
                        color, 180f, 80f, false, p(0.26f, 0.26f), Size(w * 0.48f, h * 0.48f),
                        style = Stroke(w * 0.075f, cap = StrokeCap.Round),
                    )
                }
                // bubbles: three circles of different sizes.
                GlyphKind.Bubbles -> {
                    val style = if (filled) Fill else line
                    drawCircle(color, w * 0.25f, p(0.36f, 0.6f), style = style)
                    drawCircle(color, w * 0.17f, p(0.72f, 0.36f), style = style)
                    drawCircle(color, w * 0.09f, p(0.3f, 0.2f), style = style)
                    if (filled) {
                        drawCircle(color, w * 0.25f, p(0.36f, 0.6f), style = line)
                        drawCircle(color, w * 0.17f, p(0.72f, 0.36f), style = line)
                    }
                }
            }
        },
    )
}

/**
 * The floating sheet. It is glass over the wallpaper, and it hands its own finished surface down to the
 * controls inside it, so their droplets and thumbs bend the sheet they sit on instead of the wallpaper
 * far behind it.
 */
@Composable
private fun GlassSheet(backdrop: PrismalBackdrop, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val density = LocalDensity.current
    val surface = rememberPrismalGlassLayer()
    Box(
        modifier.drawPrismalGlass(
            backdrop = backdrop,
            shape = { SheetShape },
            effects = {
                applyPrismalGlassEffects(
                    density = density,
                    adaptiveLuminance = false,
                    luminance = 0.5f,
                    blurRadiusPx = with(density) { 22.dp.toPx() },
                    refractionHeightPx = 16f,
                    refractionAmountPx = 32f,
                )
            },
            nestedGlassSource = surface,
            onDrawSurface = { drawRect(SheetColor) },
        ),
    ) {
        CompositionLocalProvider(LocalPrismalParentGlassLayer provides surface) { content() }
    }
}

private val SheetColor = Color(0x991C1C1E)

private val Weekdays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
private val Months = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/** Colours of the built-in wallpapers: three for the sky, three for the shapes. One list per page. */
private val Wallpapers = listOf(
    listOf(Color(0xFF101A3A), Color(0xFF3A1B5C), Color(0xFF0E3B4A), Color(0xFFFF6B6B), Color(0xFF4CC9F0), Color(0xFFFFD166)),
    listOf(Color(0xFF3A0F2B), Color(0xFF7A2E1D), Color(0xFF1B1B4A), Color(0xFFFFD166), Color(0xFFF72585), Color(0xFF4361EE)),
    listOf(Color(0xFF07302E), Color(0xFF123E6B), Color(0xFF2A1250), Color(0xFF06D6A0), Color(0xFF7209B7), Color(0xFFFF9F1C)),
)

/**
 * A lock screen: a wallpaper with a clock on it. The wallpaper is the chosen photo, or a built-in one
 * with strong colour and hard edges so bending and colour fringing are easy to see.
 */
@Composable
private fun DemoScreen(page: Int, background: ImageBitmap?, time: WallTime, modifier: Modifier = Modifier) {
    val colors = Wallpapers[page % Wallpapers.size]
    Box(modifier.drawBehind { drawWallpaper(colors) }) {
        if (background != null) {
            Image(
                bitmap = background,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Column(
            Modifier.fillMaxWidth().safeDrawingPadding().padding(top = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "${Weekdays[time.weekday]}, ${Months[time.month]} ${time.day}",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "${time.hour}:${time.minute.toString().padStart(2, '0')}",
                color = Color.White,
                fontSize = 104.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun DrawScope.drawWallpaper(colors: List<Color>) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(colors.take(3)))
    // Soft light behind the shapes.
    val glow = Offset(w * 0.75f, h * 0.2f)
    drawCircle(Brush.radialGradient(listOf(colors[4].copy(alpha = 0.55f), Color.Transparent), glow, w * 0.9f), w * 0.9f, glow)
    // Three hard-edged discs, each lit from the upper left.
    fun disc(cx: Float, cy: Float, r: Float, color: Color) {
        val c = Offset(w * cx, h * cy)
        val light = Offset(c.x - r * 0.4f, c.y - r * 0.4f)
        drawCircle(Brush.radialGradient(listOf(lerp(color, Color.White, 0.35f), color, lerp(color, Color.Black, 0.45f)), light, r * 1.7f), r, c)
    }
    disc(0.2f, 0.52f, w * 0.34f, colors[3])
    disc(0.86f, 0.44f, w * 0.22f, colors[5])
    disc(0.62f, 0.7f, w * 0.42f, colors[4])
    // Thin rings give the glass fine lines to bend.
    for (i in 1..4) {
        drawCircle(Color.White.copy(alpha = 0.22f), w * (0.42f + 0.11f * i), Offset(w * 0.62f, h * 0.7f), style = Stroke(1.5.dp.toPx()))
    }
}

/**
 * The typeface of the gallery: Inter, the open typeface closest to the iOS system font, which itself may
 * not be shipped outside Apple's platforms.
 */
@Composable
private fun appFont(): FontFamily = FontFamily(
    Font(Res.font.inter_400, FontWeight.Normal),
    Font(Res.font.inter_500, FontWeight.Medium),
    Font(Res.font.inter_600, FontWeight.SemiBold),
    Font(Res.font.inter_700, FontWeight.Bold),
)

/** Plain text for the gallery, so the demo needs no design system beyond Prismal. */
@Composable
private fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text,
        modifier,
        TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = appFont(),
            // Large text is set a little tighter, as the iOS system font is.
            letterSpacing = if (fontSize.value >= 20f) (-0.02).em else 0.em,
        ),
        // Text that is limited to a number of lines ends in an ellipsis instead of being cut off.
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        maxLines = maxLines,
    )
}

# Prismal FX

Full-screen liquid glass effects for Compose Multiplatform (Android, iOS, desktop, web). One AGSL source
per effect runs on Android's `RuntimeShader` and on Skia everywhere else.

* [/prismalfx](./prismalfx) is the library: 40 effects, the host, and the playback controls.
* [/shared](./shared) is the demo gallery. Its controls come from the Prismal component library
  (`com.github.styropyr0:Prismal`, resolved from `mavenLocal()`), which is why the demo needs Android 7.1
  (minSdk 25), Compose Multiplatform 1.11.1 and a Java 25 toolchain for desktop. The library itself keeps
  minSdk 24. Real shaders need Android 13; older versions draw a light-only gradient stand-in.

## Using it

```kotlin
val fx = rememberPrismalFxState()

PrismalFxHost(fx, Modifier.fillMaxSize()) {
    AppContent()                       // everything in here is bent, lit and blurred by the effects
}

// Play, then control the running effect through its handle.
val handle = fx.play(ChargeRipple(origin = FxPoint.BottomCenter, color = Color.Green))
handle.pause(); handle.seek(0.5f); handle.resume(); handle.speed = 2f
handle.update<ChargeRipple> { it.copy(intensity = 0.6f) }
handle.stop()                          // fades out; cancel() removes it at once

// Declarative: runs while `listening` is true.
PrismalFxEffect(fx, LiquidRim(), active = listening)

// A ripple on every touch.
Modifier.prismalTouchFx(fx)
```

Every effect is an immutable data class. Each has its own parameters plus:

| Parameter | Meaning |
| --- | --- |
| `intensity` | Overall strength. 0 is invisible, 1 the designed look. |
| `timing` | `PrismalTiming`: duration, repeat, fade in and out, speed, hold at end. |
| `blur` | Radius of the effect's own blur; `0.dp` turns it off. |
| `blurCoverage` | How far that blur reaches from the edge of the effect's shape toward its centre, 0..1. |
| `chromaticAberration` | How far red and blue are pulled apart where the effect bends the content. 0 is clean, 1 a strong prism look. |

The blur belongs to each effect and stays inside its shape: Liquid Lens and the Blob Merge orb blur from
their rim toward the middle, Liquid Rim blurs from the edge of the water into its deep parts, the comet
leaves a fogged wake, Touch Ripple blurs back toward the touch point, Shockwave smears along its blast,
Vortex smears along its spin, Liquid Fill hazes with depth, Crystal Facets frosts a share of its facets.
`effect.withBlur(blur, coverage)` changes it on any effect, and `effect.withChromaticAberration(value)`
does the same for the colour fringing.

| Group | Effects |
| --- | --- |
| Edge and light | `AuroraEdge`, `LiquidRim`, `BreathingHalo`, `EdgeComet`, `CausticDrift`, `EdgePulse`, `EdgeSparkle`, `ScanBeam`, `Spotlight`, `Holofoil` |
| Ripple and water | `ChargeRipple`, `TouchRipple`, `Shockwave`, `LiquidFill`, `RainOnGlass`, `Splash`, `PondRipples`, `Underwater`, `TideWash`, `HeatHaze` |
| Glass | `LiquidLens`, `PrismSplit`, `GlassSheen`, `FrostedSweep`, `Condensation`, `CrystalFacets`, `FlutedGlass`, `GlassBlocks`, `CrackedGlass`, `FrostedEdge`, `GlassPress` |
| Liquid | `BlobMerge`, `Vortex`, `LiquidReveal` (and `liquidTransition`), `BubbleRise`, `Jelly`, `MeltDown`, `InkBloom`, `LavaLamp`, `GravityWell` |

### Following a finger

`LiquidLens`, `BlobMerge`, `Spotlight`, `GlassPress` and `GravityWell` are bodies of liquid (`LiquidShape`).
Driven by a spring, they lag behind the finger, stretch along their motion, overshoot and wobble to rest:

```kotlin
val handle = fx.play(LiquidLens())
LaunchedEffect(handle) {
    handle.followLiquid(stiffness = 18f, bounce = 0.5f) { fingerPosition } // null while nothing is touching
}
```

`handle.followWipe { fingerPosition }` does the same for `Condensation`: the finger wipes a path through
the fog, drops run down from it, and it mists over again. `LiquidBody` and `WipeTrail` are the physics
behind the two, for use on their own. For the one-shot effects with an `origin` (ripples, `Splash`,
`InkBloom`, `PrismSplit`, `Vortex`), play a new one along the drag, or pause one and move its origin.

`ShaderEffect(agsl)` runs your own AGSL with the same uniforms and helpers.

## Previews

`./gradlew :prismalfx:jvmTest -PfxPreviews=1` writes contact sheets of every effect to
`prismalfx/build/fx-previews`. Add `-PfxOnly=LiquidRim,RainOnGlass` for large frames of single effects.

---

This is a Kotlin Multiplatform project targeting Android, iOS, Web, Desktop (JVM).

* [/iosApp](./iosApp/iosApp) contains an iOS application. Even if you’re sharing your UI with Compose Multiplatform,
  you need this entry point for your iOS app. This is also where you should add SwiftUI code for your project.

* [/shared](./shared/src) is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - [commonMain](./shared/src/commonMain/kotlin) is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    the [iosMain](./shared/src/iosMain/kotlin) folder would be the right place for such calls.
    Similarly, if you want to edit the Desktop (JVM) specific part, the [jvmMain](./shared/src/jvmMain/kotlin)
    folder is the appropriate location.

### Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :androidApp:assembleDebug`
- Desktop app:
  - Hot reload: `./gradlew :desktopApp:hotRun --auto`
  - Standard run: `./gradlew :desktopApp:run`
- Web app:
  - Wasm target (faster, modern browsers): `./gradlew :webApp:wasmJsBrowserDevelopmentRun`
  - JS target (slower, supports older browsers): `./gradlew :webApp:jsBrowserDevelopmentRun`
- iOS app: open the [/iosApp](./iosApp) directory in Xcode and run it from there.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :shared:testAndroidHostTest`
- Desktop tests: `./gradlew :shared:jvmTest`
- Web tests:
  - Wasm target: `./gradlew :shared:wasmJsTest`
  - JS target: `./gradlew :shared:jsTest`
- iOS tests: `./gradlew :shared:iosSimulatorArm64Test`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html),
[Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/),
[Kotlin/Wasm](https://kotl.in/wasm/)…

We would appreciate your feedback on Compose/Web and Kotlin/Wasm in the public Slack channel [#compose-web](https://slack-chats.kotlinlang.org/c/compose-web).
If you face any issues, please report them on [YouTrack](https://youtrack.jetbrains.com/newIssue?project=CMP).

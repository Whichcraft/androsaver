# psysuals → AndroSaver Port Reference

## Current reference and registry

The `psysuals/` subtree matches upstream main
`ce702a3fba16192f5b50b47dc95a5b377b639533` (v3.28.0), imported from
`ebfe77c` with the squash-subtree workflow. It is reference source, not an
Android runtime dependency. Importing Python does not update Kotlin effects.

The Android registry contains 42 modes in upstream order. Mycelium was removed
in psysuals 3.24 and is removed here too; `VisualizerSelection.REPLACED` moves
a saved Mycelium selection to Yantra, as upstream does. Horizon, Caustics,
Lanterns, MandalaLoom and PrismTide follow ChromaWeave, then the 3.28 fields
HexLoom, MoireWeave and LotusBloom; Spectrum and Waterfall remain last. Since
3.29 NovaWeave follows Nova, SpiralWeave takes the place of the removed
Spiral (`REPLACED` moves a saved Spiral selection to it) and BranchesWeave
follows Branches. Android effect preferences are name-based, so the upstream
index-based settings migration is not needed, and `VisualizerSelection` adds
newly known modes to a saved selection.

## psysuals 3.29 ports

These changes were developed on Android and upstream together; the vendored
subtree is still 3.28.0 until 3.29.0 is imported.

- Registry: NovaWeave follows Nova, SpiralWeave replaces Spiral, BranchesWeave
  follows Branches. `SpiralMode` is deleted; `REPLACED` maps a saved Spiral
  selection to SpiralWeave, and the classical genre family uses SpiralWeave.
- `BranchesWeaveMode`: the upstream shader with `gl_FragColor` and a local
  named `fork`. Seven-fold sector fold, then six fork iterations; the even and
  odd fork rotations are computed on the CPU and passed as one `vec4`. Budgets
  1920x1080, 1280x720 above 1080p, plus the frame-time governor. Intensity
  range 0.15 to 1.40.
- MoireWeave: 1280x720 above 1080p and the governor, after 11.6 FPS was
  measured on the TV stick. Upstream gets the same large-screen budget.
- Cube: steady tumble about a quarter slower, beat kicks about a third
  softer, caps 0.055/0.06/0.035, size cap 1.25.
- TriFlux: the large triangles' spin follows the music (0.005 in silence, up
  to 0.042 with bass, mids and treble) and every beat rise adds a kick,
  capped at 0.06.
- Not ported because it is Android-only: the remote key mapping, the dev
  performance box and the session report.

## psysuals 3.26 ports

- Cube: constant spin near the pre-3.24 pace, kicks only on beat rises, caps
  0.03/0.03/0.02, slower satellites. Android keeps `motionScale` on all of it.
- Ferrofluid: spike clock about a third as fast, energy and sway smoothed,
  softer beat spring. Tunnel: gate stars fade only between depth 0.5 and 1.4.
- Nova: upstream `DEFAULT_GAIN` 0.6 (against the 0.7 default) becomes
  `BaseMode.beatGainScale` = 6/7. Since the 3.28 port it sets Nova's level-5
  gain in `Intensity`; Android saves one intensity level for all effects, not
  a per-mode gain that is reset on every switch.
- Magnetar: rebuilt as the source/sink pair on a dark sky. Particles are
  re-emitted at the source when absorbed, escaped or randomly (0.15 %); the
  emission speed and orbit follow smoothed bass. The bodies are drawn by the
  field shader at the frame's fade fraction (full on the first frame after a
  clear), so their brightness holds steady in the retained buffer. Android
  keeps 4 000 particles drawn as small additive quads.
- Bubbles: 200 at start, cap 260, fractional spawn rate with a backlog of 8.
  Aurora: per-ribbon thickness breathes within ±30 % on a 9 s LFO and
  smoothed mids. Chromatic: 0.7× growth, cubic fade, larger drops landing
  0.8 × maxR from the nearest live ripple, idle drops up to four rings; the
  Android cap stays nine. LiquidLight: glow 50 % with curve 2.0, decay 0.986,
  injections scaled by 0.18/0.22.
- ChromaWeave and MandalaLoom: `largeScreenFieldPixels` shades at most
  1280x720 on screens above 1080p (a third of the linear size at 4K), and the
  sparkle term is skipped off the threads.
- Not applicable: the frame governor coupling, the composer's alpha pass,
  the CPU field-engine scaling, the Bubbles sprite cache and FlowField's NumPy
  buffers and colour table (Android colours its particles with `GLDraw.hsl`).

## psysuals 3.25 ports

- `TunnelMode` is rebuilt as upstream: rings every 0.5 world units, side lines
  twisting with the ring index, colour bands and shards all sit at fixed path
  positions, and the camera looks along the path tangent and only moves
  forward at a smoothed speed between 1.5 and 3.6 units per second. Beats add
  a surge and a light pulse closing on the viewer; frames are fully repainted.
  Path distance is a `Double` so long sessions keep ring positions precise.
  pygame stroke widths are drawn as concentric one-pixel outlines.
- `FullscreenEffectMode.maxFieldPixels` mirrors `AnalyticField.MAX_GL_PIXELS`:
  ChromaWeave, MandalaLoom, PrismTide and the five 3.28 fields fill at most a 1920x1080 offscreen
  texture that is stretched over larger screens with linear filtering (a 4K
  TV draws a quarter of the pixels). If the framebuffer cannot be created the
  mode falls back to the full-size draw. Android has no frame governor, so the
  upstream `quality_scale` coupling (also added to Phason and Ferrofluid) has
  no Android equivalent and those two stay at full resolution.

## psysuals 3.28 ports

- Intensity is a level from 1 to 10 (`Intensity.kt`, upstream
  `effects/intensity.py`) with the upstream per-effect gain ranges. Upstream
  gains are relative to a default of 0.7; Android's audio path was tuned with
  a beat multiplier of 0.5 at that default, so the renderer applies
  `gain / 0.7 * 0.5`. Level 5 therefore behaves exactly as the former default
  (Low). Mid and treble are scaled by `sqrt(gain / default)` within 0.5–1.5.
  The level is saved under `visualizer_intensity_level`; a value saved by the
  former five-step `visualizer_intensity` setting is converted to its nearest
  level once (Off 1, Low 5, Medium 9, High 10, Max 10) and removed. The
  former Off setting (no beat reaction) no longer exists, as upstream. Android
  has no HUD, so the level is shown in Settings only.
- `SpiralWeaveMode`, `NovaWeaveMode`, `HexLoomMode`, `MoireWeaveMode` and
  `LotusBloomMode` carry the upstream shaders on `FullscreenEffectMode` with
  the same state updates; `BeatRing` mirrors `field_engine.BeatRing`. For
  GLSL ES 1.0, Nova Weave reads its `vec4` uniforms through a small selector
  function instead of indexing them, one Hex Loom local was renamed from
  `distance` and one Spiral Weave local from `near`. The NumPy fallbacks are
  desktop-only. The four layered fields also use the Android frame-time
  governor; Moire Weave does not, as upstream gives it the full budget.
- Cube: upstream spin drive, kicks, caps (0.075/0.085/0.05) and the 1.35 size
  cap; satellites orbit and turn about twice as fast. Their trail is redrawn
  each frame from 44 stored positions as opaque dim lines (a ribbon per corner
  and an echo cube every sixth position) in normal blending, so it does not
  pile up in the retained frame; the trail is dropped on a resize. Android
  keeps its own 14-frame echo of the main cubes.
- Magnetar: both bodies pulse with the beat. The body shader takes a size
  factor and a flare per body instead of scaling sprites. Because the bodies
  are blended into the retained frame at the fade fraction, the pulse appears
  a few frames softer than upstream.
- Synapse: the size aims at a target between 48 and 150 nodes that follows
  the smoothed energy; missing nodes sprout at 0.6 to 6 per second with a
  flash and a small ring at the parent, surplus nodes fade in 22 frames and
  retire about twice per second. The upstream treble-variable fix did not
  apply: the Kotlin code already used the treble level.
- Tesseract: 24 stored frames, eight echoes (every third frame) and a ribbon
  along every vertex path.

## psysuals 3.24 ports

- `MandalaLoomMode` and `PrismTideMode` carry the upstream field-engine shaders
  on `FullscreenEffectMode`, with the same state updates. Prism Tide's
  per-channel array became a running product for GLSL ES 1.0; its drift wraps
  at 40π, where every drift frequency completes whole periods. The shared
  Python field engine and the ChromaWeave CPU fallback are desktop-only.
- Yantra eases to 30 % speed in silence. Android has no shared `is_silent`
  flag, so `SilenceGate` applies the upstream thresholds and hysteresis to the
  render snapshot's waveform RMS and FFT mean.
- Cube: beat kicks on a damped, capped rotation and a beat-rise scale spring
  (cap 1.25); satellites draw without a trail. Android keeps its profile
  `motionScale` on all rotation, the 18/255 fade and the bounded main-cube echo.
  The upstream rotation is much livelier than the 3.20 port; check the inner
  cube on a device at default intensity.
- Tesseract: cleared every frame, zoomed to a 0.78 target extent, edges shaded
  and widened by 4-D depth, three echoes two frames apart. Android keeps its
  single hypercube (no presets) and small vertex dots.
- Ferrofluid: per-spike hash variation, spike clock, sway and rise-proportional
  kicks, in the shader and `advanceSpikes`.
- LiquidLight: dye decay 0.990 and a soft tone curve topping out at 70 %.
- Horizon: ride speed × 1.15.
- FlowField: particle count from a 360-row internal trail (25 000 on 16:9 at
  any size) and particle size scaled with the display.
- Not applicable: the desktop status-overlay switch, settings-pane keys and the
  CPU field-engine thread pool.

Desktop timings in the upstream changelog are not Android measurements.

## Corridor, Mobius and Chromatic ports

`CorridorMode.kt`, `MobiusMode.kt` and `ChromaticMode.kt` follow the psysuals
3.22 reworks. Corridor is a solid corridor of perspective panels painted far to
near, with ribs, gates, spectrum-driven wall bars, a ceiling strip, lane lines
and beat pulses; it repaints every frame and keeps no spark history. Mobius is
a depth-sorted, shaded ribbon that stands upright in the plane of the screen.
Chromatic draws each ripple as six contiguous spectral bands around one shared
outline. All three use filled quads through `GLDraw.polygon`; none allocates
while drawing.

## psysuals 3.23 and Caustics/Lanterns ports

- `HorizonMode`, `CausticsMode` and `LanternsMode` are native ports. Caustics
  evaluates the upstream height field's Hessian analytically in a GLES2 shader
  instead of a blurred 256-wide CPU grid; Lanterns draws its gradients as
  colour bands and its glow sprites as additive circles. All three use
  `EffectDynamics`, elapsed time and fixed pools.
- `SpectrumLevels` is the shared spectrum helper for Corridor and Horizon;
  non-finite bins read as silence.
- `AudioBandLevel` ports the 3.23 `BandLevel` mid/treble averages: seeded from
  the first second, held through pauses judged against the noise floor, quick
  catch-up after silence, ratio clipped to 0..6. Android still publishes the
  deviation (ratio − 1). The NaN-sample, DC-offset, device-switch and
  stalled-stream fixes concern desktop capture; the Visualizer API delivers
  8-bit mix data and owns its own lifecycle.
- Effect fixes: Magnetar and FlowField re-seed a small share of particles per
  frame (Magnetar also those at the core); ChromaWeave accumulates its weave
  phase; Butterflies keep their size over resize round trips; Bubbles caps
  swell and radius; Spectrum, Waterfall, Spiral, Bubbles and Aurora tolerate
  short, empty or non-finite input and very narrow surfaces.
- Not applicable: the GL rotation flip, CPU trail-fade resize, preset morph
  frames and uniform-location handling (GLES ignores location -1). FlowField's
  GL fade already reaches black.

## Standing Android adaptations

- GLES2 shaders, bloom and geometry replace pygame/ModernGL integration. Normal
  playback performs no framebuffer readback. Switching effects clears scene,
  bloom and presentation buffers; there is no outgoing-effect crossfade.
- `EffectDynamics` supplies bounded elapsed-time response for effects that use it;
  Auto/Laptop/TV profiles remain explicit. Do not assume every effect uses it.
- Keep the user-requested nine-ring Chromatic cap; upstream keeps seven. Drops
  land near a live ripple, as upstream since 3.26. Android uses 60 outline
  steps per ripple instead of 96 to bound the vertex count.
- LiquidLight is a native bounded dye simulation: a coarse velocity grid
  advects dye and heat with a semi-Lagrangian backtrace, beats inject
  vortices, and the grid is uploaded as a texture and shaded. It replaces the
  earlier analytic field, which read like Plasma and Phason. It is not the
  desktop fluid solver.
- Cymatica evaluates the Chladni plate per pixel in a GLES2 shader, so the
  nodal lines stay smooth instead of showing the shared field grid. The six
  mode weights and the descending sand grains match upstream.
- SlimeMold seeds its agents across the whole frame instead of a central blob,
  and its colour cycle follows the music faster. The simulation stays capped
  at 1080p; its 4K output does not imply full-4K simulation.
- Ferrofluid's peaks bounce on a spring driven by the beats and its skin
  carries a full spectrum instead of a single hue.
- Tunnel's ride speed and winding follow the music, with a beat kick that
  surges and settles (superseded by the 3.25 rebuild).
- Phason's wave directions and swell drift with the music; Tesseract keeps a
  bounded geometry trail like Cube.
- Persistence pulses its solids with the music and cycles its colours faster.
- Magnetar's bodies and particles share one retained level: the scene fades
  toward black and both are added into that buffer, the bodies scaled by the
  fade fraction so they do not accumulate (3.26; the 3.20 contour field is gone).
- Retain documented host tuning: FlowField's
  attraction/scatter, Fireworks' gain-aware launches and Lattice's center-out
  frequency assignment. Match behavior without discarding deliberate native limits.
  Lattice's center-out assignment was Android-only while the vendored upstream
  snapshot mapped bins from the left edge; upstream psysuals adopted the same
  mapping on its `dev` branch after 3.21.0.
- Kotlin and NumPy random sequences and rasterization need not match pixel for
  pixel. Desktop window controls, overlays, recipes and BPM adapters are separate
  from Android settings, audio permissions and lifecycle handling.

## Verification boundary

Android dev commit `41c5e659ef45d3899b117d858cb0c8198fd0a1fd` passed JVM tests and
API 29/35 emulator integration checks, then published dev 2.12.10 (391) in
[run 43310096483](https://github.com/Whichcraft/androsaver/actions/runs/43310096483).
The latest verified dev commit is `2e1d812` (2.21.0, 404): JVM tests, API 29/35
emulator integration and publication passed in
[run 52772578861](https://github.com/Whichcraft/androsaver/actions/runs/52772578861).
That covers the ports up to 3.28. The 3.29 ports have not been compiled or run
by CI yet. The optional FPS survey is skipped by default. Physical-stick
observations so far: MoireWeave ran at 11.6 FPS before its 3.29 budget change
(not re-measured), and Cube at the 3.28 tuning was too wild. Android builds run in GitHub Actions, not locally.

## Measuring the actual TV stick

### Quick check with the installed dev build

With **Show Performance Overlay** on, the dev visualizer displays mode, actual
viewport, intensity level and gain, smoothed frame time, FPS, vertex count and
bloom state. This is observed frame cadence, including
frame pacing; it is not an isolated GPU timer. Stable builds omit this overlay.

Select one effect instead of automatic rotation. Record the viewport and select
the same visual profile and bloom setting for before/after comparisons. Use the
same audio and intensity, warm up the stick, then observe several minutes of
silence and sustained music. Record typical FPS/frame time and visible stutters,
including whether performance drops as the stick warms. Repeat the comparison.
A 60 FPS frame budget is about 16.7 ms; 30 FPS is about 33.3 ms. The overlay's
smoothed average cannot establish p95 or expose every individual dropped frame.

### Repeatable render survey over ADB

The existing `VisualizerPerformanceIntegrationTest.reportAllModeFrameTimesAt1080p`
runs all 42 effects at 1920×1080 with synthetic audio, 32 warmup frames and 16
measured frames per effect. It synchronizes GL completion and reports renderer,
profile, bloom, median/p95/max milliseconds and uncapped FPS as `FPS_SURVEY`
lines. This is an offscreen render-throughput survey, not TV presentation FPS
or a sustained thermal test. Use `fpsSurvey=true` and `fpsProfile=tv`.

The stick can remain plugged into the TV. Connect a computer on the same LAN
using the stick's supported developer/ADB debugging option. Some devices offer
wireless pairing; others expose a vendor-specific network-debugging connection.
Use the address/port shown by the device and approve its authorization prompt.
See [Android's ADB connection guide](https://developer.android.com/tools/adb).

This survey requires a matching app APK and instrumentation-test APK, not just
the published release APK. Current CI uploads device reports, not these APKs.
Before running on the stick, prepare the paired APKs in GitHub Actions, preferably
with a separate benchmark application ID to preserve the installed app and its
settings. Confirm the installed runner with `adb shell pm list instrumentation`.
Run the selected test through `adb shell am instrument` with the arguments above
and collect `FPS_SURVEY` lines from logcat. See
[Android's instrumentation command guide](https://developer.android.com/studio/test/command-line).

For reliable before/after decisions, extend the survey beyond its current short
sample window and include a warmed-up on-screen run at the stick's actual
viewport. Software-emulator rankings and desktop results cannot substitute for
measurements on this hardware.

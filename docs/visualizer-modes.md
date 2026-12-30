# Visualizer Modes Reference

The vendored reference is psysuals main `ce702a3` (v3.28.0). The Kotlin/GLES
backport follows its 42 active modes. Morphogenesis, Mandelbox and Mycelium are
removed.
See the port notes for mobile simulation limits and desktop-only differences.

All modes extend `BaseMode` (`com.androsaver.visualizer.BaseMode`):
```kotlin
abstract fun draw(draw: GLDraw, audio: AudioData, tick: Int)
```

`AudioData` provides: `beat` (0–2, onset strength × the effect's intensity gain), `mid` (deviation above rolling avg for bins 20–99, ~860–4300 Hz; 0 at steady state, positive on peaks), `treble` (same for bins 100–255, ~4300–11000 Hz), `gain` (the beat multiplier of the current intensity level), `waveform[]`, `fft[]`.

Audio pipeline: Android `Visualizer` API → `AudioEngine` → 512-bin FFT → band extraction + beat detection → `AudioData` delivered at ~60 fps. Recent runtime backports also warm-start FFT smoothing/band averages, skip the first computed beat frame, and reset beat-detection state on stop to avoid startup phantom beats and unstable first-frame spikes.

**Effect Intensity setting** is a level from 1 to 10 (psysuals 3.28, `Intensity.kt`). The renderer turns the level into the active effect's own gain: level 5 is the effect's tuned default (beat × 0.5, as before; Nova × 0.43), levels 1 and 10 are the ends of the range measured upstream for that effect, and the levels are spaced geometrically. The gain multiplies `beat`; `mid` and `treble` are scaled by the square root of the gain relative to the default (0.5 to 1.5, exactly 1 at level 5). FFT values are not scaled.

---

## Mode List (in rotation order)

| # | Class | Display Name | Key Visual |
|---|-------|-------------|------------|
| 1 | `YantraMode` | Yantra | 7 concentric polygons (triangle→nonagon) with web + spokes |
| 2 | `CubeMode` | Cube | Nested wireframe cubes + 2 orbiting satellite cubes |
| 3 | `TriFluxMode` | TriFlux | Triangle mosaic wall — tiles pop to foreground on beat |
| 4 | `LissajousMode` | Lissajous | 3D trefoil knot, neon glow |
| 5 | `TunnelMode` | Tunnel | Forward-only ride through a curving tube; rings, lines and shards fixed along the path |
| 6 | `CorridorMode` | Corridor | First-person ride down a solid neon corridor with ribs, light bars and beat pulses |
| 7 | `NovaMode` | Nova | 7-fold mirror kaleidoscope waveform |
| 8 | `SpiralMode` | Spiral | 6-arm neon helix |
| 9 | `BubblesMode` | Bubbles | Rising translucent bubbles |
| 10 | `PlasmaMode` | Plasma | Full-screen sine-wave interference |
| 11 | `BranchesMode` | Branches | Recursive fractal lightning tree |
| 12 | `ButterfliesMode` | Butterflies | Neon butterfly pairs entering, orbiting, departing |
| 13 | `FlowFieldMode` | FlowField | 8 000–40 000 particles riding a sine/cosine noise field with bass gravity + treble scatter |
| 14 | `FireworksMode` | Fireworks | Firework rockets exploding into glowing embers |
| 15 | `AuroraMode` | Aurora | Northern Lights curtains — 5 sinusoidal ribbons, additive blend |
| 16 | `LatticeMode` | Lattice | Profile-based 22×14 Laptop / 14×9 TV crystal grid |
| 17 | `MagnetarMode` | Magnetar | Source/sink magnetar pair with 4 000 flowing particles |
| 18 | `SlimeMoldMode` | SlimeMold | Physarum-style agent simulation with adaptive-grid trail diffusion |
| 19 | `MobiusMode` | Mobius | Solid shaded Mobius ribbon, upright in the screen plane |
| 20 | `ChromaticMode` | Chromatic | Raindrop ripples with clean spectral rims |
| 21 | `PersistenceMode` | Persistence | Five rigid solids with smooth axis reversals and colour drift |
| 22 | `SynapseMode` | Synapse | Living 28–150-node graph whose size follows the music, with safe rewiring and traveling signals |
| 23 | `HeartbeatMode` | Heartbeat | Expanding morphing neon rings |
| 24 | `HyperbolicMode` | Hyperbolic | Connected sphere facets with hinged caps and shaded walls |
| 25 | `LiquidLightMode` | LiquidLight | Fluorescent semi-Lagrangian-like dye waves |
| 26 | `CymaticaMode` | Cymatica | Chladni-like nodal plate with drifting particles |
| 27 | `PhasonMode` | Phason | Quasiperiodic wave interference field |
| 28 | `TesseractMode` | Tesseract | Music-reactive 4-D hypercube rotating across multiple axes |
| 29 | `FerrofluidMode` | Ferrofluid | Metallic liquid envelope and sharp magnetic peaks |
| 30 | `ChromaWeaveMode` | ChromaWeave | Eightfold iridescent ribbons and breathing petals |
| 31 | `HorizonMode` | Horizon | Spectrum-shaped mountain ridges scrolling toward a sun |
| 32 | `CausticsMode` | Caustics | Caustic light net on the floor of a pool |
| 33 | `LanternsMode` | Lanterns | Paper lanterns rising over a dark lake |
| 34 | `MandalaLoomMode` | MandalaLoom | Woven sixfold rings travelling out of a log-polar tunnel |
| 35 | `PrismTideMode` | PrismTide | Caustic sea light split into red, green and blue seams |
| 36 | `SpiralWeaveMode` | SpiralWeave | Woven vortex of logarithmic spiral arms |
| 37 | `NovaWeaveMode` | NovaWeave | Sevenfold kaleidoscope of woven, music-shaped rings |
| 38 | `HexLoomMode` | HexLoom | Endless honeycomb of woven rosettes |
| 39 | `MoireWeaveMode` | MoireWeave | Two ring systems interlacing into moire fringes |
| 40 | `LotusBloomMode` | LotusBloom | Mandala of glass petals that opens with the bass |
| 41 | `BarsMode` | Spectrum | Log-spaced spectrum + waveform overlay |
| 42 | `WaterfallMode` | Waterfall | Scrolling time-frequency spectrogram |

Remote: **Channel +/−** and, by default, **←/→** cycle modes. **↑/↓** changes the intensity level (1–10). With Left/Right Buttons set to skip tracks, **←/→** send previous/next track to the music player instead; media keys always pass through to the player.
Auto-cycle: configurable interval (Off / 1 / 2 / 5 / 10 / 15 min). It rotates
through the enabled subset in registry order; Random mode chooses randomly
from that same subset. The current registry contains 42 active modes. The
source file `CliffordMode.kt` is intentionally dormant and is not in the
registry.

---

## YantraMode

Seven concentric polygons (3→9 sides). Rings rotate at graduated per-ring speeds (faster toward the outside) tied to frequency bands. Beat kicks radius outward (spring return). Web lines + spokes appear above beat threshold. Trail length tracks total energy. Silence: a render-side `SilenceGate` (psysuals thresholds and hysteresis) eases all motion to 30 % speed within about a second, and back once music plays.

## CubeMode

Two fitted wireframe cubes and two independent satellites, with the psysuals 3.24 (v1.4.2-style) bump: beats kick the damped, capped rotation, and each beat rise springs the scale outward (capped at 1.25) and brightens and widens the main lines. Satellites are drawn directly, without a trail. Android keeps the 18/255 fade, its bounded main-cube echo and the profile motion scale. Projection scales with the viewport and trail samples use 60 Hz time units.

## TriFluxMode

A triangle mosaic with two rainbow sweeps. One interior tile activates per rising beat edge with a cooldown; elapsed-time lifetimes and substepped springs return it to the grid. Active triangles fit inside the viewport and retain state on resize. All outlines use antialiased alpha-fringe geometry.

## PlasmaMode

Shader-based full-screen plasma (sine interference). Always animating — never goes dark. Bass shifts color phase, high shifts wave frequency. No silence state (constant motion by design).

## TunnelMode

A first-person ride through a curving neon tube. Rings, twisting side lines, colour bands and shards are fixed along the tube's world path and the camera only moves forward at a smoothed speed (bass and mids raise it; it never drops below the base speed), so the tube cannot read as running backwards. Audio never changes the tube's size. Beats add a short surge and a light pulse that rushes towards the viewer; treble adds shard and gate sparkle. Frames are fully repainted.

## LissajousMode

A stable 3:2:5 3-D knot with smoothed rotation/scale, 60 Hz trail sampling and bounded projection. Lines never bridge large discontinuities; light responds more quickly than geometry.

## CorridorMode

First-person ride down a solid neon corridor. Wall, floor and ceiling panels are drawn in true perspective and painted far to near; neon ribs with wider gates are set into the walls, and between them run light bars on both walls, a broken ceiling light strip and two floor lane lines. The passage bends gently, fades into fog and ends in a glowing doorway. Bass and mid raise the ride speed and glow; the spectrum lights the wall bars by depth (bass near, treble far); each beat sends a pulse of light down the corridor. Every frame is fully repainted, so there are no trails. Silence: slow ride, dim bars, no pulses.

## NovaMode

Waveform rendered with 7-fold rotational symmetry. Each spoke mirrors waveform amplitude. Beat expands radius. Layers spin at different speeds. High energy → more layers active. Silence: slow spin, minimal amplitude.

## SpiralMode

6 helical arms. Bass controls radius breathing. Beat triggers brightness flash and arm thickness pulse. Mid controls spiral tightness (pitch). Arms fade toward center. Silence: arms collapse to thin dim lines; restores pre-session radius on mode exit.

## BubblesMode

Translucent circles rise from bottom. Count and size are driven by bass, beat,
and treble. Beat triggers a synchronized pulse (all bubbles flash + expand).
Treble adds path wobble and extra spawns. `bassFlash` spikes above 0.65 and
adds a temporary 0.45× bass-flash contribution to rendered radii. On beat >
0.7, 1–3 mega-bubbles erupt (2.2–4.2× base radius, 1.4× rise speed).
Bubbles float off the top and are removed while the baseline spawn rate keeps the
pool populated. The screen opens with 200 bubbles and the live population is
capped at 260; new bubbles spawn at a fractional rate (0.35 per frame plus beat
and bass) with a backlog of at most 8. During silence, no audio-driven extras or mega-bubbles appear;
bubbles continue drifting upward and the global pulse returns to zero.

## BranchesMode

Psychedelic fractal lightning tree. Nine neon arms radiate from screen centre at a slowly rotating base angle, each splitting recursively to depth 7. Triple-fork at trunk and first split level for a dense inner canopy. Every segment drawn twice — a wide dim halo and a white-hot bright core — for neon flare. Mid frequencies twist all branch angles live via three overlapping sine fields; bass drives trunk length; beat fires extra arms with a brightness burst. Silence: arms contract, minimal jitter.

## ButterfliesMode

Up to 6 pairs of neon butterflies. Solo enters from a screen edge; partner joins after a delay. Each butterfly steers toward the other's offset point (mutual pursuit spiral). Orbit radius starts at 240 px and tightens to 40 px over the pair's lifetime. Periodically the pair breaks from orbit — both butterflies wander freely for 200–500 frames (no mutual chase) while the orbit radius expands +80 px (cap 200 px), then they resume pursuit. Wings flap with bass; pairs synchronise wing phase when close. Beat fires sparkles. After a random lifetime the pair wanders off-screen and a new pair enters.

## FlowFieldMode

8 000–40 000 particles surfing a continuously-evolving 2-layer sine/cosine noise field. As in psysuals 3.24 the count follows a fixed 360-row internal trail instead of the display area (25 000 on 16:9 at 1080p, 1440p and 4K), and particles grow with the display instead. Particle reallocations preserve existing wrapped positions. Rainbow trails use a very slow fade (8/255 ≈ 40-frame persistence). Per-particle forces: bass pulls toward screen centre; treble adds scatter. Beat fires a phase jump that instantly reshapes all flow lines. Silence: particles drift gently, no gravity or scatter.

## FireworksMode

Firework rockets launch from the bottom, arc upward under gravity (0.13) with drag (0.991), and explode into 80–120 glowing embers at the apex. Embers fade under gravity. Beat fires extra rockets. Auto-launch interval = `BASE_INTERVAL (40) × audio.gain`, clamped 20–200 frames — higher intensity → fewer background rockets, lower → more. Embers use additive blend. Silence: rockets auto-launch at regular intervals.

## AuroraMode

Five translucent sinusoidal ribbon curtains undulate horizontally across the screen. Each ribbon sums three harmonics at different wave-numbers and drift speeds, producing organic Northern Lights motion. Bass billows amplitude; treble drives shimmer speed; mid sets ribbon height/thickness; beat triggers a bloom flash and nudges the hue. Ribbons are drawn with additive blend (glow polygon + core polygon) so overlapping curtains brighten each other. The current Android port rebuilds its cached geometry on full viewport changes and guards harmonic normalization on resize-sensitive paths. Trail fade is very slow (14/255 ≈ 18 frames). Silence: curtains drift gently at base shimmer speed.

## LatticeMode

A profile-dependent crystal grid: 22×14 for Laptop, 14×9 for TV. Smoothed motion controls subtle scale changes, while peak decay and shock propagation follow elapsed time.

## MagnetarMode

Two magnetars orbit slowly around the centre on a black background (psysuals 3.26). The warm source emits 4 000 particles, mostly towards the cool, ringed sink; particles follow the source/sink field, speed up into the sink and are re-emitted at the source when absorbed, when they leave the frame, or (0.15 % per frame) at random. Smoothed bass raises the emission and orbit speed; treble lifts particle lightness slightly. Particles are warm near the source, cool near the sink and dim far from both. The bodies are shaded per pixel and added at the frame's fade fraction, so they hold a steady brightness in the retained buffer. Trail: fadeBlackTimed(40/255). Silence: the pair keeps orbiting and the stream keeps flowing at base speed.

## SlimeMoldMode

Physarum-style 2 500-agent slime simulation. Agents sense three directions and steer toward the strongest trail signal. Trails diffuse and decay in reusable buffers. Grid resolution uses divisor 8 on smaller displays and 6 on TV-sized displays. Deposit coordinates are clamped against the actual trail shape before every indexed write. Beat teleports 5% of agents back toward centre. The grid is rebuilt whenever either render dimension changes.

## CliffordMode (dormant, not registered)

Strange attractor (Clifford map). 7 000 walkers iterate `x' = sin(a·y) - cos(b·x)`, `y' = sin(c·x) - cos(d·y)` six times per frame—the largest density that remains below the Android GL batch ceiling. Features curated presets, dynamic framing, collapse recovery, faster parameter morphing, high-contrast hot cores, and isolated seeded random state. Trail: fadeBlack(18/255).

## MobiusMode

A solid, shaded Mobius ribbon drawn as depth-sorted filled bands with a bright rim along its single edge, so the near side hides the far side and no lines cross. The strip stands upright in the plane of the screen and spins in that plane with a small wobble, so it never turns edge-on. The whole strip is fitted together with a glow margin rather than clipping individual points.

## ChromaticMode

Up to nine raindrop ripples whose rims split into a clean spectral band: six contiguous bands from red to violet share one gently wobbling outline, followed by a fainter ripple inside it. Drops stay local and land where the frame is emptiest. Radius, phase and decay follow elapsed time; band width scales with viewport size and treble, and existing rings survive resize.

## PersistenceMode

Five rigid rotating solids with smoothed speed, colour drift and occasional axis reversals on beat edges with a cooldown. No fourth-coordinate deformation remains. Viewport fitting protects the outer shapes.

## SynapseMode

A living 28–90-node neural graph. Strong beats add nodes; periodic mutations add or shed a node, then safely rebuild nearest-neighbour edges and clear signals that held old edge indices. Nodes wander around stable anchors while remaining clamped to the viewport. Signal cascades remain capped at 240 active pulses and 18 arrivals per frame. Resize events rebuild all topology state. Trail: fadeBlack(18/255).

## HeartbeatMode

Expanding polygon rings that morph between circle (high bass) and polygon (low bass) as they grow. Up to 16 rings simultaneously; each ring drawn as a smooth 120-point polyline with polygon-modulated radius. Rings glow (dark wide + bright narrow). Beat spawns new rings; strong beat spawns two offset-hue rings. Recent parity cleanup now culls rings after per-frame growth is applied, matching the later upstream state handling. Trail: fadeBlack(20/255). Silence: auto-spawns at 50-frame intervals.

## HyperbolicMode

A connected dual-icosphere of 162 shared pentagon/hexagon tiles. Individual caps lift, hinge and sink with travelling colour waves and shaded walls. Horizon clipping hides rear faces; geometry and light use separate smooth responses.

## LiquidLightMode

Crossed swirl and wave functions create a fluorescent dye-like field. Mid
increases phase speed and treble accelerates hue drift. Work is bounded by the
shared field grid, independent of display resolution. Since psysuals 3.24 the
dye fades a little faster and its brightness follows a soft tone curve that
tops out at 70 % instead of clipping, so large areas no longer glare.

## CymaticaMode

A Chladni-like nodal plate with slowly smoothed weights across six FFT bands. Sand follows the actual analytic nodal gradient. There are no argmax mode jumps or sawtooth mixture resets.

## PhasonMode

A full-resolution GLES seven-wave interference field. Phase/hue advance slowly with elapsed time and its pulse remains bounded. The number of waves is fixed rather than switching with audio energy.

## TesseractMode

A projected 4-D hypercube wireframe. Bass, mids, and treble independently
drive rotation in three planes, including rotation across the fourth dimension.
Beat onsets add a brief size pulse; treble also shifts hue. As in psysuals 3.24
the frame is cleared every frame, the shape is zoomed to fill about 78 % of half
the frame (the size estimate excludes the pulse and adapts over about two
seconds), edges are shaded and thickened by their depth in the fourth dimension,
and the trail is three faint echoes spaced two frames apart.

## FerrofluidMode

A GLES metallic liquid envelope with five moving magnetic poles and a triangular lattice of sharp peaks. Analytic surface gradients drive diffuse, specular and rim lighting; geometry is smoothed and rendered at framebuffer resolution. Since psysuals 3.24 every spike has its own speed, phase, height and sway, paced by a clock that runs faster with louder music; the spikes also move in quiet passages, and beat kicks follow the size of each rise.

## HorizonMode

Rows of solid mountain ridges, shaped by the spectrum, scroll toward the camera
through a valley with lane lines, toward a sun under a sky of stars. Twinkle and
ridge glitter follow elapsed time. Spectrum sampling is shared with Corridor
through `SpectrumLevels`, which reads non-finite bins as silence.

## CausticsMode

Light on the floor of a pool: a GLES2 shader evaluates five travelling waves
plus up to six beat ripples and brightens the floor by the inverse Jacobian of
the refracted light. Bass sharpens the net, mids drive the wind, treble adds
glints and rising beat edges drop ripples.

## LanternsMode

Paper lanterns rise over a dark lake and are mirrored as shimmering strokes.
Bass flickers the flames, mids sway them, treble sends sparks up and rising
beat edges release new lanterns. Lanterns (42) and sparks (160) live in fixed
pools; a slow stream continues in silence.

## MandalaLoomMode

A GLES2 port of the psysuals 3.24 field: ChromaWeave's weave in log-polar depth
with a sixfold fold, so woven rings travel outward from the centre. Each band
has its own thread phase and a dark seam. Beat rises launch a gold ring from the
centre, mids speed up and twist the bands, treble sparkles on the crossings.

## PrismTideMode

A GLES2 port of the psysuals 3.24 field: three domain-warped wave fields, one
per colour channel and slightly offset, drift across the frame, so the caustic
seams split into red, green and blue lines. Bass deepens and slows the swell,
mids open and close the colour split, treble adds white glints where all three
seams meet.

## SpiralWeaveMode, NovaWeaveMode, HexLoomMode, MoireWeaveMode, LotusBloomMode

GLES2 ports of the five psysuals 3.28 field-engine effects on
`FullscreenEffectMode`; the shaders carry the upstream field equations and the
Kotlin classes the same state updates. `BeatRing` is the shared beat-launched
ring (Spiral Weave, Hex Loom, Lotus Bloom).

- **SpiralWeave**: three layers of logarithmic spiral arms in log-polar
  coordinates. Bass speeds the outward travel, a beat rise throws the vortex
  outward on a spring (scale 0.85–1.30) and launches a ring, mids wind the
  arms tighter, treble adds sparkle.
- **NovaWeave**: four rings mirrored seven times, each bent into a waveform
  that follows one band (bass, mids, treble, their mean), plus two star
  outlines. Beat rises throw the rings outward on springs, the outer ones a
  moment later. The four per-ring values are `vec4` uniforms.
- **HexLoom**: hexagonal cells, each folded twelve times. Smoothed bass
  lowers the zoom so the cells swell; a beat sends a wave of light outward;
  the drift wraps at the lattice period.
- **MoireWeave**: two orbiting poles send out fine rings. Bass moves the
  poles apart, mids speed the rings, treble lights the crossings. It keeps
  the full 1080p budget and has no frame-time governor, because shading fine
  rings at a lower resolution would add a moire of its own.
- **LotusBloom**: four rings of pointed petals around a jewel. Smoothed bass
  opens the petals, a beat sends a bloom of light outward, mids move the
  veins, treble sparkles on the outlines.

All but MoireWeave shade at most 1280x720 on screens above 1080p and use the
frame-time governor, as ChromaWeave does.

## BarsMode (Spectrum)

Vertical bars on log-frequency scale. Bar height = FFT magnitude. Peak markers decay slowly. Waveform overlay across bar tops. Beat flashes bar color from accent to white. Silence: flat bars at minimum height.

## WaterfallMode

2D scrolling spectrogram (time on Y, frequency on X). Each row = one FFT frame. Brightness = magnitude. Beat flashes the leading edge row. Color maps low→high frequency through a gradient. Silence: dim uniform band slowly scrolling.

---

## Adding a New Mode

1. Compare the intended effect with the corresponding vendored upstream
   effect under `psysuals/effects/`; if the finding exists upstream, fix and
   test upstream first and then backport it.
2. Create `com.androsaver.visualizer.modes.MyMode.kt` extending `BaseMode`,
   using reusable arrays and bounded work in `draw()`.
3. Implement `draw(draw: GLDraw, audio: AudioData, tick: Int)` and reset all
   persistent state in `reset()`; rebuild viewport-dependent state when the
   surface size changes.
4. Register the mode in `VisualizerRenderer.modes` in the intended rotation
   order.
5. Add the same display name to both `viz_effect_entries` and
   `viz_effect_values` in `res/values/arrays.xml`.
6. Update `docs/visualizer-modes.md`,
   `docs/visualizer-music-reactivity.md`, and, for an upstream delta,
   `docs/psysuals-port-notes.md`.
7. Add or update focused tests where the mode has deterministic state or
   resize/lifecycle behavior. Do not build Android locally; rely on GitHub CI
   for Android compilation and device verification.

## Audio Reactivity Details

See `visualizer-music-reactivity.md` for per-effect tables of exactly which visual elements react to bass/mid/high/beat, including numerical thresholds and silence behavior.

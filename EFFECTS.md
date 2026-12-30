<!-- Frame/options inputs replace ambient config; effect formulas are unchanged. -->
# psysuals — Effects Reference (3.29.0)

There are 42 registered modes. Mandelbox and Morphogenesis are removed in 3.20.0; Mycelium is removed in 3.24.0. Spiral is replaced by SpiralWeave in 3.29.0.

All effects consume the same shared audio signals. They differ only in how they interpret those signals visually.

---

## Global audio signals

In addition to the raw normalized bands below, effects may read
`frame.envelopes[0]`, `frame.envelopes[1]`, and `frame.envelopes[2]`.
These values stay within `0.0 .. 6.0` and use separate attack/release time
constants for responsive transients and smooth sustained decay.

| Signal | Meaning | Source |
|--------|---------|--------|
| `waveform` | Latest raw mono PCM block (`1024` samples) | `sounddevice` callback |
| `fft` | Smoothed, log-scaled spectrum (`512` bins) | Blackman-windowed FFT + EMA |
| `beat` | Normalised raw beat impulse (`0.0 .. 3.0`); active effects receive this multiplied by the selected gain (up to `6.0`) | Spectral flux, optional tracker refinement, main-loop decay |
| `frame.mid` | Normalised mid-band energy, scaled by the intensity level | Smoothed relative mid-band slice |
| `frame.treble` | Normalised treble energy, scaled by the intensity level | Smoothed relative treble-band slice |
| `frame.bpm` | Live BPM estimate or tap-tempo override | Callback onset timing + optional `librosa` refinement |
| `frame.is_silent` | True while silence gate is active | RMS + FFT hysteresis in main loop |

`effect_gain` scales the beat response passed to the active foreground effect
and, when enabled, the background effect. It is chosen through ten intensity
levels per effect (see "Intensity levels" below); level 5 is the default
(`0.7` for most effects), and changing modes resets to it. The same setting
scales `frame.mid` and `frame.treble` by a gentler factor that is 1 at
level 5.

## Hardware Acceleration (ModernGL)

The app supports hardware acceleration via the `--gl` flag. When enabled:
- The app uses ModernGL to offload heavy pixel calculations to the GPU.
- Effects like `Plasma` switch to a GLSL shader-based implementation.
- Other effects continue to draw to a transparent surface that is composited over the GL viewport each frame.
- A fallback system ensures that all effects remain functional even if ModernGL is not installed or the GPU path is disabled.

If no audio input stream is available, the app stays up and the effects simply run against silence until a device is selected.

When `frame.is_silent` is true, the runtime suppresses beat spikes and feeds effects low idle motion floors instead of hard zero. That keeps visuals alive during gaps before and after tracks without amplifying the noise floor into fake hits.

Standardized audio energy parameters used across all effects:

| Signal | Source | Typical role |
|--------|--------|--------------|
| `beat` / `bass` | `beat` parameter | kick, sub, pulse, large-scale motion |
| `mid` | `frame.mid` | synth body, geometry drift, colour motion, flight speed |
| `high` / `treble` | `frame.treble` | shimmer, edges, sparkles, fine detail, high-frequency jitter |

---

## Display profiles and timing

`--visual-profile auto|laptop|tv` selects the viewing profile; `V` cycles it live
and the selection persists. Profiles control motion, light accents and Lattice
density separately from internal render resolution. Auto guesses from output
width; explicit Laptop/TV overrides work at any resolution.

Twenty-seven effects (Cube, TriFlux, Lissajous, Tunnel, Corridor, Plasma, Lattice, Mobius,
Chromatic, Persistence, Synapse, Hyperbolic, Cymatica, Phason, Ferrofluid,
ChromaWeave, Horizon, Caustics, Lanterns, MandalaLoom, PrismTide, SpiralWeave,
NovaWeave, HexLoom, MoireWeave, LotusBloom and BranchesWeave) use `frame.dt` (seconds, default 1/60) for motion,
exponential audio smoothing and trail decay. Brightness follows faster audio
accents while cameras and geometry follow a slower envelope. Frames longer than
0.1 seconds are capped to avoid jumps after a pause. Other effects retain their
existing timing. CPU/GL compositing uses a display-sized canvas; each effect owns
its internal simulation resolution. Fullscreen field shaders use the actual GL
framebuffer size, including HiDPI outputs.

## Mode list

The `#` column is the human-readable ordinal. The `--mode` command-line
option uses the zero-based registry index instead (`0` for Yantra through `41`
for Waterfall); the number keys directly select only modes 1–9.

| # | Key | Mode | Summary |
|---|-----|------|---------|
| 1 | `1` | Yantra | Sacred-geometry mandala with springy concentric rings |
| 2 | `2` | Cube | Dual wireframe cubes with orbiting satellites |
| 3 | `3` | TriFlux | Triangle mosaic wall with popping foreground tiles |
| 4 | `4` | Lissajous | 3-D knot with neon trail and BPM-sensitive motion |
| 5 | `5` | Tunnel | First-person ride through a curving neon tube |
| 6 | `6` | Corridor | Solid neon corridor ride with ribs, light bars and beat pulses |
| 7 | `7` | Nova | Waveform kaleidoscope with layered symmetry |
| 8 | `8` | NovaWeave | Sevenfold kaleidoscope of woven, music-shaped rings and stars |
| 9 | `9` | SpiralWeave | Woven vortex of rainbow spiral arms flying towards the viewer |
| 10 | `←` / `→` | Bubbles | Rising translucent bubbles with global pulse swells |
| 11 | `←` / `→` | Plasma | Full-screen sine-interference plasma |
| 12 | `←` / `→` | Branches | Fractal lightning tree with audio-jittered angles |
| 13 | `←` / `→` | BranchesWeave | Woven fractal tree: seven trunks forking six times into a lattice of arches |
| 14 | `←` / `→` | Butterflies | Emergent butterflies that form audio-reactive dancing pairs |
| 15 | `←` / `→` | FlowField | About 25 000 particles (half in low-spec) surfing a shifting vector field |
| 16 | `←` / `→` | Fireworks | Feedback zooming tunnel with fireworks |
| 17 | `←` / `→` | Aurora | Parallel Northern Lights ribbons with additive glow |
| 18 | `←` / `→` | Lattice | Crystal grid with zoom feedback and peak-normalization |
| 19 | `←` / `→` | Magnetar | Magnetic-dipole particle field with equatorial shockwaves |
| 20 | `←` / `→` | SlimeMold | Physarum trail simulation with self-organising veins |
| 21 | `←` / `→` | Mobius | Solid shaded Möbius ribbon standing upright, spinning in the screen plane |
| 22 | `←` / `→` | Chromatic | Raindrop ripples with clean spectral rims |
| 23 | `←` / `→` | Persistence | Long-trail polygon moiré mandala |
| 24 | `←` / `→` | Synapse | Neural graph that grows with the music, with rings, sparks and beat fringes |
| 25 | `←` / `→` | Heartbeat | Centre-out shockwave rings morphing circle to polygon |
| 26 | `←` / `→` | Hyperbolic | Stereographic tiling on a rotating 3-D sphere |
| 27 | `←` / `→` | LiquidLight | Audio-injected fluorescent fluid |
| 28 | `←` / `→` | Cymatica | Chladni-like nodal plates with glowing sand |
| 29 | `←` / `→` | Phason | Quasiperiodic interference bloom with 5–11 waves |
| 30 | `←` / `→` | Tesseract | Rotating 4-D crystal projections |
| 31 | `←` / `→` | Ferrofluid | Metallic magnetic droplets |
| 32 | `←` / `→` | ChromaWeave | Iridescent eightfold ribbons and breathing neon petals |
| 33 | `←` / `→` | Horizon | Spectrum landscape of solid ridges rolling toward a sun |
| 34 | `←` / `→` | Caustics | Light net on a pool floor, cast through moving water |
| 35 | `←` / `→` | Lanterns | Paper lanterns rising over a dark lake |
| 36 | `←` / `→` | MandalaLoom | Tunnel of woven rings travelling towards the viewer |
| 37 | `←` / `→` | PrismTide | Caustic light on a slow sea, split into red, green and blue seams |
| 38 | `←` / `→` | HexLoom | Endless honeycomb of woven rosettes |
| 39 | `←` / `→` | MoireWeave | Two ring systems interlacing into moire fringes |
| 40 | `←` / `→` | LotusBloom | Mandala of layered glass petals that opens with the music |
| 41 | `←` / `→` | Spectrum | Log-spaced analyser bars with waveform overlay |
| 42 | `←` / `→` | Waterfall | Scrolling time-frequency spectrogram |

`Spectrum` and `Waterfall` are intentionally the final two registry entries.

---

## 1. Yantra

Concentric polygon rings rotate in alternating directions around a bright central hub, with spokes and ring webs building a mandala-like lattice.

- Audio: beat (bass) drives the center dot expansion and ring spring-physics pulses; MID_ENERGY (mids) alternates ring rotations and drives spoke angular wobble; TREBLE_ENERGY (treble) adds high-frequency spoke/vertex jitters and modulates spoke/ring line thicknesses.
- Visual notes: long-lived geometry, strong symmetry, low camera motion, good for steady psytrance passages. When the input is silent, ring rotation, spoke drift, colour cycling and pulses ease down to about 30 % speed over roughly a second; with music the speed is unchanged.

## 2. Cube

Two nested wireframe cubes rotate in 3-D while a pair of small satellite cubes orbit around them.

- Audio: the cubes tumble at a calm steady pace (3.29: about a quarter slower than 3.28, with beat kicks about a third softer); each beat's rise kicks the rotation into a visible swing (spin capped at 0.055/0.06/0.035 per frame) and springs the cubes outward (scale capped at 1.25) before they settle back; bass slightly raises the resting size, mids and treble drive the X and Z spin, and the bump brightens and thickens the edges. Beats also speed up the satellite orbit. All projected geometry fits inside the viewport.
- Trails: as in the first version, everything leaves long trailing lines. The main cubes trail through the frame's slow fade. Each satellite additionally draws a ribbon along the path of every corner and a few dim echo cubes, reaching back 44 frames. These are redrawn every frame from stored positions, so they are exact lines that end cleanly: there is no separate trail layer that could keep grey residue.
- Visual notes: the main app uses the CPU implementation.

## 3. TriFlux

An equilateral triangle wall fills the screen with rainbow wireframe tiles. Selected tiles rise into the foreground, spin inside a screen margin, and spring back into place.

- Audio: rising beats activate one foreground tile with a minimum interval; MID_ENERGY scales background sweep speeds and adds to active-tile scale/brightness; TREBLE_ENERGY shimmers outline widths. The large active tiles turn with the music (3.29): 0.005 per frame when it is quiet, up to 0.042 with bass, mids and treble, and every beat rise adds a kick (capped at 0.06).
- Visual notes: triangle outlines are antialiased at all widths; motion/lifetimes use elapsed time, active tiles survive resizing, and two independent sweep bands cross the wall.

## 4. Lissajous

A neon 3-D knot traces a dense trail with threefold rotational symmetry and a glowing head point.

- Audio: fixed 3:2:5 frequency ratios retain a continuous knot; beat gently drives spring expansion and rotation, treble expands glow halos, and live BPM scales knot travel speed.
- Visual notes: motion also reacts to live BPM, so faster tracks tighten and accelerate the knot. Rotation damping is tighter so the knot settles smoothly after beats.

## 5. Tunnel

A first-person ride through a curving neon tube, with spinning triangle shards hanging in it.

- Motion: the rings, the twisting side lines, the colour bands and the shards are all fixed in place along the tube's path; only the camera moves, and only forward. The camera looks along the tube, so straight stretches recede to the centre and bends swing away in the distance. Every frame is fully repainted (no trails).
- Audio: bass and mids raise the ride speed, smoothed and never below the base speed. Each beat adds a short surge and sends a pulse of light rushing down the tube towards the viewer. Treble makes the shards and gate stars sparkle. Audio never changes the tube's size.
- Visual notes: every sixth ring is a brighter gate carrying a slowly turning star; all stars and shards turn the same way, and stars fade before they get large. Rings fade in from the fog and fade out just before they pass the camera. At most 24 shards are live.

## 6. Corridor

A first-person ride down a solid neon corridor. Wall, floor and ceiling panels are drawn in true perspective and painted far to near, so the walls close the view. Neon ribs are set into the walls, with wider gates at regular intervals; between them run light bars on both walls, a broken light strip along the ceiling and two lane lines along the floor. The passage bends gently, fades into fog and ends in a glowing doorway.

- Audio: bass and mid raise the ride speed and the overall glow; the spectrum lights the wall bars by depth, bass near the camera and treble far away; each beat rising edge sends a pulse of light down the corridor that flares every rib it passes (at most three at once).
- Visual notes: every frame is fully repainted, so there are no trails. The camera always looks along the corridor, bends appear ahead, and the view rolls slightly.

## 7. Nova

Waveform data is mirrored into a sevenfold kaleidoscope across four independently rotating layers.

- Audio: layers are driven by beat, MID_ENERGY, and TREBLE_ENERGY; MID_ENERGY scales layer rotation velocities and outer/inner shapes; TREBLE_ENERGY drives outer-ring radial triangle jitters and waveform line thicknesses.
- Visual notes: this mode is more waveform-shaped than FFT-shaped, so it shows snare and melodic contours clearly.

## 8. NovaWeave

Nova rebuilt on the ChromaWeave field engine: a sevenfold kaleidoscope. Four
concentric rings spin in alternating directions, each mirrored seven times
around the centre, bent into a waveform and wrapped in fine woven filaments.
Two seven-pointed star outlines turn against each other between the rings,
and a dim woven web in the same symmetry fills the rest of the frame.

- Audio: every ring's waveform height follows its own band (bass, mids,
  treble, and their mean for the outer ring); each beat rise throws all rings
  outward on springs that snap back, the inner ring first and the outer ones
  a moment later; mids speed up the spin; treble brightens the stars and
  sparkles on the rings.
- Silence: the rings keep turning with low waveforms.
- Rendering: shared field engine with the 1280x720 GL budget on large
  screens. The rings are shaped by synthetic waves, not by the audio
  waveform itself: the field engine passes only numbers to the shader.
- Selection: `--mode 7`, or `←` / `→`. The original Nova stays at mode 6.

## 9. SpiralWeave

Spiral rebuilt on the ChromaWeave field engine: a woven vortex flying towards
the viewer. The frame is read in log-polar coordinates, so the arms are true
logarithmic spirals that keep their shape while they stream outward. Three
layers of arms (six, six and three) wind in opposite directions and cross
over each other. Every arm carries threads and cross rings at regular depths,
has its own colour of the rainbow, and is separated from its neighbours by a
thin dark gap.

- Audio: bass speeds up the travel; each beat rise throws the whole vortex
  outward on a spring (bounded at 1.3 times its size) and launches a bright
  ring from the centre; mids wind the arms tighter; treble adds white-cyan
  sparkle on the threads.
- Silence: the arms keep streaming at the base speed.
- Rendering: shared field engine, as MandalaLoom, with the same 1280x720 GL
  budget on large screens; the travel phase wraps seamlessly.
- Selection: `--mode 8`, or `←` / `→`. It replaces the original Spiral, which was removed in 3.29.0.

## 10. Bubbles

Hundreds of glowing translucent bubbles drift upward with layered halos, reflective highlights, and beat-synchronised global swelling.

- Audio: beat (bass) drives basic bubble scale pulsing, sizes, and mega-bubbles; MID_ENERGY speeds up ascent rates; TREBLE_ENERGY triggers additional bubble spawns and adds horizontal coordinate jitter (wobbles).
- Visual notes: strong beats can trigger exaggerated bloom and larger bubble events, making kicks feel like pressure waves.

## 11. Plasma

Seven sine-wave fields interfere into a full-screen psychedelic texture. When running with `--gl`, this effect uses a GLSL fragment shader for per-pixel hardware acceleration.

- Audio: smoothed audio changes slow phase travel, restrained density/warp and colour; brighter beat accents do not abruptly deform the field. CPU and GL use the same restrained time progression.
- Visual notes: the field combines a bounded domain warp with seven-wave quasiperiodic interference. This is the primary effect that takes advantage of the ModernGL path; a reduced-resolution CPU fallback is automatically used if GL is not available.

## 12. Branches

A recursive lightning tree radiates from the screen centre with multiple branching levels and short trunk stubs, so the structure explodes outward immediately.

- Audio: beat (bass) drives trunk scale and extra arm counts; MID_ENERGY subtly drives branch sway angles and spreads; TREBLE_ENERGY adds modest high-frequency lightning jitter and small branch length decay ratios.
- Visual notes: the tree rotates slowly as a whole. Mid and treble reactivity is deliberately moderate so the structure stays readable even at high energy levels.

## 13. BranchesWeave

Branches rebuilt on the ChromaWeave field engine: a woven fractal tree that
grows from the centre. Seven trunks leave the centre and each forks six
times. The shader folds the plane at every fork instead of drawing segments,
so one pass through six levels shades the whole tree. Every branch is a pair
of threads twisted around each other, one passing over the other, and where
neighbouring forks meet they close into arches, so the tree reads as one
woven lattice.

- Audio: bass lengthens the trunks, so the whole tree breathes outward; each
  beat rise flashes the threads and sends a bright pulse from the centre to
  the tips; mids open the forks wider and speed up the twist; treble makes
  the fork nodes sparkle.
- Silence: the tree keeps turning slowly and the twist keeps travelling.
- Rendering: shared field engine, as MandalaLoom, with the same 1280x720 GL
  budget on large screens; the twist phase wraps seamlessly.
- Selection: `--mode 12`, or `←` / `→`. The original Branches stays at mode 11.

## 14. Butterflies

Butterflies emerge from cocoon motes within the visible screen area. The bounded
flock forms nearby, compatible pairs; partners orbit and mirror one another's
wing beats, then dissolve the pairing so new relationships can form. The
simulation supports up to 12 butterflies and six pairs, with seeded randomness
for repeatable runs.

- Audio: emergence is age-based; bass accelerates free flight, mids affect flight speed and paired orbit motion, treble controls wing shimmer and breakup probability, and beat pulses affect flight and wing cadence.
- Visual notes: new cocoons start inside a screen margin and emerge after 19 updates. Body size follows the internal canvas, and paired orbits remain within its bounds. Trails are managed on a persistent reduced-resolution internal surface and scaled into the destination each frame. Pair matching uses a bounded nearest-neighbour search; resize-safe surfaces and idempotent cleanup preserve the normal CPU/Pygame effect contract.

## 15. FlowField

About 25 000 particles surf a continuously changing multi-layer vector field and paint the path they take directly into a persistent trail surface. The trail is rendered at about 640x360 on every display (lower if the quality governor steps in) and the particle count follows that internal size, so laptops, 1440p screens and 4K TVs get the same look and roughly the 1080p cost; `↑` / `↓` adjust the count between 8 000 (4 000 in low-spec) and 40 000.

- Audio: beat (bass) drives particle speeds and field angle scales; MID_ENERGY accelerates field evolution; TREBLE_ENERGY triggers a vectorized center-outward push on particle positions during transients.
- Visual notes: particles wrap cleanly across the full viewport, so the flow reaches the screen edges without a dark border.

## 16. Fireworks

The previous frame is zoomed and darkened into a tunnel while fireworks launch upward and explode into glowing embers. A small semi-Lagrangian velocity field advects the feedback trail into smoke-like curls without changing the rocket or ember population caps.

- Audio: beat (bass) launches rockets and drives zoom scaling; bass injects stronger trail vortices; MID_ENERGY steers the curl; TREBLE_ENERGY increases rocket explosion ember counts, launch-trail widths, velocities, and dye separation; beat bursts briefly increase vorticity.
- Visual notes: auto-launch timing is also tied to `frame.gain`, so quieter gain settings create more background rockets between beats. Beat bursts trigger on rising edges, while rocket and ember populations remain explicitly capped.
- Performance: trail advection is one fixed, clamped step on the existing reduced-resolution surface, keeping the CPU path within the normal frame budget without per-particle field allocations. Feedback remains on the CPU, avoiding GPU readback stalls during GL composition; rocket/ember coordinates and the feedback trail survive resizing.

## 17. Aurora

Five translucent ribbon curtains sweep across the screen as thick parallel bands with additive overlap, bright edge lines, and a cyan-to-violet bias.

- Audio: beat (bass) controls ribbon amplitude and flash triggers; MID_ENERGY drives ribbon thickness and hue shifts; TREBLE_ENERGY drives curtain shimmer phase velocities.
- Visual notes: the effect uses harmonic ribbon stacks rather than particles, so it feels broad and atmospheric.

## 18. Lattice

A crystal grid of nodes and beams maps columns across FFT bins and normalizes
column peaks for balanced activity. Columns are assigned centre-out, so the low
bands drive the middle of the grid and neither edge owns the bass. Laptop uses
22×14 nodes and TV uses 14×9,
independently of GL render scale. Auto chooses the profile by output width;
explicit profiles override it at any resolution. Slow zoom feedback and a
bounded shockwave reveal the grid without changing its Euclidean spacing.

- Audio: column activity is peak-normalized; beat drives shockwave expansion and subtle whole-grid scaling; MID_ENERGY drives feedback zoom, hue speed, column brightness, and shockwave speed; TREBLE_ENERGY shimmers node size, core brightness, beam width, and grid scale.
- Visual notes: nodes retain Euclidean grid spacing at all energy levels. Node hue has a radial offset, keeping the centre cooler while corners drift more violet. Lattice no longer exposes the Hyperbolic effect's warp parameter, so switches between those modes clear the previous image.

## 19. Magnetar

Two compact magnetars orbit the centre on a black sky. The warm one is a source that spews particles; they ride the field lines of the pair and are swallowed by the cool, ringed sink, then re-emitted, so the particle count stays fixed.

- Audio: smoothed bass speeds up the emission and the orbit. Both magnetars pulsate with the beat: they swell by up to about half their size and flare, the source first and the sink a moment later and a little weaker, then settle within a few frames; the particle stream next to the source flares with them. Treble lifts the particle lightness slightly and adds a fine shimmer to the bodies.
- Visual notes: particles are rendered at reduced resolution for performance, the bodies at output resolution. The background stays black; only the two bodies and the particle streams glow. Particle density scales higher on large displays so the streams do not thin out on TVs.

## 20. SlimeMold

A Physarum-inspired multi-agent simulation: thousands of agents deposit chemical trail, sense three directions, and steer toward the strongest signal. The self-organising vein network pulses and reforms in real time.

- Audio: bass controls agent speed and trail deposit strength; mid sharpens gradient sensitivity; treble widens the sensor angle; beat teleports a fraction of agents back toward centre.
- Visual notes: runs at a finer internal resolution with smooth scaling, reducing enlarged pixels on large displays.

- TV detail: at least 85% of native width and height is retained under lower quality tiers. Resizing resamples the floating-point chemical trail and rescales agents without resetting the network.

## 21. Mobius

A solid, shaded Möbius ribbon with perspective projection. The surface is drawn as depth-sorted filled bands with a bright rim along its single edge, so the near side hides the far side and no lines cross.

- Audio: bass, mid and treble raise the spin speed; bass also speeds the wobble and widens the twist; mid drives the hue drift and the rocking fourth-coordinate rotation; beat triggers the shiver, a flare of the ribbon and rim.
- Visual notes: the strip stands upright in the plane of the screen and spins in that plane with a small wobble, so it never turns edge-on. The colour field is continuous across the seam of the strip, and the whole strip is fitted inside the frame margin.

## 22. Chromatic

Raindrop ripples whose rims split into a clean spectral band. Every ripple is one gently wobbling outline drawn as six contiguous strokes from red to violet that share the same shape, followed by a fainter ripple inside it.

- Audio: bass controls expansion speed and drop strength; mid drifts the hue and feeds the automatic idle drops; treble widens the spectral band; beat rising edges spawn new drops.
- Visual notes: at most five drops coexist. Each new drop lands as far as possible from the live ripples, so rims only cross once they have grown. The wake behind a rim is short and fades fully to black.

## 23. Persistence

Multiple nested polygons rotate in 3D space on non-coplanar X, Y, and Z axes at different speeds. The geometric figures target roughly 80% of the render height. Projected through a perspective camera with depth-based thickness and brightness shading, their counter-rotating ghost images accumulate under long persistence to form 3D holographic moiré mandalas.

- Audio: slow audio envelopes gently adjust rigid X/Y/Z rotation; five shapes stay present at fixed relative sizes; quick bass and treble accents brighten their edges. Beats can reverse one rotation axis at most every two seconds, easing through the direction change; audio also drives bounded speed and colour offsets.
- Visual notes: lines closer to the camera are drawn thicker and brighter, creating realistic 3D depth cueing as the polygons spin in perspective. Rigid 3-D rotation preserves each solid without fourth-coordinate deformation.

## 24. Synapse

An evolving neural graph fades its oldest point over one second and grows a new point near an active parent roughly every three seconds while its nodes wander around loose anchors. The network breathes with the music: its size aims at a target that follows the energy of the track, from 48 points in silence to 150 in busy passages. Below the target it sprouts new dots from recently fired nodes, the faster the more are missing (up to six per second); each arrives with a flash, a small ring at its parent and a bright tendril reaching out from it. Above the target the oldest dots fade and retire about twice per second until the network fits the music again. Each point is rewired to nearby neighbours as the topology changes. Signals travel visibly along edges as glowing pulses; arriving signals fire destination nodes which cascade further. Beat triggers multi-node cascades.

- Audio: bass drives signal propagation speed, node glow intensity and growth; mid controls the baseline auto-fire rate and growth; treble increases signal color saturation; beat fires bounded multi-node cascades with expanding rings and a short red/blue RGB split.
- Overlays: firing nodes send out rings, arriving signals burst into sparks, and signals shift colour as they travel. Rings and sparks are capped.
- Visual notes: the live signal pool is capped, node fan-out is sampled, and topology changes preserve signals on surviving edges and discard stale edge references, keeping the effect stable while the graph remains alive.

## 25. Heartbeat

Rhythmic pressure waves expand from the screen centre. Each beat spawns concentric rings whose outline morphs between a circle (gentle bass) and a polygon (heavy bass). Multiple overlapping rings create moiré interference patterns.

- Audio: bass drives wave speed and polygon morphing (low bass = circle, high bass = triangle); mid modulates propagation speed and hue drift; treble adds shimmer; beat spawns new ring(s).
- Visual notes: strong beats produce polygonal shockwaves; gentle beats produce soft circular ripples. Heartbeat draws only its rings and their glow, leaving the background to composition. Standing-wave patterns belong to Cymatica.

## 26. Hyperbolic

Connected pentagon and hexagon tiles form the dual of a subdivided icosahedron. The sphere rotates in true 3-D before perspective projection, over a faint shaded body. Each segment independently rises, tilts around an edge and sinks into the surface; shaded side walls and moving neon colour waves reveal the depth.

- Audio: smoothed mids accelerate rotation and travelling displacement waves. Bass hits quickly lift and hinge selected segments and brighten their faces; sustained bass keeps a slower swell beneath the pulse. Treble adds stronger edge accents. Segment heights remain bounded and ease back after hits; the assembled mesh fits the viewport even under sustained loud input.
- Visual notes: topology is cached and adjacent cells share their edges. Back faces are hidden and polygons crossing the perspective horizon are clipped before drawing.

## 27. LiquidLight

Three fluorescent dye channels are advected through a bounded low-resolution velocity field, producing coherent liquid-light curls and fine tendrils. The field is smoothly scaled into the destination surface.

- Audio: bass injects paired counter-rotating vortices; MID_ENERGY steers the main injection orbit and adds warm dye; TREBLE_ENERGY adds restrained high-frequency wisps; silence retains gentle circulation.
- Visual notes: semi-Lagrangian advection uses fixed substeps and reusable scratch arrays, with explicit velocity and density caps. Dye density is tone-mapped with a soft curve that peaks at 70 % brightness, so dense regions glow instead of clipping to full colour.

## 28. Cymatica

Analytic Chladni-like mode pairs create glowing nodal lines on a morphing virtual plate. A bounded sand layer drifts toward quiet regions, making the geometry appear to crystallize directly from the audio.

- Audio: six FFT regions contribute slowly smoothed mode weights, while smoothed treble adjusts line contrast and colour. Sand descends the actual plate amplitude gradient independently of display resolution.
- Visual notes: the mode set is curated and evaluated on a cached low-resolution grid, with no runtime eigensolver and safe handling for empty FFT input.

## 29. Phason

Seven slowly animated plane waves interfere into a quasiperiodic star field. Slow phase shifts rearrange bright constellations without simply translating the image, producing a crystalline bloom.

- Audio: slow envelopes control bounded phase speed, a small pulse and gentle colour shifts. Wave count remains fixed to prevent abrupt geometry switches.
- Visual notes: coordinate and phase arrays are cached, wave count stays at seven, and the field is rendered at reduced resolution before scaling.

## 30. Tesseract

A curated tesseract, 24-cell, and deliberately thinned 600-cell-like vertex cloud rotate in two four-dimensional planes before stereographic projection into the display. Bounded edge echoes make the structure turn inside out.

- Audio: bass pulses fourth-coordinate perspective and advances presets on rising edges; bass, MID_ENERGY, and TREBLE_ENERGY independently accelerate rotation in the XW and YZ planes; treble also colors vertices by fourth-coordinate depth.
- Visual notes: vertex and edge sets are explicit and capped, near-projection singularities are clipped, and no general polytope generator is used. Every shape is zoomed to fill about 80–90 % of half the shorter screen side, with beat pulses on top and a viewport fit for peaks. Edges are depth-cued by their fourth coordinate: far edges are dim, thin and blue-shifted, near edges bright and thick, drawn back to front. The frame is cleared every frame; the trail is redrawn from stored positions instead of a smear: eight dim, colour-shifted echoes of the wireframe reaching back 24 frames, and a ribbon along the path each vertex travelled. A preset change starts a fresh trail.

## 31. Ferrofluid

A connected magnetic liquid surface supports a triangular lattice of sharp peaks. Analytic surface normals, soft lighting and specular reflections reveal metallic crowns around slowly moving poles.

- Audio: smoothed bass broadens the droplets; mids accelerate their slow rotation and widen the spikes' sway; treble brightens reflections. Each spike has its own speed, phase, height and sway, driven by a clock that runs faster as the music gets louder, so spikes move independently and keep a slow drift in quiet passages. Every rise of the beat kicks the spikes in proportion to its size; there is no trigger threshold.
- Visual notes: CPU and optional fullscreen GL paths use the same Gaussian liquid envelope, magnetic peak lattice and lighting model, with no beat inversion.


## 32. ChromaWeave

An eightfold kaleidoscope of woven iridescent ribbons and nested petals. Three
warped interference layers slide through one another around a dark central
rosette, with hue travelling along radius and field phase. Violet and magenta
bodies meet cyan, green and gold seams; small sparkles accent crossings.

- Audio: fast bass pulses open and brighten the weave; slower bass swells add
  weight. Mids change interference travel; treble lights fine cyan glints.
  Separate motion/light envelopes bound loud input and let accents release.
- Silence: gentle rotation and phase drift continue without requiring music.
- Rendering: built on the shared field engine (`effects/field_engine.py`):
  a full-frame GL shader, or a NumPy fallback that computes row tiles in
  parallel threads, uses at most 512x288-equivalent samples, preserves aspect
  ratio, and smoothly scales to the output; the shared quality governor can
  reduce this further. The GL shader draws at most 1920x1080 pixels (less
  when the quality governor steps down) and is upscaled with linear
  filtering on larger screens. TV strengthens light accents.
- Selection: `--mode 31`, or `←` / `→`.

## 33. Horizon

A landscape built from the music. Rows of solid mountain ridges scroll toward
the camera, painted far to near so each ridge hides the ones behind it. A flat
valley with lane lines runs down the middle toward a sun on the horizon, under
a sky of stars.

- Audio: every new ridge takes its shape from the spectrum at the moment it
  appears, bass beside the valley and treble outside, and keeps that shape
  while it travels. Bass and mid raise the ride speed; bass swells the near
  ridges and brightens the sun and sky (travel runs 15 % faster than in
  3.23.0); treble makes the stars twinkle and the
  far ridge lines glitter; a beat flares the sun and flashes every ridge line.
- Silence: resting hills keep rolling by at the base speed.
- Rendering: CPU effect; every frame is fully repainted, so there are no
  trails. 27 ridge rows are drawn from a fixed buffer of 28 rows with 46
  points each.
- Selection: `--mode 32`, or `←` / `→`.

## 34. Caustics

Light on the floor of a pool. A water surface of travelling waves focuses
sunlight onto pale sand as a shifting net of bright lines; the brightness
follows how strongly the surface focuses the light at each point.

- Audio: bass raises the waves, which sharpens and brightens the net; mids
  drive the wind, so the waves travel faster; treble adds glints on the
  brightest crossings and a cool shimmer on the net; each beat drops a ripple
  that rings outward and bends the net (at most six at once).
- Silence: the waves keep travelling slowly.
- Rendering: CPU effect on a grid at most 256 cells wide, smoothly scaled to
  the output; every frame is fully repainted.
- Selection: `--mode 33`, or `←` / `→`.

## 35. Lanterns

Paper lanterns rise from a dark lake into a starry night. Each glows, sways
in the wind and is mirrored in the water as a shimmering column of light;
near lanterns are large and bright, far ones small points near the horizon.

- Audio: bass makes the flames flicker and their glow swell; mids drive the
  wind that sways them; treble sends sparks up from the lanterns and makes
  their reflections shimmer; each beat releases one to three new lanterns
  and flashes them.
- Silence: a gentle stream of lanterns keeps rising.
- Rendering: CPU effect; at most 42 lanterns and 160 sparks, glow sprites
  cached per size; every frame is fully repainted.
- Selection: `--mode 34`, or `←` / `→`.

## 36. MandalaLoom

A slow tunnel of woven rings. ChromaWeave's weave is mapped onto log-polar
depth, so it becomes concentric bands with sixfold symmetry that travel
steadily outward towards the viewer. Each band has its own thread phase, so
neighbouring rings interlace instead of repeating, and a thin dark seam
separates them. Colour runs from deep indigo at the core to gold at the rim.

- Audio: each clear beat rise launches a gold ring from the centre that
  expands and fades; mids speed up the travel and twist the bands; treble
  adds cyan sparkle on the thread crossings.
- Silence: the bands keep travelling at the base speed.
- Rendering: built on the shared field engine (`effects/field_engine.py`), as
  ChromaWeave: a full-frame GL shader, or a parallel row-tiled NumPy fallback
  of at most 512x288 samples smoothly scaled to the output. The GL shader is
  capped at 1920x1080 pixels and upscaled, as ChromaWeave.
- Selection: `--mode 35`, or `←` / `→`.

## 37. PrismTide

Caustic light on a slow sea. Three domain-warped wave fields, one per colour
channel and slightly offset, drift sideways across the frame, so the thin
bright seams split into red, green and blue lines wherever they cross. Wide
dim swells lie underneath. It reads horizontally, a calm and wide counterpart
to ChromaWeave's mandala.

- Audio: bass deepens and slows the swell and widens the seams; mids open and
  close the offset between the channels, so the dispersion follows the music;
  treble adds white glints where the brightest seams of all three channels
  meet.
- Silence: the sea keeps drifting at the base speed with a narrow split.
- Rendering: shared field engine, as MandalaLoom; the drift wraps seamlessly.
- Selection: `--mode 36`, or `←` / `→`.

## 38. HexLoom

An endless honeycomb of woven rosettes. The plane is cut into hexagonal
cells and every cell is folded twelve times around its own centre, so
ChromaWeave's weave repeats as a seamless tessellated kaleidoscope instead of
one central mandala. Two layers of threads and a petal ring fill each cell,
with a thin bright seam along the cell edges; the lattice turns and drifts
slowly.

- Audio: smoothed bass makes the cells swell; each beat rise sends a wave of
  light outward across the cells from the centre of the screen; mids speed
  up the weave; treble sparkles on the threads and brightens the seams.
- Silence: the lattice keeps turning, drifting and weaving.
- Rendering: shared field engine with the 1280x720 GL budget on large
  screens; drift and weave phase wrap seamlessly.
- Selection: `--mode 37`, or `←` / `→`.

## 39. MoireWeave

Two poles orbit the centre and each sends out fine, slightly wobbling rings.
Where the two ring families cross they form a woven lattice of circles with
bright knots, and their beat pattern appears as wide glowing fringes:
ellipses that travel outward and hyperbolas that swing as the poles move.

- Audio: bass pushes the poles apart, which sweeps the fringes across the
  frame; each beat flashes the lattice; mids speed up the ring travel; treble
  lights the knots where threads of both systems cross.
- Silence: the poles keep orbiting and breathing, the rings keep travelling.
- Rendering: shared field engine with the 1920x1080 GL budget, and 1280x720
  on screens above 1080p like the other weave fields (3.29): at the full
  1080p budget a TV box reached under 12 FPS.
- Selection: `--mode 38`, or `←` / `→`.

## 40. LotusBloom

A mandala of layered glass petals. Four rings of pointed petals (8, 8, 16
and 16) lie around a twelve-rayed jewel, each ring offset by half a petal
from the next and turning slowly against its neighbours. Every petal has a
bright outline, a soft glow towards its tip and woven veins inside; the rings
overlap like coloured glass.

- Audio: smoothed bass opens the flower (all petals grow longer); each beat
  rise sends a bloom of light from the heart out through the rings; mids move
  the veins and speed up the turning; treble sparkles along the outlines and
  brightens the jewel.
- Silence: the flower keeps turning and breathes slowly by itself.
- Rendering: shared field engine with the 1280x720 GL budget on large
  screens; all turning phases wrap seamlessly.
- Selection: `--mode 39`, or `←` / `→`. Spectrum and Waterfall are at
  zero-based indices 40/41; saved settings and presets follow every mode by
  name.

## 41. Spectrum

Classic analyser bars are spaced logarithmically, with peak markers and a waveform line layered over the centre of the screen.

- Audio: log-spaced FFT bands control bar height; beat drives bar smoothing decay; MID_ENERGY shifts base hue; TREBLE_ENERGY modulates waveform overlay line thickness and vertical amplitude.
- Visual notes: this is the plainest diagnostic mode and is useful for checking input levels quickly.

## 42. Waterfall

A scrolling spectrogram stores recent history as rows, with hue encoding frequency and brightness encoding energy.

- Audio: FFT energy fills scrolling rows; beat/mids add row brightness boosts; TREBLE_ENERGY adds a heat-shimmer jitter/offset to newly scrolled rows.
- Visual notes: because it accumulates history, this is the best mode for spotting rhythmic patterns and sustained tonal bands.

---

## Navigation

| Key | Action |
|-----|--------|
| `1` – `9` | Jump directly to modes 1–9 |
| `←` / `→` | Previous / next mode across all 42 modes |
| `Space` or mouse click | Next mode |
| `↑` / `↓` | Adjust intensity for the current mode in ten levels (`1 .. 10`), or adjust FlowField particles by 2,000 |
| `Tab` | Open the settings pane: intensity, background alpha, transition length and the status-overlay switch (`↑` / `↓` select, `←` / `→` change; on the overlay row `→` is on, `←` off) |
| `P` / `Shift+P` | Save / load presets |
| `D` | Open the device picker, or cycle the shared secondary-display mode while span mode is active |
| `F` | Toggle fullscreen |
| `H` / `Shift+H` | Toggle HUD (audio bars, plus the status overlay when it is on) / change HUD detail |
| `Q` / `Esc` | Quit |

Mode changes reset intensity to level 5, the effect's tuned default. Loading a preset can restore a saved custom intensity on purpose.

### Intensity levels

Every effect has ten intensity levels. Intensity is a gain on the beat
signal, and one gain value does not mean the same on every effect, so each
effect has its own gain range (`effects/intensity.py`):

- level 1 is the calmest setting that still follows the music,
- level 5 is the effect's tuned default (gain `0.7`, or `0.6` for Nova),
- level 10 is the strongest setting at which the effect still gains something.

The levels are spaced geometrically, so every step changes the response by a
similar factor. The mid and treble levels handed to the effect are scaled by
the square root of the gain relative to the default (between 0.5 and 1.5), so
effects that hardly use the beat still respond; at level 5 this factor is 1
and the effect looks as it was tuned. The HUD and the settings pane show the
level (`5/10`). Settings and presets still store the gain itself; a gain saved
by an older version is shown as its nearest level, and the next key press
moves to the neighbouring level.

The ranges were measured with `tests/diagnostics/intensity_survey.py`, which
renders every effect with the same synthetic track at nine gains and records
motion and glare. They are a measured starting point, not a judgement by eye.

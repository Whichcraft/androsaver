# Changelog

All notable changes to psysuals are documented here.
Versions follow [Semantic Versioning](https://semver.org/).

---

## [Unreleased]

### Added

### Changed

### Deprecated

### Removed

### Fixed

### Security

---

## [3.29.0] — 2026-12-30

### Added

- 2026-12-30: Branches Weave (`effects/branchesweave.py`, `--mode 12`, right
  after Branches): Branches rebuilt on the field engine as a woven fractal
  tree. Seven trunks fork six times; the shader folds the plane at every fork,
  every branch is a twisted pair of threads, and neighbouring forks close
  into arches. Bass lengthens the trunks, a beat sends a pulse from the centre
  to the tips, mids open the forks and treble lights the fork nodes.

### Changed

- 2026-12-30: Nova Weave moves right after Nova (key `8`, `--mode 7`) and
  Spiral Weave takes Spiral's place (key `9`, `--mode 8`). The other effects
  keep their order, so most `--mode` numbers change; Spectrum and Waterfall
  stay at `--mode 40` and `41`. Saved settings and presets store names and
  are not affected.
- 2026-12-30: Cube is calmer. The steady tumble is about a quarter slower,
  beat kicks on spin and size are about a third softer, the spin caps drop
  from 0.075/0.085/0.05 to 0.055/0.06/0.035 and the size cap from 1.35 to
  1.25.
- 2026-12-30: The large TriFlux triangles turn with the music. Their speed
  now runs from 0.005 per frame in silence up to 0.042 with bass, mids and
  treble (it was 0.010 to 0.019), follows the music faster, and every beat
  rise adds a kick of up to 0.033, capped at 0.06.
- 2026-12-30: Checked the documentation against the code: EFFECTS.md
  describes the calmer Cube, the TriFlux spin and Moire Weave's large-screen
  budget; ARCHITECTURE.md covers replaced effects in `resolve_mode` and the
  large-screen budget; README lists `gl_field.py`, `intensity.py` and
  NEWEFFECTS.md and marks the older AndroSaver verification notes as dated.

### Deprecated

### Removed

- 2026-12-30: The original Spiral (`effects/spiral.py`). Spiral Weave
  replaces it; saved selections of Spiral, by name or by pre-3.23 index,
  resolve to Spiral Weave.

### Fixed

- 2026-12-30: Moire Weave reached under 12 FPS on a TV box at its full
  1080p budget. It now shades 1280x720 on screens larger than 1080p, like
  the other weave fields.

### Security

---

## [3.28.0] — 2026-12-30

### Added

- 2026-12-30: Ten intensity levels per effect (`effects/intensity.py`). Up and
  Down move one level; the HUD and the settings pane show `5/10`. Each effect
  has its own gain range: level 5 is its tuned default, level 1 and level 10
  come from a measurement of every effect at nine gains
  (`tests/diagnostics/intensity_survey.py`), and the levels are spaced
  geometrically. Settings and presets still store the gain; an older saved
  gain shows as its nearest level.
- 2026-12-30: Five effects on the ChromaWeave field engine, placed before
  Spectrum and Waterfall (which move to `--mode 40` and `41`): Spiral Weave
  (Spiral rebuilt: a woven vortex of spiral arms), Nova Weave (Nova rebuilt:
  a sevenfold kaleidoscope of woven rings and stars), Hex Loom (an endless
  honeycomb of woven rosettes), Moire Weave (two ring systems interlacing into
  moire fringes) and Lotus Bloom (a mandala of glass petals that opens with
  the bass). Each has a GL shader and a matching NumPy fallback. The original
  Spiral and Nova are unchanged and stay in the registry.
- 2026-12-30: Shared helpers in `effects/field_engine.py` for field effects:
  `smoothstep`, `add_hue`, `tonemap` and the `BeatRing` beat-launched ring.

### Changed

- 2026-12-30: Intensity also scales the mid and treble levels handed to the
  effect, by the square root of the gain relative to the effect's default
  (0.5 to 1.5; exactly 1 at level 5), so effects that hardly use the beat
  still respond to the level.
- 2026-12-30: Cube has the look of its first version back: a lively steady
  tumble, beat kicks that swing the rotation, a size cap of 1.35, and long
  trailing lines. The satellites draw a ribbon along each corner's path and a
  few echo cubes from 44 stored positions, so their trails end cleanly and no
  trail layer exists that could keep grey residue.
- 2026-12-30: Both Magnetar bodies pulsate with the beat: they swell by up to
  about half their size and flare, the sink a moment after the source, and
  the particle stream beside the source flares with them.
- 2026-12-30: Synapse's size follows the music in both directions: from 48
  dots in silence (previously 70) to 150 in busy passages. Missing dots
  sprout at up to six per second, each with a flash and a small ring at its
  parent; surplus dots fade and retire about twice per second.
- 2026-12-30: Tesseract leaves more trailing lines: eight echoes reaching
  back 24 frames (previously three over six) and a ribbon along the path of
  every vertex.

### Fixed

- 2026-12-30: Synapse's node wander and beat fan-out read the node limit
  (150) instead of the treble level, because a local variable reused the
  name. Nodes therefore wandered about 38 times too fast. They now use the
  treble level as intended, so nodes drift slowly again.

---

## [3.27.0] — 2026-12-07

### Changed

- 2026-12-07: Chromatic drops land as far as possible from the live ripples
  instead of about 0.8 of a ripple's maximum radius beside one, so the rings
  no longer crowd together; rims still cross once they have grown.
- 2026-12-07: Synapse grows with the music: busy passages sprout visible new
  branches from recently fired nodes (up to 150 points, previously 90) and
  quiet passages prune the network back to 70. Firing nodes send out rings,
  arriving signals burst into sparks, signals shift colour along their path,
  and strong beats add red/blue RGB-split fringes. Nearest-neighbour rewiring
  is vectorised so the larger graph stays cheap.

---

## [3.26.0] — 2026-12-07

### Changed

- 2026-12-07: Ferrofluid's spikes are calmer. Their clock runs about a third
  as fast, loudness and sway change gradually instead of frame by frame, and
  the beat spring is softer, so the peaks swell and settle instead of
  trembling.
- 2026-12-07: Cube spins calmly again. Beat kicks applied on every frame of
  a decaying beat held the spin at its cap; now only a beat's rise kicks it,
  the steady spin is back near its pre-3.24 pace, the caps are lower, and the
  satellites orbit and turn more slowly.
- 2026-12-07: Tunnel's gate stars come all the way to the front. They used to
  fade out while still small in the middle of the screen; they now stay
  visible until just before the camera passes through their gate.
- 2026-12-07: Nova starts one intensity step lower. Effects can now declare
  a `DEFAULT_GAIN`; switching modes selects it instead of a fixed 0.7, and
  Nova uses 0.6. Saved presets still restore their own intensity.
- 2026-12-07: Spiral no longer looks like it runs at a low frame rate. Its
  travel per frame used to jump several point spacings on a beat, so the dots
  strobed. Travel is now smoothed, follows the frame time and stays under one
  spacing, each arm has twice as many points, and the point maths runs in
  numpy, so it renders faster than before (about 255 instead of 220 fps in
  the 1080p CPU benchmark).
- 2026-12-07: Magnetar's background is dark. The full-frame field-contour
  wash is gone; only the two magnetars and their particles are visible. One
  magnetar is a source that emits particles, the other a sink that absorbs
  them, and particles flow along the field from one to the other. Motion
  follows smoothed bass instead of a beat shockwave. It also renders much
  faster (about 30 to 230 fps in the 1080p CPU benchmark).
- 2026-12-07: Bubbles no longer piles up into one big layer. The population
  starts at 200 as before, is capped at 260 (was 700), and new bubbles spawn
  at a smooth fractional rate instead of up to 20 per frame. Bubble sprites
  are cached more effectively. Under loud input the frame rate stays flat
  instead of dropping to about 12 fps.
- 2026-12-07: Aurora's band thickness varies by up to 30 % around its nominal
  width, driven by a slow 9-second wave and heavily smoothed mids, instead of
  jittering with the raw mid level every frame.
- 2026-12-07: Chromatic's rings last longer, grow larger and slower, keep
  their brightness longer, and new drops land near a live ring, so
  consecutive rings overlap. Up to 7 rings live at once (was 5).
- 2026-12-07: LiquidLight is dimmer again: glow tops out at 50 % (was 70 %),
  injections are weaker and the dye fades faster. Mean brightness is about
  half of before.
- 2026-12-07: Mandala Loom and ChromaWeave render about twice as fast on
  4K/TV outputs (about four times under frame-rate pressure). On screens above
  1080p the field shaders draw at most 1280x720 and are upscaled; the
  frame-rate governor now lowers that further (it had no effect at 4K
  before); invisible sparkle work is skipped. Prism Tide also follows the
  governor at 4K. Field effects skip the trail fade, since they repaint every
  frame.
- 2026-12-07: FlowField is faster: particle colours come from a lookup table,
  updates reuse buffers, and the app no longer runs a redundant full-screen
  alpha pass for effects that repaint every frame (about 3 ms per 4K frame).

---

## [3.25.0] — 2026-12-07

### Changed

- 2026-12-07: Tunnel is rebuilt. It sometimes seemed to run backwards. The
  tube's radius used to swell with bass and beats and shrink back, colour and
  brightness were tied to screen depth instead of to the rings, ring stars
  spun in alternating directions, and long trails smeared the motion. Rings,
  side lines, colour bands and shards are now fixed along the tube's world
  path, and the camera only travels forward at a smoothed speed (bass and
  mids raise it; it never drops below the base speed). Beats add a short
  surge and a light pulse that rushes towards the viewer. Frames are fully
  repainted, and the frame cost is unchanged.
- 2026-12-07: The GPU path of the shared field shaders is cheaper on large
  screens. ChromaWeave, Mandala Loom and Prism Tide draw at most 1920x1080
  pixels into an offscreen framebuffer that is upscaled with linear filtering;
  ChromaWeave at 4K went from 14.4 ms to 5.3 ms per frame on an AMD Radeon
  integrated GPU. These three, plus Phason and Ferrofluid, now follow the
  quality governor's scale on the GPU as well (new
  `FullscreenField.render_screen`). Previously the GPU path always drew every
  screen pixel.

---

## [3.24.0] — 2026-12-07

### Added

- 2026-12-07: Mandala Loom, a new mode: a slow tunnel of woven rings with
  sixfold symmetry travelling towards the viewer. Beat rises launch a gold
  ring from the centre, mids speed up and twist the bands, treble sparkles on
  the crossings.
- 2026-12-07: Prism Tide, a new mode: caustic light on a slow sea whose seams
  split into red, green and blue lines. Bass deepens and slows the swell, mids
  open and close the colour split, treble adds glints. Both new modes sit
  after Lanterns; Spectrum and Waterfall move to zero-based indices 35/36.
- 2026-12-07: A status-overlay switch in the Settings pane turns the
  top-left status text (FPS, mode, BPM, input) on and off. It is saved and is
  off by default; the audio bars still follow `H`.

- 2026-11-14: Caustics, a new mode: light on the floor of a pool, a shifting
  net of bright lines cast through moving water. Bass sharpens the net, mids
  drive the wind, treble adds glints, beats drop ripples.
- 2026-11-14: Lanterns, a new mode: paper lanterns rising over a dark lake,
  mirrored in shimmering reflections. Bass flickers the flames, mids sway
  them, treble sends sparks up, beats release new lanterns. Both new modes
  sit after Horizon; Spectrum and Waterfall move to zero-based indices
  34/35.

### Changed

- 2026-11-14: Settings and presets saved without effect names are mapped
  through the 3.22 registry order, so any number of later insertions keeps
  old selections on the same effect.
- 2026-12-07: Yantra slows to about 30 % speed while the input is silent and
  eases back to its normal pace within about a second once music plays; its
  speed with music is unchanged.
- 2026-12-07: Tesseract is bigger and easier to read. Every shape now fills
  about 80–90 % of half the shorter screen side (the 24-cell and the
  600-cell-like cloud were about half that). Edges are shaded by depth in the
  fourth dimension, far ones dim and thin, near ones bright and thick. The
  frame is cleared every frame and the trail is three faint, spaced echoes
  instead of twelve stacked copies over the app's screen fade.

- 2026-12-07: FlowField runs much faster on large displays. Its trail stays
  at about 640x360 internally on every screen and the particle count follows
  that size (about 25 000, at most 40 000), instead of rendering at full
  resolution with up to 100 000 particles from 2880x1800 and 3840x2160 up.
  The effect's own frame time at 4K drops from about 15–22 ms to about 8 ms;
  1080p is unchanged.

- 2026-12-07: LiquidLight is much less bright. Dye density now goes through
  a soft tone curve that tops out at 70 % brightness instead of clipping at
  full colour, and the dye fades a little faster, so large areas no longer
  glare.
- 2026-12-07: Ferrofluid's spikes move independently. Each has its own speed,
  phase, height and sway, paced by a clock that runs faster with louder
  music. They also move in quiet passages: there is no longer a beat
  threshold, and beat kicks follow the size of each rise.
- 2026-12-07: ChromaWeave's CPU fallback is about 2.5 times faster at
  3072x1920. Row tiles are computed in parallel, the sample budget is 512x288
  (was 640x360), and the sparkle term is skipped when treble is silent. The
  GPU shader is unchanged.

- 2026-12-07: Horizon travels 15 % faster.
- 2026-12-07: ChromaWeave's shader/CPU plumbing moved into a shared field
  engine (`effects/field_engine.py`) that the two new modes also use; its
  output is unchanged.

### Removed

- 2026-12-07: The Mycelium mode is removed. Every later mode moves down one
  place (with the two new modes, Spectrum and Waterfall end at zero-based
  indices 35/36). Settings
  and presets that selected Mycelium, by name or by a 3.22 index, start on
  Yantra; all other saved selections keep their effect.

### Fixed

- 2026-12-07: Cube no longer leaves grey trails behind its satellite cubes:
  they are drawn straight onto the frame instead of a separate trail layer
  that never faded out fully. The cubes bump with the music again: each beat
  kicks the rotation and springs the scale outward, as in v1.4.2, with the
  1.25 size cap from v2.0.4.

---

## [3.23.0] — 2026-11-14

### Added

- 2026-11-13: Horizon, a new mode: a landscape built from the music. Rows of
  solid mountain ridges shaped by the spectrum scroll toward the camera
  through a valley with lane lines, toward a sun under a sky of stars. It sits
  after ChromaWeave; Spectrum and Waterfall move to zero-based indices 32/33.

### Changed

- 2026-11-13: Spiral fades its trails faster, so the arms stay crisp instead
  of smearing into each other, and draws its periodic cross-rings as larger
  bubbles. This matches the AndroSaver port.
- 2026-11-13: Corridor and Horizon share one spectrum-level helper in
  `effects/utils.py`, which treats infinite FFT values as silence.

### Fixed

- 2026-11-13: With `--gl`, the rotation post-effect no longer shows the
  picture upside down; its shader now samples uploaded frames like the blit
  shader.
- 2026-11-13: Mid and treble levels no longer jump to about forty times their
  normal value when music returns after a pause. Their running averages hold
  while the band falls below a tenth of them, catch up quickly after a silent
  start, and are seeded from the first measured block instead of a fixed 0.1,
  so treble also reacts during the first minute. Published levels are clipped
  to 0..6 like the envelopes. Tuned on a laptop microphone with music playing
  and paused.
- 2026-11-13: One NaN or infinite input sample no longer turns the whole
  audio analysis into NaN for the rest of the session; such samples read as
  silence.
- 2026-11-13: The mid and treble averages tell a pause from a quieter
  passage by the room's noise floor (the 20th percentile of the last second,
  remembered for minutes) and judge pauses on the median of the last second.
  A pause holds the average for as long as it lasts, even with quiet music
  where room noise reaches 30 % of the music level; a quieter passage above
  the noise is followed within seconds instead of about three minutes.
- 2026-11-13: Switching the input device resets the level averages, the DC
  offset, the tempo history and the beat tracker's buffered audio, so a
  quieter new device is no longer muted by the old one's levels.
- 2026-11-13: An input stream that stops delivering audio (an unplugged
  device, an aborted stream) is closed after two seconds, the published audio
  is cleared to silence, and the saved device is reopened by the regular
  retry. The last block no longer stays on screen forever.
- 2026-11-13: Magnetar and FlowField re-seed a small share of their particles
  every frame (Magnetar also those reaching the dipole core). Their particles
  used to merge onto a handful of pixels within seconds to a minute.
- 2026-11-13: ChromaWeave accumulates its weave phase instead of multiplying
  total running time by the live mid level, which made the pattern flicker
  after a few minutes of music. The GL and CPU paths share the change.
- 2026-11-13: Butterflies keep their size over resize round trips between
  different aspect ratios; each round trip shrank them by a quarter.
- 2026-11-13: FlowField's trail fades fully to black instead of leaving a
  dark-grey residue.
- 2026-11-13: GL fields skip uniforms the shader compiler optimised away
  instead of raising.
- 2026-11-13: The audio engine removes a constant DC offset from the input
  before analysis. A laptop microphone delivered +0.20, which kept the RMS
  silence gate from ever engaging, made auto-gain turn effects down and
  shifted drawn waveforms off centre.
- 2026-11-13: Bubbles caps its swell and bubble radius, so loud beats at high
  effect gain no longer stall frames for hundreds of milliseconds.
- 2026-11-13: In CPU mode the trail fade follows a resized screen, so trails
  outside the old area fade again.
- 2026-11-13: A preset morph stores the crossfade length as whole frames, so
  it survives the next start instead of resetting to 45.
- 2026-11-13: Settings and presets store the effect name next to its index.
  Files saved without names are moved past Horizon's slot on load, so a
  saved Spectrum or Waterfall no longer opens as Horizon or Spectrum.
- 2026-11-13: Horizon's star twinkle and ridge glitter follow elapsed time
  instead of the frame count.
- 2026-11-13: Spectrum, Waterfall, Spiral and Bubbles render short or empty
  spectra from external hosts instead of raising, and Aurora renders on
  surfaces five pixels wide or less.

---

## [3.22.0] — 2026-11-13

### Changed

- 2026-11-13: Corridor is rebuilt from scratch as a ride down a solid neon
  corridor: perspective wall, floor and ceiling panels, neon ribs and gates,
  wall light bars that follow the spectrum, a ceiling light strip, floor lane
  lines, fog and a glowing doorway. Each beat sends a pulse of light down the
  corridor. The rounded frames, sparks and trails are gone.
- 2026-11-13: Mobius is a solid, shaded ribbon instead of a wireframe, so its
  lines no longer cross into noise. It stands upright in the plane of the
  screen, spins in that plane and never turns edge-on.
- 2026-11-13: Chromatic draws each ripple as one spectral band of parallel
  strokes instead of three independently warped RGB outlines. Drops stay
  local and land away from each other.
- 2026-11-13: Lattice assigns its FFT bins centre-out, so the low bands drive
  the middle of the grid and neither edge owns the bass.
- 2026-11-13: Magnetar's background contour layer drifts slowly and answers
  bass only slightly, so it shimmers as a backdrop instead of pulsing.
- 2026-11-13: Persistence pulses its solids with the music: the five shapes
  breathe out of step with the bass and mids, and their colours cycle faster
  and spread further apart with the mids. The pulse is applied after the
  viewport fit, so it stays visible instead of being cancelled by it.
- 2026-11-13: Tunnel follows the music again: the ride speeds up with bass
  and mids, the tube widens, the rings brighten and the interior stars spin
  faster. A beat kicks the ride so it surges and settles. The camera path
  stays independent of the audio, and the ride speed stays inside the existing
  limit.
- 2026-11-13: Phason evolves faster with the music. Its wave directions and
  swell stay independent of fast audio changes, so the field never jumps.
- 2026-11-13: Ferrofluid's peaks bounce on a spring kicked by the beats and
  its skin carries a full spectrum instead of a single hue.
- 2026-11-13: Chromatic spreads its drops over the frame and answers treble
  less strongly, so the prismatic outlines interfere less.
- 2026-11-13: SlimeMold seeds its agents across the whole frame instead of a
  central blob, and its colour cycle follows the music faster.
- 2026-11-13: Tesseract keeps a bounded geometry trail, like Cube, so the
  wireframe leaves a fading echo behind it.

### Fixed

- 2026-11-13: Lattice's column activity is balanced across the grid. The
  leftmost column is no longer the liveliest line on the laptop grid.
- 2026-11-13: Chromatic's trail fades fully to black. The multiplicative fade
  stopped a few levels above black and left faint ghost rings behind.
- 2026-11-13: Mobius no longer collapses into a thin sliver: the
  fourth-coordinate rotation rocks instead of turning fully, and its
  perspective scales the whole strip rather than one axis.
- 2026-11-13: Mycelium's branching packet now takes a sibling filament. The
  candidate list was indexed with a negative offset, which Python wrapped
  around, so a packet could branch back onto the filament it had just
  arrived on instead of a neighbour.

---

## [3.21.0] — 2026-11-12

### Changed
- 2026-11-12: Rebuild the Mycelium effect from scratch as a violet hyphal
  network. Three glowing fruiting bodies on a deep indigo ground grow an
  organic, tapering web of filaments; cyan light packets travel along the
  filaments and hand over to another filament at the junctions; amber spores
  drift and germinate into new growth. Bass swells the growth, lights the
  bodies and sends a packet wave out of every body, mids raise the swirl,
  the branching rate and the packet speed, and treble adds tip sparks and
  spore release. The colony keeps a slow heartbeat of its own, so light
  travels even in silence. The mode keeps its place in the registry.
- 2026-11-12: Mycelium renders in about 7 ms per frame at 1920x1080 and at
  3840x2160, against roughly 16.6 ms before the rebuild. The low-resolution
  reaction halo and the per-segment `colorsys` colour lookups are gone;
  filament colours are computed with vectorized `_hsl_batch` calls, and the
  effect draws its own opaque ground instead of relying on a fading frame
  buffer.

### Fixed
- 2026-11-12: Mycelium keeps its filament, tip, packet and spore populations
  inside their caps, no longer lets the tip list grow without bound, and no
  longer silently fails to germinate a spore when the filament pool is full.

### Verification
- 225 unit tests, the headless smoke test for all 33 effects and the
  whitespace check pass. Mycelium's compact visual fixture still matches its
  unchanged baseline. The effect was inspected as rendered frames in silence,
  on a beat and under sustained input.

### Upgrade notes
- No dependency, preset or file-format migration is required. Mycelium keeps
  its registry index, so saved presets and numeric mode indices stay valid.

---

## [3.20.0] — 2026-10-26

### Changed
- Fix invisible/washed-out RGB-only effects in GL composition by preserving
  opaque CPU frames, retaining intended trails and replacing owned feedback.
  Remove Fireworks' per-frame GPU readback and fix Butterflies' edge trapping.
- Preserve simulation state across display/quality resizing, keep fine SlimeMold
  detail on TV outputs, calm Cube/Tunnel/Plasma/Phason, and make Persistence
  respond with smooth direction, speed and colour changes.
- Animate Hyperbolic facets with independent lifting, hinging and sinking plus
  shaded walls and travelling colour waves. Clear CPU/GPU and presentation
  buffers immediately on effect changes, without outgoing image crossfades.
- Remove Morphogenesis and its recipe; 32 registered effects remain.
- Add saved Auto/Laptop/TV visual profiles (`V`, `--visual-profile`), separate
  slow motion response from faster light accents, and use elapsed time in the
  fourteen retuned effects.
- Keep CPU/GL compositing at display size, remove double scaling in Lattice,
  use actual SDL/GL dimensions, scale Cube projection with its canvas, and reset
  TriFlux geometry on resize. Antialias all TriFlux triangle outlines.
- Grow Synapse branches near active parents with gradual births/retirement;
  replace disconnected Hyperbolic tiles with a connected sphere mesh and hidden
  back faces; rework Ferrofluid into metallic liquid with magnetic peaks.
- Remove Mandelbox from the effect registry and implementation.

- **Phason and Ferrofluid rendering** — Add optional fullscreen
  ModernGL shaders for direct and offscreen rendering while retaining the
  portable pygame/numpy fallbacks. Reuse CPU field buffers to reduce per-frame
  allocation overhead.
- **Mycelium** — Make colonies rotate and breathe around their seeds, add
  spectral hyphae and orbital rings, and cap active branches/spores to keep
  drawing work bounded.
- **Spiral and SlimeMold detail** — Refine particle shapes and scale SlimeMold
  resolution with display size so enlarged agents stay smooth.
- **Effect benchmarks** — Allow selected effects and 1080p/4K targets for
  focused performance comparisons.
- **Tesseract** — Drive both 4-D rotation planes with independent bass, mid, and treble energy so the projected form responds more clearly to music.

### Fixed
- **Kaleidoscope post-processing** — Copy the source frame with an explicit destination so the CPU pass works with Pygame's surface API.

### Verification
- 127 unit tests, the headless smoke test for all 32 effects, byte compilation,
  and `git diff --check` passed.
- Started the desktop app with `.venv/bin/python psysualizer.py --gl`; exercised
  affected effects on an AMD/Mesa OpenGL 4.6 context and read back visible
  framebuffers. Verified blank GPU buffers immediately after mode changes.
- SlimeMold rendered into a 3840×2160 GPU framebuffer with 3264×1836 internal
  detail even at quality scale 0.6. Physical TV/audio combinations remain
  device-specific validation.
- Added focused coverage for elapsed-time motion, smooth audio, GL composition,
  resize preservation, facet movement and viewport margins.

### Upgrade notes
- Saved presets use numeric mode indices. Reselect/re-save effects after
  Heartbeat after removing Morphogenesis/Mandelbox.
- `V` cycles Auto/Laptop/TV; `--visual-profile` overrides the saved profile.
  No dependency upgrades, lockfile refresh or major-version migration.

---

## [3.19.0] — 2026-09-28

### Changed
- **Effect visual consistency** — Restored the stable pre-wide-change settings
  for Cube, Bubbles, Aurora, Lattice, and Spiral, and kept Tunnel centered on
  its current path.
- **Audio response** — Improved genre classification and preserved meaningful
  graphics input for quiet, slow music instead of treating it as silence.
- **Large-display rendering** — Increased and aligned the internal resolution
  used by Phason, Mandelbox, and Ferrofluid to prevent TV-only pixelation.

---

## [3.18.0] — 2026-09-23

### Changed
- **Chromatic ripple density** — Reduced the simultaneous ripple cap from 14
  to five while preserving the three RGB-separated outlines per ripple.
- **Spiral audio layers** — Removed the later mid/treble geometry additions
  and restored the original FFT-depth radius response with beat-driven travel,
  spring expansion, and foreground flares.
- **Android/headless framebuffer adapter** — Added a shared CPU
  `Effect.draw_frame()` contract that uses the requested physical framebuffer
  dimensions and returns RGBA arrays for the external GitHub Android builder;
  `PlasmaGL` retains its GPU offscreen override.
- **Live GL viewport sizing** — Use the active framebuffer dimensions when
  presenting, avoiding stale logical-size viewports on EGL or resized surfaces.

### Documentation
- Corrected the effect and architecture references after Lattice's hyperbolic
  warp and morph schema were removed. Lattice now documents its Euclidean grid
  and standard surface crossfade with Hyperbolic.
- Clarified Butterflies' off-screen cocoon startup delay and the current audio
  mappings for Butterflies, Spiral, Lattice, and Chromatic.
- Documented the CPU/GL headless framebuffer initialization contract, including
  the returned `numpy.uint8` shape and the required external renderer for
  `PlasmaGL`.
- Documented that external hosts must reuse effect instances across frames and
  release them when switching or shutting down.
- Corrected effect audio mappings, low-spec particle limits, registry naming,
  and stale TODO guidance.

### Tests
- Replaced obsolete Lattice hyperbolic/schema assertions with bounds checks for
  its current Euclidean scale and shockwave state.
- Added an explicit Butterflies lifecycle warm-up before collecting compact
  visual metrics, so the fixture observes free flight instead of off-screen
  cocoons.

## [3.17.0] — 2026-08-24

### Changed
- **Butterflies courtship simulation** — Replaced the fixed three-pair chase
  with bounded cocoon emergence, nearest-neighbour pairing, mirrored orbiting
  dance, beat-responsive wings, and deliberate pair breakup/re-pairing. The
  effect remains deterministic, resize-safe, and compatible with the
  CPU/Pygame rendering contract.
- **Lattice geometry simplification** — Removed the hyperbolic coordinate warp
  and its shared morph parameter, returning Lattice to Euclidean grid spacing.

### Documentation and verification
- Updated the Butterflies effect reference, architecture resource-safety notes,
  Ubuntu virtual-environment setup, and effect controls description.

## [3.14.0] — 2026-08-21

### Fixed
- **Bounded effect resources** — Capped Bubbles' visual geometry/cache sizes and Fireworks' sustained-beat rocket/ember populations; Fireworks beat bursts now trigger on threshold crossings.
- **Sample-accurate audio callbacks** — Preserved captured callback lengths for beat tracking, retained the newest fixed-size analysis window for long callbacks, and used ADC-domain end times for fallback onset timing.
- **Safe display-context recreation** — Released foreground/background effects and the shared GL renderer before fullscreen or monitor-geometry context changes, then rebuilt them against the replacement context.
- **Reduced-resolution Butterflies trail** — Kept the internal trail at `RES_DIV` resolution, scaled it into the destination, and guarded tiny viewport edge spawning.
- **Space-key mode cycling** — Implemented the documented Space shortcut while preserving device-picker keyboard precedence.
- **Completed GL benchmark frames** — Present and synchronize measured frames, and avoid redundant Pygame-surface blits for direct-GL effects.
- **Non-XRandR display selection** — Use SDL's detected display count and display target when monitor geometry is unavailable.

### Documentation and verification
- Updated README, architecture, effect behavior, and release notes for the completed audit remediation.
- Verified 52 unit tests, the 34-effect headless smoke test, byte compilation, and whitespace checks.


## [3.13.0] — 2026-07-22

### Fixed
- **Headless smoke and benchmark initialization** — Set and restore `config._INITIALIZED` in the test and benchmark harnesses, and release instantiated effects and graphics resources after each run.
- **ModernGL fallback** — `--gl` now falls back to the CPU display path when ModernGL is unavailable or its context cannot be created, avoiding a blank display.
- **GL fade initialization** — Lazily create and resize fade surfaces before using them, including when starting directly in a reduced-resolution effect.
- **Background effect lifecycle** — Release the previous background effect when cycling or loading a preset to avoid accumulating surfaces and GPU resources.
- **Settings resilience** — Handle unavailable config directories and malformed settings/presets without aborting startup; log failed writes and remove temporary files.
- **Idempotent GL cleanup** — Make shared VBO cleanup safe during repeated shutdown paths.
- **Optional librosa fallback** — Handle all import-time failures from the optional beat-tracking dependency and retain the fallback tracker.
- **Effect RNG isolation** — Use per-effect seeded generators in Persistence, FlowField, and Chromatic so their random sequences do not interfere with one another.
- **FlowField particle tuning** — Up/down arrows now add or remove 2,000 particles at a time while FlowField is active, preserving existing particle positions and clamping the range to the supported budget.
- **Display fallback** — Retry failed display initialization with plain CPU/windowed flags instead of repeating an OpenGL failure.
- **Audio teardown** — Make stream stop/close failures best-effort so device fallback can continue and cleanup always clears stream state.
- **Monitor geometry refresh** — Detect monitor size and position changes even when the monitor count is unchanged, then rebuild span children.
- **GL diagnostics** — Report ModernGL import failures while retaining the CPU fallback.
- **Offscreen framebuffer ownership** — Document renderer-owned FBO caching and let effects detect cache eviction before reusing retained references.
- **Beat-tracker lifecycle** — Make release idempotent and safe against analysis submission races.
- **Persistence geometry** — Increased the geometric figure target to roughly 80% of render height and removed the outgoing treble flash circles.
- **Persistence projection scale** — Enlarged the camera focal scale so the outer geometric figures visibly fill most of the viewport instead of appearing undersized.
- **Persistence viewport calibration** — Calibrated the projection against rendered bounds so the outer figures target approximately 80% of viewport height.
- **SlimeMold edge indexing** — Clamp particle deposit coordinates to the actual trail dimensions to prevent resize/rounding-induced `IndexError` crashes.
- **Aurora first-frame initialization** — Allocate the reusable wave buffer during construction so the first frame cannot assign through `None`.
- **Mycelium small-display initialization** — Initialize display dimensions before seeding tips and clamp tiny-display tip radii to a valid random range.
- **Signal-safe pygame shutdown** — Defer pygame/audio teardown until the main loop exits so Ctrl-C cannot uninitialize a surface during an active effect draw, and make repeated shutdown requests harmless.
- **TV display tuning** — Use a finer Slimemold render grid on TV-sized displays while retaining its chunkier laptop profile.
- **Laptop motion tuning** — Reduce high-energy motion, jitter, and perspective speed in Cube, Tunnel, and Corridor on smaller displays without changing the large-TV response.
- **Synapse living topology** — Add and remove bounded connection points during runtime, rewire nearest-neighbour edges safely, and give nodes smooth anchor-based wandering.
- **Renderer recreation lifecycle** — Force foreground and background effects to rebuild after fullscreen or monitor-context changes, even when the resolution is unchanged.
- **Shutdown resource cleanup** — Release active effect-owned resources before releasing the shared renderer and pygame display.
- **Corrupt settings recovery** — Treat invalid UTF-8 settings files like other malformed settings and fall back to defaults.
- **Signed monitor geometry** — Parse monitors positioned left of or above the primary display in `xrandr` layouts.
- **Benchmark GL state** — Keep a failed benchmark context attempt local so later benchmark runs can retry ModernGL.
- **Benchmark command entrypoint** — Make the documented `python benchmarks.py` command execute the benchmark instead of exiting silently.
- **Preset corruption recovery** — Ignore invalid UTF-8 and non-object entries in saved presets without aborting startup.
- **Monitor query failure handling** — Preserve the last known monitor layout when `xrandr` is temporarily unavailable.
- **Shader allocation cleanup** — Release compiled shader programs when VAO creation fails.
- **Span child shutdown races** — Make child termination and kill operations safe when processes exit concurrently.

### Documentation
- Added headless smoke-test, benchmark, and `unittest` commands to the README.
- Corrected the README version/Python badges, runtime requirements, control descriptions, project tree, and silent-audio wording.
- Corrected architecture details for spectral flux, silence decay, direct GL rendering, and removed volatile line-count claims.
- Updated the effect catalog's FlowField particle range.
- Updated the release version to 3.13.0 in the application and README.
- Historical implementation notes use review identifiers only; they do not refer to a required review-artifact file.

### Tests
- Added automated tests for audio callback padding/truncation, genre warm-up, device fallback, UTF-8 settings/preset corruption, signed monitor geometry, transient `xrandr` failure, shader allocation cleanup, resize behavior, child-process races, benchmark CLI parsing, and idempotent GL release. The test count is intentionally maintained by the test suite rather than hardcoded here.
- Added coverage for FlowField's 2,000-particle interactive adjustment steps.
- Added coverage for failed stream teardown, monitor geometry changes, display fallback flags, FBO cache ownership, seeded effect initialization, and beat-tracker shutdown races.
- Added regression coverage for Aurora, Mycelium, Slimemold, and Synapse first-frame/render paths.
- Added coverage for display-aware Slimemold resolution and laptop motion scaling inputs.
- Added a GitHub Actions matrix for Python 3.10 and 3.12 with native Pygame dependencies, unit tests, and the headless smoke test.
- Hardened partially initialized display cleanup so `__del__` cannot fail when child-process state was never created.

> Audit note: historical review entries below use review-era wording. In the current implementation, `pygame.surfarray.pixels2d()` is indexed as `(x, y)`; FlowField and Magnetar therefore intentionally use `pix[ix, iy]`. SlimeMold's NumPy trail remains row-major `(y, x)` and transposes only when copying to the Pygame surface.

## [3.11.0] — 2026-06-24

### Fixed
- **Screen cleared on effect change** — `_switch_mode()` now calls `self.display.target.fill((0, 0, 0))` unconditionally after capturing the previous frame, so the new effect always starts on a clean black surface regardless of GL/non-GL mode.
- **Slime mold broadcast error** — Fixed `pix[:] = colors` → `pix[:] = colors.T` in `slimemold.py:150` where `pixels2d` returns `(W, H)` but the trail/color array is `(H, W)`.
- **HUD trail spacing missing variable** — Added `spacing = 3` in `_render_hud()` to fix `NameError` when drawing multiband bars.
- **FlowField index swap** — Corrected `pix[ix, iy]` → `pix[iy, ix]` in `flowfield.py` to align with `pixels2d` returning `(W, H)` layout.
- **Magnetar index swap** — Corrected `pix[ix, iy]` → `pix[iy, ix]` in `magnetar.py` to align with `pixels2d` `(W, H)` layout.
- **Genre weight flux glitch** — Stored weighted spectrum in `_prev_spectrum` instead of raw spectrum, so `apply_genre_weights()` between frames no longer causes a one-frame spectral flux spike. (M27)
- **Waveform double-copy** — Replaced `self._waveform = mono.copy()` with in-place `self._waveform[:] = mono` to avoid an unnecessary allocation on every audio callback. (M28)
- **False first-frame beat** — Added `_first_frame` flag to skip beat detection on the very first audio frame, preventing a phantom beat from zero-initialized `_prev_spectrum`. (M29)
- **Smooth-FFT half-value first frame** — Changed `_smooth_fft` init from `np.zeros(...)` to `None`; first frame copies spectrum directly instead of averaging with zeros. (M30)
- **Band-energy warmup** — Raised `_flux_avg`/`_mid_avg`/`_treble_avg` initial values from `1e-6` to `0.01`/`0.1`/`0.1` so band-energy ratios are reasonable on the first few frames. (M29 follow-up)
- **UI rect negative width** — Clamped `config.WIDTH - 60` with `max(1, ...)` in device picker to prevent `pygame.Rect` from receiving a negative width on tiny windows. (M33)
- **Preset duplicate "name" key** — Removed `"name"` from the preset entry dict before passing to `settings.save_preset()`, which already inserts `{"name": name, **data}`. (I34)
- **Private method called externally** — Renamed `DisplayManager._spawn_child()` → `spawn_child()` and updated the call in `psysualizer.py` to use the public name. (I35)
- **GL surface upload duplication** — Extracted `_upload_surface()` helper shared by `blit()` and `surface_texture()`, reducing code duplication in texture upload logic. (I36, I37)
- **Redundant X11 round-trips** — Reduced `reposition_window_fix()` calls from 60 frames down to a single call at `tick == 0`. (I41)
- **AudioEngine.release()** — Added a public `release()` method that cleans up the stream and beat tracker; `_quit()` now calls `self.audio.release()` instead of manually accessing `beat_tracker`. (I46)
- **Aurora NameError** — Fixed `k_unit = math.tau / W` → `k_unit = math.tau / config.WIDTH` in `__init__()` where `W` was never defined. (C1)
- **Init ordering / orphan children** — Moved `_setup_signals()` and `atexit.register()` before `_init_audio()` and `spawn_span_children()` to close the gap where an exception could leak child processes and zombie audio threads. (C2, M24)
- **GL FBO viewport** — `render()` now sets `ctx.viewport` to the FBO dimensions when rendering offscreen, fixing clipped rendering on non-default-sized framebuffers. (C3)
- **GL double-release** — `release()` nullifies all released GL objects (`_blit_tex`, `_feedback_tex`, `_vbo`, VAOs, programs) to prevent undefined behavior on accidental double-release. (C4)
- **Triflux resize handling** — Replaced stale `config.WIDTH/HEIGHT` references with `self._W/self._H` from `surf.get_size()`, triggering grid rebuild on resize. (M21)
- **Mycelium resize handling** — Same migration from `config.WIDTH/HEIGHT` to `self._W/self._H` with auto-rebuild of core positions. (M22)
- **Bubbles resize handling** — Same migration; `_make()` converted from `@staticmethod` to instance method using `self._W/self._H`. (M23)
- **Child wait timeout** — `child.wait()` in span-mode respawn loop now uses `timeout=1` to prevent indefinite blocking. (M25)
- **Beat tracking bare except** — Bare `except Exception: return` now prints a diagnostic before returning. (M26)
- **AudioEngine `__import__("sys")`** — Replaced runtime `__import__("sys")` with top-level `import sys` across all modules. (I38, I39, I40)
- **Regression tester init flag** — `run_all_tests()` now sets `config._INITIALIZED = True` after pygame setup. (M31)
- **UI device picker negative visible** — Clamped `visible` with `max(0, ...)` to prevent negative range on tiny screens. (M32)
- **Settings PermissionError** — `save()` and `_write_presets()` catch `(PermissionError, OSError)` to handle write-protected config dirs gracefully. (M34)
- **Silence beat floor scope** — `silence_beat_floor` is now defined in both `if self.is_silent:` and `else:` branches, preventing a potential `NameError` during silence transitions. (I32)
- **settings.py: PermissionError handling** — Added try/except to `save()` and `_write_presets()` to handle write-protected directories gracefully.
- **config.py: RNG_SEED=0 seeding** — `RNG_SEED` now seeds the RNGs when `PSYSUALS_SEED=0` is explicitly set; previously `0` was treated as falsy and ignored. (I42)
- **Benchmarks config restore** — Wrapped benchmark body in `try/finally` to always restore `config.WIDTH/HEIGHT`. (I43)
- **Smoke test env var placement** — Moved `os.environ['SDL_VIDEODRIVER'] = 'dummy'` from module level into `run_smoke_tests()`. (I44)
- **Corridor unused import** — Removed `import numpy` from corridor.py. (I45)
- **Presets in-memory append** — New presets are appended to `self.presets` directly instead of reloading from disk after every save. (review I8)
- **Waterfall grid ROWS/COLS** — Removed leftover `classmethod` keyword and unused `ROWS`/`COLS` class attributes after resolution-aware grid migration. (review C1, I32)
- **Cube projection args** — `_project()` / `_project_sat()` now accept `W, H` explicitly via `_target_size()` instead of relying on stale config globals. (review C2, I42)
- **Effect init order / seed plumbing** — Reordered `super().__init__()` before `_rng` in `fireworks`/`butterflies`/`mycelium`; migrated `triflux`, `synapse`, `fireworks`, and `mycelium` from `random.*` to `self._rng.*` for full seed reproducibility. (review M21, I10)
- **Config initialized guard** — Added `config._INITIALIZED` flag and `assert_initialized()`; called at start of every `Effect.__init__()` via the base class. (review M23, M25, I40)
- **Spectrum bar width guard** — Clamped `bar_w - 2` with `max(1, ...)` to prevent negative-width `pygame.Rect`. (review I41)
- **Butterflies scaled surface pre-allocation** — Pre-allocate `_scaled` surface and reuse `pygame.transform.scale(dest=...)` to avoid per-frame surface allocation on resize. (review I39)
- **GL context attributes guard** — `gl_set_attribute` calls are now only made when `_gl_attrs_set` is `False`, preventing silent ignores on display re-open. (review I5)
- **Smoke test window size** — Changed headless test window from `1×1` to `320×240` for compatibility with stricter SDL compositors. (review I6)
- **Benchmarks config restore** — Benchmark restore `config.WIDTH`/`HEIGHT` after run. (review I7)
- **Presets append-only** — `save_preset()` is now append-only with a separate `_write_presets()` for disk writes, never mutates existing entries. (review I8)
- **Span mode xrandr re-query** — `requery_xmonitors()` is called before respawning dead child processes to detect hotplug changes. (review I9)
- **Dead import removal** — Removed unused `math`/`random` imports from corridor, bubbles, triflux, cube, waterfall, spectrum, and synaes. (review I33–I38)
- **Span child zombie leak** — Call `.wait()` before respawning dead span children to prevent zombie process accumulation. (review I28)
- **Negative mode index from settings** — Clamp `mode_idx` with `max(0, ...)` to prevent out-of-bounds access on corrupt settings.
- **`_hsl_batch` parameter order** — Reordered signature to `(h, s, l)` matching `hsl()` convention and updated all callers to use keyword arguments. (review I29)
- **Slime mold axis swap** — Corrected NumPy row-major indexing (`[y, x]`) in trail sensing and deposit to fix diffusion direction on non-square screens. (review M18)
- **Beat tracker flag race** — Removed premature `_analysis_running = False` from early-return and exception paths; `finally` block now handles all exits exclusively. (review M20)
- **Font fallback chain** — Replaced single `SysFont("monospace")` with a fallback chain (`monospace`, `Courier New`, `DejaVu Sans Mono`, etc.) for HUD, settings pane, device picker, and tap-tempo display. (review I27)
- **Missing settings default** — Added `effect_gain: 0.7` to `settings._DEFAULTS` for consistent first-run behavior.
- **Narrow genre weights** — Expanded genre frequency weights from 20 bins to the full 512-bin FFT spectrum with proportional band slicing per genre. (review M19)
- **Thread-per-analysis overhead** — Replaced `threading.Thread` with `ThreadPoolExecutor(max_workers=1)` in beat tracking to reduce thread creation churn and ensure orderly shutdown.
- **Dead code removal** — Removed unused `pygame.image.to_string` conditional branches in `GLRenderer` and unused `silence_beat_floor` assignment in `psysualizer.py`.
- **Genre detection accumulator bound** — Reset unconditionally every 300 frames regardless of genre match, preventing unbounded growth during prolonged silence or near-silence. (review I30)
- **Genre detection reset race** — Moved accum/frame reset inside the lock (`core/audio_engine.py:74-76`) so the callback cannot interleave and lose a frame's contribution. (review I31)
- **Magnetar scaled surface** — Lazy-init `_scaled` from `surf.get_size()` in `draw()` to handle render target size changes (`effects/magnetar.py:60-61`).
- **Audio callback exception logging** — Changed bare `pass` to `traceback.print_exc()` in the audio callback exception handler so FFT/buffer errors are visible. (review M2)
- **Fade surface pre-allocation** — Pre-allocate a single fade surface and re-fill with `fill()` on alpha change instead of allocating a new `pygame.Surface` every ~5 seconds. (review M7)
- **Möbius treble dead code removed** — Removed unused `_u_off` attribute and dead treble-driven longitude code; treble now contributes to rotation speed instead. (review M9)
- **Waterfall resolution-aware grid** — Derived grid dimensions from `config.HEIGHT`/`WIDTH` via `_grid_dims()` instead of hardcoded 100×80. (review M10)
- **Spectrum peak marker clamp** — Peak markers in `Bars` only draw when `bar_h > 0`, preventing orphan peaks above zero-height bars. (review M11)
- **Config initialization guard** — Added `config.assert_initialized()` and `_INITIALIZED` flag to catch effects accessing WIDTH/HEIGHT before display init. (review M12)
- **Spectrum uses surf.get_size()** — `Bars` derives all drawing dimensions from `surf.get_size()` instead of `config.WIDTH`/`HEIGHT` globals. (review M13)
- **Flatten open_input_stream candidates** — Pre-flatten candidate list before iteration to eliminate redundant `preferred_input_candidates(None)` double expansion. (review M14)
- **PlasmaGL lazy fallback init** — CPU fallback surface and meshgrid arrays are now rebuilt on resolution change via `_ensure_fallback(w, h)`. (review M15)
- **Remove list() in audio callback** — Removed unnecessary `list()` conversion in `np.diff(list(self._beat_times))` in the real-time audio callback to reduce allocation pressure. (review M16)
- **10+ effects surf.get_size() migration** — Migrated branches, yantra, nova, spiral, tunnel, heartbeat, synapse, chromatic, lissajous, mobius, aurora, and corridor from `config.WIDTH`/`HEIGHT` to `surf.get_size()` for all drawing coordinates. (review M17)
- **Display index validation warning** — Added warning message when `display_idx` falls back to 0 due to out-of-range value. (review I1)
- **Pygame display info cache** — Cached `pygame.display.Info()` result in `_auto_res_div()` with invalidation on dimension change to avoid per-frame video driver queries. (review I4)
- **Rebuild effects dimension guard** — `_rebuild_effects` skips the full release-and-recreate cycle when `(WIDTH, HEIGHT)` hasn't changed. (review I14)
- **Remove list() in tap tempo** — Removed unnecessary `list()` conversion in `np.diff(list(self.tap_times))`. (review I15)
- **Butterflies BLEND_RGB_MAX** — Changed `BLEND_RGBA_MAX` to `BLEND_RGB_MAX` on 24-bit RGB trail surface for correctness. (review I16)
- **Corridor/Persistence RES_DIV** — Set `RES_DIV = 2` on both effects to reduce fill-rate cost at high resolutions. (review I17)
- **Waterfall np.random in hot loop** — Replaced `random.random()` calls in the hot draw loop with a single `np.random.uniform()` per row. (review I18)
- **Settings save on quit** — Moved `_save_settings()` into `_quit()` so settings persist on SIGINT/SIGTERM/KeyboardInterrupt, not just Q/window-close. (review I20)
- **Benchmark GL resource leak** — Call `vis_gl.release()` between benchmark iterations to free GPU resources. (review I21)
- **Aurora quad soft-fade** — Reduced glow/core color opacity on aurora quads near clip boundaries to prevent hard horizontal clip lines. (review I22)
- **PlasmaGL fallback _render_div** — CPU fallback now uses `_render_div()` instead of hardcoded `// 4` for resolution-adaptive sizing. (review I23)
- **Beat onset threshold 0.22s** — Reduced minimum inter-onset interval from 0.28s (~214 BPM) to 0.22s (~273 BPM) for breakcore/psytrance compatibility. (review I24)
- **qmd.yml glob scope** — Scoped `source` glob pattern to `[!.]*.py` with `__pycache__`/`.venv` exclusions. (review I25)
- **Beat tracker shutdown** — Call `self.audio.beat_tracker.release()` in `_quit()` to shut down `ThreadPoolExecutor` gracefully. (review I26)
- **Slime mold axis swap** — Corrected trail array shape `(W, H)` → `(H, W)` and all indexing to numpy row-major `[y, x]`. (B1)
- **Corridor infinite surface leak on resize** — `_init_surfs()` now receives `(W, H)` from `draw()`; split semicolon-chained statements. (B2, I13)
- **Aurora division by zero** — Added `max(tot_w, 1e-6)` guard in harmonic weight normalization. (B3)
- **Chromatic stale radius fade** — Re-read `r = ring[2]` after mutation; safe filter-then-iterate ring removal. (B4)
- **Fireworks ember destructure** — All 7 mutable positional fields (x, y, vx, vy, hue, radius, life) explicitly written per frame. (B5)
- **Fireworks sub-pixel zoom drift** — `int(W * zoom)` → `round(W * zoom)` to prevent centering error accumulation. (B6)
- **Lattice aspect-agnostic scaling** — `min(W, H) / 640.0` for glow thickness and shockwave width. (B8)
- **Butterflies trail surface on resize** — Fresh `pygame.Surface(surf.get_size())` on size mismatch instead of stale scaled surface. (B9)
- **IS_GL compositing inversion** — Guard in `_render()` skips fade/background/crossfade blits for IS_GL effects; backbuffer shows correctly behind SRCALPHA overlays. (B16)
- **Aurora phases on resize** — `_phases` now rebuilt alongside `_ks` on resize to stay in sync with harmonic structure. (B7)
- **Duplicate SIGINT handling** — Removed outer `try/except KeyboardInterrupt` in `__main__`; signal handler now owns all cleanup. (B11)
- **Preset bg_vis RES_DIV** — `_update_target_res()` re-called after creating new `bg_vis` from preset to account for background render divisor. (B12)
- **Persistence RES_DIV** — Changed `W, H = surf.get_size()` to `self._render_size()[:2]`; draw to private `_scaled` surface at reduced resolution then scale up. (B13)
- **BeatTracking `__import__("sys")`** — Replaced runtime import with top-level `import sys`. (B14)
- **DisplayManager `__import__("sys")`** — Replaced runtime import with top-level `import sys`. (B15)
- **Magnetar np.full → scalar** — Replaced per-frame `np.full(n, val)` allocation with scalar passed directly to `_hsl_batch`. (O5)
- **Aurora wave pre-allocation** — Pre-allocate `self._wave` on init/resize instead of per-ribbon `np.zeros` in the hot draw loop. (O8)
- **Lattice scaled surface cache** — Cache `self._scaled` and reuse via `pygame.transform.scale(dest=...)` to avoid per-frame surface allocation. (O9)
- **AudioEngine _band_bounds guard** — Added `if size else 0` to prevent negative start index on zero-size arrays. (I4)
- **Tunnel unused import** — Removed unused `import numpy` from tunnel.py. (I10)
- **Butterflies dead code** — Removed commented-out antenna drawing code. (I11)
- **Corridor semicolons** — Split `pygame.Surface(…) ; fill(…)` onto separate lines. (I13)
- **Fireworks docstring** — Corrected stale "tunnel with fireworks" description to "fireworks display". (I14)
- **Chromatic shadowed ring** — Renamed loop variable `ring` → `entry` to avoid shadowing the outer loop variable. (I15)
- **Magnetar r3 pre-compute** — Pre-computed `r3 = r2 * r + 0.1` once instead of repeating it in both dipole field components. (I19)
- **Lattice FFT_START_BIN constant** — Extracted magic number `3` into module-level `_FFT_START_BIN`. (M4)
- **Tunnel MAX_TRIS constant** — Extracted magic number `30` into class constant `MAX_TRIS`. (M5)
- **Yantra backward loop comment** — Added comment explaining the reverse ring iteration. (M7)
- **Lissajous symmetry rotation reuse** — Pre-computed `sym_ca_sa` list to avoid redundant `cos`/`sin` calls in the second loop. (M8)
- **Butterflies short FFT guard** — Guarded `fft[:6]` with `min(6, len(fft))` to prevent silent partial-array mean on small FFTs. (M9)
- **_hsl_batch scalar default** — Changed `s=1.0` to `s=np.float32(1.0)` so the default matches the dtype used by array inputs. (I1)
- **_cached_info ClassVar** — Added `from typing import ClassVar` and annotated `_cached_info` as `ClassVar[...]` to accurately reflect its class-level scope. (I2)
- **GLRenderer FBO cache cap** — `offscreen()` now evicts the oldest entry when the cache exceeds 8 FBOs, preventing unbounded growth during resize. (I3)
- **Butterflies pair offset constants** — Extracted magic numbers `0`, `(300,700)`, `(800,1400)` into named class constants `_PAIR_OFFSET_1` etc. (I12)
- **Palette tuple docs** — Added index comment documenting `(target_hue, drift_speed, sat_boost, trail_alpha)` layout. (I20)
- **Genre detection throttle** — `detect_genre()` now called every 60 frames during silence instead of every frame, reducing lock contention during prolonged idle. (I21)
- **PlasmaGL FBO cache** — Handled by the same `gl_renderer.py` cap; `_fbo_cache` delegates to the already-capped `r.offscreen()`. (M10)
- **Seeded RNG in 4 effects** — Added `self._rng` to tunnel, corridor, bubbles, and butterflies; replaced `random.*` calls with `self._rng.*` for full seed reproducibility. (I8)
- **Heartbeat namedtuple** — Replaced positional list-of-7 ring state with a typed `_Ring` NamedTuple. (I16)
- **Mycelium _hsl_batch** — Batched two per-segment `hsl()` calls into one `_hsl_batch` call, reducing Python-level `colorsys.hls_to_rgb` invocations. (M2)
- **SlimeMold _reset_sim → _reset_or_resize_sim** — Renamed to reflect dual purpose (constructor + resize handler). (M3)
- **Lissajous list(zip) → direct array indexing** — Replaced `list(zip(sx_arr.tolist(), sy_arr.tolist()))` with direct array access; hoisted `h_arr` outside the passes loop to avoid redundant hue recomputation. (O3, O4)
- **HUD background to UIManager** — Moved `_hud_bg` surface from `VisualizerApp` to `UIManager.draw_hud_background()` for better encapsulation. (I7)
- **Aurora fade pre-computation** — Pre-computed fade factors per vertex with numpy outside the per-quad inner loop, replacing per-polygon int divisions with vectorized operations. (M6)
- **Chromatic _wave_points numpy vectorization** — Replaced Python per-point for loop with numpy vectorized operations for all 72 points × 3 channels × 14 rings. (O10)
- **Butterflies _Pair.draw() seeded RNG** — Pass `self._rng` through to `_Pair` and `_Butterfly` classes, replacing `random.*` with `self._rng.*` in the hot draw loop and all helper methods. (O11)
- **Nova list(zip) → np.column_stack** — Replaced `list(zip(xs.tolist(), ys.tolist()))` with `np.column_stack([xs, ys])` in per-layer per-sym loop. (O13)
- **Effects __init__ import guard** — Noted that all effects already defer to `__init__`, mitigating the fragility concern. (I5)
- **FlowField pre-allocated arrays** — Pre-allocated `_angles`, `_ir`/`_ig`/`_ib`, and `_colors_arr` to avoid per-frame `np.zeros` and uint32 array allocation in the hot loop. (O6)
- **Lattice beam drawing dedup** — Factored duplicated horizontal/vertical beam drawing into `_draw_beam()` helper, reducing ~40 lines to 8. (I17)
- **Lattice _resize split** — Split `_resize` into `_init_surfaces()` (surface/geometry) and `_build_grid()` (grid nodes/column peaks) for cleaner separation. (I18)
- **Corridor spark struct-of-arrays** — Replaced per-spark dicts with fixed-size numpy arrays (`_sz`, `_shue`, `_sox`, `_soy`) and in-place compaction, eliminating dict allocation overhead for up to 100 sparks. (O12)
- **Tunnel triangle struct-of-arrays** — Replaced per-triangle dicts with fixed-size numpy arrays (`_tz`, `_tpt`, `_trot`, `_trvel`, `_tsize`, `_thue`) and in-place compaction, eliminating dict allocation overhead for up to 30 triangles. (O14)
- **UIManager use target.get_size()** — Replaced `config.WIDTH/HEIGHT` with `target.get_size()` / `target.get_width()` / `target.get_height()` in all cached surface checks and positioning, removing stale-config risk. (I22)
- **GL renderer pre-allocated upload buffer** — Replaced `pygame.image.tostring` (8 MB per-frame bytes allocation) with a pre-allocated numpy buffer filled via `pixels3d`/`pixels_alpha` views, eliminating per-frame 8 MB allocation in the GL blit path. (O15)

## [3.10.0] — 2026-06-22

### Changed
- **Mycelium** — Completely reworked from a single central burst into a multi-colony bioluminescent hyphae network with rotating satellite rings and swirling orbital spore particles.
- **Persistence** — Reworked nested rotating polygons into 3D perspective projection space with depth cueing (depth-based thickness and brightness shading) and non-coplanar axis rotation.
- **Butterflies** — Reverted to the stable April 2026 version to remove size variations and swarm forces, restoring classic chase/orbit motion behavior.
- **FlowField** — Shifted initial resolution divisor to start 2 levels faster (`RES_DIV = 3`).
- **Lattice** — Shifted initial resolution divisor up by 1 level to start 1 level faster.
- **TriFlux** — Moderated active rotation speeds, spin acceleration, and damping to reduce jitter and make the effect less nervous.

### Fixed
- **deque keyword crash** — Resolved Python < 3.10 startup crash by using positional arguments for `deque` in `psysualizer.py`.
- **Signal handler AttributeError** — Robustly delayed signal setup during initialization and added safety checks in `_quit()` to avoid referencing undefined display/audio managers.
- **ModernGL resource leak** — Released GPU shader programs and VAOs explicitly on `release()` in `PlasmaGL`.
- **Unbounded cache growth** — Quantized bubble surface cache keys to multiples of 8 and enforced a cache capacity limit of 128 in `Bubbles` to prevent memory leaks.
- **Branches recursion performance** — Optimized recursive tree rendering to scale depth based on `config.LOW_SPEC` settings.
- **Pygame image deprecation** — Updated `pygame.image.tostring` calls to `to_string` in `GLRenderer` to align with modern Pygame-ce.
- **Regression tester path** — Resolved relative path glob check to use absolute paths based on `__file__`.
- **UI Font scale on resize** — Added dynamic recalculation of font sizes in `UIManager` when window size/resolution updates.
- **Audio Callback Blocksize Jitter** — Padded/sliced incoming audio chunks in `AudioEngine` to prevent failures when the host ALSA/PortAudio block size varies.
- **Division-by-zero check** — Added safety checks in `Butterflies` boundary repulsion to prevent crashes on tiny viewport sizing.

## [3.9.0] — 2026-06-19

### Changed
- **Lightweight Dependencies** — Moved `librosa` from core requirements to an optional setup step. The visualizer and beat engine remain fully functional without it, drastically reducing installation size and time.
- **HUD Readability** — Added a semi-transparent black background panel behind both the top-left HUD text lines and the bottom-left multiband energy bars to guarantee visibility during dark, bright, or chaotic visuals.
- **Silence & No-input Modulations** — Added dynamic LFO (low-frequency oscillator) and soft heartbeat BPM-based modulation to visual idle parameters (beat decay, mid/treble floors) when silent or when no audio device is active, keeping visuals organic and avoiding static freezing.
- **Performance `--low-spec` Mode** — Added a `--low-spec` command-line argument that caps frame rate at 30 FPS and dynamically halves the active particle, slime agent, neural node/signal, and Mycelium growth budgets in performance-heavy effects (FlowField, SlimeMold, Vortex, Bubbles, Mycelium, Synapse).
- **Cleanup** — Purged `BUGS.md`, empty `results/` folder, and cleared tasks in `TODO.md`.
- **Bootstrap and hardening** — restored a runnable entrypoint, split the CPU/ModernGL architecture, added smoke tests and benchmarks, modularized the app, tightened dependencies, improved beat/BPM detection, hardened startup validation, and added regression checks for the registry contract.
- **Audio startup fallback** — startup now prefers concrete input devices (such as PipeWire/Pulse or explicit hardware devices) before falling back to Linux's generic `default` wrapper, reducing ALSA startup failures that aborted the app before the UI appeared.
- **Silence handling** — added RMS/FFT-based silence detection with hysteresis so effects drop to a deliberate low-motion idle level before and after tracks instead of reacting to noise-floor normalization spikes.
- **Crossfade scaling** — cached the scaled previous-frame surface used during mode crossfades, reducing repeated full-frame scaling work on every transition frame.
- **Aurora** — ribbon fills now use successive strip quads instead of one large polygon per band, avoiding the straight-line/spoke artifacts seen on Android.
- **FlowField** — removed the edge recycling behavior so particles wrap across the full viewport and no longer leave a dark border.
- **Butterflies** — trail scaling now uses a cached resize-aware surface instead of allocating a fresh full-screen scale result every frame.
- **Butterflies** — wing polygons are now pre-rendered into cached flap frames and rotated from those masks instead of being recomputed every draw.
- **Butterflies** — boundary handling now bounces butterflies back into view instead of pinning them to the edge.
- **Butterflies** — added light cohesion/separation steering so the swarm does not collapse into a single clump.
- **Butterflies** — centralized the main motion and lifecycle tuning values into named constants for easier adjustment.
- **HiDPI scaling** — internal render divisors now adapt to the actual display size so low-res effects stay sharper on large screens without forcing every frame to full resolution.
- **Magnetar** — particle density now scales higher on large displays, and the internal particle state is rebuilt on resize so the field stays full after geometry changes.
- **SlimeMold** — increased internal simulation fidelity, added resize-safe buffer rebuilds, and smooth-scaled the output to reduce chunky Android pixels.
- **Möbius** — removed the interior longitude wires so the band reads cleanly without straight cross-lines.
- **Chromatic** — replaced concentric RGB circles with wavy chromatic raindrop ripples that read properly on Android.
- **Mycelium** — reworked from a single center-out burst into a multi-colony swirling growth pattern for fuller, more psychedelic screen coverage.
- **Synapse** — bounded live pulse count and cascade fan-out to prevent runaway signal growth and improve stability on lower-power platforms.
- **Vortex** — feedback upscaling now reuses a cached surface and recreates internal buffers cleanly on resize.
- **Vortex** — the feedback zoom/rotation step now runs through a GL shader when ModernGL is available instead of relying solely on CPU rotozoom.
- **Vortex** — centralized the main launch, trail, feedback, and culling tuning values into named constants.
- **Random updates** — batched several scalar random paths into `numpy` vector draws and added optional `PSYSUALS_SEED` session seeding for reproducible runs.
- **Audio reactivity** — fixed FFT band handling so genre and energy calculations clamp safely to the available spectrum instead of assuming fixed bin ranges.
- **Import hygiene** — removed unused imports, lazy-loaded optional `librosa`, and deferred GL helper imports until the `--gl` path is actually used.
- **ModernGL lifecycle** — offscreen FBOs are now cached and released by `GLRenderer`, and the GL effects clear their local framebuffer caches on shutdown.
- **NVIDIA OpenGL compatibility** — requested a 3.3 core context explicitly and standardized shader versions so `--gl` works on stricter desktop drivers.
- **FlowField** — scaled particle count by screen area to keep large displays visually dense without overloading smaller ones.
- **Tunnel / Corridor** — lowered the near recycling threshold so geometry clears the screen before being recycled, removing boundary pops and gaps.

### Removed
- **Droste** — removed from the active mode registry.
- **OilSlick** — removed from the active mode registry.
- **Coral** — removed from the active mode registry.

### Documented
- **Mode count** — updated current docs to match the active 27-mode registry.

## [3.8.0] — 2026-06-15

### Added
- **Mycelium** — spreading fungal hyphal network; tips grow outward leaving decaying filament segments; beat fires a central bloom burst.
- **Magnetar** — ~6 000 particles riding an analytical rotating magnetic dipole field; beat fires an equatorial shockwave.
- **SlimeMold** — Physarum-style multi-agent trail simulation; self-organising vein network that pulses and reforms with the music.
- **Droste** — infinite self-similar recursive zoom portal with spiralling geometry fed into the feedback loop.
- **Möbius** — perspective-projected 3-D Möbius strip wireframe with twist shiver on beat.
- **Chromatic** — expanding ring waves that split red, green, and blue channels outward, creating prismatic aberration halos.
- **Persistence** — nested counter-rotating polygons with very long trail persistence for wagon-wheel moiré accumulation.
- **OilSlick** — full-screen thin-film interference pattern; two wave families mapped continuously to hue across the pixel grid.
- **Synapse** — neural graph with ~55 nodes and visible signal pulses cascading along edges on beat.
- **Coral** — bioluminescent fractal coral growing upward from the bottom edge with gravitropic branching and bloom pulse.
- **Heartbeat** — concentric pressure waves morphing between circle and polygon depending on bass intensity.

---

## [3.7.0] — 2026-06-15

### Changed
- **Lissajous — calmer motion** — reduced mid influence on rotation velocity (`mid * 0.0015` → `0.0007`, `mid * 0.0020` → `0.0010`), tightened damping (`0.97` → `0.94`), and halved shape-distortion coefficients from mid/treble (`mid * 0.35` → `0.18`, `high * 0.40` → `0.22`, `high * 0.0004` → `0.0002`).
- **Tunnel — fewer triangles, lower speed** — reduced base travel speed (`0.03` → `0.022`), cut mid speed contribution (`0.06` → `0.04`), lowered triangle spawn rate (bass factor `2.0` → `1.2`, mid factor `3.0` → `1.5`, threshold `0.4` → `0.5`), and capped live triangles at 30 (was 50).
- **FlowField — edge recycling into cloud** — replaced random recycling with edge-proximity detection: particles within 8% of any screen edge are relocated to a random position within the central 60% of the screen, preventing edge clustering.
- **Branches — less reactive to mid/treble** — reduced mid jitter coefficients (`0.80` → `0.45`, `0.40` → `0.22`), treble jitter (`0.35` → `0.18`), spread (`mid * 0.55` → `0.28`, `high * 0.20` → `0.10`), ratio (`high * 0.12` → `0.06`), and extra arms from treble (`high * 1.8` → `0.8`).
- **Lattice — center-out frequency mapping** — changed column-to-frequency assignment from monotonic left→right to center-out: center columns respond to bass, edge columns respond to treble, creating a symmetric bloom on beats.
- **Lattice — dynamic grid density** — grid size now scales with display resolution: 14×9 on ≤1440p, 18×12 on 1440p–4K, 22×14 on 4K+. Column peak-normalization resets automatically on resize.

---

## [3.6.0] — 2026-06-15

### Added
- **Butterflies — two butterfly sizes** — each session now contains a mix of large (scale 5.04/4.79) and small (scale 2.52/2.39, half size) butterfly pairs in a big/small/big rotation. Total pair count unchanged (3 pairs, 6 butterflies).

### Fixed
- **BUG-023 (butterflies.py)** — mutual butterfly orbit/chase was completely non-functional: `solo_target`/`love_target` were being passed as the unused `t` parameter of `_Butterfly.update` instead of `chase_pos`, so butterflies always wandered. Orbit/chase now activates correctly.
- **Butterflies — smaller initial orbit radius** — reduced `_orbit_r` from 240 → 120 on pair creation, preventing overly wide initial sweeps when orbit first activates.
- **Butterflies — per-pair sync range** — wing-phase sync distance now scales with each pair's actual butterfly size instead of the hardcoded big-butterfly constant.

---

## [3.5.2] — 2026-06-11

### Fixed
- **BUG-017 (auto-gain)** — seed `rms_buf` with `target_rms` to prevent 2.0× spike on silence
- **BUG-018 (crossfade)** — set alpha to 0 before clearing previous frame, preventing remnant
- **BUG-019 (settings)** — atomic writes via `write-to-temp + os.replace()` in all 3 write paths
- **BUG-020 (audio callback)** — `try/except` around entire callback body prevents silent stream death
- **BUG-021 (GL blend modes)** — `BLEND_RGBA_MAX` → `BLEND_RGB_MAX` in 5 effects, `BLEND_ADD` → `BLEND_RGB_ADD` in aurora
- **BUG-022 (benchmarks)** — reset `tick = 0` per test to eliminate CPU/GL phase noise

## [3.5.1] — 2026-06-11

### Documented
- **BUG-018 (crossfade)** — off-by-one prevents full transparency on last frame
- **BUG-019 (settings)** — non-atomic writes silently reset user config on crash
- **BUG-020 (audio callback)** — unhandled exceptions silently kill audio stream
- **BUG-021 (GL blend modes)** — `BLEND_RGBA_MAX`/`BLEND_ADD` corrupt alpha on SRCALPHA targets
- **BUG-022 (benchmarks)** — shared tick counter introduces phase noise between CPU/GL tests

## [3.5.0] — 2026-06-11

### Fixed
- **BUG-016 (vortex.py)** — ember life off-by-one: decrement now applied to local variable before boundary check, preventing one extra frame of life and incorrect brightness on the last frame
- **BUG-017 (psysualizer.py)** — auto-gain spike on silence: documented (no code fix)

## [3.4.0] — 2026-06-03

### Changed
- **Creative Multi-band Audio Reactivity** — upgraded all 18 visualizer effects to use the new normalized audio engine parameters (`beat`, `config.MID_ENERGY`, and `config.TREBLE_ENERGY`) creatively and distinctively instead of relying on raw frequency splits. 

## [3.3.0] — 2026-06-03

### Added
- **Lattice Grid Sizing Adaption** — implemented dynamic canvas resolution divisor (`RES_DIV`) scaling (rendering at full resolution on 1440p/4K TV screens, half resolution on FHD, and 1/3 on laptops) and corrected the shockwave speed expansion formula to scale consistently with screen dimensions.
- **Lattice Column Normalization & Noise Gate** — introduced a dynamic peak-normalization tracking algorithm and noise gate filter to ensure balanced brightness and activity across all columns.
- **HUD Proportional Scaling** — scaled HUD font sizes dynamically based on screen width (from 20px on default windows up to 48px on 4K TV screens) and computed y-offsets dynamically to avoid overlap.

### Changed
- **Lattice Trail Rework** — removed the vortex/twisting rotation from the rotozoom feedback loop, making grid trails zoom straight back.
- **Lattice Column Cut-out** — completely cut out and hid the leftmost column (column 0) by positioning it off-screen and skipping its rendering.
- **Aurora Ribbons** — restored the original constant-thickness ribbon bands, reverting the edge-tapering fade logic.
- **FlowField Particles** — boosted particle count (baseline 12,000, max 50,000) and optimized rendering with `pygame.surfarray` vectorised assignment for an 18x speedup.
- **Butterflies Spawning** — reduced spawning offset, partner-joining, and death respawn delays for a much faster pace.

### Fixed
- **Pygame Dependency** — replaced `pygame` with `pygame-ce` in `requirements.txt` to provide precompiled wheels on Python 3.14, resolving installation and compilation errors.
- **FlowField Boundaries** — clipped particle coordinate arrays in `FlowField` to prevent out-of-bounds `IndexError` crashes.
- **VisualizerApp GL Initialization** — resolved an `AttributeError` by initializing `fade_alpha` before calling `_update_target_res` in OpenGL mode.

## [3.2.0] — 2026-06-03

### Changed
- **Aurora Effect** — tapered ribbon boundaries and outer glows to zero at screen edges, eliminating straight vertical line cut-offs for a more organic look.
- **Lattice Effect** — added resolution-aware, multi-layered soft glows to nodes and beams, dynamically scaling their sizes and properties for large/4K displays.
- **Lattice Dynamic Resizing** — implemented real-time render surface and node layout adjustments during screen/window size changes.
- **Lattice Robustness** — added safe FFT slicing to prevent index/range errors.

## [3.1.0] — 2026-04-21

### Added
- **Reworked Lattice** — complete visual overhaul with a dynamic rotozoom feedback tunnel
- **Installation Guide** — added step-by-step setup and hardware acceleration instructions to README

### Changed
- **Massive FPS Boost** — optimized Butterflies, Vortex, and FlowField (now handling 8,000 particles smoothly)
- **Smoother Lissajous** — dampened rotation and beat response for a more stable visual flow
- **Improved Exit Responsiveness** — app now terminates instantly and reliably with a single `Esc` or `Q` keypress

### Fixed
- **Plasma GL** — fixed blank screen issue by ensuring the GL backbuffer is cleared correctly each frame
- **Dependency Import** — resolved `NameError: name 'pygame' is not defined` in `GLRenderer`
- **AudioEngine Bug** — restored the missing `get_audio` method to resolve application startup crashes

### Added
- **Super-Duper Massive Release** — Psysuals v3 is here!
- **Modular OO Architecture** — complete refactor of `psysualizer.py` into specialized classes (`AudioEngine`, `DisplayManager`, `UIManager`, `VisualizerApp`)
- **Performance Benchmarks** — added `benchmarks.py` to measure and compare effect frame rates (CPU vs GPU)
- **Regression Testing** — integrated `core/regression_tester.py` into `smoke_test.py` to guard effect contract and registry order

### Changed
- **Enhanced Beat Detection** — improved spectral flux normalization and constrained BPM range for higher stability
- **Hardened Validation** — robust display geometry and audio device validation with safe fallback paths
- **Relaxed Dependencies** — updated `requirements.txt` to use minimum version ranges instead of fixed pins

### Fixed
- **Improved Process Termination** — app and all span-mode children now exit immediately and reliably on `Esc` or `Q`
- **Saved Display Selection** — `display_idx` is now restored from settings on startup unless `--display N` overrides it

---

## [2.16.0] — 2026-04-21

### Added
- **Unified ModernGL architecture** — `psysualizer.py` now supports both CPU (Pygame) and GPU (ModernGL) rendering via the `--gl` flag
- **GL/UI Compositing** — UI elements (HUD, pane, picker) are now rendered as textures and blitted over OpenGL content in GL mode
- **`smoke_test.py`** — automated instantiation and import check for all 18 effects
- **`requirements-gl.txt`** — optional GL dependency set for the ModernGL path

### Changed
- **Effect Contract** — all effects now inherit from a base `Effect` class and accept an optional `renderer`
- **Span mode** — the primary instance now spawns one child process for every non-primary monitor
- **GL shader assets** — `gl_renderer.py` now owns loading the tracked GLSL files under `effects/shaders/`
- **Plasma** — now uses `PlasmaGL` by default, providing hardware acceleration with a transparent CPU fallback

### Fixed
- **No-input startup and device switching** — failure to open the saved or default input device now degrades to a live silent mode instead of aborting the app
- **Background effect rebuild on display changes** — fullscreen toggles now recreate the background visualiser as well as the foreground one
- **Span-child recursion** — child windows launched by span mode no longer recursively enter span mode themselves

### Removed
- **`psysualizer_gl.py`** — redundant experimental entry point removed in favour of the unified `--gl` flag
- **Dead Particles module** — removed the unregistered `effects/rhythmic_particles.py` file

---

## [2.15.0] — 2026-04-21
...

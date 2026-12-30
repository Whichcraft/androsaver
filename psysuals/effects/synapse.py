"""Synapse — neural-network graph with cascading signal propagation.

    A living graph grows and sheds connection points while its nodes wander
    around loose anchors. Nodes are wired to their nearest neighbours. When a
    node fires it sends visible signal pulses down outgoing edges.

    The network breathes with the music. Its size follows the energy of the
    track: busy passages sprout new dots from recently fired nodes (up to 150
    points), each arriving with a flash and a small ring, and calmer passages
    shrink it again, down to a sparse 48 points in silence. Firing
    nodes send out rings, arriving signals burst into sparks, signals shift
    colour as they travel, and strong beats split the image into red and
    blue fringes.

  Bass   → signal speed, node glow and growth
  Mid    → auto-fire rate and growth
  Treble → signal colour saturation burst
  Beat   → cascade from 1-4 random nodes with rings and an RGB split
"""
import math

import numpy as np
import pygame

from .base import Effect
from .utils import hsl

_N_NODES       = 55
_EDGES_PER_NODE = 3
_MAX_SIGNALS    = 240
_MIN_NODES     = 28
_MAX_NODES     = 150
# Network size without music; musical activity grows it beyond this and
# quiet shrinks it back.
_QUIET_NODES   = 48
# Growth drive below this (motion units, 0..1.5) counts as quiet.
_GROWTH_FLOOR  = 0.12
# Drive above the floor at which the network aims for its full size.
_GROWTH_SPAN   = 0.55
_GROWTH_RATE   = 0.11       # sprouts per second per missing node (0.6..6 per second)
_SHRINK_MARGIN = 3          # nodes above the target before the network shrinks
_MAX_RINGS     = 60
_MAX_SPARKS    = 400
_SPARKS_PER_ARRIVAL = 4
_BURSTS_PER_FRAME = 3      # arrivals per frame that burst into sparks


class Synapse(Effect):
    TIME_BASED = True
    TRAIL_ALPHA = 42

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._rng = self.rng
        self._hue = self._rng.random()

        self.n_nodes = _N_NODES
        self.max_signals = _MAX_SIGNALS
        if self.options.low_spec:
            self.n_nodes = max(20, self.n_nodes // 2)
            self.max_signals = max(50, self.max_signals // 2)

        self._nodes: list = []
        self._edges: list = []
        self._outgoing: list = []
        self._init_w = 0
        self._init_h = 0
        self._signals: list = []
        self._glow = [0.0] * self.n_nodes
        self._anchors: list = []
        self._wander_phase = np.zeros(0, dtype=np.float32)
        self._wander_speed = np.zeros(0, dtype=np.float32)
        self._wander_amp = np.zeros(0, dtype=np.float32)
        self._beat_prev  = 0.0
        self._auto_fire_cd = 30
        self._topology_cd = 120
        self._visibility = []
        self._birth_origins = []
        self._retiring = False
        self._energy = 0.0
        self._growth = 0.0
        self._split = 0.0
        self._rings = []        # [x, y, radius, max_radius, hue, life]
        self._sparks = np.zeros((0, 6), dtype=np.float32)  # x, y, vx, vy, hue, life

    def _node_limits(self):
        low_spec = self.options.low_spec
        low = max(20, _MIN_NODES // 2) if low_spec else _MIN_NODES
        high = max(low + 1, _MAX_NODES // 2) if low_spec else _MAX_NODES
        quiet = max(low + 1, _QUIET_NODES // 2) if low_spec else _QUIET_NODES
        return low, quiet, high

    def _random_node(self, W, H):
        ang = float(self._rng.uniform(0, math.tau))
        r = float(self._rng.uniform(0.10, 0.44) * min(W, H))
        return [
            W / 2 + math.cos(ang) * r * float(0.80 + self._rng.uniform(0, 0.40)),
            H / 2 + math.sin(ang) * r * float(0.60 + self._rng.uniform(0, 0.30)),
        ]

    def _rebuild_edges(self):
        """Rewire nearest-neighbour connections after node changes."""
        active = [(tuple(self._edges[ei]), t, speed, hue)
                  for ei, t, speed, hue in self._signals]
        self._edges.clear()
        if self.n_nodes > 1:
            # Vectorised nearest neighbours: the graph now reaches 150 nodes and
            # rewires on every sprout, so a Python sort per node is too slow.
            points = np.asarray(self._nodes, dtype=np.float64)
            dist = np.hypot(points[:, None, 0] - points[None, :, 0],
                            points[:, None, 1] - points[None, :, 1])
            np.fill_diagonal(dist, np.inf)
            nearest = np.argsort(dist, axis=1, kind="stable")[:, :min(_EDGES_PER_NODE, self.n_nodes - 1)]
            for i, row in enumerate(nearest):
                for j in row:
                    self._edges.append([i, int(j)])
        self._outgoing = [[] for _ in range(self.n_nodes)]
        for ei, (fi, _) in enumerate(self._edges):
            self._outgoing[fi].append(ei)
        # Edge indices held by active signals are no longer valid.
        lookup = {tuple(edge): i for i, edge in enumerate(self._edges)}
        self._signals = [[lookup[edge], t, speed, hue]
                         for edge, t, speed, hue in active if edge in lookup]

    def _mutate_topology(self, W, H, add):
        """Add or remove one live connection point and rewire the graph."""
        low, _, high = self._node_limits()
        if add and self.n_nodes < high:
            mature = [i for i, visibility in enumerate(self._visibility) if visibility >= 0.9]
            candidates = mature or list(range(self.n_nodes))
            weights = np.array([0.1 + self._glow[i] for i in candidates])
            parent = int(self._rng.choice(candidates, p=weights / weights.sum()))
            origin = self._nodes[parent].copy()
            angle = math.atan2(origin[1] - H / 2, origin[0] - W / 2) + float(self._rng.uniform(-1.2, 1.2))
            distance = float(self._rng.uniform(0.05, 0.11)) * min(W, H)
            x = origin[0] + math.cos(angle) * distance
            y = origin[1] + math.sin(angle) * distance
            if not (W * 0.06 <= x <= W * 0.94 and H * 0.06 <= y <= H * 0.94):
                # Branch back inward instead of piling sprouts on the border.
                x = origin[0] - math.cos(angle) * distance
                y = origin[1] - math.sin(angle) * distance
            node = [max(W * 0.06, min(W * 0.94, x)), max(H * 0.06, min(H * 0.94, y))]
            self._visibility.append(0.0)
            self._birth_origins.append(origin)
            self._nodes.append(node)
            self._anchors.append(node.copy())
            self._wander_phase = np.append(self._wander_phase, self._rng.uniform(0, math.tau))
            self._wander_speed = np.append(self._wander_speed, self._rng.uniform(0.006, 0.018))
            self._wander_amp = np.append(self._wander_amp, self._rng.uniform(0.012, 0.045) * min(W, H))
            # A new dot arrives with a flash and a small ring at its parent.
            self._glow.append(1.0)
            self.n_nodes += 1
            self._glow[parent] = 1.0
            if self._init_w:
                self._ring(parent, 0.035, (self._hue + parent / self.n_nodes * 0.4) % 1.0)
        elif not add and self.n_nodes > low:
            idx = 0  # Oldest node retires first.
            # Preserve signals on surviving edges when node indices shift.
            active = [(self._edges[ei], t, speed, hue) for ei, t, speed, hue in self._signals]
            self._signals = []
            self._edges = [[a - (a > idx), b - (b > idx)]
                           for a, b in self._edges if a != idx and b != idx]
            lookup = {tuple(edge): i for i, edge in enumerate(self._edges)}
            for (a, b), t, speed, hue in active:
                if a != idx and b != idx:
                    edge = (a - (a > idx), b - (b > idx))
                    self._signals.append([lookup[edge], t, speed, hue])
            self._visibility.pop(idx)
            self._birth_origins.pop(idx)
            self._nodes.pop(idx)
            self._anchors.pop(idx)
            self._wander_phase = np.delete(self._wander_phase, idx)
            self._wander_speed = np.delete(self._wander_speed, idx)
            self._wander_amp = np.delete(self._wander_amp, idx)
            self._glow.pop(idx)
            self.n_nodes -= 1

        else:
            return
        self._rebuild_edges()

    def _ensure_nodes(self, W, H):
        if self._nodes and self._init_w == W and self._init_h == H:
            return
        if self._nodes:
            sx, sy = W / self._init_w, H / self._init_h
            for collection in (self._nodes, self._anchors, self._birth_origins):
                for point in collection:
                    point[0] *= sx
                    point[1] *= sy
            self._wander_amp *= min(W, H) / min(self._init_w, self._init_h)
            # Rings and sparks are short-lived; drop them instead of rescaling.
            self._rings = []
            self._sparks = self._sparks[:0]
            self._init_w, self._init_h = W, H
            return
        self._init_w, self._init_h = W, H
        self._nodes.clear()
        for i in range(self.n_nodes):
            self._nodes.append(self._random_node(W, H))
        self._anchors = [node.copy() for node in self._nodes]
        self._visibility = [1.0] * self.n_nodes
        self._birth_origins = [node.copy() for node in self._nodes]
        self._retiring = False
        self._signals.clear()
        self._wander_phase = self._rng.uniform(0, math.tau, self.n_nodes).astype(np.float32)
        self._wander_speed = self._rng.uniform(0.006, 0.018, self.n_nodes).astype(np.float32)
        self._wander_amp = (self._rng.uniform(0.012, 0.045, self.n_nodes) * min(W, H)).astype(np.float32)

        self._rebuild_edges()

    # ------------------------------------------------------------------

    def _ring(self, idx, size, hue):
        if len(self._rings) >= _MAX_RINGS:
            self._rings.pop(0)
        x, y = self._nodes[idx]
        span = min(self._init_w, self._init_h)
        self._rings.append([x, y, 0.0, size * span, hue, 1.0])

    def _burst(self, x, y, hue, speed_scale):
        """Sparks fly outward where a signal arrives."""
        count = _SPARKS_PER_ARRIVAL
        if len(self._sparks) + count > _MAX_SPARKS:
            self._sparks = self._sparks[count:]
        angle = self._rng.uniform(0, math.tau, count)
        speed = self._rng.uniform(0.6, 1.8, count) * speed_scale
        new = np.empty((count, 6), dtype=np.float32)
        new[:, 0], new[:, 1] = x, y
        new[:, 2], new[:, 3] = np.cos(angle) * speed, np.sin(angle) * speed
        new[:, 4] = (hue + 0.25 + self._rng.uniform(-0.05, 0.05, count)) % 1.0
        new[:, 5] = self._rng.uniform(0.7, 1.0, count)
        self._sparks = np.concatenate((self._sparks, new))

    def _fire(self, idx, fanout=2, ring=0.0):
        if self._visibility[idx] < 0.9 or (idx == 0 and self._retiring):
            return
        self._glow[idx] = 1.0
        h = (self._hue + idx / self.n_nodes * 0.4) % 1.0
        if ring > 0.0:
            self._ring(idx, ring, h)
        outgoing = self._outgoing[idx]
        if not outgoing or len(self._signals) >= self.max_signals:
            return
        fanout = max(1, min(fanout, len(outgoing)))
        picks = self._rng.choice(outgoing, size=fanout, replace=False)
        for ei in np.atleast_1d(picks):
            if len(self._signals) >= self.max_signals:
                break
            spd = 0.020 + float(self._rng.uniform(0, 0.010))
            self._signals.append([ei, 0.0, spd, h])

    # ------------------------------------------------------------------

    def _draw(self, surf, waveform, fft, beat, tick):
        W, H = surf.get_size()
        self._ensure_nodes(W, H)
        step = self._frame_step()
        motion, light = self._audio_response(beat)
        bass, mid, high = motion
        motion_scale, accent = self._profile_response()
        self._hue = (self._hue + (0.003 + mid * 0.002) * step) % 1.0

        # The network size aims at a target that follows the music.
        _, quiet_nodes, node_cap = self._node_limits()
        drive = max(0.0, self._energy - _GROWTH_FLOOR) / _GROWTH_SPAN
        target = quiet_nodes + (node_cap - quiet_nodes) * min(1.0, drive)
        shrinking = self.n_nodes > target + _SHRINK_MARGIN

        # Fade the oldest node out before retiring it. While the network is
        # larger than the music calls for, nodes fade and retire quickly.
        retire_time = 22.0 if shrinking else 60.0
        for i in range(self.n_nodes):
            delta = -step / retire_time if i == 0 and self._retiring else step / 75.0
            self._visibility[i] = max(0.0, min(1.0, self._visibility[i] + delta))
        if self._retiring and self._visibility[0] <= 1e-8:
            self._mutate_topology(W, H, add=False)
            self._retiring = False
            # Ordinary turnover replaces the retired node; a shrinking
            # network does not.
            if not shrinking:
                self._mutate_topology(W, H, add=True)
        self._topology_cd -= step
        if self._topology_cd <= 0 and not self._retiring:
            self._retiring = True
            self._topology_cd = 8 if shrinking else 180

        # Wander around stable anchors so links breathe without losing the
        # recognizable graph structure.
        self._wander_phase += self._wander_speed * (1.0 + high * 0.25 + bass * 0.1) * step * motion_scale
        for i, node in enumerate(self._nodes):
            phase = float(self._wander_phase[i])
            node[0] = self._anchors[i][0] + math.sin(phase) * float(self._wander_amp[i])
            node[1] = self._anchors[i][1] + math.cos(phase * 0.77) * float(self._wander_amp[i]) * 0.72
            if self._visibility[i] < 1.0 and not (i == 0 and self._retiring):
                progress = self._visibility[i]
                ease = progress * progress * (3 - 2 * progress)
                ox, oy = self._birth_origins[i]
                node[0] = ox + (node[0] - ox) * ease
                node[1] = oy + (node[1] - oy) * ease
            node[0] = max(4.0, min(W - 4.0, node[0]))
            node[1] = max(4.0, min(H - 4.0, node[1]))

        # Beat cascade
        if beat > 0.65 and self._beat_prev <= 0.65:
            for _ in range(int(1 + bass * 3)):
                self._fire(int(self._rng.integers(0, self.n_nodes)), fanout=2 + int(high * 2),
                           ring=0.12 + 0.08 * min(1.0, beat / 1.5))
            self._split = max(self._split, min(1.0, beat * 0.6) * accent)
        self._beat_prev = beat
        self._split *= 0.88 ** step

        # Auto-fire
        self._auto_fire_cd -= step
        if self._auto_fire_cd <= 0:
            self._fire(int(self._rng.integers(0, self.n_nodes)), fanout=1)
            self._auto_fire_cd = max(8, int(25 - mid * 15))

        # Advance signals
        spd_mul   = 1.0 + bass * 2.0
        live_sigs = []
        fired_nodes = []
        for sig in self._signals:
            ei, t, spd, h = sig
            t += spd * spd_mul * step
            sig[1] = t
            if t < 1.0:
                live_sigs.append(sig)
            else:
                fired_nodes.append(self._edges[ei][1])
        self._signals = live_sigs
        span = min(W, H)
        for n, idx in enumerate(fired_nodes[:18]):
            if n < _BURSTS_PER_FRAME:
                x, y = self._nodes[idx]
                self._burst(x, y, (self._hue + idx / self.n_nodes * 0.4) % 1.0,
                            span * 0.0016 * (1.0 + bass))
            ring = 0.05 if self._rng.random() < 0.08 else 0.0
            self._fire(idx, fanout=1 + int(mid * 2), ring=ring)

        # Music grows the graph: sprouts appear on recently fired nodes, the
        # faster the further the network is below its target size.
        drive = min(1.5, 0.5 * (bass + mid) + len(fired_nodes) * 0.015)
        self._energy += (drive - self._energy) * (1.0 - 0.97 ** step)
        missing = target - self.n_nodes
        if missing >= 1.0 and self.n_nodes < node_cap:
            self._growth += min(6.0, max(0.6, missing * _GROWTH_RATE)) * step / 60.0
            if self._growth >= 1.0:
                self._growth -= 1.0
                self._mutate_topology(W, H, add=True)
        else:
            self._growth = 0.0

        # Rings expand and fade; sparks drift outward and fade.
        alive = []
        for ring in self._rings:
            ring[5] -= step / 45.0
            ring[2] = ring[3] * (1.0 - ring[5] ** 2)
            if ring[5] > 0.0:
                alive.append(ring)
        self._rings = alive
        if len(self._sparks):
            sparks = self._sparks
            sparks[:, 0] += sparks[:, 2] * step
            sparks[:, 1] += sparks[:, 3] * step
            sparks[:, 2:4] *= 0.94 ** step
            sparks[:, 5] -= step / 32.0
            self._sparks = sparks[sparks[:, 5] > 0.0]

        # Decay glow
        for i in range(self.n_nodes):
            self._glow[i] = max(0.0, self._glow[i] - 0.035 * step)

        # Draw edges (dim background wiring)
        for fi, ti in self._edges:
            xf, yf = self._nodes[fi]
            xt, yt = self._nodes[ti]
            h   = (self._hue + fi / self.n_nodes * 0.3) % 1.0
            visibility = min(self._visibility[fi], self._visibility[ti])
            lum = (0.06 + self._glow[fi] * 0.14) * visibility
            xt = xf + (xt - xf) * visibility
            yt = yf + (yt - yf) * visibility
            pygame.draw.line(surf, hsl(h, l=lum),
                             (int(xf), int(yf)), (int(xt), int(yt)), 1)

        # Growing branches: a bright tendril from the parent to each sprout.
        for i in range(self.n_nodes):
            visibility = self._visibility[i]
            if visibility >= 1.0 or (i == 0 and self._retiring):
                continue
            ox, oy = self._birth_origins[i]
            x, y = self._nodes[i]
            h = (self._hue + i / self.n_nodes * 0.4) % 1.0
            pygame.draw.line(surf, hsl(h, l=0.15 + 0.45 * (1.0 - visibility)),
                             (int(ox), int(oy)), (int(x), int(y)), 2)

        # Rings from firing nodes, with RGB fringes during a beat split.
        offset = self._split * span * 0.007
        width = max(1, int(span / 540))
        for x, y, radius, _, h, life in self._rings:
            if radius < 2:
                continue
            centre = (int(x), int(y))
            if offset > 0.5:
                pygame.draw.circle(surf, (int(160 * life), 0, int(40 * life)),
                                   (int(x - offset), int(y)), int(radius), width)
                pygame.draw.circle(surf, (0, int(50 * life), int(170 * life)),
                                   (int(x + offset), int(y)), int(radius), width)
            pygame.draw.circle(surf, hsl(h, l=0.40 * life), centre, int(radius), width)

        # Sparks
        spark_px = max(1, int(span / 720))
        for x, y, _, _, h, life in self._sparks:
            pygame.draw.circle(surf, hsl(float(h), l=0.65 * float(life)),
                               (int(x), int(y)), spark_px)

        # Draw travelling signals
        for ei, t, _, h in self._signals:
            fi, ti = self._edges[ei]
            xf, yf = self._nodes[fi]
            xt, yt = self._nodes[ti]
            sx = int(xf + (xt - xf) * t)
            sy = int(yf + (yt - yf) * t)
            h = (h + t * 0.3) % 1.0     # colour shifts as the signal travels
            bright = min(0.95, 0.55 + light[0] * 0.2 * accent + light[2] * 0.1) * min(self._visibility[fi], self._visibility[ti])
            r_px   = max(2, int(3 + bass * 2))
            if offset > 0.5:
                pygame.draw.circle(surf, (int(230 * bright), 0, int(60 * bright)),
                                   (int(sx - offset), sy), r_px)
                pygame.draw.circle(surf, (0, int(80 * bright), int(240 * bright)),
                                   (int(sx + offset), sy), r_px)
            pygame.draw.circle(surf, hsl(h, l=bright * 0.30),
                               (sx, sy), r_px + 3)
            pygame.draw.circle(surf, hsl(h, l=bright),
                               (sx, sy), r_px)

        # Draw nodes
        for i, (x, y) in enumerate(self._nodes):
            g = self._glow[i] * self._visibility[i]
            h = (self._hue + i / self.n_nodes * 0.4) % 1.0
            if g > 0.05:
                r_px = max(2, int(4 + g * 8 + bass * 4))
                if offset > 0.5:
                    pygame.draw.circle(surf, (int(220 * g), 0, int(60 * g)),
                                       (int(x - offset), int(y)), r_px)
                    pygame.draw.circle(surf, (0, int(80 * g), int(230 * g)),
                                       (int(x + offset), int(y)), r_px)
                pygame.draw.circle(surf, hsl(h, l=g * 0.22), (int(x), int(y)),
                                   r_px + 3)
                pygame.draw.circle(surf, hsl(h, l=g * 0.70), (int(x), int(y)),
                                   r_px)
            else:
                pygame.draw.circle(surf, hsl(h, l=0.10 * self._visibility[i]), (int(x), int(y)), 2)

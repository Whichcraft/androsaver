"""Tesseract Bloom — bounded rotating 4-D polytope projections."""
import itertools
import math

import numpy as np
import pygame

from .base import Effect
from .utils import hsl, _hsl_batch


class Tesseract(Effect):
    MORPH_SCHEMA = {"_morph_projection": (0.0, 1.0)}
    # The frame is cleared every frame; the only trail is the effect's own
    # sparse echo below, so old lines never pile up into a smear.
    TRAIL_ALPHA = 0
    MAX_EDGES = 220
    MAX_VERTICES = 140
    PROJECTION_DISTANCE = 4.2
    # Bounded geometry trail: frames kept, and the spacing of the echoes
    # replayed from them (every TRAIL_STRIDE-th frame): eight echoes that
    # reach back about 0.4 s, plus a ribbon along the path of every vertex.
    TRAIL_FRAMES = 24
    TRAIL_STRIDE = 3
    # Share of half the shorter screen side the shape fills at rest.
    TARGET_EXTENT = 0.78

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._rng = self.rng
        self._preset = 0
        self._vertices = np.empty((1, 4), dtype=np.float32)
        self._edges = np.empty((0, 2), dtype=np.int32)
        self._rotated = np.empty_like(self._vertices)
        self._projected = np.empty((1, 3), dtype=np.float32)
        self._build_preset(0)
        self._beat_prev = 0.0
        self._rotation_xw = 0.0
        self._rotation_yz = 0.0
        self._morph_projection = 0.5
        self._hue = float(self._rng.random())
        self._scale = 1.0
        self._scale_velocity = 0.0
        self._bounce_y = 0.0
        self._bounce_velocity = 0.0
        self._trail_frames = []
        self._extent = None

    @staticmethod
    def _tesseract():
        vertices = np.array(list(itertools.product((-1.0, 1.0), repeat=4)), dtype=np.float32)
        edges = [(i, j) for i in range(16) for j in range(i + 1, 16)
                 if (np.asarray(vertices[i]) != np.asarray(vertices[j])).sum() == 1]
        return vertices, np.asarray(edges, dtype=np.int32)

    @staticmethod
    def _cell24():
        vertices = []
        for axis in range(4):
            for sign in (-1.0, 1.0):
                point = np.zeros(4, dtype=np.float32)
                point[axis] = sign
                vertices.append(point)
        vertices.extend(np.asarray(p, dtype=np.float32) * 0.5
                        for p in itertools.product((-1.0, 1.0), repeat=4))
        vertices = np.asarray(vertices, dtype=np.float32)
        distances = np.linalg.norm(vertices[:, None, :] - vertices[None, :, :], axis=2)
        edges = np.argwhere((distances > 0.45) & (distances < 1.05))
        edges = edges[edges[:, 0] < edges[:, 1]][:Tesseract.MAX_EDGES]
        return vertices, edges.astype(np.int32)

    def _cell600_thinned(self):
        vertices = self._rng.normal(size=(120, 4)).astype(np.float32)
        vertices /= np.maximum(np.linalg.norm(vertices, axis=1, keepdims=True), 1e-6)
        distances = np.linalg.norm(vertices[:, None, :] - vertices[None, :, :], axis=2)
        edges = []
        for i in range(len(vertices)):
            nearest = np.argsort(distances[i])[1:4]
            edges.extend((i, int(j)) for j in nearest if i < j)
        return vertices, np.asarray(edges[:self.MAX_EDGES], dtype=np.int32)

    def _build_preset(self, preset):
        if preset == 0:
            vertices, edges = self._tesseract()
        elif preset == 1:
            vertices, edges = self._cell24()
        else:
            vertices, edges = self._cell600_thinned()
        self._vertices = vertices[:self.MAX_VERTICES].astype(np.float32, copy=False)
        self._edges = edges[:self.MAX_EDGES]
        self._rotated = np.empty_like(self._vertices)
        self._projected = np.empty((len(self._vertices), 3), dtype=np.float32)
        # A new preset has different vertices; the old trail cannot be replayed.
        self._trail_frames = []
        # Each preset has its own size; measure it afresh.
        self._extent = None

    def _rotate(self, angle_xw, angle_yz):
        self._rotated[:] = self._vertices
        cx, sx = math.cos(angle_xw), math.sin(angle_xw)
        cy, sy = math.cos(angle_yz), math.sin(angle_yz)
        x = self._rotated[:, 0].copy()
        w = self._rotated[:, 3].copy()
        self._rotated[:, 0] = x * cx - w * sx
        self._rotated[:, 3] = x * sx + w * cx
        y = self._rotated[:, 1].copy()
        z = self._rotated[:, 2].copy()
        self._rotated[:, 1] = y * cy - z * sy
        self._rotated[:, 2] = y * sy + z * cy

    def _draw(self, surf, waveform, fft, beat, tick):
        bass = min(max(float(beat), 0.0), 1.5)
        mid = min(max(float(self.frame.mid), 0.0), 4.0)
        high = min(max(float(self.frame.treble), 0.0), 4.0)
        if bass > 0.7 and self._beat_prev <= 0.7:
            self._preset = (self._preset + 1) % 3
            self._build_preset(self._preset)
        self._beat_prev = bass
        # Match Cube's restrained beat-driven breathing/bounce instead of a
        # static projection that becomes a solid colour mass on large TVs.
        self._scale_velocity += bass * 0.28 + (1.0 - self._scale) * 0.14
        self._scale_velocity *= 0.70
        self._scale = max(0.62, min(1.28, self._scale + self._scale_velocity))
        self._bounce_velocity += bass * 0.035 - self._bounce_y * 0.08
        self._bounce_velocity *= 0.88
        self._bounce_y = max(-0.22, min(0.22, self._bounce_y + self._bounce_velocity))
        self._hue = (self._hue + 0.001 + high * 0.001) % 1.0
        # Keep both 4-D rotation planes moving, with independent audio bands
        # driving their speed so the form follows the track instead of only time.
        self._rotation_xw += 0.006 + bass * 0.045 + high * 0.006
        self._rotation_yz += 0.009 + mid * 0.040 + high * 0.010
        self._rotate(self._rotation_xw, self._rotation_yz)
        w = self._rotated[:, 3]
        denom4 = np.maximum(0.45, self.PROJECTION_DISTANCE - w * (0.8 + self._morph_projection * 0.4))
        self._projected[:, 0] = self._rotated[:, 0] * self._scale / denom4
        self._projected[:, 1] = (self._rotated[:, 1] * self._scale + self._bounce_y) / denom4
        self._projected[:, 2] = self._rotated[:, 2] / denom4
        denom3 = np.maximum(0.25, 3.2 - self._projected[:, 2])
        W, H = surf.get_size()
        half = np.array([W * 0.5, H * 0.5])
        offsets = self._projected[:, :2] / denom3[:, None] * min(W, H)
        # Zoom so every preset fills the same share of the screen. The size
        # estimate excludes the beat pulse and adapts over about two seconds,
        # so beats still visibly bump the shape.
        extent = float(np.max(np.abs(offsets) / half)) / max(self._scale, 1e-3)
        if self._extent is None:
            self._extent = extent
        else:
            self._extent += (extent - self._extent) * 0.02
        zoom = self.TARGET_EXTENT / max(self._extent, 1e-3)
        points = self._fit_viewport(half + offsets * zoom, W, H, margin=0.02).astype(np.int32)

        # Depth in the fourth dimension: 0 at the back, 1 at the front.
        w_edge = (self._rotated[self._edges[:, 0], 3] + self._rotated[self._edges[:, 1], 3]) * 0.5
        w_max = max(float(np.max(np.abs(self._rotated[:, 3]))), 1e-3)
        near = np.clip((w_edge / w_max + 1.0) * 0.5, 0.0, 1.0)
        order = np.argsort(near, kind="stable")  # back to front
        edges = self._edges[order]
        near = near[order]
        accent = high * 0.06 + bass * 0.10
        hues = (self._hue + (near - 0.5) * 0.28) % 1.0

        # Echo trail: dim, thin, colour-shifted copies spaced apart in time,
        # oldest first so newer lines and the live wireframe stay on top.
        self._trail_frames.append(points.copy())
        if len(self._trail_frames) > self.TRAIL_FRAMES + 1:
            self._trail_frames.pop(0)
        echoes = self._trail_frames[-1 - self.TRAIL_STRIDE::-self.TRAIL_STRIDE]
        count = self.TRAIL_FRAMES // self.TRAIL_STRIDE
        edge_list = edges.tolist()
        line = pygame.draw.line
        for age in range(len(echoes), 0, -1):
            frame = echoes[age - 1].tolist()
            fade = 0.50 * (1.0 - (age - 1) / count) ** 1.5
            colours = _hsl_batch((hues + age * 0.035) % 1.0, l=(0.26 + near * 0.26) * fade).tolist()
            for (start, end), colour in zip(edge_list, colours):
                line(surf, colour, frame[start], frame[end], 1)

        # Vertex ribbons: the path each corner travelled, fading with age.
        history = self._trail_frames
        steps = len(history) - 1
        if steps > 0:
            w_vertex = np.clip((self._rotated[:, 3] / w_max + 1.0) * 0.5, 0.0, 1.0)
            vertex_hues = (self._hue + 0.5 + (w_vertex - 0.5) * 0.28) % 1.0
            previous = history[0].tolist()
            for k in range(1, steps + 1):
                current = history[k].tolist()
                fade = (k / steps) ** 2
                colours = _hsl_batch(vertex_hues, l=(0.10 + w_vertex * 0.30) * fade).tolist()
                for a, b, colour in zip(previous, current, colours):
                    line(surf, colour, a, b, 1)
                previous = current

        thick = 2 if self._preset else 3
        for (start, end), hue, depth in zip(edges.tolist(), hues, near):
            light = min(0.85, 0.24 + depth * 0.44 + accent)
            width = 1 + int(depth * (thick - 1) + 0.5)
            pygame.draw.line(surf, hsl(float(hue), l=light), points[start], points[end], width)

    def release(self):
        self._vertices = np.empty((0, 4), dtype=np.float32)
        self._edges = np.empty((0, 2), dtype=np.int32)
        self._rotated = np.empty((0, 4), dtype=np.float32)
        self._projected = np.empty((0, 3), dtype=np.float32)
        self._trail_frames = []

import math
import numpy as np
import pygame
from .utils import hsl
from .base import Effect

class Cube(Effect):
    """Dual rotating wireframe cubes — each axis driven by a different band.

    Ported from the early (v1.4.2) behaviour: beats kick the rotation and a
    spring on the scale makes the cubes bump with the music. Satellites are
    drawn straight onto the frame (no persistent trail layer), so they never
    leave grey residue behind.
    """

    TIME_BASED = True
    TRAIL_ALPHA = 18

    VERTS = np.array([
        [-1,-1,-1],[1,-1,-1],[1,1,-1],[-1,1,-1],
        [-1,-1, 1],[1,-1, 1],[1,1, 1],[-1,1, 1],
    ], dtype=float)
    EDGES = [(0,1),(1,2),(2,3),(3,0),(4,5),(5,6),(6,7),(7,4),
             (0,4),(1,5),(2,6),(3,7)]

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self.rx = self.ry = self.rz = 0.0
        self.hue      = 0.0
        self.fade_hue = 0.0
        self.scale    = 1.0
        self.svel     = 0.0
        self._prev_beat = 0.0
        self.rvx = self.rvy = self.rvz = 0.0
        self.orb_angle  = 0.0
        self.sat_rx = 0.0
        self.sat_ry = 0.0

    def _target_size(self):
        return getattr(self, "_canvas_size", (self.frame.width, self.frame.height))

    def _project(self, v, fov=None):
        W, H = self._target_size()
        fov = min(W, H) * 0.9 if fov is None else fov
        cx, cy = W // 2, H // 2
        z = v[2] + 3.8
        return (int(v[0] * fov / z + cx),
                int(v[1] * fov / z + cy))

    def _project_sat(self, verts_3d, ox, oy, sat_scale, fov=None):
        W, H = self._target_size()
        fov = min(W, H) * 0.9 if fov is None else fov
        cx, cy = W // 2, H // 2
        z       = 3.8
        scale_s = fov / z
        cx_s    = ox * scale_s + cx
        cy_s    = oy * scale_s + cy
        extent = sat_scale * scale_s + 2
        cx_s   = max(extent, min(W - extent, cx_s))
        cy_s   = max(extent, min(H - extent, cy_s))
        return [(int(cx_s + v[0] * scale_s), int(cy_s + v[1] * scale_s))
                for v in verts_3d]

    @staticmethod
    def _Rx(a):
        c, s = math.cos(a), math.sin(a)
        return np.array([[1,0,0],[0,c,-s],[0,s,c]])

    @staticmethod
    def _Ry(a):
        c, s = math.cos(a), math.sin(a)
        return np.array([[c,0,s],[0,1,0],[-s,0,c]])

    @staticmethod
    def _Rz(a):
        c, s = math.cos(a), math.sin(a)
        return np.array([[c,-s,0],[s,c,0],[0,0,1]])

    def _draw(self, surf, waveform, fft, beat, tick):
        self._canvas_size = surf.get_size()
        step = self._frame_step()
        beat = float(np.clip(np.nan_to_num(beat), 0.0, 2.0))
        bass = float(np.clip(np.nan_to_num(np.mean(fft[:5])) if len(fft) else 0.0, 0.0, 1.0))
        mid = float(np.clip(np.nan_to_num(self.frame.mid), 0.0, 1.0))
        high = float(np.clip(np.nan_to_num(self.frame.treble), 0.0, 1.0))

        self.fade_hue += 0.0018 * step

        # Rotation: a slow steady spin plus per-band drive. Only the rise of a
        # beat kicks it (the live beat decays over many frames, so kicking on
        # its level pinned the spin at the cap); damping and low caps make the
        # kick a short bump that settles back to the calm spin.
        motion_scale = self._profile_response()[0]
        rise = max(0.0, beat - self._prev_beat)
        damp = 0.94 ** step
        self.rvx = float(np.clip((self.rvx + (0.00035 + mid * 0.0008) * step + rise * 0.020) * damp, -0.03, 0.03))
        self.rvy = float(np.clip((self.rvy + (0.00045 + bass * 0.0010) * step + rise * 0.025) * damp, -0.03, 0.03))
        self.rvz = float(np.clip((self.rvz + (0.00015 + high * 0.0005) * step + rise * 0.010) * damp, -0.02, 0.02))
        self.rx += self.rvx * step * motion_scale
        self.ry += self.rvy * step * motion_scale
        self.rz += self.rvz * step * motion_scale

        # Scale spring: beats kick outward, the spring pulls back to a rest
        # size that bass lifts slightly; the cap stops it growing too large.
        # The live beat decays over many frames, so only its rise kicks the
        # spring; otherwise the scale would sit at the cap.
        self._prev_beat = beat
        rest = 1.0 + bass * 0.08
        self.svel += rise * 0.12 + (rest - self.scale) * 0.18 * step
        self.svel *= 0.68 ** step
        self.scale = max(0.5, min(1.25, self.scale + self.svel * step))
        pulse = min(max(self.svel, 0.0), 1.0)

        R = self._Rx(self.rx) @ self._Ry(self.ry) @ self._Rz(self.rz)

        for base_scale, hue_off in ((self.scale, 0.0), (self.scale * 0.45, 0.5)):
            verts = (R @ (self.VERTS * base_scale).T).T
            proj = self._fit_viewport([self._project(v) for v in verts], *surf.get_size()).astype(int).tolist()
            lw = max(1, int(2 + self.svel * 4)) if base_scale > 0.4 else 1
            for ei, (a, b) in enumerate(self.EDGES):
                h = (self.fade_hue + hue_off + ei / len(self.EDGES) * 0.4) % 1.0
                color = hsl(h, l=0.40 + pulse * 0.25)
                pygame.draw.line(surf, color, proj[a], proj[b], lw)

        # Satellites: two cubes 180 degrees apart with their own rotation,
        # drawn directly onto the frame above the main cubes.
        sat_scale = min(self.scale * 0.28, 0.55)
        ORB_R = 2.6
        self.orb_angle += (0.005 + beat * 0.006) * step * motion_scale
        self.sat_rx += 0.008 * step * motion_scale
        self.sat_ry += 0.011 * step * motion_scale
        Rs = self._Rx(self.sat_rx) @ self._Ry(self.sat_ry)

        for si in range(2):
            theta = self.orb_angle + si * math.pi
            ox, oy = ORB_R * math.cos(theta), ORB_R * math.sin(theta)
            verts = (Rs @ (self.VERTS * sat_scale).T).T
            proj = self._fit_viewport(self._project_sat(verts, ox, oy, sat_scale), *surf.get_size()).astype(int).tolist()
            h_off = si * 0.5
            for ei, (a, b) in enumerate(self.EDGES):
                h = (self.fade_hue + h_off + ei / len(self.EDGES) * 0.4) % 1.0
                color = hsl(h, l=0.38 + pulse * 0.20)
                pygame.draw.line(surf, color, proj[a], proj[b], 1)

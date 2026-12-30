import math
import numpy as np
import pygame
from .utils import hsl
from .base import Effect

class Cube(Effect):
    """Dual rotating wireframe cubes with orbiting satellite cubes.

    The look of the first version at a calm pace: the cubes tumble steadily, every
    beat kicks the rotation and bumps the size, and everything leaves long
    trailing lines. The main cubes trail through the frame's slow fade. The
    satellites' longer trails are redrawn every frame from their recent
    positions (corner ribbons plus a few echo cubes), so they are exact lines
    that end cleanly; no separate trail layer exists that could keep grey
    residue behind.
    """

    TIME_BASED = True
    TRAIL_ALPHA = 18
    # Satellite trail: positions kept, and every ECHO_STEP-th one is also
    # redrawn as a dim wireframe cube.
    SAT_TRAIL = 44
    ECHO_STEP = 6
    # Rotation speed caps per axis (radians per 60 Hz frame) and size cap.
    SPIN_CAP = (0.055, 0.06, 0.035)
    SCALE_CAP = 1.25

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
        self._sat_trail = []      # oldest first; each entry is (2, 8, 2) points
        self._trail_size = None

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

        # Rotation: a steady tumble plus per-band drive (calmer since 3.29). Only the rise
        # of a beat kicks it: the live beat decays over many frames, so
        # kicking on its level would hold the spin at the cap. Each kick is a
        # visible swing that the damping brings back to the steady tumble.
        motion_scale = self._profile_response()[0]
        rise = max(0.0, beat - self._prev_beat)
        self._prev_beat = beat
        damp = 0.94 ** step
        cap_x, cap_y, cap_z = self.SPIN_CAP
        self.rvx = float(np.clip((self.rvx + (0.00080 + mid * 0.0018) * step + rise * 0.028) * damp, -cap_x, cap_x))
        self.rvy = float(np.clip((self.rvy + (0.00115 + bass * 0.0021) * step + rise * 0.034) * damp, -cap_y, cap_y))
        self.rvz = float(np.clip((self.rvz + (0.00042 + high * 0.0012) * step + rise * 0.016) * damp, -cap_z, cap_z))
        self.rx += self.rvx * step * motion_scale
        self.ry += self.rvy * step * motion_scale
        self.rz += self.rvz * step * motion_scale

        # Scale spring: a beat's rise kicks outward, the spring pulls back to
        # a rest size that bass lifts slightly.
        rest = 1.0 + bass * 0.08
        self.svel += rise * 0.11 + (rest - self.scale) * 0.18 * step
        self.svel *= 0.68 ** step
        self.scale = max(0.5, min(self.SCALE_CAP, self.scale + self.svel * step))
        pulse = min(max(self.svel, 0.0), 1.0)

        R = self._Rx(self.rx) @ self._Ry(self.ry) @ self._Rz(self.rz)
        size = surf.get_size()

        for base_scale, hue_off in ((self.scale, 0.0), (self.scale * 0.45, 0.5)):
            verts = (R @ (self.VERTS * base_scale).T).T
            proj = self._fit_viewport([self._project(v) for v in verts], *size).astype(int).tolist()
            lw = max(1, int(2 + self.svel * 4)) if base_scale > 0.4 else 1
            for ei, (a, b) in enumerate(self.EDGES):
                h = (self.fade_hue + hue_off + ei / len(self.EDGES) * 0.4) % 1.0
                color = hsl(h, l=0.40 + pulse * 0.25)
                pygame.draw.line(surf, color, proj[a], proj[b], lw)

        # Satellites: two cubes 180 degrees apart with their own rotation.
        sat_scale = min(self.scale * 0.28, 0.55)
        ORB_R = 2.6
        self.orb_angle += (0.010 + beat * 0.012) * step * motion_scale
        self.sat_rx += 0.014 * step * motion_scale
        self.sat_ry += 0.020 * step * motion_scale
        Rs = self._Rx(self.sat_rx) @ self._Ry(self.sat_ry)

        current = []
        for si in range(2):
            theta = self.orb_angle + si * math.pi
            ox, oy = ORB_R * math.cos(theta), ORB_R * math.sin(theta)
            verts = (Rs @ (self.VERTS * sat_scale).T).T
            current.append(self._fit_viewport(self._project_sat(verts, ox, oy, sat_scale), *size).astype(int))
        if self._trail_size != size:
            # Old positions belong to another canvas size.
            self._sat_trail = []
            self._trail_size = size
        self._sat_trail.append(np.array(current))
        del self._sat_trail[:-self.SAT_TRAIL]

        # Trailing lines, oldest and dimmest first so newer ones stay on top:
        # a ribbon along each corner's path and a few echo cubes.
        trail = self._sat_trail
        count = len(trail)
        for k in range(count - 1):
            age = (count - 1 - k) / self.SAT_TRAIL       # 0 = newest
            fade = (1.0 - age) ** 1.6
            for si in range(2):
                h = (self.fade_hue + si * 0.5 + age * 0.35) % 1.0
                color = hsl(h, l=(0.05 + 0.30 * fade) * (0.8 + pulse * 0.4))
                start, end = trail[k][si].tolist(), trail[k + 1][si].tolist()
                for v in range(8):
                    pygame.draw.line(surf, color, start[v], end[v], 1)
                if (count - 1 - k) % self.ECHO_STEP == 0:
                    echo = hsl((h + 0.08) % 1.0, l=0.04 + 0.16 * fade)
                    for a, b in self.EDGES:
                        pygame.draw.line(surf, echo, start[a], start[b], 1)

        # The live satellites, drawn last, above their trails.
        for si in range(2):
            proj = current[si].tolist()
            for ei, (a, b) in enumerate(self.EDGES):
                h = (self.fade_hue + si * 0.5 + ei / len(self.EDGES) * 0.4) % 1.0
                color = hsl(h, l=0.42 + pulse * 0.22)
                pygame.draw.line(surf, color, proj[a], proj[b], 2 if min(size) >= 1400 else 1)

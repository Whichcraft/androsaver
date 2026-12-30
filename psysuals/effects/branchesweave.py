"""Branches Weave — a woven fractal tree that grows from the centre.

Branches rebuilt on the ChromaWeave field engine. Seven trunks leave the
centre and each one forks six times. The shader does not draw the segments
one by one: it folds the plane at every fork, so one pass through six levels
shades the whole tree. Every branch is a pair of threads twisted around each
other, one passing over the other, and where branches of neighbouring forks
meet they close into arches, so the tree reads as one woven lattice.

  Bass   → trunk length: the whole tree breathes outward
  Beat   → the threads flash and a bright pulse runs from the centre to the tips
  Mids   → the forks open wider and the twist travels faster
  Treble → the fork nodes sparkle
"""
import math

import numpy as np

from .field_engine import AnalyticField, BeatRing, add_hue, smoothstep, tonemap


_FRAGMENT_SHADER = """
#version 330 core
out vec4 fragColor;
uniform vec2 u_resolution;
uniform float u_travel, u_hue, u_turn, u_trunk, u_high, u_pulse, u_accent,
              u_ring, u_ring_amp;
uniform vec4 u_rot;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float ca=cos(u_turn), sa=sin(u_turn);
    p=mat2(ca,sa,-sa,ca)*p;
    float radius=max(length(p),0.0001);
    float sector=6.2831853/7.0;
    float angle=atan(p.y,p.x+0.000001);
    float arm=floor((angle+0.5*sector)/sector);
    angle-=arm*sector;
    // Local frame of the current branch: it runs from (0,0) to (1,0).
    vec2 q=radius*vec2(cos(angle),sin(angle))/u_trunk;
    float size=u_trunk, path=0.0;
    vec3 colour=vec3(0.006,0.004,0.022);
    colour+=weaveColour(u_hue+radius*0.20)*0.035*(0.5+0.5*cos(radius*9.0-u_travel));
    float flash=0.62+u_pulse*0.30*u_accent;
    for(int i=0;i<6;++i) {
        float level=float(i);
        float x=clamp(q.x,0.0,1.0);
        float along=smoothstep(-0.03,0.02,q.x)*(1.0-smoothstep(0.98,1.03,q.x));
        float phase=x*9.0-u_travel+level*1.3;
        // Two threads twist around the branch and meet at both ends.
        float wobble=0.085*sin(3.14159265*x)*sin(phase);
        float width=0.010+0.016*size;
        float d0=(q.y-wobble)*size/width;
        float d1=(q.y+wobble)*size/width;
        float over=0.5+0.5*cos(phase);
        float hue=u_hue+arm/7.0*0.75+level*0.11;
        float ring=path+x*size-u_ring;
        float lit=(flash+u_ring_amp*exp(-40.0*ring*ring)*0.9)*along;
        colour+=weaveColour(hue)*exp(-d0*d0)*(0.40+0.60*over)*lit;
        colour+=weaveColour(hue+0.10)*exp(-d1*d1)*(1.0-0.60*over)*lit;
        colour+=weaveColour(hue+0.05)*exp(-0.35*min(abs(d0),abs(d1)))*0.07*along;
        vec2 tip=(q-vec2(1.0,0.0))*size;
        colour+=vec3(1.0,0.93,0.82)*exp(-dot(tip,tip)/(width*width*5.0))*(0.10+u_high*0.55*u_accent);
        path+=size;
        // Fold onto the nearer child branch and step into its frame.
        vec2 turn=(i==0||i==2||i==4)?u_rot.xy:u_rot.zw;
        q=vec2(q.x-1.0,abs(q.y));
        q=vec2(q.x*turn.x+q.y*turn.y,-q.x*turn.y+q.y*turn.x)/0.66;
        size*=0.66;
    }
    colour/=1.0+radius*radius*0.18;
    fragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
"""


def _branches_rgb(x, y, uniforms):
    """Same analytic field as GLSL, evaluated on one bounded CPU row tile."""
    turn = uniforms['u_turn']
    ca, sa = math.cos(turn), math.sin(turn)
    px, py = ca*x-sa*y, sa*x+ca*y
    radius = np.maximum(np.hypot(px, py), .0001)
    sector = math.tau/7.
    angle = np.arctan2(py, px+.000001)
    arm = np.floor((angle+.5*sector)/sector)
    angle = angle-arm*sector
    trunk = uniforms['u_trunk']
    qx, qy = radius*np.cos(angle)/trunk, radius*np.sin(angle)/trunk
    size, path = trunk, 0.
    travel, base_hue = uniforms['u_travel'], uniforms['u_hue']
    colour = np.empty(radius.shape+(3,), dtype=np.float32)
    colour[:] = (.006, .004, .022)
    add_hue(colour, base_hue+radius*.20, .035*(.5+.5*np.cos(radius*9.-travel)))
    flash = .62+uniforms['u_pulse']*.30*uniforms['u_accent']
    node = .10+uniforms['u_high']*.55*uniforms['u_accent']
    rot = uniforms['u_rot']
    for level in range(6):
        cx = np.clip(qx, 0., 1.)
        along = smoothstep(-.03, .02, qx)*(1.-smoothstep(.98, 1.03, qx))
        phase = cx*9.-travel+level*1.3
        wobble = .085*np.sin(math.pi*cx)*np.sin(phase)
        width = .010+.016*size
        d0 = (qy-wobble)*size/width
        d1 = (qy+wobble)*size/width
        over = .5+.5*np.cos(phase)
        hue = base_hue+arm/7.*.75+level*.11
        ring = path+cx*size-uniforms['u_ring']
        lit = (flash+uniforms['u_ring_amp']*np.exp(-40.*ring*ring)*.9)*along
        add_hue(colour, hue, np.exp(-d0*d0)*(.40+.60*over)*lit)
        add_hue(colour, hue+.10, np.exp(-d1*d1)*(1.-.60*over)*lit)
        add_hue(colour, hue+.05, np.exp(-.35*np.minimum(np.abs(d0), np.abs(d1)))*.07*along)
        tx, ty = (qx-1.)*size, qy*size
        glow = np.exp(-(tx*tx+ty*ty)/(width*width*5.))*node
        for channel, tint in enumerate((1., .93, .82)):
            colour[..., channel] += glow*tint
        path += size
        cos_t, sin_t = (rot[0], rot[1]) if level % 2 == 0 else (rot[2], rot[3])
        fx, fy = qx-1., np.abs(qy)
        qx, qy = (fx*cos_t+fy*sin_t)/.66, (-fx*sin_t+fy*cos_t)/.66
        size *= .66
    colour /= (1.+radius*radius*.18)[..., None]
    return tonemap(colour)


class BranchesWeave(AnalyticField):
    FRAGMENT_SHADER = _FRAGMENT_SHADER
    # Six fork levels per pixel: large screens shade 1280x720, as ChromaWeave.
    LARGE_SCREEN_GL_PIXELS = 1280 * 720
    CPU_FIELD = staticmethod(_branches_rgb)
    TRUNK_REST = 0.38
    TRUNK_MAX = 0.45
    SPREAD_REST = 0.46
    # The twist phase enters only through sin and cos of (… - travel).
    TRAVEL_WRAP = math.tau
    RING_END = 1.3

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._time = 0.
        self._travel = 0.
        self._hue = float(self.rng.random())
        self._turn = float(self.rng.random())*math.tau
        self._trunk = self.TRUNK_REST
        self._spread = self.SPREAD_REST
        # The pulse position is a path length from the centre along the tree.
        self._ring = BeatRing(0., self.RING_END, 1.0)

    def _advance(self, beat):
        motion, light = self._audio_response(beat)
        step = self._frame_step()
        dt = step/60.
        motion_scale, accent = self._profile_response()
        bass, mid = min(float(motion[0]), 1.5), min(float(motion[1]), 1.5)
        pulse = float(light[0])
        self._time += dt
        self._travel = (self._travel+dt*(1.1+mid*1.2)*motion_scale) % self.TRAVEL_WRAP
        self._turn = (self._turn+dt*.07*motion_scale) % math.tau
        self._hue = (self._hue+dt*.02) % 1.
        rest = min(self.TRUNK_MAX, self.TRUNK_REST+bass*.045)
        self._trunk += (rest-self._trunk)*(1.-.94**step)
        self._spread += (self.SPREAD_REST+mid*.13-self._spread)*(1.-.96**step)
        # Even and odd fork levels sway against each other.
        even = self._spread*(1.+.14*math.sin(self._time*.4))
        odd = self._spread*(1.+.14*math.sin(self._time*.4+2.1))
        ring, ring_amp = self._ring.update(pulse, dt)
        return dict(u_travel=self._travel, u_hue=self._hue, u_turn=self._turn,
                    u_trunk=self._trunk, u_high=float(light[2]), u_pulse=pulse,
                    u_accent=accent, u_ring=ring, u_ring_amp=ring_amp,
                    u_rot=(math.cos(even), math.sin(even), math.cos(odd), math.sin(odd)))

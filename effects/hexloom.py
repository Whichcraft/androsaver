"""Hex Loom — an endless honeycomb of woven rosettes.

Built on the ChromaWeave field engine. The plane is cut into hexagonal
cells and every cell is folded twelve times around its own centre, so the
weave repeats as a seamless tessellated kaleidoscope instead of one central
mandala. Two layers of threads and a petal ring fill each cell; the whole
lattice turns and drifts slowly.

  Bass   → the cells breathe: the lattice zooms with the smoothed bass
  Beat   → a wave of light runs outward across the cells from the centre
  Mids   → weave speed
  Treble → sparkle on the threads and bright cell corners
"""
import math

import numpy as np

from .field_engine import AnalyticField, BeatRing, add_hue, smoothstep, tonemap


_FRAGMENT_SHADER = """
#version 330 core
out vec4 fragColor;
uniform vec2 u_resolution, u_drift;
uniform float u_time, u_weave, u_hue, u_turn, u_zoom, u_high, u_pulse, u_accent,
              u_ring, u_ring_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float screen=length(p);
    float ca=cos(u_turn), sa=sin(u_turn);
    vec2 g=mat2(ca,sa,-sa,ca)*p*u_zoom+u_drift;
    // Nearest centre of a hexagonal lattice (two offset rectangular grids).
    vec2 size=vec2(1.0,1.7320508);
    vec2 a=mod(g,size)-size*0.5;
    vec2 b=mod(g-size*0.5,size)-size*0.5;
    vec2 local=(dot(a,a)<dot(b,b))?a:b;
    float radius=length(local);
    float angle=atan(local.y,local.x+0.000001);
    float wedge=1.0471975512;
    float folded=abs(mod(angle+wedge*0.5,wedge)-wedge*0.5);
    vec2 q=radius*vec2(cos(folded),sin(folded));
    // Distance to the cell border: 0 at the centre, 0.5 on the edge.
    float edge=0.5-q.x;
    float centre=smoothstep(0.03,0.12,radius);
    vec3 colour=vec3(0.006,0.004,0.024);
    float sparkleGain=u_high*0.20*u_accent;
    for(int i=0;i<2;++i) {
        float layer=float(i);
        vec2 z=q*(5.0+layer*3.0);
        z.x+=0.35*sin(z.y*1.6+u_time*0.23+layer);
        z.y+=0.25*sin(z.x*1.3-u_time*0.19);
        float weave=sin(z.x*2.0-u_weave+sin(z.y*2.6+u_time*0.31))*cos(z.y*3.2+u_time*0.4);
        float thread=exp(-80.0*weave*weave);
        float halo=exp(-7.0*abs(weave));
        float over=0.5+0.5*sin(z.x*2.3+z.y*1.7-u_time*0.42);
        float hue=u_hue+layer*0.21+radius*0.55+folded*0.30+weave*0.06;
        float light=(0.62+u_pulse*0.25*u_accent)*thread*(0.42+over*0.58)+halo*0.13;
        colour+=weaveColour(hue)*light*centre/(1.0+layer*0.5);
        if(sparkleGain>0.0001 && thread>0.002) {
            float sparkle=pow(max(0.0,sin(z.x*4.0+u_time*0.5)*cos(z.y*4.3-u_time*0.2)),18.0);
            colour+=vec3(0.25,0.8,1.0)*sparkle*thread*sparkleGain*centre;
        }
    }
    // A petal ring in every cell and a thin bright seam along the cell edges.
    float distance=radius-(0.27+0.05*cos(angle*6.0+u_time*0.25));
    colour+=weaveColour(u_hue+0.45+radius*0.4)*exp(-900.0*distance*distance)*0.30*centre;
    colour+=weaveColour(u_hue+0.72)*exp(-edge*edge*2600.0)*(0.20+u_high*0.25*u_accent);
    float ring=screen-u_ring;
    colour*=1.0+u_ring_amp*1.6*exp(-14.0*ring*ring);
    colour/=1.0+screen*screen*0.25;
    fragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
"""


def _hex_rgb(x, y, uniforms):
    """Same analytic field as GLSL, evaluated on one bounded CPU row tile."""
    time, turn, zoom = uniforms['u_time'], uniforms['u_turn'], uniforms['u_zoom']
    ca, sa = math.cos(turn), math.sin(turn)
    screen = np.hypot(x, y)
    gx = (ca*x-sa*y)*zoom+uniforms['u_drift'][0]
    gy = (sa*x+ca*y)*zoom+uniforms['u_drift'][1]
    sx, sy = 1., 1.7320508
    ax, ay = gx % sx-sx*.5, gy % sy-sy*.5
    bx, by = (gx-sx*.5) % sx-sx*.5, (gy-sy*.5) % sy-sy*.5
    first = ax*ax+ay*ay < bx*bx+by*by
    lx, ly = np.where(first, ax, bx), np.where(first, ay, by)
    radius = np.hypot(lx, ly)
    angle = np.arctan2(ly, lx+.000001)
    wedge = math.pi/3
    folded = np.abs((angle+wedge*.5) % wedge-wedge*.5)
    qx, qy = radius*np.cos(folded), radius*np.sin(folded)
    edge = .5-qx
    centre = smoothstep(.03, .12, radius)
    colour = np.empty(radius.shape+(3,), dtype=np.float32)
    colour[:] = (.006, .004, .024)
    gain = uniforms['u_high']*.20*uniforms['u_accent']
    for layer in range(2):
        zx, zy = qx*(5.+layer*3.), qy*(5.+layer*3.)
        zx = zx+.35*np.sin(zy*1.6+time*.23+layer)
        zy = zy+.25*np.sin(zx*1.3-time*.19)
        weave = np.sin(zx*2.-uniforms['u_weave']+np.sin(zy*2.6+time*.31))*np.cos(zy*3.2+time*.4)
        thread = np.exp(-80.*weave*weave)
        halo = np.exp(-7.*np.abs(weave))
        over = .5+.5*np.sin(zx*2.3+zy*1.7-time*.42)
        hue = uniforms['u_hue']+layer*.21+radius*.55+folded*.30+weave*.06
        light = (.62+uniforms['u_pulse']*.25*uniforms['u_accent'])*thread*(.42+over*.58)+halo*.13
        add_hue(colour, hue, light*centre/(1.+layer*.5))
        if gain > 1e-4:
            sparkle = np.maximum(0., np.sin(zx*4.+time*.5)*np.cos(zy*4.3-time*.2))**18
            sparkle *= thread*gain*centre
            for channel, tint in enumerate((.25, .8, 1.)):
                colour[..., channel] += sparkle*tint
    distance = radius-(.27+.05*np.cos(angle*6.+time*.25))
    add_hue(colour, uniforms['u_hue']+.45+radius*.4, np.exp(-900.*distance*distance)*.30*centre)
    add_hue(colour, uniforms['u_hue']+.72+np.zeros_like(radius),
            np.exp(-edge*edge*2600.)*(.20+uniforms['u_high']*.25*uniforms['u_accent']))
    ring = screen-uniforms['u_ring']
    colour *= (1.+uniforms['u_ring_amp']*1.6*np.exp(-14.*ring*ring))[..., None]
    colour /= (1.+screen*screen*.25)[..., None]
    return tonemap(colour)


class HexLoom(AnalyticField):
    FRAGMENT_SHADER = _FRAGMENT_SHADER
    CPU_FIELD = staticmethod(_hex_rgb)
    LARGE_SCREEN_GL_PIXELS = 1280 * 720
    # The lattice repeats after these drift distances, so the drift wraps.
    DRIFT_WRAP = (1., 1.7320508)

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._time = 0.
        self._weave = 0.
        self._hue = float(self.rng.random())
        self._turn = 0.
        self._zoom = 1.25
        self._drift = [0., 0.]
        self._ring = BeatRing(0., 3., 1.5)

    def _advance(self, beat):
        motion, light = self._audio_response(beat)
        step = self._frame_step()
        dt = step/60.
        motion_scale, accent = self._profile_response()
        bass, mid = float(min(motion[0], 1.5)), float(min(motion[1], 1.5))
        pulse = float(light[0])
        advance = dt*(1.+mid*.18)
        self._time += advance
        self._weave = (self._weave+advance*(.75+mid*.30)) % math.tau
        self._turn += dt*.035*motion_scale
        self._hue = (self._hue+dt*.018) % 1.
        # Bass makes the cells swell (a lower zoom shows larger cells).
        self._zoom += (1.25-bass*.22-self._zoom)*(1.-.94**step)
        self._drift[0] = (self._drift[0]+dt*.030*motion_scale) % self.DRIFT_WRAP[0]
        self._drift[1] = (self._drift[1]+dt*.017*motion_scale) % self.DRIFT_WRAP[1]
        ring, ring_amp = self._ring.update(pulse, dt)
        return dict(u_time=self._time, u_weave=self._weave, u_hue=self._hue,
                    u_turn=self._turn, u_zoom=self._zoom, u_drift=tuple(self._drift),
                    u_high=float(light[2]), u_pulse=pulse, u_accent=accent,
                    u_ring=ring, u_ring_amp=ring_amp)

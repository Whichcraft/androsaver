"""Lotus Bloom — a mandala of layered glass petals that opens with the music.

Built on the ChromaWeave field engine. Four rings of pointed petals lie
around a jewel at the centre, each ring offset by half a petal from the next
and turning slowly against its neighbours. Every petal has a bright outline,
a soft glow towards its tip and woven veins inside; the rings overlap like
coloured glass. Colour runs from magenta at the heart to teal and gold at
the rim.

  Bass   → the flower opens: all petals grow longer with the smoothed bass
  Beat   → a bloom of light travels from the heart out through the rings
  Mids   → vein movement and turning speed
  Treble → sparkle along the petal outlines and a brighter jewel
"""
import math

import numpy as np

from .field_engine import AnalyticField, BeatRing, add_hue, smoothstep, tonemap


_FRAGMENT_SHADER = """
#version 330 core
out vec4 fragColor;
uniform vec2 u_resolution;
uniform float u_time, u_vein, u_hue, u_turn, u_open, u_high, u_pulse, u_accent,
              u_ring, u_ring_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float radius=max(length(p),0.0001);
    float angle=atan(p.y,p.x+0.000001);
    vec3 colour=vec3(0.010,0.004,0.022);
    float sparkleGain=u_high*0.35*u_accent;
    for(int i=0;i<4;++i) {
        float layer=float(i);
        float petals=(i<2)?8.0:16.0;
        float spin=(i==0||i==2)?1.0:-0.6;
        // Half a petal of offset between neighbouring rings.
        float s=(angle+u_turn*spin)*petals/6.2831853+layer*0.5;
        float t=abs(fract(s)-0.5)*2.0;          // 0 on the petal axis, 1 between petals
        float inner=0.07+layer*0.19;
        float length_=(0.30+layer*0.035)*(0.80+u_open*0.32);
        // Pointed petal: full length on the axis, closing to the base between petals.
        float outline=inner+length_*pow(max(0.0,1.0-t*t),0.75);
        float along=clamp((radius-inner)/max(outline-inner,0.0001),0.0,1.5);
        float inside=smoothstep(inner-0.012,inner+0.012,radius)
                    *(1.0-smoothstep(outline-0.010,outline+0.010,radius));
        float d=radius-outline;
        float rim=exp(-d*d*5200.0)*smoothstep(inner-0.02,inner+0.03,radius);
        float weave=sin(t*7.8539816+sin(along*6.0-u_vein+layer)*0.9)*cos(along*5.0+u_vein*0.6+layer*1.3);
        float vein=exp(-55.0*weave*weave);
        float hue=u_hue+layer*0.14+along*0.10+t*0.05;
        float glow=along*along*0.20+0.05;
        float light=rim*(0.85+u_pulse*0.30*u_accent)+inside*(vein*0.34+glow);
        colour+=weaveColour(hue)*light/(1.0+layer*0.15);
        if(sparkleGain>0.0001 && rim>0.002) {
            float sparkle=pow(max(0.0,sin(t*31.4159265+u_time*1.1+layer*2.0)),10.0);
            colour+=vec3(0.75,0.95,1.0)*sparkle*rim*sparkleGain;
        }
    }
    // The jewel: a small twelve-rayed heart.
    float rays=0.5+0.5*cos(angle*12.0-u_turn*4.0);
    colour+=(weaveColour(u_hue+0.92)*0.6+vec3(0.4))*exp(-radius*radius*(190.0-rays*90.0))
            *(0.55+u_high*0.35*u_accent+u_pulse*0.25*u_accent);
    float ring=radius-u_ring;
    colour*=1.0+u_ring_amp*1.5*exp(-22.0*ring*ring);
    colour/=1.0+radius*radius*0.22;
    fragColor=vec4(1.0-exp(-colour*1.9),1.0);
}
"""


def _lotus_rgb(x, y, uniforms):
    """Same analytic field as GLSL, evaluated on one bounded CPU row tile."""
    time, vein_time, turn = uniforms['u_time'], uniforms['u_vein'], uniforms['u_turn']
    radius = np.maximum(np.hypot(x, y), .0001)
    angle = np.arctan2(y, x+.000001)
    colour = np.empty(radius.shape+(3,), dtype=np.float32)
    colour[:] = (.010, .004, .022)
    gain = uniforms['u_high']*.35*uniforms['u_accent']
    for layer, (petals, spin) in enumerate(((8., 1.), (8., -.6), (16., 1.), (16., -.6))):
        s = (angle+turn*spin)*petals/math.tau+layer*.5
        t = np.abs(s-np.floor(s)-.5)*2.
        inner = .07+layer*.19
        length = (.30+layer*.035)*(.80+uniforms['u_open']*.32)
        outline = inner+length*np.maximum(0., 1.-t*t)**.75
        along = np.clip((radius-inner)/np.maximum(outline-inner, .0001), 0., 1.5)
        inside = smoothstep(inner-.012, inner+.012, radius)*(1.-smoothstep(outline-.010, outline+.010, radius))
        d = radius-outline
        rim = np.exp(-d*d*5200.)*smoothstep(inner-.02, inner+.03, radius)
        weave = np.sin(t*7.8539816+np.sin(along*6.-vein_time+layer)*.9)*np.cos(along*5.+vein_time*.6+layer*1.3)
        vein = np.exp(-55.*weave*weave)
        hue = uniforms['u_hue']+layer*.14+along*.10+t*.05
        glow = along*along*.20+.05
        light = rim*(.85+uniforms['u_pulse']*.30*uniforms['u_accent'])+inside*(vein*.34+glow)
        add_hue(colour, hue, light/(1.+layer*.15))
        if gain > 1e-4:
            sparkle = np.maximum(0., np.sin(t*31.4159265+time*1.1+layer*2.))**10*rim*gain
            for channel, tint in enumerate((.75, .95, 1.)):
                colour[..., channel] += sparkle*tint
    rays = .5+.5*np.cos(angle*12.-turn*4.)
    jewel = np.exp(-radius*radius*(190.-rays*90.))
    jewel *= .55+uniforms['u_high']*.35*uniforms['u_accent']+uniforms['u_pulse']*.25*uniforms['u_accent']
    for channel, offset in enumerate((0., .3333, .6667)):
        colour[..., channel] += jewel*((.5+.5*math.cos(math.tau*(uniforms['u_hue']+.92+offset)))*.6+.4)
    ring = radius-uniforms['u_ring']
    colour *= ((1.+uniforms['u_ring_amp']*1.5*np.exp(-22.*ring*ring))/(1.+radius*radius*.22))[..., None]
    return tonemap(colour, 1.9)


class LotusBloom(AnalyticField):
    FRAGMENT_SHADER = _FRAGMENT_SHADER
    CPU_FIELD = staticmethod(_lotus_rgb)
    # Four petal layers: large screens shade 1280x720, as ChromaWeave.
    LARGE_SCREEN_GL_PIXELS = 1280 * 720
    # The turn is used with factors 1, -0.6 and 4 on 8/16 petals; after five
    # full turns every one of them is back at a whole petal.
    TURN_WRAP = math.tau * 5.

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._time = 0.
        self._vein = 0.
        self._hue = .86      # magenta heart
        self._turn = 0.
        self._open = 0.
        self._ring = BeatRing(0., 2.6, 1.3)

    def _advance(self, beat):
        motion, light = self._audio_response(beat)
        step = self._frame_step()
        dt = step/60.
        motion_scale, accent = self._profile_response()
        bass, mid = float(min(motion[0], 1.5)), float(min(motion[1], 1.5))
        pulse = float(light[0])
        self._time += dt
        self._vein = (self._vein+dt*(.55+mid*.7)) % (math.tau*5.)
        self._turn = (self._turn+dt*.045*motion_scale*(1.+mid*.6)) % self.TURN_WRAP
        self._hue = (self._hue+dt*.008) % 1.
        # The flower breathes slowly by itself and opens with the bass.
        rest = .35+.20*math.sin(self._time*.23)+bass*.55
        self._open += (min(1.5, rest)-self._open)*(1.-.95**step)
        ring, ring_amp = self._ring.update(pulse, dt)
        return dict(u_time=self._time, u_vein=self._vein, u_hue=self._hue,
                    u_turn=self._turn, u_open=self._open, u_high=float(light[2]),
                    u_pulse=pulse, u_accent=accent, u_ring=ring, u_ring_amp=ring_amp)

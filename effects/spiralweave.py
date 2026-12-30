"""Spiral Weave — a woven vortex of spiral arms flying towards the viewer.

Spiral rebuilt on the ChromaWeave field engine. The frame is read in
log-polar coordinates, so the arms are true logarithmic spirals that keep
their shape while they stream outward. Three layers of arms wind in opposite
directions and cross over each other; every arm carries wiggling threads and
cross rings at regular depths, and neighbouring arms are separated by a thin
dark gap. Each arm has its own colour of the rainbow.

  Bass   → travel speed; each beat rise makes the whole vortex jump outward
           on a spring and launches a bright ring from the centre
  Mids   → how tightly the arms wind
  Treble → white-cyan sparkle on the threads
"""
import math

import numpy as np

from .field_engine import AnalyticField, BeatRing, add_hue, smoothstep, tonemap


_FRAGMENT_SHADER = """
#version 330 core
out vec4 fragColor;
uniform vec2 u_resolution;
uniform float u_time, u_travel, u_twist, u_hue, u_turn, u_scale, u_high, u_pulse,
              u_accent, u_ring, u_ring_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float ca=cos(u_turn), sa=sin(u_turn);
    p=mat2(ca,sa,-sa,ca)*p/u_scale;
    float radius=max(length(p),0.0001);
    float angle=atan(p.y,p.x+0.000001);
    float depth=log(radius);
    float centre=smoothstep(0.03,0.16,radius);
    float near=0.35+0.65*smoothstep(0.05,1.10,radius);
    vec3 colour=vec3(0.006,0.004,0.022);
    float sparkleGain=u_high*0.18*u_accent;
    for(int i=0;i<3;++i) {
        float layer=float(i);
        float arms=(i==2)?3.0:6.0;
        float wind=(i==1)?-0.7:((i==2)?1.6:1.0);
        float s=(angle+wind*u_twist*depth)*arms/6.2831853;
        float arm=floor(s);
        float f=fract(s)-0.5;
        // Whole-turn phase step per arm: the cross rings stagger from arm to
        // arm, and the pattern still closes where the angle wraps.
        float v=depth*(2.2+layer*0.6)-u_travel*(1.0+layer*0.5)+arm*6.2831853/arms;
        // The first layer keeps nearly straight threads so the arms read
        // clearly; the others wiggle more and weave through them.
        float wiggle=(i==0)?0.30:((i==1)?0.9:0.6);
        float weave=sin(f*6.2831853+sin(v*3.0+u_time*0.3)*wiggle)*cos(v*2.0-u_time*0.25+layer);
        float thread=exp(-70.0*weave*weave);
        float halo=exp(-7.0*abs(weave));
        float seam=1.0-smoothstep(0.40,0.5,abs(f));
        float hue=u_hue+arm/arms+depth*0.14+layer*0.17;
        float band=1.0-smoothstep(0.10,0.48,abs(f));
        float light=((0.62+u_pulse*0.25*u_accent)*thread+halo*0.12+band*0.07)*seam;
        colour+=weaveColour(hue)*light*centre*near/(1.0+layer*0.6);
        if(sparkleGain>0.0001 && thread>0.002) {
            float sparkle=pow(max(0.0,sin(v*6.0+u_time*0.4)*cos(f*12.0)),16.0);
            colour+=vec3(0.25,0.85,1.0)*sparkle*thread*seam*sparkleGain*centre;
        }
    }
    float ring=depth-u_ring;
    colour+=(vec3(0.55)+0.45*weaveColour(u_hue+0.5))*u_ring_amp*exp(-30.0*ring*ring)*centre*smoothstep(0.12,0.4,radius)*0.6;
    colour/=1.0+radius*radius*0.2;
    fragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
"""


def _spiral_rgb(x, y, uniforms):
    """Same analytic field as GLSL, evaluated on one bounded CPU row tile."""
    time, turn = uniforms['u_time'], uniforms['u_turn']
    ca, sa = math.cos(turn), math.sin(turn)
    scale = uniforms['u_scale']
    px, py = (ca*x-sa*y)/scale, (sa*x+ca*y)/scale
    radius = np.maximum(np.hypot(px, py), .0001)
    angle = np.arctan2(py, px+.000001)
    depth = np.log(radius)
    centre = smoothstep(.03, .16, radius)
    near = .35+.65*smoothstep(.05, 1.10, radius)
    colour = np.empty(radius.shape+(3,), dtype=np.float32)
    colour[:] = (.006, .004, .022)
    gain = uniforms['u_high']*.18*uniforms['u_accent']
    for layer, (arms, wind, wiggle) in enumerate(((6., 1., .30), (6., -.7, .9), (3., 1.6, .6))):
        s = (angle+wind*uniforms['u_twist']*depth)*arms/math.tau
        arm = np.floor(s)
        f = s-arm-.5
        v = depth*(2.2+layer*.6)-uniforms['u_travel']*(1.+layer*.5)+arm*math.tau/arms
        weave = np.sin(f*math.tau+np.sin(v*3.+time*.3)*wiggle)*np.cos(v*2.-time*.25+layer)
        thread = np.exp(-70.*weave*weave)
        halo = np.exp(-7.*np.abs(weave))
        seam = 1.-smoothstep(.40, .5, np.abs(f))
        hue = uniforms['u_hue']+arm/arms+depth*.14+layer*.17
        band = 1.-smoothstep(.10, .48, np.abs(f))
        light = ((.62+uniforms['u_pulse']*.25*uniforms['u_accent'])*thread+halo*.12+band*.07)*seam
        add_hue(colour, hue, light*centre*near/(1.+layer*.6))
        if gain > 1e-4:
            sparkle = np.maximum(0., np.sin(v*6.+time*.4)*np.cos(f*12.))**16
            sparkle *= thread*seam*gain*centre
            for channel, tint in enumerate((.25, .85, 1.)):
                colour[..., channel] += sparkle*tint
    ring = depth-uniforms['u_ring']
    glow = uniforms['u_ring_amp']*np.exp(-30.*ring*ring)*centre*smoothstep(.12, .4, radius)*.6
    for channel, offset in enumerate((0., .3333, .6667)):
        colour[..., channel] += glow*(.55+.45*(.5+.5*math.cos(math.tau*(uniforms['u_hue']+.5+offset))))
    colour /= (1.+radius*radius*.2)[..., None]
    return tonemap(colour)


class SpiralWeave(AnalyticField):
    FRAGMENT_SHADER = _FRAGMENT_SHADER
    # As ChromaWeave: three woven layers, so large screens shade 1280x720.
    LARGE_SCREEN_GL_PIXELS = 1280 * 720
    CPU_FIELD = staticmethod(_spiral_rgb)
    RING_START = math.log(0.10)
    RING_END = math.log(2.8)
    # Every layer's travel factor times this is a whole number of turns, so
    # the travel phase wraps without a visible jump.
    TRAVEL_WRAP = math.tau * 2.

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._time = 0.
        self._travel = 0.
        self._twist = 1.1
        self._hue = float(self.rng.random())
        self._turn = 0.
        self._scale = 1.
        self._scale_velocity = 0.
        self._beat_prev = 0.
        self._ring = BeatRing(self.RING_START, self.RING_END, 1.7)

    def _advance(self, beat):
        motion, light = self._audio_response(beat)
        step = self._frame_step()
        dt = step/60.
        motion_scale, accent = self._profile_response()
        bass, mid = float(motion[0]), float(motion[1])
        pulse = float(light[0])
        self._time += dt*(1.+mid*.2)
        # The arms stream outward all the time; bass speeds them up.
        self._travel = (self._travel+dt*(.55+min(bass, 1.5)*.60)*motion_scale) % self.TRAVEL_WRAP
        self._twist += (1.1+min(mid, 1.5)*.7-self._twist)*(1.-.97**step)
        self._turn += dt*.10*motion_scale
        self._hue = (self._hue+dt*.02) % 1.
        # Beat spring: a rise throws the vortex outward, then it settles.
        rise = max(0., pulse-self._beat_prev)
        self._beat_prev = pulse
        self._scale_velocity += rise*.10+(1.-self._scale)*.10*step
        self._scale_velocity *= .80**step
        self._scale = max(.85, min(1.30, self._scale+self._scale_velocity*step))
        ring, ring_amp = self._ring.update(pulse, dt)
        return dict(u_time=self._time, u_travel=self._travel, u_twist=self._twist,
                    u_hue=self._hue, u_turn=self._turn, u_scale=self._scale,
                    u_high=float(light[2]), u_pulse=pulse, u_accent=accent,
                    u_ring=ring, u_ring_amp=ring_amp)

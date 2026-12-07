"""Mandala Loom — a slow tunnel of woven rings travelling towards the viewer.

Built on the ChromaWeave field engine. ChromaWeave's flat radius becomes a
log-polar depth coordinate, so the weave turns into concentric bands that
travel outward; a sixfold fold gives the mandala symmetry. Every band has its
own thread phase, so neighbouring rings interlace instead of repeating, and
a thin dark seam separates them.

  Bass   → a bright gold ring launched from the centre on each beat rise
  Mids   → travel speed and twist of the bands
  Treble → cyan sparkle on the thread crossings
"""
import math

import numpy as np

from .field_engine import AnalyticField


_FRAGMENT_SHADER = """
#version 330 core
out vec4 fragColor;
uniform vec2 u_resolution;
uniform float u_time, u_travel, u_twist, u_hue, u_turn, u_high, u_pulse, u_accent,
              u_ring, u_ring_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float ca=cos(u_turn), sa=sin(u_turn);
    p=mat2(ca,sa,-sa,ca)*p;
    float radius=max(length(p),0.0001);
    float angle=atan(p.y,p.x+0.000001);
    float wedge=1.0471975512;
    float folded=abs(mod(angle+wedge*0.5,wedge)-wedge*0.5);
    float depth=log(radius);
    float centre=smoothstep(0.04,0.20,radius);
    vec3 rim=mix(vec3(0.30,0.22,1.0),vec3(1.0,0.72,0.28),smoothstep(0.25,1.35,radius));
    vec3 colour=vec3(0.010,0.006,0.030);
    float sparkleGain=u_high*0.18*u_accent;
    for(int i=0;i<3;++i) {
        float layer=float(i);
        float u=depth*(2.6+layer*0.7)-u_travel*(1.0+layer*0.15);
        float band=floor(u);
        float f=fract(u)-0.5;
        // Golden-ratio phase step: every band differs from its neighbours.
        float phase=fract(band*0.6180340+layer*0.29)*6.2831853;
        float v=folded*(4.0+layer)+u_twist*u+phase;
        float weave=sin(f*6.2831853+sin(v*3.0+u_time*0.3)*0.9)*cos(v*2.0-u_time*0.25+layer);
        float thread=exp(-70.0*weave*weave);
        float halo=exp(-7.0*abs(weave));
        float seam=1.0-smoothstep(0.40,0.5,abs(f));
        float hue=u_hue+depth*0.12+layer*0.17+folded*0.30;
        vec3 tint=weaveColour(hue)*0.55+rim*0.45;
        float light=((0.62+u_pulse*0.25*u_accent)*thread+halo*0.14)*seam;
        colour+=tint*light*centre/(1.0+layer*0.6);
        // Sparkle only shows on a thread; skipping it elsewhere saves four
        // transcendental calls per layer on most pixels.
        if(sparkleGain>0.0001 && thread>0.002) {
            float sparkle=pow(max(0.0,sin(v*6.0+u_time*0.4)*cos(f*12.0)),16.0);
            colour+=vec3(0.25,0.85,1.0)*sparkle*thread*seam*sparkleGain*centre;
        }
    }
    float ring=depth-u_ring;
    colour+=vec3(1.0,0.78,0.38)*u_ring_amp*exp(-30.0*ring*ring)*centre*0.6;
    colour/=1.0+radius*radius*0.25;
    fragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
"""


def _loom_rgb(x, y, uniforms):
    """Same analytic field as GLSL, evaluated on one bounded CPU row tile."""
    time, turn = uniforms['u_time'], uniforms['u_turn']
    ca, sa = math.cos(turn), math.sin(turn)
    px, py = ca*x-sa*y, sa*x+ca*y
    radius = np.maximum(np.hypot(px, py), .0001)
    angle = np.arctan2(py, px+.000001)
    wedge = math.pi/3
    folded = np.abs((angle+wedge*.5) % wedge-wedge*.5)
    depth = np.log(radius)
    centre = np.clip((radius-.04)/.16, 0., 1.)
    centre = centre*centre*(3.-2.*centre)
    t = np.clip((radius-.25)/1.10, 0., 1.)
    t = t*t*(3.-2.*t)
    rim = [(.30+.70*t), (.22+.50*t), (1.-.72*t)]
    colour = np.empty(radius.shape+(3,), dtype=np.float32)
    colour[:] = (.010, .006, .030)
    for layer in range(3):
        u = depth*(2.6+layer*.7)-uniforms['u_travel']*(1.+layer*.15)
        band = np.floor(u)
        f = u-band-.5
        phase = np.mod(band*.6180340+layer*.29, 1.)*math.tau
        v = folded*(4.+layer)+uniforms['u_twist']*u+phase
        weave = np.sin(f*math.tau+np.sin(v*3.+time*.3)*.9)*np.cos(v*2.-time*.25+layer)
        thread = np.exp(-70.*weave*weave)
        halo = np.exp(-7.*np.abs(weave))
        seam = np.clip((.5-np.abs(f))/.10, 0., 1.)
        seam = seam*seam*(3.-2.*seam)
        hue = uniforms['u_hue']+depth*.12+layer*.17+folded*.30
        light = ((.62+uniforms['u_pulse']*.25*uniforms['u_accent'])*thread+halo*.14)*seam
        light *= centre/(1.+layer*.6)
        for channel, offset in enumerate((0., .3333, .6667)):
            tint = (.5+.5*np.cos(math.tau*(hue+offset)))*.55+rim[channel]*.45
            colour[..., channel] += tint*light
        gain = uniforms['u_high']*.18*uniforms['u_accent']
        if gain > 1e-4:
            sparkle = np.maximum(0., np.sin(v*6.+time*.4)*np.cos(f*12.))**16
            sparkle *= thread*seam*gain*centre
            for channel, tint in enumerate((.25, .85, 1.)):
                colour[..., channel] += sparkle*tint
    ring = depth-uniforms['u_ring']
    glow = uniforms['u_ring_amp']*np.exp(-30.*ring*ring)*centre*.6
    for channel, tint in enumerate((1., .78, .38)):
        colour[..., channel] += glow*tint
    colour /= (1.+radius*radius*.25)[..., None]
    return np.clip((1.-np.exp(-colour*2.0))*255., 0., 255.).astype(np.uint8)


class MandalaLoom(AnalyticField):
    FRAGMENT_SHADER = _FRAGMENT_SHADER
    # On screens above 1080p (TVs) shade at most 1280x720 and upscale 3x at
    # 4K; at 1080p this shader alone misses 60 FPS on integrated GPUs.
    LARGE_SCREEN_GL_PIXELS = 1280 * 720
    CPU_FIELD = staticmethod(_loom_rgb)
    RING_START = math.log(0.12)     # depth where a beat ring is launched
    RING_END = math.log(2.5)        # depth beyond the frame corners

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._time = 0.
        self._travel = 0.
        self._twist = .15
        self._hue = float(self.rng.random())
        self._turn = 0.
        self._ring = self.RING_END
        self._ring_amp = 0.
        self._pulse_prev = 0.

    def _advance(self, beat):
        motion, light = self._audio_response(beat)
        dt = self._frame_step()/60.
        motion_scale, accent = self._profile_response()
        mid = float(motion[1])
        pulse = float(light[0])
        self._time += dt*(1.+mid*.2)
        # Bands travel outward all the time; mids speed them up and twist them.
        self._travel += dt*(.35+mid*.40)*motion_scale
        self._twist += (.15+min(mid, 1.5)*.35-self._twist)*(1.-.97**(dt*60.))
        self._turn += dt*.05*motion_scale
        self._hue = (self._hue+dt*.015) % 1.
        # Every clear beat rise launches a gold ring from the centre.
        rise = pulse-self._pulse_prev
        self._pulse_prev = pulse
        if rise > .08:
            self._ring = self.RING_START
            self._ring_amp = min(1.2, self._ring_amp*.5+rise*2.)
        if self._ring < self.RING_END:
            self._ring += dt*1.6
        self._ring_amp *= .25**dt
        return dict(u_time=self._time, u_travel=self._travel, u_twist=self._twist,
                    u_hue=self._hue, u_turn=self._turn, u_high=float(light[2]),
                    u_pulse=pulse, u_accent=accent, u_ring=self._ring,
                    u_ring_amp=self._ring_amp)

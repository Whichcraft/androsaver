"""Nova Weave — a sevenfold kaleidoscope of woven, music-shaped rings.

Nova rebuilt on the ChromaWeave field engine. Four concentric rings spin in
alternating directions, each mirrored seven times around the centre. Every
ring is bent into a waveform whose height follows one band of the music and
is wrapped in fine woven filaments. Two seven-pointed star outlines turn
against each other between the rings.

  Bass   → inner ring height; each beat rise throws all rings outward on
           springs that snap back, the outer ones a moment later
  Mids   → second ring height and the spin speed
  Treble → third ring height, star brightness and sparkle on the rings
"""
import math

import numpy as np

from .field_engine import AnalyticField, add_hue, smoothstep, tonemap


_FRAGMENT_SHADER = """
#version 330 core
out vec4 fragColor;
uniform vec2 u_resolution;
uniform float u_time, u_hue, u_star, u_bass, u_high, u_pulse, u_accent;
uniform vec4 u_rot, u_off, u_amp;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float radius=max(length(p),0.0001);
    float angle=atan(p.y,p.x+0.000001);
    float wedge=0.8975979;
    float centre=smoothstep(0.02,0.10,radius);
    vec3 colour=vec3(0.008,0.004,0.020);
    float sparkleGain=u_high*0.30*u_accent;
    for(int i=0;i<4;++i) {
        float layer=float(i);
        float t=abs(mod(angle+u_rot[i]+wedge*0.5,wedge)-wedge*0.5)/(wedge*0.5);
        float wave=0.55*sin(t*9.4247780+u_time*1.3+layer*1.7)
                  +0.30*sin(t*21.9911486-u_time*2.1+layer)
                  +0.15*sin(t*40.8407045+u_time*3.3);
        float base=(0.19+layer*0.211)*(1.0+u_off[i]*0.42);
        float d=radius-base-base*(0.05+u_amp[i]*0.20)*wave;
        float line=exp(-d*d*2600.0/(1.0+layer*0.5));
        float halo=exp(-22.0*abs(d));
        float weave=sin(d*46.0+sin(t*12.5663706+u_time*0.4+layer)*1.2);
        float filament=exp(-60.0*weave*weave)*exp(-5.5*abs(d));
        float over=0.5+0.5*sin(t*25.1327412+d*30.0-u_time*0.4);
        float hue=u_hue+layer*0.19+t*0.14+d*0.9;
        float light=line*(0.90+u_pulse*0.30*u_accent)+filament*(0.34+0.30*over)+halo*0.10;
        colour+=weaveColour(hue)*light*centre;
        if(sparkleGain>0.0001 && line>0.002) {
            float sparkle=pow(max(0.0,sin(t*37.6991118+u_time*0.9+layer)),12.0);
            colour+=vec3(0.6,0.9,1.0)*sparkle*line*sparkleGain;
        }
    }
    for(int j=0;j<2;++j) {
        float side=float(j);
        float turn=(j==0)?u_star:-u_star*0.66;
        float t=abs(mod(angle+turn+wedge*0.5,wedge)-wedge*0.5)/(wedge*0.5);
        float size=((j==0)?0.51:0.72)*(1.0+u_off.x*0.25);
        float d=radius-size*(1.18-0.36*t);
        float star=exp(-d*d*1800.0)+0.10*exp(-18.0*abs(d));
        colour+=weaveColour(u_hue+0.25+side*0.30)*star*(0.34+u_bass*0.20+u_high*0.16)*centre;
    }
    // A dim woven web in the same sevenfold mirror fills the frame around
    // and between the rings.
    float tw=abs(mod(angle-u_star*0.5+wedge*0.5,wedge)-wedge*0.5)/(wedge*0.5);
    float web=sin(radius*13.0-u_time*0.5+sin(tw*9.4247780+u_time*0.2)*1.4)
             *cos(tw*9.4247780+radius*3.0);
    colour+=weaveColour(u_hue+0.55+radius*0.2)*exp(-80.0*web*web)
            *(0.16+u_pulse*0.10*u_accent)*smoothstep(0.10,0.50,radius);
    colour/=1.0+radius*radius*0.3;
    fragColor=vec4(1.0-exp(-colour*2.0),1.0);
}
"""


def _nova_rgb(x, y, uniforms):
    """Same analytic field as GLSL, evaluated on one bounded CPU row tile."""
    time = uniforms['u_time']
    radius = np.maximum(np.hypot(x, y), .0001)
    angle = np.arctan2(y, x+.000001)
    wedge = .8975979
    centre = smoothstep(.02, .10, radius)
    colour = np.empty(radius.shape+(3,), dtype=np.float32)
    colour[:] = (.008, .004, .020)
    gain = uniforms['u_high']*.30*uniforms['u_accent']
    for layer in range(4):
        t = np.abs((angle+uniforms['u_rot'][layer]+wedge*.5) % wedge-wedge*.5)/(wedge*.5)
        wave = (.55*np.sin(t*9.4247780+time*1.3+layer*1.7)
                + .30*np.sin(t*21.9911486-time*2.1+layer)
                + .15*np.sin(t*40.8407045+time*3.3))
        base = (.19+layer*.211)*(1.+uniforms['u_off'][layer]*.42)
        d = radius-base-base*(.05+uniforms['u_amp'][layer]*.20)*wave
        line = np.exp(-d*d*2600./(1.+layer*.5))
        halo = np.exp(-22.*np.abs(d))
        weave = np.sin(d*46.+np.sin(t*12.5663706+time*.4+layer)*1.2)
        filament = np.exp(-60.*weave*weave)*np.exp(-5.5*np.abs(d))
        over = .5+.5*np.sin(t*25.1327412+d*30.-time*.4)
        hue = uniforms['u_hue']+layer*.19+t*.14+d*.9
        light = line*(.90+uniforms['u_pulse']*.30*uniforms['u_accent'])+filament*(.34+.30*over)+halo*.10
        add_hue(colour, hue, light*centre)
        if gain > 1e-4:
            sparkle = np.maximum(0., np.sin(t*37.6991118+time*.9+layer))**12*line*gain
            for channel, tint in enumerate((.6, .9, 1.)):
                colour[..., channel] += sparkle*tint
    for side, (turn, size) in enumerate(((uniforms['u_star'], .51), (-uniforms['u_star']*.66, .72))):
        t = np.abs((angle+turn+wedge*.5) % wedge-wedge*.5)/(wedge*.5)
        d = radius-size*(1.+uniforms['u_off'][0]*.25)*(1.18-.36*t)
        star = np.exp(-d*d*1800.)+.10*np.exp(-18.*np.abs(d))
        star *= (.34+uniforms['u_bass']*.20+uniforms['u_high']*.16)*centre
        for channel, offset in enumerate((0., .3333, .6667)):
            colour[..., channel] += star*(.5+.5*math.cos(math.tau*(uniforms['u_hue']+.25+side*.30+offset)))
    tw = np.abs((angle-uniforms['u_star']*.5+wedge*.5) % wedge-wedge*.5)/(wedge*.5)
    web = np.sin(radius*13.-time*.5+np.sin(tw*9.4247780+time*.2)*1.4)*np.cos(tw*9.4247780+radius*3.)
    add_hue(colour, uniforms['u_hue']+.55+radius*.2,
            np.exp(-80.*web*web)*(.16+uniforms['u_pulse']*.10*uniforms['u_accent'])*smoothstep(.10, .50, radius))
    colour /= (1.+radius*radius*.3)[..., None]
    return tonemap(colour)


class NovaWeave(AnalyticField):
    FRAGMENT_SHADER = _FRAGMENT_SHADER
    # Four ring layers plus two stars: large screens shade 1280x720.
    LARGE_SCREEN_GL_PIXELS = 1280 * 720
    CPU_FIELD = staticmethod(_nova_rgb)
    # Spin per second of each ring; neighbours turn in opposite directions.
    SPIN = (.20, -.26, .32, -.38)

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._time = 0.
        self._hue = float(self.rng.random())
        self._rot = [i/4*math.pi for i in range(4)]
        self._off = [0.]*4
        self._off_velocity = [0.]*4
        self._amp = np.zeros(4)
        self._star = 0.
        self._beat_prev = 0.
        self._kick = [0.]*4      # beat rise still travelling outward

    def _advance(self, beat):
        motion, light = self._audio_response(beat)
        step = self._frame_step()
        dt = step/60.
        motion_scale, accent = self._profile_response()
        bass, mid, high = (float(min(v, 1.5)) for v in motion)
        pulse = float(light[0])
        self._time += dt*(1.+mid*.25)
        self._hue = (self._hue+dt*.022) % 1.
        # Each ring's waveform height follows its own band.
        bands = np.array([light[0], light[1], light[2], np.mean(light)], dtype=float)
        self._amp = self._smooth(self._amp, np.clip(bands, 0., 1.5), .12)
        rise = max(0., pulse-self._beat_prev)
        self._beat_prev = pulse
        for i in range(4):
            # The kick reaches the outer rings a moment later.
            delay = 1.-(1.-.5/(1.+i))**step
            self._kick[i] += (rise-self._kick[i])*delay if i else 0.
            kick = rise if i == 0 else self._kick[i]
            self._off_velocity[i] += kick*.20-self._off[i]*.16*step
            self._off_velocity[i] *= .78**step
            self._off[i] = max(-.4, min(.9, self._off[i]+self._off_velocity[i]*step))
            self._rot[i] = (self._rot[i]+self.SPIN[i]*dt*motion_scale*(1.+mid*.9+bass*.5)) % math.tau
        self._star = (self._star+dt*.16*motion_scale*(1.+mid*.6)) % (math.tau*50.)
        return dict(u_time=self._time, u_hue=self._hue, u_star=self._star,
                    u_bass=float(light[0]), u_high=float(light[2]), u_pulse=pulse,
                    u_accent=accent, u_rot=tuple(self._rot), u_off=tuple(self._off),
                    u_amp=tuple(float(v) for v in self._amp))

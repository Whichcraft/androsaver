"""Prism Tide — caustic light on a slow sea, split into its colours.

Built on the ChromaWeave field engine, without the angular fold. Three
domain-warped wave fields drift horizontally across the frame, one per
colour channel and each slightly offset, so the thin caustic seams separate
into red, green and blue lines wherever they cross (chromatic dispersion).
Wide, dim halos form the swell underneath.

  Bass   → deeper, slower swell with wider, brighter seams
  Mids   → the offset between the channels: the dispersion opens and closes
  Treble → white glints where the brightest seams of all channels meet
"""
import math

import numpy as np

from .field_engine import AnalyticField


_FRAGMENT_SHADER = """
#version 330 core
out vec4 fragColor;
uniform vec2 u_resolution;
uniform float u_time, u_drift, u_hue, u_split, u_swell, u_high, u_pulse, u_accent;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float depth=0.5-0.5*p.y;
    vec3 colour=vec3(0.004,0.012,0.030)+vec3(0.0,0.025,0.045)*depth;
    float sharp=110.0-u_swell*35.0;
    float warp=0.24+u_swell*0.14;
    float threads[3];
    for(int i=0;i<3;++i) {
        float offset=(float(i)-1.0)*u_split;
        vec2 z=vec2(p.x*2.4+u_drift, p.y*4.2);
        z+=warp*vec2(sin(z.y*2.1+u_time*0.31+offset), sin(z.x*1.7-u_time*0.23));
        float w=(sin(z.x*3.0+sin(z.y*2.3+u_time*0.40)*1.2+offset)
                +sin(z.x*1.3-z.y*2.7+u_time*0.27+offset*1.3)
                +sin(-z.x*2.2+z.y*1.9-u_time*0.35+offset*0.7))/3.0;
        float thread=exp(-sharp*w*w);
        float halo=exp(-6.0*abs(w));
        threads[i]=thread;
        vec3 unit=vec3(float(i==0),float(i==1),float(i==2));
        vec3 tint=mix(unit,weaveColour(u_hue+float(i)*0.3333),0.35);
        colour+=tint*(thread*(0.70+u_pulse*0.25*u_accent)+halo*(0.05+u_swell*0.05));
    }
    float glint=threads[0]*threads[1]*threads[2];
    colour+=vec3(0.9,0.95,1.0)*glint*glint*u_high*0.9*u_accent;
    colour*=1.0-0.25*p.x*p.x/(1.0+p.x*p.x);
    fragColor=vec4(1.0-exp(-colour*1.8),1.0);
}
"""


def _tide_rgb(x, y, uniforms):
    """Same analytic field as GLSL, evaluated on one bounded CPU row tile."""
    x, y = np.broadcast_arrays(x, y)
    time, swell = uniforms['u_time'], uniforms['u_swell']
    depth = .5-.5*y
    colour = np.empty(x.shape+(3,), dtype=np.float32)
    colour[..., 0] = .004
    colour[..., 1] = .012+.025*depth
    colour[..., 2] = .030+.045*depth
    sharp = 110.-swell*35.
    warp = .24+swell*.14
    product = None
    for channel in range(3):
        offset = (channel-1.)*uniforms['u_split']
        zx = x*2.4+uniforms['u_drift']
        zy = y*4.2
        zx, zy = (zx+warp*np.sin(zy*2.1+time*.31+offset),
                  zy+warp*np.sin(zx*1.7-time*.23))
        w = (np.sin(zx*3.+np.sin(zy*2.3+time*.40)*1.2+offset)
             + np.sin(zx*1.3-zy*2.7+time*.27+offset*1.3)
             + np.sin(-zx*2.2+zy*1.9-time*.35+offset*.7))/3.
        thread = np.exp(-sharp*w*w)
        halo = np.exp(-6.*np.abs(w))
        product = thread if product is None else product*thread
        light = thread*(.70+uniforms['u_pulse']*.25*uniforms['u_accent'])+halo*(.05+swell*.05)
        for target in range(3):
            unit = 1. if target == channel else 0.
            hue_part = .5+.5*math.cos(math.tau*(uniforms['u_hue']+channel*.3333+target*.3333))
            colour[..., target] += (unit*.65+hue_part*.35)*light
    gain = uniforms['u_high']*.9*uniforms['u_accent']
    if gain > 1e-4:
        glint = product*product*gain
        for target, tint in enumerate((.9, .95, 1.)):
            colour[..., target] += glint*tint
    colour *= (1.-.25*x*x/(1.+x*x))[..., None]
    return np.clip((1.-np.exp(-colour*1.8))*255., 0., 255.).astype(np.uint8)


class PrismTide(AnalyticField):
    FRAGMENT_SHADER = _FRAGMENT_SHADER
    CPU_FIELD = staticmethod(_tide_rgb)

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._time = 0.
        self._drift = 0.
        self._hue = float(self.rng.random())
        self._split = .08
        self._swell = 0.

    def _advance(self, beat):
        motion, light = self._audio_response(beat)
        dt = self._frame_step()/60.
        motion_scale, accent = self._profile_response()
        bass, mid = float(motion[0]), float(motion[1])
        follow = 1.-.96**(dt*60.)
        # Bass deepens the swell and slows it; mids open the dispersion.
        self._swell += (min(bass, 1.5)/1.5-self._swell)*follow
        self._split += (.08+min(mid, 1.5)*.30-self._split)*follow
        self._time += dt*(1.-self._swell*.3)
        self._drift = (self._drift+dt*.06*motion_scale) % (math.tau*20.)
        self._hue = (self._hue+dt*.012) % 1.
        return dict(u_time=self._time, u_drift=self._drift, u_hue=self._hue,
                    u_split=self._split, u_swell=self._swell, u_high=float(light[2]),
                    u_pulse=float(light[0]), u_accent=accent)

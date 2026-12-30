"""Moire Weave — two ring systems that interlace into moire fringes.

Built on the ChromaWeave field engine. Two poles orbit the centre and each
sends out fine rings. Where the two ring families cross they form a woven
lattice of circles, and their beat pattern appears as wide glowing fringes:
ellipses that travel outward and hyperbolas that swing as the poles move.

  Bass   → the poles move apart, which sweeps the fringes across the frame
  Beat   → the lattice flashes
  Mids   → ring travel speed
  Treble → bright knots where the threads of both systems cross
"""
import math

import numpy as np

from .field_engine import AnalyticField, add_hue, tonemap


_FRAGMENT_SHADER = """
#version 330 core
out vec4 fragColor;
uniform vec2 u_resolution;
uniform float u_time, u_travel, u_hue, u_orbit, u_sep, u_high, u_pulse, u_accent;

vec3 weaveColour(float hue) {
    return 0.5 + 0.5*cos(6.2831853*(hue + vec3(0.0,0.3333,0.6667)));
}
void main() {
    vec2 p = vec2(2.0*gl_FragCoord.x-u_resolution.x,
                  2.0*gl_FragCoord.y-u_resolution.y)/u_resolution.y;
    float screen=length(p);
    vec2 pole=u_sep*vec2(cos(u_orbit),sin(u_orbit));
    float r0=length(p-pole);
    float r1=length(p+pole);
    float density=24.0;
    // Each family's rings wobble a little, so the threads look hand-woven.
    float a0=atan(p.y-pole.y,p.x-pole.x+0.000001);
    float a1=atan(p.y+pole.y,p.x+pole.x+0.000001);
    float w0=sin(r0*density-u_travel+0.35*sin(a0*5.0+u_time*0.3));
    float w1=sin(r1*density-u_travel+0.35*sin(a1*7.0-u_time*0.25));
    float thread0=exp(-26.0*w0*w0);
    float thread1=exp(-26.0*w1*w1);
    float sum=r0+r1, difference=r0-r1;
    // Over/under: along the fringes one family passes above the other.
    float over=0.5+0.5*cos(difference*density*0.5);
    float fringe=0.5+0.5*cos(difference*density);
    float swell=0.5+0.5*cos(sum*density*0.5-u_travel);
    vec3 colour=vec3(0.006,0.004,0.024);
    float flash=0.58+u_pulse*0.30*u_accent;
    colour+=weaveColour(u_hue+difference*0.22+r0*0.10)*thread0*flash*(0.35+0.65*over);
    colour+=weaveColour(u_hue+0.42-difference*0.22+r1*0.10)*thread1*flash*(1.0-0.65*over);
    colour+=weaveColour(u_hue+0.70+sum*0.08)*fringe*swell*0.16;
    colour+=vec3(1.0,0.92,0.80)*thread0*thread1*(0.25+u_high*0.9*u_accent);
    colour*=smoothstep(0.0,0.10,r0)*smoothstep(0.0,0.10,r1);
    colour/=1.0+screen*screen*0.22;
    fragColor=vec4(1.0-exp(-colour*1.9),1.0);
}
"""


def _moire_rgb(x, y, uniforms):
    """Same analytic field as GLSL, evaluated on one bounded CPU row tile."""
    time, travel = uniforms['u_time'], uniforms['u_travel']
    x, y = np.broadcast_arrays(x, y)
    screen = np.hypot(x, y)
    pole_x = uniforms['u_sep']*math.cos(uniforms['u_orbit'])
    pole_y = uniforms['u_sep']*math.sin(uniforms['u_orbit'])
    r0, r1 = np.hypot(x-pole_x, y-pole_y), np.hypot(x+pole_x, y+pole_y)
    density = 24.
    a0 = np.arctan2(y-pole_y, x-pole_x+.000001)
    a1 = np.arctan2(y+pole_y, x+pole_x+.000001)
    w0 = np.sin(r0*density-travel+.35*np.sin(a0*5.+time*.3))
    w1 = np.sin(r1*density-travel+.35*np.sin(a1*7.-time*.25))
    thread0, thread1 = np.exp(-26.*w0*w0), np.exp(-26.*w1*w1)
    total, difference = r0+r1, r0-r1
    over = .5+.5*np.cos(difference*density*.5)
    fringe = .5+.5*np.cos(difference*density)
    swell = .5+.5*np.cos(total*density*.5-travel)
    colour = np.empty(screen.shape+(3,), dtype=np.float32)
    colour[:] = (.006, .004, .024)
    flash = .58+uniforms['u_pulse']*.30*uniforms['u_accent']
    add_hue(colour, uniforms['u_hue']+difference*.22+r0*.10, thread0*flash*(.35+.65*over))
    add_hue(colour, uniforms['u_hue']+.42-difference*.22+r1*.10, thread1*flash*(1.-.65*over))
    add_hue(colour, uniforms['u_hue']+.70+total*.08, fringe*swell*.16)
    knots = thread0*thread1*(.25+uniforms['u_high']*.9*uniforms['u_accent'])
    for channel, tint in enumerate((1., .92, .80)):
        colour[..., channel] += knots*tint
    hole = np.clip(r0/.10, 0., 1.)
    hole = hole*hole*(3.-2.*hole)
    other = np.clip(r1/.10, 0., 1.)
    hole = hole*other*other*(3.-2.*other)
    colour *= (hole/(1.+screen*screen*.22))[..., None]
    return tonemap(colour, 1.9)


class MoireWeave(AnalyticField):
    FRAGMENT_SHADER = _FRAGMENT_SHADER
    CPU_FIELD = staticmethod(_moire_rgb)
    # Two arctangents per pixel: at the full 1080p budget a TV box reached
    # under 12 FPS, so large screens shade 1280x720 like the other weaves.
    LARGE_SCREEN_GL_PIXELS = 1280 * 720

    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self._time = 0.
        self._travel = 0.
        self._hue = float(self.rng.random())
        self._orbit = float(self.rng.random())*math.tau
        self._sep = .30

    def _advance(self, beat):
        motion, light = self._audio_response(beat)
        step = self._frame_step()
        dt = step/60.
        motion_scale, accent = self._profile_response()
        bass, mid = float(min(motion[0], 1.5)), float(min(motion[1], 1.5))
        self._time += dt
        # Both ring families and the wide swell repeat every two turns.
        self._travel = (self._travel+dt*(1.3+mid*1.6)*motion_scale) % (math.tau*2.)
        self._orbit = (self._orbit+dt*.11*motion_scale) % math.tau
        self._hue = (self._hue+dt*.02) % 1.
        # The poles breathe slowly on their own and bass pushes them apart.
        rest = .30+.06*math.sin(self._time*.17)+bass*.16
        self._sep += (rest-self._sep)*(1.-.95**step)
        return dict(u_time=self._time, u_travel=self._travel, u_hue=self._hue,
                    u_orbit=self._orbit, u_sep=self._sep, u_high=float(light[2]),
                    u_pulse=float(light[0]), u_accent=accent)

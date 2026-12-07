"""Small helper for optional fullscreen field shaders."""
from __future__ import annotations

import numpy as np

try:
    import moderngl
except ImportError:  # pragma: no cover - depends on optional GL extra
    moderngl = None


VERTEX_SHADER = """
#version 330 core
in vec2 in_vert;
void main() { gl_Position = vec4(in_vert, 0.0, 1.0); }
"""

# Stretches a reduced field framebuffer over the screen. FBO textures keep
# GL's bottom-up row order, so unlike GLRenderer.blit_program the V
# coordinate is not flipped.
UPSCALE_VERTEX_SHADER = """
#version 330 core
in vec2 in_vert;
out vec2 v_uv;
void main() {
    v_uv = in_vert * 0.5 + 0.5;
    gl_Position = vec4(in_vert, 0.0, 1.0);
}
"""

UPSCALE_FRAGMENT_SHADER = """
#version 330 core
uniform sampler2D u_tex;
in vec2 v_uv;
out vec4 fragColor;
void main() { fragColor = texture(u_tex, v_uv); }
"""


def screen_scale(screen_size, quality=1., max_pixels=None):
    """Return the linear render scale for a screen-sized field draw.

    *quality* is the frame governor's scale (clamped to [0.5, 1]). An optional
    *max_pixels* budget additionally caps very large framebuffers, which is
    safe for smooth analytic fields that are upscaled with linear filtering.
    """
    scale = max(0.5, min(1., float(quality)))
    if max_pixels:
        area = max(1, int(screen_size[0])*int(screen_size[1]))
        scale = min(scale, (max_pixels/area) ** .5)
    return scale


class FullscreenField:
    def __init__(self, fragment_shader):
        self.fragment_shader = fragment_shader
        self._renderer = None
        self._program = self._vao = None
        self._upscale_program = self._upscale_vao = None
        self._fbos = {}

    @staticmethod
    def available(renderer):
        return renderer is not None and moderngl is not None

    def _ensure_program(self, renderer):
        if self._program is None or self._renderer is not renderer:
            self.release()
            self._renderer = renderer
            self._program, self._vao = renderer.program(VERTEX_SHADER, self.fragment_shader)

    def _offscreen(self, renderer, width, height):
        key = (width, height)
        fbo = self._fbos.get(key)
        current = getattr(renderer, "is_offscreen_current", lambda *_: True)
        if fbo is None or not current(fbo, width, height):
            self._fbos[key] = renderer.offscreen(width, height)
            fbo = self._fbos[key]
        return fbo

    def render_screen(self, renderer, uniforms, quality=1., max_pixels=None):
        """Draw the field to the screen, at reduced resolution when useful.

        Below full scale the shader fills a smaller offscreen framebuffer and
        that texture is stretched over the screen with linear filtering, so
        per-pixel shader cost falls with the square of the scale.
        """
        screen_w, screen_h = renderer.ctx.screen.size
        scale = screen_scale((screen_w, screen_h), quality, max_pixels)
        width, height = max(1, round(screen_w*scale)), max(1, round(screen_h*scale))
        if (width, height) == (screen_w, screen_h):
            self.render(renderer, uniforms)
            return
        fbo = self._offscreen(renderer, width, height)
        self.render(renderer, uniforms, fbo)
        if self._upscale_program is None:
            self._upscale_program, self._upscale_vao = renderer.program(
                UPSCALE_VERTEX_SHADER, UPSCALE_FRAGMENT_SHADER)
        texture = fbo.color_attachments[0]
        texture.filter = (moderngl.LINEAR, moderngl.LINEAR)
        texture.use(0)
        self._upscale_program["u_tex"].value = 0
        renderer.render(self._upscale_vao)

    def render(self, renderer, uniforms, fbo=None):
        self._ensure_program(renderer)
        # gl_FragCoord is measured in framebuffer pixels, not SDL logical pixels.
        uniforms = dict(uniforms)
        if "u_resolution" in uniforms:
            if fbo is not None:
                size = (fbo.width, fbo.height)
            else:
                size = renderer.ctx.screen.size
            uniforms["u_resolution"] = tuple(map(float, size))
        for name, value in uniforms.items():
            try:
                uniform = self._program[name]
            except KeyError:
                continue        # the compiler drops uniforms the shader does not use
            if isinstance(value, np.ndarray):
                uniform.write(value.astype("f4", copy=False).tobytes())
            else:
                uniform.value = value
        renderer.render(self._vao, fbo)

    def draw_frame(self, renderer, width, height, uniforms):
        fbo = self._offscreen(renderer, width, height)
        self.render(renderer, uniforms, fbo)
        return renderer.read_pixels(fbo)

    def release(self):
        self._fbos.clear()
        if self._upscale_vao is not None:
            self._upscale_vao.release()
            self._upscale_vao = None
        if self._upscale_program is not None:
            self._upscale_program.release()
            self._upscale_program = None
        if self._vao is not None:
            self._vao.release()
            self._vao = None
        if self._program is not None:
            self._program.release()
            self._program = None
        self._renderer = None

from .yantra      import Yantra
from .cube        import Cube
from .plasma_gl   import PlasmaGL as Plasma
from .tunnel      import Tunnel
from .lissajous   import Lissajous
from .corridor    import Corridor
from .nova        import Nova
from .bubbles     import Bubbles
from .triflux     import Attractor
from .branches    import Branches
from .branchesweave import BranchesWeave
from .butterflies        import Butterflies
from .flowfield          import FlowField
from .fireworks        import Fireworks
from .aurora             import Aurora
from .lattice            import Lattice
from .magnetar    import Magnetar
from .slimemold   import SlimeMold
from .mobius      import Mobius
from .chromatic   import Chromatic
from .persistence import Persistence
from .synapse     import Synapse
from .heartbeat   import Heartbeat
from .hyperbolic import Hyperbolic
from .liquidlight import LiquidLight
from .cymatica import Cymatica
from .phason import Phason
from .tesseract import Tesseract
from .ferrofluid import Ferrofluid
from .chromaweave import ChromaWeave
from .horizon import Horizon
from .caustics import Caustics
from .lanterns import Lanterns
from .mandalaloom import MandalaLoom
from .prismtide import PrismTide
from .spiralweave import SpiralWeave
from .novaweave import NovaWeave
from .hexloom import HexLoom
from .moireweave import MoireWeave
from .lotusbloom import LotusBloom
from .spectrum           import Bars
from .waterfall   import GlowSquares

MODES = [
    ("Yantra",      Yantra),      # 1
    ("Cube",        Cube),        # 2
    ("TriFlux",     Attractor),   # 3
    ("Lissajous",   Lissajous),   # 4
    ("Tunnel",      Tunnel),      # 5
    ("Corridor",    Corridor),    # 6
    ("Nova",        Nova),        # 7
    ("NovaWeave",   NovaWeave),   # 8
    ("SpiralWeave", SpiralWeave), # 9
    ("Bubbles",     Bubbles),     # ←/→ only
    ("Plasma",      Plasma),      # ←/→ only
    ("Branches",    Branches),    # ←/→ only
    ("BranchesWeave", BranchesWeave), # ←/→ only
    ("Butterflies", Butterflies), # ←/→ only
    ("FlowField",   FlowField),   # ←/→ only
    ("Fireworks",   Fireworks),   # ←/→ only
    ("Aurora",      Aurora),      # ←/→ only
    ("Lattice",     Lattice),     # ←/→ only
    ("Magnetar",    Magnetar),    # ←/→ only
    ("SlimeMold",   SlimeMold),   # ←/→ only
    ("Mobius",      Mobius),      # ←/→ only
    ("Chromatic",   Chromatic),   # ←/→ only
    ("Persistence", Persistence), # ←/→ only
    ("Synapse",     Synapse),     # ←/→ only
    ("Heartbeat",   Heartbeat),   # ←/→ only
    ("Hyperbolic",   Hyperbolic),     # ←/→ only
    ("LiquidLight",  LiquidLight),    # ←/→ only
    ("Cymatica",     Cymatica),       # ←/→ only
    ("Phason",       Phason),         # ←/→ only
    ("Tesseract",    Tesseract),      # ←/→ only
    ("Ferrofluid",   Ferrofluid),     # ←/→ only
    ("ChromaWeave",  ChromaWeave),    # ←/→ only
    ("Horizon",      Horizon),        # ←/→ only
    ("Caustics",     Caustics),       # ←/→ only
    ("Lanterns",     Lanterns),       # ←/→ only
    ("MandalaLoom",  MandalaLoom),    # ←/→ only
    ("PrismTide",    PrismTide),      # ←/→ only
    ("HexLoom",      HexLoom),        # ←/→ only
    ("MoireWeave",   MoireWeave),     # ←/→ only
    ("LotusBloom",   LotusBloom),     # ←/→ only
    # ── Spectrum and Waterfall must always be the final two entries ──
    ("Spectrum",    Bars),        # ←/→ only — always second-to-last
    ("Waterfall",   GlowSquares), # ←/→ only — always last
]


MODE_NAMES = [name for name, _ in MODES]
# Registry order up to 3.22.0, before settings stored mode names. Files saved
# without a name hold an index into this list.
_NAMELESS_ORDER = [
    "Yantra", "Cube", "TriFlux", "Lissajous", "Tunnel", "Corridor", "Nova",
    "Spiral", "Bubbles", "Plasma", "Branches", "Butterflies", "FlowField",
    "Fireworks", "Aurora", "Lattice", "Mycelium", "Magnetar", "SlimeMold",
    "Mobius", "Chromatic", "Persistence", "Synapse", "Heartbeat", "Hyperbolic",
    "LiquidLight", "Cymatica", "Phason", "Tesseract", "Ferrofluid",
    "ChromaWeave", "Spectrum", "Waterfall",
]
# Effects that were removed; saved selections of them fall back to mode 0.
_REMOVED = frozenset({"Mycelium"})
# Effects that were replaced; saved selections move to the replacement.
_REPLACED = {"Spiral": "SpiralWeave"}


def resolve_mode(index, name=None):
    """Registry index for a saved mode, preferring its saved name.

    Settings and presets store the mode name next to its index, so registry
    insertions no longer move the user to a different effect. Data saved
    without a name predates them and is mapped through the 3.22 order.
    Removed effects resolve to mode 0, replaced ones to their replacement.
    """
    if isinstance(name, str):
        name = _REPLACED.get(name, name)
        if name in MODE_NAMES:
            return MODE_NAMES.index(name)
        return 0 if name in _REMOVED else index
    if isinstance(index, int) and 0 <= index < len(_NAMELESS_ORDER):
        old = _NAMELESS_ORDER[index]
        old = _REPLACED.get(old, old)
        return MODE_NAMES.index(old) if old in MODE_NAMES else 0
    return index

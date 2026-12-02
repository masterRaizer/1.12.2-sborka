"""Config edits that only remove log errors/warnings (no gameplay change). Idempotent.

Usage: python -I logfix_cfg.py <config dir> [--server]
"""
import os, re, sys

d = sys.argv[1]
server = '--server' in sys.argv[2:]


def rd(p): return open(p, encoding='utf8', newline='').read()
def wr(p, s): open(p, 'w', encoding='utf8', newline='').write(s)


def flip(name, keys, pre='B:', old='true', new='false'):
    p = os.path.join(d, name)
    if not os.path.isfile(p): print(name, 'MISSING'); return
    s = rd(p); n = 0
    for k in keys:
        s, c = re.subn(r'(^\s*' + re.escape(pre + k) + r'=)' + old + r'\b', r'\g<1>' + new, s, flags=re.M); n += c
    wr(p, s); print(name, 'changed:', n)


# Village Names: update checker fails offline and prints a stack trace
flip(os.path.join('villagenames', 'general.cfg'), ['"Version Checker"'])
# LoliASM fixes that VanillaFix also does: VanillaFix's mixin wins, LoliASM's is skipped with a redirect-conflict
# warning, so turning LoliASM's copy off changes nothing in the game
flip('loliasm.cfg', ['fixMC129057', 'resolveMC2071', 'limitSkinDownloadingThreads'])
# VintageFix exit_freeze: same story (VanillaFix already does it, VintageFix's mixin is skipped)
flip('vintagefix.properties', ['mixin.bugfix.exit_freeze'], pre='')
if server:
    # LoliASM particle fix is client-only; on a dedicated server its 6 mixins fail with InvalidMixinException
    flip('loliasm.cfg', ['disableBrokenParticles'])

# Advanced Solar Panels: Molecular Transformer recipes into chrome, which no mod in the pack has ("Skipping line 27/28")
p = os.path.join(d, 'advanced_solar_panels_MTRecipes.cfg')
if os.path.isfile(p):
    s = rd(p)
    s, c = re.subn(r'^(OreDict:(dust|ingot)Titanium; OreDict:\2Chrome;)', r'#\1', s, flags=re.M)
    wr(p, s); print('ASP chrome recipes commented:', c)

# BuildCraft reads config/buildcraft/gui.json at start and warns when it is missing (it only writes it after
# a GUI setting is changed). An empty object is a valid "no saved GUI settings" file.
p = os.path.join(d, 'buildcraft', 'gui.json')
if os.path.isdir(os.path.dirname(p)) and not os.path.isfile(p):
    wr(p, '{}\n'); print('buildcraft gui.json created')

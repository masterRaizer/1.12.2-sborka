"""One owner per Tinkers material id (owner = who has it in old worlds). Usage: python -I tmat_cfg.py <config dir>"""
import re, sys, os
d = sys.argv[1]
MAT_OWNED = ['aluminum', 'nickel', 'tin', 'zinc', 'brass', 'diamond', 'gold']          # Materialis (no duplicate guard)
MOAR_OWNED = ['constantan', 'invar', 'iridium', 'platinum', 'mithril', 'blutonium', 'cyanite', 'enderium',
              'ludicrite', 'lumium', 'osmium', 'peridot', 'ruby', 'sapphire', 'signalum', 'yellorium', 'titanium']


def rd(p): return open(p, encoding='utf8', newline='').read()
def wr(p, s): open(p, 'w', encoding='utf8', newline='').write(s)


def edit(name, keys):
    p = os.path.join(d, name); s = rd(p); n = 0
    for k in keys:
        s, c = re.subn(r'(\n\s*B:' + re.escape(k) + r'=)true\b', r'\1false', s); n += c
    wr(p, s); print(name, 'set false:', n)


edit('TinkersArsenal.cfg', MAT_OWNED + MOAR_OWNED)
edit('moartinkers.cfg', ['"Allow %s Material"' % k.capitalize() for k in MAT_OWNED])
# Tinkers Reforged needs no edit: on a taken id it registers its own 'ref_<id>' material (ref_aluminum, ref_invar...),
# and old worlds have tools made of those, so turning them off would strip materials from existing tools.
p = os.path.join(d, 'materialis.cfg'); s = rd(p)
nl = chr(13) + chr(10) if chr(13) + chr(10) in s else chr(10)
s = re.sub(r'(S:materialBlacklist <)[^>]*>', lambda m: m.group(1) + nl + '     >', s)
wr(p, s); print('materialis blacklist cleared')

# --- log fixes (no gameplay change) ---
# UniDict 2.9.2 EnderIO integration fails with NoSuchMethodError on EnderIO 5.3 (Recipe.<init>), so it never worked: turn it off
p = os.path.join(d, 'unidict', 'IntegrationModule.cfg'); s = rd(p)
s, c = re.subn(r'(\n\s*B:EnderIo=)true\b', r'\1false', s); wr(p, s); print('unidict EnderIo off:', c)

# --- duplicate items (no item removed, recipes only) ---
# JAOPCA makes its own storage block for every TAIGA metal (TAIGA registers oredict after JAOPCA looks), and a few
# other resources exist in two mods. UniDict makes crafting give one item and hides the other in JEI; old items stay.
TAIGA = ['Abyssum', 'Adamant', 'Astrium', 'Aurorium', 'Basalt', 'Dilithium', 'Duranite', 'Dyonite', 'Eezo', 'Fractum',
         'Ignitz', 'Imperomite', 'Iox', 'Jauxum', 'Karmesine', 'Lumix', 'Meteorite', 'Nihilite', 'Niob', 'Nucleum',
         'Obsidiorite', 'Osram', 'Ovium', 'Palladium', 'Prometheum', 'Proxii', 'Seismum', 'Solarium', 'Terrax',
         'Tiberium', 'Triberium', 'Tritonite', 'Uru', 'Valyrium', 'Vibranium', 'Violium', 'Yrdeen']
CUSTOM = [m + ':block' for m in TAIGA] + ['Ardite:dust', 'Cobalt:ingot|dust', 'Lithium:dust',
                                          'Ruby:gem|block', 'Sapphire:gem|block', 'Peridot:gem|block']
OWNERS = ['taiga', 'tconstruct', 'enderio', 'biomesoplenty']   # appended after the existing owners; jaopca stays unlisted = last


def add_list(s, key, items):
    m = re.search(r'(\n([ \t]*)S:' + key + r' <)(.*?)(\r?\n[ \t]*>)', s, re.S)
    have = [x.strip() for x in m.group(3).splitlines() if x.strip()]
    new = [x for x in items if x not in have]
    ind = m.group(2) + '    '
    body = ''.join(nl + ind + x for x in have + new)
    return s[:m.start()] + m.group(1) + body + m.group(4) + s[m.end():], len(new)


p = os.path.join(d, 'unidict', 'UniDict.cfg'); s = rd(p)
nl = chr(13) + chr(10) if chr(13) + chr(10) in s else chr(10)
s, a = add_list(s, 'customUnifiedResources', CUSTOM)
s, b = add_list(s, 'ownerOfEveryThing', OWNERS)
# BoP has recipe-unlock advancements for its gem blocks: if UniDict drops those recipes as duplicates of ProjectRed's,
# the advancements fail to load (JsonSyntaxException in the log). Keep the BoP recipes; ProjectRed's get unified.
s, _ = add_list(s, 'recipeToIgnoreList', ['biomesoplenty:%s_block' % g for g in ('ruby', 'sapphire', 'peridot')])
wr(p, s); print('unidict custom +%d, owners +%d' % (a, b))

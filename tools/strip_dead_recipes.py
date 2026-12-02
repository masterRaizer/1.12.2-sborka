"""Remove recipe/advancement JSONs that can never load in this pack (they name items of mods that are not installed
or that this mod version no longer registers). Forge logs "Parsing error loading recipe" for each of them on every
start, client and server. Nothing that works is removed: every listed file fails today.

Usage: python -I strip_dead_recipes.py <mods dir> <out dir>
Writes patched copies of the listed jars into <out dir> (same file names) and prints their SHA-1.
"""
import hashlib, os, sys, zipfile

DEAD = {
    # Tinkers Reforged 1.5.6: alloys whose ingot/nugget items are gone from this version (no kovar/qivium/lavium/
    # ice/honey alloy items are registered). The qivium/lavium/kovar gear recipes load (gear items exist), keep them.
    'tinkers_reforged-1.5.6.jar': ['assets/tinkers_reforged/recipes/%s/%s.json' % (m, p)
                                   for m, ps in (('qivium', 'ingot nugget'), ('lavium', 'ingot nugget'),
                                                 ('kovar', 'ingot nugget'), ('ice_alloy', 'gear ingot nugget'),
                                                 ('honey_alloy', 'gear ingot nugget')) for p in ps.split()],
    # HammerX: hammers of Botania, Better With Mods and Embers, none of which is in the pack
    'hammerx_1.12_1.1.3.jar': ['assets/hammerx/recipes/%s.json' % r for r in
                               ('b_elementiumhammer', 'manasteelhammer', 'soulforgedsteelhammer', 'clockworkhammer')],
    # Iron Apples: broken JSON; the working copy is netherite_apple_recipe_future_mc.json
    'IronApples1.12.2-V1.01.jar': ['assets/ironapples/recipes/netherite_apple_recipe.json'],
    # Raids Backport: advancement needs crossbows:crossbow (mod not installed)
    'Raids-Backport-1.12.2-1.1.5b.jar': ['assets/raids/advancements/whos_the_pillager_now.json'],
}


def strip(src, dst, names):
    left = set(names)
    with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, 'w', zipfile.ZIP_DEFLATED) as zout:
        for info in zin.infolist():
            if info.filename in left:
                left.discard(info.filename); continue
            zout.writestr(info, zin.read(info.filename))
    return len(names) - len(left), sorted(left)


def main(mods, out):
    os.makedirs(out, exist_ok=True)
    for jar, names in DEAD.items():
        src = os.path.join(mods, jar)
        if not os.path.isfile(src): print('MISSING', jar); continue
        dst = os.path.join(out, jar)
        n, miss = strip(src, dst, names)
        sha = hashlib.sha1(open(dst, 'rb').read()).hexdigest()
        print('%s: removed %d/%d %s sha1 %s' % (jar, n, len(names), ('NOT FOUND ' + ' '.join(miss)) if miss else '', sha))


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])

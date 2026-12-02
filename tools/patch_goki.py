"""Patch GokiStats 1.2.10: StatFix (player data walker) printed the whole player NBT to stdout.

With a full recipe book the player NBT is ~1.3 MB, and the walker runs ~200 times on world join,
so the log grew to 150 MB and joining the world stalled. The method now just returns the tag
(System.out.println(tag) replaced with NOPs, same length, offsets unchanged).

Usage: python -I patch_goki.py <in.jar> <out.jar>
"""
import sys, zipfile

CLS = 'net/infstudio/goki/common/adapters/StatFix.class'
OLD = bytes.fromhex('b200162cb6001c2cb0')   # getstatic System.out; aload_2; invokevirtual println; aload_2; areturn
NEW = bytes(7) + bytes.fromhex('2cb0')       # nop x7; aload_2; areturn


def main(src, dst):
    with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, 'w', zipfile.ZIP_DEFLATED) as zo:
        done = False
        for info in zi.infolist():
            data = zi.read(info.filename)
            if info.filename == CLS:
                if data.count(OLD) != 1:
                    raise SystemExit('pattern not found once in ' + CLS)
                data = data.replace(OLD, NEW); done = True
            zo.writestr(info, data)
        if not done:
            raise SystemExit(CLS + ' not in jar')
    print('patched', dst)


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])

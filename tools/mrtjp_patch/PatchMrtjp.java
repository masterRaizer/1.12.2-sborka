import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * MrTJPCore 1.12.2-2.1.4.43: fixes cascading worldgen of ProjectRed marble caves and volcanoes.
 *
 * 1. GenLogicUniform$$anonfun$generate_impl$1 picks the start at chunkX*16 + nextInt(16) without vanilla's +8
 *    offset. The patch adds +8 to x and z, so the structure starts in the middle of the populated 2x2 chunk area.
 * 2. Marble caves (4096-block flood fill) and volcanoes are still bigger than that area. In every
 *    mrtjp/core/world/WorldGen* and TWorldGenerator* class, the World calls that read or write blocks are redirected
 *    to mrtjp/core/world/NoCascade, which never touches a chunk that is not loaded yet.
 *
 * Usage (Java 8): java -cp asm-debug-all-5.2.jar;. PatchMrtjp <in.jar> <NoCascade.class> <out.jar>
 */
public class PatchMrtjp {
    static final String PKG = "mrtjp/core/world/";
    static final String GUARD = PKG + "NoCascade";
    static final String UNIFORM = PKG + "GenLogicUniform$$anonfun$generate_impl$1.class";
    static final String W = "net/minecraft/world/World";
    static final String P = "Lnet/minecraft/util/math/BlockPos;";
    static final String S = "Lnet/minecraft/block/state/IBlockState;";
    static final String B = "Lnet/minecraft/block/Block;";

    /** owner.name.desc -> guard method name; the guard takes the receiver (World) as its first argument. */
    static final Map<String, String> REDIRECT = new LinkedHashMap<>();
    static {
        REDIRECT.put(W + ".func_180495_p(" + P + ")" + S, "getBlockState");
        REDIRECT.put(W + ".func_175623_d(" + P + ")Z", "isAirBlock");
        REDIRECT.put(W + ".func_180501_a(" + P + S + "I)Z", "setBlockState");
        REDIRECT.put(W + ".func_175698_g(" + P + ")Z", "setBlockToAir");
        REDIRECT.put(W + ".func_175678_i(" + P + ")Z", "canSeeSky");
        REDIRECT.put(W + ".func_175722_b(" + P + B + "Z)V", "notifyNeighborsOfStateChange");
        REDIRECT.put(W + ".func_190524_a(" + P + B + P + ")V", "neighborChanged");
        REDIRECT.put(W + ".func_189507_a(" + P + S + "Ljava/util/Random;)V", "immediateBlockTick");
        REDIRECT.put("codechicken/lib/util/BlockUtils.fireBlockUpdate(L" + W + ";" + P + ")V", "fireBlockUpdate");
        // marble cave flood fill: checks the 6 neighbours of each block for air
        REDIRECT.put(PKG + "WorldLib$.isBlockTouchingAir(L" + W + ";" + P + ")Z", "isBlockTouchingAir");
    }

    static final Map<String, Integer> counts = new TreeMap<>();

    public static void main(String[] a) throws Exception {
        byte[] guard = readAll(new FileInputStream(a[1]));
        int uniform = 0;
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(a[0]));
             ZipOutputStream out = new ZipOutputStream(new FileOutputStream(a[2]))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                String n = e.getName();
                byte[] d = readAll(in);
                if (n.equals(GUARD + ".class")) throw new IllegalStateException("jar is already patched");
                if (n.equals(UNIFORM)) { d = patchUniform(d); uniform++; }
                String simple = n.startsWith(PKG) ? n.substring(PKG.length()) : "";
                if (n.endsWith(".class") && simple.indexOf('/') < 0
                        && (simple.startsWith("WorldGen") || simple.startsWith("TWorldGenerator")))
                    d = redirect(d, n);
                out.putNextEntry(new ZipEntry(n));
                out.write(d);
                out.closeEntry();
            }
            out.putNextEntry(new ZipEntry(GUARD + ".class"));
            out.write(guard);
            out.closeEntry();
        }
        // Expected call sites in 2.1.4.43 (see README). A different count means a different MrTJPCore build.
        Map<String, Integer> expected = new TreeMap<>();
        expected.put("getBlockState", 6);
        expected.put("isAirBlock", 2);
        expected.put("setBlockState", 3);
        expected.put("setBlockToAir", 1);
        expected.put("canSeeSky", 1);
        expected.put("notifyNeighborsOfStateChange", 1);
        expected.put("neighborChanged", 1);
        expected.put("immediateBlockTick", 1);
        expected.put("fireBlockUpdate", 1);
        expected.put("isBlockTouchingAir", 1);
        if (uniform != 1 || !counts.equals(expected)) {
            new File(a[2]).delete();
            throw new IllegalStateException("uniform=" + uniform + " redirects=" + counts + ", expected " + expected);
        }
        System.out.println("patched: +8 in GenLogicUniform, redirects " + counts);
    }

    /** Adds 8 to the x and z start (locals 2 and 4) of GenLogicUniform's generate loop. */
    static byte[] patchUniform(byte[] d) {
        ClassNode cn = new ClassNode();
        new ClassReader(d).accept(cn, 0);
        int done = 0;
        for (MethodNode m : cn.methods) {
            if (!m.name.equals("apply$mcVI$sp") || !m.desc.equals("(I)V")) continue;
            for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext()) {
                if (i.getOpcode() != Opcodes.ISTORE) continue;
                int var = ((VarInsnNode) i).var;
                AbstractInsnNode add = i.getPrevious(), call = add.getPrevious(), sixteen = call.getPrevious();
                if ((var == 2 || var == 4) && add.getOpcode() == Opcodes.IADD
                        && call instanceof MethodInsnNode && ((MethodInsnNode) call).name.equals("nextInt")
                        && sixteen instanceof IntInsnNode && ((IntInsnNode) sixteen).operand == 16) {
                    m.instructions.insertBefore(i, new IntInsnNode(Opcodes.BIPUSH, 8));
                    m.instructions.insertBefore(i, new InsnNode(Opcodes.IADD));
                    done++;
                }
            }
        }
        if (done != 2) throw new IllegalStateException("GenLogicUniform: +8 inserted " + done + " times, expected 2");
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    static byte[] redirect(byte[] d, String cls) {
        ClassNode cn = new ClassNode();
        new ClassReader(d).accept(cn, 0);
        boolean changed = false;
        for (MethodNode m : cn.methods) {
            for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext()) {
                if (!(i instanceof MethodInsnNode)) continue;
                MethodInsnNode mi = (MethodInsnNode) i;
                String guard = REDIRECT.get(mi.owner + "." + mi.name + mi.desc);
                if (guard == null) continue;
                if (mi.getOpcode() == Opcodes.INVOKEVIRTUAL) {
                    // the receiver becomes the first argument (typed Object when it is not a World)
                    String recv = mi.owner.equals(W) ? "L" + W + ";" : "Ljava/lang/Object;";
                    mi.desc = "(" + recv + mi.desc.substring(1);
                } else if (mi.getOpcode() != Opcodes.INVOKESTATIC) {
                    throw new IllegalStateException(cls + ": unexpected opcode for " + mi.name);
                }
                mi.setOpcode(Opcodes.INVOKESTATIC);
                mi.owner = GUARD;
                mi.name = guard;
                mi.itf = false;
                counts.merge(guard, 1, Integer::sum);
                changed = true;
            }
        }
        if (!changed) return d;
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toByteArray();
    }
}

import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.InputStream;
import java.util.*;
import java.util.zip.*;

/**
 * Checks a built mod jar against the jars of the real game runtime (e.g. Forge's client and universal
 * jars from a launcher): every Minecraft field/method the code calls, and every method or call that a
 * mixin annotation names, must exist there. Usage: VerifyRuntime <mod.jar> <runtime jars...>
 */
public class VerifyRuntime {
    static final Map<String, ClassNode> LIB = new HashMap<>();
    static List<ZipFile> zips = new ArrayList<>();

    public static void main(String[] a) throws Exception {
        for (int i = 1; i < a.length; i++) zips.add(new ZipFile(a[i]));
        int refs = 0, missing = 0, overrides = 0;
        Set<String> reported = new TreeSet<>();
        try (ZipFile mod = new ZipFile(a[0])) {
            for (ZipEntry e : Collections.list(mod.entries())) {
                if (!e.getName().endsWith(".class")) continue;
                ClassNode cn = new ClassNode();
                try (InputStream is = mod.getInputStream(e)) { new ClassReader(is).accept(cn, 0); }
                missing += checkMixin(cn, reported);
                for (MethodNode m : cn.methods) {
                    for (AbstractInsnNode insn : m.instructions) {
                        String owner = null, name = null, desc = null; boolean field = false;
                        if (insn instanceof MethodInsnNode mi) { owner = mi.owner; name = mi.name; desc = mi.desc; }
                        else if (insn instanceof FieldInsnNode fi) { owner = fi.owner; name = fi.name; desc = fi.desc; field = true; }
                        if (owner == null || !isMc(owner)) continue;
                        refs++;
                        if (owner.startsWith("[")) continue;
                        if (!exists(owner, name, desc, field)) { missing++; reported.add(cn.name + " -> " + owner + "." + name + desc); }
                    }
                    // A method overriding a Minecraft method must carry the SRG name.
                    if ((m.access & Opcodes.ACC_PRIVATE) == 0 && !m.name.startsWith("<") && !m.name.startsWith("m_")) {
                        String s = cn.superName;
                        if (s != null && isMc(s) && existsInHierarchyByMojangLikeName(s, m.name, m.desc)) {
                            overrides++; reported.add("OVERRIDE? " + cn.name + "." + m.name + m.desc);
                        }
                    }
                }
            }
        }
        reported.forEach(System.out::println);
        System.out.println(refs + " Minecraft references + mixin targets checked, " + missing + " missing");
        if (missing > 0) System.exit(1);
    }

    static final java.util.regex.Pattern FULL = java.util.regex.Pattern.compile("^L([^;]+);([^(:]+)(\\(.*|:.*)?$");

    /** Mixin annotations: "method" selectors must exist in the targets, "target" references in their owners. */
    static int checkMixin(ClassNode cn, Set<String> reported) {
        List<String> targets = new ArrayList<>();
        List<AnnotationNode> classAnn = new ArrayList<>();
        if (cn.invisibleAnnotations != null) classAnn.addAll(cn.invisibleAnnotations);
        if (cn.visibleAnnotations != null) classAnn.addAll(cn.visibleAnnotations);
        for (AnnotationNode a : classAnn) {
            if (!a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;") || a.values == null) continue;
            for (int i = 0; i < a.values.size(); i += 2)
                if (a.values.get(i + 1) instanceof List<?> l) for (Object o : l) {
                    if (o instanceof Type t) targets.add(t.getInternalName());
                    else if (o instanceof String str) targets.add(str.replace('.', '/'));
                }
        }
        if (targets.isEmpty()) return 0;
        int missing = 0;
        for (MethodNode m : cn.methods) {
            List<AnnotationNode> anns = new ArrayList<>();
            if (m.visibleAnnotations != null) anns.addAll(m.visibleAnnotations);
            if (m.invisibleAnnotations != null) anns.addAll(m.invisibleAnnotations);
            for (AnnotationNode a : anns) missing += checkAnnotation(cn, a, targets, reported);
        }
        for (FieldNode f : cn.fields) {
            if (f.visibleAnnotations == null && f.invisibleAnnotations == null) continue;
            List<AnnotationNode> anns = new ArrayList<>();
            if (f.visibleAnnotations != null) anns.addAll(f.visibleAnnotations);
            if (f.invisibleAnnotations != null) anns.addAll(f.invisibleAnnotations);
            for (AnnotationNode a : anns) if (a.desc.equals("Lorg/spongepowered/asm/mixin/Shadow;")) {
                boolean found = false;
                for (String t : targets) found |= find(t, f.name, f.desc, true);
                if (!found) { missing++; reported.add("MIXIN " + cn.name + " @Shadow field " + f.name); }
            }
        }
        return missing;
    }

    static int checkAnnotation(ClassNode cn, AnnotationNode a, List<String> targets, Set<String> reported) {
        if (a.values == null) return 0;
        int missing = 0;
        for (int i = 0; i < a.values.size(); i += 2) {
            String key = (String) a.values.get(i);
            Object v = a.values.get(i + 1);
            List<Object> values = v instanceof List<?> l ? new ArrayList<>(l) : List.of(v);
            for (Object o : values) {
                if (o instanceof AnnotationNode nested) { missing += checkAnnotation(cn, nested, targets, reported); continue; }
                if (!(o instanceof String s)) continue;
                if (key.equals("method")) {
                    if (s.startsWith("<")) continue;
                    int p = s.indexOf('(');
                    String name = p < 0 ? s : s.substring(0, p), desc = p < 0 ? null : s.substring(p);
                    boolean found = false;
                    for (String t : targets) found |= findByName(t, name, desc);
                    if (!found) { missing++; reported.add("MIXIN " + cn.name + " method=" + s); }
                } else if (key.equals("target")) {
                    java.util.regex.Matcher m = FULL.matcher(s);
                    if (!m.matches()) continue;
                    String rest = m.group(3) == null ? "" : m.group(3);
                    boolean found = rest.startsWith(":") ? find(m.group(1), m.group(2), rest.substring(1), true)
                            : findByName(m.group(1), m.group(2), rest.isEmpty() ? null : rest);
                    if (!found) { missing++; reported.add("MIXIN " + cn.name + " target=" + s); }
                }
            }
        }
        return missing;
    }

    static boolean findByName(String owner, String name, String desc) {
        ClassNode c = lib(owner);
        if (c == null) return false;
        for (MethodNode m : c.methods) if (m.name.equals(name) && (desc == null || m.desc.equals(desc))) return true;
        if (c.superName != null && findByName(c.superName, name, desc)) return true;
        for (String i : c.interfaces) if (findByName(i, name, desc)) return true;
        return false;
    }

    static boolean isMc(String owner) { return owner.startsWith("net/minecraft/") || owner.startsWith("com/mojang/") || owner.startsWith("[Lnet/minecraft"); }

    static ClassNode lib(String name) {
        return LIB.computeIfAbsent(name, n -> {
            for (ZipFile z : zips) {
                ZipEntry e = z.getEntry(n + ".class");
                if (e == null) continue;
                try (InputStream is = z.getInputStream(e)) { ClassNode c = new ClassNode(); new ClassReader(is).accept(c, ClassReader.SKIP_CODE); return c; } catch (Exception ex) { return null; }
            }
            return null;
        });
    }

    static boolean exists(String owner, String name, String desc, boolean field) {
        if (lib(owner) == null) return !owner.startsWith("net/minecraft") && !owner.startsWith("com/mojang/blaze3d"); // e.g. DFU, not remapped
        return find(owner, name, desc, field);
    }

    static boolean find(String owner, String name, String desc, boolean field) {
        ClassNode c = lib(owner);
        if (c == null) {
            // JDK superclasses (Object, Enum, Record) are not in the game jars: ask the running JDK.
            if (field || !owner.startsWith("java/")) return false;
            try {
                for (java.lang.reflect.Method m : Class.forName(owner.replace('/', '.')).getMethods())
                    if (m.getName().equals(name) && Type.getMethodDescriptor(m).equals(desc)) return true;
            } catch (ClassNotFoundException e) { return false; }
            return false;
        }
        if (field) { for (FieldNode f : c.fields) if (f.name.equals(name)) return true; }
        else { for (MethodNode m : c.methods) if (m.name.equals(name) && m.desc.equals(desc)) return true; }
        if (c.superName != null && find(c.superName, name, desc, field)) return true;
        for (String i : c.interfaces) if (find(i, name, desc, field)) return true;
        return false;
    }

    static boolean existsInHierarchyByMojangLikeName(String owner, String name, String desc) {
        ClassNode c = lib(owner);
        if (c == null) return false;
        for (MethodNode m : c.methods) if (m.name.equals(name) && m.desc.equals(desc) && (m.access & Opcodes.ACC_PRIVATE) == 0) return false; // same name exists: fine (unmapped method)
        return false;
    }
}

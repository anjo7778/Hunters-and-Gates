package com.huntersandgates.society.compat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Two pinned compatibility decisions; native billing, extraction and legacy migration remain original. */
public final class NativeNpcMiningBytecode {
    public static final String TARGET = "com/nexshey/huntersociety/gate/GateOperationsManager";
    public static final String OPERATION = "com/nexshey/huntersociety/data/GateMiningOperation";
    public static final String DATA = "com/nexshey/huntersociety/data/HunterSocietySavedData";
    public static final String DESCRIPTOR = "(Lnet/minecraft/server/MinecraftServer;L" + OPERATION + ";J)V";
    public static final String ADMISSION = "com/huntersandgates/immersion/NativeNpcMiningAdmission";
    public static final String PERMISSION = "(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/MinecraftServer;L" + OPERATION + ";)Z";
    public static final String BILLING_DESCRIPTOR = "(Lnet/minecraft/world/entity/Entity;Z)L" + OPERATION + ";";
    public static final String BILLING_PERMISSION = "(Lnet/minecraft/world/entity/Entity;L" + DATA + ";L"
            + OPERATION + ";Lnet/solocraft/guild/GuildData;)Z";
    // Normalized original method, ignoring only source lines, frames and the name
    // assigned by MixinExtras to its unchanged wrapped body. Set from the pinned JAR.
    static final String PINNED_BODY = "c22d021446b22d8c56cf8a59d28f22a480f7709c403bef2d636ae17de49f1c56";
    static final String PINNED_BILLING_BODY = "8cae81c2d95e208249427d08fd60866765c9f4d8895cdc407d1d413f006fd496";
    public record Proof(String method, String beforeSha256, String afterSha256,
                        String originalCallsSha256, int patchedComparisons) {}
    public record BillingProof(String method, String beforeSha256, String afterSha256,
                               String originalCallsSha256, int guardedDefaults) {}
    private static volatile Proof installed;
    private static volatile BillingProof installedBilling;
    private NativeNpcMiningBytecode() {}
    public static Proof installed() { return installed; }
    public static BillingProof installedBilling() { return installedBilling; }

    static Proof patch(ClassNode target) {
        if (!TARGET.equals(target.name)) throw mismatch("Unexpected original target");
        var candidates = target.methods.stream().filter(method -> DESCRIPTOR.equals(method.desc)
                && (method.access & Opcodes.ACC_STATIC) != 0 && calls(method).stream()
                .anyMatch(call -> call.contains("GuildTreasuryManager.spend("))).toList();
        if (candidates.size() != 1) throw mismatch("Expected one original paid extraction body, found " + candidates.size());
        MethodNode method = candidates.getFirst();
        String before = fingerprint(method);
        if (!PINNED_BODY.equals(before)) throw mismatch("Original extraction body changed: " + before);
        List<String> originalCalls = calls(method);
        var matches = new ArrayList<JumpInsnNode>();
        for (AbstractInsnNode node : method.instructions) {
            if (!(node instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !call.owner.equals("net/minecraft/server/players/PlayerList") || !call.name.equals("getPlayer")
                    || !call.desc.equals("(Ljava/util/UUID;)Lnet/minecraft/server/level/ServerPlayer;")) continue;
            AbstractInsnNode stored = next(call), loaded = next(stored), branch = next(loaded);
            if (!(stored instanceof VarInsnNode store) || store.getOpcode() != Opcodes.ASTORE
                    || !(loaded instanceof VarInsnNode read) || read.getOpcode() != Opcodes.ALOAD || read.var != store.var
                    || !(branch instanceof JumpInsnNode jump) || jump.getOpcode() != Opcodes.IFNONNULL) continue;
            AbstractInsnNode op = next(jump), now = next(op), stamp = next(now), data = next(stamp), dirty = next(data), done = next(dirty);
            if (!variable(op, Opcodes.ALOAD, 1) || !variable(now, Opcodes.LLOAD, 2)
                    || !(stamp instanceof FieldInsnNode field) || field.getOpcode() != Opcodes.PUTFIELD
                    || !field.owner.equals(OPERATION) || !field.name.equals("lastMineTick") || !field.desc.equals("J")
                    || !(data instanceof VarInsnNode) || data.getOpcode() != Opcodes.ALOAD
                    || !(dirty instanceof MethodInsnNode write) || write.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !write.owner.equals(DATA) || !write.name.equals("setDirty") || !write.desc.equals("()V")
                    || done == null || done.getOpcode() != Opcodes.RETURN || next(jump.label) != next(done)) continue;
            matches.add(jump);
        }
        if (matches.size() != 1) throw mismatch("Expected exactly one pinned notifier comparison, found " + matches.size());
        JumpInsnNode branch = matches.getFirst();
        InsnList permission = new InsnList();
        permission.add(new VarInsnNode(Opcodes.ALOAD, 0));
        permission.add(new VarInsnNode(Opcodes.ALOAD, 1));
        permission.add(new MethodInsnNode(Opcodes.INVOKESTATIC, ADMISSION, "permitsNotifier", PERMISSION, false));
        method.instructions.insertBefore(branch, permission);
        branch.setOpcode(Opcodes.IFNE);
        method.maxStack = Math.addExact(method.maxStack, 2);
        var retained = calls(method).stream().filter(call -> !call.equals(Opcodes.INVOKESTATIC + ":" + ADMISSION + ".permitsNotifier" + PERMISSION)).toList();
        if (!retained.equals(originalCalls)) throw mismatch("Original native call inventory changed");
        return new Proof(method.name, before, fingerprint(method), digest(String.join("\n", originalCalls)), 1);
    }

    /** Guard only the default in the native existing-operation lookup, never legacy migration or a player assignment. */
    static BillingProof patchBilling(ClassNode target) {
        if (!TARGET.equals(target.name)) throw mismatch("Unexpected original billing target");
        var methods=target.methods.stream().filter(method -> method.name.equals("persistentOperation")
                && BILLING_DESCRIPTOR.equals(method.desc) && (method.access & Opcodes.ACC_STATIC)!=0).toList();
        if (methods.size()!=1) throw mismatch("Expected one native persistent operation lookup, found "+methods.size());
        MethodNode method=methods.getFirst(); String before=fingerprint(method);
        if (!PINNED_BILLING_BODY.equals(before)) throw mismatch("Original billing lookup changed: "+before);
        List<String> originalCalls=billingCalls(method);
        var writes=new ArrayList<FieldInsnNode>();
        for (AbstractInsnNode node:method.instructions) if (node instanceof FieldInsnNode field
                && field.getOpcode()==Opcodes.PUTFIELD && field.owner.equals(OPERATION)
                && field.name.equals("billingPlayerId") && field.desc.equals("Ljava/util/UUID;")) writes.add(field);
        if (writes.size()!=1) throw mismatch("Expected one native owner-default billing write, found "+writes.size());
        FieldInsnNode write=writes.getFirst();
        AbstractInsnNode owner=previous(write), guild=previous(owner), op=previous(guild), branch=previous(op),
                checkedGuild=previous(branch);
        if (!(owner instanceof FieldInsnNode field) || field.getOpcode()!=Opcodes.GETFIELD
                || !field.owner.equals("net/solocraft/guild/GuildData") || !field.name.equals("ownerUUID")
                || !field.desc.equals("Ljava/util/UUID;") || !variable(guild,Opcodes.ALOAD,6)
                || !variable(op,Opcodes.ALOAD,5) || !(branch instanceof JumpInsnNode jump)
                || jump.getOpcode()!=Opcodes.IFNULL || !variable(checkedGuild,Opcodes.ALOAD,6)
                || next(jump.label)!=next(write)) throw mismatch("Native owner-default write no longer has its reviewed operands");
        // The original stack is empty here. Skip the single write; do not assign
        // a biller and then clear it, and retain its original operands otherwise.
        var permission=new InsnList();
        permission.add(new VarInsnNode(Opcodes.ALOAD,0));
        permission.add(new VarInsnNode(Opcodes.ALOAD,4));
        permission.add(new VarInsnNode(Opcodes.ALOAD,5));
        permission.add(new VarInsnNode(Opcodes.ALOAD,6));
        permission.add(new MethodInsnNode(Opcodes.INVOKESTATIC,ADMISSION,"preserveNpcBilling",BILLING_PERMISSION,false));
        permission.add(new JumpInsnNode(Opcodes.IFNE,((JumpInsnNode)branch).label));
        method.instructions.insertBefore(op,permission);
        method.maxStack=Math.max(method.maxStack,4);
        var retained=billingCalls(method).stream().filter(call -> !call.equals(Opcodes.INVOKESTATIC+":"+ADMISSION
                +".preserveNpcBilling"+BILLING_PERMISSION)).toList();
        if (!retained.equals(originalCalls)) throw mismatch("Original billing lookup call or bootstrap inventory changed");
        return new BillingProof(method.name,before,fingerprint(method),digest(String.join("\n",originalCalls)),1);
    }

    public static void install(ClassNode target) {
        if (installed != null || installedBilling != null) throw mismatch("Original mining compatibility seam installed twice");
        Proof proof = patch(target);
        BillingProof billing=patchBilling(target);
        installed = proof;
        installedBilling=billing;
        System.getLogger(NativeNpcMiningBytecode.class.getName()).log(System.Logger.Level.INFO,
                "HG_NATIVE_NPC_MINING_NOTIFIER method={0} before={1} after={2} nativeCalls={3} patched=1",
                proof.method(), proof.beforeSha256(), proof.afterSha256(), proof.originalCallsSha256());
        System.getLogger(NativeNpcMiningBytecode.class.getName()).log(System.Logger.Level.INFO,
                "HG_NATIVE_NPC_MINING_BILLING method={0} before={1} after={2} nativeCalls={3} guarded=1",
                billing.method(),billing.beforeSha256(),billing.afterSha256(),billing.originalCallsSha256());
    }

    static List<String> calls(MethodNode method) {
        var result = new ArrayList<String>();
        for (AbstractInsnNode node : method.instructions) if (node instanceof MethodInsnNode call)
            result.add(call.getOpcode() + ":" + call.owner + "." + call.name + call.desc);
        return List.copyOf(result);
    }
    static List<String> billingCalls(MethodNode method) {
        var result=new ArrayList<String>();
        for (AbstractInsnNode node:method.instructions) {
            if (node instanceof MethodInsnNode call) result.add(call.getOpcode()+":"+call.owner+"."+call.name+call.desc);
            else if (node instanceof InvokeDynamicInsnNode call) result.add(dynamic(call));
        }
        return List.copyOf(result);
    }
    /** Exact instructions and branch destinations; debugging metadata is not executable authority. */
    static String fingerprint(MethodNode method) {
        var positions = new IdentityHashMap<AbstractInsnNode, Integer>();
        int index = 0;
        for (AbstractInsnNode node : method.instructions) { positions.put(node, index); if (node.getOpcode() >= 0) index++; }
        var text = new StringBuilder(method.desc).append('\n');
        for (AbstractInsnNode node : method.instructions) {
            if (node.getOpcode() < 0) continue;
            text.append(node.getOpcode());
            if (node instanceof VarInsnNode item) text.append(':').append(item.var);
            else if (node instanceof MethodInsnNode item) text.append(':').append(item.owner).append('.').append(item.name).append(item.desc).append(':').append(item.itf);
            else if (node instanceof FieldInsnNode item) text.append(':').append(item.owner).append('.').append(item.name).append(':').append(item.desc);
            else if (node instanceof JumpInsnNode item) text.append(':').append(positions.get(item.label));
            else if (node instanceof IntInsnNode item) text.append(':').append(item.operand);
            else if (node instanceof LdcInsnNode item) text.append(':').append(item.cst.getClass().getName()).append(':').append(item.cst);
            else if (node instanceof TypeInsnNode item) text.append(':').append(item.desc);
            else if (node instanceof IincInsnNode item) text.append(':').append(item.var).append(':').append(item.incr);
            else if (node instanceof InvokeDynamicInsnNode item) text.append(':').append(dynamic(item));
            else if (node.getType() != AbstractInsnNode.INSN) throw mismatch("Unsupported original instruction in pinned body");
            text.append('\n');
        }
        for (var handler : method.tryCatchBlocks) text.append("catch:").append(positions.get(handler.start)).append(':')
                .append(positions.get(handler.end)).append(':').append(positions.get(handler.handler)).append(':').append(handler.type).append('\n');
        return digest(text.toString());
    }
    private static String dynamic(InvokeDynamicInsnNode item) {
        var text=new StringBuilder().append(item.getOpcode()).append(':').append(item.name).append(item.desc)
                .append(':').append(constant(item.bsm));
        for (Object argument:item.bsmArgs) text.append(':').append(constant(argument));
        return text.toString();
    }
    private static String constant(Object item) {
        String value;
        if (item instanceof Handle handle) value=handle.getTag()+":"+handle.getOwner()+"."+handle.getName()
                +handle.getDesc()+":"+handle.isInterface();
        else if (item instanceof Type type) value=type.getDescriptor();
        else if (item instanceof String || item instanceof Number) value=item.toString();
        else throw mismatch("Unsupported native bootstrap argument");
        return item.getClass().getName()+":"+value.length()+":"+value;
    }
    private static boolean variable(AbstractInsnNode node, int opcode, int index) {
        return node instanceof VarInsnNode item && item.getOpcode() == opcode && item.var == index;
    }
    private static AbstractInsnNode next(AbstractInsnNode node) {
        if (node == null) return null;
        do { node = node.getNext(); } while (node != null && node.getOpcode() < 0);
        return node;
    }
    private static AbstractInsnNode previous(AbstractInsnNode node) {
        if (node==null) return null;
        do { node=node.getPrevious(); } while (node!=null && node.getOpcode()<0);
        return node;
    }
    private static String digest(String text) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    private static IllegalStateException mismatch(String reason) {
        return new IllegalStateException("Pinned native NPC mining compatibility mismatch: " + reason);
    }
}

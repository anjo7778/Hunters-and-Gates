package com.huntersandgates.society.mixin;

import com.huntersandgates.society.compat.NativeNpcMiningBytecode;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * One checked compatibility seam in the pinned native mixin's merged handler.
 * Cancelling arbitrary setTarget(null) calls would also cancel legitimate
 * retreats and withdrawals, so only the original identity peer veto is changed.
 */
public final class FactionNativeCompatibilityPlugin implements IMixinConfigPlugin {
    private static final String MARKER = "com.huntersandgates.society.mixin.FactionHunterIdentityMixin";
    private static final String NATIVE_OWNER = "com.nexshey.huntersociety.mixin.HunterEntityMixin";
    private static final String NATIVE_HANDLER = "hunterSociety$restorePersistentIdentity";
    private static final String HANDLER_DESCRIPTOR = "(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V";
    private static final String PRESENCE = "com/nexshey/huntersociety/presence/HunterPresenceManager";
    private static final String IDENTITY_DESCRIPTOR = "(Lnet/minecraft/world/entity/Entity;)Z";

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if ("com.huntersandgates.society.mixin.NativeNpcMiningCompatibilityMixin".equals(mixinClassName)) {
            if (!"com.nexshey.huntersociety.gate.GateOperationsManager".equals(targetClassName))
                throw new IllegalStateException("Unexpected NPC mining compatibility target " + targetClassName);
            NativeNpcMiningBytecode.install(targetClass); return;
        }
        if (!MARKER.equals(mixinClassName)) return;
        if (!"net.solocraft.entity.HunterEntity".equals(targetClassName)
                || !"net/solocraft/entity/HunterEntity".equals(targetClass.name))
            throw mismatch("Unexpected native Hunter target " + targetClassName);
        List<MethodNode> handlers = targetClass.methods.stream()
                .filter(method -> method.name.endsWith(NATIVE_HANDLER)
                        && HANDLER_DESCRIPTOR.equals(method.desc)
                        && (method.access & Opcodes.ACC_STATIC) == 0
                        && mergedByNativeOwner(method)).toList();
        if (handlers.size() != 1) throw mismatch("Expected one pinned native identity handler, found " + handlers.size());
        MethodNode handler = handlers.getFirst();
        var checks = new ArrayList<MethodInsnNode>();
        for (AbstractInsnNode instruction : handler.instructions)
            if (instruction instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESTATIC
                    && PRESENCE.equals(call.owner) && "isSocietyCombatant".equals(call.name)
                    && IDENTITY_DESCRIPTOR.equals(call.desc)) checks.add(call);
        if (checks.size() != 2) throw mismatch("Expected exactly two native identity checks, found " + checks.size());
        MethodInsnNode peer = checks.get(1);
        AbstractInsnNode previous = peer.getPrevious();
        while (previous != null && previous.getOpcode() < 0) previous = previous.getPrevious();
        if (!(previous instanceof MethodInsnNode read) || read.getOpcode() != Opcodes.INVOKEVIRTUAL
                || !"net/solocraft/entity/HunterEntity".equals(read.owner) || !"getTarget".equals(read.name)
                || !"()Lnet/minecraft/world/entity/LivingEntity;".equals(read.desc))
            throw mismatch("The second native identity check no longer reads the Hunter's current target");
        // The target is already on the stack. Supply the actual executing Hunter
        // without changing any other call, branch, field or target assignment.
        handler.instructions.insertBefore(peer, new VarInsnNode(Opcodes.ALOAD, 0));
        peer.owner = "com/huntersandgates/evolution/faction/NativeFactionConflicts";
        peer.name = "nativeIdentityRejectsPeer";
        peer.desc = "(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/entity/HunterEntity;)Z";
        handler.maxStack = Math.addExact(handler.maxStack, 1);
        System.getLogger(FactionNativeCompatibilityPlugin.class.getName()).log(System.Logger.Level.INFO,
                "HG_NATIVE_FACTION_IDENTITY_PEER_VETO verifiedOwner={0} verifiedChecks=2 patchedChecks=1", NATIVE_OWNER);
    }

    private static boolean mergedByNativeOwner(MethodNode method) {
        return mergedByNativeOwner(method.visibleAnnotations) || mergedByNativeOwner(method.invisibleAnnotations);
    }
    private static boolean mergedByNativeOwner(List<AnnotationNode> annotations) {
        if (annotations == null) return false;
        for (AnnotationNode annotation : annotations) {
            if (!"Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;".equals(annotation.desc)
                    || annotation.values == null) continue;
            for (int index = 0; index + 1 < annotation.values.size(); index += 2)
                if ("mixin".equals(annotation.values.get(index)) && NATIVE_OWNER.equals(annotation.values.get(index + 1))) return true;
        }
        return false;
    }
    private static IllegalStateException mismatch(String reason) {
        return new IllegalStateException("Pinned native faction identity compatibility mismatch: " + reason);
    }
}

package com.huntersandgates.society.mixin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Check the compatibility seam against the actual pinned dependency bytecode. */
final class FactionNativeCompatibilityPluginTest {
    private static final String OWNER = "com.nexshey.huntersociety.mixin.HunterEntityMixin";
    private static final String MARKER = "com.huntersandgates.society.mixin.FactionHunterIdentityMixin";
    private static final String PRESENCE = "com/nexshey/huntersociety/presence/HunterPresenceManager";

    @Test void patchesOnlyThePeerCheckInTheActualPinnedHandler() throws Exception {
        ClassNode target = pinnedHandler(); MethodNode handler = target.methods.getFirst();
        int originalInstructions = handler.instructions.size();
        long targetWrites = calls(handler, "net/solocraft/entity/HunterEntity", "setTarget").size();
        apply(target);
        assertEquals(originalInstructions + 1, handler.instructions.size());
        assertEquals(1, calls(handler, PRESENCE, "isSocietyCombatant").size(), "The actor identity check remains original");
        assertEquals(1, calls(handler, "com/huntersandgates/evolution/faction/NativeFactionConflicts", "nativeIdentityRejectsPeer").size());
        assertEquals(targetWrites, calls(handler, "net/solocraft/entity/HunterEntity", "setTarget").size(), "Native target withdrawals are not removed");
    }

    @Test void changedNativeOwnerOrHandlerSignatureFailsClosed() throws Exception {
        ClassNode target = pinnedHandler();
        target.methods.getFirst().visibleAnnotations.getLast().values.set(1, "untrusted.OtherMixin");
        assertThrows(IllegalStateException.class, () -> apply(target));
        ClassNode wrongSignature = pinnedHandler(); wrongSignature.methods.getFirst().desc = "()V";
        assertThrows(IllegalStateException.class, () -> apply(wrongSignature));
    }

    @Test void changedPeerReadOrExtraIdentityCallFailsClosed() throws Exception {
        ClassNode target = pinnedHandler();
        calls(target.methods.getFirst(), "net/solocraft/entity/HunterEntity", "getTarget").getLast().name = "getLastHurtByMob";
        assertThrows(IllegalStateException.class, () -> apply(target));
        ClassNode extraCheck = pinnedHandler(); MethodNode handler = extraCheck.methods.getFirst();
        handler.instructions.add(new InsnNode(Opcodes.ACONST_NULL));
        handler.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PRESENCE, "isSocietyCombatant", "(Lnet/minecraft/world/entity/Entity;)Z", false));
        assertThrows(IllegalStateException.class, () -> apply(extraCheck));
    }

    private static ClassNode pinnedHandler() throws Exception {
        ClassNode nativeMixin = new ClassNode();
        try (ZipFile jar = new ZipFile(Path.of(".runtime-libs", "SLHS-1.0.11.jar").toFile())) {
            var entry = jar.getEntry(OWNER.replace('.', '/') + ".class");
            assertNotNull(entry, "The pinned native identity owner exists");
            try (var stream = jar.getInputStream(entry)) { new ClassReader(stream).accept(nativeMixin, 0); }
        }
        MethodNode handler = nativeMixin.methods.stream()
                .filter(method -> method.name.equals("hunterSociety$restorePersistentIdentity")).findFirst().orElseThrow();
        var merged = new AnnotationNode("Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;");
        merged.values = new ArrayList<>(List.of("mixin", OWNER));
        if (handler.visibleAnnotations == null) handler.visibleAnnotations = new ArrayList<>();
        handler.visibleAnnotations.add(merged);
        // Mixin supplies this provenance while merging the real native handler.
        handler.name = "handler$fixture$" + handler.name;
        ClassNode target = new ClassNode(); target.name = "net/solocraft/entity/HunterEntity";
        target.methods.add(handler); return target;
    }
    private static List<MethodInsnNode> calls(MethodNode method, String owner, String name) {
        var found = new ArrayList<MethodInsnNode>();
        for (var instruction : method.instructions)
            if (instruction instanceof MethodInsnNode call && owner.equals(call.owner) && name.equals(call.name)) found.add(call);
        return found;
    }
    private static void apply(ClassNode target) {
        new FactionNativeCompatibilityPlugin().postApply("net.solocraft.entity.HunterEntity", target, MARKER, null);
    }
}

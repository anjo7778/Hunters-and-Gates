package com.huntersandgates.society.compat;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class NativeNpcMiningBytecodeTest {
    @Test void exactlyOneExistingOperationDefaultIsGuardedAndLegacyAndPlayerAssignmentsStayOriginal() throws Exception {
        var target=pinned();var lookup=billing(target);int count=lookup.instructions.size();
        var nativeCalls=NativeNpcMiningBytecode.billingCalls(lookup);
        String legacy=NativeNpcMiningBytecode.fingerprint(named(target,"migrateLegacyMiningOperation"));
        String player=NativeNpcMiningBytecode.fingerprint(named(target,"toggleMining"));
        String extraction=NativeNpcMiningBytecode.fingerprint(body(target));
        var proof=NativeNpcMiningBytecode.patchBilling(target);
        System.out.println("HG_PINNED_MINING_BILLING before="+proof.beforeSha256()+" after="+proof.afterSha256()
                +" nativeCalls="+proof.originalCallsSha256());
        assertEquals(NativeNpcMiningBytecode.PINNED_BILLING_BODY,proof.beforeSha256());
        assertNotEquals(proof.beforeSha256(),proof.afterSha256());assertEquals(1,proof.guardedDefaults());
        assertEquals(count+6,lookup.instructions.size());
        assertEquals(nativeCalls,NativeNpcMiningBytecode.billingCalls(lookup).stream()
                .filter(call->!call.contains(NativeNpcMiningBytecode.ADMISSION+".preserveNpcBilling")).toList());
        assertEquals(1,billingWrites(lookup));
        assertEquals(legacy,NativeNpcMiningBytecode.fingerprint(named(target,"migrateLegacyMiningOperation")));
        assertEquals(player,NativeNpcMiningBytecode.fingerprint(named(target,"toggleMining")));
        assertEquals(extraction,NativeNpcMiningBytecode.fingerprint(body(target)));
    }
    @Test void absentDuplicateAndRepeatedBillingDefaultsFailClosed() throws Exception {
        var absent=pinned();absent.methods.remove(billing(absent));
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patchBilling(absent));
        var duplicate=pinned();duplicate.methods.add(billing(pinned()));
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patchBilling(duplicate));
        var repeated=pinned();NativeNpcMiningBytecode.patchBilling(repeated);
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patchBilling(repeated));
    }
    @Test void alteredDefaultOwnerWriteAndNativeStringBootstrapFailClosed() throws Exception {
        var changed=pinned();
        for(var node:billing(changed).instructions)if(node instanceof FieldInsnNode field&&field.getOpcode()==Opcodes.PUTFIELD
                &&field.name.equals("billingPlayerId")){field.name="unreviewedBilling";break;}
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patchBilling(changed));
        var owner=pinned();
        for(var node:billing(owner).instructions)if(node instanceof FieldInsnNode field&&field.name.equals("ownerUUID")){field.name="otherOwner";break;}
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patchBilling(owner));
        var bootstrap=pinned();boolean altered=false;
        for(var node:billing(bootstrap).instructions)if(node instanceof InvokeDynamicInsnNode dynamic){dynamic.bsmArgs[0]="changed native label";altered=true;break;}
        assertTrue(altered,"The full pinned method includes its actual string bootstrap");
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patchBilling(bootstrap));
    }
    @Test void bothSeamsComposeWithoutChangingEitherOriginalOwnerBoundary() throws Exception {
        var target=pinned();var notifier=NativeNpcMiningBytecode.patch(target);var billing=NativeNpcMiningBytecode.patchBilling(target);
        assertEquals("c22d021446b22d8c56cf8a59d28f22a480f7709c403bef2d636ae17de49f1c56",notifier.beforeSha256());
        assertEquals("f61c655fc1889005ac0fb15bce1dc8dbe6126a376ca56e30447f0f2867143e3e",notifier.afterSha256());
        assertEquals("86e9965f6f5fb09947c2293d488bd9ed92de13585f9f8061ce18fab3ac3178ad",notifier.originalCallsSha256());
        assertEquals(NativeNpcMiningBytecode.PINNED_BILLING_BODY,billing.beforeSha256());
        assertEquals(1,billingWrites(named(target,"migrateLegacyMiningOperation")));
        assertEquals(1,billingWrites(named(target,"toggleMining")));
    }
    @Test void exactlyOnePinnedComparisonChangesAndEveryOriginalCallRemains() throws Exception {
        ClassNode target=pinned(); MethodNode original=body(target); var calls=NativeNpcMiningBytecode.calls(original);
        int count=original.instructions.size(); String before=NativeNpcMiningBytecode.fingerprint(original);
        System.out.println("HG_PINNED_MINING_BODY_SHA256="+before);
        var proof=NativeNpcMiningBytecode.patch(target);
        assertEquals(before,proof.beforeSha256()); assertNotEquals(before,proof.afterSha256()); assertEquals(1,proof.patchedComparisons());
        assertEquals(count+3,original.instructions.size());
        var after=NativeNpcMiningBytecode.calls(original);
        assertEquals(calls,after.stream().filter(call->!call.contains(NativeNpcMiningBytecode.ADMISSION+".permitsNotifier")).toList());
        for(String owner:List.of("GuildTreasuryManager.spend","depositMinedCrystals","creditMiningCrew","maybeMiningAccident","finishMiningSession","releaseMiningCrew"))
            assertTrue(after.stream().anyMatch(call->call.contains(owner)),owner+" remains native");
    }
    @Test void wrappedOriginalBodyStillMatchesButASecondBodyOrSecondPatchFailsClosed() throws Exception {
        var target=pinned();body(target).name="wrapMethod$fixture$advanceMiningOperation";NativeNpcMiningBytecode.patch(target);
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patch(target));
        var duplicate=pinned();duplicate.methods.add(body(pinned()));assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patch(duplicate));
    }
    @Test void changedNullGuardMissingPaymentAndChangedNativeCadenceFailClosed() throws Exception {
        var guard=pinned();
        for(var insn:body(guard).instructions) if(insn instanceof JumpInsnNode jump && jump.getOpcode()==Opcodes.IFNONNULL){jump.setOpcode(Opcodes.IFNULL);break;}
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patch(guard));
        var payment=pinned();
        for(var insn:body(payment).instructions) if(insn instanceof MethodInsnNode call && call.owner.endsWith("GuildTreasuryManager")&&call.name.equals("spend")){call.name="unreviewedSpend";break;}
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patch(payment));
        var cadence=pinned();
        for(var insn:body(cadence).instructions) if(insn instanceof org.objectweb.asm.tree.LdcInsnNode number && Long.valueOf(6000).equals(number.cst)){number.cst=3000L;break;}
        assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patch(cadence));
    }
    @Test void alteredTargetOrAdditionalExecutableInstructionsCannotPassAsPinnedSource() throws Exception {
        var target=pinned();target.name="other/Owner";assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patch(target));
        var altered=pinned();body(altered).instructions.insert(new InsnNode(Opcodes.NOP));assertThrows(IllegalStateException.class,()->NativeNpcMiningBytecode.patch(altered));
    }
    static ClassNode pinned() throws Exception {
        var node=new ClassNode();
        try(var zip=new ZipFile(Path.of(".runtime-libs","SLHS-1.0.11.jar").toFile());var stream=zip.getInputStream(zip.getEntry(NativeNpcMiningBytecode.TARGET+".class"))){new ClassReader(stream).accept(node,0);}
        return node;
    }
    static MethodNode body(ClassNode node){return node.methods.stream().filter(m->m.name.equals("advanceMiningOperation")).findFirst().orElseThrow();}
    static MethodNode named(ClassNode node,String name){return node.methods.stream().filter(m->m.name.equals(name)).findFirst().orElseThrow();}
    static MethodNode billing(ClassNode node){return named(node,"persistentOperation");}
    static long billingWrites(MethodNode method){
        long count=0;for(var node:method.instructions)if(node instanceof FieldInsnNode field&&field.getOpcode()==Opcodes.PUTFIELD
                &&field.owner.equals(NativeNpcMiningBytecode.OPERATION)&&field.name.equals("billingPlayerId"))count++;
        return count;
    }
}

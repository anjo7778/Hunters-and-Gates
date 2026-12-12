package com.huntersandgates.test;

import com.huntersandgates.families.sans.RangedLegacyHallCustody;
import java.lang.reflect.InvocationTargetException;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared direct native-journal components only, not executed. Adopted-world
 * automatic login/logout/reopen behavior needs a separate real migration
 * journey; controlled malformed records never certify any trial or Authority. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedReturnCustodyGameTests {
    private static final String OWNER="com.huntersandgates.families.sans.JudgmentReturnStore";
    private static TestHunters player(GameTestHelper h){
        var f=TestHunters.opposing(h);f.observeNativePresences();f.player.setGameMode(GameType.SURVIVAL);
        GameType.SURVIVAL.updatePlayerAbilities(f.player.getAbilities());f.player.onUpdateAbilities();return f;
    }
    private static boolean nativeJournal(ServerPlayer owner){
        try{var method=Class.forName(OWNER).getDeclaredMethod("journal",ServerPlayer.class);method.setAccessible(true);return (Boolean)method.invoke(null,owner);}
        catch(InvocationTargetException failure){throw new AssertionError("Actual original journal owner failed",failure.getCause());}
        catch(ReflectiveOperationException failure){throw new AssertionError("Original native journal API changed",failure);}
    }
    @SuppressWarnings("unchecked")
    private static Supplier<AttachmentType<CompoundTag>> nativeType(){
        try{var field=Class.forName(OWNER).getDeclaredField("RETURN");field.setAccessible(true);return (Supplier<AttachmentType<CompoundTag>>)field.get(null);}
        catch(ReflectiveOperationException failure){throw new AssertionError("Actual original journal attachment changed",failure);}
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_reallegacyreturnsnapshotisdetachedandrecoverykeepsoutsidehallposition")
    public static void realLegacyReturnSnapshotIsDetachedAndRecoveryKeepsOutsideHallPosition(GameTestHelper h){
        try(var f=player(h)){
            h.assertTrue(nativeJournal(f.player),"The actual original owner writes its real native return record");
            var snapshot=RangedLegacyHallCustody.inspect(f.player);var original=f.player.getData(nativeType()).copy();
            var edited=snapshot.original().orElseThrow();edited.putInt("schema",999);
            h.assertTrue(snapshot.status()==RangedLegacyHallCustody.Status.VALID&&snapshot.current()
                            &&original.equals(snapshot.original().orElseThrow())&&original.equals(f.player.getData(nativeType())),
                    "Editing an archive copy cannot edit the live native record or immutable preflight");
            var position=f.player.position();double mana=f.state().MP;
            h.assertTrue(RangedLegacyHallCustody.recover(snapshot)==RangedLegacyHallCustody.Recovery.RECOVERED
                            &&!f.player.hasData(nativeType())&&f.player.position().equals(position)&&f.state().MP==mana,
                    "Original outside-hall recovery clears only its own valid journal, with no relocation/resource grant");
            h.assertTrue(original.equals(snapshot.original().orElseThrow())&&!snapshot.current(),
                    "Complete original archive remains available while the consumed live preflight becomes stale");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_unknownforeignormistypednativereturnrecordsremainuntouchedbymigrationrecovery")
    public static void unknownForeignOrMistypedNativeReturnRecordsRemainUntouchedByMigrationRecovery(GameTestHelper h){
        try(var f=player(h)){
            h.assertTrue(nativeJournal(f.player),"Actual original journal schema starts valid");
            var valid=f.player.getData(nativeType()).copy();
            for(int variant=0;variant<3;variant++){
                var unknown=valid.copy();
                if(variant==0)unknown.putInt("schema",999);
                else if(variant==1)unknown.putUUID("owner",UUID.randomUUID());
                else unknown.putString("x","original-mistyped-coordinate");
                f.player.setData(nativeType(),unknown.copy());
                var snapshot=RangedLegacyHallCustody.inspect(f.player);var position=f.player.position();double mana=f.state().MP;
                h.assertTrue(snapshot.status()==RangedLegacyHallCustody.Status.QUARANTINED
                                &&unknown.equals(snapshot.original().orElseThrow())
                                &&RangedLegacyHallCustody.recover(snapshot)==RangedLegacyHallCustody.Recovery.QUARANTINED
                                &&f.player.hasData(nativeType())&&unknown.equals(f.player.getData(nativeType()))
                                &&f.player.position().equals(position)&&f.state().MP==mana,
                        "Complete unknown/foreign/mistyped native journal is retained without legacy erasure, fallback or resource edits");
            }
        }
        h.succeed();
    }
}

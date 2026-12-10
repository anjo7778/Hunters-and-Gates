package com.huntersandgates.test;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.*;

/** Restored V1 ownership is disclosed setup; every refused cast uses the real transformed native registry. */
final class SansSummonRetirementFixture implements AutoCloseable {
    final GameTestHelper h;final TestHunters f;final double mana;final String settings;final net.minecraft.nbt.CompoundTag progression;
    SansSummonRetirementFixture(GameTestHelper h,int slots){
        this.h=h;f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);f.state().Level=f.state().prevLevel=100;
        PowerProfiles.ensureAwakening(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);f.state().MP=HunterMana.maximum(f.player);
        f.player.setData(ColossusRecoveryStore.STATE,new ColossusRoster(slots,List.of(new ColossusRecovery(.5f),new ColossusRecovery(.6f),new ColossusRecovery(.7f))).encode());
        NativeHunterAccess.learn(f.player,PowerCatalog.get().abilities().get(ColossusSkillRules.ID).name());
        settings=new ColossusRenewal.Settings(true,true,37,ColossusRenewal.Priority.HIGH,ColossusRenewal.Beam.MANUAL).encode();
        f.player.setData(settingsAttachment(),settings);
        mana=HunterMana.current(f.player);progression=f.player.getData(PowerProfiles.PROGRESSION).copy();
    }
    void cast(){
        var commits=new ArrayList<NativeCastCommits.Receipt>();
        try(var watch=NativeCastCommits.observe(f.player,20,commits::add).orElseThrow()){
            HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(ColossusSkillRules.ID).name());
        }
        h.assertTrue(commits.isEmpty(),"A legacy learned summon cannot commit a native payment receipt");
    }
    @SuppressWarnings("unchecked")
    private static java.util.function.Supplier<net.neoforged.neoforge.attachment.AttachmentType<String>> settingsAttachment(){
        try{var field=ColossusRecoveryStore.class.getDeclaredField("SETTINGS");field.setAccessible(true);
            return (java.util.function.Supplier<net.neoforged.neoforge.attachment.AttachmentType<String>>)field.get(null);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    void assertInert(){
        h.assertTrue(HunterMana.current(f.player)==mana&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ColossusSkillRules.ID),"Retired ownership cannot debit, refund, regenerate or establish a native cooldown");
        h.assertTrue(ColossusSessions.earnedLimit(f.player)==0&&ColossusMenuNetwork.snapshot(f.player).capacity()==0&&!ColossusMenuNetwork.open(f.player),"No saved earned slot restores a management interface or cast capacity");
        h.assertTrue(f.player.server.getCommands().getDispatcher().getRoot().getChild("huntercolossus")==null,"Every retired management and mastery command is absent");
        h.assertTrue(h.getLevel().getEntitiesOfClass(ColossusBody.class,f.player.getBoundingBox().inflate(48)).isEmpty()
                &&h.getLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,f.player.getBoundingBox().inflate(48)).isEmpty(),"No recurring source or independent creature exists");
        h.assertTrue(progression.equals(f.player.getData(PowerProfiles.PROGRESSION))&&NativeHunterAccess.hasLearned(f.player,PowerCatalog.get().abilities().get(ColossusSkillRules.ID).name()),"Historical learned ownership and legitimate progression remain intact");
        h.assertTrue(settings.equals(f.player.getData(settingsAttachment())),"Retired menu packets and runtime cannot change original saved repair and beam settings");
    }
    void rejectBody(){
        var body=ColossusRegistration.BODY.get().create(h.getLevel());h.assertTrue(body!=null,"Shared registered body type remains readable");
        body.getPersistentData().putString("huntersgates_summoner",f.player.getUUID().toString());body.setPos(f.player.position());
        h.assertTrue(!h.getLevel().addFreshEntity(body)&&!body.isAddedToLevel(),"Actual entity-join rejects the legacy owned body before it can tick or charge");body.discard();
        var anchor=SansModule.COLOSSUS_ANCHOR.get().create(h.getLevel());h.assertTrue(anchor!=null,"Legacy registered source remains decodable");anchor.setPos(f.player.position());
        h.assertTrue(!h.getLevel().addFreshEntity(anchor)&&!anchor.isAddedToLevel(),"Actual entity-join rejects a restored legacy source before any recurring payment or body admission");anchor.discard();
    }
    @Override public void close(){PowerCombat.clear(f.player);f.close();}
}

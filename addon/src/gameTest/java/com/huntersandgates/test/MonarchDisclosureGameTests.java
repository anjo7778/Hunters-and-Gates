package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.PowerHolder;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchDisclosureGameTests {
    @GameTest(template="empty",timeoutTicks=60)
    public static void everyPlayerMonarchConcealsRevealsAndRetainsLocalWitnesses(GameTestHelper helper)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        try(var actor=TestHunters.awakened(helper);var witness=TestHunters.awakened(helper);var stranger=TestHunters.awakened(helper)){
            witness.player.teleportTo(actor.player.getX()+2,actor.player.getY(),actor.player.getZ());
            stranger.player.teleportTo(actor.player.getX()+100,actor.player.getY(),actor.player.getZ());
            for(var definition:MonarchRoster.definitions()){
                actor.state().vesselIdentity=definition.nativeVesselId();
                var vessel=MonarchNativeAccess.vessel(definition).orElseThrow();
                actor.state().vesselType=vessel.kind().legacyType();
                actor.state().JOB=vessel.hasLegacyJobId()?vessel.legacyJobId():net.solocraft.api.vessel.VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR;
                helper.assertTrue(MonarchNativeAccess.identity(actor.player).filter(definition.id()::equals).isPresent(),"Actual native identity for "+definition.id());
                helper.assertTrue(MonarchDisclosure.inspect(witness.player,actor.player).equals(MonarchDisclosure.UNDISCLOSED),"Awakening does not disclose "+definition.id());
                var source=actor.player.createCommandSourceStack().withPermission(0);
                helper.assertTrue(actor.player.server.getCommands().getDispatcher().execute("huntermonarch identity reveal",source)==1,"Ordinary player can reveal their own identity through the real command");
                helper.assertTrue(MonarchDisclosure.inspect(witness.player,actor.player).contains(definition.name()),"Visible witness recognizes actual identity");
                helper.assertTrue(actor.player.server.getCommands().getDispatcher().execute("huntermonarch identity conceal",source)==1,"Ordinary player can conceal again through the real command");
                boolean denied=false;
                try{actor.player.server.getCommands().getDispatcher().execute("huntermonarch identity npc "+witness.player.getStringUUID()+" reveal",source);}
                catch(com.mojang.brigadier.exceptions.CommandSyntaxException expected){denied=true;}
                helper.assertTrue(denied,"Ordinary players cannot change someone else's disclosure through the NPC administration branch");
                helper.assertTrue(MonarchDisclosure.inspect(witness.player,actor.player).contains("previously witnessed"),"Concealment cannot erase a witness");
                stranger.player.teleportTo(actor.player.getX()+3,actor.player.getY(),actor.player.getZ());
                helper.assertTrue(MonarchDisclosure.inspect(stranger.player,actor.player).equals(MonarchDisclosure.UNDISCLOSED),"Uninformed late observer stays uninformed");
                stranger.player.teleportTo(actor.player.getX()+100,actor.player.getY(),actor.player.getZ());
            }
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void disclosureReloadRetainsChoicesAndRejectsMalformedPrivateData(GameTestHelper helper){
        var registry=helper.getLevel().registryAccess();
        var raw=new CompoundTag();raw.putInt("schema",1);var list=new ListTag();
        var owner=PowerHolder.nativeHunter(UUID.randomUUID());var witness=PowerHolder.player(UUID.randomUUID());
        var row=new CompoundTag();row.putString("holder",owner.key());row.putString("monarch","plague");
        row.putBoolean("revealed",false);row.putBoolean("manual",true);var seen=new ListTag();seen.add(StringTag.valueOf(witness.key()));
        row.put("witnesses",seen);list.add(row);raw.put("identities",list);
        var loaded=MonarchDisclosureSavedData.load(raw,registry);
        helper.assertTrue(loaded.healthy()&&loaded.state().knows(new MonarchDisclosureState.Identity(owner,"plague"),witness),"Reload remembers typed original profiles");
        helper.assertTrue(loaded.save(new CompoundTag(),registry).equals(raw),"All original choices and knowledge round-trip");
        row.putInt("revealed",1);var malformed=MonarchDisclosureSavedData.load(raw,registry);
        helper.assertTrue(!malformed.healthy()&&malformed.state().entries().isEmpty(),"Wrong boolean type cannot disclose identities");
        helper.assertTrue(malformed.save(new CompoundTag(),registry).equals(raw),"Malformed original is preserved unchanged");
        helper.succeed();
    }
}

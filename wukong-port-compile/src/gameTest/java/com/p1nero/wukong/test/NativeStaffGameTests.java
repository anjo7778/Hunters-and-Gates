package com.p1nero.wukong.test;

import com.p1nero.wukong.epicfight.WukongSkillSlots;
import com.p1nero.wukong.epicfight.animation.WukongAnimations;
import com.p1nero.wukong.epicfight.animation.WukongGreatSageAnimations;
import com.p1nero.wukong.epicfight.skill.WukongSkills;
import com.p1nero.wukong.epicfight.skill.WukongSkillDataKeys;
import com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive;
import com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;
import com.p1nero.wukong.epicfight.weapon.WukongWeaponCategories;
import com.p1nero.wukong.item.WukongItems;
import com.p1nero.wukong.listener.CommonForgeEvent;
import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.registry.EpicFightRegistries;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Actual pinned registry, assets, skills, mixins and native player attachment. */
@GameTestHolder("wukong") @PrefixGameTestTemplate(false)
public final class NativeStaffGameTests {
    @GameTest(template="empty",batch="wukong_registry",timeoutTicks=80)
    public static void exactStaffRegistryHasNoPlayableSpells(GameTestHelper h) {
        var ids=EpicFightRegistries.SKILL.keySet().stream().filter(id->id.getNamespace().equals("wukong"))
                .map(id->id.getPath()).collect(Collectors.toSet());
        h.assertTrue(ids.equals(Set.of("dodge","staff_spin","smash_heavy_attack","thrust_heavy_attack","pillar_heavy_attack",
                "greatsage_heavy_attack","smash_style","thrust_style","pillar_style","greatsage_style")),"Exactly the ten native staff skills must register: "+ids);
        h.assertTrue(EpicFightRegistries.SKILL_DATA_KEY.keySet().stream().filter(id->id.getNamespace().equals("wukong")).count()==80,
                "All original data identities must survive migration");
        h.assertTrue(BuiltInRegistries.ITEM.keySet().stream().filter(id->id.getNamespace().equals("wukong")).count()==1,
                "Standalone staff port must not register spell, transformation or armor content");
        h.succeed();
    }

    @GameTest(template="empty",batch="wukong_registry",timeoutTicks=80)
    public static void originalStaffAnimationClipsLoadOnDedicatedServer(GameTestHelper h) throws ReflectiveOperationException {
        int loaded=0;
        for (var owner:new Class<?>[]{WukongAnimations.class,WukongGreatSageAnimations.class}) {
            for (var field:owner.getFields()) {
                if (!Modifier.isStatic(field.getModifiers()) || field.getType()!=AnimationManager.AnimationAccessor.class) continue;
                var accessor=(AnimationManager.AnimationAccessor<?>)field.get(null);
                if (accessor==null) continue; // Unassigned upstream optional aliases are not registered assets.
                var animation=(yesman.epicfight.api.animation.types.StaticAnimation)accessor.get();
                h.assertTrue(animation!=null,"Original animation must register: "+field.getName());
                if (!animation.isMetaAnimation()) {
                    h.assertTrue(animation.getAnimationClip()!=null && animation.getAnimationClip().getClipTime()>0,
                            "Original clip must load: "+field.getName());
                } else {
                    for (var sub:animation.getSubAnimations())
                        h.assertTrue(sub.get().getAnimationClip()!=null&&sub.get().getAnimationClip().getClipTime()>0,
                                "Native selective animation must resolve its original clips: "+field.getName());
                }
                loaded++;
            }
        }
        h.assertTrue(loaded>=80,"All staff stance, combo, dodge and derived animation sets must load");
        h.succeed();
    }

    @GameTest(template="empty",batch="wukong_player",timeoutTicks=100)
    public static void nativeStanceRequestsPreserveFocusAndRejectInvalidInput(GameTestHelper h) {
        try (var fixture=NativePlayer.open(h)) {
            var player=fixture.player();
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            h.assertTrue(patch!=null,"Native login creates Epic Fight's server patch");
            patch.toEpicFightMode(false);
            patch.getSkill(SkillSlots.DODGE).setSkill(EpicFightSkills.ROLL.get());
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(WukongItems.JIN_GU_BANG.get()));
            h.assertTrue(WukongWeaponCategories.isWeaponValid(patch),"Original JSON resolves native staff capability");
            h.assertTrue(CommonForgeEvent.initializeStaff(patch),"Synchronous native initialization installs original stance, innate, passive and dodge");
            h.assertTrue(patch.getSkill(WukongSkillSlots.FASHU_SKILL_SLOT).isEmpty()
                    &&patch.getSkill(WukongSkillSlots.SHENFA_SKILL_SLOT).isEmpty()
                    &&patch.getSkill(WukongSkillSlots.HAO_MAO).isEmpty(),"No independent spell is granted");
            var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            innate.setStack(2);innate.setResource(0.5F);
            Skill[] expected={WukongSkills.SMASH_HEAVY_ATTACK,WukongSkills.THRUST_HEAVY_ATTACK,
                    WukongSkills.PILLAR_HEAVY_ATTACK,WukongSkills.GREATSAGE_HEAVY_ATTACK};
            for(int index:new int[]{1,2,3,0}) {
                new UpdateWeaponInnatePacket(index).execute(player);
                innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
                h.assertTrue(innate.getSkill()==expected[index],"Original requested innate selected: "+index);
                h.assertTrue(innate.getStack()==2&&innate.getResource()==0.5F,"Native Focus survives stance handoff");
            }
            var prior=innate.getSkill();
            new UpdateWeaponInnatePacket(-1).execute(player);
            new UpdateWeaponInnatePacket(4).execute(player);
            h.assertTrue(innate.getSkill()==prior&&innate.getStack()==2,"Invalid style requests cannot mutate native state");
            innate.getDataManager().setData(WukongSkillDataKeys.IS_CHARGING,true);
            new UpdateWeaponInnatePacket(1).execute(player);
            h.assertTrue(innate.getSkill()==prior,"Charging prevents stance changes");
            innate.getDataManager().setData(WukongSkillDataKeys.IS_CHARGING,false);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            StaffPassive.reconcileDodge(patch);
            h.assertTrue(patch.getSkill(SkillSlots.DODGE).getSkill()==EpicFightSkills.ROLL.get(),"Leaving staff restores the original native dodge");
            h.succeed();
        }
    }

    @GameTest(template="empty",batch="wukong_packet",timeoutTicks=100)
    public static void originalNativePacketGuardAllowsOnlyMatchingPhysicalInput(GameTestHelper h) {
        try (var fixture=NativePlayer.open(h)) {
            var player=fixture.player();
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            patch.toEpicFightMode(false);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(WukongItems.JIN_GU_BANG.get()));
            h.assertTrue(CommonForgeEvent.initializeStaff(patch),"Original staff must initialize before packet admission");
            var data=patch.getSkill(SkillSlots.WEAPON_INNATE).getDataManager();
            var context=(net.neoforged.neoforge.network.handling.IPayloadContext)java.lang.reflect.Proxy.newProxyInstance(
                    NativeStaffGameTests.class.getClassLoader(),new Class<?>[]{net.neoforged.neoforge.network.handling.IPayloadContext.class},
                    (proxy,method,args)-> {
                        if(method.getName().equals("player"))return player;
                        throw new AssertionError("Unexpected packet fixture method: "+method.getName());
                    });
            send(context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,new byte[]{1});
            h.assertTrue(data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Valid native physical press reaches the real handler");
            send(context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,new byte[]{0});
            h.assertTrue(!data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Valid release reaches the native handler");
            send(context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.IS_SPECIAL_SUCCESS,new byte[]{1});
            h.assertTrue(!data.getDataValue(WukongSkillDataKeys.IS_SPECIAL_SUCCESS),"Client cannot forge see-through success");
            send(context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,new byte[]{2});
            send(context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,new byte[]{1,0});
            send(context,SkillSlots.WEAPON_PASSIVE,WukongSkillDataKeys.KEY_PRESSING,new byte[]{1});
            h.assertTrue(!data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Malformed or wrong-slot input is denied");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            send(context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,new byte[]{1});
            h.assertTrue(!data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Unequipped staff cannot accept a late press");
            h.succeed();
        }
    }

    @GameTest(template="empty",batch="wukong_decay",timeoutTicks=100)
    public static void stanceHandoffUsesTheActuallyTickedNativeDecayKey(GameTestHelper h) {
        try (var fixture=NativePlayer.open(h)) {
            var player=fixture.player();
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            patch.toEpicFightMode(false);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(WukongItems.JIN_GU_BANG.get()));
            h.assertTrue(CommonForgeEvent.initializeStaff(patch),"Original staff must initialize");
            var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            innate.setStack(4);innate.setResource(innate.getMaxResource());
            innate.getDataManager().setData(WukongSkillDataKeys.CHARGED4_TIMER,20);
            new UpdateWeaponInnatePacket(1).execute(player);
            innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            h.assertTrue(innate.getSkill()==WukongSkills.THRUST_HEAVY_ATTACK,"Native Thrust selected");
            for (int tick=0;tick<5;tick++) innate.getSkill().updateContainer(innate);
            h.assertTrue(innate.getDataManager().getDataValue(WukongSkillDataKeys.Thrust_CHARGED4_TIMER)==15,
                    "Five original Thrust native updates consume exactly five decay ticks");
            h.assertTrue(innate.getDataManager().getDataValue(WukongSkillDataKeys.CHARGED4_TIMER)==0,
                    "Thrust's inert generic timer stays at its native default for custody projection");
            for (int index:new int[]{2,3,0,1}) {
                new UpdateWeaponInnatePacket(index).execute(player);
                innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
                var key=index==1?WukongSkillDataKeys.Thrust_CHARGED4_TIMER:WukongSkillDataKeys.CHARGED4_TIMER;
                h.assertTrue(innate.getDataManager().getDataValue(key)==15&&innate.getStack()==4,
                        "Native remaining fourth Focus transfers without refresh: "+index);
                if(index==3)h.assertTrue(innate.getDataManager().getDataValue(WukongSkillDataKeys.GREATSAGE_CHARGED4_TIMER)==0,
                        "Great Sage's unused timer stays at its native default for custody projection");
            }
            h.succeed();
        }
    }

    private static void send(net.neoforged.neoforge.network.handling.IPayloadContext context,
                             yesman.epicfight.skill.SkillSlot slot,net.minecraft.core.Holder<yesman.epicfight.skill.SkillDataKey<?>> key,byte[] bytes) {
        var packet=new yesman.epicfight.network.client.CPHandleSkillData(slot,key,bytes);
        try {
            yesman.epicfight.network.EpicFightServerBoundPayloadHandler.handleSkillData(packet,context);
        } finally {
            packet.buffer().release();
        }
    }

    private record NativePlayer(net.minecraft.server.level.ServerPlayer player,
                                io.netty.channel.embedded.EmbeddedChannel channel) implements AutoCloseable {
        static NativePlayer open(GameTestHelper h) {
            var server=h.getLevel().getServer();
            var profile=new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"WukongStaffTest");
            var initial=net.minecraft.server.network.CommonListenerCookie.createInitial(profile,false);
            var cookie=new net.minecraft.server.network.CommonListenerCookie(profile,0,initial.clientInformation(),false,
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            var player=new net.minecraft.server.level.ServerPlayer(server,h.getLevel(),profile,cookie.clientInformation());
            var transport=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
            var channel=new io.netty.channel.embedded.EmbeddedChannel(transport);
            net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(transport);
            server.getPlayerList().placeNewPlayer(transport,player,cookie);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            return new NativePlayer(player,channel);
        }
        @Override public void close() {
            player.getServer().getPlayerList().remove(player);
            player.discard();
            channel.finishAndReleaseAll();
        }
    }
}

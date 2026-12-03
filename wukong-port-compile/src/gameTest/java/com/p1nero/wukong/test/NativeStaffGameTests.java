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
import io.netty.buffer.Unpooled;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.registries.DeferredHolder;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.network.EpicFightServerBoundPayloadHandler;
import yesman.epicfight.network.client.CPHandleSkillData;
import yesman.epicfight.registry.EpicFightRegistries;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillSlot;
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
            var context=(IPayloadContext)java.lang.reflect.Proxy.newProxyInstance(
                    NativeStaffGameTests.class.getClassLoader(),new Class<?>[]{IPayloadContext.class},
                    (proxy,method,args)-> {
                        if(method.getName().equals("player"))return player;
                        throw new AssertionError("Unexpected packet fixture method: "+method.getName());
                    });
            h.assertTrue(send(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,new byte[]{1})==1
                    &&data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Canonical press reaches the real native decoder exactly once");
            h.assertTrue(send(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,new byte[]{0})==1
                    &&!data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Canonical release reaches the real native decoder exactly once");

            byte[] nonzeroMiddle=new byte[256];nonzeroMiddle[0]=1;nonzeroMiddle[128]=1;
            byte[] nonzeroLast=new byte[256];nonzeroLast[0]=1;nonzeroLast[255]=1;
            byte[] invalidPaddedBoolean=new byte[256];invalidPaddedBoolean[0]=2;
            byte[] oversized=new byte[257];oversized[0]=1;
            byte[] doubled=new byte[512];doubled[0]=1;
            for (byte[] malformed:new byte[][]{new byte[0],new byte[]{2},new byte[]{(byte)255},
                    new byte[]{1,0},nonzeroMiddle,nonzeroLast,invalidPaddedBoolean,oversized,doubled}) {
                h.assertTrue(send(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,malformed)==0
                        &&!data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),
                        "Malformed input is rejected before consuming any bytes or changing native state: "+malformed.length);
            }
            h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.IS_SPECIAL_SUCCESS,true)==0
                    &&!data.getDataValue(WukongSkillDataKeys.IS_SPECIAL_SUCCESS),"Even native-shaped input cannot forge see-through success");
            h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_PASSIVE,WukongSkillDataKeys.KEY_PRESSING,true)==0
                    &&!data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Native-shaped input in the wrong slot is denied");
            h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.Thrust_KEY_PRESSING,true)==0,
                    "A Thrust hold is denied while Smash is active");

            // Exercise the unchanged native constructor, registered Boolean encoder and
            // full STREAM_CODEC: its one written byte arrives as a 256-byte array.
            Skill[] expected={WukongSkills.SMASH_HEAVY_ATTACK,WukongSkills.THRUST_HEAVY_ATTACK,
                    WukongSkills.PILLAR_HEAVY_ATTACK,WukongSkills.GREATSAGE_HEAVY_ATTACK};
            for (int index:new int[]{0,2,3}) {
                new UpdateWeaponInnatePacket(index).execute(player);
                h.assertTrue(patch.getSkill(SkillSlots.WEAPON_INNATE).getSkill()==expected[index],
                        "The matching original stance must be active before its native wire inputs: "+index);
                data=patch.getSkill(SkillSlots.WEAPON_INNATE).getDataManager();
                h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,true)==1
                        &&data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Native held input survives its real wire codec in stance "+index);
                h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,false)==1
                        &&!data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Native release survives its real wire codec in stance "+index);
            }
            new UpdateWeaponInnatePacket(1).execute(player);
            data=patch.getSkill(SkillSlots.WEAPON_INNATE).getDataManager();
            h.assertTrue(patch.getSkill(SkillSlots.WEAPON_INNATE).getSkill()==WukongSkills.THRUST_HEAVY_ATTACK,
                    "Original Thrust stance must be active for its two physical inputs");
            for (var key:List.of(WukongSkillDataKeys.Thrust_KEY_PRESSING,WukongSkillDataKeys.IS_ATTACK_KEY_DOWN)) {
                h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_INNATE,key,true)==1&&data.getDataValue(key),
                        "Native Thrust press survives its real wire codec: "+key.getId());
                h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_INNATE,key,false)==1&&!data.getDataValue(key),
                        "Native Thrust release survives its real wire codec: "+key.getId());
            }
            h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,true)==0,
                    "The other stances' hold is denied while Thrust is active");

            new UpdateWeaponInnatePacket(0).execute(player);
            h.assertTrue(patch.getSkill(SkillSlots.WEAPON_INNATE).getSkill()==WukongSkills.SMASH_HEAVY_ATTACK,
                    "Original Smash must be restored before the unequipped-input check");
            data=patch.getSkill(SkillSlots.WEAPON_INNATE).getDataManager();
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            h.assertTrue(sendNative(h,context,SkillSlots.WEAPON_INNATE,WukongSkillDataKeys.KEY_PRESSING,true)==0
                    &&!data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),"Unequipped staff cannot accept a late native-shaped press");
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

    private static int send(GameTestHelper h,IPayloadContext context,SkillSlot slot,Holder<SkillDataKey<?>> key,byte[] bytes) {
        return sendEncoded(h,context,new CPHandleSkillData(slot,key,bytes),bytes.length);
    }

    private static int sendNative(GameTestHelper h,IPayloadContext context,SkillSlot slot,
                                  DeferredHolder<SkillDataKey<?>,SkillDataKey<Boolean>> key,boolean pressed) {
        var packet=new CPHandleSkillData(slot,key);
        key.value().encode(packet.buffer(),pressed);
        return sendEncoded(h,context,packet,256);
    }

    private static int sendEncoded(GameTestHelper h,IPayloadContext context,CPHandleSkillData packet,int expectedBytes) {
        var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),context.player().registryAccess());
        CPHandleSkillData decoded=null;
        try {
            CPHandleSkillData.STREAM_CODEC.encode(wire,packet);
            decoded=CPHandleSkillData.STREAM_CODEC.decode(wire);
            h.assertTrue(!wire.isReadable(),"The actual native codec must consume the complete wire packet");
            h.assertTrue(decoded.buffer().readableBytes()==expectedBytes,
                    "The pinned native codec must expose the exact encoded payload length: "+expectedBytes);
            int start=decoded.buffer().readerIndex();
            EpicFightServerBoundPayloadHandler.handleSkillData(decoded,context);
            return decoded.buffer().readerIndex()-start;
        } finally {
            if(decoded!=null)decoded.buffer().release();
            wire.release();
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

package com.huntersandgates.families.sans;

import com.huntersandgates.power.PowerCombat;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.server.SPHandleSkillData;
import yesman.epicfight.network.server.SPSetSkillContainerValue;
import yesman.epicfight.registry.EpicFightRegistries;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.gamerule.EpicFightGameRules;
import com.huntersandgates.families.sans.OsteoforgeWukongState.*;
import static com.huntersandgates.families.sans.OsteoforgeWukongState.ITEM;

/**
 * Isolated return adapter. The existing paid controller must authorize the exact
 * projected envelope by object identity. No item creation, inventory mutation,
 * unlock, network request, or provider selection is performed here.
 * The outer equipment ledger must still roll back the outgoing item on any failure.
 */
final class OsteoforgeWukongNativeRestore {
    private OsteoforgeWukongNativeRestore(){}

    static Optional<OsteoforgeWukongProjection.Rules> rules(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread())return Optional.empty();
        if(!OsteoforgeWukongCandidate.inspectHeld(player).matchesNativeProvider())return Optional.empty();
        try{
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return Optional.empty();
            var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            if(innate==null||innate.getSkill()==null)return Optional.empty();
            var method=Class.forName("com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive")
                    .getMethod("custodyChargingSpeed",ServerPlayerPatch.class);
            if(method.getReturnType()!=float.class||!java.lang.reflect.Modifier.isStatic(method.getModifiers()))
                return Optional.empty();
            float speed=(Float)method.invoke(null,patch);
            int replacement=EpicFightGameRules.SKILL_REPLACE_COOLDOWN.getRuleValue(player.serverLevel());
            return Optional.of(new OsteoforgeWukongProjection.Rules(speed,innate.getSkill().getMaxStack(),replacement));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){return Optional.empty();}
    }

    static OsteoforgeWukongRestoreTransaction.Result restoreAuthorized(ServerPlayer player,
            OsteoforgeManifestation source,OsteoforgeSwitchLedger.Snapshot envelope,
            OsteoforgeWukongProjection.Rules capturedRules){
        var denied=OsteoforgeWukongRestoreTransaction.Result.DENIED;
        if(player==null||source==null||envelope==null||capturedRules==null
                ||player.getServer()==null||!player.getServer().isSameThread()
                ||source.staffProvider()!=OsteoforgeSwitchLedger.StaffProvider.JINGUBANG
                ||envelope.form()!=OsteoforgeSwitchLedger.Form.STAFF||!ITEM.equals(envelope.provider())
                ||envelope.tick()!=player.serverLevel().getGameTime()||!source.authorizesRestore(player,envelope))
            return denied;
        var decoded=OsteoforgeWukongState.decode(envelope.payload(),player.getUUID());
        if(decoded.isEmpty()||decoded.get().capturedTick()!=envelope.tick()
                ||OsteoforgeWukongProjection.project(decoded.get(),envelope.tick(),capturedRules)
                    .filter(decoded.get()::equals).isEmpty())return denied;
        try{
            var port=new NativePort(player,source,envelope,capturedRules);
            return OsteoforgeWukongRestoreTransaction.run(port,decoded.get());
        }catch(RuntimeException|LinkageError rejected){return denied;}
    }

    private record Decoded(Holder<SkillDataKey<?>> holder,Object value,byte[] bytes){}
    private record Plan(SkillContainer live,Slot saved,List<Decoded> keys){}

    private static final class NativePort implements OsteoforgeWukongRestoreTransaction.Port<State>{
        private final ServerPlayer player;
        private final OsteoforgeManifestation source;
        private final OsteoforgeSwitchLedger.Snapshot envelope;
        private final OsteoforgeWukongProjection.Rules rules;
        private final ServerLevel level;
        private final UUID session;
        private final int selected;
        private final ItemStack held,original;
        private final long generation;

        NativePort(ServerPlayer player,OsteoforgeManifestation source,OsteoforgeSwitchLedger.Snapshot envelope,
                OsteoforgeWukongProjection.Rules rules){
            this.player=player;this.source=source;this.envelope=envelope;this.rules=rules;
            this.level=player.serverLevel();this.session=PowerCombat.castSession(player);
            this.selected=player.getInventory().selected;this.held=player.getMainHandItem();this.original=held.copy();
            var custom=held.get(DataComponents.CUSTOM_DATA);
            if(custom==null)throw new IllegalArgumentException("missing source marker");
            this.generation=custom.copyTag().getCompound(OsteoforgeEquipmentEscrow.MARKER).getLong("generation");
        }
        public boolean bound(){
            if(player.getServer()==null||!player.getServer().isSameThread()||player.level()!=level
                    ||level.getGameTime()!=envelope.tick()||!player.isAlive()||player.isRemoved()||player.isSpectator()
                    ||player.isUsingItem()||player.swinging||player.isPassenger()||!player.onGround()
                    ||!PowerCombat.isCurrentSession(player,session)||player.getInventory().selected!=selected
                    ||player.containerMenu!=player.inventoryMenu||player.getMainHandItem()!=held
                    ||!ItemStack.matches(original,held)||!source.authorizesRestore(player,envelope)
                    ||!OsteoforgeEquipmentEscrow.heldBy(player,source.getUUID(),selected))return false;
            long current=source.generation();
            if(current<1||generation<1||(generation!=current&&(current==Long.MAX_VALUE||generation!=current+1)))return false;
            var custom=held.get(DataComponents.CUSTOM_DATA);
            if(custom==null)return false;
            var marker=custom.copyTag().getCompound(OsteoforgeEquipmentEscrow.MARKER);
            if(!marker.hasUUID("owner")||!marker.hasUUID("source")||!marker.getUUID("owner").equals(player.getUUID())
                    ||!marker.getUUID("source").equals(source.getUUID())||marker.getLong("generation")!=generation
                    ||!"STAFF".equals(marker.getString("form"))||!"JINGUBANG".equals(marker.getString("staff_provider")))return false;
            if(!held.is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(OsteoforgeWukongCandidate.ITEM)))return false;
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null||patch.isVanillaMode()||patch.isStunned()||patch.isHoldingAny())return false;
            var state=patch.getEntityState();
            return state!=null&&state.canSwitchHoldingItem()&&!state.attacking()&&!state.inaction()
                    &&!state.hurt()&&!state.knockDown()&&state.canUseSkill();
        }
        public Optional<State> capture(){
            return bound()?OsteoforgeWukongSnapshot.capture(player).state():Optional.empty();
        }
        public boolean admissible(State before,State target){
            if(!before.owner().equals(target.owner())||before.capturedTick()!=target.capturedTick()
                    ||!before.previousDodge().equals(target.previousDodge())
                    ||!rules.equals(OsteoforgeWukongNativeRestore.rules(player).orElse(null))
                    ||OsteoforgeWukongProjection.project(before,before.capturedTick(),rules).isEmpty())return false;
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return false;
            var style=styleSlot(patch);
            Skill selected=skill(target.style().skill()),innate=skill(target.innate().skill());
            if(style==null||selected==null||innate==null||selected.getCategory()!=style.getSlot().category()
                    ||!patch.getPlayerSkills().hasLearned(selected)||innate.getMaxStack()!=rules.maxStacks())return false;
            try{
                plan(player,patch.getSkill(SkillSlots.WEAPON_PASSIVE),target.passive());
                plan(player,patch.getSkill(SkillSlots.DODGE),target.dodge());
                if(before.stance()==target.stance()){
                    plan(player,style,target.style());plan(player,patch.getSkill(SkillSlots.WEAPON_INNATE),target.innate());
                }
                return true;
            }catch(IOException|RuntimeException mismatch){return false;}
        }
        public boolean apply(State target){
            if(!bound())return false;
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return false;
            var style=styleSlot(patch);
            Skill selected=skill(target.style().skill()),expected=skill(target.innate().skill());
            if(style==null||selected==null||expected==null||selected.getCategory()!=style.getSlot().category()
                    ||!patch.getPlayerSkills().hasLearned(selected)||!bound())return false;
            var cap=EpicFightCapabilities.getItemStackCapability(held);
            if(style.getSkill()!=selected){
                if(!style.setSkill(selected)||!bound())return false;
                EpicFightNetworkManager.sendToPlayer(style.createSyncPacketToLocalPlayer(),player);
                EpicFightNetworkManager.sendToAllPlayerTrackingThisEntity(style.createSyncPacketToRemotePlayer(),player);
            }
            if(cap.getInnateSkill(patch,held)!=expected||!bound())return false;
            if(patch.getSkill(SkillSlots.WEAPON_INNATE).getSkill()!=expected){
                cap.changeWeaponInnateSkill(patch,held);
            }
            if(!bound()||!OsteoforgeWukongCandidate.inspectHeld(player).matchesNativeProvider())return false;
            try{
                // Validate every live slot and decode all registered keys before applying state.
                List<Plan> plans=List.of(plan(player,style,target.style()),
                        plan(player,patch.getSkill(SkillSlots.WEAPON_INNATE),target.innate()),
                        plan(player,patch.getSkill(SkillSlots.WEAPON_PASSIVE),target.passive()),
                        plan(player,patch.getSkill(SkillSlots.DODGE),target.dodge()));
                for(Plan plan:plans)if(!applyPlan(plan))return false;
                if(!bound())return false;
                patch.modifyLivingMotionByCurrentItem();
                return bound();
            }catch(IOException|RuntimeException failure){return false;}
        }
        private boolean same(Plan plan){
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            return bound()&&patch!=null&&patch.getSkill(plan.live().getSlot())==plan.live()
                    &&matches(plan.live(),plan.saved());
        }
        private boolean applyPlan(Plan plan){
            if(!same(plan))return false;
            var live=plan.live();var state=plan.saved();var slot=live.getSlot();
            if(live.getStack()!=state.stack())Skill.setSkillStackSynchronize(live,state.stack());
            if(!same(plan))return false;
            if(Float.compare(live.getResource(),state.resource())!=0)Skill.setSkillConsumptionSynchronize(live,state.resource());
            if(!same(plan))return false;
            if(live.getStack()!=state.stack())Skill.setSkillStackSynchronize(live,state.stack());
            if(!same(plan)||live.getStack()!=state.stack()||Float.compare(live.getResource(),state.resource())!=0)return false;
            if(live.getReplaceCooldown()!=state.replacementCooldown()){
                live.setReplaceCooldown(state.replacementCooldown());
                if(live.getReplaceCooldown()!=state.replacementCooldown())return false;
                EpicFightNetworkManager.sendToPlayer(SPSetSkillContainerValue.replaceCooldown(slot,state.replacementCooldown(),player.getId()),player);
            }
            for(Decoded key:plan.keys()){
                if(!same(plan)||!live.getDataManager().hasData(key.holder()))return false;
                if(java.util.Objects.equals(live.getDataManager().getRawDataValue(key.holder()),key.value()))continue;
                live.getDataManager().setDataRawtype(key.holder(),key.value());
                var packet=new SPHandleSkillData(SPHandleSkillData.WorkType.MODIFY,slot,player.getId(),key.holder(),key.bytes());
                EpicFightNetworkManager.sendToPlayer(packet,player);
                if(key.holder().value().syncronizeToRemotePlayers())EpicFightNetworkManager.sendToAllPlayerTrackingThisEntity(packet,player);
            }
            return same(plan);
        }
    }

    private static Skill skill(String id){
        var key=ResourceLocation.tryParse(id);
        return key!=null&&EpicFightRegistries.SKILL.containsKey(key)?EpicFightRegistries.SKILL.get(key):null;
    }
    private static String skillId(SkillContainer slot){
        return slot==null||slot.getSkill()==null||slot.getSkill().getRegistryName()==null?"":slot.getSkill().getRegistryName().toString();
    }
    private static SkillContainer styleSlot(ServerPlayerPatch patch){
        var found=patch.getPlayerSkills().listSkillContainers()
                .filter(slot->Arrays.stream(Stance.values()).anyMatch(st->st.style().equals(skillId(slot)))).toList();
        return found.size()==1?found.getFirst():null;
    }
    private static boolean matches(SkillContainer live,Slot saved){
        return live!=null&&live.getSkill()!=null&&skillId(live).equals(saved.skill())&&!live.isDisabled()
                &&!live.isActivated()&&live.getRemainDuration()==0&&saved.idle()
                &&Float.compare(live.getMaxResource(),saved.maximum())==0
                &&saved.stack()<=live.getSkill().getMaxStack();
    }
    private static Plan plan(ServerPlayer player,SkillContainer live,Slot saved)throws IOException{
        if(!matches(live,saved))throw new IOException("native slot identity or bounds changed");
        var holders=new HashMap<String,Holder<SkillDataKey<?>>>();
        for(var holder:live.getDataManager().keySet()){
            String id=holder.unwrapKey().orElseThrow().location().toString();
            if(holders.put(id,holder)!=null)throw new IOException("duplicate native key");
        }
        if(saved.keys().size()!=holders.size())throw new IOException("native key schema changed");
        var decoded=new ArrayList<Decoded>();
        for(Key key:saved.keys()){
            var holder=holders.get(key.id());if(holder==null)throw new IOException("unknown native key");
            byte[] bytes=key.data();decoded.add(new Decoded(holder,decode(player,holder,bytes),bytes));
        }
        return new Plan(live,saved,List.copyOf(decoded));
    }
    @SuppressWarnings("unchecked")
    private static Object decode(ServerPlayer player,Holder<SkillDataKey<?>> holder,byte[] bytes)throws IOException{
        var key=(SkillDataKey<Object>)holder.value();
        var input=new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes),player.registryAccess());
        var check=new RegistryFriendlyByteBuf(Unpooled.buffer(32,8192),player.registryAccess());
        try{
            Object value=key.decode(input);
            if(input.isReadable()||!(value instanceof Integer||value instanceof Boolean||value instanceof Float))
                throw new IOException("unsupported native key");
            key.encode(check,value);byte[] again=new byte[check.readableBytes()];check.getBytes(check.readerIndex(),again);
            if(!Arrays.equals(bytes,again))throw new IOException("noncanonical key");
            return value;
        }finally{input.release();check.release();}
    }
}

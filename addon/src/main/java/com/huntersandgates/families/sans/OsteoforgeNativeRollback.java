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
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.server.SPHandleSkillData;
import yesman.epicfight.network.server.SPSetSkillContainerValue;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/**
 * Immediate native rollback for a failed form change. No manifestation, mana
 * authority, inventory mutation or dormant-form restoration is supplied here.
 * The native equipment owner must retire a source on RETIRE_REQUIRED.
 */
public final class OsteoforgeNativeRollback {
    public enum Result { RESTORED, DENIED, RETIRE_REQUIRED }
    /** Opaque, single-use, same-server-tick evidence, never serialized or client supplied. */
    public static final class Token {
        private final ServerPlayer owner;
        private final ServerLevel level;
        private final UUID session;
        private final long tick;
        private final int selected;
        private final ItemStack item;
        private final OsteoforgeNativeForms.Form form;
        private final OsteoforgeSwitchLedger.Snapshot snapshot;
        private final OsteoforgeStateCodec.State state;
        private boolean used;
        private Token(ServerPlayer owner,OsteoforgeNativeForms.Form form,OsteoforgeSwitchLedger.Snapshot snapshot,OsteoforgeStateCodec.State state){
            this.owner=owner;this.level=owner.serverLevel();this.session=PowerCombat.castSession(owner);
            this.tick=level.getGameTime();this.selected=owner.getInventory().selected;this.item=owner.getMainHandItem().copy();
            this.form=form;this.snapshot=snapshot;this.state=state;
        }
    }
    private OsteoforgeNativeRollback(){}
    public static Optional<Token> begin(ServerPlayer player,OsteoforgeNativeForms.Form form){
        if(form==null||!OsteoforgeNativeSwitchWindow.ready(player))return Optional.empty();
        var observed=OsteoforgeNativeSnapshot.capture(player,form);
        if(observed.isEmpty())return Optional.empty();
        var snapshot=observed.get().snapshot();
        if(snapshot.tick()!=player.serverLevel().getGameTime())return Optional.empty();
        return OsteoforgeStateCodec.decode(snapshot.payload(),form.itemId().toString())
                .filter(OsteoforgeStateCodec.State::idle).map(state->new Token(player,form,snapshot,state));
    }
    /** The paid controller alone may authorize a previously captured form's aged state. */
    static Result restoreDormant(ServerPlayer player,OsteoforgeManifestation source,OsteoforgeSwitchLedger.Snapshot target){
        if(source==null||target==null||!source.authorizesRestore(player,target))return Result.DENIED;
        var form=OsteoforgeNativeForms.Form.valueOf(target.form().name());
        var decoded=OsteoforgeStateCodec.decode(target.payload(),form.itemId().toString());
        if(decoded.isEmpty()||!decoded.get().idle()||target.tick()!=player.serverLevel().getGameTime())return Result.DENIED;
        return restore(player,new Token(player,form,target,decoded.get()));
    }
    private static boolean bound(ServerPlayer player,Token token){
        return player!=null&&token!=null&&player==token.owner&&player.getServer()!=null&&player.getServer().isSameThread()
                &&player.level()==token.level&&token.level.getGameTime()==token.tick
                &&PowerCombat.isCurrentSession(player,token.session)&&player.getInventory().selected==token.selected
                &&ItemStack.matches(token.item,player.getMainHandItem())&&OsteoforgeNativeSwitchWindow.ready(player);
    }
    public static Result restore(ServerPlayer player,Token token){
        if(player==null||token==null||player!=token.owner||player.getServer()==null||!player.getServer().isSameThread()||token.used)
            return Result.DENIED;
        // Even a failed owner attempt cannot replay this token later.
        token.used=true;
        if(!bound(player,token))return Result.DENIED;
        try{return Loaded.restore(player,token);}
        catch(RuntimeException failure){return Result.RETIRE_REQUIRED;}
    }
    private static final class Loaded {
        private record Decoded(Holder<SkillDataKey<?>> holder,Object value,byte[] bytes){}
        private record Plan(SkillContainer container,Optional<OsteoforgeStateCodec.Slot> state,List<Decoded> keys){}
        static Result restore(ServerPlayer player,Token token){
            var current=OsteoforgeNativeSnapshot.capture(player,token.form);
            if(current.isEmpty())return Result.DENIED;
            var currentState=OsteoforgeStateCodec.decode(current.get().snapshot().payload(),token.form.itemId().toString());
            if(currentState.isEmpty()||!currentState.get().idle())return Result.DENIED;
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null)return Result.DENIED;
            final Plan innate,passive;
            try{
                // All skill identities, limits and key codecs are preflighted
                // before the first setter or native packet is issued.
                innate=plan(player,patch.getSkill(SkillSlots.WEAPON_INNATE),token.state.innate());
                passive=plan(player,patch.getSkill(SkillSlots.WEAPON_PASSIVE),token.state.passive());
            }catch(IOException|RuntimeException rejected){return Result.DENIED;}
            if(!bound(player,token)||!sameContainer(player,innate,SkillSlots.WEAPON_INNATE)
                    ||!sameContainer(player,passive,SkillSlots.WEAPON_PASSIVE))return Result.DENIED;
            if(!apply(player,token,innate)||!apply(player,token,passive))return Result.RETIRE_REQUIRED;
            if(!bound(player,token))return Result.RETIRE_REQUIRED;
            var verified=OsteoforgeNativeSnapshot.capture(player,token.form);
            return verified.isPresent()&&verified.get().snapshot().equals(token.snapshot)
                    ?Result.RESTORED:Result.RETIRE_REQUIRED;
        }
        private static boolean sameContainer(ServerPlayer player,Plan plan,yesman.epicfight.skill.SkillSlot slot){
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null||patch.getSkill(slot)!=plan.container())return false;
            return matches(plan.container(),plan.state());
        }
        private static boolean matches(SkillContainer container,Optional<OsteoforgeStateCodec.Slot> saved){
            if(container==null)return false;
            if(saved.isEmpty())return container.getSkill()==null&&container.getDataManager().keySet().isEmpty();
            var state=saved.get();var skill=container.getSkill();
            return skill!=null&&state.skill().equals(skill.getRegistryName().toString())
                    &&!container.isDisabled()&&!container.isActivated()&&container.getRemainDuration()==0
                    &&Float.compare(state.maximum(),container.getMaxResource())==0
                    &&state.stack()<=skill.getMaxStack()&&state.resource()<=state.maximum();
        }
        private static Plan plan(ServerPlayer player,SkillContainer container,Optional<OsteoforgeStateCodec.Slot> saved)throws IOException{
            if(!matches(container,saved))throw new IOException("Native skill or resource bounds changed");
            if(saved.isEmpty())return new Plan(container,saved,List.of());
            var registered=new HashMap<String,Holder<SkillDataKey<?>>>();
            for(var holder:container.getDataManager().keySet()){
                String id=holder.unwrapKey().orElseThrow().location().toString();
                if(registered.put(id,holder)!=null)throw new IOException("Duplicate live key");
            }
            var keys=saved.get().keys();
            if(keys.size()!=registered.size())throw new IOException("Native key schema changed");
            var decoded=new ArrayList<Decoded>();
            for(var key:keys){
                var holder=registered.get(key.id());
                if(holder==null)throw new IOException("Unknown saved native key");
                byte[] bytes=key.bytes();
                decoded.add(new Decoded(holder,decode(player,holder,bytes),bytes));
            }
            return new Plan(container,saved,List.copyOf(decoded));
        }
        @SuppressWarnings("unchecked")
        private static Object decode(ServerPlayer player,Holder<SkillDataKey<?>> holder,byte[] bytes)throws IOException{
            var key=(SkillDataKey<Object>)holder.value();
            var input=new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes),player.registryAccess());
            var check=new RegistryFriendlyByteBuf(Unpooled.buffer(32,8192),player.registryAccess());
            try{
                Object value=key.decode(input);
                if(input.isReadable())throw new IOException("Trailing native key bytes");
                key.encode(check,value);byte[] copy=new byte[check.readableBytes()];check.getBytes(check.readerIndex(),copy);
                if(!Arrays.equals(bytes,copy))throw new IOException("Native key codec mismatch");
                return value;
            }finally{input.release();check.release();}
        }
        private static boolean apply(ServerPlayer player,Token token,Plan plan){
            var container=plan.container();
            if(!bound(player,token)||!sameContainer(player,plan,container.getSlot()))return false;
            if(plan.state().isEmpty())return true;
            var state=plan.state().get();var slot=container.getSlot();int id=player.getId();
            // Native consumption setters can affect stacks. Restore the stack,
            // then resource, then reconcile stack through the native API.
            if(container.getStack()!=state.stack())Skill.setSkillStackSynchronize(container,state.stack());
            if(Float.compare(container.getResource(),state.resource())!=0)
                Skill.setSkillConsumptionSynchronize(container,state.resource());
            if(container.getStack()!=state.stack())Skill.setSkillStackSynchronize(container,state.stack());
            if(!bound(player,token)||!sameContainer(player,plan,slot)
                    ||Float.compare(container.getResource(),state.resource())!=0||container.getStack()!=state.stack())return false;
            if(container.getReplaceCooldown()!=state.replacementCooldown()){
                container.setReplaceCooldown(state.replacementCooldown());
                if(container.getReplaceCooldown()!=state.replacementCooldown())return false;
                EpicFightNetworkManager.sendToPlayer(SPSetSkillContainerValue.replaceCooldown(slot,state.replacementCooldown(),id),player);
            }
            for(var key:plan.keys()){
                if(!bound(player,token)||!sameContainer(player,plan,slot)
                        ||!container.getDataManager().hasData(key.holder()))return false;
                // Decode made independent mutable objects. Do not transfer the
                // native map or keep pointers to another form's data.
                container.getDataManager().setDataRawtype(key.holder(),key.value());
                var packet=new SPHandleSkillData(SPHandleSkillData.WorkType.MODIFY,slot,id,key.holder(),key.bytes());
                EpicFightNetworkManager.sendToPlayer(packet,player);
                if(key.holder().value().syncronizeToRemotePlayers())
                    EpicFightNetworkManager.sendToAllPlayerTrackingThisEntity(packet,player);
            }
            return true;
        }
    }
}

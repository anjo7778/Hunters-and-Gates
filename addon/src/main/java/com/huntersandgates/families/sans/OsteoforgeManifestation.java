package com.huntersandgates.families.sans;

import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.mixin.OsteoforgeEquipmentUpdateAccessor;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.HunterMana;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

import static com.huntersandgates.families.sans.OsteoforgeSkillRules.*;

/** One funded, owner-bound native equipment controller. No weapon is issued by its commands. */
public final class OsteoforgeManifestation extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> VISUAL=SynchedEntityData.defineId(OsteoforgeManifestation.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> HELD_VISUAL=SynchedEntityData.defineId(OsteoforgeManifestation.class,EntityDataSerializers.COMPOUND_TAG);
    private static final Map<ServerPlayer,OsteoforgeManifestation> OWNERS=new IdentityHashMap<>();
    public record Request(UUID owner,UUID source,long generation,OsteoforgeNativeForms.Form form){}
    private FamilyExecution execution;
    private ServerPlayer owner;
    private int originalSlot,price;
    private ItemStack displaced,installed;
    private Vec3 origin,floor;
    private boolean closing,held,substituting;
    private long morphStart=-1,nextRequest;
    private final EnumMap<OsteoforgeSwitchLedger.Form,OsteoforgeSwitchLedger.Snapshot> baseline=new EnumMap<>(OsteoforgeSwitchLedger.Form.class);
    private OsteoforgeSwitchLedger ledger;
    private final OsteoforgeSwitchLedger.StaffProvider staffProvider=OsteoforgeNativeForms.admittedStaffProvider();
    private OsteoforgeWukongProjection.Rules wukongRules;
    private String staffPreviousDodge;
    private OsteoforgeSwitchLedger.Snapshot restoreAuthorization;
    private OsteoforgeEquipmentEscrow.Recovery recovery=OsteoforgeEquipmentEscrow.Recovery.NONE;

    public OsteoforgeManifestation(EntityType<? extends LeasedFamilyController> type,Level level){super(type,level);}
    @Override protected boolean sustainedLifetime(){return true;}
    // The equipped weapon belongs to its owner. Apply the existing same-level
    // follow hook before range validation, including after an ordinary Shortcut.
    @Override protected boolean followsOwner(){return true;}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){
        builder.define(VISUAL,new CompoundTag());
        builder.define(HELD_VISUAL,new CompoundTag());
    }
    public CompoundTag visualFrame(){return entityData.get(VISUAL).copy();}
    /** Read-only synchronized appearance. Never authorizes gameplay or equipment. */
    public CompoundTag heldVisualFrame(){return entityData.get(HELD_VISUAL).copy();}
    public boolean presentsHeld(Request request){
        if(request==null||request.form()==null||request.owner()==null||!renderAdmitted()||!getUUID().equals(request.source()))return false;
        var frame=entityData.get(HELD_VISUAL);
        return frame.hasUUID("owner")&&frame.getUUID("owner").equals(request.owner())
                &&frame.getLong("generation")>0&&frame.getLong("generation")==request.generation()
                &&frame.getString("form").equals(request.form().name());
    }
    private void publishHeldVisual(){
        if(!manifested()){entityData.set(HELD_VISUAL,new CompoundTag());return;}
        var frame=new CompoundTag();
        frame.putUUID("owner",owner.getUUID());frame.putLong("generation",ledger.generation());
        frame.putString("form",nativeForm(ledger.active()).name());
        frame.putString("palette",AppearanceProfiles.snapshotForCast(owner).encode());
        entityData.set(HELD_VISUAL,frame);
    }
    private static boolean thread(ServerPlayer p){return p!=null&&p.getServer()!=null&&p.getServer().isSameThread();}
    public static Optional<OsteoforgeManifestation> current(ServerPlayer p){
        if(!thread(p))return Optional.empty();var source=OWNERS.get(p);
        return source!=null&&!source.closing&&!source.isRemoved()?Optional.of(source):Optional.empty();
    }
    private static boolean eligible(ServerPlayer p){
        return thread(p)&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&p.containerMenu==p.inventoryMenu
                &&NativeHunterAccess.level(p)>=SansQualification.effectiveLevel(p,OsteoforgeSkillRules.LEVEL)
                &&PowerCombat.eligible(p,PowerFamily.SANS)&&!HunterMana.isFree(p)
                &&OsteoforgeNativeSwitchWindow.ready(p);
    }
    static boolean canAdmit(ServerPlayer p){
        return eligible(p)&&OWNERS.size()<64&&current(p).isEmpty()&&!p.hasData(OsteoforgeEquipmentEscrow.STATE)
                &&!OsteoforgeEquipmentEscrow.marked(p.getMainHandItem())
                &&!OsteoforgeEquipmentEscrow.marked(p.getOffhandItem())
                &&ColossusSkillRules.affordable(HunterMana.current(p),price(HunterMana.maximum(p)));
    }
    @Override protected boolean initialize(FamilyExecution e){
        if(!(e.actor() instanceof ServerPlayer p)||!ID.equals(e.abilityId())||!canAdmit(p))return false;
        owner=p;execution=e;originalSlot=p.getInventory().selected;displaced=p.getMainHandItem().copy();
        price=price(HunterMana.maximum(p));origin=p.position();
        Vec3 forward=p.getLookAngle().multiply(1,0,1).normalize();if(forward.lengthSqr()<.5)forward=new Vec3(0,0,1);
        Vec3 ground=origin.add(forward.scale(1.6));
        floor=PowerTargets.standable(p,ground)?ground.add(0,.08,0):p.getEyePosition().add(forward.scale(1.1));
        // Prove that the complete displaced stack can be journaled before payment.
        try{OsteoforgeEquipmentEscrow.prepared(p,getUUID(),originalSlot,displaced);}
        catch(RuntimeException invalid){return false;}
        return OWNERS.putIfAbsent(p,this)==null;
    }
    private boolean reserved(){return owner!=null&&OWNERS.get(owner)==this&&!closing&&!isRemoved();}
    private boolean originalStillHeld(){
        return reserved()&&owner.level()==level()&&owner.getInventory().selected==originalSlot
                &&owner.containerMenu==owner.inventoryMenu&&!owner.hasData(OsteoforgeEquipmentEscrow.STATE)
                &&ItemStack.matches(displaced,owner.getMainHandItem());
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){
        return originalStillHeld()&&eligible(owner)&&origin.distanceToSqr(owner.position())<=.25
                &&price==price(HunterMana.maximum(owner));
    }
    private boolean paid(){return reserved()&&!HunterMana.isFree(owner)&&fundedActive()&&leaseValid()&&committedPlayerMana()==price&&price>0;}
    public boolean manifested(){return held&&paid()&&!substituting&&ledger!=null&&!ledger.retired()
            &&matchesCurrent(ledger.active(),ledger.generation());}
    public long generation(){return ledger==null?0:ledger.generation();}
    /** The original staff provider is fixed for this entire paid source. */
    public OsteoforgeSwitchLedger.StaffProvider staffProvider(){return staffProvider;}
    public ResourceLocation nativeItemId(OsteoforgeNativeForms.Form form){return OsteoforgeNativeForms.itemId(form,staffProvider);}
    public Optional<OsteoforgeNativeForms.Form> form(){return manifested()?Optional.of(nativeForm(ledger.active())):Optional.empty();}
    private static OsteoforgeNativeForms.Form nativeForm(OsteoforgeSwitchLedger.Form form){return OsteoforgeNativeForms.Form.valueOf(form.name());}
    private boolean wukong(OsteoforgeSwitchLedger.Form form){
        return form==OsteoforgeSwitchLedger.Form.STAFF&&staffProvider==OsteoforgeSwitchLedger.StaffProvider.JINGUBANG;
    }
    private ItemStack weapon(ServerPlayer owner,UUID source,OsteoforgeSwitchLedger.Form form,long generation){
        var nativeForm=nativeForm(form);
        ItemStack stack=new ItemStack(OsteoforgeNativeForms.resolve(nativeForm,staffProvider).orElseThrow());
        var custom=stack.get(DataComponents.CUSTOM_DATA);
        var data=custom==null?new CompoundTag():custom.copyTag();
        var marker=new CompoundTag();marker.putUUID("owner",owner.getUUID());marker.putUUID("source",source);
        marker.putLong("generation",generation);marker.putString("form",form.name());
        marker.putString("staff_provider",staffProvider.name());
        data.put(OsteoforgeEquipmentEscrow.MARKER,marker);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        stack.set(DataComponents.UNBREAKABLE,new Unbreakable(false));
        stack.set(DataComponents.CUSTOM_NAME,Component.literal(nativeForm.displayName()));return stack;
    }
    public static Optional<Request> request(ItemStack item){
        if(item==null||item.isEmpty()||item.getCount()!=1)return Optional.empty();
        var custom=item.get(DataComponents.CUSTOM_DATA);if(custom==null)return Optional.empty();
        var data=custom.copyTag().getCompound(OsteoforgeEquipmentEscrow.MARKER);
        try{
            if(!data.hasUUID("owner")||!data.hasUUID("source")||data.getLong("generation")<1)return Optional.empty();
            var form=OsteoforgeNativeForms.Form.valueOf(data.getString("form"));
            if(!OsteoforgeNativeForms.resolve(form,markedProvider(data)).filter(item::is).isPresent())return Optional.empty();
            return Optional.of(new Request(data.getUUID("owner"),data.getUUID("source"),data.getLong("generation"),form));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
    private static OsteoforgeSwitchLedger.StaffProvider markedProvider(CompoundTag marker){
        // Existing WoM markers predate provider selection and remain readable for recovery.
        return marker.contains("staff_provider")?OsteoforgeSwitchLedger.StaffProvider.valueOf(marker.getString("staff_provider"))
                :OsteoforgeSwitchLedger.StaffProvider.WOM;
    }
    private boolean matchesCurrent(OsteoforgeSwitchLedger.Form form,long generation){
        if(!reserved()||owner.level()!=level()||owner.getInventory().selected!=originalSlot||owner.containerMenu!=owner.inventoryMenu
                ||!OsteoforgeEquipmentEscrow.heldBy(owner,getUUID(),originalSlot))return false;
        var hand=owner.getMainHandItem();
        if(installed==null||!(wukong(form)?OsteoforgeWukongHandoff.matches(installed,hand):ItemStack.matches(installed,hand))
                ||request(hand).filter(r->r.owner().equals(owner.getUUID())&&r.source().equals(getUUID())
                    &&r.generation()==generation&&r.form()==nativeForm(form)).isEmpty())return false;
        var custom=hand.get(DataComponents.CUSTOM_DATA);
        try{if(custom==null||markedProvider(custom.copyTag().getCompound(OsteoforgeEquipmentEscrow.MARKER))!=staffProvider)return false;}
        catch(RuntimeException invalid){return false;}
        for(int i=0;i<owner.getInventory().getContainerSize();i++)
            if(i!=originalSlot&&OsteoforgeEquipmentEscrow.marked(owner.getInventory().getItem(i)))return false;
        return !OsteoforgeEquipmentEscrow.marked(owner.containerMenu.getCarried());
    }
    private void updateEquipment(ItemStack stack){
        owner.getInventory().setItem(originalSlot,stack);installed=stack.copy();
        ((OsteoforgeEquipmentUpdateAccessor)owner).huntersgates$detectEquipmentUpdates();
        owner.getInventory().setChanged();owner.inventoryMenu.broadcastChanges();
    }
    private boolean handoff(){
        if(!paid()||!originalStillHeld()||!eligible(owner))return false;
        substituting=true;
        try{
            var journal=OsteoforgeEquipmentEscrow.prepared(owner,getUUID(),originalSlot,displaced);
            owner.setData(OsteoforgeEquipmentEscrow.STATE,journal);
            updateEquipment(weapon(owner,getUUID(),OsteoforgeSwitchLedger.Form.SPEAR,1));
            if(!paid()||!OsteoforgeEquipmentEscrow.commitHeld(owner,getUUID(),originalSlot))return false;
            var state=OsteoforgeNativeSnapshot.capture(owner,OsteoforgeNativeForms.Form.SPEAR);
            if(state.isEmpty()||OsteoforgeStateCodec.decode(state.get().snapshot().payload(),"wom:agony").filter(OsteoforgeStateCodec.State::idle).isEmpty())return false;
            baseline.put(OsteoforgeSwitchLedger.Form.SPEAR,state.get().snapshot());
            ledger=new OsteoforgeSwitchLedger(owner.getUUID(),getUUID(),OsteoforgeSwitchLedger.Form.SPEAR,level().getGameTime(),staffProvider);
            held=true;
            return matchesCurrent(ledger.active(),ledger.generation());
        }finally{substituting=false;}
    }
    @Override protected void serverTick(FamilyExecution e,int age){
        if(!paid()||owner.level()!=level()||owner.isSpectator()){discard();return;}
        setPos(owner.position());
        if(!held){
            if(!originalStillHeld()||origin.distanceToSqr(owner.position())>.25||!eligible(owner)){discard();return;}
            if(age==1){
                present("summon",0,0,level().getGameTime(),SUMMON);
                SansCastMotions.startScoped(owner,com.huntersandgates.platform.PowerCatalog.get().abilities().get(ID),e.lease(),SansCastGesture.RAISE);
            }
            if(age>=SUMMON){
                try{if(!handoff()){discard();return;}}
                catch(RuntimeException failure){discard();return;}
                entityData.set(VISUAL,new CompoundTag());publishHeldVisual();
                owner.displayClientMessage(Component.literal("Osteoforge: Bone Spear manifested"),true);
            }
            return;
        }
        if(!manifested()){discard();return;}
        if(morphStart>=0){
            if(!OsteoforgeNativeSwitchWindow.ready(owner)){morphStart=-1;entityData.set(VISUAL,new CompoundTag());return;}
            if(level().getGameTime()-morphStart>=MORPH){
                morphStart=-1;
                var previousForm=nativeForm(ledger.active());
                var result=ledger.cycle(owner.getUUID(),getUUID(),ledger.generation(),level().getGameTime(),new NativePort());
                entityData.set(VISUAL,new CompoundTag());
                if(result==OsteoforgeSwitchLedger.Result.RETIRE_REQUIRED){discard();return;}
                publishHeldVisual();
                if(result==OsteoforgeSwitchLedger.Result.SWITCHED&&manifested())
                    OsteoforgeNativeEvidence.switched(owner,previousForm,nativeForm(ledger.active()),getUUID(),ledger.generation());
                owner.displayClientMessage(Component.literal(result==OsteoforgeSwitchLedger.Result.SWITCHED
                        ?"Osteoforge: "+nativeForm(ledger.active()).displayName()
                        :"Osteoforge: native state not safely transferable; previous form retained"),true);
            }
        }
    }
    private void present(String phase,int from,int to,long start,int duration){
        var frame=new CompoundTag();frame.putString("phase",phase);frame.putInt("from",from);frame.putInt("to",to);
        frame.putLong("start",start);frame.putInt("duration",duration);frame.putInt("owner",owner.getId());
        frame.putUUID("owner_uuid",owner.getUUID());frame.putLong("generation",ledger==null?0:ledger.generation());
        frame.putDouble("x",floor.x);frame.putDouble("y",floor.y);frame.putDouble("z",floor.z);
        frame.putBoolean("left",owner.getMainArm()==HumanoidArm.LEFT);
        frame.putString("palette",AppearanceProfiles.snapshotForCast(owner).encode());entityData.set(VISUAL,frame);
    }
    public boolean cycle(ServerPlayer requester,UUID source,long generation){
        if(requester!=owner||!getUUID().equals(source)||!manifested()||generation!=ledger.generation()
                ||morphStart>=0||level().getGameTime()<nextRequest||!OsteoforgeNativeSwitchWindow.ready(owner))return false;
        morphStart=level().getGameTime();nextRequest=morphStart+MORPH+4;
        present("morph",ledger.active().ordinal(),ledger.active().next().ordinal(),morphStart,MORPH);return true;
    }
    public boolean dismiss(ServerPlayer requester,UUID source,long generation){
        if(requester!=owner||!getUUID().equals(source)||!manifested()||generation!=ledger.generation()
                ||morphStart>=0||!OsteoforgeNativeSwitchWindow.ready(owner))return false;
        discard();return true;
    }
    boolean authorizesRestore(ServerPlayer requester,OsteoforgeSwitchLedger.Snapshot target){
        return requester==owner&&paid()&&substituting&&target!=null&&target==restoreAuthorization;
    }
    private final class NativePort implements OsteoforgeSwitchLedger.Port {
        private OsteoforgeNativeRollback.Token rollback;
        private ItemStack outgoingItem;
        private OsteoforgeSwitchLedger.Snapshot outgoingState,expectedState;
        private String outgoingDodge;
        @Override public boolean ownsPaidSource(UUID who,UUID source,long generation,OsteoforgeSwitchLedger.Form active){
            return paid()&&who.equals(owner.getUUID())&&source.equals(getUUID())&&generation==ledger.generation()
                    &&matchesCurrent(active,active==ledger.active()?generation:generation+1);
        }
        @Override public boolean safeToSwitch(){return paid()&&OsteoforgeNativeSwitchWindow.ready(owner);}
        @Override public String provider(OsteoforgeSwitchLedger.Form form){return nativeItemId(nativeForm(form)).toString();}
        private Optional<OsteoforgeSwitchLedger.Snapshot> read(OsteoforgeSwitchLedger.Form form,long now){
            if(wukong(form)){
                if(wukongRules==null||!wukongRules.equals(OsteoforgeWukongNativeRestore.rules(owner).orElse(null)))return Optional.empty();
                return OsteoforgeWukongHandoff.capture(owner,now,wukongRules);
            }
            return OsteoforgeNativeSnapshot.capture(owner,nativeForm(form)).map(OsteoforgeNativeSnapshot.Readout::snapshot)
                    .filter(state->state.tick()==now);
        }
        @Override public Optional<OsteoforgeSwitchLedger.Snapshot> capture(OsteoforgeSwitchLedger.Form form,long now){
            var before=read(form,now);
            if(before.isEmpty())return Optional.empty();
            // Never leave a form whose changed native fields lack a reviewed
            // dormant projection. This is checked before any equipment mutation.
            var captured=before.get();
            if(wukong(form)){
                var state=OsteoforgeWukongState.decode(captured.payload(),owner.getUUID());
                if(state.isEmpty())return Optional.empty();
                outgoingDodge=state.get().previousDodge();
            }else{
                var token=OsteoforgeNativeRollback.begin(owner,nativeForm(form));
                if(token.isEmpty()||OsteoforgeDormantState.project(owner,captured,baseline.get(form),captured,now).isEmpty())return Optional.empty();
                rollback=token.get();outgoingDodge=OsteoforgeWukongHandoff.dodgeIdentity(owner);
                if(staffProvider==OsteoforgeSwitchLedger.StaffProvider.JINGUBANG
                        &&(outgoingDodge.isEmpty()||outgoingDodge.equals("wukong:dodge")))return Optional.empty();
            }
            outgoingItem=owner.getMainHandItem().copy();outgoingState=captured;
            return Optional.of(outgoingState);
        }
        @Override public boolean replaceAndRestore(OsteoforgeSwitchLedger.Form from,OsteoforgeSwitchLedger.Form to,Optional<OsteoforgeSwitchLedger.Snapshot> previous,long now){
            if(outgoingState==null||!paid())return false;
            substituting=true;
            try{
                updateEquipment(weapon(owner,getUUID(),to,ledger.generation()+1));
                if(wukong(from)&&!releaseStaffDodge(outgoingDodge))return false;
                if(wukong(to)){
                    // Remember the native identity before the provider acquires its temporary dodge.
                    staffPreviousDodge=outgoingDodge;
                    if(!OsteoforgeWukongHandoff.initializeHeld(owner))return false;
                    var rules=OsteoforgeWukongNativeRestore.rules(owner);
                    if(rules.isEmpty())return false;
                    if(wukongRules==null)wukongRules=rules.get();
                    else if(!wukongRules.equals(rules.get()))return false;
                }
                var read=read(to,now);
                if(read.isEmpty()||!matchesCurrent(to,ledger.generation()+1))return false;
                var live=read.get();
                if(previous.isEmpty()){
                    if(!wukong(to)&&OsteoforgeStateCodec.decode(live.payload(),live.provider()).filter(OsteoforgeStateCodec.State::idle).isEmpty())return false;
                    baseline.putIfAbsent(to,live);expectedState=live;return true;
                }
                var projected=wukong(to)?projectWukong(previous.get(),now)
                        :OsteoforgeDormantState.project(owner,previous.get(),baseline.get(to),live,now);
                if(projected.isEmpty())return false;
                restoreAuthorization=projected.get();expectedState=restoreAuthorization;
                if(wukong(to)){
                    if(OsteoforgeWukongNativeRestore.restoreAuthorized(owner,OsteoforgeManifestation.this,restoreAuthorization,wukongRules)
                            !=OsteoforgeWukongRestoreTransaction.Result.RESTORED)return false;
                }else if(OsteoforgeNativeRollback.restoreDormant(owner,OsteoforgeManifestation.this,restoreAuthorization)
                        !=OsteoforgeNativeRollback.Result.RESTORED)return false;
                var patch=EpicFightCapabilities.getServerPlayerPatch(owner);
                if(patch==null)return false;
                patch.modifyLivingMotionByCurrentItem();
                return true;
            }finally{restoreAuthorization=null;substituting=false;}
        }
        private Optional<OsteoforgeSwitchLedger.Snapshot> projectWukong(OsteoforgeSwitchLedger.Snapshot saved,long now){
            if(saved.form()!=OsteoforgeSwitchLedger.Form.STAFF||!OsteoforgeWukongState.ITEM.equals(saved.provider()))return Optional.empty();
            return OsteoforgeWukongState.decode(saved.payload(),owner.getUUID())
                    .filter(state->state.capturedTick()==saved.tick())
                    .flatMap(state->OsteoforgeWukongProjection.project(state,now,wukongRules))
                    .flatMap(OsteoforgeWukongState::encode)
                    .map(bytes->new OsteoforgeSwitchLedger.Snapshot(saved.form(),saved.provider(),now,bytes));
        }
        @Override public boolean verify(OsteoforgeSwitchLedger.Form expected,Optional<OsteoforgeSwitchLedger.Snapshot> previous,long now){
            return paid()&&matchesCurrent(expected,ledger.generation()+1)
                    &&expectedState!=null&&read(expected,now).filter(expectedState::equals).isPresent();
        }
        @Override public boolean rollback(OsteoforgeSwitchLedger.Form from,OsteoforgeSwitchLedger.Snapshot saved,long now){
            if(!paid()||saved!=outgoingState||outgoingItem==null)return false;
            substituting=true;
            try{
                updateEquipment(outgoingItem.copy());
                if(wukong(from)){
                    staffPreviousDodge=outgoingDodge;
                    if(!OsteoforgeWukongHandoff.initializeHeld(owner))return false;
                    restoreAuthorization=saved;
                    if(OsteoforgeWukongNativeRestore.restoreAuthorized(owner,OsteoforgeManifestation.this,saved,wukongRules)
                            !=OsteoforgeWukongRestoreTransaction.Result.RESTORED)return false;
                }else{
                    if(staffPreviousDodge!=null&&!releaseStaffDodge(outgoingDodge))return false;
                    if(rollback==null||OsteoforgeNativeRollback.restore(owner,rollback)!=OsteoforgeNativeRollback.Result.RESTORED)return false;
                }
                return paid()&&matchesCurrent(from,ledger.generation())&&read(from,now).filter(saved::equals).isPresent();
            }finally{restoreAuthorization=null;substituting=false;}
        }
    }
    private boolean releaseStaffDodge(String previous){
        if(!OsteoforgeWukongHandoff.releaseDodge(owner,previous))return false;
        staffPreviousDodge=null;return true;
    }
    /** Forced recovery is for lifecycle teardown; never called as a free attack cancel. */
    static Optional<OsteoforgeEquipmentEscrow.Recovery> retireForRecovery(ServerPlayer p){
        if(!thread(p))return Optional.empty();
        var source=OWNERS.get(p);if(source==null)return Optional.empty();
        source.discard();return Optional.of(source.recovery);
    }
    @Override protected void cleanup(FamilyExecution e){
        closing=true;entityData.set(VISUAL,new CompoundTag());entityData.set(HELD_VISUAL,new CompoundTag());
        if(ledger!=null&&!ledger.retired())ledger.retire();
        if(owner!=null&&OWNERS.remove(owner,this)){
            if(owner.hasData(OsteoforgeEquipmentEscrow.STATE)){
                recovery=OsteoforgeEquipmentEscrow.recoverRetired(owner);
                if(owner.isAlive()&&!owner.isRemoved())
                    ((OsteoforgeEquipmentUpdateAccessor)owner).huntersgates$detectEquipmentUpdates();
                if(staffPreviousDodge!=null&&!OsteoforgeWukongHandoff.isStaff(owner.getMainHandItem()))
                    releaseStaffDodge(staffPreviousDodge);
            }
        }
    }
}

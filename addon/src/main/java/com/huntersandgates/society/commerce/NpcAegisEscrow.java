package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.ArtifactActivation;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.equipment.UniqueAegisService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Single world-unique lineage in the existing real escrow, never ordinary appraised stock. */
final class NpcAegisEscrow {
    static boolean identity(MinecraftServer server,HunterSocietySavedData data,Owner owner){
        if(owner==null||owner.kind()==Kind.GUILD)return false;
        return owner.kind()==Kind.PLAYER?data.getHunterProfile(owner.id())==null
            :data.getHunterProfile(owner.id())!=null&&data.getPlayerProfile(owner.id())==null
                &&server.getPlayerList().getPlayer(owner.id())==null;
    }
    private static ItemStack read(MinecraftServer server,Lot lot){
        return lot.stack.isEmpty()?ItemStack.EMPTY:ItemStack.parseOptional(server.registryAccess(),lot.stack);
    }
    static boolean authentic(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Lot lot){
        return lot!=null&&lot.uniqueAegis&&state.lots.get(lot.id)==lot&&lot.status!=LotStatus.CLAIMED
            &&lot.status!=LotStatus.REFINING&&!lot.equipped&&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null
            &&identity(server,data,lot.owner)&&state.lots.values().stream().filter(l->l.uniqueAegis&&l.status!=LotStatus.CLAIMED).count()==1
            &&UniqueAegisService.authorized(UniqueAegisLedger.get(server).current().orElse(null),lot.owner.id(),read(server,lot));
    }
    private static ArtifactActivation.Access access(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Lot lot){
        Owner owner=lot.owner;LotStatus status=lot.status;
        return new ArtifactActivation.Access(){
            public ItemStack read(){return NpcAegisEscrow.read(server,lot);}
            public boolean replace(ItemStack expected,ItemStack replacement){
                if(state.lots.get(lot.id)!=lot||!lot.owner.equals(owner)||lot.status!=status||!lot.uniqueAegis
                        ||!ItemStack.matches(read(),expected)||replacement.isEmpty())return false;
                lot.stack=(CompoundTag)replacement.save(server.registryAccess());
                state.changed();data.setDirty();return ItemStack.matches(read(),replacement);
            }
        };
    }
    static boolean rotateLot(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Lot lot,Owner next){
        if(!authentic(server,data,state,lot)||!identity(server,data,next))return false;
        return UniqueAegisService.rotateCustody(server,lot.owner.id(),next.id(),access(server,data,state,lot))
            ==ArtifactActivation.Result.ACTIVATED;
    }
    private static HunterEntity loaded(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile profile){
        if(profile==null||profile.presenceEntityId==null||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested)return null;
        for(var level:server.getAllLevels()){
            var entity=level.getEntity(profile.presenceEntityId);
            if(entity instanceof HunterEntity hunter&&NpcArtifactUse.eligible(hunter)&&!hunter.isNoAi()
                    &&HunterPresenceManager.profileFor(data,hunter)==profile)return hunter;
        }
        return null;
    }
    private static Lot necklace(CommerceState state,Owner owner){
        return state.lots.values().stream().filter(l->l.status==LotStatus.STORED&&l.owner.equals(owner)
            &&l.accessorySlot.equals("necklace")).findFirst().orElse(null);
    }
    static boolean wantsPurchase(MinecraftServer server,HunterSocietySavedData data,CommerceState state,SocietyHunterProfile profile,Lot lot){
        var owner=Owner.hunter(profile.hunterId);
        return authentic(server,data,state,lot)&&identity(server,data,owner)&&loaded(server,data,profile)!=null
            &&necklace(state,owner)==null;
    }
    static boolean shouldRelist(MinecraftServer server,HunterSocietySavedData data,CommerceState state,SocietyHunterProfile profile,Lot lot,long cycle){
        long held=Math.max(lot.ownedSinceCycle,lot.endsCycle);
        return authentic(server,data,state,lot)&&lot.status==LotStatus.STORED&&lot.uniqueLastPaid>0
            &&lot.accessorySlot.isEmpty()&&necklace(state,lot.owner)!=null&&CommerceService.canWork(server,profile)
            &&loaded(server,data,profile)!=null&&cycle>=held&&cycle-held>=7&&cycle<=Long.MAX_VALUE-3
            &&(lot.stockCountry<0||lot.stockCountry==RegionalFreightService.residence(server,lot.owner));
    }
    static boolean activate(HunterEntity hunter,HunterSocietySavedData data,CommerceState state,SocietyHunterProfile profile,LivingEntity target,long now){
        if(hunter.getHealth()>hunter.getMaxHealth()*.5F||hunter.getAbsorptionAmount()>0
                ||hunter.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION)
                ||!NpcArtifactCombat.validTarget(hunter,target)||hunter.distanceToSqr(target)>25)return false;
        var server=hunter.getServer();var owner=Owner.hunter(profile.hunterId);
        var lot=state.lots.values().stream().filter(l->l.uniqueAegis&&l.status==LotStatus.STORED&&l.owner.equals(owner)).findFirst().orElse(null);
        if(lot==null||!authentic(server,data,state,lot)||now<UniqueAegisLedger.get(server).current().orElseThrow().readyAt()
                ||lot.stockCountry>=0&&lot.stockCountry!=RegionalFreightService.residence(server,owner))return false;
        var occupied=necklace(state,owner);
        if(occupied!=null&&occupied!=lot)return false;
        if(!lot.accessorySlot.isEmpty()&&!lot.accessorySlot.equals("necklace"))return false;
        var outcome=UniqueAegisService.activateNpc(hunter,owner.id(),access(server,data,state,lot),
            actor->actor==hunter&&loaded(server,data,profile)==hunter&&lot.status==LotStatus.STORED
                &&lot.owner.equals(owner)&&state.lots.get(lot.id)==lot
                &&(necklace(state,owner)==null||necklace(state,owner)==lot)
                &&NpcArtifactCombat.validTarget(hunter,target));
        if(outcome!=ArtifactActivation.Result.ACTIVATED)return false;
        if(lot.accessorySlot.isEmpty()){lot.accessorySlot="necklace";lot.accessorySelectedAt=now;state.changed();data.setDirty();}
        return true;
    }
    private NpcAegisEscrow(){}
}

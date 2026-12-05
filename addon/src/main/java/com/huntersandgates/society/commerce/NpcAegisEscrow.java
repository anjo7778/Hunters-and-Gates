package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.ArtifactActivation;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.NativeAegisHistory;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.equipment.UniqueAegisService;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Single world-unique lineage in the existing real escrow, never ordinary appraised stock. */
public final class NpcAegisEscrow {
    private static final String FRAME_PURCHASE="huntersgates:aegis_frame_purchase";
    static boolean identity(MinecraftServer server,HunterSocietySavedData data,Owner owner){
        if(owner==null||owner.kind()==Kind.GUILD)return false;
        return owner.kind()==Kind.PLAYER?data.getHunterProfile(owner.id())==null
            :owner.kind()==Kind.HUNTER&&data.getHunterProfile(owner.id())!=null&&data.getPlayerProfile(owner.id())==null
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
    private static boolean originalStored(Lot lot,Owner owner){
        return lot!=null&&lot.owner.equals(owner)&&lot.status==LotStatus.STORED&&!lot.uniqueAegis&&!lot.equipped
            &&lot.bidder==null&&!lot.stack.isEmpty()
            &&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null&&lot.accessorySlot.isEmpty()
            &&!lot.dutyArmament&&lot.dungeonMaterialSource==null&&lot.pressShop.isEmpty()
            &&lot.refining==null&&lot.refiningFor==null&&lot.workshopFor==null;
    }
    /** The actual NPC entity tick observes at most one sole world discovery. */
    public static void tick(HunterEntity hunter){
        if(!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||!NpcArtifactUse.eligible(hunter))return;
        var server=level.getServer();var ledger=UniqueAegisLedger.get(server);
        var discovery=ledger.discovery().orElse(null);
        if(discovery==null||ledger.issued())return;
        var services=SocietyServices.state(server);if(services==null)return;
        var data=HunterSocietySavedData.get(server.overworld());
        var profile=HunterPresenceManager.profileFor(data,hunter);
        if(profile==null||!profile.hunterId.equals(discovery.finder())||!identity(server,data,Owner.hunter(profile.hunterId)))return;
        var state=services.commerce();var owner=Owner.hunter(profile.hunterId);
        var cores=state.lots.values().stream().filter(l->originalStored(l,owner)
            &&NativeAegisDiscovery.authentic(discovery,owner.id(),read(server,l))).toList();
        if(cores.size()>1)return; // Unknown duplicate custody is retained for recovery.
        if(cores.isEmpty()){
            // A native raid body may collect only its own original witnessed
            // ground entity. It never fabricates loot or loads a remote chunk.
            if(NativeAegisDiscovery.npcParty(hunter,discovery.instance())==null)return;
            var drops=level.getEntitiesOfClass(ItemEntity.class,hunter.getBoundingBox().inflate(12),
                drop->owner.id().equals(NativeAegisDiscovery.npcCoreOwner(hunter,drop)));
            if(drops.size()!=1||hunter.getTarget()!=null&&hunter.getTarget().isAlive())return;
            var drop=drops.getFirst();
            if(hunter.distanceToSqr(drop)>4){
                if(hunter.hasLineOfSight(drop))hunter.getNavigation().moveTo(drop,.9);
                return;
            }
            collectCore(hunter,drop);return;
        }
        // Native temporary raid bodies do not claim the canonical home-body
        // lease. Procurement/awakening waits for the real returning presence.
        if(loaded(server,data,profile)!=hunter||!CommerceService.canWork(server,profile))return;
        var core=cores.getFirst();
        var frames=state.lots.values().stream().filter(l->originalStored(l,owner)
            &&read(server,l).is(ArtifactContent.AEGIS_FRAME.get())&&read(server,l).getCount()==1
            &&(l.stockCountry<0||l.stockCountry==RegionalFreightService.residence(server,owner))).toList();
        if(!frames.isEmpty()){
            awaken(hunter,data,state,profile,core,frames.getFirst());return;
        }
        // One funded decision per native day, through the ordinary original-lot
        // auction and native wallet. No frame, material, money or access grant.
        long cycle=data.getSimulationCycle();
        if(cycle<0||cycle<=core.openedCycle||state.lots.values().stream().anyMatch(l->
                l.status==LotStatus.AUCTION&&owner.equals(l.bidder)||l.status==LotStatus.IN_TRANSIT&&owner.equals(l.owner)))return;
        core.openedCycle=cycle;state.changed();data.setDirty();
        for(var offer:java.util.List.copyOf(state.lots.values())){
            if(offer.status!=LotStatus.AUCTION||offer.owner.equals(owner)||cycle>=offer.endsCycle||offer.uniqueAegis
                    ||offer.dutyArmament||offer.dungeonMaterialSource!=null||offer.equipped||!offer.accessorySlot.isEmpty()
                    ||!offer.armorSlot.isEmpty()||offer.armorViewEntity!=null||offer.workshopFor!=null||offer.refining!=null)continue;
            var stack=read(server,offer);
            if(!stack.is(ArtifactContent.AEGIS_FRAME.get())||stack.getCount()!=1)continue;
            long asking=CommerceRules.nextBid(offer.reserve,offer.bid);
            long value=CommerceService.regionalMarketValue(server,data,state,owner,stack,cycle);
            if(asking<1||value<1||asking>CommerceRules.npcBidLimit(profile.marketGold,value,profile.greed))continue;
            if(CommerceService.bidHunter(server,data,state,profile.hunterId,offer.id,asking).ok()){
                // Keep the actual funded bid alongside the sole core until the
                // same original frame arrives. This survives ordinary saves;
                // a lost/outbid offer does not authorize another frame's cost.
                var original=read(server,core);
                CustomData.update(DataComponents.CUSTOM_DATA,original,tag->{
                    var purchase=new CompoundTag();purchase.putUUID("lot",offer.id);
                    purchase.putLong("funded",asking);purchase.putLong("cycle",cycle);tag.put(FRAME_PURCHASE,purchase);
                });
                core.stack=(CompoundTag)original.save(server.registryAccess());state.changed();data.setDirty();return;
            }
        }
    }
    /** Move the sole real delayed drop into the existing saved native escrow. */
    public static boolean collectCore(HunterEntity hunter,ItemEntity drop){
        if(hunter==null||drop==null||!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||drop.hasPickUpDelay()||hunter.distanceToSqr(drop)>4||!hunter.hasLineOfSight(drop)
                ||hunter.getTarget()!=null&&hunter.getTarget().isAlive())return false;
        var ownerId=NativeAegisDiscovery.npcCoreOwner(hunter,drop);if(ownerId==null)return false;
        var server=level.getServer();var services=SocietyServices.state(server);if(services==null)return false;
        var data=HunterSocietySavedData.get(server.overworld());var state=services.commerce();var owner=Owner.hunter(ownerId);
        var ledger=UniqueAegisLedger.get(server);var discovery=ledger.discovery().orElse(null);
        if(ledger.issued()||!identity(server,data,owner)||state.lots.size()>=MAX_LOTS||state.lots.containsKey(drop.getUUID())
                ||state.lots.values().stream().anyMatch(l->l.status!=LotStatus.CLAIMED
                    &&NativeAegisDiscovery.authentic(discovery,ownerId,read(server,l))))return false;
        var original=drop.getItem().copy();
        if(!NativeAegisDiscovery.authentic(discovery,ownerId,original))return false;
        var encoded=(CompoundTag)original.save(server.registryAccess());
        if(encoded.toString().length()>65_536)return false;
        var lot=new Lot(drop.getUUID(),owner,encoded,original.getHoverName().getString(),data.getSimulationCycle());
        lot.stockCountry=RegionalFreightService.residence(server,owner);
        if(!ItemStack.matches(drop.getItem(),original)||!ownerId.equals(NativeAegisDiscovery.npcCoreOwner(hunter,drop)))return false;
        try(var observation=NativeAegisHistory.Society.coreRecovery(hunter,data,state,drop,lot)){
        drop.setItem(ItemStack.EMPTY);drop.discard();
        observation.observe();
        state.lots.put(lot.id,lot);state.changed();data.setDirty();
        var profile=data.getHunterProfile(ownerId);
        profile.addCareerEvent("Recovered the original Aegis Core from a real native God raid encounter.");
        observation.committed();
        return true;
        }
    }
    private static boolean awaken(HunterEntity hunter,HunterSocietySavedData data,CommerceState state,
                                  SocietyHunterProfile profile,Lot core,Lot frame){
        var server=hunter.getServer();var owner=Owner.hunter(profile.hunterId);
        if(core==frame||!originalStored(core,owner)||!originalStored(frame,owner)
                ||state.lots.get(core.id)!=core||state.lots.get(frame.id)!=frame
                ||state.lots.values().stream().anyMatch(l->l.uniqueAegis&&l.status!=LotStatus.CLAIMED))return false;
        try(var observation=NativeAegisHistory.Society.npcRestore(hunter,data,state,profile,core,frame)){
        var access=new UniqueAegisService.AwakeningAccess(){
            public ItemStack frame(){return read(server,frame);}
            public ItemStack core(){return read(server,core);}
            public boolean replace(ItemStack expectedFrame,ItemStack expectedCore,ItemStack restored){
                observation.observe();
                if(loaded(server,data,profile)!=hunter||!originalStored(core,owner)||!originalStored(frame,owner)
                        ||state.lots.get(core.id)!=core||state.lots.get(frame.id)!=frame
                        ||!ItemStack.matches(frame(),expectedFrame)||!ItemStack.matches(core(),expectedCore)
                        ||!UniqueAegisService.authorized(UniqueAegisLedger.get(server).current().orElse(null),owner.id(),restored))return false;
                var encoded=(CompoundTag)restored.save(server.registryAccess());
                if(encoded.toString().length()>65_536)return false;
                long inputCost=frameCost(expectedCore,frame);
                core.stack=new CompoundTag();core.status=LotStatus.CLAIMED;
                frame.stack=encoded;frame.title=restored.getHoverName().getString();frame.uniqueAegis=true;
                if(inputCost>0)frame.reserve=inputCost;
                frame.ownedSinceCycle=data.getSimulationCycle();frame.lastActionCycle=-1;
                observation.observe();
                state.changed();data.setDirty();return true;
            }
        };
        boolean restored=UniqueAegisService.awakenNpc(hunter,owner.id(),access,
            actor->actor==hunter&&loaded(server,data,profile)==hunter&&CommerceService.canWork(server,profile)
                &&state.lots.get(core.id)==core&&state.lots.get(frame.id)==frame)==ArtifactActivation.Result.ACTIVATED;
        if(restored){
            profile.addCareerEvent("Restored the world-unique Eternal Aegis using the original discovered core and owned frame.");
            observation.committed();
        }
        return restored;
        }
    }
    private static long frameCost(ItemStack core,Lot frame){
        var custom=core.get(DataComponents.CUSTOM_DATA);if(custom==null)return 0;
        var root=custom.copyTag();if(!root.contains(FRAME_PURCHASE,Tag.TAG_COMPOUND))return 0;
        var purchase=root.getCompound(FRAME_PURCHASE);
        if(!purchase.hasUUID("lot")||!purchase.getUUID("lot").equals(frame.id)||!purchase.contains("funded",Tag.TAG_LONG)
                ||!purchase.contains("cycle",Tag.TAG_LONG)||purchase.getLong("cycle")<0
                ||frame.ownedSinceCycle<purchase.getLong("cycle"))return 0;
        long paid=purchase.getLong("funded");return paid>0&&paid<=MAX_PRICE?paid:0;
    }
    static boolean wantsPurchase(MinecraftServer server,HunterSocietySavedData data,CommerceState state,SocietyHunterProfile profile,Lot lot){
        var owner=Owner.hunter(profile.hunterId);
        return authentic(server,data,state,lot)&&identity(server,data,owner)&&loaded(server,data,profile)!=null
            &&necklace(state,owner)==null;
    }
    static boolean shouldRelist(MinecraftServer server,HunterSocietySavedData data,CommerceState state,SocietyHunterProfile profile,Lot lot,long cycle){
        long held=Math.max(lot.ownedSinceCycle,lot.endsCycle);
        var actor=loaded(server,data,profile);
        if(!authentic(server,data,state,lot)||lot.status!=LotStatus.STORED||resaleReserve(lot)<=0
                ||!CommerceService.canWork(server,profile)||actor==null||cycle<held||cycle-held<7||cycle>Long.MAX_VALUE-3
                ||lot.stockCountry>=0&&lot.stockCountry!=RegionalFreightService.residence(server,lot.owner))return false;
        if(lot.accessorySlot.isEmpty())return necklace(state,lot.owner)!=null;
        long now=server.overworld().getGameTime();
        if(!lot.accessorySlot.equals("necklace")||necklace(state,lot.owner)!=lot||actor.getTarget()!=null
                ||actor.getAbsorptionAmount()>0||actor.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION)
                ||lot.accessorySelectedAt<0||now<lot.accessorySelectedAt||now-lot.accessorySelectedAt<200)return false;
        boolean alternative=state.lots.values().stream().filter(other->originalStored(other,lot.owner)).anyMatch(other->{
            var item=read(server,other);
            if(CommerceService.marketValue(item,data)<=0||!NpcArtifactUse.retainReserve(server,data,state,profile,other))return false;
            if(item.is(ArtifactContent.GUARDIAN_PENDANT.get()))return ArtifactActivation.Kind.GUARDIAN.remaining(item)>0;
            if(item.is(ArtifactContent.MANA_HEART.get()))return ArtifactActivation.Kind.MANA_HEART.remaining(item)>0;
            return com.huntersandgates.equipment.CatalogArtifactContent.find(item)
                .filter(spec->spec.slot().equals("necklace")&&spec.remaining(item)>0).isPresent();
        });
        if(!alternative)return false;
        // The existing seven-day sale preference may release an idle selection
        // after its ward ends when the owner has a real replacement. The world
        // cooldown remains in the unique ledger through listing and settlement.
        NpcArtifactUse.releaseSelection(lot);state.changed();data.setDirty();return true;
    }
    /** Actual relic resale price, or the first owner's funded original frame cost. */
    static long resaleReserve(Lot lot){return lot.uniqueLastPaid>0?lot.uniqueLastPaid:lot.reserve;}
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

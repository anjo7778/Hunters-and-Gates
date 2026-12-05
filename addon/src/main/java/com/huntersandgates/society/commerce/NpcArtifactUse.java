package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.ArtifactActivation;
import com.huntersandgates.equipment.CatalogArtifactContent;
import com.huntersandgates.equipment.GuardianPendantItem;
import com.huntersandgates.equipment.RegenerationRingItem;
import com.huntersandgates.equipment.PhantomCloakItem;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import com.huntersandgates.equipment.CatalogArtifactEffects;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.mojang.logging.LogUtils;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** NPC accessory decisions use real stored paid reserves; no player Curios inventory or invented mana. */
public final class NpcArtifactUse {
    /** Existing registered item spec is the sole authority for debit and deadline. */
    private record NpcDefinition(ArtifactActivation.Spec spec,CatalogArtifactEffects.Effect effect){
        String key(){return spec.key();}
        int cooldown(){return spec.cooldown();}
        int remaining(ItemStack stack){return spec.remaining(stack);}
        ItemStack spent(ItemStack stack){return spec.spent(stack);}
        boolean manaHeart(){return spec==ArtifactActivation.Kind.MANA_HEART;}
    }
    private record SlotPlan(String slot,Lot displaced){}
    private record Choice(Lot lot,NpcDefinition definition,ItemStack stack,LivingEntity recipient,
                          java.util.List<LivingEntity> summons,Vec3 destination,ScoutReport survey,SlotPlan loadout,double score){}
    // Mirror the reviewed pack accessory layout; no native Curios entity
    // inventory or render copy is created by this logical ownership selection.
    private static java.util.List<String> slots(NpcDefinition d){
        return switch(d.spec().slot()){
            case "necklace" -> java.util.List.of("necklace");
            case "ring" -> java.util.List.of("ring_1","ring_2");
            case "back" -> java.util.List.of("back");
            default -> java.util.List.of();
        };
    }
    static void releaseSelection(Lot lot){lot.accessorySlot="";lot.accessorySelectedAt=-1;}
    private static Lot occupant(CommerceState state,Owner owner,String slot){
        for(var lot:state.lots.values())
            if(lot.owner.equals(owner)&&lot.status==LotStatus.STORED&&lot.accessorySlot.equals(slot))return lot;
        return null;
    }
    private static SlotPlan planSlot(MinecraftServer server,CommerceState state,HunterEntity actor,Lot lot,NpcDefinition d,long now){
        var permitted=slots(d);
        if(!lot.accessorySlot.isEmpty())
            return permitted.contains(lot.accessorySlot)&&occupant(state,lot.owner,lot.accessorySlot)==lot
                &&lot.accessorySelectedAt>=0&&lot.accessorySelectedAt<=now?new SlotPlan(lot.accessorySlot,null):null;
        for(var slot:permitted)
            if(occupant(state,lot.owner,slot)==null)return new SlotPlan(slot,null);
        // An unused reserve can replace a selected accessory after ten seconds
        // outside combat. Never swap repeatedly in a fight to evade slot limits.
        if(actor.getTarget()!=null||actor.getHealth()<=0)return null;
        Lot oldest=null;
        for(var slot:permitted){
            var current=occupant(state,lot.owner,slot);
            if(current==null||!stored(current,lot.owner)||current.accessorySelectedAt<0
                    ||now<current.accessorySelectedAt||now-current.accessorySelectedAt<200)continue;
            var original=supported(decode(server,current));
            if(original==null||!slots(original).contains(slot))continue;
            if(oldest==null||current.accessorySelectedAt<oldest.accessorySelectedAt
                    ||current.accessorySelectedAt==oldest.accessorySelectedAt&&current.id.compareTo(oldest.id)<0)oldest=current;
        }
        return oldest==null?null:new SlotPlan(oldest.accessorySlot,oldest);
    }
    /** No inventory copy; inspect only the persisted selection of this exact owner. */
    public static java.util.Map<String,UUID> selectedSlots(CommerceState state,UUID hunter){
        var result=new java.util.LinkedHashMap<String,UUID>();
        var owner=Owner.hunter(hunter);
        for(var lot:state.lots.values())
            if(stored(lot,owner)&&!lot.accessorySlot.isEmpty())result.put(lot.accessorySlot,lot.id);
        return java.util.Map.copyOf(result);
    }
    private static boolean stored(Lot lot,Owner owner){
        return lot.owner.equals(owner)&&lot.status==LotStatus.STORED&&!lot.equipped
            &&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null&&lot.bidder==null&&!lot.stack.isEmpty()
            &&!lot.dutyArmament&&lot.dungeonMaterialSource==null&&lot.pressShop.isEmpty();
    }
    private static ItemStack decode(MinecraftServer server,Lot lot){return ItemStack.parseOptional(server.registryAccess(),lot.stack);}
    static boolean systemInventoryCompatible(ItemStack stack) { return supported(stack) != null; }
    private static NpcDefinition supported(ItemStack stack){
        if(stack==null||stack.isEmpty()||OwnedArmor.hasViewToken(stack))return null;
        var definition=CatalogArtifactContent.find(stack).orElse(null);
        if(definition!=null)
            return NPC_ARTIFACT_FAMILIES.contains(definition.key())&&definition.remaining(stack)>0
                ?new NpcDefinition(definition,definition.effect()):null;
        for(var kind:java.util.List.of(ArtifactActivation.Kind.GUARDIAN,ArtifactActivation.Kind.REGENERATION,
                ArtifactActivation.Kind.PHANTOM,ArtifactActivation.Kind.MANA_HEART)){
            if(!stack.is(kind.item())||kind.remaining(stack)<=0)continue;
            var effect=switch(kind){
                case GUARDIAN -> new CatalogArtifactEffects.Effect(CatalogArtifactEffects.Mode.SELF_STATUS,
                    MobEffects.ABSORPTION,GuardianPendantItem.DURATION_TICKS,0,0);
                case REGENERATION -> new CatalogArtifactEffects.Effect(CatalogArtifactEffects.Mode.SELF_STATUS,
                    MobEffects.REGENERATION,RegenerationRingItem.DURATION_TICKS,RegenerationRingItem.AMPLIFIER,0);
                case PHANTOM -> new CatalogArtifactEffects.Effect(CatalogArtifactEffects.Mode.SELF_STATUS,
                    MobEffects.INVISIBILITY,PhantomCloakItem.DURATION_TICKS,0,0);
                case MANA_HEART -> null; // Existing native NPC fatigue resource, not a potion.
                default -> throw new IllegalStateException("Unreviewed legacy artifact");
            };
            return new NpcDefinition(kind,effect);
        }
        return null;
    }
    private static boolean miningEffect(CatalogArtifactEffects.Effect e){
        return e!=null&&e.mode()==CatalogArtifactEffects.Mode.SELF_STATUS&&MobEffects.DIG_SPEED.equals(e.status());
    }
    private static boolean minerCareer(MinecraftServer server,SocietyHunterProfile profile){
        var services=SocietyServices.state(server);
        if(services==null||profile==null||profile.hunterId==null)return false;
        var person=services.life().person(profile.hunterId);
        return person!=null&&person.career()==com.huntersandgates.society.life.LifeState.Career.GATE_MINER
            &&com.huntersandgates.immersion.ProfessionDutyService.publicDuty(services,profile.hunterId)
                ==com.huntersandgates.immersion.ProfessionDutyService.Duty.GATE_RESOURCES;
    }
    private static double miningUrgency(HunterEntity actor,CatalogArtifactEffects.Effect e){
        return miningEffect(e)&&CatalogArtifactEffects.statusAvailable(actor,e)
            &&com.huntersandgates.immersion.NativeDungeonMaterialWork.miningArtifactReady(actor)
            ?20+e.amplifier()+e.ticks()/12000D:0;
    }
    private static double reserveValue(NpcDefinition d,ItemStack stack){
        if(d.manaHeart())return d.remaining(stack)*NpcArtifactResource.RESTORE_POINTS;
        var effect=d.effect();
        double perCharge=effect.ticks()>0?effect.ticks()*(effect.amplifier()+1D):effect.amount();
        return d.remaining(stack)*perCharge;
    }
    /**
     * Missing/quarantined or not yet assigned power data never proves that an
     * owner lacks compatible abilities. Return false only for a known
     * registered family with no reviewed summon operator at any stage.
     */
    private static boolean potentiallySummoner(SocietyHunterProfile profile){
        if(!((Object)profile instanceof NativeGrowthCarrier carrier)
                ||carrier.hg$getQuarantinedGrowth()!=null||carrier.hg$getQuarantinedPowers()!=null
                ||carrier.hg$getPendingPowers()!=null)return true;
        var powers=carrier.hg$getPowers();
        if(powers==null||!profile.hunterId.equals(powers.hunterId()))return true;
        var catalog=PowerCatalog.get();
        if(!catalog.families().containsKey(powers.familyId()))return true;
        return catalog.abilities().values().stream().anyMatch(a->a.family().equals(powers.familyId())
            &&a.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.SUMMON));
    }
    private static HunterEntity loadedOwner(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile profile){
        if(profile==null||profile.presenceEntityId==null)return null;
        for(var level:server.getAllLevels()){
            var found=level.getEntity(profile.presenceEntityId);
            if(found instanceof HunterEntity h&&eligible(h)&&HunterPresenceManager.profileFor(data,h)==profile)return h;
        }
        return null;
    }
    private static boolean summonReserveUseful(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile profile){
        if(potentiallySummoner(profile))return true;
        var actor=loadedOwner(server,data,profile);
        // A recorded but unresolved presence may still have a live lease.
        if(actor==null&&profile.presenceEntityId!=null)return true;
        return actor!=null&&!PowerRuntime.liveOwnedSummons(actor).isEmpty();
    }
    /** Keep one best compatible finite reserve per supported family, not every purchased duplicate. */
    static boolean retainReserve(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                 SocietyHunterProfile profile,Lot lot){
        if(!stored(lot,lot.owner)||lot.owner.kind()!=Kind.HUNTER)return false;
        if(!lot.accessorySlot.isEmpty())return true;
        var stack=decode(server,lot);var d=supported(stack);
        if(d==null)return false;
        if(miningEffect(d.effect())&&!minerCareer(server,profile))return false;
        if(!d.manaHeart()&&d.effect().mode()==CatalogArtifactEffects.Mode.SUMMON_RALLY
                &&!summonReserveUseful(server,data,profile))return false;
        double value=reserveValue(d,stack);
        for(var other:state.lots.values()){
            if(other==lot||!stored(other,lot.owner))continue;
            var alternative=decode(server,other);var alt=supported(alternative);
            if(alt==null||!alt.key().equals(d.key()))continue;
            double alternativeValue=reserveValue(alt,alternative);
            if(alternativeValue>value||alternativeValue==value&&other.id.compareTo(lot.id)<0)return false;
        }
        return true;
    }
    // Stock at most three distinct useful families through automatic purchases.
    // This is a spending preference, not an inventory or grade limit.
    private static final int AUTO_RESERVE_FAMILIES=3;
    static boolean wantsPurchase(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                 SocietyHunterProfile profile,ItemStack offered){
        var d=supported(offered);
        if(d==null||profile==null||profile.presenceEntityId==null||profile.status!=HunterLifeStatus.ACTIVE
                ||profile.retirementRequested||CommerceService.marketValue(offered,data)<=0)return false;
        HunterEntity actor=loadedOwner(server,data,profile);
        if(actor==null)return false;
        String role=profile.hunterClass==null?"":profile.hunterClass.toLowerCase(java.util.Locale.ROOT);
        var e=d.effect();
        // Stock universal survival effects or role-appropriate support/combat
        // artifacts, rather than treating every catalog accessory as useful.
        boolean useful=d.manaHeart()?NpcArtifactResource.initialized(actor,profile):switch(e.mode()){
            case HEAL,CLEANSE,THAW,FIRE_REDUCE,AIR_RESTORE,SOUL_WARD,BLINK -> true;
            case SUMMON_RALLY -> !PowerRuntime.liveOwnedSummons(actor).isEmpty()
                ||PowerCatalog.get().abilities().values().stream().anyMatch(a->
                    a.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.SUMMON)
                        &&NativeSocietyPowerBridge.canUseAbility(actor,a));
            case GATE_SCAN -> NpcArtifactScout.canScout(actor,profile);
            case ALLY_HEAL,ALLY_CLEANSE,ALLY_STATUS -> role.contains("heal")||role.contains("support");
            case TARGET_STATUS,TARGET_FREEZE,TARGET_IGNITE,KNOCKBACK,DISPEL -> !role.contains("heal");
            case SELF_STATUS -> miningEffect(e)?minerCareer(server,profile)
                :NpcArtifactMobility.jumpEffect(e)?NpcArtifactMobility.jumpReady(actor)
                :NpcArtifactVision.supports(e)?NpcArtifactVision.prepare(actor)!=null
                :!e.status().equals(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)
                &&!e.status().equals(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED)
                ||(!role.contains("heal")&&!role.contains("mage")&&!role.contains("archer")&&!role.contains("ranger"));
            default -> false;
        };
        if(!useful)return false;
        var owner=Owner.hunter(profile.hunterId);var families=new java.util.HashSet<String>();
        for(var lot:state.lots.values()){
            if(!stored(lot,owner)&&!NativeNpcSystemInventory.reservedForPurchase(state,lot,owner))continue;
            var current=supported(decode(server,lot));
            if(current==null)continue;
            if(current.key().equals(d.key()))return false;
            families.add(current.key());
            if(families.size()>=AUTO_RESERVE_FAMILIES)return false;
        }
        return true;
    }
    private static boolean combatMode(CatalogArtifactEffects.Effect e){
        return e.mode()==CatalogArtifactEffects.Mode.SELF_STATUS||e.mode()==CatalogArtifactEffects.Mode.TARGET_STATUS
            ||e.mode()==CatalogArtifactEffects.Mode.TARGET_FREEZE||e.mode()==CatalogArtifactEffects.Mode.TARGET_IGNITE
            ||e.mode()==CatalogArtifactEffects.Mode.KNOCKBACK||e.mode()==CatalogArtifactEffects.Mode.DISPEL;
    }
    private static double urgency(HunterEntity actor,CatalogArtifactEffects.Effect e,LivingEntity target,java.util.List<LivingEntity> summons,Vec3 destination){
        if(e.mode()==CatalogArtifactEffects.Mode.BLINK)
            return NpcArtifactMobility.stillValid(actor,e,target,destination)?74:0;
        if(NpcArtifactSpecial.supports(e))return NpcArtifactSpecial.urgency(actor,e,target,summons);
        if(NpcArtifactSupport.supports(e))return NpcArtifactSupport.urgency(actor,e,target);
        if(combatMode(e))return NpcArtifactCombat.urgency(actor,e,target);
        if(!CatalogArtifactEffects.recoveryAvailable(actor,e))return 0;
        return switch(e.mode()){
            case HEAL -> {
                double missing=actor.getMaxHealth()-actor.getHealth();
                yield Double.isFinite(missing)&&missing>=Math.min(e.amount(),4)&&actor.getHealth()<=actor.getMaxHealth()*.8
                    ?60+Math.min(missing,e.amount()):0;
            }
            case CLEANSE -> actor.getActiveEffects().stream().anyMatch(x->!x.getEffect().value().isBeneficial()
                &&(x.getDuration()>=40||x.isInfiniteDuration()))?40+e.amount():0;
            case THAW -> actor.getTicksFrozen()>=40?30+Math.min(actor.getTicksFrozen(),e.amount())/400:0;
            case FIRE_REDUCE -> actor.getRemainingFireTicks()>=40?50+Math.min(actor.getRemainingFireTicks(),e.amount())/400:0;
            case AIR_RESTORE -> actor.getAirSupply()<=Math.max(0,actor.getMaxAirSupply()/3)
                ?80+Math.min(actor.getMaxAirSupply()-actor.getAirSupply(),e.amount())/400:0;
            default -> 0;
        };
    }
    static boolean eligible(HunterEntity hunter){
        return hunter!=null&&hunter.isAlive()&&!hunter.isRemoved()&&HunterPresenceManager.isSocietyCombatant(hunter)
            &&!TournamentService.protectedEntity(hunter)&&!TournamentSuppression.limited(hunter)
            &&!PowerOperations.suppressed(hunter)&&!PowerOperations.phasing(hunter);
    }
    /** Called at most once per second by the existing native entity tick. */
    public static boolean tick(HunterEntity hunter){
        NativeNpcSystemInventory.beforeArtifactDecision(hunter);
        try { return decide(hunter,false,false); }
        finally { NativeNpcSystemInventory.stowIdleReserves(hunter); }
    }
    /** Only the actual native ground-jump entry point calls this mode. */
    public static void beforeGroundJump(HunterEntity hunter){
        if(NpcArtifactMobility.jumpReady(hunter))decide(hunter,true,false);
    }
    /** Only an actual authorized original-ore work start may trigger this family. */
    public static void beforeMining(HunterEntity hunter){
        if(com.huntersandgates.immersion.NativeDungeonMaterialWork.miningArtifactReady(hunter))
            decide(hunter,false,true);
    }
    private static boolean decide(HunterEntity hunter,boolean jumping,boolean mining){
        if(!eligible(hunter)||!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        if(jumping&&!NpcArtifactMobility.jumpReady(hunter))return false;
        if(mining&&!com.huntersandgates.immersion.NativeDungeonMaterialWork.miningArtifactReady(hunter))return false;
        // Safe actors can still aid allies, but skip personal and hostile decisions.
        boolean safeIdle=hunter.getHealth()>hunter.getMaxHealth()*.8
                &&hunter.getActiveEffects().stream().noneMatch(x->!x.getEffect().value().isBeneficial())
                &&hunter.getTicksFrozen()<40&&hunter.getRemainingFireTicks()<40
                &&hunter.getAirSupply()>Math.max(0,hunter.getMaxAirSupply()/2)
                &&!hunter.isUnderWater()&&hunter.fallDistance<3F&&hunter.getTarget()==null;
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return false;
        var data=HunterSocietySavedData.get(server.overworld());
        var profile=HunterPresenceManager.profileFor(data,hunter);
        if(profile==null||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested
                ||!hunter.getUUID().equals(profile.presenceEntityId))return false;
        var state=services.commerce();var owner=Owner.hunter(profile.hunterId);
        if(!state.activatingArtifacts.add(profile.hunterId))return false;
        try{
            long now=server.overworld().getGameTime();
            if(now<0)return false;
            // Existing native night vision can notice another actual threat
            // without spending a second artifact charge.
            if(!jumping&&!mining&&NpcArtifactVision.noticeActive(hunter))return false;
            LivingEntity target=jumping||mining||safeIdle?null:NpcArtifactCombat.target(hunter);
            if(target!=null&&NpcAegisEscrow.activate(hunter,data,state,profile,target,now))return true;
            java.util.List<HunterEntity> nearby=null;
            java.util.List<LivingEntity> summons=null;
            boolean surveyedDarkness=false;
            LivingEntity approachingThreat=null;
            Choice choice=null;
            // One loaded search per distinct existing compass range per decision.
            var surveys=new java.util.HashMap<Double,java.util.Optional<ScoutReport>>();
            for(var lot:state.lots.values()){
                if(!stored(lot,owner)&&(!lot.owner.equals(owner)||!NativeNpcSystemInventory.availableToArtifact(hunter,state,lot)))continue;
                var stack=decode(server,lot);var definition=supported(stack);
                if(definition==null||state.npcArtifactReadyAt(profile.hunterId,definition.key())>now
                        ||CommerceService.marketValue(stack,data)<=0)continue;
                if(jumping!=NpcArtifactMobility.jumpEffect(definition.effect())||mining!=miningEffect(definition.effect()))continue;
                if(definition.manaHeart()){
                    double score=NpcArtifactResource.urgency(hunter,profile,target);
                    SlotPlan loadout=score>0?planSlot(server,state,hunter,lot,definition,now):null;
                    if(loadout!=null&&(choice==null||score>choice.score||score==choice.score&&lot.id.compareTo(choice.lot.id)<0))
                        choice=new Choice(lot,definition,stack,target,java.util.List.of(),null,null,loadout,score);
                    continue;
                }
                var effect=definition.effect();
                LivingEntity recipient=target;
                if(NpcArtifactVision.supports(effect)){
                    if(!surveyedDarkness){approachingThreat=NpcArtifactVision.prepare(hunter);surveyedDarkness=true;}
                    recipient=approachingThreat;
                }else if(NpcArtifactSupport.supports(effect)){
                    if(nearby==null)nearby=NpcArtifactSupport.nearby(hunter);
                    recipient=NpcArtifactSupport.choose(hunter,effect,nearby);
                }else if(effect.mode()==CatalogArtifactEffects.Mode.SUMMON_RALLY){
                    if(summons==null)summons=NpcArtifactSpecial.woundedSummons(hunter);
                }else if(!jumping&&!mining&&safeIdle&&effect.mode()!=CatalogArtifactEffects.Mode.GATE_SCAN)continue;
                var recipients=effect.mode()==CatalogArtifactEffects.Mode.SUMMON_RALLY?summons:java.util.List.<LivingEntity>of();
                Vec3 destination=effect.mode()==CatalogArtifactEffects.Mode.BLINK
                    ?NpcArtifactMobility.prepare(hunter,effect,recipient).orElse(null):null;
                ScoutReport survey=null;
                if(effect.mode()==CatalogArtifactEffects.Mode.GATE_SCAN){
                    if(!safeIdle||!NpcArtifactScout.canScout(hunter,profile))continue;
                    survey=surveys.computeIfAbsent(effect.amount(),range->NpcArtifactScout.prepare(hunter,profile,state,range,now)).orElse(null);
                }
                double score=mining?miningUrgency(hunter,effect):effect.mode()==CatalogArtifactEffects.Mode.GATE_SCAN?(survey==null?0:10+effect.amount()/128D)
                    :urgency(hunter,effect,recipient,recipients,destination);
                if(score<=0)continue;
                SlotPlan loadout=planSlot(server,state,hunter,lot,definition,now);
                if(loadout==null)continue;
                if(choice==null||score>choice.score||score==choice.score&&lot.id.compareTo(choice.lot.id)<0)
                    choice=new Choice(lot,definition,stack,recipient,recipients,destination,survey,loadout,score);
            }
            if(choice==null||!eligible(hunter))return false;
            var lot=choice.lot;var d=choice.definition;var expected=choice.stack;var recipient=choice.recipient;
            if(lot.status==LotStatus.SYSTEM_STORED&&!NativeNpcSystemInventory.withdrawForArtifact(hunter,state,lot,expected))return false;
            if(!stored(lot,owner)||!ItemStack.matches(expected,decode(server,lot))
                    ||(mining?miningUrgency(hunter,d.effect())<=0:d.manaHeart()?NpcArtifactResource.urgency(hunter,profile,recipient)<=0
                        :d.effect().mode()==CatalogArtifactEffects.Mode.GATE_SCAN
                        ?!NpcArtifactScout.valid(hunter,profile,state,choice.survey,d.effect().amount(),now)
                        :urgency(hunter,d.effect(),recipient,choice.summons,choice.destination)<=0)
                    ||d.cooldown()<1||d.cooldown()>3600
                    ||now>Long.MAX_VALUE-d.cooldown())return false;
            SlotPlan loadout=planSlot(server,state,hunter,lot,d,now);
            if(loadout==null||!loadout.equals(choice.loadout))return false;
            var key=new ArtifactDeadline(profile.hunterId,d.key());
            if(state.npcArtifactDeadlines.getOrDefault(key,0L)>now)return false;
            if(state.npcArtifactDeadlines.size()>=MAX_ARTIFACT_DEADLINES){
                if(state.npcArtifactDeadlines.entrySet().removeIf(e->e.getValue()<=now)){state.changed();data.setDirty();}
                if(state.npcArtifactDeadlines.size()>=MAX_ARTIFACT_DEADLINES)return false;
            }
            var next=d.spent(expected);
            if(!next.isEmpty()&&d.remaining(next)!=d.remaining(expected)-1)return false;
            if(next.isEmpty()&&d.remaining(expected)!=1)return false;
            var original=lot.stack.copy();var replacement=next.isEmpty()?new CompoundTag():(CompoundTag)next.save(server.registryAccess());
            long deadline=now+d.cooldown();
            // Record the selected original and, when allowed, release the old
            // logical accessory. The same paid transaction owns all mutations.
            String oldSlot=lot.accessorySlot;long oldSelected=lot.accessorySelectedAt;
            Lot displaced=loadout.displaced;
            long displacedAt=displaced==null?-1:displaced.accessorySelectedAt;
            if(displaced!=null)releaseSelection(displaced);
            if(oldSlot.isEmpty()){lot.accessorySlot=loadout.slot;lot.accessorySelectedAt=now;}
            state.npcArtifactDeadlines.put(key,deadline);
            lot.stack=replacement.copy();
            if(next.isEmpty()){lot.status=LotStatus.CLAIMED;releaseSelection(lot);}
            String committedSlot=lot.accessorySlot;long committedAt=lot.accessorySelectedAt;
            state.changed();data.setDirty();
            // Debit the exact original and reserve the shared family deadline
            // before a native effect can invoke other callbacks.
            var effect=d.effect();
            boolean applied=eligible(hunter)&&(mining?miningUrgency(hunter,effect)>0&&CatalogArtifactEffects.applyStatus(hunter,effect):d.manaHeart()
                ?NpcArtifactResource.restore(hunter,profile,recipient)
                :effect.mode()==CatalogArtifactEffects.Mode.GATE_SCAN
                ?NpcArtifactScout.commit(hunter,profile,state,choice.survey,effect.amount(),now)
                :urgency(hunter,effect,recipient,choice.summons,choice.destination)>0
                &&(effect.mode()==CatalogArtifactEffects.Mode.BLINK?NpcArtifactMobility.apply(hunter,effect,recipient,choice.destination)
                    :NpcArtifactSpecial.supports(effect)?NpcArtifactSpecial.apply(hunter,effect,recipient,choice.summons)
                    :NpcArtifactSupport.supports(effect)?NpcArtifactSupport.apply(hunter,effect,recipient)
                    :combatMode(effect)?NpcArtifactCombat.apply(hunter,effect,recipient):CatalogArtifactEffects.applyRecovery(hunter,effect)));
            if(!applied){
                if(state.lots.get(lot.id)==lot&&lot.owner.equals(owner)&&!lot.equipped
                        &&lot.status==(next.isEmpty()?LotStatus.CLAIMED:LotStatus.STORED)
                        &&lot.stack.equals(replacement)&&lot.accessorySlot.equals(committedSlot)
                        &&lot.accessorySelectedAt==committedAt
                        &&(displaced==null||state.lots.get(displaced.id)==displaced
                            &&stored(displaced,owner)&&displaced.accessorySlot.isEmpty()&&displaced.accessorySelectedAt==-1)
                        &&state.npcArtifactDeadlines.getOrDefault(key,0L)==deadline){
                    lot.stack=original;lot.status=LotStatus.STORED;
                    lot.accessorySlot=oldSlot;lot.accessorySelectedAt=oldSelected;
                    if(displaced!=null){displaced.accessorySlot=loadout.slot;displaced.accessorySelectedAt=displacedAt;}
                    state.npcArtifactDeadlines.remove(key);state.changed();data.setDirty();
                }
                return false;
            }
            return true;
        }catch(RuntimeException failure){
            // A callback may already have delivered a benefit; no blind refund.
            LogUtils.getLogger().error("NPC artifact transaction failed; preserving any committed debit",failure);
            return false;
        }finally{state.activatingArtifacts.remove(profile.hunterId);}
    }
    private NpcArtifactUse(){}
}

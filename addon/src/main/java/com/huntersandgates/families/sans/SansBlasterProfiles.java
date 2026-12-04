package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import com.huntersandgates.power.PowerCombat;
import net.solocraft.api.skill.HunterSkills;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Immutable per-native-cast composition. Preferences affect future quotes, never an already allocated node. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansBlasterProfiles {
    public enum Profile {
        STANDARD(1,1,1,0,1,90), PHANTOM(.65,.70,.65,7,.60,180),
        TITAN(2.20,2.75,1.75,24,1.50,35), JUDGMENT(1.25,1.60,1.20,16,1,70);
        public final double damage,price,charge,width,aimDegrees;public final int minimumCharge;
        Profile(double damage,double price,double charge,int minimumCharge,double width,double aimDegrees){this.damage=damage;this.price=price;this.charge=charge;this.minimumCharge=minimumCharge;this.width=width;this.aimDegrees=aimDegrees;}
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static Optional<Profile> parse(String value){try{return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));}catch(RuntimeException error){return Optional.empty();}}
    }
    public static final class Quote {
        private final UUID owner;private final String ability;private final List<Profile> profiles;private final List<Double> ranges;
        private final boolean extended,cosmetic,supported;
        private final SansBlasterPlacement.Settings placement;
        private final double refinement;
        private final SansV2BlasterMatrix.Settings matrix;
        private Quote(UUID owner,String ability,List<Profile> profiles,List<Double> ranges,boolean extended,boolean cosmetic,boolean supported){
            this(owner,ability,profiles,ranges,extended,cosmetic,supported,SansBlasterPlacement.Settings.PERSONAL);
        }
        private Quote(UUID owner,String ability,List<Profile> profiles,List<Double> ranges,boolean extended,boolean cosmetic,boolean supported,SansBlasterPlacement.Settings placement){
            this(owner,ability,profiles,ranges,extended,cosmetic,supported,placement,0);
        }
        private Quote(UUID owner,String ability,List<Profile> profiles,List<Double> ranges,boolean extended,boolean cosmetic,boolean supported,SansBlasterPlacement.Settings placement,double refinement){
            this(owner,ability,profiles,ranges,extended,cosmetic,supported,placement,refinement, SansV2BlasterMatrix.NONE);
        }
        private Quote(UUID owner,String ability,List<Profile> profiles,List<Double> ranges,boolean extended,boolean cosmetic,boolean supported,SansBlasterPlacement.Settings placement,double refinement,SansV2BlasterMatrix.Settings matrix){
            if(profiles.isEmpty()||profiles.size()>64||profiles.size()!=ranges.size()||ranges.stream().anyMatch(r->!Double.isFinite(r)||r<1||r>1024))throw new IllegalArgumentException("Unbounded blaster composition");
            this.owner=owner;this.ability=ability;this.profiles=List.copyOf(profiles);this.ranges=List.copyOf(ranges);this.extended=extended;this.cosmetic=cosmetic;this.supported=supported;
            this.placement=Objects.requireNonNull(placement);
            this.refinement=refinement;
            this.matrix=Objects.requireNonNull(matrix);
        }
        public int size(){return profiles.size();}public Profile profile(int index){return profiles.get(index);}
        public boolean supported(){return supported;}public boolean extended(){return extended;}public boolean cosmetic(){return cosmetic;}
        public boolean standardOnly(){return profiles.stream().allMatch(p->p==Profile.STANDARD);}
        public String abilityId(){return ability;}
        public boolean modified(){return supported&&(matrix.active()||profiles.size()!=nodeCount(PowerCatalog.get().abilities().get(ability))||refinement>0||extended||placement.mode()!=SansBlasterPlacement.Mode.PERSONAL||profiles.stream().anyMatch(p->p!=Profile.STANDARD));}
        public SansV2BlasterMatrix.Settings matrix(){return matrix;}
        public SansBlasterPlacement.Settings placement(){return placement;}
        public double refinement(){return refinement;}
        public double range(LivingEntity actor,int index){return eligible(actor)?ranges.get(index):0;}
        public double maximumRange(LivingEntity actor){return eligible(actor)?ranges.stream().mapToDouble(Double::doubleValue).max().orElse(0):0;}
        public double priceMultiplier(){return profiles.stream().mapToDouble(p->p.price).average().orElseThrow();}
        public double priceMultiplier(int... indices){
            if(indices.length<1||indices.length>size()||Arrays.stream(indices).distinct().count()!=indices.length)throw new IllegalArgumentException("A quoted volley needs distinct admitted nodes");
            return Arrays.stream(indices).mapToDouble(i->profile(i).price).average().orElseThrow();
        }
        /** Deployment and the fixed finisher are unweighted; the finite Armageddon opening owns every node. */
        public double entryPriceMultiplier(){return cosmetic||ability.equals("sans_gaster_constellation")?1:Math.min(2.75,priceMultiplier()*matrix.price()*SansV2Scaling.efficiency(refinement));}
        /** A charged matrix can amplify only its actually purchasable premium; the variant price ceiling also limits its bonus. */
        public double matrixDamageMultiplier(){return cosmetic?1:Math.min(matrix.price(),2.75/(priceMultiplier()*SansV2Scaling.efficiency(refinement)));}
        public double matrixDamageBudget(double nativeDamage,int duration){
            if(!Double.isFinite(nativeDamage)||nativeDamage<0||duration<1||duration>2400)throw new IllegalArgumentException("Finite native matrix package required");
            return nativeDamage*Math.max(1,(duration+9)/10)*profiles.stream().mapToDouble(p->p.damage).average().orElseThrow()*matrixDamageMultiplier();
        }
        public double damageMultiplier(int index){return cosmetic?1:profile(index).damage;}
        public int chargeTicks(int index,int base){
            if(matrix.active())base=matrix.charge(base);
            var profile=profile(index);if(cosmetic)return base;
            int ordinary=profile==Profile.STANDARD?base:Math.max(profile.minimumCharge,(int)Math.ceil(base*profile.charge));
            return Math.max(Math.min(ordinary,4),SansV2Scaling.ticks(ordinary,refinement));
        }
        public double width(int index){return cosmetic?1:profile(index).width;}
        public double armorBypass(int index){return !cosmetic&&profile(index)==Profile.TITAN?.2:0;}
        public double magicBypass(int index){return !cosmetic&&profile(index)==Profile.JUDGMENT?.2:0;}
        public double aimRadiansPerTick(int index,boolean firing){return Math.toRadians(profile(index).aimDegrees)/20*(firing?.5:1)*SansV2Scaling.precision(refinement);}
        public boolean aroundHits(LivingEntity actor,LivingEntity target,PowerEngine.StepLease source,int[] indices,double[] weights,BooleanSupplier action){
            return source!=null&&source.blasters()==this&&SansBlasterProfiles.aroundHits(actor,target,source,indices,weights,action);
        }
        public boolean eligible(LivingEntity actor){
            if(actor==null||!actor.getUUID().equals(owner))return false;
            if(!matrix.eligible(actor))return false;
            if(!supported)return true;
            return profilesEligible(profiles,ranges,extended,p->available(actor,p),p->scaleRange(generalRange(actor),p));
        }
        /** Reuse current qualification only within this call; every captured node still owns its range check. */
        static boolean profilesEligible(List<Profile> profiles,List<Double> ranges,boolean extended,
                                        Predicate<Profile> available,ToDoubleFunction<Profile> range){
            var currentRanges=new EnumMap<Profile,Double>(Profile.class);
            for(int i=0;i<profiles.size();i++){
                var profile=profiles.get(i);Double current=currentRanges.get(profile);
                if(current==null){
                    if(!available.test(profile))return false;
                    current=extended?range.applyAsDouble(profile):0;
                    currentRanges.put(profile,current);
                }
                if(extended&&current+1e-6<ranges.get(i))return false;
            }
            return true;
        }
    }
    private static final String KEY="huntersgates_sans_blasters_v1";
    private static final Set<String> NEW_FORMATIONS=Set.of("sans_gaster_constellation","sans_gaster_armageddon","sans_final_judgment");
    private static final ThreadLocal<Hit> HIT=new ThreadLocal<>();
    private static final class Hit {
        final LivingEntity actor,target;final PowerEngine.StepLease source;final Quote quote;final double armor,magic;boolean used;
        Hit(LivingEntity actor,LivingEntity target,PowerEngine.StepLease source,Quote quote,double armor,double magic){this.actor=actor;this.target=target;this.source=source;this.quote=quote;this.armor=armor;this.magic=magic;}
    }
    private SansBlasterProfiles(){}
    public static boolean supports(PowerCatalog.Ability ability){return ability!=null&&ability.family().equals("sans")
            &&(NEW_FORMATIONS.contains(ability.id())||ability.steps().stream().anyMatch(step->step.type()==PowerCatalog.Operator.BEAM));}
    public static int nodeCount(PowerCatalog.Ability ability){
        if(ability==null)return 1;
        return switch(ability.id()){
            case "sans_gaster_constellation"->12;case "sans_gaster_armageddon"->48;case "sans_final_judgment"->12;
            default->Math.max(1,Math.min(64,ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.BEAM).mapToInt(s->s.integer("node_count",s.integer("count",1))).max().orElse(1)));
        };
    }
    public static boolean available(LivingEntity actor,Profile profile){
        if(profile==Profile.STANDARD)return true;
        if(!(actor instanceof ServerPlayer player)||!PowerProgression.owns(player,"sans"))return false;
        if(profile==Profile.JUDGMENT)return SansQualification.trueAuthority(player);
        int level=profile==Profile.PHANTOM?48:81;PowerMastery mastery=profile==Profile.PHANTOM?PowerMastery.ADVANCED:PowerMastery.MASTER;
        return NativeHunterAccess.level(player)>=SansQualification.effectiveLevel(player,level)&&PowerProgression.earned(player,"sans").ordinal()>=mastery.ordinal();
    }
    public static double generalRange(LivingEntity actor){
        if(!(actor instanceof ServerPlayer player)||!PowerProgression.owns(player,"sans"))return 24;
        double earned=SansQualification.godQualified(player)?512:SansQualification.trueAuthority(player)?256:SansQualification.newTranscendent(player)?192:switch(PowerProgression.earned(player,"sans")){
            case BEGINNER->32;case INTERMEDIATE->48;case ADVANCED->64;case EXPERT->96;case MASTER,TRANSCENDENT->128;
        };
        return SansV2Scaling.reach(earned, SansV2Evolution.refinement(player),1024);
    }
    public static double variantRange(LivingEntity actor,Profile profile){
        return available(actor,profile)?scaleRange(generalRange(actor),profile):0;
    }
    private static double scaleRange(double ordinary,Profile profile){
        return Math.min(1024,switch(profile){case STANDARD->ordinary;case PHANTOM->Math.min(256,ordinary);case TITAN->ordinary*2;case JUDGMENT->ordinary*1.5;});
    }
    /** Non-native/internal callers receive the original Standard/local behavior, with no saved preference access. */
    public static Quote local(LivingEntity actor,PowerCatalog.Ability ability){
        int count=nodeCount(ability);double range=ability==null?24:ability.steps().stream().filter(s->s.type()==PowerCatalog.Operator.BEAM).mapToDouble(s->s.number("range",24)).max().orElse(24);
        return new Quote(actor.getUUID(),ability==null?"":ability.id(),Collections.nCopies(count,Profile.STANDARD),Collections.nCopies(count,range),false,false,supports(ability));
    }
    /** NativeCastCommits owns when this snapshot is captured; this value alone grants no cast permission. */
    public static Quote snapshot(LivingEntity actor,PowerCatalog.Ability ability){
        return snapshot(actor,ability,SansSustainedProfiles.snapshot(actor,ability));
    }
    public static Quote snapshot(LivingEntity actor,PowerCatalog.Ability ability,SansSustainedProfiles.Quote refinement){
        var fallback=local(actor,ability);if(!supports(ability)||!(actor instanceof ServerPlayer player))return fallback;
        // The original mixed skull/bone stance keeps its exact Standard behavior. Only separately earned Legion quotes eight skulls.
        if(ability.id().equals("sans_absolute_judgment")&&refinement.mode()!=SansSustainedProfiles.Mode.LEGION)return fallback;
        var preferences=preferences(player);
        Profile preferred=Profile.parse(preferences.getString("preferred")).orElse(Profile.STANDARD);
        int count=refinement.mode()==SansSustainedProfiles.Mode.LEGION?8:nodeCount(ability);
        int requested=preferences.getInt("quantity");
        if(requested>0&&requested<=24&&!NEW_FORMATIONS.contains(ability.id())&&!refinement.active())count=Math.min(count,requested);
        List<Profile> profiles=new ArrayList<>(Collections.nCopies(count,preferred));
        String mix=preferences.getCompound("mixes").getString(ability.id());
        if(!mix.isBlank()){
            var parsed=parseMix(mix);if(parsed.size()==count)profiles=new ArrayList<>(parsed);
        }
        boolean cosmetic=ability.id().equals("sans_final_judgment");boolean extended=!cosmetic&&(preferences.getBoolean("extended")||NEW_FORMATIONS.contains(ability.id()));
        double growth=cosmetic?0:SansV2Evolution.refinement(player);
        var ranges=new ArrayList<Double>();for(int i=0;i<count;i++)ranges.add(extended?Math.max(1,variantRange(actor,profiles.get(i))):SansV2Scaling.reach(fallback.ranges.get(i),growth,1024));
        return new Quote(actor.getUUID(),ability.id(),profiles,ranges,extended,cosmetic,true,
                cosmetic?SansBlasterPlacement.Settings.PERSONAL:SansBlasterPlacement.snapshot(player),growth,
                refinement.active()?SansV2BlasterMatrix.NONE:SansV2BlasterMatrix.snapshot(player,ability));
    }
    public static List<Profile> parseMix(String value){
        if(value==null||value.length()>1024)return List.of();var pieces=value.split(",",-1);if(pieces.length<1||pieces.length>64)return List.of();
        var result=new ArrayList<Profile>();for(var piece:pieces){var profile=Profile.parse(piece);if(profile.isEmpty())return List.of();result.add(profile.get());}return List.copyOf(result);
    }
    public static boolean preferred(ServerPlayer player,Profile profile){
        if(!owned(player)||!available(player,profile))return false;var preferences=preferences(player);preferences.putString("preferred",profile.id());savePreferences(player,preferences);return true;
    }
    public static boolean extended(ServerPlayer player,boolean enabled){
        if(!owned(player))return false;var preferences=preferences(player);preferences.putBoolean("extended",enabled);savePreferences(player,preferences);return true;
    }
    public static boolean mix(ServerPlayer player,String abilityId,List<Profile> profiles){
        var ability=PowerCatalog.get().abilities().get(abilityId);
        boolean legion=abilityId.equals("sans_absolute_judgment");
        if(!owned(player)||!supports(ability)||!HunterSkills.hasLearned(player,ability.name())
                ||legion&&!SansSustainedProfiles.available(player,SansSustainedProfiles.Mode.LEGION)
                ||profiles.size()!=(legion?8:nodeCount(ability))||profiles.stream().anyMatch(p->!available(player,p)))return false;
        var preferences=preferences(player);var mixes=preferences.getCompound("mixes");
        mixes.putString(abilityId,String.join(",",profiles.stream().map(Profile::id).toList()));preferences.put("mixes",mixes);savePreferences(player,preferences);return true;
    }
    public static boolean clearMix(ServerPlayer player,String abilityId){
        if(!owned(player))return false;var preferences=preferences(player);var mixes=preferences.getCompound("mixes");
        mixes.remove(abilityId);preferences.put("mixes",mixes);savePreferences(player,preferences);return true;
    }
    public static boolean quantity(ServerPlayer player,int amount){
        if(!owned(player)||amount<0||amount>24)return false;
        if(amount>0){
            var technique=SansV2Powers.GASTER_BLASTER_MANIPULATION.techniques().stream().map(PowerCatalog.get().abilities()::get)
                    .filter(Objects::nonNull).filter(a->!NEW_FORMATIONS.contains(a.id())&&nodeCount(a)>=amount&&SansV2Loadouts.usable(player,a.id()))
                    .min(Comparator.comparingInt(SansBlasterProfiles::nodeCount)).orElse(null);
            if(technique==null||!SansV2Loadouts.select(player,SansV2Powers.GASTER_BLASTER_MANIPULATION,technique.id()))return false;
        }
        var p=preferences(player);p.putInt("quantity",amount);savePreferences(player,p);return true;
    }
    public static net.minecraft.nbt.CompoundTag settingsSnapshot(ServerPlayer p){return preferences(p).copy();}
    public static boolean restoreSettings(ServerPlayer p,net.minecraft.nbt.CompoundTag value){
        if(!canRestoreSettings(p,value))return false;
        savePreferences(p,value.copy());return true;
    }
    public static boolean canRestoreSettings(ServerPlayer p,net.minecraft.nbt.CompoundTag value){
        if(!owned(p)||value==null||value.size()>5||value.getInt("quantity")<0||value.getInt("quantity")>24)return false;
        var preferred=Profile.parse(value.getString("preferred"));
        if(!value.getString("preferred").isEmpty()&&(preferred.isEmpty()||!available(p,preferred.get())))return false;
        var mixes=value.getCompound("mixes");if(mixes.size()>96)return false;
        for(String key:mixes.getAllKeys())if(parseMix(mixes.getString(key)).isEmpty()||parseMix(mixes.getString(key)).stream().anyMatch(profile->!available(p,profile)))return false;
        return true;
    }
    private static net.minecraft.nbt.CompoundTag preferences(ServerPlayer player){
        var data=player.getPersistentData();var persisted=data.getCompound("PlayerPersisted");
        if(!persisted.contains(KEY)&&data.contains(KEY)&&player.server.isSameThread()){
            persisted.put(KEY,data.getCompound(KEY).copy());data.put("PlayerPersisted",persisted);data.remove(KEY);
        }
        return persisted.getCompound(KEY);
    }
    private static void savePreferences(ServerPlayer player,net.minecraft.nbt.CompoundTag preferences){
        var persisted=player.getPersistentData().getCompound("PlayerPersisted");persisted.put(KEY,preferences);
        player.getPersistentData().put("PlayerPersisted",persisted);
    }
    private static boolean owned(ServerPlayer player){return player!=null&&!player.level().isClientSide&&player.server.isSameThread()&&PowerProgression.owns(player,"sans");}
    public static int weightedPrice(int nativePrice,double multiplier){
        if(nativePrice<1||!Double.isFinite(multiplier)||multiplier<=0||multiplier>2.75)return -1;
        double value=Math.ceil(nativePrice*multiplier-1e-9);return value>Integer.MAX_VALUE?-1:(int)Math.max(1,value);
    }
    /** Explicitly reviewed long rays use the existing loaded-only terrain view, never chunk acquisition. */
    public static boolean observed(LivingEntity actor,LivingEntity target,double range){
        if(actor==null||target==null||!(actor.level() instanceof ServerLevel level)||target.level()!=level||!Double.isFinite(range)||range<=0||range>1024
                ||actor.distanceToSqr(target)>range*range||!level.isPositionEntityTicking(target.blockPosition())||!NativeHunterAccess.isValidTarget(actor,target))return false;
        var end=target.getEyePosition();return PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),end).distanceToSqr(end)<.001;
    }
    public static List<LivingEntity> targets(LivingEntity actor,double range,int limit){
        if(!(actor.level() instanceof ServerLevel)||!Double.isFinite(range)||range<=0||range>1024)return List.of();
        var candidates=new ArrayList<LivingEntity>();
        actor.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class),actor.getBoundingBox().inflate(range),
                target->actor.distanceToSqr(target)<=range*range&&NativeHunterAccess.isValidTarget(actor,target),candidates,64);
        return candidates.stream().sorted(Comparator.comparingDouble(actor::distanceToSqr)).filter(target->observed(actor,target,range))
                .limit(Math.max(1,Math.min(16,limit))).toList();
    }
    public static LivingEntity aimed(LivingEntity actor,double range){
        Vec3 aim=PowerTargets.aim(actor);return targets(actor,range,16).stream()
                .filter(t->t.getEyePosition().subtract(actor.getEyePosition()).normalize().dot(aim)>.55)
                .min(Comparator.comparingDouble(t->1-t.getEyePosition().subtract(actor.getEyePosition()).normalize().dot(aim)+actor.distanceTo(t)*.001)).orElse(null);
    }
    public static Vec3 turn(Vec3 from,Vec3 toward,double limit){
        if(from.lengthSqr()<.001||toward.lengthSqr()<.001)return from;from=from.normalize();toward=toward.normalize();
        double angle=Math.acos(Math.max(-1,Math.min(1,from.dot(toward))));if(angle<=limit)return toward;
        Vec3 axis=from.cross(toward);if(axis.lengthSqr()<.000001){axis=from.cross(new Vec3(0,1,0));if(axis.lengthSqr()<.000001)axis=from.cross(new Vec3(1,0,0));}
        axis=axis.normalize();return from.scale(Math.cos(limit)).add(axis.cross(from).scale(Math.sin(limit))).add(axis.scale(axis.dot(from)*(1-Math.cos(limit)))).normalize();
    }
    /** Exact submitted native hit only; no source tags, temporary target attributes or broad damage rewrite. */
    public static boolean aroundHit(LivingEntity actor,LivingEntity target,PowerEngine.StepLease source,int index,BooleanSupplier action){
        return aroundHits(actor,target,source,new int[]{index},new double[]{1},action);
    }
    public static boolean aroundHits(LivingEntity actor,LivingEntity target,PowerEngine.StepLease source,int[] indices,double[] weights,BooleanSupplier action){
        if(source==null||target==null||action==null||!source.valid(actor))return false;
        var quote=source.blasters();if(quote==null||!quote.eligible(actor)||indices==null||weights==null||indices.length<1
                ||indices.length>quote.size()||indices.length!=weights.length||Arrays.stream(indices).distinct().count()!=indices.length)return false;
        double total=0,armor=0,magic=0;
        for(int i=0;i<indices.length;i++){
            int index=indices[i];double weight=weights[i];if(index<0||index>=quote.size()||!Double.isFinite(weight)||weight<=0)return false;
            total+=weight;armor+=weight*quote.armorBypass(index);magic+=weight*quote.magicBypass(index);
        }
        if(!Double.isFinite(total)||total<=0)return false;
        var previous=HIT.get();HIT.set(new Hit(actor,target,source,quote,Math.min(.2,armor/total),Math.min(.2,magic/total)));
        try{return action.getAsBoolean();}finally{if(previous==null)HIT.remove();else HIT.set(previous);}
    }
    @SubscribeEvent public static void incoming(LivingIncomingDamageEvent event){
        var hit=HIT.get();if(hit==null||hit.used||event.isCanceled()||event.getEntity()!=hit.target||event.getSource().getEntity()!=hit.actor
                ||!hit.source.valid(hit.actor)||!hit.quote.eligible(hit.actor))return;
        hit.used=true;double armor=hit.armor,magic=hit.magic;
        if(armor>0)event.addReductionModifier(DamageContainer.Reduction.ARMOR,(container,reduction)->(float)(Math.max(0,reduction)*(1-armor)));
        if(magic>0)for(var type:List.of(DamageContainer.Reduction.ENCHANTMENTS,DamageContainer.Reduction.MOB_EFFECTS))
            event.addReductionModifier(type,(container,reduction)->reduction>=container.getNewDamage()-.0001?reduction:(float)(Math.max(0,reduction)*(1-magic)));
        // Categorical/innate resistance, shields, absorption and post-hit immunity are never bypassed.
    }
}

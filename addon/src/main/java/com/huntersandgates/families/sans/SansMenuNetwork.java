package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;

/** Owner-only readout. All buttons use existing native commands; this channel never mutates gameplay. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansMenuNetwork {
    public record Controls(int blasterQuantity,String formation,String firing,String targeting,boolean authored,
                           int boneQuantity,double boneSize,String boneTrajectory,String boneTargeting,boolean valid,int soulTargets,boolean sustained,
                           int formations,int firingModes,int targetingModes){
        public Controls {
            if(blasterQuantity<0||blasterQuantity>24||boneQuantity<0||boneQuantity>16||!Double.isFinite(boneSize)||boneSize<.5||boneSize>2||soulTargets<1||soulTargets>4||formations<0||formations>4095||firingModes<0||firingModes>255||targetingModes<0||targetingModes>15
                    ||SansV2BlasterMatrix.parse(SansV2BlasterMatrix.Formation.class,formation).isEmpty()
                    ||SansV2BlasterMatrix.parse(SansV2BlasterMatrix.Firing.class,firing).isEmpty()
                    ||SansV2BlasterMatrix.parse(SansV2BlasterMatrix.Targeting.class,targeting).isEmpty()
                    ||SansV2BlasterMatrix.parse(SansV2BoneProfiles.Trajectory.class,boneTrajectory).isEmpty()
                    ||SansV2BlasterMatrix.parse(SansV2BoneProfiles.Targeting.class,boneTargeting).isEmpty())throw new IllegalArgumentException("Unbounded V2 controls");
        }
        static Controls decode(RegistryFriendlyByteBuf b){return new Controls(b.readVarInt(),b.readUtf(32),b.readUtf(32),b.readUtf(32),b.readBoolean(),b.readVarInt(),b.readDouble(),b.readUtf(32),b.readUtf(32),b.readBoolean(),b.readVarInt(),b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt());}
        void encode(RegistryFriendlyByteBuf b){b.writeVarInt(blasterQuantity);b.writeUtf(formation,32);b.writeUtf(firing,32);b.writeUtf(targeting,32);b.writeBoolean(authored);b.writeVarInt(boneQuantity);b.writeDouble(boneSize);b.writeUtf(boneTrajectory,32);b.writeUtf(boneTargeting,32);b.writeBoolean(valid);b.writeVarInt(soulTargets);b.writeBoolean(sustained);b.writeVarInt(formations);b.writeVarInt(firingModes);b.writeVarInt(targetingModes);}
    }
    public record Ability(String id,String name,boolean learned,int mana,int cooldown,int slots,String lock){
        public Ability {
            if(id==null||id.length()>128||name==null||name.length()>128||lock==null||lock.length()>2048
                    ||mana< -1||cooldown<0||slots<0||slots>65535)throw new IllegalArgumentException("Unbounded ability readout");
        }
    }
    public record State(boolean open,UUID owner,ResourceLocation world,long tick,int mana,int maximum,int level,String mastery,
                        int reserve,int automation,int availableVariants,String variant,String placement,boolean extended,int selectedProfiles,int availableProfiles,
                        int certificates,String progression,List<Ability> abilities,Controls controls) implements CustomPacketPayload {
        public State {
            if(owner==null||world==null||mana<0||maximum<0||level<0||reserve<0||reserve>90||automation<0||automation>63
                    ||availableVariants<0||availableVariants>15||mastery==null||mastery.length()>64||variant==null||variant.length()>32||placement==null||placement.length()>32
                    ||selectedProfiles<0||selectedProfiles>127||availableProfiles<0||availableProfiles>127||certificates<0||certificates>63
                    ||progression==null||progression.length()>2048||abilities==null||abilities.size()>96||controls==null)
                throw new IllegalArgumentException("Unbounded Sans menu");
            abilities=List.copyOf(abilities);
            if(abilities.stream().map(Ability::id).distinct().count()!=abilities.size())throw new IllegalArgumentException("Duplicate ability readout");
        }
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_menu_state_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=new StreamCodec<>(){
            public State decode(RegistryFriendlyByteBuf b){
                boolean open=b.readBoolean();UUID owner=b.readUUID();var world=b.readResourceLocation();long tick=b.readLong();
                int mana=b.readVarInt(),maximum=b.readVarInt(),level=b.readVarInt();String mastery=b.readUtf(64);
                int reserve=b.readVarInt(),automation=b.readVarInt(),variants=b.readVarInt();String variant=b.readUtf(32),placement=b.readUtf(32);
                boolean extended=b.readBoolean();int selected=b.readVarInt(),available=b.readVarInt(),certificates=b.readVarInt();String progression=b.readUtf(2048);
                int count=b.readVarInt();if(count<0||count>96)throw new IllegalArgumentException("Too many Sans abilities");
                var abilities=new ArrayList<Ability>(count);
                for(int i=0;i<count;i++)abilities.add(new Ability(b.readUtf(128),b.readUtf(128),b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readUtf(2048)));
                return new State(open,owner,world,tick,mana,maximum,level,mastery,reserve,automation,variants,variant,placement,extended,selected,available,certificates,progression,abilities,Controls.decode(b));
            }
            public void encode(RegistryFriendlyByteBuf b,State s){
                b.writeBoolean(s.open);b.writeUUID(s.owner);b.writeResourceLocation(s.world);b.writeLong(s.tick);
                b.writeVarInt(s.mana);b.writeVarInt(s.maximum);b.writeVarInt(s.level);b.writeUtf(s.mastery,64);
                b.writeVarInt(s.reserve);b.writeVarInt(s.automation);b.writeVarInt(s.availableVariants);b.writeUtf(s.variant,32);b.writeUtf(s.placement,32);
                b.writeBoolean(s.extended);b.writeVarInt(s.selectedProfiles);b.writeVarInt(s.availableProfiles);b.writeVarInt(s.certificates);b.writeUtf(s.progression,2048);
                b.writeVarInt(s.abilities.size());for(var a:s.abilities){
                    b.writeUtf(a.id,128);b.writeUtf(a.name,128);b.writeBoolean(a.learned);b.writeVarInt(a.mana);b.writeVarInt(a.cooldown);b.writeVarInt(a.slots);b.writeUtf(a.lock,2048);
                }
                s.controls.encode(b);
            }
        };
        public Type<State> type(){return TYPE;}
    }
    private static Consumer<State> receiver=state->{};
    private static final Map<ServerPlayer,Long> LAST=new WeakHashMap<>();
    private SansMenuNetwork(){}
    private static int amount(double value){return Double.isFinite(value)?(int)Math.round(Math.max(0,Math.min(Integer.MAX_VALUE,value))):0;}
    public static State snapshot(ServerPlayer p,boolean open){
        if(p==null||!p.server.isSameThread()||!PowerCombat.eligible(p,PowerFamily.SANS))throw new IllegalArgumentException("Owned native Sans required");
        var abilities=new ArrayList<Ability>();
        for(var a:PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals("sans")&&SansV2Powers.visible(a.id()))
                .sorted(Comparator.<PowerCatalog.Ability>comparingInt(a->SansV2Powers.parent(a.id()).map(Enum::ordinal).orElse(99))
                    .thenComparingInt(a->SansV2Powers.parent(a.id()).filter(power->SansV2Loadouts.selected(p,power).equals(a.id())).isPresent()?0:1)
                    .thenComparing(PowerCatalog.Ability::name)).toList()){
            boolean learned=NativeHunterAccess.hasLearned(p,a.name());int slots=0;
            for(int i=1;i<=16;i++)if(a.name().equals(NativeHunterAccess.equipped(p,i)))slots|=1<<(i-1);
            abilities.add(new Ability(a.id(),a.name(),learned,NativeCastCommits.previewPlayerMana(p,a),
                    AbilityCooldowns.remainingSeconds(p,HuntersGates.ID,a.id()),slots,lock(p,a,learned)));
        }
        int selected=0,available=0;
        for(var mode:SansSustainedProfiles.Mode.values())if(mode!=SansSustainedProfiles.Mode.NONE){
            if(SansSustainedProfiles.available(p,mode))available|=1<<mode.ordinal();
            if(SansSustainedProfiles.snapshot(p,PowerCatalog.get().abilities().get(mode.root)).active())selected|=1<<mode.ordinal();
        }
        int automation=(SansAutomaticControls.blasters(p)?1:0)|(SansAutomaticControls.bones(p)?2:0);
        String[] reactions={"survival","counter","reversal","spatial"};
        for(int i=0;i<reactions.length;i++)if(SansReactionPreferences.enabled(p,reactions[i]))automation|=1<<(i+2);
        var quote=SansBlasterProfiles.snapshot(p,PowerCatalog.get().abilities().get("gaster_blaster"));
        int variants=0;for(var variant:SansBlasterProfiles.Profile.values())if(SansBlasterProfiles.available(p,variant))variants|=1<<variant.ordinal();
        String progress=SansQualification.newTranscendent(p)?"New Transcendent qualification earned.":SansQualification.lockReason(p,JudgmentTrialProgress.Trial.TRANSCENDENCE);
        if(progress.isBlank())progress="Ready for the separate Transcendence trial.";
        progress+=" "+(SansQualification.trueAuthority(p)?"True Authority earned.":authorityLock(p));
        progress+=" "+(SansQualification.godQualified(p)?"God of Judgment earned.":godLock(p));
        progress+=" "+SansV2Evolution.status(p);
        var matrix=SansV2BlasterMatrix.preferences(p);var bone=SansV2BoneProfiles.snapshot(p,PowerCatalog.get().abilities().get("bone_barrage"));
        var saved=p.hasData(SansV2Loadouts.DATA)?p.getData(SansV2Loadouts.DATA).getCompound("bones"):new net.minecraft.nbt.CompoundTag();
        int formations=0,firingModes=0,targetingModes=0;
        for(var f:SansV2BlasterMatrix.Formation.values())if(new SansV2BlasterMatrix.Settings(f,matrix.firing(),matrix.targeting(),true,true).eligible(p))formations|=1<<f.ordinal();
        for(var f:SansV2BlasterMatrix.Firing.values())if(new SansV2BlasterMatrix.Settings(matrix.formation(),f,matrix.targeting(),true,true).eligible(p))firingModes|=1<<f.ordinal();
        for(var t:SansV2BlasterMatrix.Targeting.values())if(new SansV2BlasterMatrix.Settings(matrix.formation(),matrix.firing(),t,true,true).eligible(p))targetingModes|=1<<t.ordinal();
        var controls=new Controls(Math.clamp(SansBlasterProfiles.settingsSnapshot(p).getInt("quantity"),0,24),matrix.formation().name(),matrix.firing().name(),matrix.targeting().name(),!matrix.active(),
                Math.clamp(saved.getInt("quantity"),0,16),bone.size(),bone.trajectory().name(),bone.targeting().name(),matrix.valid()&&bone.valid(),SansV2Loadouts.soulTargets(p),SansV2Restoration.selected(p),formations,firingModes,targetingModes);
        return new State(open,p.getUUID(),p.level().dimension().location(),p.level().getGameTime(),amount(HunterMana.current(p)),amount(HunterMana.maximum(p)),
                NativeHunterAccess.level(p),PowerProgression.earned(p,"sans").displayName(),SansAutomaticControls.reserve(p),automation,variants,
                quote.profile(0).id(),SansBlasterPlacement.snapshot(p).mode().id(),quote.extended(),selected,available,Math.max(0,Math.min(63,SansQualification.branchMask(p))),
                progress.length()>2048?progress.substring(0,2048):progress,abilities,controls);
    }
    private static String lock(ServerPlayer p,PowerCatalog.Ability a,boolean learned){
        if(SansRoadmapRules.requiresGodQualification(a.id())&&!SansQualification.godQualified(p))return godLock(p);
        if(SansRoadmapRules.requiresTrueAuthority(a.id())&&!SansQualification.trueAuthority(p))return authorityLock(p);
        var refinement=SansSustainedProfiles.snapshot(p,a);
        if(refinement.active()&&!refinement.eligible(p)){
            var mode=refinement.mode();
            if(mode==SansSustainedProfiles.Mode.AUTHORITY&&!SansQualification.trueAuthority(p))return authorityLock(p);
            if(mode==SansSustainedProfiles.Mode.LEGION)return "The selected Legion profile requires the separate new Transcendent qualification.";
            return "Selected "+mode.id()+" profile requires the learned root, "+mode.mastery.displayName()+" mastery and native level "+SansQualification.effectiveLevel(p,mode.level)+".";
        }
        if(!SansBlasterProfiles.snapshot(p,a,refinement).eligible(p))return "The saved blaster composition requires an earned variant that is currently unavailable. Select Standard or reset this ability's mix.";
        if((a.id().equals("sans_causality_lock")||a.id().equals("sans_gaster_constellation"))&&!SansQualification.newTranscendent(p)){
            String reason=SansQualification.lockReason(p,JudgmentTrialProgress.Trial.TRANSCENDENCE);
            return reason.isBlank()?"Complete the separate Transcendence trial.":reason;
        }
        if(a.id().equals(SansDimensionalRoutes.ID)&&!SansDimensionalRoutes.nativeAuthorized(p))return SansDimensionalRoutes.unavailableReason(p);
        if(PowerEvolution.canUse(p,a)&&learned)return "";
        if(a.id().equals("sans_authority")&&!NativeHunterAccess.isSystemPlayer(p))return "Requires the native System unlock and level 100.";
        int level=SansRoadmapRules.contains(a.id())?SansQualification.effectiveLevel(p,SansRoadmapRules.level(a.id())):PowerEvolution.minimumLevel(a);
        if(NativeHunterAccess.level(p)<level)return "Requires native level "+level+"; current level "+NativeHunterAccess.level(p)+".";
        if(a.id().equals("sans_soul_marionette")){
            var missing=new ArrayList<String>();
            for(String id:List.of("sans_soul_grip","sans_blue_soul","sans_soul_slam","sans_soul_crush","sans_gravity_reversal")){
                var required=PowerCatalog.get().abilities().get(id);if(!NativeHunterAccess.hasLearned(p,required.name()))missing.add(required.name());
            }
            if(!missing.isEmpty())return "Learn first: "+String.join(", ",missing)+".";
        }
        return "Requires "+a.requiredMastery().displayName()+" mastery and the original native learned-skill qualification.";
    }
    private static String authorityLock(ServerPlayer player){
        String reason=SansQualification.lockReason(player,JudgmentTrialProgress.Trial.AUTHORITY);
        return "Unavailable: True Authority. "+(reason.isBlank()?"Complete and claim the separate Authority trial.":reason);
    }
    private static String godLock(ServerPlayer player){
        String reason=SansQualification.lockReason(player,JudgmentTrialProgress.Trial.ASCENSION);
        return "Unavailable: God of Judgment. "+(reason.isBlank()?"Complete and claim the separate Ascension trial.":reason);
    }
    public static boolean send(ServerPlayer p,boolean open){
        if(p==null||!p.server.isSameThread()||!PowerCombat.eligible(p,PowerFamily.SANS)||p.connection==null||!p.connection.hasChannel(State.TYPE.id()))return false;
        long now=p.level().getGameTime();Long previous=LAST.get(p);if(previous!=null&&now>=previous&&now-previous<4)return false;
        LAST.put(p,now);PacketDistributor.sendToPlayer(p,snapshot(p,open));return true;
    }
    public static void installClient(Consumer<State> value){receiver=Objects.requireNonNull(value);}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("huntersans").then(Commands.literal("menu")
                .executes(c->{boolean sent=send(c.getSource().getPlayerOrException(),true);if(!sent)c.getSource().sendFailure(Component.literal("An awakened Sans owner and a compatible client are required. Try /hunterpowers status."));return sent?1:0;})
                .then(Commands.literal("refresh").executes(c->send(c.getSource().getPlayerOrException(),false)?1:0))));
    }
    @EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD)
    public static final class Network {
        @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){event.registrar("sans-menu-2").optional().playToClient(State.TYPE,State.CODEC,
                (state,context)->context.enqueueWork(()->receiver.accept(state)));}
    }
}

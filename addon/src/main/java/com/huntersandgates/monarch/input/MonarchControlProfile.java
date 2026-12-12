package com.huntersandgates.monarch.input;

import java.util.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Action.*;
import static com.huntersandgates.monarch.input.MonarchInputArbiter.Kind.*;

/** Bounded input routes to existing abilities. An option is a saved choice,
 * never a learned skill, native identity, cast permission or resource grant.
 * Judgment retains its complete ranged adapter and its existing saved schema. */
public final class MonarchControlProfile {
    public enum Owner { CATALOGUE, NATIVE_JOB }
    public record Option(Owner owner,String key,String label) {
        public Option {
            Objects.requireNonNull(owner);
            if(key==null||key.isBlank()||key.length()>120||label==null||label.isBlank()||label.length()>80)
                throw new IllegalArgumentException("An exact bounded native option is required");
        }
        public String savedId(){return owner.name().toLowerCase(Locale.ROOT)+":"+key;}
    }
    /** Wire field ordinals deliberately retain the six existing wheel actions. */
    public enum Field {
        PRIMARY(FORMATION,"Primary skill · hold 1"), DEPLOYMENT(FIRING,"Deployment · press 4"),
        SECONDARY(SECONDARY_CAST,"Secondary · tap 7"), CONTROL(MonarchInputArbiter.Action.CONTROL,"Control · tap 8"),
        UTILITY(MonarchInputArbiter.Action.UTILITY,"Utility · tap 10"), AUTHORITY(MonarchInputArbiter.Action.AUTHORITY,"Authority · tap 11");
        public final MonarchInputArbiter.Action action;
        public final String title;
        Field(MonarchInputArbiter.Action action,String title){this.action=action;this.title=title;}
        public static Field forAction(MonarchInputArbiter.Action action){
            return Arrays.stream(values()).filter(f->f.action==action).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("No saved wheel for this action"));
        }
        public static Field fromWire(int field){
            if(field<0||field>=values().length)throw new IllegalArgumentException("Unknown shared control field");
            return values()[field];
        }
    }
    private static Option nativeSkill(String name){return new Option(Owner.NATIVE_JOB,name,name);}
    private static Option skill(String id,String label){return new Option(Owner.CATALOGUE,id,label);}
    @SafeVarargs private static List<List<Option>> wheels(List<Option>... fields){return List.of(fields);}
    private static List<Option> options(Option... options){return List.of(options);}

    public static final MonarchControlProfile JUDGMENT=new MonarchControlProfile("judgment","Monarch of Judgment",
            "huntersgates:soul_warden","sans",List.of(),null,null,null,null,null);
    private static final List<MonarchControlProfile> ALL=List.of(
            JUDGMENT,
            new MonarchControlProfile("shadow","Shadow Monarch","sololeveling:ashborn","shadow",wheels(
                    options(nativeSkill("Arise"),nativeSkill("Grand Marshal Authority")),
                    options(nativeSkill("Shadow Summon")),
                    options(nativeSkill("Grand Marshal Authority"),nativeSkill("Arise")),
                    options(nativeSkill("Shadow Command")),
                    options(nativeSkill("Shadow Exchange"),nativeSkill("Shadow Summon")),
                    options(nativeSkill("Shadow Manifestation"),nativeSkill("Grand Marshal Authority"))),
                    nativeSkill("Dismiss Shadows"),nativeSkill("Dismiss Shadows"),nativeSkill("Shadow Command"),
                    nativeSkill("Shadow Exchange"),nativeSkill("Shadow Exchange")),
            new MonarchControlProfile("destruction","Monarch of Destruction","sololeveling:antares","destruction",wheels(
                    options(nativeSkill("Breath of Destruction"),nativeSkill("Destruction Claw"),skill("destruction_1","Erasure Ray"),skill("dragon_2","Dragon Breath")),
                    options(skill("monarch_destruction_manifestation","Dragon Heart Manifestation"),skill("dragon_1","Draconic Ascension")),
                    options(nativeSkill("Destruction Claw"),nativeSkill("Extinction"),skill("destruction_2","Annihilation Pulse")),
                    options(nativeSkill("Sovereign Roar"),skill("monarch_destruction_breath","Sovereign Ruin Breath")),
                    options(nativeSkill("Monarch's Descent"),skill("dragon_1","Draconic Ascension")),
                    options(nativeSkill("Monarch Manifestation"),skill("monarch_destruction_manifestation","Dragon Heart Manifestation"),
                            skill("destruction_authority","Destruction Authority"),skill("dragon_authority","Dragon Authority"))),
                    null,null,null,nativeSkill("Monarch's Descent"),nativeSkill("Sovereign Roar")),
            new MonarchControlProfile("frost","Monarch of Frost","sololeveling:sillad","ice",wheels(
                    options(nativeSkill("Ice Spear"),skill("ice_1","Frost Lance")),
                    options(skill("monarch_frost_domain","Winter Sovereignty"),skill("ice_2","Frozen Ground")),
                    options(nativeSkill("Flash Freeze"),skill("ice_2","Frozen Ground")),
                    options(nativeSkill("Absolute Zero"),skill("monarch_frost_domain","Winter Sovereignty")),
                    options(nativeSkill("Frozen Path"),nativeSkill("Frost Counter")),
                    options(nativeSkill("Frost Monarch Spiritualization"),skill("monarch_frost_manifestation","Frost Monarch Manifestation"),skill("ice_authority","Ice Authority"))),
                    null,null,null,nativeSkill("Frozen Path"),nativeSkill("Frost Counter")),
            new MonarchControlProfile("evolution","Monarch of Evolution","sololeveling:rakan","adaptation",wheels(
                    options(nativeSkill("King's Maul"),skill("beast_transformation_2","Rending Pounce")),
                    options(skill("monarch_evolution_pack","Sovereign Beast Lineage"),skill("beast_summoning_1","Hunting Pack")),
                    options(nativeSkill("Rubble Jaw"),skill("beast_transformation_2","Rending Pounce")),
                    options(nativeSkill("Claw-Rift Passage"),skill("adaptation_1","Adaptive Carapace")),
                    options(nativeSkill("Feral Reconstitution"),skill("adaptation_2","Adaptive Recovery"),skill("beast_summoning_2","Beast Bond")),
                    options(nativeSkill("White Fang Sovereign"),skill("monarch_evolution_manifestation","Evolving Sovereign Form"),
                            skill("adaptation_authority","Adaptation Authority"),skill("beast_transformation_authority","Beast Transformation Authority"),
                            skill("beast_summoning_authority","Beast Summoning Authority"))),
                    null,null,null,nativeSkill("Claw-Rift Passage"),nativeSkill("Feral Reconstitution")),
            new MonarchControlProfile("plague","Monarch of Plague","huntersgates:plague","poison",wheels(
                    options(skill("poison_1","Venom Fang")),
                    options(skill("monarch_plague_brood","Plague Brood"),skill("poison_2","Toxic Miasma")),
                    options(skill("poison_2","Toxic Miasma"),skill("poison_1","Venom Fang")),
                    options(skill("monarch_plague_domain","Living Plague Dominion"),skill("poison_2","Toxic Miasma")),
                    options(skill("regeneration_1","Accelerated Recovery"),skill("regeneration_2","Second Wind")),
                    options(skill("monarch_plague_manifestation","Plague Monarch Manifestation"),skill("monarch_plague_domain","Living Plague Dominion"),
                            skill("poison_authority","Poison Authority"),skill("regeneration_authority","Regeneration Authority"))),
                    null,null,null,null,skill("regeneration_2","Second Wind")),
            new MonarchControlProfile("iron_body","Monarch of Iron Body","huntersgates:iron_body","super_strength",wheels(
                    options(skill("super_strength_1","Seismic Blow")),
                    options(skill("reinforcement_1","Body Reinforcement"),skill("monarch_iron_rebuke","Iron Monarch Rebuke")),
                    options(skill("super_strength_2","Overpower"),skill("super_strength_1","Seismic Blow")),
                    options(skill("monarch_iron_rebuke","Iron Monarch Rebuke"),skill("reinforcement_2","Impact Fortification")),
                    options(skill("reinforcement_1","Body Reinforcement"),skill("reinforcement_2","Impact Fortification")),
                    options(skill("monarch_iron_manifestation","Iron Body Manifestation"),skill("super_strength_authority","Super Strength Authority"),
                            skill("reinforcement_authority","Reinforcement Authority"))),
                    null,null,null,null,skill("monarch_iron_rebuke","Iron Monarch Rebuke")),
            new MonarchControlProfile("creation","Monarch of Creation","huntersgates:creation","creation",wheels(
                    options(skill("weapon_projection_1","Traced Blade"),skill("spirit_arsenal","Spirit Arsenal")),
                    options(skill("monarch_creation_construct","Forged Guardian"),skill("creation_1","Guardian Fabrication"),skill("arsenal_escort_blades","Escort Blades")),
                    options(skill("arsenal_guided_volley","Guided Volley"),skill("weapon_projection_1","Traced Blade")),
                    options(skill("arsenal_pinning_lances","Pinning Lances"),skill("arsenal_guard","Arsenal Guard")),
                    options(skill("creation_2","Mend Matter"),skill("monarch_creation_workshop","Sovereign Workshop"),skill("weapon_projection_2","Traced Guard")),
                    options(skill("monarch_creation_manifestation","Creation Monarch Manifestation"),skill("creation_authority","Creation Authority"),
                            skill("weapon_projection_authority","Weapon Projection Authority"),skill("spirit_arsenal_authority","Spirit Arsenal Authority"))),
                    skill("arsenal_recall","Arsenal Recall"),null,null,skill("arsenal_blade_step","Blade Step"),skill("arsenal_parrying_constellation","Parrying Constellation")),
            new MonarchControlProfile("void","Monarch of Void","huntersgates:void","dimensional_manipulation",wheels(
                    options(skill("dimensional_manipulation_1","Rift Lattice"),skill("portals_2","Rift Crosscut")),
                    options(skill("dimensional_manipulation_2","Folded Refuge"),skill("teleportation_2","Return Anchor")),
                    options(skill("portals_2","Rift Crosscut"),skill("teleportation_1","Blink Strike")),
                    options(skill("monarch_void_domain","Folded Horizon"),skill("dimensional_manipulation_1","Rift Lattice")),
                    options(skill("monarch_void_route","Sovereign Route"),skill("portals_1","Gate Step"),skill("teleportation_2","Return Anchor")),
                    options(skill("monarch_void_manifestation","Void Monarch Manifestation"),skill("dimensional_manipulation_authority","Dimensional Manipulation Authority"),
                            skill("portals_authority","Portals Authority"),skill("teleportation_authority","Teleportation Authority"))),
                    null,null,null,skill("portals_1","Gate Step"),skill("dimensional_manipulation_2","Folded Refuge")));

    private final String id,name,vessel,family;
    private final List<List<Option>> wheels;
    private final Option recall,dismiss,focus,mobility,emergency;
    private MonarchControlProfile(String id,String name,String vessel,String family,List<List<Option>> wheels,
            Option recall,Option dismiss,Option focus,Option mobility,Option emergency){
        this.id=id;this.name=name;this.vessel=vessel;this.family=family;this.wheels=List.copyOf(wheels);
        this.recall=recall;this.dismiss=dismiss;this.focus=focus;this.mobility=mobility;this.emergency=emergency;
        if(!id.equals("judgment")&&wheels.size()!=Field.values().length)throw new IllegalArgumentException("Six shared choice fields required");
        for(var choices:wheels)if(choices.isEmpty()||choices.size()>12||choices.stream().map(Option::savedId).distinct().count()!=choices.size())
            throw new IllegalArgumentException("Bounded unique wheel choices required");
    }
    public String id(){return id;}
    public String name(){return name;}
    public String vessel(){return vessel;}
    /** Shadow is a wire presentation label only; its native family remains empty. */
    public String family(){return family;}
    public boolean ranged(){return this==JUDGMENT;}
    public List<Option> choices(Field field){if(ranged())throw new IllegalStateException("Judgment uses its original ranged settings");return wheels.get(field.ordinal());}
    public static List<MonarchControlProfile> all(){return ALL;}
    public static Optional<MonarchControlProfile> byId(String id){return ALL.stream().filter(p->p.id.equals(id)).findFirst();}
    public static Optional<MonarchControlProfile> byFamily(String family){return ALL.stream().filter(p->p.family.equals(family)).findFirst();}
    public static Optional<MonarchControlProfile> byVessel(String vessel){return ALL.stream().filter(p->p.vessel.equals(vessel)).findFirst();}
    public List<Option> options(){
        var result=new LinkedHashSet<Option>();wheels.forEach(result::addAll);
        for(var value:new Option[]{recall,dismiss,focus,mobility,emergency})if(value!=null)result.add(value);
        return List.copyOf(result);
    }
    public Optional<Option> request(MonarchControlPreferences saved,MonarchInputArbiter.Intent intent){
        if(ranged()||saved==null||!id.equals(saved.identity()))return Optional.empty();
        var kind=intent.kind();
        return Optional.ofNullable(switch(intent.action()){
            case PRIMARY_CAST->kind==HOLD_BEGIN?saved.option(Field.PRIMARY):null;
            case PERSISTENT->kind==PRESS?saved.option(Field.DEPLOYMENT):null;
            case SECONDARY_CAST->kind==TAP?saved.option(Field.SECONDARY):null;
            case CONTROL->kind==TAP?saved.option(Field.CONTROL):null;
            case UTILITY->kind==TAP?saved.option(Field.UTILITY):null;
            case AUTHORITY->kind==TAP?saved.option(Field.AUTHORITY):null;
            case RECALL->kind==TAP?recall:kind==DISMISS_ALL?dismiss:null;
            case FOCUS->kind==PRESS?focus:null;
            case MOBILITY->kind==TAP||kind==COMMIT_PRECISION?mobility:null;
            case EMERGENCY->kind==PRESS?emergency:null;
            default->null;
        });
    }
    public String fixedDescription(MonarchInputArbiter.Action action){
        Option option=switch(action){case RECALL->recall;case FOCUS->focus;case MOBILITY->mobility;case EMERGENCY->emergency;default->null;};
        if(option!=null)return option.label();
        return switch(action){case RECALL->"This Monarch has no recall ability";case FOCUS->"Aim normally";
            case MOBILITY->"This Monarch has no additional movement skill";default->"No skill assigned";};
    }
}

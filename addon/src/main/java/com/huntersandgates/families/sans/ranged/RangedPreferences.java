package com.huntersandgates.families.sans.ranged;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import com.huntersandgates.progression.UncappedProgressionRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Character-owned choices only. Never serializes an active source, paid
 * resource, Authority, target UUID, controller lease or music file.
 * Zero quantity/output/reserve means Automatic; every other value is manual.
 * Runtime admission must honor a manual choice or explain rejection. */
public record RangedPreferences(long revision,Gaster gaster,Bones bones,Gravity gravity,
        Utility utility,Authority authority,Spending spending,double reserveMana,boolean automaticDodge) {
    public enum Formation { AUTO,WING,WALL,OVERHEAD,ENCIRCLEMENT,CIRCLE,CROSSFIRE,AMBUSH }
    public enum Firing { AUTO,SINGLE,VOLLEY,SEQUENTIAL,RAPID,CONTINUOUS,SWEEPING,CHARGED,DELAYED }
    public enum BlasterType { AUTO,STANDARD,TITAN,MIXED }
    public enum Targeting { AUTO,FOCUS,MANUAL }
    public enum Persistence { FOLLOW,STATION,PURSUE }
    public enum BonePattern { ADAPTIVE,BARRAGE,ERUPTION,WAVE,PRISON,ORBIT }
    public enum RandomStyle { TACTICAL,CHAOTIC }
    public enum BoneSize { AUTO,STANDARD,HEAVY,COLOSSAL }
    public enum BoneColor { AUTO,WHITE,BLUE,ORANGE,MIXED }
    public enum GravityAction { WELL,CRUSH,REPULSION,GRIP }
    public enum Utility { EYE,LEVITATION,PRESENCE,RESISTANCE,MANA_SENSE }
    public enum Authority { MANIFESTATION,DOMAIN,GATE,FINAL_VERDICT }
    public enum Spending { AUTO,CONSERVATIVE,BALANCED,AGGRESSIVE,OVERWHELMING }

    public record Gaster(Formation formation,Firing firing,BlasterType type,int quantity,
            double outputFraction,Targeting targeting,Persistence persistence) {
        public Gaster {
            Objects.requireNonNull(formation);Objects.requireNonNull(firing);Objects.requireNonNull(type);
            Objects.requireNonNull(targeting);Objects.requireNonNull(persistence);
            require(quantity>=0&&quantity<=72&&fraction(outputFraction),"Invalid blaster choice");
        }
    }
    public record Bones(BonePattern pattern,RandomStyle random,BoneSize size,BoneColor color,
            int quantity,double outputFraction) {
        public Bones {
            Objects.requireNonNull(pattern);Objects.requireNonNull(random);Objects.requireNonNull(size);Objects.requireNonNull(color);
            require(quantity>=0&&quantity<=384&&fraction(outputFraction),"Invalid bone choice");
        }
    }
    public record Gravity(GravityAction action,int targets,double intensity,int durationTicks) {
        public Gravity { Objects.requireNonNull(action);
            require(targets>=0&&targets<=16&&fraction(intensity)&&durationTicks>=0&&durationTicks<=200,"Invalid gravity choice"); }
    }
    public static final RangedPreferences DEFAULT=new RangedPreferences(0,
            new Gaster(Formation.AUTO,Firing.AUTO,BlasterType.AUTO,0,0,Targeting.AUTO,Persistence.FOLLOW),
            new Bones(BonePattern.ADAPTIVE,RandomStyle.TACTICAL,BoneSize.AUTO,BoneColor.AUTO,0,0),
            new Gravity(GravityAction.WELL,0,0,0),Utility.EYE,Authority.MANIFESTATION,Spending.AUTO,0,true);

    public RangedPreferences {
        Objects.requireNonNull(gaster);Objects.requireNonNull(bones);Objects.requireNonNull(gravity);
        Objects.requireNonNull(utility);Objects.requireNonNull(authority);Objects.requireNonNull(spending);
        require(revision>=0&&Double.isFinite(reserveMana)&&reserveMana>=0&&reserveMana<=UncappedProgressionRules.MAX_EXACT_INTEGER_STAT,"Invalid preference revision/reserve");
    }
    private static boolean fraction(double value){return Double.isFinite(value)&&value>=0&&value<=1;}
    private static void require(boolean value,String message){if(!value)throw new IllegalArgumentException(message);}
    private static String id(Enum<?> value){return value.name().toLowerCase(Locale.ROOT);}
    private static <E extends Enum<E>> E choice(CompoundTag tag,String field,Class<E> type){
        require(tag.contains(field,Tag.TAG_STRING),"Missing or mistyped choice: "+field);
        String value=tag.getString(field);E result=Enum.valueOf(type,value.toUpperCase(Locale.ROOT));
        require(id(result).equals(value),"Noncanonical choice: "+field);return result;
    }
    private static void fields(CompoundTag tag,Set<String> expected){require(tag.getAllKeys().equals(expected),"Unknown or missing preference fields");}
    private static int integer(CompoundTag tag,String field){require(tag.contains(field,Tag.TAG_INT),"Missing native integer: "+field);return tag.getInt(field);}
    private static double decimal(CompoundTag tag,String field){require(tag.contains(field,Tag.TAG_DOUBLE),"Missing native double: "+field);return tag.getDouble(field);}
    private static CompoundTag nested(CompoundTag tag,String field){require(tag.contains(field,Tag.TAG_COMPOUND),"Missing preference section: "+field);return tag.getCompound(field);}

    public CompoundTag encode(){
        var root=new CompoundTag();root.putInt("schema",1);root.putLong("revision",revision);
        var g=new CompoundTag();g.putString("formation",id(gaster.formation));g.putString("firing",id(gaster.firing));
        g.putString("type",id(gaster.type));g.putInt("quantity",gaster.quantity);g.putDouble("output",gaster.outputFraction);
        g.putString("targeting",id(gaster.targeting));g.putString("persistence",id(gaster.persistence));root.put("gaster",g);
        var b=new CompoundTag();b.putString("pattern",id(bones.pattern));b.putString("random",id(bones.random));
        b.putString("size",id(bones.size));b.putString("color",id(bones.color));b.putInt("quantity",bones.quantity);b.putDouble("output",bones.outputFraction);root.put("bones",b);
        var gravityTag=new CompoundTag();gravityTag.putString("action",id(gravity.action));gravityTag.putInt("targets",gravity.targets);
        gravityTag.putDouble("intensity",gravity.intensity);gravityTag.putInt("duration",gravity.durationTicks);root.put("gravity",gravityTag);
        root.putString("utility",id(utility));root.putString("authority",id(authority));root.putString("spending",id(spending));
        root.putDouble("reserve",reserveMana);root.putBoolean("automatic_dodge",automaticDodge);return root;
    }
    /** Empty means quarantine the ORIGINAL tag. It must never mean silently
     * replace a malformed/future/manual selection with automatic defaults. */
    public static Optional<RangedPreferences> decode(CompoundTag original){
        if(original==null)return Optional.empty();
        try{
            fields(original,Set.of("schema","revision","gaster","bones","gravity","utility","authority","spending","reserve","automatic_dodge"));
            require(integer(original,"schema")==1&&original.contains("revision",Tag.TAG_LONG)
                    &&original.contains("automatic_dodge",Tag.TAG_BYTE),"Unsupported preferences schema or field type");
            byte automatic=original.getByte("automatic_dodge");require(automatic==0||automatic==1,"Invalid toggle");
            var g=nested(original,"gaster");fields(g,Set.of("formation","firing","type","quantity","output","targeting","persistence"));
            var blasters=new Gaster(choice(g,"formation",Formation.class),choice(g,"firing",Firing.class),choice(g,"type",BlasterType.class),
                    integer(g,"quantity"),decimal(g,"output"),choice(g,"targeting",Targeting.class),choice(g,"persistence",Persistence.class));
            var b=nested(original,"bones");fields(b,Set.of("pattern","random","size","color","quantity","output"));
            var boneChoice=new Bones(choice(b,"pattern",BonePattern.class),choice(b,"random",RandomStyle.class),choice(b,"size",BoneSize.class),
                    choice(b,"color",BoneColor.class),integer(b,"quantity"),decimal(b,"output"));
            var gr=nested(original,"gravity");fields(gr,Set.of("action","targets","intensity","duration"));
            var gravityChoice=new Gravity(choice(gr,"action",GravityAction.class),integer(gr,"targets"),decimal(gr,"intensity"),integer(gr,"duration"));
            return Optional.of(new RangedPreferences(original.getLong("revision"),blasters,boneChoice,gravityChoice,
                    choice(original,"utility",Utility.class),choice(original,"authority",Authority.class),choice(original,"spending",Spending.class),
                    decimal(original,"reserve"),automatic==1));
        }catch(IllegalArgumentException|ClassCastException failure){return Optional.empty();}
    }
    /** The server advances this only after exact expected-revision admission.
     * Selecting a utility or Authority never activates that power. */
    public RangedPreferences nextRevision(){
        return new RangedPreferences(Math.addExact(revision,1),gaster,bones,gravity,utility,authority,spending,reserveMana,automaticDodge);
    }
}

package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.UncappedStatChannels;
import java.util.*;
import net.minecraft.world.phys.*;

/** Finite grouped geometry/work only. Every primitive still requires actual
 * loaded terrain, native hostility, paid funding and per-target exposure.
 * Sixty-four bounded emitter groups can describe384 bones without creating
 * independently ticking entities. Every bone still costs its full point weight. */
public final class RangedBoneProgram {
    public enum Kind {
        STANDARD(1,.13,1.25,8,1),HEAVY(3,.25,2,12,2.5),COLOSSAL(8,.5,4,24,5);
        public final int points,charge;
        public final double radius,length,damageMultiplier;
        Kind(int points,double radius,double length,int charge,double damage){this.points=points;this.radius=radius;this.length=length;this.charge=charge;damageMultiplier=damage;}
    }
    public enum Color { WHITE,BLUE,ORANGE }
    public record Target(UUID original,Vec3 feet,Vec3 eye,Vec3 observedVelocity){
        public Target {if(original==null||!point(feet)||!point(eye)||!point(observedVelocity)||observedVelocity.lengthSqr()>9.00001)throw new IllegalArgumentException("Observed finite original body required");}
    }
    public record Bone(int id,int emitter,Kind kind,Color color,UUID originalTarget,Vec3 origin,Vec3 aim,Vec3 velocity,int fireTick,int lastTick){
        public Bone {
            if(id<0||id>=384||emitter<0||emitter>=64||kind==null||color==null||originalTarget==null||!point(origin)||!point(aim)||!point(velocity)
                    ||origin.distanceToSqr(aim)>128*128||velocity.lengthSqr()>4||fireTick<kind.charge||lastTick<=fireTick||lastTick>1024)
                throw new IllegalArgumentException("Invalid finite bone primitive");
        }
        public Vec3 baseAt(int age){return age<=fireTick?origin:origin.add(velocity.scale(Math.min(lastTick,age)-fireTick));}
        public Vec3 tipAt(int age){
            var direction=aim.subtract(origin);if(direction.lengthSqr()<1e-9)direction=new Vec3(0,1,0);else direction=direction.normalize();
            return baseAt(age).add(direction.scale(kind.length));
        }
    }
    public static final class Program {
        private final RangedPreferences.BonePattern pattern;
        private final List<Bone> bones;
        private final int points,nativePrice,lastTick;
        private final double output;
        private Program(RangedPreferences.BonePattern pattern,List<Bone> bones,double output,int price){
            this.pattern=pattern;this.bones=List.copyOf(bones);this.output=output;nativePrice=price;
            points=bones.stream().mapToInt(b->b.kind().points).sum();lastTick=bones.stream().mapToInt(Bone::lastTick).max().orElseThrow();
        }
        public RangedPreferences.BonePattern pattern(){return pattern;}
        public List<Bone> bones(){return bones;}
        public int weightedPoints(){return points;}
        public int nativeEntryPrice(){return nativePrice;}
        public int expiresAtTick(){return lastTick;}
        public double selectedRawOutput(){return output;}
        public float nativeDamage(Bone bone){
            if(bone==null||bone.id()>=bones.size()||bones.get(bone.id())!=bone)throw new IllegalArgumentException("Exact prepared bone required");
            double value=UncappedStatChannels.legacyMagic(6,output)*bone.kind().damageMultiplier;
            if(!Double.isFinite(value)||value<=0)throw new IllegalStateException("Unrepresentable native bone output");return (float)Math.min(Float.MAX_VALUE,value);
        }
        public double totalNativeDamage(){double sum=0;for(var bone:bones)sum+=nativeDamage(bone);return sum;}
    }
    private RangedBoneProgram(){}
    /** Complete eight-bone groups, each for one genuinely observed body.
     * A manual request is exact; insufficient capacity never truncates it. */
    static OptionalInt prisonCount(int freePoints,Kind kind,int targets,int requested){
        if(freePoints<0||kind==null||targets<1||requested<0||requested>384)return OptionalInt.empty();
        int groups=Math.min(Math.min(16,targets),Math.min(384,freePoints)/(8*kind.points));
        if(groups<1)return OptionalInt.empty();
        if(requested>0)return requested%8==0&&requested/8<=groups?OptionalInt.of(requested):OptionalInt.empty();
        return OptionalInt.of(groups*8);
    }
    private static boolean point(Vec3 value){return value!=null&&Double.isFinite(value.lengthSqr());}
    private static Vec3 flat(Vec3 direction){var value=new Vec3(direction.x,0,direction.z);return value.lengthSqr()<1e-9?new Vec3(0,0,1):value.normalize();}
    /** Pure layout. Native preparation must resolve only genuinely unlocked
     * types/colors, quote these same full weights and validate actual terrain. */
    public static Program layout(Vec3 ownerFeet,Vec3 ownerEye,Vec3 facing,RangedPreferences.BonePattern pattern,
            List<Kind> kinds,List<Color> colors,List<Target> assigned,double selectedRawOutput,int nativePrice){
        if(!point(ownerFeet)||!point(ownerEye)||!point(facing)||pattern==null||pattern==RangedPreferences.BonePattern.ADAPTIVE
                ||kinds==null||colors==null||assigned==null||kinds.isEmpty()||kinds.size()>384||kinds.size()!=colors.size()||kinds.size()!=assigned.size()
                ||!Double.isFinite(selectedRawOutput)||selectedRawOutput<0||nativePrice<1)
            throw new IllegalArgumentException("Resolved bounded actual-priced bone workload required");
        var forward=flat(facing);var right=new Vec3(-forward.z,0,forward.x);var bones=new ArrayList<Bone>(kinds.size());
        if(kinds.stream().mapToLong(k->Objects.requireNonNull(k).points).sum()>384)throw new IllegalArgumentException("Bone points exceed the shared mechanical envelope");
        if(pattern==RangedPreferences.BonePattern.PRISON){
            if(kinds.size()%8!=0||kinds.size()>128)throw new IllegalArgumentException("Complete bounded prison groups required");
            var originals=new HashSet<UUID>();
            for(int group=0;group<kinds.size();group+=8){
                var original=Objects.requireNonNull(assigned.get(group)).original();
                if(!originals.add(original))throw new IllegalArgumentException("One prison per original body required");
                for(int lane=1;lane<8;lane++)if(!original.equals(Objects.requireNonNull(assigned.get(group+lane)).original()))
                    throw new IllegalArgumentException("One original target per complete prison group required");
            }
        }
        var eruptionCenters=new HashSet<UUID>();
        for(int i=0;i<kinds.size();i++){
            var kind=Objects.requireNonNull(kinds.get(i));var color=Objects.requireNonNull(colors.get(i));var target=Objects.requireNonNull(assigned.get(i));
            int lane=i%8,group=i/8,fire=kind.charge+group*2;Vec3 origin,aim,velocity;
            Vec3 predicted=target.eye().add(target.observedVelocity().scale(Math.min(4,kind.charge/4.0)));
            switch(pattern){
                case BARRAGE->{
                    int columns=Math.min(8,kinds.size()-group*8);
                    origin=ownerEye.add(right.scale((lane-(columns-1)*.5)*.32)).add(forward.scale(.8)).add(0,(lane%2)*.25,0);
                    aim=predicted;velocity=aim.subtract(origin).normalize().scale(.8);
                }
                case ERUPTION->{
                    double angle=2*Math.PI*lane/8;double radius=.7+(group%3)*.55;
                    // A ring alone never touched a stationary standard-width
                    // body, making orange eruption ineffective at its stated
                    // condition. Commit one telegraphed center per observed
                    // body, then preserve the surrounding attack pattern.
                    // Horizontal lead is bounded; native grounded downward
                    // velocity must not bury its origin under the real floor.
                    var center=target.feet().add(target.observedVelocity().multiply(1,0,1).scale(Math.min(4,kind.charge/4.0)));
                    origin=eruptionCenters.add(target.original())?center.add(0,kind.radius+.02,0)
                            :center.add(Math.cos(angle)*radius,kind.radius+.02,Math.sin(angle)*radius);
                    aim=origin.add(0,kind.length,0);velocity=new Vec3(0,.25,0);fire=kind.charge+(group%8)*3;
                }
                case WAVE->{
                    int row=i/24,column=i%24;origin=ownerFeet.add(forward.scale(2)).add(right.scale((column-Math.min(23,kinds.size()-1)*.5)*.75)).add(0,Math.max(.2,kind.radius+.02)+(row%3)*1.2,0);
                    aim=origin.add(forward.scale(kind.length));velocity=forward.scale(.45);fire=kind.charge+(row/3)*5;
                }
                case PRISON->{
                    double angle=2*Math.PI*lane/8;origin=target.feet().add(Math.cos(angle)*2.2,kind.radius+.02,Math.sin(angle)*2.2);
                    aim=origin.add(0,Math.max(2,kind.length),0);velocity=Vec3.ZERO;fire=kind.charge+(group%4)*5;
                }
                case ORBIT->{
                    double angle=2*Math.PI*lane/8;origin=ownerEye.add(Math.cos(angle)*1.8,.2,Math.sin(angle)*1.8);
                    aim=predicted;velocity=aim.subtract(origin).normalize().scale(.7);
                }
                default->throw new IllegalArgumentException("Unresolved bone pattern");
            }
            int travel=pattern==RangedPreferences.BonePattern.PRISON?60:pattern==RangedPreferences.BonePattern.ERUPTION?20:96;
            bones.add(new Bone(i,group,kind,color,target.original(),origin,aim,velocity,fire,fire+travel));
        }
        return new Program(pattern,bones,selectedRawOutput,nativePrice);
    }
    /** Native collision supplies actual original-body translation. Merely
     * setting velocity while pinned against a wall cannot activate blue. */
    public static boolean condition(Color color,double actualDistanceSquared){
        if(color==null||!Double.isFinite(actualDistanceSquared)||actualDistanceSquared<0)return false;
        return switch(color){case WHITE->true;case BLUE->actualDistanceSquared>.0004;case ORANGE->actualDistanceSquared<=.0004;};
    }
}

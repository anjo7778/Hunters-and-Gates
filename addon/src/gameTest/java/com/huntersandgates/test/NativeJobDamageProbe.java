package com.huntersandgates.test;

import com.huntersandgates.families.sans.JudgmentTrialEvidence;
import java.lang.reflect.InvocationTargetException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Test-module read-only access to the existing exact native paid-outcome
 * observer. It does not install a trial, create a witness or assign a skill. */
public final class NativeJobDamageProbe implements AutoCloseable {
    private final JudgmentTrialEvidence original;
    private NativeJobDamageProbe(JudgmentTrialEvidence original){this.original=original;}
    public static NativeJobDamageProbe open(ServerPlayer owner,BooleanSupplier live,Predicate<LivingEntity> target,Consumer<JudgmentTrialEvidence.Outcome> sink){
        try{
            var method=JudgmentTrialEvidence.class.getDeclaredMethod("open",ServerPlayer.class,BooleanSupplier.class,Predicate.class,Consumer.class);method.setAccessible(true);
            var original=(JudgmentTrialEvidence)method.invoke(null,owner,live,target,sink);
            if(original==null)throw new IllegalStateException("Original native paid outcome observer unavailable");
            return new NativeJobDamageProbe(original);
        }catch(ReflectiveOperationException failure){throw failure("Original native paid outcome observer unavailable",failure);}
    }
    public boolean tick(){
        try{var method=JudgmentTrialEvidence.class.getDeclaredMethod("tick");method.setAccessible(true);return (Boolean)method.invoke(original);}
        catch(ReflectiveOperationException failure){throw failure("Original native paid outcome observer failed",failure);}
    }
    private static IllegalStateException failure(String reason,ReflectiveOperationException failure){
        return new IllegalStateException(reason,failure instanceof InvocationTargetException call?call.getCause():failure);
    }
    @Override public void close(){original.close();}
}

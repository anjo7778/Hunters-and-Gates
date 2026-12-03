package com.huntersandgates.families.sans;

import java.util.Objects;
import java.util.Optional;

/** Single native restore attempt. Outer paid equipment owner still owns item rollback/retirement. */
final class OsteoforgeWukongRestoreTransaction {
    enum Result { RESTORED, DENIED, ROLLED_BACK, RETIRE_REQUIRED }
    interface Port<S> {
        boolean bound();
        Optional<S> capture();
        boolean admissible(S before,S target);
        boolean apply(S target);
    }
    private OsteoforgeWukongRestoreTransaction(){}
    static <S> Result run(Port<S> port,S target){
        if(port==null||target==null)return Result.DENIED;
        S before;
        try{
            if(!port.bound())return Result.DENIED;
            before=port.capture().orElse(null);
            if(before==null||!port.admissible(before,target)||!port.bound())return Result.DENIED;
            if(Objects.equals(before,target))return Result.RESTORED;
        }catch(RuntimeException|LinkageError failure){return Result.DENIED;}
        try{
            if(port.bound()&&port.apply(target)&&port.bound()&&port.capture().filter(target::equals).isPresent()&&port.bound())
                return Result.RESTORED;
        }catch(RuntimeException|LinkageError failure){/* A native setter may already have mutated state. */}
        try{
            if(port.bound()&&port.apply(before)&&port.bound()&&port.capture().filter(before::equals).isPresent()&&port.bound())
                return Result.ROLLED_BACK;
        }catch(RuntimeException|LinkageError failure){/* Outer owner must retire, never reuse partial state. */}
        return Result.RETIRE_REQUIRED;
    }
}

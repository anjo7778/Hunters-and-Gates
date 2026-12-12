package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.SharedProgressionAdoption;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeMap;

/** Explicit OFFLINE entry point only. No default world, live command, native
 * actor readiness, learned ability, trial certificate or deployment activation.
 * Staged/unregistered: production use requires separate operator authorization. */
public final class RangedKitAdoption {
    private RangedKitAdoption(){}
    public static void main(String[] args)throws Exception{
        var options=new TreeMap<String,String>();boolean apply=false;
        for(int i=0;i<args.length;i++){
            if(args[i].equals("--apply")){if(apply)throw new IllegalArgumentException("Duplicate apply flag");apply=true;}
            else{
                String key=args[i];
                if(!Set.of("--world","--backup").contains(key)||++i>=args.length||options.put(key,args[i])!=null)
                    throw new IllegalArgumentException("Expected --world, optional --backup and explicit --apply");
            }
        }
        if(!options.containsKey("--world"))throw new IllegalArgumentException("An explicit closed disposable or separately authorized world is required");
        Path world=Path.of(options.get("--world")).toRealPath();
        Path backup=options.containsKey("--backup")?Path.of(options.get("--backup")).toRealPath():null;
        System.out.println("HG_SANS_RANGED_WORLD_ADOPTION "+SharedProgressionAdoption.migrateRanged(world,backup,apply));
    }
}

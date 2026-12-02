package com.huntersandgates.test;

import com.huntersandgates.equipment.GateDepositPlan;
import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.ProceduralDungeonRank;
import static com.huntersandgates.equipment.GateDepositPlan.Metal.*;

/** Read-only live rank contract. Native gate creation/entry is deliberately not exercised here. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeExpansionRankGameTests {
    private record Expected(int numeric,boolean upper,List<GateDepositPlan.Quota> quotas){}
    private static GateDepositPlan.Quota q(GateDepositPlan.Metal metal,int count){
        return new GateDepositPlan.Quota(metal,count);
    }
    private static final Map<String,Expected> EXPECTED=Map.of(
        "E",new Expected(1,false,List.of()),
        "D",new Expected(2,false,List.of(q(ARGENTITE,6))),
        "C",new Expected(3,false,List.of(q(ARGENTITE,4),q(MITHRIL,6))),
        "B",new Expected(4,false,List.of(q(MITHRIL,6),q(ADAMANTITE,8))),
        "A",new Expected(5,false,List.of(q(ADAMANTITE,6),q(ORICHALCUM,10))),
        "S",new Expected(6,false,List.of(q(ORICHALCUM,8),q(AETHERIUM,10))),
        "SS",new Expected(7,true,List.of(q(AETHERIUM,10),q(ABYSSIUM,12))),
        "NATIONAL",new Expected(8,true,List.of(q(ABYSSIUM,12),q(ASTRALITE,14))),
        "GOD",new Expected(9,true,List.of(q(ASTRALITE,12),q(VOIDSTEEL,6),q(PRIMORDIUM,2)))
    );

    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=40)
    public static void expansionRankValuesMatchFiniteOreContracts(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrdungeons")){helper.succeed();return;}
        // Expansion is optional and is not on the ordinary compile classpath.
        // Only audited public enum APIs are invoked. No private field or NBT writes.
        Class<?> type=Class.forName("fr.saruki.slrdungeons.api.DungeonRank");
        helper.assertTrue(type.isEnum(),"Native Dungeon Expansion rank enum");
        var numeric=type.getMethod("numeric");
        var id=type.getMethod("id");
        var upper=type.getMethod("beyondSoloCraft");
        var min=type.getMethod("minLevel");
        var max=type.getMethod("maxLevel");
        var parse=type.getMethod("tryParse",String.class);
        var fromNumeric=type.getMethod("fromNumeric",int.class);
        var observed=new LinkedHashSet<String>();
        var nativeNames=new HashSet<String>();
        var ids=new HashSet<String>();
        for(var rank:ProceduralDungeonRank.values())nativeNames.add(rank.name());
        for(Object value:type.getEnumConstants()){
            var name=((Enum<?>)value).name();
            var actual=((Number)numeric.invoke(value)).intValue();
            var actualId=(String)id.invoke(value);
            var beyond=(Boolean)upper.invoke(value);
            var minLevel=((Number)min.invoke(value)).intValue();
            var maxLevel=((Number)max.invoke(value)).intValue();
            LogUtils.getLogger().info("HG_PHASE6_EXPANSION_RANK name={} id={} numeric={} beyondSoloCraft={} min={} max={}",
                name,actualId,actual,beyond,minLevel,maxLevel);
            var expected=EXPECTED.get(name);
            helper.assertTrue(expected!=null&&observed.add(name),"Known, unique native rank: "+name);
            helper.assertTrue(actual==expected.numeric()&&beyond==expected.upper(),
                "Native numeric rank and upper ownership match the authored deposit contract: "+name+"/"+actual);
            helper.assertTrue(actualId!=null&&!actualId.isBlank()&&ids.add(actualId),
                "Unique native canonical rank ID: "+name);
            helper.assertTrue(fromNumeric.invoke(null,actual)==value
                &&((Optional<?>)parse.invoke(null,actualId)).orElse(null)==value,"Native ID/numeric round trips: "+name);
            helper.assertTrue(minLevel>=0&&maxLevel>=minLevel,"Native rank level range: "+name);
            helper.assertTrue(nativeNames.contains(name)==!beyond,"Separate SLR and Expansion rank ownership: "+name);
            if(!beyond)helper.assertTrue(ProceduralDungeonRank.valueOf(name).numericRank==actual,
                "SLR and Expansion agree on lower rank numeric values: "+name);
            helper.assertTrue(GateDepositPlan.quotas(actual).equals(expected.quotas()),
                "Exact finite per-metal native quota: "+name);
        }
        helper.assertTrue(observed.equals(EXPECTED.keySet()),"All nine native Expansion ranks observed");
        helper.succeed();
    }
}

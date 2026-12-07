package com.huntersandgates.test;

import com.huntersandgates.integration.revive.McaCrimeReviveBridge;
import java.lang.reflect.Method;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native attachment component proof, not a lethal-damage or custody journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyReviveRecoveryGameTests {
    @GameTest(template="empty",batch="huntersgates_revive_recovery",timeoutTicks=100)
    public static void restoredCrimeQueryReadsExistingNativeBleedingWithoutMutation(GameTestHelper helper)throws Exception {
        boolean present=ModList.get().isLoaded("mcacrime")&&ModList.get().isLoaded("playerrevive");
        try(var fixture=TestHunters.unawakened(helper)){
            var player=fixture.player;
            if(!present){
                helper.assertTrue(!McaCrimeReviveBridge.supported()&&McaCrimeReviveBridge.downed(player).isEmpty(),
                        "Absent donor pair preserves original query ownership");helper.succeed();return;
            }
            helper.assertTrue(McaCrimeReviveBridge.supported(),"Both exact pinned revive query providers must bind");
            var owner=Class.forName("team.creative.playerrevive.PlayerRevive");
            var token=(AttachmentType<?>)((Supplier<?>)owner.getField("BLEEDING").get(null)).get();
            var query=Class.forName("dev.otectus.mcacrime.compat.ReviveCompat").getMethod("downed",LivingEntity.class);
            var type=Class.forName("team.creative.playerrevive.api.IBleeding");
            var config=Class.forName("dev.otectus.mcacrime.McaCrimeConfig").getField("COMMON").get(null);
            var enabled=(ModConfigSpec.BooleanValue)config.getClass().getField("optionalAdaptersEnabled").get(config);
            boolean oldFlag=enabled.get();
            helper.assertTrue(oldFlag,"Qualification requires the original enabled optional adapters config");
            helper.assertTrue(!player.hasData(token),"Fresh unregistered fixture has no native bleeding attachment");
            helper.assertTrue(!(Boolean)query.invoke(null,player)&&!player.hasData(token),
                    "Actual MCA query on untouched subject cannot allocate a bleeding attachment");
            Object bleeding=Class.forName("team.creative.playerrevive.server.PlayerReviveServer")
                    .getMethod("getBleeding",Player.class).invoke(null,player);
            var serialize=type.getMethod("serializeNBT",HolderLookup.Provider.class);
            type.getMethod("knockOut",Player.class,DamageSource.class).invoke(bleeding,player,player.damageSources().generic());
            try{
                var before=((CompoundTag)serialize.invoke(bleeding,helper.getLevel().registryAccess())).copy();
                float health=player.getHealth();
                helper.assertTrue((Boolean)type.getMethod("isBleeding").invoke(bleeding)
                        &&(Boolean)query.invoke(null,player),"Actual native Crime query observes downed state");
                helper.assertTrue(before.equals(serialize.invoke(bleeding,helper.getLevel().registryAccess()))
                        &&player.getData(token)==bleeding&&player.getHealth()==health,
                        "Read does not change the real attachment, timers or health");
                enabled.set(false);
                helper.assertTrue(!(Boolean)query.invoke(null,player)
                        &&before.equals(serialize.invoke(bleeding,helper.getLevel().registryAccess())),
                        "Native optional adapter config remains authoritative");
            }finally{
                enabled.set(oldFlag);
                type.getMethod("revive",Player.class).invoke(bleeding,player);
            }
            helper.assertTrue(!(Boolean)query.invoke(null,player),"Original native revive clears the observed downed state");
            com.mojang.logging.LogUtils.getLogger().info("HG_REVIVE_QUERY existing_attachment=unchanged untouched=unchanged disabled=honored recovered=observed");
        }
        helper.succeed();
    }
}
